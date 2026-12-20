package cryptclimber.world;

import static cryptclimber.config.GameConfig.COLS;
import static cryptclimber.config.GameConfig.ROWS;
import static cryptclimber.config.GameConfig.TILE;
import cryptclimber.config.GameConfig;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Player;
import cryptclimber.model.WorldItems.Spike;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Gestiona elementos dinámicos por piso: plataformas móviles y frágiles,
 * muelles de salto, pinchos retráctiles y urnas/barriles rompibles.
 */
public class DynamicWorldSystem {

    private static final double CRUMBLE_SHAKE_DUR = 0.65;
    private static final double CRUMBLE_RESPAWN_DUR = 3.20;
    private static final double PAD_COMPRESS_DUR = 0.34;
    private static final double PAD_COOLDOWN_DUR = 0.16;
    private static final double PAD_BOOST_VY = -710.0;
    private static final int MAX_DEBRIS_PARTICLES = 140;

    public enum CrumbleState {
        SOLID, SHAKING, BROKEN
    }

    public enum SpikeState {
        HIDDEN, WARNING, EXTENDED
    }

    public enum PropType {
        URN, BARREL
    }

    @FunctionalInterface
    public interface PlayerHitCallback {
        void onHitPlayer(double dmg);
    }

    @FunctionalInterface
    public interface BreakLootCallback {
        void onLoot(double cx, double cy, int coins, boolean dropPotion);
    }

    public static class PlatformResult {
        public boolean landed = false;
        public boolean bounced = false;
        public double newY = 0.0;
        public double carryDx = 0.0;
        public double bounceVy = 0.0;
    }

    public static class MovingPlatform {
        public double x, y, prevX, prevY, dx, dy;
        public final double startX, startY, endX, endY;
        public final double w, h;
        public final double speed;
        public double phase;

        MovingPlatform(double startX, double startY, double endX, double endY,
                       double w, double h, double speed, double initialPhase) {
            this.startX = startX;
            this.startY = startY;
            this.endX = endX;
            this.endY = endY;
            this.w = w;
            this.h = h;
            this.speed = speed;
            this.phase = initialPhase;
            double t = 0.5 - 0.5 * Math.cos(phase);
            this.x = startX + (endX - startX) * t;
            this.y = startY + (endY - startY) * t;
            this.prevX = this.x;
            this.prevY = this.y;
        }
    }

    public static class CrumblePlatform {
        public final double x, y, w, h;
        public CrumbleState state = CrumbleState.SOLID;
        public double timer = 0.0;

        CrumblePlatform(double x, double y, double w, double h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public boolean isSolid() {
            return state != CrumbleState.BROKEN;
        }
    }

    public static class JumpPad {
        public final double x, y, w, h;
        public final double boostVy;
        public double compressTimer = 0.0;
        public double cooldownTimer = 0.0;

        JumpPad(double x, double y, double w, double h, double boostVy) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.boostVy = boostVy;
        }
    }

    public static class RetractSpike {
        public final double x, y, w, h;
        public final double dmg;
        public SpikeState state = SpikeState.HIDDEN;
        public double timer = 0.0;

        private static final double HIDDEN_DUR = 1.90;
        private static final double WARN_DUR = 0.55;
        private static final double EXTEND_DUR = 1.35;

        RetractSpike(double x, double y, double w, double h, double dmg, double initialOffset) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.dmg = dmg;

            double cycle = HIDDEN_DUR + WARN_DUR + EXTEND_DUR;
            double off = Math.abs(initialOffset) % cycle;
            if (off < HIDDEN_DUR) {
                this.state = SpikeState.HIDDEN;
                this.timer = HIDDEN_DUR - off;
            } else if (off < HIDDEN_DUR + WARN_DUR) {
                this.state = SpikeState.WARNING;
                this.timer = HIDDEN_DUR + WARN_DUR - off;
            } else {
                this.state = SpikeState.EXTENDED;
                this.timer = cycle - off;
            }
        }
    }

    public static class BreakableProp {
        public final PropType type;
        public final double x, y, w, h;

        BreakableProp(PropType type, double x, double y, double w, double h) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        public double centerX() { return x + w / 2.0; }
        public double centerY() { return y + h / 2.0; }
    }

    private static class DebrisParticle {
        double x, y, vx, vy, size, life;
        final double maxLife;
        final Color color;

        DebrisParticle(double x, double y, double vx, double vy, double size, double life, Color color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.size = size;
            this.life = life;
            this.maxLife = life;
            this.color = color;
        }
    }

    private static class RingFx {
        final double x, y, maxR, maxLife;
        double life;
        final Color color;

        RingFx(double x, double y, double maxR, double maxLife, Color color) {
            this.x = x;
            this.y = y;
            this.maxR = maxR;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
        }
    }

    private final List<MovingPlatform> movingPlatforms = new ArrayList<>();
    private final List<CrumblePlatform> crumblePlatforms = new ArrayList<>();
    private final List<JumpPad> jumpPads = new ArrayList<>();
    private final List<RetractSpike> retractSpikes = new ArrayList<>();
    private final List<BreakableProp> props = new ArrayList<>();
    private final List<DebrisParticle> debris = new ArrayList<>();
    private final List<RingFx> rings = new ArrayList<>();

    private final Random fxRand = new Random();
    private Color biomeAccent = new Color(132, 162, 214);
    private int brokenPropsTotal = 0;

    public void resetForRun() {
        brokenPropsTotal = 0;
        clearFloor();
    }

    public void clearFloor() {
        movingPlatforms.clear();
        crumblePlatforms.clear();
        jumpPads.clear();
        retractSpikes.clear();
        props.clear();
        debris.clear();
        rings.clear();
    }

    public void spawnForFloor(int floorNum, boolean isBossFloor, LevelManager level,
                              Player player, Random rand) {
        clearFloor();
        if (level == null || rand == null) return;

        int safeFloor = Math.max(1, floorNum);
        biomeAccent = getBiomeAccent(safeFloor);
        double playerCx = (player != null) ? (player.px + player.pw / 2.0) : 140.0;

        if (isBossFloor) {
            // En salas de jefe: solo ayudas de movilidad y 2 urnas/barriles (sin pinchos retráctiles)
            spawnJumpPads(2, level, playerCx, rand);
            spawnMovingPlatforms(1, level, rand);
            spawnProps(2, level, playerCx, rand);
            return;
        }

        int movingCount = (safeFloor == 1) ? 1 : (1 + rand.nextInt(2));
        int crumbleCount = (safeFloor == 1) ? 1 : (1 + rand.nextInt(Math.min(3, 1 + safeFloor / 2)));
        int padCount = (safeFloor < 3) ? 1 : (1 + rand.nextInt(2));
        int spikeCount = (safeFloor == 1) ? 1 : Math.min(3, 1 + safeFloor / 2);
        int propCount = 3 + rand.nextInt(3);

        spawnMovingPlatforms(movingCount, level, rand);
        spawnCrumblePlatforms(crumbleCount, level, rand);
        spawnJumpPads(padCount, level, playerCx, rand);
        spawnRetractSpikes(spikeCount, safeFloor, level, playerCx, rand);
        spawnProps(propCount, level, playerCx, rand);
    }

    private void spawnMovingPlatforms(int target, LevelManager level, Random rand) {
        double platW = TILE * 2.4;
        double platH = 14.0;

        for (int n = 0; n < target; n++) {
            boolean horizontal = (n % 2 == 0) || rand.nextBoolean();
            boolean placed = false;

            for (int attempt = 0; attempt < 30 && !placed; attempt++) {
                if (horizontal) {
                    int r = 5 + rand.nextInt(Math.max(1, ROWS - 9));
                    int spanCols = 6 + rand.nextInt(3);
                    int cStart = 2 + rand.nextInt(Math.max(1, COLS - 4 - spanCols));

                    if (!isAreaClear(level, cStart, r - 1, spanCols, 2)) continue;
                    double sx = cStart * TILE;
                    double ex = (cStart + spanCols) * TILE - platW;
                    double py = r * TILE + 8;
                    if (ex <= sx + 48 || overlapsMovingEnvelope(sx, py, ex, py, platW, platH)) continue;

                    movingPlatforms.add(new MovingPlatform(
                        sx, py, ex, py, platW, platH,
                        1.15 + rand.nextDouble() * 0.55, rand.nextDouble() * Math.PI * 2.0
                    ));
                    placed = true;
                } else {
                    int c = 3 + rand.nextInt(Math.max(1, COLS - 9));
                    int spanRows = 4 + rand.nextInt(2);
                    int rTop = 4 + rand.nextInt(Math.max(1, ROWS - 6 - spanRows));

                    if (!isAreaClear(level, c, rTop, 3, spanRows + 1)) continue;
                    double px = c * TILE + 8;
                    double sy = (rTop + spanRows) * TILE;
                    double ey = rTop * TILE + 12;
                    if (sy <= ey + 64 || overlapsMovingEnvelope(px, sy, px, ey, platW, platH)) continue;

                    movingPlatforms.add(new MovingPlatform(
                        px, sy, px, ey, platW, platH,
                        1.10 + rand.nextDouble() * 0.45, rand.nextDouble() * Math.PI * 2.0
                    ));
                    placed = true;
                }
            }
        }
    }

    private void spawnCrumblePlatforms(int target, LevelManager level, Random rand) {
        double platW = TILE * 2.0;
        double platH = 14.0;

        for (int n = 0; n < target; n++) {
            for (int attempt = 0; attempt < 30; attempt++) {
                int c = 2 + rand.nextInt(Math.max(1, COLS - 6));
                int r = 5 + rand.nextInt(Math.max(1, ROWS - 8));

                if (!isAreaClear(level, c, r - 1, 2, 3)) continue;
                double px = c * TILE;
                double py = r * TILE + 6;
                if (isNearPortal(level, px, py, platW, platH, 10)) continue;
                if (overlapsAnyCrumble(px, py, platW) || overlapsMovingEnvelope(px, py, px, py, platW, platH)) continue;

                crumblePlatforms.add(new CrumblePlatform(px, py, platW, platH));
                break;
            }
        }
    }

    private void spawnJumpPads(int target, LevelManager level, double playerCx, Random rand) {
        double padW = Math.max(28, TILE - 6);
        double padH = 12.0;

        for (int n = 0; n < target; n++) {
            for (int attempt = 0; attempt < 35; attempt++) {
                int c = 2 + rand.nextInt(Math.max(1, COLS - 4));
                int r = ROWS - 2;
                if (r < 4 || r >= ROWS - 1) continue;
                if (level.map[r][c] != 0 || level.map[r + 1][c] != 1) continue;
                if (!isAreaClear(level, c, r - 4, 1, 4)) continue;

                double px = c * TILE + (TILE - padW) / 2.0;
                double py = (r + 1) * TILE - padH;

                if (Math.abs((px + padW / 2.0) - playerCx) < 120) continue;
                if (isNearPortal(level, px, py, padW, padH, 16)) continue;
                if (hasStaticSpikeNear(level.spikes, px, TILE)) continue;
                if (hasJumpPadNear(px, py, 140)) continue;

                jumpPads.add(new JumpPad(px, py, padW, padH, PAD_BOOST_VY));
                break;
            }
        }
    }

    private void spawnRetractSpikes(int target, int floorNum, LevelManager level,
                                    double playerCx, Random rand) {
        double w = TILE - 4;
        double h = 18.0;
        double dmg = 14.0 + Math.min(14.0, (Math.max(1, floorNum) - 1) * 1.4);

        for (int n = 0; n < target; n++) {
            for (int attempt = 0; attempt < 35; attempt++) {
                int c = 3 + rand.nextInt(Math.max(1, COLS - 6));
                int r = ROWS - 2;
                if (r < 2 || r >= ROWS - 1) continue;
                if (level.map[r][c] != 0 || level.map[r + 1][c] != 1) continue;

                double sx = c * TILE + 2;
                double sy = (r + 1) * TILE - h;

                if (Math.abs((sx + w / 2.0) - playerCx) < 175) continue;
                if (isNearPortal(level, sx, sy, w, h, 28)) continue;
                if (hasStaticSpikeNear(level.spikes, sx, TILE)) continue;
                if (hasJumpPadNear(sx, sy, TILE + 18)) continue;
                if (hasRetractSpikeNear(sx, sy, TILE * 2.2)) continue;

                retractSpikes.add(new RetractSpike(sx, sy, w, h, dmg, n * 1.25 + rand.nextDouble()));
                break;
            }
        }
    }

    private void spawnProps(int target, LevelManager level, double playerCx, Random rand) {
        for (int n = 0; n < target; n++) {
            for (int attempt = 0; attempt < 35; attempt++) {
                int c = 2 + rand.nextInt(Math.max(1, COLS - 4));
                int r = ROWS - 2;

                // La mitad de los intentos prueban plataformas elevadas (sólidas = 1 o atravesables = 2)
                if (rand.nextDouble() < 0.5) {
                    List<Integer> elevated = new ArrayList<>();
                    for (int rr = 4; rr < ROWS - 2; rr++) {
                        int below = level.map[rr + 1][c];
                        if (level.map[rr][c] == 0 && level.map[rr - 1][c] == 0 && (below == 1 || below == 2)) {
                            elevated.add(rr);
                        }
                    }
                    if (!elevated.isEmpty()) r = elevated.get(rand.nextInt(elevated.size()));
                }

                if (r < 2 || r >= ROWS - 1) continue;
                int below = level.map[r + 1][c];
                if (level.map[r][c] != 0 || (below != 1 && below != 2)) continue;

                PropType type = rand.nextBoolean() ? PropType.URN : PropType.BARREL;
                double pw = (type == PropType.URN) ? 22 : 24;
                double ph = (type == PropType.URN) ? 26 : 24;
                double px = c * TILE + (TILE - pw) / 2.0;
                double py = (r + 1) * TILE - ph;

                if (Math.abs((px + pw / 2.0) - playerCx) < 85) continue;
                if (isNearPortal(level, px, py, pw, ph, 16)) continue;
                if (hasStaticSpikeNear(level.spikes, px, TILE * 0.9)) continue;
                if (hasJumpPadNear(px, py, TILE)) continue;
                if (hasRetractSpikeNear(px, py, TILE * 0.9)) continue;
                if (hasPropNear(px, py, 44)) continue;

                props.add(new BreakableProp(type, px, py, pw, ph));
                break;
            }
        }
    }

    public void update(double dt, Player player, List<FloatingText> texts,
                       PlayerHitCallback onPlayerHit, BreakLootCallback onLoot) {
        if (dt <= 0) return;

        // 1. Plataformas móviles
        for (MovingPlatform p : movingPlatforms) {
            p.prevX = p.x;
            p.prevY = p.y;
            p.phase += p.speed * dt;
            double t = 0.5 - 0.5 * Math.cos(p.phase);
            p.x = p.startX + (p.endX - p.startX) * t;
            p.y = p.startY + (p.endY - p.startY) * t;
            p.dx = p.x - p.prevX;
            p.dy = p.y - p.prevY;
        }

        // 2. Plataformas frágiles
        for (CrumblePlatform cp : crumblePlatforms) {
            if (cp.state == CrumbleState.SHAKING) {
                cp.timer -= dt;
                if (debris.size() < MAX_DEBRIS_PARTICLES && fxRand.nextDouble() < dt * 14) {
                    debris.add(new DebrisParticle(
                        cp.x + fxRand.nextDouble() * cp.w, cp.y + cp.h,
                        (fxRand.nextDouble() - 0.5) * 40, 20 + fxRand.nextDouble() * 45,
                        3.5, 0.35, new Color(160, 148, 134)
                    ));
                }
                if (cp.timer <= 0) {
                    cp.state = CrumbleState.BROKEN;
                    cp.timer = CRUMBLE_RESPAWN_DUR;
                    spawnDebris(cp.x + cp.w / 2.0, cp.y + cp.h / 2.0, new Color(138, 128, 120), 10);
                }
            } else if (cp.state == CrumbleState.BROKEN) {
                cp.timer -= dt;
                if (cp.timer <= 0) {
                    cp.state = CrumbleState.SOLID;
                    cp.timer = 0.0;
                    rings.add(new RingFx(cp.x + cp.w / 2.0, cp.y + cp.h / 2.0, 42, 0.25, biomeAccent));
                }
            }
        }

        // 3. Muelles de salto
        for (JumpPad pad : jumpPads) {
            if (pad.compressTimer > 0) pad.compressTimer = Math.max(0.0, pad.compressTimer - dt);
            if (pad.cooldownTimer > 0) pad.cooldownTimer = Math.max(0.0, pad.cooldownTimer - dt);
        }

        // 4. Pinchos retráctiles (máximo 1 impacto por tick)
        boolean hitPlayerThisTick = false;
        for (RetractSpike sp : retractSpikes) {
            sp.timer -= dt;
            if (sp.timer <= 0) {
                if (sp.state == SpikeState.HIDDEN) {
                    sp.state = SpikeState.WARNING;
                    sp.timer = RetractSpike.WARN_DUR;
                } else if (sp.state == SpikeState.WARNING) {
                    sp.state = SpikeState.EXTENDED;
                    sp.timer = RetractSpike.EXTEND_DUR;
                } else {
                    sp.state = SpikeState.HIDDEN;
                    sp.timer = RetractSpike.HIDDEN_DUR;
                }
            }

            if (!hitPlayerThisTick && sp.state == SpikeState.EXTENDED && player != null
                    && player.invulnTimer <= 0 && player.dashTimer <= 0) {
                if (intersects(player.px + 3, player.py + 4, player.pw - 6, player.ph - 4,
                               sp.x + 3, sp.y + 4, sp.w - 6, sp.h - 2)) {
                    hitPlayerThisTick = true;
                    if (onPlayerHit != null) onPlayerHit.onHitPlayer(sp.dmg);
                }
            }
        }

        // 5. Romper urnas/barriles atravesándolos con dash
        if (player != null && player.dashTimer > 0) {
            hitPropsByRect(player.px - 4, player.py - 2, player.pw + 8, player.ph + 4, texts, onLoot);
        }

        // 6. Partículas de escombros y ondas
        Iterator<DebrisParticle> pit = debris.iterator();
        while (pit.hasNext()) {
            DebrisParticle d = pit.next();
            d.life -= dt;
            if (d.life <= 0) {
                pit.remove();
            } else {
                d.vy += 680.0 * dt;
                d.x += d.vx * dt;
                d.y += d.vy * dt;
            }
        }

        rings.removeIf(r -> {
            r.life -= dt;
            return r.life <= 0;
        });
    }

    /**
     * Resuelve aterrizaje del jugador sobre plataformas móviles/frágiles y muelles.
     * Llamar justo después de mover al jugador verticalmente en GamePanel.
     */
    public PlatformResult resolvePlayerPlatforms(Player player, double playerVy, double prevBottom) {
        PlatformResult res = new PlatformResult();
        if (player == null) return res;

        double curBottom = player.py + player.ph;

        // Muelles de salto (actúan incluso al entrar caminando desde un lado o cayendo al atravesar)
        for (JumpPad pad : jumpPads) {
            if (pad.cooldownTimer > 0) continue;
            if (playerVy >= -90 && intersects(player.px + 2, player.py + player.ph - 12,
                    player.pw - 4, 14, pad.x - 2, pad.y - 4, pad.w + 4, pad.h + 8)) {
                pad.compressTimer = PAD_COMPRESS_DUR;
                pad.cooldownTimer = PAD_COOLDOWN_DUR;
                res.bounced = true;
                res.bounceVy = pad.boostVy;
                res.newY = pad.y - player.ph;
                rings.add(new RingFx(pad.x + pad.w / 2.0, pad.y, 44, 0.28, new Color(115, 255, 196)));
                return res;
            }
        }

        // Solo plataformas unidireccionales al descender y si no se está atravesando hacia abajo
        if (playerVy < 0 || player.dropThroughTimer > 0) return res;

        // Plataformas móviles
        for (MovingPlatform p : movingPlatforms) {
            boolean xOverlap = (player.px + player.pw > p.x + 3) && (player.px < p.x + p.w - 3);
            double prevTop = p.prevY;
            if (xOverlap && prevBottom <= prevTop + 12 && curBottom >= p.y - 4) {
                res.landed = true;
                res.newY = p.y - player.ph;
                res.carryDx = p.dx;
                return res;
            }
        }

        // Plataformas frágiles
        for (CrumblePlatform cp : crumblePlatforms) {
            if (!cp.isSolid()) continue;
            boolean xOverlap = (player.px + player.pw > cp.x + 3) && (player.px < cp.x + cp.w - 3);
            if (xOverlap && prevBottom <= cp.y + 12 && curBottom >= cp.y - 3) {
                res.landed = true;
                res.newY = cp.y - player.ph;
                if (cp.state == CrumbleState.SOLID) {
                    cp.state = CrumbleState.SHAKING;
                    cp.timer = CRUMBLE_SHAKE_DUR;
                }
                return res;
            }
        }

        return res;
    }

    public int hitPropsInCircle(double cx, double cy, double radius,
                                List<FloatingText> texts, BreakLootCallback onLoot) {
        int broken = 0;
        Iterator<BreakableProp> it = props.iterator();
        while (it.hasNext()) {
            BreakableProp bp = it.next();
            double closestX = Math.max(bp.x, Math.min(cx, bp.x + bp.w));
            double closestY = Math.max(bp.y, Math.min(cy, bp.y + bp.h));
            if (Math.hypot(cx - closestX, cy - closestY) <= radius) {
                breakProp(bp, texts, onLoot);
                it.remove();
                broken++;
            }
        }
        return broken;
    }

    public int hitPropsByPoint(double px, double py, double radius,
                               List<FloatingText> texts, BreakLootCallback onLoot) {
        return hitPropsInCircle(px, py, radius, texts, onLoot);
    }

    public int hitPropsByRect(double rx, double ry, double rw, double rh,
                              List<FloatingText> texts, BreakLootCallback onLoot) {
        int broken = 0;
        Iterator<BreakableProp> it = props.iterator();
        while (it.hasNext()) {
            BreakableProp bp = it.next();
            if (intersects(rx, ry, rw, rh, bp.x, bp.y, bp.w, bp.h)) {
                breakProp(bp, texts, onLoot);
                it.remove();
                broken++;
            }
        }
        return broken;
    }

    private void breakProp(BreakableProp bp, List<FloatingText> texts, BreakLootCallback onLoot) {
        brokenPropsTotal++;
        double cx = bp.centerX();
        double cy = bp.centerY();

        Color debrisColor = (bp.type == PropType.URN)
            ? new Color(188, 134, 96) : new Color(148, 102, 62);
        spawnDebris(cx, cy, debrisColor, 10);
        rings.add(new RingFx(cx, cy, 28, 0.22, biomeAccent));

        int coins = 1 + fxRand.nextInt(3);
        boolean dropPotion = fxRand.nextDouble() < 0.22;
        if (onLoot != null) {
            onLoot.onLoot(cx, cy, coins, dropPotion);
        }
        if (texts != null && dropPotion) {
            texts.add(new FloatingText(cx - 18, cy - 16, "¡POCIÓN!", new Color(115, 255, 165), 0.7));
        }
    }

    private void spawnDebris(double cx, double cy, Color color, int count) {
        for (int i = 0; i < count && debris.size() < MAX_DEBRIS_PARTICLES; i++) {
            double ang = -Math.PI * fxRand.nextDouble();
            double spd = 55 + fxRand.nextDouble() * 155;
            debris.add(new DebrisParticle(
                cx + (fxRand.nextDouble() - 0.5) * 14,
                cy + (fxRand.nextDouble() - 0.5) * 10,
                Math.cos(ang) * spd, Math.sin(ang) * spd - 65,
                3 + fxRand.nextDouble() * 3.5, 0.42 + fxRand.nextDouble() * 0.25, color
            ));
        }
    }

    public void render(Graphics2D g, double animTime) {
        // 1. Guías y plataformas móviles
        for (MovingPlatform p : movingPlatforms) {
            double rStartX = p.startX + p.w / 2.0;
            double rStartY = p.startY + p.h / 2.0;
            double rEndX = p.endX + p.w / 2.0;
            double rEndY = p.endY + p.h / 2.0;

            g.setColor(new Color(biomeAccent.getRed(), biomeAccent.getGreen(), biomeAccent.getBlue(), 80));
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                1f, new float[]{5f, 7f}, 0f));
            g.drawLine((int) rStartX, (int) rStartY, (int) rEndX, (int) rEndY);
            g.setStroke(new BasicStroke(1f));
            g.fillOval((int) rStartX - 3, (int) rStartY - 3, 6, 6);
            g.fillOval((int) rEndX - 3, (int) rEndY - 3, 6, 6);

            int x = (int) p.x, y = (int) p.y, w = (int) p.w, h = (int) p.h;
            g.setColor(new Color(34, 38, 56));
            g.fillRoundRect(x, y, w, h, 5, 5);
            g.setColor(biomeAccent);
            g.fillRect(x + 6, y + 3, w - 12, 4);
            g.setColor(new Color(205, 224, 250, 180));
            g.drawRoundRect(x, y, w, h, 5, 5);
            g.fillOval(x + 6, y + h - 5, 4, 4);
            g.fillOval(x + w - 10, y + h - 5, 4, 4);
        }

        // 2. Plataformas frágiles
        for (CrumblePlatform cp : crumblePlatforms) {
            int x = (int) cp.x, y = (int) cp.y, w = (int) cp.w, h = (int) cp.h;
            if (cp.state == CrumbleState.BROKEN) {
                g.setColor(new Color(180, 168, 152, 65));
                g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL,
                    1f, new float[]{5f, 5f}, 0f));
                g.drawRoundRect(x, y, w, h, 4, 4);
                g.setStroke(new BasicStroke(1f));

                // Barra sutil de regeneración
                double regen = Math.max(0.0, Math.min(1.0, 1.0 - (cp.timer / CRUMBLE_RESPAWN_DUR)));
                g.setColor(new Color(biomeAccent.getRed(), biomeAccent.getGreen(), biomeAccent.getBlue(), 110));
                g.fillRect(x + 4, y + h / 2 - 1, (int) ((w - 8) * regen), 2);
                continue;
            }

            int sx = (cp.state == CrumbleState.SHAKING) ? (int) (Math.sin(animTime * 68) * 3) : 0;
            g.setColor(cp.state == CrumbleState.SHAKING ? new Color(168, 108, 72) : new Color(118, 108, 98));
            g.fillRoundRect(x + sx, y, w, h, 4, 4);
            g.setColor(new Color(62, 54, 48));
            g.drawRoundRect(x + sx, y, w, h, 4, 4);
            // Grietas visibles
            g.drawLine(x + sx + w / 3, y + 1, x + sx + w / 3 + 4, y + h - 2);
            g.drawLine(x + sx + (w * 2) / 3, y + 1, x + sx + (w * 2) / 3 - 5, y + h - 2);
            if (cp.state == CrumbleState.SHAKING) {
                g.setColor(new Color(255, 200, 96, 200));
                g.fillRect(x + sx + 4, y + 2, w - 8, 2);
            }
        }

        // 3. Muelles de salto
        for (JumpPad pad : jumpPads) {
            int x = (int) pad.x, y = (int) pad.y, w = (int) pad.w, h = (int) pad.h;
            int bounceOffset = 0;
            if (pad.compressTimer > 0) {
                double p = pad.compressTimer / PAD_COMPRESS_DUR;
                bounceOffset = (int) (Math.sin(p * Math.PI * 2.5) * 6);
            }
            // Base
            g.setColor(new Color(38, 42, 58));
            g.fillRect(x, y + h - 5, w, 5);
            // Muelle zigzag (acotado para no atravesar la base hacia abajo)
            g.setColor(new Color(170, 225, 210));
            g.setStroke(new BasicStroke(2f));
            int topY = y - bounceOffset;
            int springTopY = Math.min(y + h - 6, topY + 4);
            g.drawLine(x + 5, y + h - 5, x + w - 5, springTopY);
            g.drawLine(x + w - 5, y + h - 5, x + 5, springTopY);
            g.setStroke(new BasicStroke(1f));
            // Plataforma superior luminosa
            g.setColor(new Color(82, 245, 178));
            g.fillRoundRect(x - 2, topY, w + 4, 6, 4, 4);
            g.setColor(Color.WHITE);
            g.drawLine(x + 3, topY + 2, x + w - 3, topY + 2);
        }

        // 4. Pinchos retráctiles
        for (RetractSpike sp : retractSpikes) {
            int x = (int) sp.x, y = (int) sp.y, w = (int) sp.w, h = (int) sp.h;
            int floorY = y + h;
            int slotW = w / 3;
            int bladeW = Math.max(4, slotW - 4);

            // Ranura metálica en el suelo
            g.setColor(new Color(36, 30, 42));
            g.fillRect(x - 1, floorY - 5, w + 2, 6);
            g.setColor(new Color(110, 96, 128));
            g.drawRect(x - 1, floorY - 5, w + 2, 6);

            if (sp.state == SpikeState.HIDDEN) {
                // Brillo sutil en las ranuras para delatar la trampa
                g.setColor(new Color(130, 118, 148, 90));
                for (int i = 0; i < 3; i++) {
                    int sx = x + 2 + i * slotW;
                    g.drawLine(sx + 1, floorY - 3, sx + bladeW - 1, floorY - 3);
                }
            } else if (sp.state == SpikeState.WARNING) {
                int blink = (int) (Math.abs(Math.sin(animTime * 24)) * 180) + 75;
                g.setColor(new Color(255, 198, 72, Math.min(255, blink)));
                for (int i = 0; i < 3; i++) {
                    int sx = x + 2 + i * slotW;
                    Polygon tip = new Polygon(
                        new int[]{sx, sx + bladeW, sx + bladeW / 2},
                        new int[]{floorY - 4, floorY - 4, floorY - 10},
                        3
                    );
                    g.fillPolygon(tip);
                }
            } else {
                double elapsed = Math.max(0.0, RetractSpike.EXTEND_DUR - sp.timer);
                double rise = Math.min(1.0, elapsed / 0.08);
                int tipY = (int) (floorY - 4 - (floorY - 4 - y) * rise);
                for (int i = 0; i < 3; i++) {
                    int sx = x + 2 + i * slotW;
                    Polygon blade = new Polygon(
                        new int[]{sx, sx + bladeW, sx + bladeW / 2},
                        new int[]{floorY - 4, floorY - 4, tipY},
                        3
                    );
                    g.setColor(new Color(196, 204, 224));
                    g.fillPolygon(blade);
                    g.setColor(new Color(255, 72, 92));
                    g.fillOval(sx + bladeW / 2 - 2, tipY - 1, 4, 5);
                }
            }
        }

        // 5. Urnas y barriles rompibles
        for (BreakableProp bp : props) {
            int x = (int) bp.x, y = (int) bp.y, w = (int) bp.w, h = (int) bp.h;
            g.setColor(new Color(0, 0, 0, 75));
            g.fillOval(x + 2, y + h - 3, w - 4, 6);

            if (bp.type == PropType.URN) {
                g.setColor(new Color(158, 96, 68));
                g.fillOval(x + 1, y + 6, w - 2, h - 6);
                g.fillRect(x + 6, y, w - 12, 8);
                g.setColor(new Color(216, 152, 98));
                g.fillRect(x + 4, y, w - 8, 3);
                g.setColor(new Color(biomeAccent.getRed(), biomeAccent.getGreen(), biomeAccent.getBlue(), 185));
                g.drawLine(x + 4, y + h / 2 + 2, x + w - 4, y + h / 2 + 2);
                g.setColor(new Color(255, 225, 195, 130));
                g.fillOval(x + 5, y + 10, 4, 7);
            } else {
                g.setColor(new Color(118, 76, 44));
                g.fillRoundRect(x + 1, y + 1, w - 2, h - 1, 7, 7);
                g.setColor(new Color(74, 46, 26));
                g.drawLine(x + w / 2, y + 2, x + w / 2, y + h - 1);
                g.setColor(new Color(165, 174, 188));
                g.fillRect(x + 1, y + 5, w - 2, 3);
                g.fillRect(x + 1, y + h - 8, w - 2, 3);
                g.setColor(new Color(210, 165, 118, 95));
                g.fillRect(x + 5, y + 9, 3, h - 18);
            }
        }

        // 6. Ondas y escombros
        for (RingFx r : rings) {
            float prog = (float) Math.max(0.0, Math.min(1.0, r.life / r.maxLife));
            double rad = 8 + (r.maxR - 8) * (1.0 - prog);
            int alpha = (int) (210 * prog);
            g.setColor(new Color(r.color.getRed(), r.color.getGreen(), r.color.getBlue(), alpha));
            g.setStroke(new BasicStroke(Math.max(1.2f, 3.5f * prog)));
            g.drawOval((int) (r.x - rad), (int) (r.y - rad), (int) (rad * 2), (int) (rad * 2));
            g.setStroke(new BasicStroke(1f));
        }

        for (DebrisParticle d : debris) {
            float prog = (float) Math.max(0.0, Math.min(1.0, d.life / d.maxLife));
            int alpha = (int) (235 * prog);
            g.setColor(new Color(d.color.getRed(), d.color.getGreen(), d.color.getBlue(), alpha));
            int s = (int) Math.max(2, d.size);
            g.fillRect((int) d.x, (int) d.y, s, s);
        }
    }

    private Color getBiomeAccent(int floorNum) {
        switch (GameConfig.getBiomeIndex(floorNum)) {
            case 1:  return new Color(255, 118, 52);
            case 2:  return new Color(98, 224, 255);
            case 3:  return new Color(198, 112, 255);
            default: return new Color(132, 162, 214);
        }
    }

    private boolean isAreaClear(LevelManager level, int startCol, int startRow, int cols, int rows) {
        for (int r = startRow; r < startRow + rows; r++) {
            for (int c = startCol; c < startCol + cols; c++) {
                if (r < 1 || r >= ROWS - 1 || c < 1 || c >= COLS - 1) return false;
                if (level.map[r][c] != 0) return false;
            }
        }
        return true;
    }

    private boolean isNearPortal(LevelManager level, double x, double y, double w, double h, double padX) {
        if (level == null || level.portal == null) return false;
        return intersects(x, y, w, h,
            level.portal.x - padX, level.portal.y,
            level.portal.width + padX * 2, level.portal.height);
    }

    private boolean overlapsMovingEnvelope(double sx, double sy, double ex, double ey, double w, double h) {
        double minX = Math.min(sx, ex) - 18;
        double maxX = Math.max(sx, ex) + w + 18;
        double minY = Math.min(sy, ey) - 24;
        double maxY = Math.max(sy, ey) + h + 24;
        for (MovingPlatform p : movingPlatforms) {
            double pMinX = Math.min(p.startX, p.endX);
            double pMaxX = Math.max(p.startX, p.endX) + p.w;
            double pMinY = Math.min(p.startY, p.endY);
            double pMaxY = Math.max(p.startY, p.endY) + p.h;
            if (pMinX < maxX && pMaxX > minX && pMinY < maxY && pMaxY > minY) return true;
        }
        return false;
    }

    private boolean overlapsAnyCrumble(double x, double y, double w) {
        for (CrumblePlatform cp : crumblePlatforms) {
            if (Math.abs(cp.x - x) < w + 24 && Math.abs(cp.y - y) < 42) return true;
        }
        return false;
    }

    private boolean hasStaticSpikeNear(List<Spike> spikes, double x, double minDist) {
        if (spikes == null) return false;
        for (Spike sp : spikes) {
            if (Math.abs(sp.x - x) < minDist) return true;
        }
        return false;
    }

    private boolean hasJumpPadNear(double x, double y, double minDist) {
        for (JumpPad pad : jumpPads) {
            if (Math.hypot(pad.x - x, pad.y - y) < minDist) return true;
        }
        return false;
    }

    private boolean hasRetractSpikeNear(double x, double y, double minDist) {
        for (RetractSpike sp : retractSpikes) {
            if (Math.hypot(sp.x - x, sp.y - y) < minDist) return true;
        }
        return false;
    }

    private boolean hasPropNear(double x, double y, double minDist) {
        for (BreakableProp bp : props) {
            if (Math.hypot(bp.x - x, bp.y - y) < minDist) return true;
        }
        return false;
    }

    private boolean intersects(double ax, double ay, double aw, double ah,
                               double bx, double by, double bw, double bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
    }

    public int getBrokenPropsTotal() { return brokenPropsTotal; }
    public int getRemainingPropsCount() { return props.size(); }
    public List<MovingPlatform> getMovingPlatforms() { return Collections.unmodifiableList(movingPlatforms); }
    public List<CrumblePlatform> getCrumblePlatforms() { return Collections.unmodifiableList(crumblePlatforms); }
}