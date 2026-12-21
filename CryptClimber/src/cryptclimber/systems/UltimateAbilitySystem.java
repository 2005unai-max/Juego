package cryptclimber.systems;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.config.SettingsManager.UltimateChargeMode;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Enemy;
import cryptclimber.model.Player;
import cryptclimber.model.Projectiles.EnemyOrb;
import cryptclimber.model.Projectiles.PlayerProjectile;
import cryptclimber.systems.WeaponSystem.HitCallback;
import cryptclimber.systems.WeaponSystem.WeaponKind;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Stroke;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class UltimateAbilitySystem {

    public static final double MAX_CHARGE = 100.0;
    // Alineados con SynergyRelicSystem (MAX_ULT_CHARGE_BONUS = 1.25, MAX_ULT_POWER_BONUS = 1.00)
    private static final double MAX_CHARGE_RATE_MULT = 2.25;
    private static final double MAX_POWER_MULT = 2.00;

    // Escalado del coste de la Ultimate (base 100.0, tope 280.0)
    private static final double COST_PER_FLOOR = 8.0;
    private static final double COST_PER_WEAPON_LEVEL = 6.0;
    private static final double MAX_REQUIRED_CHARGE = 280.0;

    // Ajustes de ritmo más lentos para los modos excluyentes
    private static final double KILLS_ONLY_NORMAL_CHARGE = 8.5;
    private static final double KILLS_ONLY_BOSS_CHARGE = 28.0;
    private static final double DAMAGE_ONLY_CHARGE_MULT = 1.10;

    private static class ShockwaveFx {
        final double cx, cy, startR, maxR, maxLife;
        double life;
        final Color color;
        final boolean fillPulse;

        ShockwaveFx(double cx, double cy, double startR, double maxR,
                    double maxLife, Color color, boolean fillPulse) {
            this.cx = cx;
            this.cy = cy;
            this.startR = startR;
            this.maxR = maxR;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
            this.fillPulse = fillPulse;
        }
    }

    private static class BeamFx {
        final double x1, y1, angle, length, width, maxLife;
        double life;
        final Color color;

        BeamFx(double x1, double y1, double angle, double length,
               double width, double maxLife, Color color) {
            this.x1 = x1;
            this.y1 = y1;
            this.angle = angle;
            this.length = length;
            this.width = width;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
        }
    }

    private double charge = 0.0;
    private double requiredCharge = MAX_CHARGE;
    private int currentFloor = 1;
    private int currentWeaponLevel = 1;
    private boolean scaleByFloor = true;
    private boolean scaleByWeaponLevel = true;

    private double chargeRateMult = 1.0;
    private double powerMult = 1.0;
    private double timeSlowTimer = 0.0;
    private double timeSlowFactor = 1.0;
    private int timesUsed = 0;
    private boolean castingUltimate = false;
    private UltimateChargeMode chargeMode = UltimateChargeMode.HYBRID;

    private final List<ShockwaveFx> shockwaves = new ArrayList<>();
    private final List<BeamFx> beams = new ArrayList<>();

    public void resetForRun() {
        charge = 0.0;
        currentFloor = 1;
        currentWeaponLevel = 1;
        requiredCharge = MAX_CHARGE;
        chargeRateMult = 1.0;
        powerMult = 1.0;
        timeSlowTimer = 0.0;
        timeSlowFactor = 1.0;
        timesUsed = 0;
        castingUltimate = false;
        shockwaves.clear();
        beams.clear();
    }

    public void setChargeMode(UltimateChargeMode mode) {
        this.chargeMode = (mode != null) ? mode : UltimateChargeMode.HYBRID;
    }

    public UltimateChargeMode getChargeMode() {
        return chargeMode;
    }

    /**
     * Configura qué factores aumentan el coste de la Ultimate.
     * Por defecto ambos están activos (piso + nivel del arma).
     */
    public void setCostScaleMode(boolean scaleByFloor, boolean scaleByWeaponLevel) {
        this.scaleByFloor = scaleByFloor;
        this.scaleByWeaponLevel = scaleByWeaponLevel;
        recalculateRequiredCharge();
    }

    /**
     * Actualiza el piso actual y el nivel de arma para recalcular el coste necesario.
     * Conserva la carga acumulada sin perder progreso.
     */
    public void setScaling(int floor, int weaponLevel) {
        this.currentFloor = Math.max(1, floor);
        this.currentWeaponLevel = Math.max(1, weaponLevel);
        recalculateRequiredCharge();
    }

    private void recalculateRequiredCharge() {
        double cost = MAX_CHARGE;
        if (scaleByFloor) {
            cost += (currentFloor - 1) * COST_PER_FLOOR;
        }
        if (scaleByWeaponLevel) {
            cost += (currentWeaponLevel - 1) * COST_PER_WEAPON_LEVEL;
        }
        this.requiredCharge = Math.max(MAX_CHARGE, Math.min(MAX_REQUIRED_CHARGE, cost));
        if (this.charge > this.requiredCharge) {
            this.charge = this.requiredCharge;
        }
    }

    public void setChargeRateMult(double mult) {
        this.chargeRateMult = Math.max(0.5, Math.min(MAX_CHARGE_RATE_MULT, mult));
    }

    public void setPowerMult(double mult) {
        this.powerMult = Math.max(0.5, Math.min(MAX_POWER_MULT, mult));
    }

    public void addCharge(double rawAmount) {
        if (castingUltimate || rawAmount <= 0 || isReady()) return;
        charge = Math.min(requiredCharge, charge + rawAmount * chargeRateMult);
    }

    /**
     * Carga la habilidad definitiva directamente al 100% (p. ej. Frasco de Éter del Mercader).
     */
    public void fillCharge() {
        charge = requiredCharge;
    }

    /**
     * Recarga basada en el daño real infligido respecto a la vida máxima del enemigo.
     * Se ignora en el modo KILLS_ONLY.
     */
    public void onEnemyDamaged(double damageDealt, double enemyMaxHp, boolean isCrit, boolean isBoss) {
        if (damageDealt <= 0 || chargeMode == UltimateChargeMode.KILLS_ONLY) return;
        double safeMax = Math.max(1.0, enemyMaxHp);
        double frac = Math.min(1.0, damageDealt / safeMax);
        double gain = isBoss
            ? Math.max(0.4, Math.min(4.0, frac * 30.0))
            : Math.max(0.5, Math.min(3.4, frac * 4.5));
        if (isCrit) {
            gain *= 1.15;
        }
        if (chargeMode == UltimateChargeMode.DAMAGE_ONLY) {
            gain *= DAMAGE_ONLY_CHARGE_MULT;
        }
        addCharge(gain);
    }

    /**
     * Respaldo de compatibilidad si alguna llamada aún no pasa el daño exacto.
     * Se ignora en el modo KILLS_ONLY.
     */
    public void onEnemyHit(boolean isCrit) {
        if (chargeMode == UltimateChargeMode.KILLS_ONLY) return;
        double gain = isCrit ? 2.1 : 1.2;
        if (chargeMode == UltimateChargeMode.DAMAGE_ONLY) {
            gain *= DAMAGE_ONLY_CHARGE_MULT;
        }
        addCharge(gain);
    }

    /**
     * Recarga por eliminación. Se ignora en el modo DAMAGE_ONLY.
     */
    public void onEnemyKilled(boolean isBoss) {
        if (chargeMode == UltimateChargeMode.DAMAGE_ONLY) return;
        if (chargeMode == UltimateChargeMode.KILLS_ONLY) {
            addCharge(isBoss ? KILLS_ONLY_BOSS_CHARGE : KILLS_ONLY_NORMAL_CHARGE);
        } else {
            addCharge(isBoss ? 18.0 : 5.5);
        }
    }

    // Conservados por compatibilidad: HYBRID, KILLS_ONLY y DAMAGE_ONLY no recargan con monedas ni bloqueos.
    public void onCoinCollected() {
    }

    public void onOrbBlocked() {
    }

    public void update(double dt) {
        if (dt <= 0) return;

        if (timeSlowTimer > 0) {
            timeSlowTimer = Math.max(0.0, timeSlowTimer - dt);
            if (timeSlowTimer <= 0) {
                timeSlowFactor = 1.0;
            }
        }

        shockwaves.removeIf(s -> {
            s.life -= dt;
            return s.life <= 0;
        });
        beams.removeIf(b -> {
            b.life -= dt;
            return b.life <= 0;
        });
    }

    /**
     * Activa la habilidad definitiva según el arma equipada.
     * Devuelve true si se ejecutó (y consumió la carga).
     */
    public boolean tryActivate(WeaponKind kind, Player player, List<Enemy> enemies,
                               List<EnemyOrb> enemyOrbs, List<PlayerProjectile> playerProjectiles,
                               Enemy nearestTarget, HitCallback onHit, List<FloatingText> texts) {
        if (!isReady() || player == null) return false;

        WeaponKind safeKind = (kind != null) ? kind : WeaponKind.SWORD;
        charge = 0.0;
        timesUsed++;
        player.invulnTimer = Math.max(player.invulnTimer, 0.45);

        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        double aimAngle = (nearestTarget != null)
            ? Math.atan2((nearestTarget.y + nearestTarget.h / 2.0) - cy,
                         (nearestTarget.x + nearestTarget.w / 2.0) - cx)
            : (player.facingRight ? 0.0 : Math.PI);

        List<Enemy> snapshot = (enemies != null) ? new ArrayList<>(enemies) : new ArrayList<>();

        castingUltimate = true;
        try {
            switch (safeKind) {
                case SWORD:
                    castSwordStorm(cx, cy, player, snapshot, enemyOrbs, onHit, texts);
                    break;
                case CROSSBOW:
                    castBoltRain(cx, cy, aimAngle, player, playerProjectiles, texts);
                    break;
                case SPEAR:
                    castDawnSpears(cx, cy, aimAngle, player, snapshot, enemyOrbs, onHit, texts);
                    break;
                case ORBS:
                    castOrbitalNova(cx, cy, player, snapshot, enemyOrbs, onHit, texts);
                    break;
            }
        } finally {
            castingUltimate = false;
        }
        return true;
    }

    private void castSwordStorm(double cx, double cy, Player player, List<Enemy> enemies,
                                List<EnemyOrb> enemyOrbs, HitCallback onHit, List<FloatingText> texts) {
        double radius = Math.min(280.0, Math.max(185.0, player.swordRange * 1.95));
        double dmg = player.weaponDamage * 2.0 * powerMult;
        Color col = player.fireBlade ? new Color(255, 130, 42) : new Color(255, 78, 108);

        shockwaves.add(new ShockwaveFx(cx, cy, 24, radius, 0.45, col, true));
        shockwaves.add(new ShockwaveFx(cx, cy, 12, radius * 0.78, 0.34, new Color(255, 232, 165), false));
        clearEnemyOrbsInRadius(cx, cy, radius * 0.90, enemyOrbs);

        for (Enemy en : enemies) {
            if (en == null || en.hp <= 0) continue;
            double ecx = en.x + en.w / 2.0;
            double ecy = en.y + en.h / 2.0;
            double dist = Math.hypot(ecx - cx, ecy - cy);
            if (dist <= radius + Math.max(en.w, en.h) * 0.4) {
                double ang = Math.atan2(ecy - cy, ecx - cx);
                double knock = (en.type == 3 ? 180 : 380);
                if (onHit != null) {
                    onHit.onHitEnemy(en, dmg, col, Math.cos(ang) * knock, -240, player.fireBlade);
                }
            }
        }

        if (texts != null) {
            texts.add(new FloatingText(player.px - 44, player.py - 28,
                "¡TORMENTA CARMESÍ!", col, 1.35));
        }
    }

    private void castBoltRain(double cx, double cy, double aimAngle, Player player,
                              List<PlayerProjectile> playerProjectiles, List<FloatingText> texts) {
        Color col = player.fireBlade ? new Color(255, 145, 45) : new Color(90, 255, 215);
        int radialCount = 8 + Math.min(4, player.extraProjectiles);
        double speed = Math.max(640.0, player.boltSpeed * 1.15);
        double dmg = player.weaponDamage * 1.20 * powerMult;
        int pierce = Math.max(2, player.boltPierce + 1);
        int radius = 9;

        if (playerProjectiles != null) {
            // Anillo completo 360°
            for (int i = 0; i < radialCount; i++) {
                double a = (i * Math.PI * 2.0) / radialCount;
                playerProjectiles.add(new PlayerProjectile(
                    cx + Math.cos(a) * 16, cy + Math.sin(a) * 16,
                    Math.cos(a) * speed, Math.sin(a) * speed,
                    dmg, radius, pierce, player.fireBlade, col
                ));
            }
            // Abanico concentrado hacia el objetivo
            for (int i = -1; i <= 1; i++) {
                double a = aimAngle + i * 0.14;
                playerProjectiles.add(new PlayerProjectile(
                    cx + Math.cos(a) * 18, cy + Math.sin(a) * 18,
                    Math.cos(a) * (speed * 1.15), Math.sin(a) * (speed * 1.15),
                    dmg * 1.15, radius + 2, pierce, player.fireBlade, new Color(255, 232, 120)
                ));
            }
        }

        shockwaves.add(new ShockwaveFx(cx, cy, 10, 76, 0.28, col, false));
        if (timeSlowTimer <= 0 || 0.70 < timeSlowFactor) timeSlowFactor = 0.70;
        timeSlowTimer = Math.max(timeSlowTimer, 0.65);

        if (texts != null) {
            texts.add(new FloatingText(player.px - 44, player.py - 28,
                "¡LLUVIA DE VIROTES!", col, 1.35));
        }
    }

    private void castDawnSpears(double cx, double cy, double aimAngle, Player player,
                                List<Enemy> enemies, List<EnemyOrb> enemyOrbs,
                                HitCallback onHit, List<FloatingText> texts) {
        Color col = player.fireBlade ? new Color(255, 145, 50) : new Color(255, 208, 92);
        double[] offsets = {0.0, 0.22, -0.22, 0.48, -0.48};
        double dmg = player.weaponDamage * 1.85 * powerMult;
        double baseLen = Math.max(340.0, Math.min(500.0, player.swordRange * 1.9));
        Set<Enemy> hitEnemies = Collections.newSetFromMap(new IdentityHashMap<>());

        for (int i = 0; i < offsets.length; i++) {
            double ang = aimAngle + offsets[i];
            double len = (i == 0) ? baseLen * 1.18 : baseLen * 0.92;
            double width = (i == 0) ? 26.0 : 16.0;
            beams.add(new BeamFx(cx, cy, ang, len, width, 0.42, i == 0 ? Color.WHITE : col));

            double ex = cx + Math.cos(ang) * len;
            double ey = cy + Math.sin(ang) * len;

            for (Enemy en : enemies) {
                if (en == null || en.hp <= 0 || hitEnemies.contains(en)) continue;
                double ecx = en.x + en.w / 2.0;
                double ecy = en.y + en.h / 2.0;
                if (distancePointToSegment(ecx, ecy, cx, cy, ex, ey) <= width + Math.max(en.w, en.h) * 0.42) {
                    hitEnemies.add(en);
                    double knock = (en.type == 3 ? 130 : 290);
                    if (onHit != null) {
                        onHit.onHitEnemy(en, i == 0 ? dmg * 1.20 : dmg * 0.75, col,
                            Math.cos(ang) * knock, -150, player.fireBlade);
                    }
                }
            }

            if (enemyOrbs != null) {
                Iterator<EnemyOrb> oit = enemyOrbs.iterator();
                while (oit.hasNext()) {
                    EnemyOrb eo = oit.next();
                    if (eo == null) continue;
                    if (distancePointToSegment(eo.x, eo.y, cx, cy, ex, ey) <= width + 10) {
                        oit.remove();
                    }
                }
            }
        }

        shockwaves.add(new ShockwaveFx(cx, cy, 14, 92, 0.30, col, false));
        if (texts != null) {
            texts.add(new FloatingText(player.px - 42, player.py - 28,
                "¡LANZA DEL ALBA!", col, 1.35));
        }
    }

    private void castOrbitalNova(double cx, double cy, Player player, List<Enemy> enemies,
                                 List<EnemyOrb> enemyOrbs, HitCallback onHit, List<FloatingText> texts) {
        double radius = 240.0;
        double dmg = player.weaponDamage * 1.75 * powerMult;
        Color col = new Color(196, 118, 255);

        shockwaves.add(new ShockwaveFx(cx, cy, 18, radius, 0.55, col, true));
        shockwaves.add(new ShockwaveFx(cx, cy, 8, radius * 0.65, 0.40, new Color(120, 235, 255), false));
        clearEnemyOrbsInRadius(cx, cy, radius * 1.25, enemyOrbs);

        if (timeSlowTimer <= 0 || 0.50 < timeSlowFactor) timeSlowFactor = 0.50;
        timeSlowTimer = Math.max(timeSlowTimer, 2.1);

        for (Enemy en : enemies) {
            if (en == null || en.hp <= 0) continue;
            double ecx = en.x + en.w / 2.0;
            double ecy = en.y + en.h / 2.0;
            if (Math.hypot(ecx - cx, ecy - cy) <= radius) {
                double ang = Math.atan2(ecy - cy, ecx - cx);
                double knock = (en.type == 3 ? 110 : 260);
                if (onHit != null) {
                    onHit.onHitEnemy(en, dmg, col, Math.cos(ang) * knock, -170, player.fireBlade);
                }
            }
        }

        if (texts != null) {
            texts.add(new FloatingText(player.px - 52, player.py - 28,
                "¡NOVA ORBITAL + LENTO!", col, 1.45));
        }
    }

    private void clearEnemyOrbsInRadius(double cx, double cy, double radius, List<EnemyOrb> enemyOrbs) {
        if (enemyOrbs == null) return;
        enemyOrbs.removeIf(o -> o != null && Math.hypot(o.x - cx, o.y - cy) <= radius);
    }

    public void drawEffects(Graphics2D g, double animTime) {
        Stroke oldStroke = g.getStroke();
        try {
            // Ondas expansivas
            for (ShockwaveFx s : shockwaves) {
                float prog = (float) Math.max(0.0, s.life / s.maxLife);
                double ease = 1.0 - Math.pow(prog, 2);
                double rad = s.startR + (s.maxR - s.startR) * ease;
                int alpha = Math.max(0, Math.min(255, (int) (220 * prog)));

                if (s.fillPulse) {
                    g.setColor(new Color(s.color.getRed(), s.color.getGreen(), s.color.getBlue(), alpha / 5));
                    g.fillOval((int) (s.cx - rad), (int) (s.cy - rad), (int) (rad * 2), (int) (rad * 2));
                }
                g.setColor(new Color(s.color.getRed(), s.color.getGreen(), s.color.getBlue(), alpha));
                g.setStroke(new BasicStroke(Math.max(2f, 8f * prog)));
                g.drawOval((int) (s.cx - rad), (int) (s.cy - rad), (int) (rad * 2), (int) (rad * 2));
            }
        } finally {
            g.setStroke(oldStroke);
        }

        // Haces espectrales de la Lanza del Alba
        for (BeamFx b : beams) {
            float prog = (float) Math.max(0.0, b.life / b.maxLife);
            int alpha = Math.max(0, Math.min(255, (int) (240 * prog)));
            Graphics2D bg = (Graphics2D) g.create();
            try {
                bg.translate(b.x1, b.y1);
                bg.rotate(b.angle);

                int halfW = (int) Math.max(3, b.width * prog * 0.6);
                Polygon shaft = new Polygon(
                    new int[]{0, (int) b.length, (int) b.length + 28, (int) b.length, 0},
                    new int[]{-halfW, -halfW, 0, halfW, halfW},
                    5
                );
                bg.setColor(new Color(b.color.getRed(), b.color.getGreen(), b.color.getBlue(), alpha / 2));
                bg.fillPolygon(shaft);

                bg.setColor(new Color(255, 255, 255, alpha));
                bg.setStroke(new BasicStroke(Math.max(1.5f, 4f * prog)));
                bg.drawLine(8, 0, (int) b.length + 14, 0);
            } finally {
                bg.dispose();
            }
        }

        // Velo tenue azulado mientras dura la ralentización temporal
        if (timeSlowTimer > 0) {
            int pulse = (int) (Math.sin(animTime * 9) * 8);
            g.setColor(new Color(95, 165, 255, Math.max(10, 26 + pulse)));
            g.fillRect(0, 0, WIDTH, HEIGHT);
        }
    }

    public void drawHudBar(Graphics2D g, int x, int y, WeaponKind kind, double animTime) {
        int w = 96;
        int h = 22;
        boolean ready = isReady();
        Color accent = getUltimateColor(kind);

        g.setColor(ready ? accent : new Color(18, 16, 26));
        g.fillRect(x - 2, y - 2, w + 4, h + 4);
        g.setColor(new Color(30, 24, 48));
        g.fillRect(x, y, w, h);

        double ratio = getChargeRatio();
        if (ready) {
            int pulse = (int) (Math.sin(animTime * 10) * 28);
            Color glow = new Color(
                Math.min(255, Math.max(0, accent.getRed() + pulse)),
                Math.min(255, Math.max(0, accent.getGreen() + pulse)),
                Math.min(255, Math.max(0, accent.getBlue() + pulse))
            );
            g.setColor(glow);
        } else {
            g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 185));
        }
        g.fillRect(x, y, (int) (w * ratio), h);

        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        FontMetrics fm = g.getFontMetrics();
        int pct = Math.min(99, (int) Math.floor(ratio * 100.0));
        String label = ready ? "[E] ¡ULT!" : String.format(Locale.US, "ULT %d%%", pct);
        g.setColor(Color.BLACK);
        g.drawString(label, x + (w - fm.stringWidth(label)) / 2 + 1, y + 16);
        g.setColor(Color.WHITE);
        g.drawString(label, x + (w - fm.stringWidth(label)) / 2, y + 15);
    }

    public static String getUltimateName(WeaponKind kind) {
        if (kind == null) return "Tormenta Carmesí";
        switch (kind) {
            case CROSSBOW: return "Lluvia de Virotes";
            case SPEAR:    return "Lanza del Alba";
            case ORBS:     return "Nova Orbital";
            default:       return "Tormenta Carmesí";
        }
    }

    public static Color getUltimateColor(WeaponKind kind) {
        if (kind == null) return new Color(255, 92, 118);
        switch (kind) {
            case CROSSBOW: return new Color(90, 255, 210);
            case SPEAR:    return new Color(255, 206, 86);
            case ORBS:     return new Color(196, 118, 255);
            default:       return new Color(255, 92, 118);
        }
    }

    public boolean isReady() { return charge >= requiredCharge - 1e-6; }
    public double getCharge() { return charge; }
    public double getRequiredCharge() { return requiredCharge; }
    public double getChargeRatio() { return Math.max(0.0, Math.min(1.0, charge / Math.max(1.0, requiredCharge))); }
    public double getChargeRateMult() { return chargeRateMult; }
    public double getPowerMult() { return powerMult; }
    public int getCurrentFloor() { return currentFloor; }
    public int getCurrentWeaponLevel() { return currentWeaponLevel; }
    public String getCostText() {
        return String.format(Locale.US, "%d / %d carga",
            (int) Math.floor(charge), (int) Math.round(requiredCharge));
    }
    public double getEnemyTimeScale() { return timeSlowTimer > 0 ? timeSlowFactor : 1.0; }
    public boolean isTimeSlowActive() { return timeSlowTimer > 0; }
    public int getTimesUsed() { return timesUsed; }

    private double distancePointToSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lenSq = dx * dx + dy * dy;
        if (lenSq <= 0.0001) return Math.hypot(px - x1, py - y1);
        double t = Math.max(0.0, Math.min(1.0, ((px - x1) * dx + (py - y1) * dy) / lenSq));
        return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
    }
}