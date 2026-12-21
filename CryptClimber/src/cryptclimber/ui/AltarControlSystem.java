package cryptclimber.ui;

import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.core.SaveData;
import cryptclimber.model.Player;
import cryptclimber.model.Relic;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class AltarControlSystem {

    @FunctionalInterface
    public interface ChoiceGenerator {
        List<Relic> generate(int floor, boolean bossFloor, Player player, SaveData save, Random rand);
    }

    public enum ActionType {
        NONE,
        REROLL,
        TOGGLE_BANISH,
        CANCEL_BANISH,
        BANISH_CARD
    }

    public static class AltarAction {
        public final ActionType type;
        public final boolean consumed;
        public final int goldSpent;
        public final String banishedName;
        public final List<Relic> newChoices;

        AltarAction(ActionType type, boolean consumed, int goldSpent,
                    String banishedName, List<Relic> newChoices) {
            this.type = type;
            this.consumed = consumed;
            this.goldSpent = goldSpent;
            this.banishedName = banishedName;
            this.newChoices = newChoices;
        }

        public static AltarAction none(boolean consumed) {
            return new AltarAction(ActionType.NONE, consumed, 0, null, null);
        }
    }

    private static final int DEFAULT_MAX_BANISHES = 3;
    private static final int BASE_REROLL_COST = 20;
    private static final int COST_STEP_PER_REROLL = 12;
    private static final int COST_STEP_PER_FLOOR = 3;
    private static final int TARGET_CHOICE_COUNT = 3;

    // Estado por partida
    private final Set<String> banishedNames = new LinkedHashSet<>();
    private int maxBanishes = DEFAULT_MAX_BANISHES;
    private int banishesUsed = 0;
    private int freeRerolls = 0;
    private int totalRerollsRun = 0;

    // Estado por altar abierto
    private int currentFloor = 1;
    private boolean currentBossFloor = false;
    private int rerollsUsedThisFloor = 0;
    private boolean banishMode = false;

    // UI interactiva
    private final Rectangle rerollBtn = new Rectangle(WIDTH / 2 - 224, 558, 214, 36);
    private final Rectangle banishBtn = new Rectangle(WIDTH / 2 + 10, 558, 214, 36);
    private boolean rerollHovered = false;
    private boolean banishHovered = false;

    private String statusMsg = "";
    private Color statusColor = Color.WHITE;
    private double statusTimer = 0.0;

    public void resetForRun() {
        resetForRun(DEFAULT_MAX_BANISHES, 0);
    }

    public void resetForRun(int maxBanishes, int startingFreeRerolls) {
        this.banishedNames.clear();
        this.maxBanishes = Math.max(0, maxBanishes);
        this.banishesUsed = 0;
        this.freeRerolls = Math.max(0, startingFreeRerolls);
        this.totalRerollsRun = 0;

        this.currentFloor = 1;
        this.currentBossFloor = false;
        this.rerollsUsedThisFloor = 0;
        this.banishMode = false;
        this.rerollHovered = false;
        this.banishHovered = false;
        clearStatus();
    }

    public void clearStatus() {
        this.statusMsg = "";
        this.statusColor = Color.WHITE;
        this.statusTimer = 0.0;
    }

    public void addFreeRerolls(int count) {
        if (count > 0) this.freeRerolls += count;
    }

    public List<Relic> openAltar(int floor, boolean bossFloor, Player player,
                                 SaveData save, Random rand, ChoiceGenerator generator) {
        this.currentFloor = Math.max(1, floor);
        this.currentBossFloor = bossFloor;
        this.rerollsUsedThisFloor = 0;
        this.banishMode = false;
        clearStatus();

        return generateFilteredChoices(currentFloor, currentBossFloor, player, save, rand, generator, null);
    }

    public List<Relic> generateFilteredChoices(int floor, boolean bossFloor, Player player,
                                               SaveData save, Random rand, ChoiceGenerator generator,
                                               Set<String> softAvoid) {
        List<Relic> result = new ArrayList<>();
        if (generator == null) return result;

        Random safeRand = (rand != null) ? rand : new Random();
        Set<String> pickedNames = new HashSet<>();

        int maxAttempts = 10;
        for (int attempt = 0; attempt < maxAttempts && result.size() < TARGET_CHOICE_COUNT; attempt++) {
            List<Relic> batch = generator.generate(floor, bossFloor, player, save, safeRand);
            if (batch == null || batch.isEmpty()) break;
            for (Relic r : batch) {
                if (r == null || r.name == null) continue;
                if (banishedNames.contains(r.name)) continue;
                if (pickedNames.contains(r.name)) continue;
                if (softAvoid != null && softAvoid.contains(r.name) && attempt < 5) continue;
                result.add(r);
                pickedNames.add(r.name);
                if (result.size() >= TARGET_CHOICE_COUNT) break;
            }
        }

        if (result.isEmpty()) {
            List<Relic> fallback = generator.generate(floor, bossFloor, player, save, safeRand);
            if (fallback != null) {
                for (Relic r : fallback) {
                    if (r != null && (r.name == null || pickedNames.add(r.name))) {
                        result.add(r);
                    }
                    if (result.size() >= TARGET_CHOICE_COUNT) break;
                }
            }
        }
        return result;
    }

    public int getCurrentRerollCost() {
        if (freeRerolls > 0) return 0;
        int floorBonus = Math.min(36, (Math.max(1, currentFloor) - 1) * COST_STEP_PER_FLOOR);
        return BASE_REROLL_COST + floorBonus + rerollsUsedThisFloor * COST_STEP_PER_REROLL;
    }

    public void update(double dt) {
        if (statusTimer > 0) {
            statusTimer = Math.max(0.0, statusTimer - dt);
        }
    }

    public void handleMouseMove(int mx, int my) {
        rerollHovered = rerollBtn.contains(mx, my);
        banishHovered = banishBtn.contains(mx, my);
    }

    public AltarAction handleButtonClick(int mx, int my, int availableGold,
                                         List<Relic> currentChoices, Player player,
                                         SaveData save, Random rand, ChoiceGenerator generator) {
        if (rerollBtn.contains(mx, my)) {
            return tryReroll(availableGold, currentChoices, player, save, rand, generator);
        }
        if (banishBtn.contains(mx, my)) {
            return toggleBanishMode();
        }
        return AltarAction.none(false);
    }

    public AltarAction handleKeyPress(int keyCode, int availableGold,
                                      List<Relic> currentChoices, Player player,
                                      SaveData save, Random rand, ChoiceGenerator generator) {
        if (keyCode == KeyEvent.VK_R) {
            return tryReroll(availableGold, currentChoices, player, save, rand, generator);
        }
        if (keyCode == KeyEvent.VK_B || keyCode == KeyEvent.VK_V) {
            return toggleBanishMode();
        }
        if (keyCode == KeyEvent.VK_ESCAPE && banishMode) {
            banishMode = false;
            showStatus("Modo veto cancelado.", new Color(195, 190, 215));
            return new AltarAction(ActionType.CANCEL_BANISH, true, 0, null, null);
        }
        if (banishMode && keyCode >= KeyEvent.VK_1 && keyCode <= KeyEvent.VK_3) {
            int slot = keyCode - KeyEvent.VK_1;
            if (currentChoices != null && slot < currentChoices.size()) {
                return tryBanishSlot(slot, currentChoices, player, save, rand, generator);
            }
        }
        return AltarAction.none(false);
    }

    public AltarAction tryReroll(int availableGold, List<Relic> currentChoices, Player player,
                                 SaveData save, Random rand, ChoiceGenerator generator) {
        int cost = getCurrentRerollCost();
        boolean usedFree = (freeRerolls > 0);

        if (!usedFree && availableGold < cost) {
            showStatus("¡Oro insuficiente para reroll! (" + cost + "G)", new Color(255, 98, 108));
            return AltarAction.none(true);
        }

        Set<String> previousNames = new HashSet<>();
        if (currentChoices != null) {
            for (Relic r : currentChoices) {
                if (r != null && r.name != null) previousNames.add(r.name);
            }
        }

        List<Relic> fresh = generateFilteredChoices(
            currentFloor, currentBossFloor, player, save, rand, generator, previousNames
        );
        if (fresh.isEmpty()) {
            showStatus("No hay otras reliquias disponibles.", new Color(255, 200, 96));
            return AltarAction.none(true);
        }

        banishMode = false;
        totalRerollsRun++;
        int spent = 0;
        if (usedFree) {
            freeRerolls--;
            showStatus("¡Altar renovado! (Reroll gratis)", new Color(115, 255, 178));
        } else {
            spent = cost;
            rerollsUsedThisFloor++;
            showStatus("¡Altar renovado! (-" + spent + "G)", new Color(255, 214, 96));
        }

        return new AltarAction(ActionType.REROLL, true, spent, null, fresh);
    }

    public AltarAction toggleBanishMode() {
        if (!banishMode && getBanishesRemaining() <= 0) {
            showStatus("No te quedan vetos en esta partida.", new Color(255, 98, 108));
            return AltarAction.none(true);
        }
        banishMode = !banishMode;
        if (banishMode) {
            showStatus("Elige una carta [1-3] o clic para VETARLA de este run.", new Color(255, 128, 152));
        } else {
            showStatus("Modo veto desactivado.", new Color(195, 190, 215));
        }
        return new AltarAction(ActionType.TOGGLE_BANISH, true, 0, null, null);
    }

    public AltarAction tryBanishSlot(int slotIdx, List<Relic> currentChoices, Player player,
                                     SaveData save, Random rand, ChoiceGenerator generator) {
        if (!banishMode || getBanishesRemaining() <= 0) return AltarAction.none(false);
        if (currentChoices == null || slotIdx < 0 || slotIdx >= currentChoices.size()) {
            return AltarAction.none(false);
        }

        Relic target = currentChoices.get(slotIdx);
        if (target == null || target.name == null) return AltarAction.none(false);

        banishedNames.add(target.name);
        banishesUsed++;
        banishMode = false;

        List<Relic> updated = new ArrayList<>(currentChoices);
        Set<String> avoid = new HashSet<>();
        for (int i = 0; i < updated.size(); i++) {
            if (i != slotIdx && updated.get(i) != null && updated.get(i).name != null) {
                avoid.add(updated.get(i).name);
            }
        }

        Relic replacement = findSingleReplacement(avoid, player, save, rand, generator);
        if (replacement != null) {
            updated.set(slotIdx, replacement);
            showStatus("VETADA: " + target.name + " (no saldrá más este run)", new Color(255, 118, 148));
        } else if (updated.size() > 1) {
            updated.remove(slotIdx);
            showStatus("VETADA: " + target.name + " (no saldrá más este run)", new Color(255, 118, 148));
        } else {
            showStatus("VETADA: " + target.name + " (sin reemplazo; última carta disponible)", new Color(255, 196, 118));
        }

        return new AltarAction(ActionType.BANISH_CARD, true, 0, target.name, updated);
    }

    private Relic findSingleReplacement(Set<String> avoidNames, Player player,
                                        SaveData save, Random rand, ChoiceGenerator generator) {
        if (generator == null) return null;
        Random safeRand = (rand != null) ? rand : new Random();

        for (int attempt = 0; attempt < 12; attempt++) {
            List<Relic> batch = generator.generate(currentFloor, currentBossFloor, player, save, safeRand);
            if (batch == null) continue;
            for (Relic r : batch) {
                if (r == null || r.name == null) continue;
                if (banishedNames.contains(r.name)) continue;
                if (avoidNames.contains(r.name)) continue;
                return r;
            }
        }
        return null;
    }

    public boolean hasActiveNotice() {
        return banishMode || (statusTimer > 0 && statusMsg != null && !statusMsg.isEmpty());
    }

    public void renderControls(Graphics2D g, int availableGold, double animTime) {
        int cost = getCurrentRerollCost();
        boolean isFree = (freeRerolls > 0);
        boolean canAfford = isFree || (availableGold >= cost);
        int leftBanishes = getBanishesRemaining();

        // Aviso flotante en el mismo hueco (y = 488) que shrineFeedback en GameRenderer
        if (statusTimer > 0 && statusMsg != null && !statusMsg.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.BOLD, 13));
            drawCentered(g, fitText(g.getFontMetrics(), statusMsg, WIDTH - 40), WIDTH / 2, 488, statusColor);
        } else if (banishMode) {
            int pulse = (int) (Math.abs(Math.sin(animTime * 8)) * 45);
            g.setFont(new Font("Monospaced", Font.BOLD, 13));
            drawCentered(g, "SELECCIONA UNA CARTA PARA VETARLA PERMANENTEMENTE",
                WIDTH / 2, 488, new Color(255, Math.min(255, 105 + pulse), 130));
        }

        Stroke oldStroke = g.getStroke();

        // Botón Reroll [R]
        Color rerollAccent = isFree
            ? new Color(92, 245, 158)
            : (canAfford ? new Color(255, 204, 78) : new Color(210, 82, 96));
        g.setColor(rerollHovered ? new Color(46, 38, 66, 245) : new Color(26, 22, 40, 232));
        g.fillRoundRect(rerollBtn.x, rerollBtn.y, rerollBtn.width, rerollBtn.height, 10, 10);
        try {
            g.setColor(rerollHovered ? rerollAccent : new Color(rerollAccent.getRed(), rerollAccent.getGreen(), rerollAccent.getBlue(), 180));
            g.setStroke(new BasicStroke(rerollHovered ? 2.6f : 1.7f));
            g.drawRoundRect(rerollBtn.x, rerollBtn.y, rerollBtn.width, rerollBtn.height, 10, 10);
        } finally {
            g.setStroke(oldStroke);
        }

        String rLabel = isFree
            ? ("REROLL [R] • GRATIS (" + freeRerolls + ")")
            : ("REROLL [R] • " + cost + "G");
        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        FontMetrics rFm = g.getFontMetrics();
        int rBaseY = rerollBtn.y + (rerollBtn.height - rFm.getHeight()) / 2 + rFm.getAscent();
        drawCentered(g, fitText(rFm, rLabel, rerollBtn.width - 14), rerollBtn.x + rerollBtn.width / 2, rBaseY, rerollAccent);

        // Botón Veto [B]
        Color banishAccent = (leftBanishes <= 0)
            ? new Color(115, 112, 128)
            : (banishMode ? new Color(255, 76, 112) : new Color(214, 118, 255));
        Color banishBg = banishMode
            ? new Color(78, 18, 36, 245)
            : (banishHovered ? new Color(46, 30, 58, 245) : new Color(26, 22, 40, 232));
        g.setColor(banishBg);
        g.fillRoundRect(banishBtn.x, banishBtn.y, banishBtn.width, banishBtn.height, 10, 10);
        try {
            g.setColor(banishHovered || banishMode ? banishAccent
                : new Color(banishAccent.getRed(), banishAccent.getGreen(), banishAccent.getBlue(), 180));
            g.setStroke(new BasicStroke(banishMode || banishHovered ? 2.6f : 1.7f));
            g.drawRoundRect(banishBtn.x, banishBtn.y, banishBtn.width, banishBtn.height, 10, 10);
        } finally {
            g.setStroke(oldStroke);
        }

        String bLabel = banishMode
            ? "CANCELAR VETO [B]"
            : ("VETAR [B] • " + leftBanishes + "/" + maxBanishes);
        FontMetrics bFm = g.getFontMetrics();
        int bBaseY = banishBtn.y + (banishBtn.height - bFm.getHeight()) / 2 + bFm.getAscent();
        drawCentered(g, fitText(bFm, bLabel, banishBtn.width - 14), banishBtn.x + banishBtn.width / 2, bBaseY, banishAccent);

        // Resumen compacto bajo los botones (sin solapar reroll/vetar ni la línea de ayuda en y = 631)
        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        String info = "Oro de partida: " + availableGold + "G";
        if (!banishedNames.isEmpty()) {
            StringBuilder sb = new StringBuilder("   •   Vetadas: ");
            int count = 0;
            for (String n : banishedNames) {
                if (count > 0) sb.append(", ");
                sb.append(n);
                count++;
                if (count >= 4) {
                    if (banishedNames.size() > 4) sb.append("...");
                    break;
                }
            }
            info += sb.toString();
        }
        drawCentered(g, fitText(g.getFontMetrics(), info, WIDTH - 36), WIDTH / 2, 611, new Color(205, 198, 224));
    }

    public void drawBanishCardOverlay(Graphics2D g, Rectangle cardRect, double animTime) {
        if (!banishMode || cardRect == null) return;
        Stroke oldStroke = g.getStroke();
        try {
            int pulse = 135 + (int) (Math.abs(Math.sin(animTime * 9)) * 115);
            g.setColor(new Color(255, 68, 102, Math.min(255, pulse)));
            g.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                1f, new float[]{9f, 5f}, (float) (animTime * 28)));
            g.drawRoundRect(cardRect.x - 4, cardRect.y - 4, cardRect.width + 8, cardRect.height + 8, 16, 16);
        } finally {
            g.setStroke(oldStroke);
        }

        String tag = "VETAR";
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        int tw = g.getFontMetrics().stringWidth(tag) + 16;
        int tx = cardRect.x + (cardRect.width - tw) / 2;
        int ty = cardRect.y - 14;
        g.setColor(new Color(140, 20, 44, 238));
        g.fillRoundRect(tx, ty, tw, 20, 6, 6);
        g.setColor(new Color(255, 140, 162));
        g.drawRoundRect(tx, ty, tw, 20, 6, 6);
        drawCentered(g, tag, tx + tw / 2, ty + 14, Color.WHITE);
    }

    private void showStatus(String msg, Color col) {
        this.statusMsg = msg;
        this.statusColor = col;
        this.statusTimer = 1.9;
    }

    private void drawCentered(Graphics2D g, String text, int cx, int y, Color col) {
        if (text == null || text.isEmpty()) return;
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.setColor(Color.BLACK);
        g.drawString(text, x + 1, y + 1);
        g.setColor(col);
        g.drawString(text, x, y);
    }

    private static String fitText(FontMetrics fm, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) return "";
        if (fm.stringWidth(text) <= maxWidth) return text;
        final String ellipsis = "...";
        int ellW = fm.stringWidth(ellipsis);
        if (ellW >= maxWidth) return "";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end)) + ellW > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    public boolean isBanishMode() { return banishMode; }
    public boolean isBanished(String relicName) { return relicName != null && banishedNames.contains(relicName); }
    public int getBanishesRemaining() { return Math.max(0, maxBanishes - banishesUsed); }
    public int getBanishesUsed() { return banishesUsed; }
    public int getFreeRerolls() { return freeRerolls; }
    public int getTotalRerollsRun() { return totalRerollsRun; }
    public Set<String> getBanishedNames() { return Collections.unmodifiableSet(banishedNames); }
}