package cryptclimber.systems;

import static cryptclimber.config.GameConfig.COLS;
import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.ROWS;
import static cryptclimber.config.GameConfig.TILE;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Enemy;
import cryptclimber.model.Player;
import cryptclimber.model.WorldItems.Spike;
import cryptclimber.world.LevelManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class ExtraEnemySystem {

    private static final double BOMBER_BLAST_RADIUS = 108.0;
    private static final double TURRET_LASER_RANGE = 520.0;

    public enum Kind {
        SHIELD_KNIGHT("Caballero Escudo", 78, 68, 32, 42, 14, new Color(115, 168, 224)),
        BOMBER("Volátil Ígneo", 45, 118, 30, 30, 12, new Color(255, 112, 48)),
        TURRET("Torreta Rúnica", 68, 0, 30, 34, 10, new Color(188, 96, 255));

        public final String displayName;
        public final double baseHp;
        public final double baseSpeed;
        public final int width;
        public final int height;
        public final int contactDmg;
        public final Color accent;

        Kind(String displayName, double baseHp, double baseSpeed,
             int width, int height, int contactDmg, Color accent) {
            this.displayName = displayName;
            this.baseHp = baseHp;
            this.baseSpeed = baseSpeed;
            this.width = width;
            this.height = height;
            this.contactDmg = contactDmg;
            this.accent = accent;
        }
    }

    @FunctionalInterface
    public interface PlayerHitCallback {
        void onHitPlayer(double dmg);
    }

    @FunctionalInterface
    public interface KillCallback {
        void onKill(double cx, double cy, int coinCount, boolean dropPotion);
    }

    @FunctionalInterface
    public interface BlastEnemyCallback {
        void onBlastEnemy(Enemy target, double dmg, Color color, double knockX, double knockY);
    }

    @FunctionalInterface
    public interface BurstFxCallback {
        void onBurst(double x, double y, Color color, int count);
    }

    @FunctionalInterface
    public interface EnemyDamagedCallback {
        void onDamaged(double dealt, double maxHp, boolean isCrit);
    }

    public static class ExtraEnemy {
        public final Kind kind;
        public double x, y, vx, vy;
        public final int w, h;
        public double hp, maxHp;
        public double speed;
        public boolean facingRight = false;
        public boolean onGround = false;

        public double hitFlash = 0.0;
        public double burnTimer = 0.0;
        public double burnDps = 0.0;
        public double turnDelay = 0.0;

        // Estado específico de Volátil Ígneo
        public boolean primed = false;
        public boolean lethalPrimed = false;
        public boolean killedByPlayer = false;
        public double fuseTimer = 0.0;

        // Estado específico de Torreta Rúnica
        public double aimAngle = Math.PI;
        public double aimDist = TURRET_LASER_RANGE;
        public double fireCooldown = 1.9;
        public double chargeTimer = 0.0;
        public int pendingBurstShots = 0;
        public double burstTimer = 0.0;

        ExtraEnemy(Kind kind, double x, double y, double hp, double speed) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.w = kind.width;
            this.h = kind.height;
            this.hp = hp;
            this.maxHp = hp;
            this.speed = speed;
        }

        public double centerX() { return x + w / 2.0; }
        public double centerY() { return y + h / 2.0; }
    }

    private static class TurretBolt {
        double x, y, vx, vy;
        final double radius = 6.5;
        final double dmg;
        double age = 0.0;

        TurretBolt(double x, double y, double vx, double vy, double dmg) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.dmg = dmg;
        }
    }

    private static class BlastRing {
        final double x, y, maxR, maxLife;
        double life;
        final Color color;

        BlastRing(double x, double y, double maxR, double maxLife, Color color) {
            this.x = x;
            this.y = y;
            this.maxR = maxR;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
        }
    }

    private final List<ExtraEnemy> enemies = new ArrayList<>();
    private final List<TurretBolt> bolts = new ArrayList<>();
    private final List<BlastRing> blastRings = new ArrayList<>();
    private EnemyDamagedCallback damagedCallback;
    private int currentFloor = 1;
    private double floorScale = 1.0;
    private double hpScale = 1.0;
    private double contactScale = 1.0;

    public void setDamagedCallback(EnemyDamagedCallback callback) {
        this.damagedCallback = callback;
    }

    public void clear() {
        enemies.clear();
        bolts.clear();
        blastRings.clear();
    }

    public void spawnForFloor(int floorNum, boolean isBossFloor, LevelManager level,
                              Player player, Random rand, double enemyHpMult, double enemySpeedMult) {
        clear();
        currentFloor = Math.max(1, floorNum);
        floorScale = 1.0 + (currentFloor - 1) * 0.22;
        hpScale = floorScale * (1.0 + Math.max(0, currentFloor - 4) * 0.04);
        contactScale = 1.0 + Math.min(0.55, (currentFloor - 1) * 0.04);
        if (isBossFloor || floorNum < 2 || level == null || rand == null) return;

        int count = (floorNum == 2) ? 1 : (floorNum < 6 ? (1 + rand.nextInt(2)) : (2 + rand.nextInt(2)));

        for (int i = 0; i < count; i++) {
            Kind chosen;
            if (floorNum == 2) {
                chosen = rand.nextBoolean() ? Kind.SHIELD_KNIGHT : Kind.BOMBER;
            } else {
                int r = rand.nextInt(3);
                chosen = (r == 0) ? Kind.SHIELD_KNIGHT : (r == 1 ? Kind.BOMBER : Kind.TURRET);
            }

            double[] pos = findSpawnPos(chosen, level, player, rand);
            if (pos == null) continue;

            double hp = chosen.baseHp * hpScale * enemyHpMult;
            double speed = chosen.baseSpeed * enemySpeedMult;
            ExtraEnemy ee = new ExtraEnemy(chosen, pos[0], pos[1], hp, speed);
            ee.fireCooldown = 1.5 + rand.nextDouble() * 1.4;
            if (player != null) {
                ee.facingRight = player.px >= ee.x;
            }
            enemies.add(ee);
        }
    }

    private double[] findSpawnPos(Kind kind, LevelManager level, Player player, Random rand) {
        double pCx = (player != null) ? (player.px + player.pw / 2.0) : 140;

        for (int attempt = 0; attempt < 35; attempt++) {
            int col = 3 + rand.nextInt(COLS - 6);
            int row = ROWS - 2;

            // La torreta puede aparecer también sobre plataformas elevadas
            if (kind == Kind.TURRET && rand.nextDouble() < 0.65) {
                int elevated = findPlatformRow(level, col, rand);
                if (elevated > 0) row = elevated;
            }

            if (row < 2 || row >= ROWS - 1) continue;
            int below = level.map[row + 1][col];
            boolean validSupport = (kind == Kind.TURRET) ? (below == 1 || below == 2) : (below == 1);
            if (level.map[row][col] != 0 || !validSupport) continue;

            double sx = col * TILE + (TILE - kind.width) / 2.0;
            double sy = (row + 1) * TILE - kind.height;

            if (Math.abs(sx - pCx) < 210) continue;
            if (hasSpikeNear(level.spikes, sx)) continue;
            if (hasEnemyNear(sx, sy)) continue;
            return new double[]{sx, sy};
        }
        return null;
    }

    private int findPlatformRow(LevelManager level, int col, Random rand) {
        List<Integer> candidates = new ArrayList<>();
        for (int r = 4; r < ROWS - 2; r++) {
            if (level.map[r][col] == 0 && level.map[r - 1][col] == 0
                    && (level.map[r + 1][col] == 1 || level.map[r + 1][col] == 2)) {
                candidates.add(r);
            }
        }
        if (candidates.isEmpty()) return -1;
        return candidates.get(rand.nextInt(candidates.size()));
    }

    private boolean hasSpikeNear(List<Spike> spikes, double x) {
        if (spikes == null) return false;
        for (Spike sp : spikes) {
            if (Math.abs(sp.x - x) < TILE + 12) return true;
        }
        return false;
    }

    private boolean hasEnemyNear(double x, double y) {
        for (ExtraEnemy e : enemies) {
            if (Math.hypot(e.x - x, e.y - y) < 72) return true;
        }
        return false;
    }

    public void update(double dt, double enemyDt, double gravityMult, Player player,
                       LevelManager level, List<Enemy> regularEnemies,
                       List<FloatingText> texts, PlayerHitCallback onPlayerHit,
                       KillCallback onKill, BlastEnemyCallback onBlastEnemy,
                       BurstFxCallback onBurst, Random rand) {
        blastRings.removeIf(r -> {
            r.life -= dt;
            return r.life <= 0;
        });

        List<ExtraEnemy> exploding = new ArrayList<>();
        List<ExtraEnemy> dead = new ArrayList<>();

        for (ExtraEnemy e : enemies) {
            if (e.hitFlash > 0) e.hitFlash = Math.max(0.0, e.hitFlash - dt);

            // Daño por quemadura (ignora el escudo frontal)
            if (e.burnTimer > 0 && !e.lethalPrimed) {
                e.burnTimer = Math.max(0.0, e.burnTimer - enemyDt);
                double prevHp = Math.max(0.0, e.hp);
                double burnStep = e.burnDps * enemyDt;
                e.hp -= burnStep;
                double dealt = Math.min(prevHp, burnStep);
                if (dealt > 0 && damagedCallback != null) {
                    damagedCallback.onDamaged(dealt, e.maxHp, false);
                }
                if (e.burnTimer <= 0.0) {
                    e.burnDps = 0.0;
                }
                if (e.hp <= 0) {
                    handleDeath(e, true, dead, exploding, texts, onKill, onBurst, rand);
                    continue;
                }
            }

            if (e.kind == Kind.SHIELD_KNIGHT) {
                updateShieldKnight(e, enemyDt, gravityMult, player, level);
            } else if (e.kind == Kind.BOMBER) {
                updateBomber(e, enemyDt, gravityMult, player, level, texts, exploding);
            } else {
                updateTurret(e, enemyDt, player, level, texts);
            }

            // Daño por contacto si el jugador no está en dash ni invulnerable
            if (player != null && !e.lethalPrimed && player.invulnTimer <= 0 && player.dashTimer <= 0) {
                if (intersects(player.px, player.py, player.pw, player.ph, e.x, e.y, e.w, e.h)) {
                    if (onPlayerHit != null) onPlayerHit.onHitPlayer(e.kind.contactDmg * contactScale);
                }
            }
        }

        // Resuelve detonaciones fuera del bucle principal para evitar modificaciones concurrentes
        for (ExtraEnemy bomber : exploding) {
            if (dead.contains(bomber)) continue;
            detonateBomber(bomber, player, regularEnemies, dead, onPlayerHit, onKill, onBlastEnemy, onBurst, texts, rand);
            dead.add(bomber);
        }

        if (!dead.isEmpty()) {
            enemies.removeAll(dead);
        }

        updateTurretBolts(enemyDt, player, level, onPlayerHit, onBurst);
    }

    private void updateShieldKnight(ExtraEnemy e, double dt, double gravityMult,
                                    Player player, LevelManager level) {
        if (player != null) {
            double dx = (player.px + player.pw / 2.0) - e.centerX();
            boolean wantsRight = dx >= 0;
            if (wantsRight != e.facingRight) {
                e.turnDelay += dt;
                if (e.turnDelay >= 0.48) {
                    e.facingRight = wantsRight;
                    e.turnDelay = 0.0;
                }
            } else {
                e.turnDelay = 0.0;
            }
            double dir = e.facingRight ? 1.0 : -1.0;
            if (Math.abs(dx) > 18) {
                e.vx += (dir * e.speed - e.vx) * Math.min(1.0, dt * 6.5);
            } else {
                e.vx *= Math.pow(0.08, dt);
            }
        }
        applyGravityAndMove(e, dt, gravityMult, level);
    }

    private void updateBomber(ExtraEnemy e, double dt, double gravityMult, Player player,
                              LevelManager level, List<FloatingText> texts,
                              List<ExtraEnemy> exploding) {
        if (e.primed) {
            e.vx *= Math.pow(0.05, dt);
            e.fuseTimer -= dt;
            if (e.fuseTimer <= 0) {
                exploding.add(e);
            }
            applyGravityAndMove(e, dt, gravityMult, level);
            return;
        }

        if (player != null) {
            double pCx = player.px + player.pw / 2.0;
            double pCy = player.py + player.ph / 2.0;
            double dist = Math.hypot(pCx - e.centerX(), pCy - e.centerY());
            e.facingRight = pCx >= e.centerX();
            double dir = e.facingRight ? 1.0 : -1.0;
            e.vx = dir * e.speed;

            if (e.onGround && pCy < e.y - 36 && Math.abs(pCx - e.centerX()) < 160) {
                e.vy = -445;
                e.onGround = false;
            }

            if (dist <= 92) {
                e.primed = true;
                e.fuseTimer = 0.92;
                if (texts != null) {
                    texts.add(new FloatingText(e.x + 6, e.y - 14, "¡!", new Color(255, 224, 96), 0.7));
                }
            }
        }
        applyGravityAndMove(e, dt, gravityMult, level);
    }

    private void updateTurret(ExtraEnemy e, double dt, Player player, LevelManager level,
                              List<FloatingText> texts) {
        if (player == null) return;
        double dx = (player.px + player.pw / 2.0) - e.centerX();
        double dy = (player.py + player.ph / 2.0) - (e.y + 12);
        e.facingRight = dx >= 0;

        if (e.pendingBurstShots > 0) {
            e.burstTimer -= dt;
            if (e.burstTimer <= 0) {
                fireTurretBolt(e);
                e.pendingBurstShots--;
                e.burstTimer = 0.18;
            }
            e.aimDist = computeLaserDistance(e, level, TURRET_LASER_RANGE);
            return;
        }

        if (e.chargeTimer > 0) {
            e.chargeTimer -= dt;
            // Sigue suavemente solo al inicio, luego fija la línea para que sea esquivable
            if (e.chargeTimer > 0.34) {
                e.aimAngle = Math.atan2(dy, dx);
            }
            e.aimDist = computeLaserDistance(e, level, TURRET_LASER_RANGE);
            if (e.chargeTimer <= 0) {
                fireTurretBolt(e);
                e.pendingBurstShots = 1;
                e.burstTimer = 0.18;
                e.fireCooldown = 2.65;
            }
            return;
        }

        e.aimAngle = Math.atan2(dy, dx);
        e.aimDist = computeLaserDistance(e, level, TURRET_LASER_RANGE);
        e.fireCooldown -= dt;
        if (e.fireCooldown <= 0 && Math.hypot(dx, dy) <= 680) {
            e.chargeTimer = 0.65;
            if (texts != null) {
                texts.add(new FloatingText(e.x - 4, e.y - 12, "LOCK", e.kind.accent, 0.45));
            }
        }
    }

    private double computeLaserDistance(ExtraEnemy e, LevelManager level, double maxDist) {
        if (level == null) return maxDist;
        double sx = e.centerX();
        double sy = e.y + 12;
        double cos = Math.cos(e.aimAngle);
        double sin = Math.sin(e.aimAngle);
        for (double d = 12.0; d <= maxDist; d += 12.0) {
            if (level.isSolidTile(sx + cos * d, sy + sin * d)) {
                return d;
            }
        }
        return maxDist;
    }

    private void fireTurretBolt(ExtraEnemy e) {
        double spd = 365.0;
        double dmg = 12.0 + Math.min(18.0, currentFloor * 1.0);
        double bx = e.centerX() + Math.cos(e.aimAngle) * 14;
        double by = e.y + 12 + Math.sin(e.aimAngle) * 14;
        bolts.add(new TurretBolt(bx, by, Math.cos(e.aimAngle) * spd, Math.sin(e.aimAngle) * spd, dmg));
    }

    private void applyGravityAndMove(ExtraEnemy e, double dt, double gravityMult, LevelManager level) {
        e.vy += 1180.0 * gravityMult * dt;
        double nextX = Math.max(TILE, Math.min(WIDTH - TILE - e.w, e.x + e.vx * dt));
        if (level != null && (level.isSolidTile(nextX, e.y + 4)
                || level.isSolidTile(nextX + e.w, e.y + 4)
                || level.isSolidTile(nextX, e.y + e.h - 4)
                || level.isSolidTile(nextX + e.w, e.y + e.h - 4))) {
            e.vx = 0;
        } else {
            e.x = nextX;
        }

        double prevBottom = e.y + e.h;
        double nextY = e.y + e.vy * dt;
        e.onGround = false;
        if (e.vy >= 0 && level != null) {
            int row = (int) ((nextY + e.h) / TILE);
            int c1 = (int) ((e.x + 4) / TILE);
            int c2 = (int) ((e.x + e.w - 4) / TILE);
            boolean hitSolid = level.isSolidCell(c1, row) || level.isSolidCell(c2, row);
            boolean hitPlatform = (level.isPlatformCell(c1, row) || level.isPlatformCell(c2, row))
                && prevBottom <= row * TILE + 8;
            if (hitSolid || hitPlatform) {
                e.y = row * TILE - e.h;
                e.vy = 0;
                e.onGround = true;
            } else {
                e.y = Math.min(HEIGHT - TILE - e.h, nextY);
            }
        } else if (e.vy < 0 && level != null && (level.isSolidTile(e.x + 4, nextY)
                || level.isSolidTile(e.x + e.w - 4, nextY))) {
            e.vy = 0;
        } else {
            e.y = Math.min(HEIGHT - TILE - e.h, nextY);
        }
    }

    private void detonateBomber(ExtraEnemy bomber, Player player, List<Enemy> regularEnemies,
                                List<ExtraEnemy> alreadyDead, PlayerHitCallback onPlayerHit,
                                KillCallback onKill, BlastEnemyCallback onBlastEnemy,
                                BurstFxCallback onBurst, List<FloatingText> texts, Random rand) {
        double cx = bomber.centerX();
        double cy = bomber.centerY();
        double blastR = BOMBER_BLAST_RADIUS;
        double playerBlastDmg = 18.0 + Math.min(20.0, currentFloor * 1.1);
        double enemyBlastDmg = 48.0 * hpScale;

        blastRings.add(new BlastRing(cx, cy, blastR, 0.36, new Color(255, 112, 42)));
        blastRings.add(new BlastRing(cx, cy, blastR * 0.65, 0.25, new Color(255, 232, 130)));
        if (onBurst != null) onBurst.onBurst(cx, cy, new Color(255, 138, 48), 16);

        if (player != null && player.invulnTimer <= 0 && player.dashTimer <= 0) {
            double pDist = Math.hypot((player.px + player.pw / 2.0) - cx,
                                      (player.py + player.ph / 2.0) - cy);
            if (pDist <= blastR) {
                if (onPlayerHit != null) onPlayerHit.onHitPlayer(playerBlastDmg);
            }
        }

        // Fuego amigo táctico sobre enemigos regulares
        if (regularEnemies != null && onBlastEnemy != null) {
            List<Enemy> snap = new ArrayList<>(regularEnemies);
            for (Enemy en : snap) {
                double ex = en.x + en.w / 2.0;
                double ey = en.y + en.h / 2.0;
                if (Math.hypot(ex - cx, ey - cy) <= blastR + Math.max(en.w, en.h) * 0.4) {
                    double ang = Math.atan2(ey - cy, ex - cx);
                    onBlastEnemy.onBlastEnemy(en, enemyBlastDmg,
                        new Color(255, 138, 48), Math.cos(ang) * 260, -210);
                }
            }
        }

        // Daño en cadena a otros enemigos extra
        for (ExtraEnemy other : enemies) {
            if (other == bomber || alreadyDead.contains(other) || other.lethalPrimed) continue;
            if (Math.hypot(other.centerX() - cx, other.centerY() - cy) <= blastR) {
                double prevHp = Math.max(0.0, other.hp);
                other.hp -= enemyBlastDmg;
                double dealt = Math.min(prevHp, enemyBlastDmg);
                other.hitFlash = 0.14;
                if (bomber.killedByPlayer && dealt > 0 && damagedCallback != null) {
                    damagedCallback.onDamaged(dealt, other.maxHp, false);
                }
                if (other.hp <= 0) {
                    if (other.kind == Kind.BOMBER) {
                        other.primed = true;
                        other.lethalPrimed = true;
                        other.killedByPlayer = other.killedByPlayer || bomber.killedByPlayer;
                        other.fuseTimer = Math.min(other.fuseTimer > 0 ? other.fuseTimer : 0.25, 0.25);
                        other.hp = 0;
                    } else {
                        alreadyDead.add(other);
                        if (onBurst != null) onBurst.onBurst(other.centerX(), other.centerY(), other.kind.accent, 10);
                        rewardKill(other, onKill, rand);
                    }
                }
            }
        }

        if (bomber.killedByPlayer) {
            rewardKill(bomber, onKill, rand);
        }
        if (texts != null) {
            texts.add(new FloatingText(cx - 24, cy - 22, "¡BOOM!", new Color(255, 165, 58), 0.75));
        }
    }

    private void updateTurretBolts(double enemyDt, Player player, LevelManager level,
                                   PlayerHitCallback onPlayerHit, BurstFxCallback onBurst) {
        Iterator<TurretBolt> it = bolts.iterator();
        while (it.hasNext()) {
            TurretBolt b = it.next();
            b.age += enemyDt;
            b.x += b.vx * enemyDt;
            b.y += b.vy * enemyDt;

            if (b.x < -30 || b.x > WIDTH + 30 || b.y < -30 || b.y > HEIGHT + 30 || b.age > 5.0
                    || (level != null && level.isSolidTile(b.x, b.y))) {
                if (onBurst != null) onBurst.onBurst(b.x, b.y, Kind.TURRET.accent, 3);
                it.remove();
                continue;
            }

            if (player != null && player.invulnTimer <= 0 && player.dashTimer <= 0) {
                double closestX = Math.max(player.px, Math.min(b.x, player.px + player.pw));
                double closestY = Math.max(player.py, Math.min(b.y, player.py + player.ph));
                if (Math.hypot(b.x - closestX, b.y - closestY) <= b.radius) {
                    if (onPlayerHit != null) onPlayerHit.onHitPlayer(b.dmg);
                    it.remove();
                }
            }
        }
    }

    /**
     * Aplica daño a un enemigo extra respetando el escudo frontal del Caballero.
     * Devuelve el daño efectivo infligido (acotado a la vida restante).
     */
    public double damage(ExtraEnemy e, double rawDmg, double srcX, double srcY,
                         double knockX, double knockY, boolean applyBurn, double burnDps,
                         boolean ignoreShield, List<FloatingText> texts,
                         KillCallback onKill, BurstFxCallback onBurst, Random rand) {
        return damage(e, rawDmg, srcX, srcY, knockX, knockY, applyBurn, burnDps,
            ignoreShield, false, texts, onKill, onBurst, rand);
    }

    public double damage(ExtraEnemy e, double rawDmg, double srcX, double srcY,
                         double knockX, double knockY, boolean applyBurn, double burnDps,
                         boolean ignoreShield, boolean isCrit, List<FloatingText> texts,
                         KillCallback onKill, BurstFxCallback onBurst, Random rand) {
        if (e == null || e.lethalPrimed || rawDmg <= 0) return 0.0;

        double dmg = rawDmg;
        boolean blocked = false;
        boolean flanked = false;

        if (e.kind == Kind.SHIELD_KNIGHT && !ignoreShield) {
            boolean hitFromFront = (srcX >= e.centerX()) == e.facingRight;
            boolean fromAbove = (e.centerY() - srcY) > 26 && Math.abs(e.centerX() - srcX) < 28;
            if (hitFromFront && !fromAbove) {
                dmg *= 0.25;
                blocked = true;
            } else if (!hitFromFront) {
                dmg *= 1.25;
                flanked = true;
            }
        }

        double prevHp = Math.max(0.0, e.hp);
        e.hp -= dmg;
        double dealt = Math.min(prevHp, dmg);
        e.hitFlash = 0.12;
        if (dealt > 0 && damagedCallback != null) {
            damagedCallback.onDamaged(dealt, e.maxHp, isCrit);
        }
        if (applyBurn && !blocked) {
            e.burnTimer = 2.6;
            e.burnDps = Math.max(e.burnDps, burnDps);
        }

        if (e.kind != Kind.TURRET) {
            double kScale = blocked ? 0.25 : 1.0;
            e.vx += knockX * kScale * 0.55;
            e.vy += knockY * kScale * 0.4;
        }

        if (texts != null) {
            if (blocked) {
                texts.add(new FloatingText(e.x - 10, e.y - 12,
                    "BLOQ -" + (int) Math.round(dmg), new Color(155, 210, 255), 0.65));
            } else if (flanked) {
                texts.add(new FloatingText(e.x - 12, e.y - 14,
                    "FLANCO -" + (int) Math.round(dmg), new Color(255, 214, 64), 0.72));
            } else {
                texts.add(new FloatingText(e.x + 2, e.y - 10,
                    "-" + (int) Math.round(dmg), e.kind.accent, 0.55));
            }
        }

        if (onBurst != null) {
            onBurst.onBurst(e.centerX(), e.centerY(),
                blocked ? new Color(185, 225, 255) : e.kind.accent, blocked ? 4 : 5);
        }

        if (e.hp <= 0) {
            List<ExtraEnemy> removeNow = new ArrayList<>();
            List<ExtraEnemy> exploding = new ArrayList<>();
            handleDeath(e, true, removeNow, exploding, texts, onKill, onBurst, rand);
            if (!removeNow.isEmpty()) enemies.removeAll(removeNow);
        }
        return dealt;
    }

    private void handleDeath(ExtraEnemy e, boolean byPlayer, List<ExtraEnemy> removeNow,
                             List<ExtraEnemy> exploding, List<FloatingText> texts,
                             KillCallback onKill, BurstFxCallback onBurst, Random rand) {
        if (e.kind == Kind.BOMBER && !e.lethalPrimed) {
            // Breve mecha final antes de estallar para que el jugador pueda esquivar
            e.primed = true;
            e.lethalPrimed = true;
            e.killedByPlayer = byPlayer;
            e.fuseTimer = Math.min(e.fuseTimer > 0 ? e.fuseTimer : 0.52, 0.52);
            e.hp = 0;
            if (texts != null) {
                texts.add(new FloatingText(e.x - 8, e.y - 16, "¡VA A ESTALLAR!", new Color(255, 196, 72), 0.6));
            }
            return;
        }
        removeNow.add(e);
        if (onBurst != null) onBurst.onBurst(e.centerX(), e.centerY(), e.kind.accent, 10);
        if (byPlayer) rewardKill(e, onKill, rand);
    }

    private void rewardKill(ExtraEnemy e, KillCallback onKill, Random rand) {
        if (onKill == null) return;
        int coins = 3 + ((rand != null) ? rand.nextInt(3) : 1);
        boolean potion = (rand != null) && rand.nextDouble() < 0.16;
        onKill.onKill(e.centerX(), e.centerY(), coins, potion);
    }

    /**
     * Atajo para golpear enemigos extra con ataques circulares (Espada 360°, ondas, dash).
     */
    public int hitInCircle(double cx, double cy, double radius, double dmg,
                           boolean applyBurn, double burnDps, boolean ignoreShield,
                           List<FloatingText> texts, KillCallback onKill,
                           BurstFxCallback onBurst, Random rand) {
        int hits = 0;
        List<ExtraEnemy> snap = new ArrayList<>(enemies);
        for (ExtraEnemy e : snap) {
            if (e.lethalPrimed) continue;
            double closestX = Math.max(e.x, Math.min(cx, e.x + e.w));
            double closestY = Math.max(e.y, Math.min(cy, e.y + e.h));
            if (Math.hypot(cx - closestX, cy - closestY) <= radius) {
                double dir = (e.centerX() >= cx) ? 1.0 : -1.0;
                damage(e, dmg, cx, cy, dir * 180, -110, applyBurn, burnDps,
                    ignoreShield, texts, onKill, onBurst, rand);
                hits++;
            }
        }
        return hits;
    }

    /**
     * Atajo para golpear enemigos extra con un punto/proyectil (Ballesta, etc.).
     */
    public ExtraEnemy findHitByPoint(double px, double py, double radius) {
        for (ExtraEnemy e : enemies) {
            if (e.lethalPrimed) continue;
            double closestX = Math.max(e.x, Math.min(px, e.x + e.w));
            double closestY = Math.max(e.y, Math.min(py, e.y + e.h));
            if (Math.hypot(px - closestX, py - closestY) <= radius) return e;
        }
        return null;
    }

    public int deflectBoltsInRadius(double cx, double cy, double radius, BurstFxCallback onBurst) {
        int removed = 0;
        Iterator<TurretBolt> it = bolts.iterator();
        while (it.hasNext()) {
            TurretBolt b = it.next();
            if (Math.hypot(b.x - cx, b.y - cy) <= radius + b.radius) {
                if (onBurst != null) onBurst.onBurst(b.x, b.y, new Color(165, 240, 255), 3);
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public ExtraEnemy findNearest(double x, double y, double maxDist) {
        ExtraEnemy best = null;
        double bestD = maxDist;
        for (ExtraEnemy e : enemies) {
            if (e.lethalPrimed) continue;
            double d = Math.hypot(e.centerX() - x, e.centerY() - y);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    public void render(Graphics2D g, double animTime) {
        // Anillos de explosión
        for (BlastRing r : blastRings) {
            float prog = (float) Math.max(0.0, Math.min(1.0, r.life / r.maxLife));
            double rad = 12 + (r.maxR - 12) * (1.0 - prog);
            int alpha = Math.max(0, Math.min(255, (int) (220 * prog)));
            g.setColor(new Color(r.color.getRed(), r.color.getGreen(), r.color.getBlue(), alpha / 4));
            g.fillOval((int) (r.x - rad), (int) (r.y - rad), (int) (rad * 2), (int) (rad * 2));
            g.setColor(new Color(r.color.getRed(), r.color.getGreen(), r.color.getBlue(), alpha));
            g.setStroke(new BasicStroke(Math.max(1.5f, 5f * prog)));
            g.drawOval((int) (r.x - rad), (int) (r.y - rad), (int) (rad * 2), (int) (rad * 2));
            g.setStroke(new BasicStroke(1f));
        }

        // Enemigos extra
        for (ExtraEnemy e : enemies) {
            if (e.kind == Kind.SHIELD_KNIGHT) {
                drawShieldKnight(g, e, animTime);
            } else if (e.kind == Kind.BOMBER) {
                drawBomber(g, e, animTime);
            } else {
                drawTurret(g, e, animTime);
            }

            // Barra de vida compacta sobre cada enemigo dañado
            if (!e.lethalPrimed && e.hp < e.maxHp) {
                int bw = e.w + 4;
                int bx = (int) e.x - 2;
                int by = (int) e.y - 8;
                g.setColor(new Color(14, 12, 24, 215));
                g.fillRect(bx, by, bw, 4);
                g.setColor(e.kind.accent);
                g.fillRect(bx, by, (int) (bw * Math.max(0.0, e.hp / e.maxHp)), 4);
            }
        }

        // Proyectiles de las torretas
        for (TurretBolt b : bolts) {
            g.setColor(new Color(196, 108, 255, 95));
            g.fillOval((int) (b.x - 10), (int) (b.y - 10), 20, 20);
            g.setColor(new Color(214, 128, 255));
            g.fillOval((int) (b.x - b.radius), (int) (b.y - b.radius), (int) (b.radius * 2), (int) (b.radius * 2));
            g.setColor(Color.WHITE);
            g.fillOval((int) (b.x - 3), (int) (b.y - 3), 6, 6);
        }
    }

    private void drawShieldKnight(Graphics2D g, ExtraEnemy e, double animTime) {
        int x = (int) e.x, y = (int) e.y;
        int bob = (Math.abs(e.vx) > 8) ? (int) (Math.sin(animTime * 11) * 2) : 0;

        // Cuerpo blindado
        g.setColor(e.hitFlash > 0 ? Color.WHITE : new Color(56, 72, 102));
        g.fillRoundRect(x + 4, y + 12 + bob, e.w - 8, e.h - 16, 6, 6);
        g.setColor(new Color(145, 178, 218));
        g.drawRoundRect(x + 4, y + 12 + bob, e.w - 8, e.h - 16, 6, 6);

        // Yelmo
        g.setColor(e.hitFlash > 0 ? Color.WHITE : new Color(84, 106, 145));
        g.fillRoundRect(x + 6, y + bob, e.w - 12, 16, 5, 5);
        g.setColor(new Color(255, 198, 92));
        int visorX = e.facingRight ? x + 15 : x + 9;
        g.fillRect(visorX, y + 6 + bob, 8, 3);

        // Escudo pesado frontal
        int sx = e.facingRight ? (x + e.w - 7) : (x - 4);
        g.setColor(new Color(115, 168, 224));
        g.fillRoundRect(sx, y + 8 + bob, 11, e.h - 12, 4, 4);
        g.setColor(Color.WHITE);
        g.drawRoundRect(sx, y + 8 + bob, 11, e.h - 12, 4, 4);
        g.fillRect(sx + 4, y + 12 + bob, 3, e.h - 20);
    }

    private void drawBomber(Graphics2D g, ExtraEnemy e, double animTime) {
        int cx = (int) e.centerX(), cy = (int) e.centerY();

        if (e.primed) {
            // Círculo de aviso del radio real de explosión
            int rWarn = (int) BOMBER_BLAST_RADIUS;
            int pulseAlpha = 60 + (int) (Math.abs(Math.sin(animTime * 22)) * 110);
            g.setColor(new Color(255, 82, 42, pulseAlpha / 3));
            g.fillOval(cx - rWarn, cy - rWarn, rWarn * 2, rWarn * 2);
            g.setColor(new Color(255, 168, 72, Math.min(255, pulseAlpha + 40)));
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                1f, new float[]{8f, 6f}, (float) (animTime * 30)));
            g.drawOval(cx - rWarn, cy - rWarn, rWarn * 2, rWarn * 2);
            g.setStroke(new BasicStroke(1f));
        }

        int swell = e.primed ? (int) (Math.abs(Math.sin(animTime * 28)) * 5) : 0;
        int r = e.w / 2 + swell;

        boolean flashWhite = e.hitFlash > 0 || (e.primed && ((int) (animTime * 20) % 2 == 0));
        g.setColor(flashWhite ? new Color(255, 240, 185) : new Color(62, 26, 28));
        g.fillOval(cx - r, cy - r, r * 2, r * 2);
        g.setColor(flashWhite ? Color.WHITE : new Color(255, 112, 48));
        g.setStroke(new BasicStroke(2.2f));
        g.drawOval(cx - r, cy - r, r * 2, r * 2);
        g.setStroke(new BasicStroke(1f));

        // Núcleo brillante y mecha
        g.setColor(new Color(255, 212, 72));
        g.fillOval(cx - 6, cy - 4, 12, 12);
        g.setColor(Color.WHITE);
        g.fillOval(cx - 2, cy, 4, 4);

        g.setColor(new Color(255, 145, 42));
        g.fillRect(cx - 2, cy - r - 6, 4, 7);
    }

    private void drawTurret(Graphics2D g, ExtraEnemy e, double animTime) {
        int x = (int) e.x, y = (int) e.y;
        int cx = (int) e.centerX(), eyeY = y + 12;

        // Línea de láser de advertencia antes de disparar (recortada contra muros)
        if (e.chargeTimer > 0) {
            int ex = (int) (cx + Math.cos(e.aimAngle) * e.aimDist);
            int ey = (int) (eyeY + Math.sin(e.aimAngle) * e.aimDist);
            int alpha = 100 + (int) (Math.abs(Math.sin(animTime * 26)) * 130);
            g.setColor(new Color(224, 108, 255, Math.min(255, alpha)));
            g.setStroke(new BasicStroke(e.chargeTimer < 0.25 ? 2.6f : 1.4f,
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{8f, 6f}, 0f));
            g.drawLine(cx, eyeY, ex, ey);
            g.setStroke(new BasicStroke(1f));
        }

        // Base de piedra rúnica
        Polygon body = new Polygon(
            new int[]{x + 2, x + e.w - 2, x + e.w - 7, x + 7},
            new int[]{y + e.h, y + e.h, y + 6, y + 6},
            4
        );
        g.setColor(e.hitFlash > 0 ? Color.WHITE : new Color(56, 48, 76));
        g.fillPolygon(body);
        g.setColor(e.kind.accent);
        g.setStroke(new BasicStroke(1.8f));
        g.drawPolygon(body);
        g.setStroke(new BasicStroke(1f));

        // Orbe/ojo superior que apunta hacia el jugador
        int pupilX = (int) (cx + Math.cos(e.aimAngle) * 4);
        int pupilY = (int) (eyeY + Math.sin(e.aimAngle) * 4);
        g.setColor(new Color(188, 96, 255, 105));
        g.fillOval(cx - 11, eyeY - 11, 22, 22);
        g.setColor(e.chargeTimer > 0 ? new Color(255, 228, 128) : new Color(214, 128, 255));
        g.fillOval(cx - 7, eyeY - 7, 14, 14);
        g.setColor(Color.WHITE);
        g.fillOval(pupilX - 2, pupilY - 2, 4, 4);
    }

    private boolean intersects(double ax, double ay, double aw, double ah,
                               double bx, double by, double bw, double bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
    }

    public List<ExtraEnemy> getEnemies() { return enemies; }
    public int getCount() { return enemies.size(); }
    public boolean isClear() { return enemies.isEmpty(); }
}