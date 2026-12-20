package cryptclimber.systems;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Enemy;
import cryptclimber.model.Player;
import cryptclimber.world.LevelManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class BiomeBossSystem {

    public enum Variant {
        CRYPT_KING(
            "REY OSARIO",
            "Cripta Antigua",
            "FURIA DE LA CRIPTA",
            new Color(235, 68, 96),
            new Color(255, 198, 128),
            1.15, 1.00, 1.85, 1.35
        ),
        LAVA_TITAN(
            "COLOSO DE MAGMA",
            "Catacumbas de Lava",
            "ERUPCIÓN VOLCÁNICA",
            new Color(255, 108, 36),
            new Color(255, 224, 96),
            1.35, 0.96, 2.00, 1.45
        ),
        FROST_EMPRESS(
            "EMPERATRIZ GLACIAL",
            "Abismo Glacial",
            "VENTISCA PERPETUA",
            new Color(92, 218, 255),
            new Color(220, 248, 255),
            1.28, 1.06, 1.82, 1.35
        ),
        ASTRAL_ARCHON(
            "ARCONTE ASTRAL",
            "Sanctum Astral",
            "SINGULARIDAD",
            new Color(198, 108, 255),
            new Color(255, 228, 130),
            1.45, 1.10, 1.88, 1.30
        );

        public final String bossName;
        public final String biomeName;
        public final String phase2Callout;
        public final Color primaryColor;
        public final Color secondaryColor;
        public final double hpMult;
        public final double speedMult;
        public final double p1Interval;
        public final double p2Interval;

        Variant(String bossName, String biomeName, String phase2Callout,
                Color primaryColor, Color secondaryColor,
                double hpMult, double speedMult, double p1Interval, double p2Interval) {
            this.bossName = bossName;
            this.biomeName = biomeName;
            this.phase2Callout = phase2Callout;
            this.primaryColor = primaryColor;
            this.secondaryColor = secondaryColor;
            this.hpMult = hpMult;
            this.speedMult = speedMult;
            this.p1Interval = p1Interval;
            this.p2Interval = p2Interval;
        }
    }

    @FunctionalInterface
    public interface PlayerHitCallback {
        void onHitPlayer(double dmg);
    }

    @FunctionalInterface
    public interface BurstCallback {
        void onBurst(double x, double y, Color color, int count);
    }

    public static class BossOrb {
        public double x, y, vx, vy;
        public final double radius;
        public final double dmg;
        public final double gravity;
        public final double waveAmp;
        public final double waveFreq;
        public final boolean passWalls;
        public int bouncesLeft;
        public double age = 0.0;
        public final Color color;
        public final Color coreColor;
        private double baseAngle;

        BossOrb(double x, double y, double vx, double vy, double radius, double dmg,
                double gravity, double waveAmp, double waveFreq, boolean passWalls,
                int bouncesLeft, Color color, Color coreColor) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.radius = radius;
            this.dmg = dmg;
            this.gravity = gravity;
            this.waveAmp = waveAmp;
            this.waveFreq = waveFreq;
            this.passWalls = passWalls;
            this.bouncesLeft = bouncesLeft;
            this.color = color;
            this.coreColor = coreColor;
            this.baseAngle = Math.atan2(vy, vx);
        }
    }

    private static class RingFx {
        final double x, y, startR, maxR, maxLife;
        double life;
        final Color color;
        final float strokeWidth;

        RingFx(double x, double y, double startR, double maxR,
               double maxLife, Color color, float strokeWidth) {
            this.x = x;
            this.y = y;
            this.startR = startR;
            this.maxR = maxR;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
            this.strokeWidth = strokeWidth;
        }
    }

    private Enemy activeBoss = null;
    private Variant variant = Variant.CRYPT_KING;
    private int floorNum = 3;
    private int phase = 1;
    private double attackTimer = 1.65;
    private double teleportTimer = 5.8;
    private double enrageFlash = 0.0;
    private double ghostHpRatio = 1.0;
    private int attackCounter = 0;

    private final List<BossOrb> orbs = new ArrayList<>();
    private final List<RingFx> rings = new ArrayList<>();

    public void clear() {
        activeBoss = null;
        phase = 1;
        attackTimer = 1.65;
        teleportTimer = 5.8;
        enrageFlash = 0.0;
        ghostHpRatio = 1.0;
        attackCounter = 0;
        orbs.clear();
        rings.clear();
    }

    /**
     * Vincula el jefe recién generado al sistema de bioma correspondiente.
     * Llamar justo después de generar el jefe del piso (type == 3).
     */
    public void attachBoss(Enemy boss, int floorNum) {
        clear();
        if (boss == null) return;
        this.activeBoss = boss;
        this.floorNum = Math.max(1, floorNum);
        this.variant = getVariantForFloor(this.floorNum);
        this.phase = 1;
        this.attackTimer = 1.65;
        this.teleportTimer = 5.8;
        this.ghostHpRatio = 1.0;

        int loop = (this.floorNum - 1) / 12;
        double depthMult = 1.0 + loop * 0.40 + Math.max(0, this.floorNum - 3) * 0.08;
        boss.maxHp *= variant.hpMult * depthMult;
        boss.hp = boss.maxHp;
        boss.speed *= variant.speedMult;

        double cx = boss.x + boss.w / 2.0;
        double cy = boss.y + boss.h / 2.0;
        rings.add(new RingFx(cx, cy, 18, 128, 0.55, variant.primaryColor, 5f));
    }

    public static Variant getVariantForFloor(int floorNum) {
        int idx = ((Math.max(1, floorNum) - 1) / 3) % 4;
        switch (idx) {
            case 1:  return Variant.LAVA_TITAN;
            case 2:  return Variant.FROST_EMPRESS;
            case 3:  return Variant.ASTRAL_ARCHON;
            default: return Variant.CRYPT_KING;
        }
    }

    /**
     * Actualiza patrones, fase 2 y colisiones de proyectiles del jefe.
     * enemyDt permite respetar la ralentización temporal de habilidades.
     */
    public void update(double dt, double enemyDt, List<Enemy> enemies, Player player,
                       LevelManager level, List<FloatingText> texts,
                       PlayerHitCallback onPlayerHit, BurstCallback onBurst, Random rand) {
        if (enrageFlash > 0) enrageFlash = Math.max(0.0, enrageFlash - dt);

        rings.removeIf(r -> {
            r.life -= dt;
            return r.life <= 0;
        });

        // Verifica si el jefe sigue vivo
        if (activeBoss != null && (enemies == null || !enemies.contains(activeBoss) || activeBoss.hp <= 0)) {
            double cx = activeBoss.x + activeBoss.w / 2.0;
            double cy = activeBoss.y + activeBoss.h / 2.0;
            rings.add(new RingFx(cx, cy, 16, 170, 0.60, variant.secondaryColor, 6f));
            if (onBurst != null) onBurst.onBurst(cx, cy, variant.primaryColor, 18);
            orbs.clear(); // limpia proyectiles al derrotar al jefe
            activeBoss = null;
            return;
        }

        if (activeBoss != null && player != null) {
            double targetRatio = Math.max(0.0, Math.min(1.0, activeBoss.hp / Math.max(1.0, activeBoss.maxHp)));
            if (ghostHpRatio > targetRatio) {
                ghostHpRatio = Math.max(targetRatio, ghostHpRatio - dt * 0.45);
            } else {
                ghostHpRatio = targetRatio;
            }

            // Transición a Fase 2 al bajar del 50% de vida
            if (phase == 1 && targetRatio <= 0.50) {
                triggerPhase2(texts, onBurst);
            }

            attackTimer -= enemyDt;
            if (attackTimer <= 0) {
                executePattern(player, rand);
                attackTimer = (phase == 2) ? variant.p2Interval : variant.p1Interval;
            }

            // Teletransporte táctico exclusivo del Arconte Astral en Fase 2
            if (variant == Variant.ASTRAL_ARCHON && phase == 2 && level != null && rand != null) {
                teleportTimer -= enemyDt;
                if (teleportTimer <= 0) {
                    teleportTimer = 5.8 + rand.nextDouble() * 1.8;
                    performAstralTeleport(player, level, onBurst, rand);
                }
            }
        }

        updateOrbs(enemyDt, player, level, onPlayerHit, onBurst);
    }

    private void triggerPhase2(List<FloatingText> texts, BurstCallback onBurst) {
        phase = 2;
        enrageFlash = 1.25;
        attackTimer = 0.85; // margen visual antes de desatar el nuevo patrón
        activeBoss.speed *= 1.15;

        double cx = activeBoss.x + activeBoss.w / 2.0;
        double cy = activeBoss.y + activeBoss.h / 2.0;
        rings.add(new RingFx(cx, cy, 18, 220, 0.65, variant.primaryColor, 7f));
        rings.add(new RingFx(cx, cy, 10, 145, 0.48, variant.secondaryColor, 4f));

        if (onBurst != null) onBurst.onBurst(cx, cy, variant.primaryColor, 16);
        if (texts != null) {
            texts.add(new FloatingText(activeBoss.x - 42, activeBoss.y - 26,
                "¡FASE 2: " + variant.phase2Callout + "!", variant.secondaryColor, 1.85));
        }
    }

    private void executePattern(Player player, Random rand) {
        if (activeBoss == null || player == null) return;
        attackCounter++;

        double cx = activeBoss.x + activeBoss.w / 2.0;
        double cy = activeBoss.y + activeBoss.h / 2.0;
        double px = player.px + player.pw / 2.0;
        double py = player.py + player.ph / 2.0;
        double aim = Math.atan2(py - cy, px - cx);
        double baseDmg = 15.0 + Math.min(24.0, floorNum * 1.15);

        rings.add(new RingFx(cx, cy, 10, 56, 0.25, variant.secondaryColor, 3f));

        switch (variant) {
            case CRYPT_KING: {
                int count = (phase == 2) ? 7 : 5;
                double spread = (phase == 2) ? 0.22 : 0.20;
                double speed = (phase == 2) ? 280.0 : 248.0;
                int half = count / 2;
                for (int i = -half; i <= half; i++) {
                    double a = aim + i * spread;
                    orbs.add(new BossOrb(cx, cy, Math.cos(a) * speed, Math.sin(a) * speed,
                        8.0, baseDmg, 0.0, 0.0, 0.0, true, 0,
                        variant.primaryColor, variant.secondaryColor));
                }
                if (phase == 2 && attackCounter % 2 == 0) {
                    // Dos orbes laterales rápidos adicionales
                    double sideDir = (px >= cx) ? 1.0 : -1.0;
                    orbs.add(new BossOrb(cx, cy + 12, sideDir * 335.0, -40.0,
                        9.0, baseDmg + 3, 0.0, 0.0, 0.0, true, 0,
                        new Color(255, 45, 78), Color.WHITE));
                    orbs.add(new BossOrb(cx, cy - 12, -sideDir * 335.0, -40.0,
                        9.0, baseDmg + 3, 0.0, 0.0, 0.0, true, 0,
                        new Color(255, 45, 78), Color.WHITE));
                }
                break;
            }
            case LAVA_TITAN: {
                int meteorCount = (phase == 2) ? 6 : 4;
                double dir = (px >= cx) ? 1.0 : -1.0;
                for (int i = 0; i < meteorCount; i++) {
                    double t = (meteorCount == 1) ? 0.0 : (i / (double) (meteorCount - 1)) - 0.5;
                    double vx = dir * (135.0 + i * 38.0) + t * 140.0;
                    double vy = -360.0 - (i % 2) * 85.0;
                    orbs.add(new BossOrb(cx, cy - 10, vx, vy,
                        9.5, baseDmg + 2, 540.0, 0.0, 0.0, false, (phase == 2 ? 1 : 0),
                        variant.primaryColor, variant.secondaryColor));
                }
                if (phase == 2) {
                    // Barrido rasante horizontal
                    double[] heights = {cy + 14, cy - 8};
                    for (double hy : heights) {
                        orbs.add(new BossOrb(cx, hy, dir * 310.0, 0.0,
                            8.5, baseDmg, 0.0, 0.0, 0.0, false, 0,
                            new Color(255, 68, 22), new Color(255, 240, 150)));
                    }
                }
                break;
            }
            case FROST_EMPRESS: {
                if (phase == 2 && attackCounter % 2 == 1) {
                    // Anillo de 10 cristales de hielo
                    int radial = 10;
                    double offset = (attackCounter * 0.27);
                    for (int i = 0; i < radial; i++) {
                        double a = offset + i * (Math.PI * 2.0 / radial);
                        orbs.add(new BossOrb(cx, cy, Math.cos(a) * 240.0, Math.sin(a) * 240.0,
                            7.5, baseDmg, 0.0, 0.0, 0.0, true, 0,
                            variant.primaryColor, Color.WHITE));
                    }
                }
                int shards = (phase == 2) ? 4 : 3;
                double halfSpread = (shards - 1) * 0.11;
                for (int i = 0; i < shards; i++) {
                    double a = aim - halfSpread + i * 0.22;
                    double spd = (phase == 2) ? 335.0 : 300.0;
                    orbs.add(new BossOrb(cx, cy, Math.cos(a) * spd, Math.sin(a) * spd,
                        7.0, baseDmg, 0.0, 0.0, 0.0, true, 0,
                        new Color(110, 232, 255), Color.WHITE));
                }
                break;
            }
            case ASTRAL_ARCHON: {
                int count = (phase == 2) ? 8 : 6;
                double baseSpin = attackCounter * 0.45;
                double speed = (phase == 2) ? 235.0 : 208.0;
                for (int i = 0; i < count; i++) {
                    double a = baseSpin + i * (Math.PI * 2.0 / count);
                    orbs.add(new BossOrb(cx, cy, Math.cos(a) * speed, Math.sin(a) * speed,
                        8.0, baseDmg + 1, 0.0, 95.0, 7.2, true, 0,
                        variant.primaryColor, variant.secondaryColor));
                }
                if (phase == 2) {
                    // Dos lanzas cósmicas dirigidas al jugador
                    for (int s = -1; s <= 1; s += 2) {
                        double a = aim + s * 0.10;
                        orbs.add(new BossOrb(cx, cy, Math.cos(a) * 325.0, Math.sin(a) * 325.0,
                            8.5, baseDmg + 3, 0.0, 0.0, 0.0, true, 0,
                            variant.secondaryColor, Color.WHITE));
                    }
                }
                break;
            }
        }
    }

    private void performAstralTeleport(Player player, LevelManager level, BurstCallback onBurst, Random rand) {
        double oldCx = activeBoss.x + activeBoss.w / 2.0;
        double oldCy = activeBoss.y + activeBoss.h / 2.0;
        double playerCx = player.px + player.pw / 2.0;

        double targetX = oldCx;
        double targetY = activeBoss.y;
        boolean found = false;

        for (int attempt = 0; attempt < 20; attempt++) {
            double candX = 120 + rand.nextDouble() * (WIDTH - 240 - activeBoss.w);
            double candY = 140 + rand.nextDouble() * (HEIGHT - 250 - activeBoss.h);
            if (Math.hypot((candX + activeBoss.w / 2.0) - playerCx, candY - player.py) < 185) continue;
            if (!level.isSolidTile(candX + activeBoss.w / 2.0, candY + activeBoss.h / 2.0)
                    && !level.isSolidTile(candX, candY)
                    && !level.isSolidTile(candX + activeBoss.w, candY)
                    && !level.isSolidTile(candX, candY + activeBoss.h)
                    && !level.isSolidTile(candX + activeBoss.w, candY + activeBoss.h)) {
                targetX = candX;
                targetY = candY;
                found = true;
                break;
            }
        }
        if (!found) return;

        rings.add(new RingFx(oldCx, oldCy, 10, 74, 0.35, variant.primaryColor, 4f));
        if (onBurst != null) onBurst.onBurst(oldCx, oldCy, variant.primaryColor, 8);

        activeBoss.x = targetX;
        activeBoss.y = targetY;
        activeBoss.vx = 0;
        activeBoss.vy = -120;

        double newCx = activeBoss.x + activeBoss.w / 2.0;
        double newCy = activeBoss.y + activeBoss.h / 2.0;
        rings.add(new RingFx(newCx, newCy, 76, 12, 0.35, variant.secondaryColor, 4f));
        if (onBurst != null) onBurst.onBurst(newCx, newCy, variant.secondaryColor, 10);
    }

    private void updateOrbs(double enemyDt, Player player, LevelManager level,
                            PlayerHitCallback onPlayerHit, BurstCallback onBurst) {
        Iterator<BossOrb> it = orbs.iterator();
        while (it.hasNext()) {
            BossOrb o = it.next();
            o.age += enemyDt;

            if (o.gravity > 0) {
                o.vy += o.gravity * enemyDt;
            }

            double nextX = o.x + o.vx * enemyDt;
            double nextY = o.y + o.vy * enemyDt;

            if (o.waveAmp > 0) {
                double perpX = -Math.sin(o.baseAngle);
                double perpY = Math.cos(o.baseAngle);
                double waveVel = Math.cos(o.age * o.waveFreq) * o.waveAmp;
                nextX += perpX * waveVel * enemyDt;
                nextY += perpY * waveVel * enemyDt;
            }

            // Rebote o impacto en suelo/muro para proyectiles físicos (Coloso de Magma)
            if (!o.passWalls && level != null && level.isSolidTile(nextX, nextY)) {
                if (o.bouncesLeft > 0) {
                    o.bouncesLeft--;
                    boolean hitY = level.isSolidTile(o.x, nextY);
                    if (hitY) {
                        o.vy = -o.vy * 0.72;
                    } else {
                        o.vx = -o.vx * 0.85;
                    }
                    rings.add(new RingFx(o.x, o.y, 4, 24, 0.20, o.color, 2.5f));
                } else {
                    rings.add(new RingFx(o.x, o.y, 6, 32, 0.24, o.color, 3f));
                    if (onBurst != null) onBurst.onBurst(o.x, o.y, o.color, 4);
                    it.remove();
                    continue;
                }
            } else {
                o.x = nextX;
                o.y = nextY;
            }

            if (o.x < -60 || o.x > WIDTH + 60 || o.y < -90 || o.y > HEIGHT + 60 || o.age > 9.0) {
                it.remove();
                continue;
            }

            // Colisión con el jugador (respeta invulnerabilidad y dash)
            if (player != null && player.invulnTimer <= 0 && player.dashTimer <= 0) {
                double closestX = Math.max(player.px, Math.min(o.x, player.px + player.pw));
                double closestY = Math.max(player.py, Math.min(o.y, player.py + player.ph));
                if (Math.hypot(o.x - closestX, o.y - closestY) <= o.radius) {
                    rings.add(new RingFx(o.x, o.y, 4, 26, 0.20, o.color, 2.5f));
                    if (onPlayerHit != null) onPlayerHit.onHitPlayer(o.dmg);
                    it.remove();
                }
            }
        }
    }

    /**
     * Permite que los Orbes Orbitales o las definitivas bloqueen/destruyan proyectiles del jefe.
     */
    public int deflectOrbsInRadius(double cx, double cy, double radius, BurstCallback onBurst) {
        int removed = 0;
        Iterator<BossOrb> it = orbs.iterator();
        while (it.hasNext()) {
            BossOrb o = it.next();
            if (Math.hypot(o.x - cx, o.y - cy) <= radius + o.radius) {
                rings.add(new RingFx(o.x, o.y, 4, 22, 0.18, new Color(165, 240, 255), 2f));
                if (onBurst != null) onBurst.onBurst(o.x, o.y, o.color, 3);
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public void renderWorldEffects(Graphics2D g, double animTime) {
        // Aura y corona temática alrededor del jefe activo
        if (activeBoss != null) {
            double cx = activeBoss.x + activeBoss.w / 2.0;
            double cy = activeBoss.y + activeBoss.h / 2.0;
            Color c = variant.primaryColor;
            int pulse = (int) (Math.sin(animTime * (phase == 2 ? 12 : 6)) * 5);
            int auraR = (int) (Math.max(activeBoss.w, activeBoss.h) * 0.62) + (phase == 2 ? 8 : 2) + pulse;

            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), phase == 2 ? 78 : 42));
            g.fillOval((int) (cx - auraR), (int) (cy - auraR), auraR * 2, auraR * 2);

            if (phase == 2) {
                g.setColor(new Color(variant.secondaryColor.getRed(), variant.secondaryColor.getGreen(),
                    variant.secondaryColor.getBlue(), 185));
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    1f, new float[]{8f, 5f}, (float) (animTime * 36)));
                g.drawOval((int) (cx - auraR - 4), (int) (cy - auraR - 4), (auraR + 4) * 2, (auraR + 4) * 2);
                g.setStroke(new BasicStroke(1f));
            }

            // Símbolo flotante sobre el jefe que distingue al bioma
            drawBiomeCrest(g, cx, activeBoss.y - 14 + Math.sin(animTime * 5) * 3);
        }

        // Anillos expansivos
        for (RingFx r : rings) {
            float prog = (float) Math.max(0.0, Math.min(1.0, r.life / r.maxLife));
            double rad = r.startR + (r.maxR - r.startR) * (1.0 - prog);
            int alpha = Math.max(0, Math.min(255, (int) (220 * prog)));
            g.setColor(new Color(r.color.getRed(), r.color.getGreen(), r.color.getBlue(), alpha));
            g.setStroke(new BasicStroke(Math.max(1.2f, r.strokeWidth * prog)));
            g.drawOval((int) (r.x - rad), (int) (r.y - rad), (int) (rad * 2), (int) (rad * 2));
            g.setStroke(new BasicStroke(1f));
        }

        // Proyectiles temáticos del jefe
        for (BossOrb o : orbs) {
            double r = o.radius;
            g.setColor(new Color(o.color.getRed(), o.color.getGreen(), o.color.getBlue(), 95));
            g.fillOval((int) (o.x - r - 4), (int) (o.y - r - 4), (int) ((r + 4) * 2), (int) ((r + 4) * 2));

            if (variant == Variant.FROST_EMPRESS) {
                // Aguja de hielo alargada orientada a su dirección
                double ang = Math.atan2(o.vy, o.vx);
                Graphics2D ig = (Graphics2D) g.create();
                ig.translate(o.x, o.y);
                ig.rotate(ang);
                Polygon shard = new Polygon(
                    new int[]{(int) (r + 7), -2, (int) (-r - 5), -2},
                    new int[]{0, (int) (-r * 0.8), 0, (int) (r * 0.8)},
                    4
                );
                ig.setColor(o.color);
                ig.fillPolygon(shard);
                ig.setColor(o.coreColor);
                ig.fillOval(-3, -3, 6, 6);
                ig.dispose();
            } else {
                g.setColor(o.color);
                g.fillOval((int) (o.x - r), (int) (o.y - r), (int) (r * 2), (int) (r * 2));
                g.setColor(o.coreColor);
                double cr = Math.max(2.5, r * 0.5);
                g.fillOval((int) (o.x - cr), (int) (o.y - cr), (int) (cr * 2), (int) (cr * 2));
            }
        }
    }

    private void drawBiomeCrest(Graphics2D g, double cx, double cy) {
        int ix = (int) cx;
        int iy = (int) cy;
        g.setColor(variant.secondaryColor);
        switch (variant) {
            case CRYPT_KING: {
                Polygon crown = new Polygon(
                    new int[]{ix - 10, ix - 10, ix - 4, ix, ix + 4, ix + 10, ix + 10},
                    new int[]{iy + 5, iy - 4, iy + 1, iy - 7, iy + 1, iy - 4, iy + 5},
                    7
                );
                g.fillPolygon(crown);
                break;
            }
            case LAVA_TITAN: {
                Polygon flame = new Polygon(
                    new int[]{ix, ix + 8, ix + 3, ix, ix - 3, ix - 8},
                    new int[]{iy - 8, iy + 2, iy + 6, iy + 3, iy + 6, iy + 2},
                    6
                );
                g.setColor(variant.primaryColor);
                g.fillPolygon(flame);
                g.setColor(variant.secondaryColor);
                g.fillOval(ix - 3, iy - 1, 6, 6);
                break;
            }
            case FROST_EMPRESS: {
                Polygon crystal = new Polygon(
                    new int[]{ix, ix + 6, ix, ix - 6},
                    new int[]{iy - 9, iy, iy + 9, iy},
                    4
                );
                g.fillPolygon(crystal);
                break;
            }
            case ASTRAL_ARCHON: {
                g.setColor(variant.primaryColor);
                g.setStroke(new BasicStroke(2f));
                g.drawOval(ix - 9, iy - 5, 18, 10);
                g.setStroke(new BasicStroke(1f));
                g.setColor(variant.secondaryColor);
                g.fillOval(ix - 3, iy - 3, 6, 6);
                break;
            }
        }
    }

    public void drawBossHealthBar(Graphics2D g, double animTime) {
        if (activeBoss == null) return;

        int barW = 460;
        int barH = 20;
        int bx = (WIDTH - barW) / 2;
        int by = 52;
        double ratio = Math.max(0.0, Math.min(1.0, activeBoss.hp / Math.max(1.0, activeBoss.maxHp)));
        int loop = (floorNum - 1) / 12;

        // Nombre del jefe, bioma y ciclo
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        String title = variant.bossName + " — " + variant.biomeName
            + (loop > 0 ? "  [C" + (loop + 1) + "]" : "")
            + (phase == 2 ? "  [FASE 2]" : "");
        FontMetrics fm = g.getFontMetrics();
        int tx = (WIDTH - fm.stringWidth(title)) / 2;
        g.setColor(Color.BLACK);
        g.drawString(title, tx + 1, by - 5);
        g.setColor(phase == 2 ? variant.secondaryColor : variant.primaryColor);
        g.drawString(title, tx, by - 6);

        // Marco exterior
        Color borderCol = (phase == 2 && ((int) (animTime * 10) % 2 == 0))
            ? variant.secondaryColor : variant.primaryColor;
        g.setColor(new Color(14, 12, 24, 232));
        g.fillRoundRect(bx - 3, by - 3, barW + 6, barH + 6, 8, 8);
        g.setColor(borderCol);
        g.setStroke(new BasicStroke(phase == 2 ? 2.4f : 1.8f));
        g.drawRoundRect(bx - 3, by - 3, barW + 6, barH + 6, 8, 8);
        g.setStroke(new BasicStroke(1f));

        // Barra fantasma de daño reciente
        g.setColor(new Color(255, 236, 175, 195));
        g.fillRoundRect(bx, by, (int) (barW * ghostHpRatio), barH, 6, 6);

        // Barra actual
        g.setColor(phase == 2 ? variant.primaryColor.brighter() : variant.primaryColor);
        g.fillRoundRect(bx, by, (int) (barW * ratio), barH, 6, 6);

        // Marca de umbral de Fase 2 (50%)
        int midX = bx + barW / 2;
        g.setColor(new Color(255, 255, 255, 190));
        g.fillRect(midX - 1, by - 2, 2, barH + 4);

        // Texto de HP
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        String hpText = Math.max(0, (int) Math.ceil(activeBoss.hp))
            + " / " + (int) Math.ceil(activeBoss.maxHp);
        FontMetrics hfm = g.getFontMetrics();
        int htx = (WIDTH - hfm.stringWidth(hpText)) / 2;
        g.setColor(Color.BLACK);
        g.drawString(hpText, htx + 1, by + 15);
        g.setColor(Color.WHITE);
        g.drawString(hpText, htx, by + 14);

        if (enrageFlash > 0) {
            int alpha = Math.max(0, Math.min(255, (int) (95 * (enrageFlash / 1.25))));
            g.setColor(new Color(variant.primaryColor.getRed(), variant.primaryColor.getGreen(),
                variant.primaryColor.getBlue(), alpha));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }
    }

    public boolean isActive() { return activeBoss != null; }
    public Enemy getActiveBoss() { return activeBoss; }
    public Variant getCurrentVariant() { return variant; }
    public int getPhase() { return phase; }
    public String getBossName() { return variant.bossName; }
    public List<BossOrb> getOrbs() { return orbs; }
}