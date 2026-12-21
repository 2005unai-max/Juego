package cryptclimber.systems;

import static cryptclimber.config.GameConfig.MIN_ATTACK_INTERVAL;
import cryptclimber.core.SaveData;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Player;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Stroke;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

public class HeroClassSystem {

    private static final String CLASS_FILE = "crypt_climber_classes.txt";
    private static final double MAX_CRIT_CHANCE = 0.85;
    private static final double MIN_DASH_COOLDOWN = 0.24;

    public enum HeroClass {
        KNIGHT(
            "Caballero",
            "Égida de Hierro",
            "+25 HP máx, +0.15 HP/s y escudo que absorbe 1 golpe por piso.",
            0, "Inicial",
            new Color(115, 195, 255)
        ),
        ROGUE(
            "Pícaro",
            "Paso Sombrío",
            "+10% crítico, +0.15x daño crít., +35 vel., dash -0.12s (-15 HP).",
            140, "Piso 3 o 40 bajas",
            new Color(92, 238, 145)
        ),
        PYROMANCER(
            "Piromante",
            "Sangre Ígnea",
            "Empieza con quemadura (+1.5/piso) y +8% bono daño (-10 HP).",
            260, "Piso 5 o combo x8",
            new Color(255, 130, 48)
        ),
        ARCANIST(
            "Arcanista",
            "Flujo Astral",
            "-12% recarga de arma, +1 salto aéreo, +1 perf. y +10% oro.",
            420, "Piso 6, 1 jefe o 150 bajas",
            new Color(196, 102, 255)
        );

        public final String displayName;
        public final String passiveName;
        public final String desc;
        public final int goldUnlockCost;
        public final String unlockHint;
        public final Color accent;

        HeroClass(String displayName, String passiveName, String desc,
                  int goldUnlockCost, String unlockHint, Color accent) {
            this.displayName = displayName;
            this.passiveName = passiveName;
            this.desc = desc;
            this.goldUnlockCost = goldUnlockCost;
            this.unlockHint = unlockHint;
            this.accent = accent;
        }
    }

    private final Set<HeroClass> unlocked = EnumSet.of(HeroClass.KNIGHT);
    private HeroClass selected = HeroClass.KNIGHT;

    // Estado en partida
    private boolean floorShieldActive = false;
    private double shieldBreakAnim = 0.0;

    public void load() {
        File f = new File(CLASS_FILE);
        if (!f.exists()) return;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            unlocked.clear();
            unlocked.add(HeroClass.KNIGHT);

            String rawUnlocked = p.getProperty("unlocked", "");
            if (!rawUnlocked.trim().isEmpty()) {
                for (String token : rawUnlocked.split(",")) {
                    HeroClass c = parseClass(token.trim());
                    if (c != null) unlocked.add(c);
                }
            }
            HeroClass savedSel = parseClass(p.getProperty("selected", ""));
            if (savedSel != null && unlocked.contains(savedSel)) {
                selected = savedSel;
            }
        } catch (IOException ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("selected", selected.name());
        StringBuilder sb = new StringBuilder();
        for (HeroClass c : unlocked) {
            if (sb.length() > 0) sb.append(",");
            sb.append(c.name());
        }
        p.setProperty("unlocked", sb.toString());
        try (FileOutputStream out = new FileOutputStream(CLASS_FILE)) {
            p.store(out, "Crypt Climber Hero Classes");
        } catch (IOException ignored) {
        }
    }

    /**
     * Comprueba desbloqueos automáticos según progreso acumulado.
     */
    public List<HeroClass> checkAutoUnlocks(SaveData save, int bossKills) {
        List<HeroClass> newly = new ArrayList<>();
        if (save == null) return newly;

        if (!unlocked.contains(HeroClass.ROGUE)
                && (save.maxFloor >= 3 || save.totalKills >= 40)) {
            unlocked.add(HeroClass.ROGUE);
            newly.add(HeroClass.ROGUE);
        }
        if (!unlocked.contains(HeroClass.PYROMANCER)
                && (save.maxFloor >= 5 || save.bestCombo >= 8)) {
            unlocked.add(HeroClass.PYROMANCER);
            newly.add(HeroClass.PYROMANCER);
        }
        if (!unlocked.contains(HeroClass.ARCANIST)
                && (save.maxFloor >= 6 || bossKills >= 1 || save.totalKills >= 150)) {
            unlocked.add(HeroClass.ARCANIST);
            newly.add(HeroClass.ARCANIST);
        }
        if (!newly.isEmpty()) save();
        return newly;
    }

    public boolean unlockWithGold(HeroClass heroClass, SaveData save) {
        if (heroClass == null || save == null || unlocked.contains(heroClass)) return false;
        if (save.bankGold < heroClass.goldUnlockCost) return false;
        save.bankGold -= heroClass.goldUnlockCost;
        unlocked.add(heroClass);
        save.save();
        save();
        return true;
    }

    public boolean selectClass(HeroClass heroClass) {
        if (heroClass == null || !unlocked.contains(heroClass)) return false;
        boolean changed = (selected != heroClass);
        selected = heroClass;
        save();
        return changed;
    }

    public HeroClass cycleClass(int dir) {
        HeroClass[] values = HeroClass.values();
        int idx = selected.ordinal();
        for (int step = 1; step <= values.length; step++) {
            int next = (idx + dir * step + values.length * 2) % values.length;
            if (unlocked.contains(values[next])) {
                selected = values[next];
                save();
                break;
            }
        }
        return selected;
    }

    /**
     * Aplica las bonificaciones y penalizaciones de la clase al inicio de la partida.
     * Llamar después de player.resetForRun(save) y weaponSystem.applyBaseStats(...).
     */
    public void applyToPlayer(Player player) {
        if (player == null) return;
        floorShieldActive = false;
        shieldBreakAnim = 0.0;

        switch (selected) {
            case KNIGHT:
                player.maxHp += 25;
                player.hp = player.maxHp;
                player.hpRegen += 0.15;
                floorShieldActive = true;
                break;
            case ROGUE:
                player.maxHp = Math.max(60, player.maxHp - 15);
                player.hp = player.maxHp;
                player.critChance = Math.min(MAX_CRIT_CHANCE, player.critChance + 0.10);
                player.addCritMult(0.15);
                player.playerSpeed += 35;
                player.dashMaxCooldown = Math.min(player.dashMaxCooldown,
                    Math.max(MIN_DASH_COOLDOWN, player.dashMaxCooldown - 0.12));
                break;
            case PYROMANCER:
                player.maxHp = Math.max(60, player.maxHp - 10);
                player.hp = player.maxHp;
                player.fireBlade = true;
                player.burnDamage = Math.max(player.burnDamage, 8);
                player.addWeaponDamageBonus(0.08);
                break;
            case ARCANIST:
                player.attackInterval = Math.min(player.attackInterval,
                    Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * 0.88));
                player.maxJumps++;
                player.boltPierce++;
                player.runGoldBonus += 0.10;
                break;
        }
    }

    /**
     * Restaura el escudo del Caballero y escala la quemadura del Piromante al entrar a un piso.
     */
    public void onFloorStart(Player player, int floorNum) {
        if (selected == HeroClass.KNIGHT) {
            floorShieldActive = true;
            shieldBreakAnim = 0.0;
        } else if (selected == HeroClass.PYROMANCER && player != null) {
            player.fireBlade = true;
            player.burnDamage = Math.max(player.burnDamage, 8 + (Math.max(1, floorNum) - 1) * 1.5);
        }
    }

    public void update(double dt) {
        if (shieldBreakAnim > 0) {
            shieldBreakAnim = Math.max(0.0, shieldBreakAnim - dt);
        }
    }

    /**
     * Llamar al principio de hurtPlayer(...). Si devuelve true, el golpe ha sido bloqueado.
     */
    public boolean tryAbsorbHit(Player player, List<FloatingText> texts) {
        if (!floorShieldActive || player == null) return false;
        floorShieldActive = false;
        shieldBreakAnim = 0.45;
        player.invulnTimer = 0.85;
        if (texts != null) {
            texts.add(new FloatingText(player.px - 10, player.py - 16,
                "¡ESCUDO!", selected.accent, 0.95));
        }
        return true;
    }

    /**
     * Permite que una reliquia, oferta del Mercader o habilidad reactive el escudo del piso.
     */
    public void grantFloorShield() {
        floorShieldActive = true;
        shieldBreakAnim = 0.0;
    }

    /**
     * Dibuja el aura visual de la clase (escudo del piso, chispas ígneas, etc.).
     */
    public void drawPlayerAura(Graphics2D g, Player player, double animTime) {
        if (player == null) return;
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;

        Stroke oldStroke = g.getStroke();
        try {
            if (floorShieldActive) {
                int pulse = (int) (Math.sin(animTime * 6) * 3);
                int r = 27 + pulse;
                g.setColor(new Color(selected.accent.getRed(), selected.accent.getGreen(), selected.accent.getBlue(), 45));
                g.fillOval((int) (cx - r), (int) (cy - r), r * 2, r * 2);
                g.setColor(new Color(selected.accent.getRed(), selected.accent.getGreen(), selected.accent.getBlue(), 195));
                g.setStroke(new BasicStroke(2.2f));
                g.drawOval((int) (cx - r), (int) (cy - r), r * 2, r * 2);
            } else if (shieldBreakAnim > 0) {
                float prog = (float) (shieldBreakAnim / 0.45);
                int r = (int) (26 + (1.0 - prog) * 28);
                int alpha = (int) (220 * prog);
                g.setColor(new Color(180, 230, 255, alpha));
                g.setStroke(new BasicStroke(2.5f));
                g.drawOval((int) (cx - r), (int) (cy - r), r * 2, r * 2);
            }
        } finally {
            g.setStroke(oldStroke);
        }

        // Partículas sutiles orbitales propias de cada clase
        if (selected == HeroClass.PYROMANCER || selected == HeroClass.ARCANIST) {
            Color c = selected.accent;
            for (int i = 0; i < 2; i++) {
                double a = animTime * (selected == HeroClass.PYROMANCER ? 3.2 : 2.2) + i * Math.PI;
                int px = (int) (cx + Math.cos(a) * 22);
                int py = (int) (cy + Math.sin(a * 1.3) * 14);
                g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 165));
                g.fillRect(px - 2, py - 2, 4, 4);
            }
        }
    }

    public void drawClassHudBadge(Graphics2D g, int x, int y) {
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        String label = selected.displayName.toUpperCase(Locale.ROOT);
        if (selected == HeroClass.KNIGHT || floorShieldActive) {
            label += floorShieldActive ? " • ESC" : " • ---";
        }
        int w = Math.max(112, 24 + g.getFontMetrics().stringWidth(label) + 12);
        int h = 24;

        g.setColor(new Color(20, 18, 32, 215));
        g.fillRoundRect(x, y, w, h, 7, 7);
        g.setColor(selected.accent);
        g.drawRoundRect(x, y, w, h, 7, 7);

        drawClassEmblem(g, selected, x + 4, y + 4, 16);

        g.setColor(Color.WHITE);
        g.drawString(label, x + 24, y + 16);
    }

    public static void drawClassEmblem(Graphics2D g, HeroClass hc, int x, int y, int size) {
        int cx = x + size / 2;
        int cy = y + size / 2;
        g.setColor(hc.accent);
        switch (hc) {
            case KNIGHT: {
                Polygon shield = new Polygon(
                    new int[]{x + 2, x + size - 2, x + size - 2, cx, x + 2},
                    new int[]{y + 2, y + 2, cy + 2, y + size - 1, cy + 2},
                    5
                );
                g.fillPolygon(shield);
                g.setColor(Color.WHITE);
                g.drawPolygon(shield);
                break;
            }
            case ROGUE: {
                Polygon blade = new Polygon(
                    new int[]{x + size - 2, cx + 1, x + 3, cx - 2},
                    new int[]{y + 2, cy + 3, y + size - 2, cy - 1},
                    4
                );
                g.fillPolygon(blade);
                g.setColor(Color.WHITE);
                g.drawPolygon(blade);
                break;
            }
            case PYROMANCER: {
                Polygon flame = new Polygon(
                    new int[]{cx, x + size - 2, cx + 2, cx, x + 2},
                    new int[]{y + 1, cy + 3, y + size - 2, y + size - 4, cy + 3},
                    5
                );
                g.fillPolygon(flame);
                g.setColor(new Color(255, 240, 140));
                g.fillOval(cx - 2, cy, 4, 4);
                break;
            }
            case ARCANIST: {
                Polygon diamond = new Polygon(
                    new int[]{cx, x + size - 2, cx, x + 2},
                    new int[]{y + 1, cy, y + size - 1, cy},
                    4
                );
                g.fillPolygon(diamond);
                g.setColor(Color.WHITE);
                g.drawPolygon(diamond);
                break;
            }
        }
    }

    public HeroClass getSelected() { return selected; }
    public boolean isUnlocked(HeroClass hc) { return unlocked.contains(hc); }
    public boolean hasFloorShield() { return floorShieldActive; }

    private HeroClass parseClass(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        for (HeroClass c : HeroClass.values()) {
            if (c.name().equalsIgnoreCase(raw)) return c;
        }
        return null;
    }
}