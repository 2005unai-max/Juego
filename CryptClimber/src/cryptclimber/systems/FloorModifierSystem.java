package cryptclimber.systems;

import static cryptclimber.config.GameConfig.COLS;
import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.ROWS;
import static cryptclimber.config.GameConfig.TILE;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.model.Enemy;
import cryptclimber.model.WorldItems.Chest;
import cryptclimber.model.WorldItems.Spike;
import cryptclimber.world.LevelManager;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.util.List;
import java.util.Random;

public class FloorModifierSystem {

    public enum Modifier {
        NORMAL(
            "PISO ESTÁNDAR",
            "Sin alteraciones activas.",
            new Color(165, 175, 200),
            1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.0, 0.0, 0.12, 0, 0, false
        ),
        GOLDEN_RUSH(
            "FIEBRE DEL ORO",
            "Monedas x1.75 y +1 cofre extra.",
            new Color(255, 214, 64),
            1.75, 1.0, 1.0, 1.0, 1.0, 1.0, 0.0, 0.0, 0.12, 0, 1, false
        ),
        BLOOD_MOON(
            "LUNA DE SANGRE",
            "Enemigos +25% HP y +15% vel. | +18 suerte.",
            new Color(235, 72, 92),
            1.0, 1.25, 1.15, 1.0, 1.0, 1.0, 0.0, 0.0, 0.12, 18, 0, false
        ),
        LOW_GRAVITY(
            "GRAVEDAD LUNAR",
            "Caída suave y saltos más altos (-35% grav.).",
            new Color(120, 215, 255),
            1.0, 1.0, 1.0, 0.65, 1.0, 1.0, 0.0, 0.0, 0.12, 0, 0, false
        ),
        OVERCHARGE(
            "SOBRECARGA",
            "Daño de arma +25% | Enemigos +12% vel.",
            new Color(255, 145, 50),
            1.0, 1.0, 1.12, 1.0, 1.25, 1.0, 0.0, 0.0, 0.12, 0, 0, false
        ),
        SHADOW_VEIL(
            "VELO SOMBRÍO",
            "Visibilidad reducida | +15% prob. de crítico.",
            new Color(175, 110, 255),
            1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.15, 0.0, 0.12, 0, 0, true
        ),
        VITAL_SPRING(
            "MANANTIAL VITAL",
            "+1.0 HP/s de regen. y 22% de pociones.",
            new Color(82, 232, 122),
            1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.0, 1.0, 0.22, 0, 0, false
        ),
        GLASS_CANNON(
            "FILO DE CRISTAL",
            "Daño +45%, daño recibido +30% | +10 suerte.",
            new Color(255, 95, 165),
            1.0, 1.0, 1.0, 1.0, 1.45, 1.30, 0.0, 0.0, 0.12, 10, 0, false
        );

        public final String label;
        public final String desc;
        public final Color color;
        public final double goldMult;
        public final double enemyHpMult;
        public final double enemySpeedMult;
        public final double gravityMult;
        public final double playerDmgMult;
        public final double incomingDmgMult;
        public final double critBonus;
        public final double regenBonus;
        public final double potionDropChance;
        public final int rarityLuckBonus;
        public final int extraChests;
        public final boolean darkOverlay;

        Modifier(String label, String desc, Color color,
                 double goldMult, double enemyHpMult, double enemySpeedMult,
                 double gravityMult, double playerDmgMult, double incomingDmgMult,
                 double critBonus, double regenBonus, double potionDropChance,
                 int rarityLuckBonus, int extraChests, boolean darkOverlay) {
            this.label = label;
            this.desc = desc;
            this.color = color;
            this.goldMult = goldMult;
            this.enemyHpMult = enemyHpMult;
            this.enemySpeedMult = enemySpeedMult;
            this.gravityMult = gravityMult;
            this.playerDmgMult = playerDmgMult;
            this.incomingDmgMult = incomingDmgMult;
            this.critBonus = critBonus;
            this.regenBonus = regenBonus;
            this.potionDropChance = potionDropChance;
            this.rarityLuckBonus = rarityLuckBonus;
            this.extraChests = extraChests;
            this.darkOverlay = darkOverlay;
        }
    }

    private static final Modifier[] STANDARD_POOL = {
        Modifier.GOLDEN_RUSH,
        Modifier.BLOOD_MOON,
        Modifier.LOW_GRAVITY,
        Modifier.OVERCHARGE,
        Modifier.SHADOW_VEIL,
        Modifier.VITAL_SPRING,
        Modifier.GLASS_CANNON
    };

    private static final Modifier[] BOSS_POOL = {
        Modifier.NORMAL,
        Modifier.GOLDEN_RUSH,
        Modifier.VITAL_SPRING,
        Modifier.OVERCHARGE,
        Modifier.LOW_GRAVITY
    };

    private Modifier current = Modifier.NORMAL;
    private Modifier previous = null;

    public void reset() {
        current = Modifier.NORMAL;
        previous = null;
    }

    public Modifier rollForFloor(int floorNum, boolean isBossFloor, Random rand) {
        if (floorNum <= 1) {
            current = Modifier.NORMAL;
            previous = current;
            return current;
        }

        Modifier[] pool;
        if (isBossFloor) {
            pool = BOSS_POOL;
        } else if (rand.nextDouble() < 0.20) {
            current = Modifier.NORMAL;
            previous = current;
            return current;
        } else {
            pool = STANDARD_POOL;
        }

        Modifier chosen = pool[rand.nextInt(pool.length)];
        if (pool.length > 1) {
            for (int tries = 0; tries < 5 && chosen == previous; tries++) {
                chosen = pool[rand.nextInt(pool.length)];
            }
        }
        current = chosen;
        previous = chosen;
        return current;
    }

    public void applyToEnemies(List<Enemy> enemies) {
        if (current.enemyHpMult == 1.0 && current.enemySpeedMult == 1.0) return;
        for (Enemy en : enemies) {
            en.maxHp *= current.enemyHpMult;
            en.hp = en.maxHp;
            en.speed *= current.enemySpeedMult;
        }
    }

    public void spawnExtraChests(LevelManager level, List<Chest> chests, Random rand) {
        if (current.extraChests <= 0) return;
        int added = 0;
        for (int attempt = 0; attempt < 25 && added < current.extraChests; attempt++) {
            int col = 4 + rand.nextInt(COLS - 8);
            if (level.map[ROWS - 2][col] != 0 || level.map[ROWS - 1][col] != 1) continue;

            double cx = col * TILE + 2;
            double cy = (ROWS - 1) * TILE - 30;
            if (hasSpikeNear(level.spikes, cx) || hasChestNear(chests, cx)) continue;

            chests.add(new Chest(cx, cy));
            added++;
        }
    }

    private boolean hasSpikeNear(List<Spike> spikes, double x) {
        for (Spike sp : spikes) {
            if (Math.abs(sp.x - x) < TILE) return true;
        }
        return false;
    }

    private boolean hasChestNear(List<Chest> chests, double x) {
        for (Chest ch : chests) {
            if (Math.abs(ch.x - x) < TILE) return true;
        }
        return false;
    }

    public void drawDarkOverlay(Graphics2D g, double centerX, double centerY) {
        if (!current.darkOverlay) return;
        Paint oldPaint = g.getPaint();
        float[] dist = {0.0f, 0.55f, 1.0f};
        Color[] colors = {
            new Color(6, 4, 14, 0),
            new Color(6, 4, 14, 95),
            new Color(6, 4, 14, 215)
        };
        g.setPaint(new RadialGradientPaint((float) centerX, (float) centerY, 360f, dist, colors));
        g.fillRect(-20, -20, WIDTH + 40, HEIGHT + 40);
        g.setPaint(oldPaint);
    }

    public Modifier getCurrent() { return current; }
    public boolean isSpecial() { return current != Modifier.NORMAL; }
    public double getGoldMult() { return current.goldMult; }
    public double getEnemyHpMult() { return current.enemyHpMult; }
    public double getEnemySpeedMult() { return current.enemySpeedMult; }
    public double getGravityMult() { return current.gravityMult; }
    public double getPlayerDmgMult() { return current.playerDmgMult; }
    public double getIncomingDmgMult() { return current.incomingDmgMult; }
    public double getCritBonus() { return current.critBonus; }
    public double getRegenBonus() { return current.regenBonus; }
    public double getPotionDropChance() { return current.potionDropChance; }
    public int getRarityLuckBonus() { return current.rarityLuckBonus; }
    public int getExtraChests() { return current.extraChests; }
    public boolean hasDarkOverlay() { return current.darkOverlay; }

    public String getSummaryLine() {
        return current.label + " — " + current.desc;
    }
}