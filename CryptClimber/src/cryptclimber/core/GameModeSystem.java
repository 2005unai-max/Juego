package cryptclimber.core;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.model.Player;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Properties;
import java.util.Random;

public class GameModeSystem {

    private static final String MODE_FILE = "crypt_climber_modes.txt";
    private static final String SEED_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    public static final int MAX_ASCENSION = 5;
    private static final int MAX_SEED_LEN = 12;

    public enum GameMode {
        NORMAL(
            "Normal",
            "NORM",
            "La experiencia clásica de la cripta, equilibrada y ideal para desbloquear equipo.",
            new Color(115, 212, 255)
        ),
        ASCENSION(
            "Ascensión",
            "ASC",
            "Enemigos más duros y numerosos, pero con mucho más oro, suerte y puntuación.",
            new Color(255, 112, 82)
        ),
        BOSS_RUSH(
            "Boss Rush",
            "RUSH",
            "Solo peleas consecutivas contra los 4 jefes de bioma con un impulso inicial y +1 reroll.",
            new Color(208, 108, 255)
        );

        public final String displayName;
        public final String shortTag;
        public final String desc;
        public final Color accent;

        GameMode(String displayName, String shortTag, String desc, Color accent) {
            this.displayName = displayName;
            this.shortTag = shortTag;
            this.desc = desc;
            this.accent = accent;
        }
    }

    // Selección actual y persistencia
    private GameMode selectedMode = GameMode.NORMAL;
    private int ascensionLevel = 1;
    private int maxAscensionUnlocked = 1;

    private int bestFloorNormal = 0;
    private final int[] bestFloorAscension = new int[MAX_ASCENSION + 1];
    private int bestBossesBossRush = 0;

    // Estado de semillas
    private String seedInput = "";
    private String lastRunSeedCode = "";
    private String activeSeedCode = "--------";
    private long activeSeed = 0L;
    private boolean customSeedUsed = false;

    // Estado del selector visual
    private boolean selectorOpen = false;
    private boolean editingSeed = false;
    private int hoveredCardIdx = -1;
    private double blinkTimer = 0.0;
    private String statusMsg = "";
    private Color statusColor = Color.WHITE;
    private double statusTimer = 0.0;

    // Regiones clicables del overlay
    private final Rectangle[] modeCards = {
        new Rectangle(66, 120, 276, 210),
        new Rectangle(362, 120, 276, 210),
        new Rectangle(658, 120, 276, 210)
    };
    private final Rectangle ascMinusBtn = new Rectangle(406, 276, 36, 30);
    private final Rectangle ascPlusBtn = new Rectangle(558, 276, 36, 30);

    private final Rectangle seedFieldRect = new Rectangle(238, 444, 308, 36);
    private final Rectangle seedRandomBtn = new Rectangle(560, 444, 112, 36);
    private final Rectangle seedLastBtn = new Rectangle(684, 444, 122, 36);
    private final Rectangle seedClearBtn = new Rectangle(818, 444, 96, 36);
    private final Rectangle doneBtn = new Rectangle((WIDTH - 310) / 2, 548, 310, 44);

    public void load() {
        File f = new File(MODE_FILE);
        if (!f.exists()) return;

        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            selectedMode = parseMode(p.getProperty("mode", "NORMAL"));
            maxAscensionUnlocked = clamp(parseInt(p.getProperty("maxAscUnlocked", "1"), 1), 1, MAX_ASCENSION);
            ascensionLevel = clamp(parseInt(p.getProperty("ascLevel", "1"), 1), 1, maxAscensionUnlocked);
            bestFloorNormal = Math.max(0, parseInt(p.getProperty("bestNormal", "0"), 0));
            bestBossesBossRush = Math.max(0, parseInt(p.getProperty("bestBossRush", "0"), 0));
            for (int i = 1; i <= MAX_ASCENSION; i++) {
                bestFloorAscension[i] = Math.max(0, parseInt(p.getProperty("bestAsc" + i, "0"), 0));
            }
            lastRunSeedCode = sanitizeSeedText(p.getProperty("lastSeed", ""));
        } catch (IOException ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("mode", selectedMode.name());
        p.setProperty("maxAscUnlocked", String.valueOf(maxAscensionUnlocked));
        p.setProperty("ascLevel", String.valueOf(ascensionLevel));
        p.setProperty("bestNormal", String.valueOf(bestFloorNormal));
        p.setProperty("bestBossRush", String.valueOf(bestBossesBossRush));
        for (int i = 1; i <= MAX_ASCENSION; i++) {
            p.setProperty("bestAsc" + i, String.valueOf(bestFloorAscension[i]));
        }
        p.setProperty("lastSeed", lastRunSeedCode);
        try (FileOutputStream out = new FileOutputStream(MODE_FILE)) {
            p.store(out, "Crypt Climber Game Modes and Seeds");
        } catch (IOException ignored) {
        }
    }

    /**
     * Fija la semilla de la partida al iniciar startNewRun().
     * Si seedInput está vacío, genera un código aleatorio legible de 8 caracteres.
     */
    public long beginRun() {
        String clean = sanitizeSeedText(seedInput);
        if (clean.isEmpty()) {
            activeSeedCode = generateRandomSeedCode();
            customSeedUsed = false;
        } else {
            activeSeedCode = clean;
            customSeedUsed = true;
        }
        activeSeed = fnv1a64(activeSeedCode);
        lastRunSeedCode = activeSeedCode;
        save();
        return activeSeed;
    }

    public Random createRunRandom() {
        return new Random(activeSeed);
    }

    /**
     * Devuelve un Random determinista exclusivo para un piso concreto,
     * de modo que la misma semilla genere siempre el mismo mapa aunque cambie el combate.
     */
    public Random createFloorRandom(int floorNum) {
        long mixed = splitMix64(activeSeed ^ ((long) Math.max(1, floorNum) * 0x9e3779b97f4a7c15L));
        return new Random(mixed);
    }

    /**
     * Aplica mejoras iniciales propias del modo (p. ej., impulso en Boss Rush).
     * Llamar en startNewRun() tras heroClasses.applyToPlayer(player).
     */
    public void applyStartingModifiers(Player player) {
        if (player == null) return;
        if (selectedMode == GameMode.BOSS_RUSH) {
            player.maxHp += 35;
            player.hp = player.maxHp;
            player.weaponDamage *= 1.18;
            player.runGoldBonus += 0.25;
        }
    }

    public boolean isBossFloor(int runFloor) {
        if (selectedMode == GameMode.BOSS_RUSH) return true;
        return runFloor > 0 && runFloor % 3 == 0;
    }

    /**
     * Convierte el número de sala/oleada al piso real usado por jefes y biomas.
     * En Boss Rush salta de 3 en 3 (3, 6, 9, 12...) para recorrer los 4 jefes en orden.
     */
    public int getEffectiveFloorNumber(int runFloor) {
        int safe = Math.max(1, runFloor);
        return (selectedMode == GameMode.BOSS_RUSH) ? safe * 3 : safe;
    }

    public String getFloorProgressLabel(int runFloor) {
        return (selectedMode == GameMode.BOSS_RUSH)
            ? ("JEFE " + Math.max(1, runFloor))
            : ("PISO " + Math.max(1, runFloor));
    }

    public int getBossRushStartingFreeRerolls() {
        return (selectedMode == GameMode.BOSS_RUSH) ? 1 : 0;
    }

    public double getEnemyHpMult() {
        if (selectedMode == GameMode.ASCENSION) {
            return 1.20 + (ascensionLevel - 1) * 0.16;
        }
        if (selectedMode == GameMode.BOSS_RUSH) return 1.05;
        return 1.0;
    }

    public double getEnemySpeedMult() {
        if (selectedMode == GameMode.ASCENSION) {
            return 1.08 + (ascensionLevel - 1) * 0.05;
        }
        if (selectedMode == GameMode.BOSS_RUSH) return 1.04;
        return 1.0;
    }

    public double getEnemyDmgMult() {
        if (selectedMode == GameMode.ASCENSION) {
            return 1.15 + (ascensionLevel - 1) * 0.12;
        }
        if (selectedMode == GameMode.BOSS_RUSH) return 1.08;
        return 1.0;
    }

    public double getGoldMult() {
        if (selectedMode == GameMode.ASCENSION) {
            return 1.30 + (ascensionLevel - 1) * 0.18;
        }
        if (selectedMode == GameMode.BOSS_RUSH) return 1.45;
        return 1.0;
    }

    public double getLuckBonus() {
        if (selectedMode == GameMode.ASCENSION) {
            return 0.12 + (ascensionLevel - 1) * 0.07;
        }
        if (selectedMode == GameMode.BOSS_RUSH) return 0.25;
        return 0.0;
    }

    public int getExtraEnemiesPerFloor() {
        if (selectedMode == GameMode.ASCENSION) {
            return (ascensionLevel >= 4) ? 2 : 1;
        }
        return 0;
    }

    public double getScoreMult() {
        if (selectedMode == GameMode.ASCENSION) {
            return 1.50 + (ascensionLevel - 1) * 0.35;
        }
        if (selectedMode == GameMode.BOSS_RUSH) return 1.75;
        return 1.0;
    }

    public int scaleGoldDrop(int baseGold) {
        if (baseGold <= 0) return 0;
        return Math.max(1, (int) Math.round(baseGold * getGoldMult()));
    }

    /**
     * Registra récords y desbloquea el siguiente nivel de Ascensión al alcanzar piso 6
     * o derrotar 2 jefes en el nivel actual. Devuelve true si se desbloqueó Ascensión nueva.
     */
    public boolean onFloorCleared(int floorNum, int bossKillsThisRun) {
        boolean unlockedNewAsc = false;
        boolean changed = false;

        if (selectedMode == GameMode.NORMAL) {
            if (floorNum > bestFloorNormal) {
                bestFloorNormal = floorNum;
                changed = true;
            }
        } else if (selectedMode == GameMode.ASCENSION) {
            if (floorNum > bestFloorAscension[ascensionLevel]) {
                bestFloorAscension[ascensionLevel] = floorNum;
                changed = true;
            }
            if (ascensionLevel == maxAscensionUnlocked
                    && maxAscensionUnlocked < MAX_ASCENSION
                    && (floorNum >= 6 || bossKillsThisRun >= 2)) {
                maxAscensionUnlocked++;
                unlockedNewAsc = true;
                changed = true;
            }
        } else if (selectedMode == GameMode.BOSS_RUSH) {
            if (bossKillsThisRun > bestBossesBossRush) {
                bestBossesBossRush = bossKillsThisRun;
                changed = true;
            }
        }

        if (changed) save();
        return unlockedNewAsc;
    }

    public void openSelector() {
        selectorOpen = true;
        editingSeed = false;
        hoveredCardIdx = -1;
        statusMsg = "";
        statusTimer = 0.0;
    }

    public void closeSelector() {
        selectorOpen = false;
        editingSeed = false;
        save();
    }

    public void update(double dt) {
        blinkTimer += dt;
        if (statusTimer > 0) statusTimer = Math.max(0.0, statusTimer - dt);
    }

    public void handleMouseMove(int mx, int my) {
        if (!selectorOpen) return;
        hoveredCardIdx = -1;
        for (int i = 0; i < modeCards.length; i++) {
            if (modeCards[i].contains(mx, my)) {
                hoveredCardIdx = i;
                break;
            }
        }
    }

    public boolean handleMouseClick(int mx, int my) {
        if (!selectorOpen) return false;

        // Botones < y > de Ascensión (se comprueban antes que la tarjeta)
        if (ascMinusBtn.contains(mx, my)) {
            selectedMode = GameMode.ASCENSION;
            changeAscension(-1);
            return true;
        }
        if (ascPlusBtn.contains(mx, my)) {
            selectedMode = GameMode.ASCENSION;
            changeAscension(1);
            return true;
        }

        // Tarjetas de modo
        GameMode[] modes = GameMode.values();
        for (int i = 0; i < modeCards.length; i++) {
            if (modeCards[i].contains(mx, my)) {
                selectedMode = modes[i];
                editingSeed = false;
                save();
                showStatus("Modo seleccionado: " + selectedMode.displayName, selectedMode.accent);
                return true;
            }
        }

        // Campo de texto de semilla
        if (seedFieldRect.contains(mx, my)) {
            editingSeed = true;
            showStatus("Escribe hasta " + MAX_SEED_LEN + " letras/números (ENTER para fijar).",
                new Color(195, 225, 255));
            return true;
        }
        editingSeed = false;

        if (seedRandomBtn.contains(mx, my)) {
            seedInput = generateRandomSeedCode();
            showStatus("Semilla aleatoria generada: #" + seedInput, new Color(115, 255, 178));
            return true;
        }
        if (seedLastBtn.contains(mx, my)) {
            if (!lastRunSeedCode.isEmpty()) {
                seedInput = lastRunSeedCode;
                showStatus("Cargada última semilla: #" + seedInput, new Color(255, 214, 96));
            } else {
                showStatus("Aún no hay una partida previa guardada.", new Color(255, 118, 132));
            }
            return true;
        }
        if (seedClearBtn.contains(mx, my)) {
            seedInput = "";
            showStatus("Semilla limpiada (será aleatoria al empezar).", new Color(205, 200, 225));
            return true;
        }
        if (doneBtn.contains(mx, my)) {
            closeSelector();
            return true;
        }
        return true;
    }

    public boolean handleKeyPress(int keyCode) {
        if (!selectorOpen) return false;

        if (editingSeed) {
            if (keyCode == KeyEvent.VK_BACK_SPACE && !seedInput.isEmpty()) {
                seedInput = seedInput.substring(0, seedInput.length() - 1);
                return true;
            }
            if (keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_ESCAPE) {
                editingSeed = false;
                if (!seedInput.isEmpty()) {
                    showStatus("Semilla fijada: #" + seedInput, new Color(115, 255, 178));
                }
                return true;
            }
            return true; // evita que teclas W/A/S/D cambien de modo mientras se escribe
        }

        if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_ENTER) {
            closeSelector();
            return true;
        }
        GameMode[] modes = GameMode.values();
        if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
            int next = (selectedMode.ordinal() - 1 + modes.length) % modes.length;
            selectedMode = modes[next];
            save();
            return true;
        }
        if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
            int next = (selectedMode.ordinal() + 1) % modes.length;
            selectedMode = modes[next];
            save();
            return true;
        }
        if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_W) {
            if (selectedMode == GameMode.ASCENSION) changeAscension(1);
            return true;
        }
        if (keyCode == KeyEvent.VK_DOWN || keyCode == KeyEvent.VK_S) {
            if (selectedMode == GameMode.ASCENSION) changeAscension(-1);
            return true;
        }
        if (keyCode >= KeyEvent.VK_1 && keyCode <= KeyEvent.VK_3) {
            selectedMode = modes[keyCode - KeyEvent.VK_1];
            save();
            return true;
        }
        return true;
    }

    public boolean handleKeyTyped(char ch) {
        if (!selectorOpen || !editingSeed) return false;
        char upper = Character.toUpperCase(ch);
        boolean valid = (upper >= 'A' && upper <= 'Z') || (upper >= '0' && upper <= '9') || upper == '-';
        if (valid && seedInput.length() < MAX_SEED_LEN) {
            seedInput += upper;
        }
        return true;
    }

    private void changeAscension(int delta) {
        int next = ascensionLevel + delta;
        if (next < 1) return;
        if (next > maxAscensionUnlocked) {
            showStatus("Desbloquea A" + next + " llegando al piso 6 o venciendo 2 jefes en A"
                + maxAscensionUnlocked + ".", new Color(255, 198, 86));
            return;
        }
        ascensionLevel = next;
        save();
        showStatus("Ascensión fijada en A" + ascensionLevel, GameMode.ASCENSION.accent);
    }

    public void renderOverlay(Graphics2D g, double animTime) {
        if (!selectorOpen) return;

        g.setColor(new Color(12, 10, 22, 236));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Título
        g.setFont(new Font("Monospaced", Font.BOLD, 30));
        drawCentered(g, "MODOS DE JUEGO Y SEMILLA", WIDTH / 2, 66, new Color(255, 214, 96));
        g.setFont(new Font("Monospaced", Font.PLAIN, 13));
        drawCentered(g, "Elige dificultad con [1-3] o [A/D] • Sube Ascensión con [W/S]",
            WIDTH / 2, 92, new Color(208, 202, 228));

        // 3 tarjetas de modo
        GameMode[] modes = GameMode.values();
        for (int i = 0; i < modes.length; i++) {
            GameMode gm = modes[i];
            Rectangle r = modeCards[i];
            boolean selected = (selectedMode == gm);
            boolean hovered = (hoveredCardIdx == i);

            g.setColor(selected ? new Color(40, 32, 60, 248)
                : (hovered ? new Color(32, 26, 48, 240) : new Color(22, 19, 34, 232)));
            g.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);

            g.setColor(selected ? gm.accent
                : new Color(gm.accent.getRed(), gm.accent.getGreen(), gm.accent.getBlue(), hovered ? 190 : 100));
            g.setStroke(new BasicStroke(selected ? 3.2f : 1.6f));
            g.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14);
            g.setStroke(new BasicStroke(1f));

            // Etiqueta de tecla y estado
            g.setFont(new Font("Monospaced", Font.BOLD, 11));
            g.setColor(new Color(195, 190, 218));
            g.drawString("[" + (i + 1) + "]", r.x + 12, r.y + 22);
            if (selected) {
                String sel = "ACTIVO";
                int sw = g.getFontMetrics().stringWidth(sel);
                g.setColor(gm.accent);
                g.drawString(sel, r.x + r.width - sw - 12, r.y + 22);
            }

            // Nombre
            g.setFont(new Font("Monospaced", Font.BOLD, 20));
            drawCentered(g, gm.displayName.toUpperCase(), r.x + r.width / 2, r.y + 56,
                selected ? gm.accent : Color.WHITE);

            // Descripción
            g.setFont(new Font("Monospaced", Font.PLAIN, 12));
            drawWrapped(g, gm.desc, r.x + 16, r.y + 84, r.width - 32, 17, new Color(222, 218, 236));

            // Récord inferior
            g.setFont(new Font("Monospaced", Font.BOLD, 12));
            String rec = getRecordText(gm);
            if (gm == GameMode.ASCENSION) {
                drawCentered(g, rec, r.x + r.width / 2, r.y + 146, new Color(255, 216, 132));
                drawAscensionStepper(g);
            } else {
                drawCentered(g, rec, r.x + r.width / 2, r.y + 186, new Color(255, 216, 132));
            }
        }

        // Panel de modificadores activos del modo seleccionado
        g.setColor(new Color(24, 20, 38, 235));
        g.fillRoundRect(66, 348, 868, 62, 12, 12);
        g.setColor(selectedMode.accent);
        g.drawRoundRect(66, 348, 868, 62, 12, 12);

        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        drawCentered(g, "MODIFICADORES ACTIVOS: " + getShortModeLabel().toUpperCase(),
            WIDTH / 2, 370, selectedMode.accent);

        String statsLine = String.format(Locale.US,
            "HP enem. x%.2f   •   Vel. x%.2f   •   Daño x%.2f   •   Oro x%.2f   •   Suerte +%d%%   •   Punt. x%.2f",
            getEnemyHpMult(), getEnemySpeedMult(), getEnemyDmgMult(),
            getGoldMult(), (int) Math.round(getLuckBonus() * 100), getScoreMult());
        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        drawCentered(g, statsLine, WIDTH / 2, 395, Color.WHITE);

        // Panel de semilla reproducible
        g.setColor(new Color(24, 20, 38, 235));
        g.fillRoundRect(66, 428, 868, 70, 12, 12);
        g.setColor(editingSeed ? new Color(115, 225, 255) : new Color(112, 102, 148));
        g.setStroke(new BasicStroke(editingSeed ? 2.4f : 1.5f));
        g.drawRoundRect(66, 428, 868, 70, 12, 12);
        g.setStroke(new BasicStroke(1f));

        g.setFont(new Font("Monospaced", Font.BOLD, 14));
        g.setColor(new Color(224, 220, 240));
        g.drawString("SEMILLA (opcional):", 82, 467);

        // Caja de texto
        g.setColor(editingSeed ? new Color(18, 26, 42) : new Color(14, 12, 24));
        g.fillRoundRect(seedFieldRect.x, seedFieldRect.y, seedFieldRect.width, seedFieldRect.height, 8, 8);
        g.setColor(editingSeed ? new Color(115, 225, 255) : new Color(138, 128, 168));
        g.drawRoundRect(seedFieldRect.x, seedFieldRect.y, seedFieldRect.width, seedFieldRect.height, 8, 8);

        g.setFont(new Font("Monospaced", Font.BOLD, 15));
        String shown = seedInput.isEmpty() ? "(aleatoria)" : seedInput;
        Color textCol = seedInput.isEmpty() ? new Color(138, 134, 162) : new Color(115, 255, 196);
        g.setColor(textCol);
        int textX = seedFieldRect.x + 14;
        g.drawString(shown, textX, seedFieldRect.y + 24);
        if (editingSeed && ((int) (blinkTimer * 2.5) % 2 == 0)) {
            int cx = seedInput.isEmpty() ? textX : (textX + g.getFontMetrics().stringWidth(seedInput) + 2);
            g.setColor(Color.WHITE);
            g.fillRect(cx, seedFieldRect.y + 8, 2, 20);
        }

        drawSmallButton(g, seedRandomBtn, "AZAR", new Color(92, 238, 158));
        drawSmallButton(g, seedLastBtn, "ÚLTIMA", new Color(255, 208, 82));
        drawSmallButton(g, seedClearBtn, "LIMPIAR", new Color(210, 120, 148));

        // Mensaje de estado
        if (statusTimer > 0 && !statusMsg.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.BOLD, 13));
            drawCentered(g, statusMsg, WIDTH / 2, 526, statusColor);
        }

        // Botón confirmar / volver
        g.setColor(new Color(42, 34, 62));
        g.fillRoundRect(doneBtn.x, doneBtn.y, doneBtn.width, doneBtn.height, 10, 10);
        g.setColor(selectedMode.accent);
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(doneBtn.x, doneBtn.y, doneBtn.width, doneBtn.height, 10, 10);
        g.setStroke(new BasicStroke(1f));
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        drawCentered(g, "LISTO Y VOLVER [ENTER / ESC]",
            doneBtn.x + doneBtn.width / 2, doneBtn.y + 27, Color.WHITE);
    }

    private void drawAscensionStepper(Graphics2D g) {
        drawSmallButton(g, ascMinusBtn, "<", ascensionLevel > 1 ? GameMode.ASCENSION.accent : Color.GRAY);
        drawSmallButton(g, ascPlusBtn, ">",
            ascensionLevel < maxAscensionUnlocked ? GameMode.ASCENSION.accent : Color.GRAY);

        g.setFont(new Font("Monospaced", Font.BOLD, 15));
        String lvlTxt = "NV. A" + ascensionLevel + " / A" + maxAscensionUnlocked;
        drawCentered(g, lvlTxt, (ascMinusBtn.x + ascPlusBtn.x + ascPlusBtn.width) / 2,
            ascMinusBtn.y + 21, Color.WHITE);
    }

    private void drawSmallButton(Graphics2D g, Rectangle r, String label, Color accent) {
        g.setColor(new Color(34, 28, 50));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setColor(accent);
        g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        drawCentered(g, label, r.x + r.width / 2, r.y + r.height / 2 + 5, accent);
    }

    public void drawModeHudBadge(Graphics2D g, int x, int y) {
        String txt = getShortModeLabel() + " • #" + activeSeedCode;
        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        int w = g.getFontMetrics().stringWidth(txt) + 14;
        g.setColor(new Color(18, 16, 30, 215));
        g.fillRoundRect(x, y, w, 19, 6, 6);
        g.setColor(selectedMode.accent);
        g.drawRoundRect(x, y, w, 19, 6, 6);
        g.drawString(txt, x + 7, y + 13);
    }

    private String getRecordText(GameMode gm) {
        switch (gm) {
            case ASCENSION:
                return "Mejor A" + ascensionLevel + ": Piso " + bestFloorAscension[ascensionLevel];
            case BOSS_RUSH:
                return "Récord: " + bestBossesBossRush + " jefes";
            default:
                return "Mejor: Piso " + bestFloorNormal;
        }
    }

    public String getShortModeLabel() {
        return (selectedMode == GameMode.ASCENSION)
            ? ("ASC-" + ascensionLevel)
            : selectedMode.shortTag;
    }

    private void showStatus(String msg, Color col) {
        this.statusMsg = msg;
        this.statusColor = col;
        this.statusTimer = 2.2;
    }

    private String generateRandomSeedCode() {
        Random r = new Random();
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(SEED_ALPHABET.charAt(r.nextInt(SEED_ALPHABET.length())));
        }
        return sb.toString();
    }

    private String sanitizeSeedText(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length() && sb.length() < MAX_SEED_LEN; i++) {
            char c = Character.toUpperCase(raw.charAt(i));
            if ((c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '-') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private long fnv1a64(String input) {
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < input.length(); i++) {
            hash ^= input.charAt(i);
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    private long splitMix64(long z) {
        z += 0x9e3779b97f4a7c15L;
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    private GameMode parseMode(String raw) {
        for (GameMode m : GameMode.values()) {
            if (m.name().equalsIgnoreCase(raw)) return m;
        }
        return GameMode.NORMAL;
    }

    private int parseInt(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private void drawCentered(Graphics2D g, String text, int cx, int y, Color col) {
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.setColor(Color.BLACK);
        g.drawString(text, x + 1, y + 1);
        g.setColor(col);
        g.drawString(text, x, y);
    }

    private void drawWrapped(Graphics2D g, String text, int x, int y,
                             int maxWidth, int lineHeight, Color col) {
        g.setColor(col);
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int cy = y;
        for (String w : words) {
            String cand = (line.length() == 0) ? w : (line + " " + w);
            if (fm.stringWidth(cand) > maxWidth && line.length() > 0) {
                g.drawString(line.toString(), x, cy);
                line = new StringBuilder(w);
                cy += lineHeight;
            } else {
                line = new StringBuilder(cand);
            }
        }
        if (line.length() > 0) g.drawString(line.toString(), x, cy);
    }

    public GameMode getSelectedMode() { return selectedMode; }
    public int getAscensionLevel() { return ascensionLevel; }
    public int getMaxAscensionUnlocked() { return maxAscensionUnlocked; }
    public String getActiveSeedCode() { return activeSeedCode; }
    public long getActiveSeed() { return activeSeed; }
    public boolean isCustomSeedUsed() { return customSeedUsed; }
    public boolean isSelectorOpen() { return selectorOpen; }
    public boolean isEditingSeed() { return editingSeed; }
}