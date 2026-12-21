package cryptclimber.systems;

import static cryptclimber.config.GameConfig.MAX_WEAPON_LEVEL;
import static cryptclimber.config.GameConfig.MIN_ATTACK_INTERVAL;
import cryptclimber.config.GameConfig.Rarity;
import cryptclimber.config.GameConfig.WeaponType;
import cryptclimber.core.SaveData;
import cryptclimber.model.Enemy;
import cryptclimber.model.Player;
import cryptclimber.model.Projectiles.EnemyOrb;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Stroke;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

public class WeaponSystem {

    private static final String WEAPON_FILE = "crypt_climber_weapons.txt";
    private static final double MAX_CRIT_CHANCE = 0.85;

    public enum WeaponKind {
        SWORD(
            "Espada 360°",
            "Corte circular automático a tu alrededor.",
            WeaponType.SWORD, 1.0, 24, 4, 0, "Inicial",
            new Color(115, 225, 255)
        ),
        CROSSBOW(
            "Ballesta Arcana",
            "Dispara virotes arcanos al enemigo más cercano.",
            WeaponType.RANGED, 2.0, 32, 5, 0, "Inicial",
            new Color(90, 255, 210)
        ),
        SPEAR(
            "Lanza Astral",
            "Estocada larga que perfora a todos en línea recta.",
            WeaponType.SWORD, 0.88, 26, 4, 150, "Piso 2 o 25 bajas",
            new Color(255, 196, 82)
        ),
        ORBS(
            "Orbes Orbitales",
            "Esferas giratorias que dañan y bloquean proyectiles.",
            WeaponType.RANGED, 0.62, 16, 2, 280, "Piso 4 o 80 bajas",
            new Color(196, 118, 255)
        );

        public final String displayName;
        public final String desc;
        public final WeaponType legacyType;
        public final double baseInterval;
        public final double baseDamage;
        public final double dmgPerUpgrade;
        public final int goldUnlockCost;
        public final String unlockHint;
        public final Color accent;

        WeaponKind(String displayName, String desc, WeaponType legacyType,
                   double baseInterval, double baseDamage, double dmgPerUpgrade,
                   int goldUnlockCost, String unlockHint, Color accent) {
            this.displayName = displayName;
            this.desc = desc;
            this.legacyType = legacyType;
            this.baseInterval = baseInterval;
            this.baseDamage = baseDamage;
            this.dmgPerUpgrade = dmgPerUpgrade;
            this.goldUnlockCost = goldUnlockCost;
            this.unlockHint = unlockHint;
            this.accent = accent;
        }
    }

    @FunctionalInterface
    public interface HitCallback {
        void onHitEnemy(Enemy target, double damage, Color color,
                        double knockX, double knockY, boolean applyBurn);
    }

    @FunctionalInterface
    public interface OrbBlockCallback {
        void onOrbBlocked(double x, double y);
    }

    private static class ThrustEffect {
        final double x1, y1, angle, length, halfWidth, maxLife;
        double life;
        final Color color;
        final boolean burning;

        ThrustEffect(double x1, double y1, double angle, double length, double halfWidth,
                     double maxLife, Color color, boolean burning) {
            this.x1 = x1;
            this.y1 = y1;
            this.angle = angle;
            this.length = length;
            this.halfWidth = halfWidth;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
            this.burning = burning;
        }
    }

    private static class OrbBurst {
        final double x, y, maxLife;
        double life;
        final Color color;

        OrbBurst(double x, double y, double maxLife, Color color) {
            this.x = x;
            this.y = y;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
        }
    }

    private final Set<WeaponKind> unlocked = EnumSet.of(WeaponKind.SWORD, WeaponKind.CROSSBOW);
    private WeaponKind selected = WeaponKind.SWORD;

    private final List<ThrustEffect> activeThrusts = new ArrayList<>();
    private final List<OrbBurst> blockBursts = new ArrayList<>();
    private final Map<Enemy, Double> orbHitCooldowns = new IdentityHashMap<>();
    private double orbitAngle = 0.0;
    private int blockedProjectiles = 0;

    public void load(SaveData save) {
        if (save != null && save.selectedWeapon == WeaponType.RANGED) {
            selected = WeaponKind.CROSSBOW;
        } else {
            selected = WeaponKind.SWORD;
        }

        File f = new File(WEAPON_FILE);
        if (f.exists()) {
            Properties p = new Properties();
            try (FileInputStream in = new FileInputStream(f)) {
                p.load(in);
                unlocked.clear();
                unlocked.add(WeaponKind.SWORD);
                unlocked.add(WeaponKind.CROSSBOW);

                String rawUnlocked = p.getProperty("unlocked", "");
                if (!rawUnlocked.trim().isEmpty()) {
                    for (String token : rawUnlocked.split(",")) {
                        WeaponKind k = parseKind(token.trim());
                        if (k != null) unlocked.add(k);
                    }
                }

                WeaponKind savedSel = parseKind(p.getProperty("selected", ""));
                if (savedSel != null && unlocked.contains(savedSel)) {
                    selected = savedSel;
                    if (save != null) save.selectedWeapon = selected.legacyType;
                }
            } catch (IOException ignored) {
            }
        }

        if (save != null) {
            save.setActiveWeaponKey(selected.name());
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("selected", selected.name());
        StringBuilder sb = new StringBuilder();
        for (WeaponKind k : unlocked) {
            if (sb.length() > 0) sb.append(",");
            sb.append(k.name());
        }
        p.setProperty("unlocked", sb.toString());
        try (FileOutputStream out = new FileOutputStream(WEAPON_FILE)) {
            p.store(out, "Crypt Climber Extended Weapons");
        } catch (IOException ignored) {
        }
    }

    /**
     * Desbloquea armas nuevas automáticamente por hitos de partida.
     * Devuelve la lista de armas recién desbloqueadas.
     */
    public List<WeaponKind> checkAutoUnlocks(SaveData save) {
        List<WeaponKind> newly = new ArrayList<>();
        if (save == null) return newly;

        if (!unlocked.contains(WeaponKind.SPEAR)
                && (save.maxFloor >= 2 || save.totalKills >= 25)) {
            unlocked.add(WeaponKind.SPEAR);
            newly.add(WeaponKind.SPEAR);
        }
        if (!unlocked.contains(WeaponKind.ORBS)
                && (save.maxFloor >= 4 || save.totalKills >= 80)) {
            unlocked.add(WeaponKind.ORBS);
            newly.add(WeaponKind.ORBS);
        }
        if (!newly.isEmpty()) save();
        return newly;
    }

    public boolean unlockWithGold(WeaponKind kind, SaveData save) {
        if (kind == null || save == null || unlocked.contains(kind)) return false;
        if (save.bankGold < kind.goldUnlockCost) return false;
        save.bankGold -= kind.goldUnlockCost;
        unlocked.add(kind);
        save.save();
        save();
        return true;
    }

    public boolean selectWeapon(WeaponKind kind, SaveData save) {
        if (kind == null || !unlocked.contains(kind)) return false;
        boolean changed = (selected != kind);
        selected = kind;
        if (save != null) {
            boolean keyChanged = !kind.name().equalsIgnoreCase(save.getActiveWeaponKey());
            save.setActiveWeaponKey(kind.name());
            boolean typeChanged = save.setWeapon(kind.legacyType);
            // setWeapon() solo guarda si cambia WeaponType; persiste también si solo cambia activeWeaponKey (p.ej. SWORD <-> SPEAR).
            if (keyChanged && !typeChanged) {
                save.save();
            }
        }
        save();
        return changed;
    }

    public WeaponKind cycleWeapon(int dir, SaveData save) {
        WeaponKind[] values = WeaponKind.values();
        int idx = selected.ordinal();
        for (int step = 1; step <= values.length; step++) {
            int next = (idx + dir * step + values.length * 2) % values.length;
            if (unlocked.contains(values[next])) {
                selectWeapon(values[next], save);
                break;
            }
        }
        return selected;
    }

    public void resetForRun() {
        activeThrusts.clear();
        blockBursts.clear();
        orbHitCooldowns.clear();
        orbitAngle = 0.0;
        blockedProjectiles = 0;
    }

    /**
     * Ajusta las estadísticas base tras llamar a player.resetForRun(save).
     */
    public void applyBaseStats(Player player, SaveData save) {
        if (player == null || save == null) return;
        String prevKey = save.getActiveWeaponKey();
        String newKey = selected.name();
        if (!newKey.equalsIgnoreCase(prevKey)) {
            int prevCritLvl = save.getWeaponCritLevel(prevKey);
            int newCritLvl = save.getWeaponCritLevel(newKey);
            save.setActiveWeaponKey(newKey);
            player.critChance = Math.max(0.0, Math.min(MAX_CRIT_CHANCE,
                player.critChance + (newCritLvl - prevCritLvl) * 0.05));
        }

        player.setBaseWeaponDamage(getBaseDamage(selected, save));
        player.attackInterval = selected.baseInterval;
        if (selected == WeaponKind.SPEAR) {
            player.swordRange = getSpearLength(player, save);
        }
    }

    public double getBaseDamage(WeaponKind kind, SaveData save) {
        WeaponKind wk = (kind != null) ? kind : selected;
        int lvlDmg = (save != null) ? save.getWeaponDmgLevel(wk.name()) : 0;
        return wk.baseDamage + lvlDmg * wk.dmgPerUpgrade;
    }

    public String getWeaponFullName(Player player) {
        if (selected == WeaponKind.SWORD || selected == WeaponKind.CROSSBOW) {
            return player.getWeaponFullName(selected.legacyType);
        }
        Rarity wr = player.getWeaponRarity();
        String adj;
        if (wr == Rarity.COMMON) adj = (selected == WeaponKind.SPEAR) ? "de Hierro" : "Básicos";
        else if (wr == Rarity.UNCOMMON) adj = (selected == WeaponKind.SPEAR) ? "Reforzada" : "Reforzados";
        else if (wr == Rarity.RARE) adj = (selected == WeaponKind.SPEAR) ? "Rúnica" : "Rúnicos";
        else if (wr == Rarity.EPIC) adj = (selected == WeaponKind.SPEAR) ? "Mítica" : "Míticos";
        else adj = (selected == WeaponKind.SPEAR) ? "Legendaria" : "Legendarios";
        String base = (selected == WeaponKind.SPEAR) ? "Lanza" : "Orbes";
        return base + " " + adj + " Nv." + player.weaponLevel;
    }

    public Player.UpgradeSummary upgradeWeaponLevel(Player player, SaveData save, int levels) {
        if (selected == WeaponKind.SWORD || selected == WeaponKind.CROSSBOW) {
            return player.upgradeWeaponLevel(selected.legacyType, levels);
        }

        Rarity before = player.getWeaponRarity();
        boolean gainedCrit = false;
        boolean gainedCritMult = false;
        boolean gainedOrb = false;
        boolean hitMax = false;
        int prevOrbs = getOrbCount(player);

        for (int i = 0; i < levels; i++) {
            if (player.weaponLevel >= MAX_WEAPON_LEVEL) {
                hitMax = true;
                break;
            }
            player.weaponLevel++;
            if (selected == WeaponKind.SPEAR) {
                player.swordRange = Math.min(300, player.swordRange + 11);
                player.attackInterval = Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * 0.96);
                if (player.weaponLevel >= 3 && player.weaponLevel % 2 == 1) {
                    double prevCrit = player.critChance;
                    player.critChance = Math.min(MAX_CRIT_CHANCE, player.critChance + 0.03);
                    if (player.critChance > prevCrit + 0.0001) gainedCrit = true;
                }
                if (player.weaponLevel == 5 || player.weaponLevel == 9) {
                    double prev = player.critMult;
                    player.addCritMult(0.15);
                    if (player.critMult > prev) gainedCritMult = true;
                }
            } else {
                player.attackInterval = Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * 0.96);
                if (player.weaponLevel >= 3 && player.weaponLevel % 2 == 1) {
                    double prevCrit = player.critChance;
                    player.critChance = Math.min(MAX_CRIT_CHANCE, player.critChance + 0.03);
                    if (player.critChance > prevCrit + 0.0001) gainedCrit = true;
                }
            }
        }

        player.recalculateWeaponDamage();

        int newOrbs = getOrbCount(player);
        if (selected == WeaponKind.ORBS && newOrbs > prevOrbs) gainedOrb = true;

        StringBuilder sb = new StringBuilder();
        if (selected == WeaponKind.SPEAR) {
            sb.append(String.format(Locale.US, "Daño %.0f • Largo %.0f", player.weaponDamage, getSpearLength(player, save)));
            if (gainedCrit) sb.append(" • +3% crit");
            if (gainedCritMult) sb.append(" • +0.15x crit");
        } else {
            sb.append(String.format(Locale.US, "Daño %.0f • %d orbes", player.weaponDamage, newOrbs));
            if (gainedOrb) sb.append(" • +1 orbe");
            if (gainedCrit) sb.append(" • +3% crit");
        }
        if (hitMax || player.isMaxWeaponLevel()) sb.append(" • MÁX");
        return new Player.UpgradeSummary(before, player.getWeaponRarity(), sb.toString());
    }

    /**
     * Actualiza efectos visuales y la física continua de los Orbes Orbitales.
     */
    public void update(double dt, Player player, SaveData save, List<Enemy> enemies,
                       List<EnemyOrb> enemyOrbs, HitCallback onHit, OrbBlockCallback onBlock) {
        activeThrusts.removeIf(t -> {
            t.life -= dt;
            return t.life <= 0;
        });
        blockBursts.removeIf(b -> {
            b.life -= dt;
            return b.life <= 0;
        });

        if (selected != WeaponKind.ORBS || player == null) return;

        // Limpia enfriamientos de enemigos eliminados o expirados
        Set<Enemy> aliveSet = Collections.newSetFromMap(new IdentityHashMap<>());
        if (enemies != null) aliveSet.addAll(enemies);
        orbHitCooldowns.entrySet().removeIf(entry -> {
            double nextCd = entry.getValue() - dt;
            if (nextCd <= 0 || !aliveSet.contains(entry.getKey())) {
                return true;
            }
            entry.setValue(nextCd);
            return false;
        });

        double spinSpeed = Math.min(6.0,
            2.8 + Math.max(0.0, 1.2 - player.attackInterval) * 2.1 + (player.weaponLevel - 1) * 0.18);
        orbitAngle = (orbitAngle + spinSpeed * dt) % (Math.PI * 2.0);

        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        int orbCount = getOrbCount(player);
        double orbitR = getOrbitRadius(player, save);
        double orbHitR = getOrbVisualRadius(player) + 5;
        Color orbColor = player.fireBlade
            ? new Color(255, 132, 42)
            : (player.weaponLevel >= 2 ? player.getWeaponRarity().color : selected.accent);

        double hitCd = Math.max(0.28, player.attackInterval * 0.85);
        List<Enemy> enemySnapshot = (enemies != null && onHit != null) ? new ArrayList<>(enemies) : null;

        for (int i = 0; i < orbCount; i++) {
            double ang = orbitAngle + (i * (Math.PI * 2.0) / orbCount);
            double ox = cx + Math.cos(ang) * orbitR;
            double oy = cy + Math.sin(ang) * orbitR;

            // Dañar enemigos tocados por el orbe
            if (enemySnapshot != null) {
                for (Enemy en : enemySnapshot) {
                    if (en == null || en.hp <= 0 || orbHitCooldowns.containsKey(en)) continue;
                    double closestX = Math.max(en.x, Math.min(ox, en.x + en.w));
                    double closestY = Math.max(en.y, Math.min(oy, en.y + en.h));
                    if (Math.hypot(ox - closestX, oy - closestY) <= orbHitR) {
                        orbHitCooldowns.put(en, hitCd);
                        double knockDir = (en.x + en.w / 2.0 >= cx) ? 1 : -1;
                        onHit.onHitEnemy(en, player.weaponDamage, orbColor,
                            knockDir * (en.type == 3 ? 65 : 140), -90, player.fireBlade);
                    }
                }
            }

            // Bloquear/destruir proyectiles enemigos
            if (enemyOrbs != null) {
                Iterator<EnemyOrb> oit = enemyOrbs.iterator();
                while (oit.hasNext()) {
                    EnemyOrb eo = oit.next();
                    if (eo == null) continue;
                    if (Math.hypot(eo.x - ox, eo.y - oy) <= orbHitR + 9) {
                        blockedProjectiles++;
                        blockBursts.add(new OrbBurst(eo.x, eo.y, 0.22, new Color(165, 240, 255)));
                        if (onBlock != null) onBlock.onOrbBlocked(eo.x, eo.y);
                        oit.remove();
                    }
                }
            }
        }
    }

    /**
     * Ejecuta el ataque si el arma seleccionada es SPEAR u ORBS.
     * Devuelve false para SWORD y CROSSBOW para que GamePanel use su ataque original.
     */
    public boolean tryCustomAttack(Player player, SaveData save, List<Enemy> enemies,
                                   Enemy target, HitCallback onHit) {
        if (selected == WeaponKind.SWORD || selected == WeaponKind.CROSSBOW) {
            return false;
        }
        if (selected == WeaponKind.ORBS) {
            // Los orbes golpean continuamente desde update(...)
            return true;
        }

        // Lanza Astral: estocada direccional perforante
        if (player == null || target == null || enemies == null) return true;

        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        double tx = target.x + target.w / 2.0;
        double ty = target.y + target.h / 2.0;
        double baseAngle = Math.atan2(ty - cy, tx - cx);
        player.facingRight = Math.cos(baseAngle) >= 0;

        double length = getSpearLength(player, save);
        double halfWidth = 14 + Math.min(8, (player.weaponLevel - 1) * 1.2);
        Color col = player.fireBlade
            ? new Color(255, 138, 42)
            : (player.weaponLevel >= 2 ? player.getWeaponRarity().color : selected.accent);

        int thrustCount = 1 + Math.min(2, player.extraProjectiles);
        Set<Enemy> alreadyHit = Collections.newSetFromMap(new IdentityHashMap<>());
        List<Enemy> enemySnapshot = new ArrayList<>(enemies);

        for (int i = 0; i < thrustCount; i++) {
            double spread = (i == 0) ? 0.0 : ((i == 1) ? 0.16 : -0.16);
            double ang = baseAngle + spread;
            double dmgMult = (i == 0) ? 1.0 : 0.65;
            double len = (i == 0) ? length : length * 0.85;

            activeThrusts.add(new ThrustEffect(cx, cy, ang, len, halfWidth, 0.22, col, player.fireBlade));

            double ex = cx + Math.cos(ang) * len;
            double ey = cy + Math.sin(ang) * len;

            for (Enemy en : enemySnapshot) {
                if (en == null || en.hp <= 0 || alreadyHit.contains(en)) continue;
                double ecx = en.x + en.w / 2.0;
                double ecy = en.y + en.h / 2.0;
                double dist = distancePointToSegment(ecx, ecy, cx, cy, ex, ey);
                if (dist <= halfWidth + Math.max(en.w, en.h) * 0.44) {
                    alreadyHit.add(en);
                    double knock = (en.type == 3 ? 95 : 220);
                    if (onHit != null) {
                        onHit.onHitEnemy(en, player.weaponDamage * dmgMult, col,
                            Math.cos(ang) * knock, -120, player.fireBlade);
                    }
                }
            }
        }

        player.attackTimer = 0.20;
        player.attackCooldown = player.attackInterval;
        return true;
    }

    /**
     * Permite abrir cofres alcanzados por la estocada de la lanza o por los orbes.
     */
    public boolean hitsRect(double rx, double ry, double rw, double rh, Player player, SaveData save) {
        double rcx = rx + rw / 2.0;
        double rcy = ry + rh / 2.0;
        double rad = Math.max(rw, rh) * 0.5;

        if (selected == WeaponKind.SPEAR) {
            for (ThrustEffect t : activeThrusts) {
                double ex = t.x1 + Math.cos(t.angle) * t.length;
                double ey = t.y1 + Math.sin(t.angle) * t.length;
                if (distancePointToSegment(rcx, rcy, t.x1, t.y1, ex, ey) <= t.halfWidth + rad) {
                    return true;
                }
            }
        } else if (selected == WeaponKind.ORBS && player != null) {
            double cx = player.px + player.pw / 2.0;
            double cy = player.py + player.ph / 2.0;
            int count = getOrbCount(player);
            double orbitR = getOrbitRadius(player, save);
            double orbHitR = getOrbVisualRadius(player) + rad;
            for (int i = 0; i < count; i++) {
                double ang = orbitAngle + (i * Math.PI * 2.0 / count);
                double ox = cx + Math.cos(ang) * orbitR;
                double oy = cy + Math.sin(ang) * orbitR;
                if (Math.hypot(rcx - ox, rcy - oy) <= orbHitR) return true;
            }
        }
        return false;
    }

    public void render(Graphics2D g, Player player, SaveData save, double animTime) {
        if (player == null) return;

        // Render de estocadas de la Lanza Astral
        for (ThrustEffect t : activeThrusts) {
            float prog = (float) Math.max(0.0, t.life / t.maxLife);
            int alpha = Math.max(0, Math.min(255, (int) (235 * prog)));
            Graphics2D tg = (Graphics2D) g.create();
            try {
                tg.translate(t.x1, t.y1);
                tg.rotate(t.angle);

                double drawLen = t.length * (0.85 + 0.15 * (1.0 - prog));
                Color c = t.color;

                // Halo exterior
                tg.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha / 3));
                tg.setStroke(new BasicStroke((float) (t.halfWidth * 1.45 * prog), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                tg.drawLine(10, 0, (int) drawLen - 10, 0);

                // Asta principal
                tg.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha));
                tg.setStroke(new BasicStroke((float) Math.max(3.0, t.halfWidth * 0.55 * prog), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                tg.drawLine(8, 0, (int) drawLen - 14, 0);

                // Punta afilada
                int tipX = (int) drawLen + 8;
                int tipBaseX = (int) drawLen - 26;
                int halfTip = (int) Math.max(5, t.halfWidth * 0.9 * prog);
                Polygon tip = new Polygon(
                    new int[]{tipX, tipBaseX, tipBaseX + 6, tipBaseX},
                    new int[]{0, -halfTip, 0, halfTip},
                    4
                );
                tg.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha));
                tg.fillPolygon(tip);

                // Núcleo blanco
                tg.setColor(new Color(255, 255, 255, alpha));
                tg.setStroke(new BasicStroke(2.5f));
                tg.drawLine(14, 0, (int) drawLen, 0);

                // Anillo de choque en la base
                tg.setColor(new Color(255, 255, 255, alpha / 2));
                tg.drawOval(18, -halfTip, 10, halfTip * 2);
            } finally {
                tg.dispose();
            }
        }

        // Render de los Orbes Orbitales
        if (selected == WeaponKind.ORBS) {
            double cx = player.px + player.pw / 2.0;
            double cy = player.py + player.ph / 2.0;
            int count = getOrbCount(player);
            double orbitR = getOrbitRadius(player, save);
            int orbR = (int) getOrbVisualRadius(player);
            Color baseCol = player.fireBlade
                ? new Color(255, 132, 42)
                : (player.weaponLevel >= 2 ? player.getWeaponRarity().color : selected.accent);

            // Órbita punteada tenue
            Stroke oldStroke = g.getStroke();
            try {
                g.setColor(new Color(baseCol.getRed(), baseCol.getGreen(), baseCol.getBlue(), 45));
                g.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL,
                    1f, new float[]{6f, 6f}, (float) (animTime * 22)));
                g.drawOval((int) (cx - orbitR), (int) (cy - orbitR), (int) (orbitR * 2), (int) (orbitR * 2));
            } finally {
                g.setStroke(oldStroke);
            }

            for (int i = 0; i < count; i++) {
                double ang = orbitAngle + (i * Math.PI * 2.0 / count);
                double ox = cx + Math.cos(ang) * orbitR;
                double oy = cy + Math.sin(ang) * orbitR;

                // Estela trasera
                for (int s = 1; s <= 3; s++) {
                    double tAng = ang - s * 0.14;
                    double tx = cx + Math.cos(tAng) * orbitR;
                    double ty = cy + Math.sin(tAng) * orbitR;
                    int tr = Math.max(2, orbR - s * 2);
                    g.setColor(new Color(baseCol.getRed(), baseCol.getGreen(), baseCol.getBlue(), 100 - s * 24));
                    g.fillOval((int) (tx - tr), (int) (ty - tr), tr * 2, tr * 2);
                }

                // Halo y cuerpo del orbe
                int pulse = (int) (Math.sin(animTime * 8 + i) * 2);
                g.setColor(new Color(baseCol.getRed(), baseCol.getGreen(), baseCol.getBlue(), 85));
                g.fillOval((int) (ox - orbR - 5 - pulse), (int) (oy - orbR - 5 - pulse),
                    (orbR + 5 + pulse) * 2, (orbR + 5 + pulse) * 2);

                g.setColor(baseCol);
                g.fillOval((int) (ox - orbR), (int) (oy - orbR), orbR * 2, orbR * 2);

                g.setColor(Color.WHITE);
                int coreR = Math.max(3, orbR - 4);
                g.fillOval((int) (ox - coreR), (int) (oy - coreR), coreR * 2, coreR * 2);
            }
        }

        // Anillos de bloqueo de proyectiles
        if (!blockBursts.isEmpty()) {
            Stroke oldStroke = g.getStroke();
            try {
                g.setStroke(new BasicStroke(2.2f));
                for (OrbBurst b : blockBursts) {
                    float prog = (float) Math.max(0.0, b.life / b.maxLife);
                    int rad = (int) (8 + (1.0 - prog) * 18);
                    int alpha = (int) (220 * prog);
                    g.setColor(new Color(b.color.getRed(), b.color.getGreen(), b.color.getBlue(), alpha));
                    g.drawOval((int) (b.x - rad), (int) (b.y - rad), rad * 2, rad * 2);
                }
            } finally {
                g.setStroke(oldStroke);
            }
        }
    }

    /**
     * Dibuja un icono vectorial nítido para las armas nuevas sin depender de Assets.java.
     */
    public static void drawWeaponIcon(Graphics2D g, WeaponKind kind, int x, int y, int size) {
        int cx = x + size / 2;
        int cy = y + size / 2;
        Stroke oldStroke = g.getStroke();
        try {
            if (kind == WeaponKind.SPEAR) {
                g.setColor(kind.accent);
                g.setStroke(new BasicStroke(Math.max(2f, size * 0.12f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine(x + 4, y + size - 4, x + size - 7, y + 7);
                Polygon tip = new Polygon(
                    new int[]{x + size - 2, x + size - 13, x + size - 8, x + size - 6},
                    new int[]{y + 2, y + 6, y + 8, y + 13},
                    4
                );
                g.fillPolygon(tip);
                g.setColor(Color.WHITE);
                g.drawLine(x + size - 9, y + 9, x + size - 3, y + 3);
            } else if (kind == WeaponKind.ORBS) {
                g.setColor(new Color(kind.accent.getRed(), kind.accent.getGreen(), kind.accent.getBlue(), 110));
                g.setStroke(new BasicStroke(1.5f));
                int r = (int) (size * 0.34);
                g.drawOval(cx - r, cy - r, r * 2, r * 2);
                for (int i = 0; i < 3; i++) {
                    double a = -Math.PI / 2 + i * (Math.PI * 2 / 3);
                    int ox = (int) (cx + Math.cos(a) * r);
                    int oy = (int) (cy + Math.sin(a) * r);
                    g.setColor(kind.accent);
                    g.fillOval(ox - 4, oy - 4, 8, 8);
                    g.setColor(Color.WHITE);
                    g.fillOval(ox - 2, oy - 2, 4, 4);
                }
            }
        } finally {
            g.setStroke(oldStroke);
        }
    }

    public int getOrbCount(Player player) {
        if (player == null) return 2;
        return Math.min(6, 2 + (player.weaponLevel - 1) / 3 + player.extraProjectiles);
    }

    public double getOrbitRadius(Player player, SaveData save) {
        int lvlRange = (save != null) ? save.getWeaponRangeLevel(WeaponKind.ORBS.name()) : 0;
        int wLvl = (player != null) ? player.weaponLevel : 1;
        return Math.min(140.0, 72.0 + lvlRange * 6.0 + (wLvl - 1) * 5.0);
    }

    public double getOrbVisualRadius(Player player) {
        int wLvl = (player != null) ? player.weaponLevel : 1;
        return Math.min(13.0, 8.0 + (wLvl - 1) * 0.5);
    }

    public double getSpearLength(Player player, SaveData save) {
        int lvlRange = (save != null) ? save.getWeaponRangeLevel(WeaponKind.SPEAR.name()) : 0;
        int wLvl = (player != null) ? player.weaponLevel : 1;
        return Math.min(300.0, 155.0 + lvlRange * 13.0 + (wLvl - 1) * 11.0);
    }

    public WeaponKind getSelected() { return selected; }
    public boolean isCustomWeapon() { return selected == WeaponKind.SPEAR || selected == WeaponKind.ORBS; }
    public boolean isUnlocked(WeaponKind kind) { return unlocked.contains(kind); }
    public int getBlockedProjectiles() { return blockedProjectiles; }

    private double distancePointToSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lenSq = dx * dx + dy * dy;
        if (lenSq <= 0.0001) return Math.hypot(px - x1, py - y1);
        double t = Math.max(0.0, Math.min(1.0, ((px - x1) * dx + (py - y1) * dy) / lenSq));
        double projX = x1 + t * dx;
        double projY = y1 + t * dy;
        return Math.hypot(px - projX, py - projY);
    }

    private WeaponKind parseKind(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        for (WeaponKind k : WeaponKind.values()) {
            if (k.name().equalsIgnoreCase(raw)) return k;
        }
        return null;
    }
}