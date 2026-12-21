package cryptclimber.systems;

import static cryptclimber.config.GameConfig.MAX_WEAPON_DMG_BONUS;
import static cryptclimber.config.GameConfig.MIN_ATTACK_INTERVAL;
import cryptclimber.config.GameConfig.Rarity;
import cryptclimber.core.SaveData;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Enemy;
import cryptclimber.model.Player;
import cryptclimber.model.Projectiles.PlayerProjectile;
import cryptclimber.model.Relic;
import cryptclimber.systems.WeaponSystem.HitCallback;
import cryptclimber.world.LevelManager;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class SynergyRelicSystem {

    public enum Synergy {
        EXPLOSIVE_DASH(
            "Dash Explosivo",
            "Aura de Fuego", "Dash Relámpago",
            "El dash detona un estallido ígneo a tu paso (+30% daño).",
            new Color(255, 132, 48)
        ),
        VAMPIRIC_TEMPEST(
            "Tempestad Vampírica",
            "Colmillo Vampiro", "Fuerza de Acero",
            "Cura +6 HP extra, baja el intervalo vamp. y +12% bono daño.",
            new Color(240, 72, 108)
        ),
        ARROW_STORM(
            "Tormenta de Flechas",
            "Recarga Rápida", "Proyectil Rebote",
            "+1 proyectil extra (máx. +4), +1 rebote y -8% recarga.",
            new Color(92, 248, 225)
        ),
        PHOENIX_FORTUNE(
            "Fortuna del Fénix",
            "Toque de Midas", "Imán Ancestral",
            "+20% valor de oro y +1 HP cada 8 monedas recogidas.",
            new Color(255, 214, 64)
        ),
        THORN_BASTION(
            "Bastión de Espinas",
            "Escudo Rúnico", "Espinas de Hierro",
            "Romper el escudo desata espinas x1.6 y -20% recarga escudo.",
            new Color(172, 132, 255)
        ),
        AERIAL_OVERDRIVE(
            "Sobrecarga Aérea",
            "Botas Aladas", "Canalizador Arcano",
            "+1 salto aéreo, +25% carga ULT y +15% potencia ULT.",
            new Color(115, 225, 255)
        );

        public final String title;
        public final String reqA;
        public final String reqB;
        public final String effectDesc;
        public final Color color;

        Synergy(String title, String reqA, String reqB, String effectDesc, Color color) {
            this.title = title;
            this.reqA = reqA;
            this.reqB = reqB;
            this.effectDesc = effectDesc;
            this.color = color;
        }
    }

    private static class PulseRingFx {
        final double x, y, maxR, maxLife;
        double life;
        final Color color;

        PulseRingFx(double x, double y, double maxR, double maxLife, Color color) {
            this.x = x;
            this.y = y;
            this.maxR = maxR;
            this.maxLife = maxLife;
            this.life = maxLife;
            this.color = color;
        }
    }

    private static final String[] EXTRA_POOL_IDS = {
        "aegis", "ricochet", "magnet", "conduit", "thorns", "zephyr"
    };

    private static final double MAX_ULT_CHARGE_BONUS = 1.25;
    private static final double MAX_ULT_POWER_BONUS = 1.00;
    private static final double MIN_AEGIS_COOLDOWN = 8.0;
    private static final double MIN_DASH_COOLDOWN = 0.24;
    private static final int MAX_RICOCHET_ROLL = 6;

    // Estado de nuevas pasivas
    private boolean hasAegis = false;
    private boolean aegisReady = false;
    private double aegisCooldownMax = 26.0;
    private double aegisTimer = 0.0;

    private int ricochetBounces = 0;
    private double extraMagnetRadius = 0.0;
    private double extraMagnetSpeed = 0.0;
    private double ultimateChargeBonus = 0.0;
    private double ultimatePowerBonus = 0.0;

    private double thornsDamage = 0.0;
    private double dashBurstCd = 0.0;
    private int fortuneCoinCounter = 0;

    private final Set<Synergy> activeSynergies = EnumSet.noneOf(Synergy.class);
    private final Map<PlayerProjectile, Integer> projBounces = new IdentityHashMap<>();
    private final List<PulseRingFx> fxRings = new ArrayList<>();

    public void resetForRun() {
        hasAegis = false;
        aegisReady = false;
        aegisCooldownMax = 26.0;
        aegisTimer = 0.0;

        ricochetBounces = 0;
        extraMagnetRadius = 0.0;
        extraMagnetSpeed = 0.0;
        ultimateChargeBonus = 0.0;
        ultimatePowerBonus = 0.0;

        thornsDamage = 0.0;
        dashBurstCd = 0.0;
        fortuneCoinCounter = 0;

        activeSynergies.clear();
        projBounces.clear();
        fxRings.clear();
    }

    /**
     * Envuelve RelicFactory.generateChoices(...) sustituyendo 1 o 2 cartas por las nuevas
     * mientras conserva exactamente la rareza sorteada (sin garantía Rara+ en jefes).
     */
    public List<Relic> generateEnhancedChoices(int floor, boolean bossFloor, Player player,
                                               SaveData save, Random rand) {
        List<Relic> choices = new ArrayList<>(RelicFactory.generateChoices(floor, bossFloor, player, save, rand));
        if (choices.isEmpty()) return choices;

        Set<String> owned = collectOwnedNames(player);
        List<String> candidates = new ArrayList<>();
        for (String id : EXTRA_POOL_IDS) {
            if ("aegis".equals(id) && hasAegis && aegisCooldownMax <= MIN_AEGIS_COOLDOWN + 0.001) {
                continue;
            }
            if ("ricochet".equals(id) && ricochetBounces >= MAX_RICOCHET_ROLL
                    && player != null && player.weaponDamageBonus >= MAX_WEAPON_DMG_BONUS - 0.001) {
                continue;
            }
            if ("conduit".equals(id)
                    && ultimateChargeBonus >= MAX_ULT_CHARGE_BONUS - 0.001
                    && ultimatePowerBonus >= MAX_ULT_POWER_BONUS - 0.001) {
                continue;
            }
            candidates.add(id);
        }
        Collections.shuffle(candidates, rand);
        // Prioriza reliquias nuevas que el jugador aún no tiene
        candidates.sort((a, b) -> Boolean.compare(owned.contains(displayNameOf(a)), owned.contains(displayNameOf(b))));

        int replaceCount = (choices.size() >= 3 && rand.nextDouble() < 0.45) ? 2 : 1;
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < choices.size(); i++) slots.add(i);
        Collections.shuffle(slots, rand);

        for (int i = 0; i < replaceCount && i < candidates.size(); i++) {
            int slot = slots.get(i);
            Rarity keepRarity = choices.get(slot).rarity;
            choices.set(slot, buildExtraRelic(candidates.get(i), keepRarity, player));
        }
        return choices;
    }

    private Relic buildExtraRelic(String id, Rarity r, Player player) {
        int idx = r.ordinal();
        switch (id) {
            case "aegis": {
                double[] cd = {26.0, 22.0, 19.0, 16.0, 13.0};
                double c = cd[idx];
                double baseCd = activeSynergies.contains(Synergy.THORN_BASTION)
                    ? Math.max(MIN_AEGIS_COOLDOWN, c * 0.80) : c;
                boolean improvesViaFallback = hasAegis && baseCd >= aegisCooldownMax - 0.05;
                double previewCd = improvesViaFallback
                    ? Math.max(MIN_AEGIS_COOLDOWN, aegisCooldownMax - 1.5)
                    : (hasAegis ? Math.min(aegisCooldownMax, baseCd) : baseCd);
                String desc = improvesViaFallback
                    ? String.format(Locale.US, "Recarga Escudo Rúnico: %.1fs → %.1fs.", aegisCooldownMax, previewCd)
                    : String.format(Locale.US, "Bloquea 1 golpe y se recarga cada %.1fs.", previewCd);
                return new Relic("Escudo Rúnico", desc,
                    new Color(108, 212, 255), r, false, () -> {
                        double applyBase = activeSynergies.contains(Synergy.THORN_BASTION)
                            ? Math.max(MIN_AEGIS_COOLDOWN, c * 0.80) : c;
                        if (hasAegis) {
                            aegisCooldownMax = (applyBase < aegisCooldownMax - 0.05)
                                ? applyBase
                                : Math.max(MIN_AEGIS_COOLDOWN, aegisCooldownMax - 1.5);
                        } else {
                            hasAegis = true;
                            aegisCooldownMax = applyBase;
                        }
                        aegisReady = true;
                        aegisTimer = 0.0;
                    });
            }
            case "ricochet": {
                int[] bAdd = {1, 1, 2, 2, 3};
                int[] dPct = {5, 8, 11, 15, 20};
                int b = bAdd[idx];
                int d = dPct[idx];
                return new Relic("Proyectil Rebote",
                    "Virotes rebotan " + b + (b == 1 ? " vez" : " veces") + " en muros y +" + d + "% bono daño.",
                    new Color(92, 248, 225), r, true, () -> {
                        ricochetBounces = Math.min(MAX_RICOCHET_ROLL, ricochetBounces + b);
                        if (player != null) player.addWeaponDamageBonus(d / 100.0);
                    });
            }
            case "magnet": {
                int[] rad = {140, 200, 270, 350, 450};
                int[] gPct = {8, 12, 18, 25, 34};
                int rx = rad[idx];
                int gp = gPct[idx];
                return new Relic("Imán Ancestral",
                    "+" + rx + " px imán de oro/pociones y +" + gp + "% oro.",
                    new Color(255, 214, 88), r, false, () -> {
                        extraMagnetRadius += rx;
                        extraMagnetSpeed += 90;
                        if (player != null) player.runGoldBonus += gp / 100.0;
                    });
            }
            case "conduit": {
                int[] cPct = {12, 18, 25, 35, 48};
                int[] pPct = {8, 13, 18, 25, 34};
                int cp = cPct[idx];
                int pp = pPct[idx];
                int maxChargePct = (int) Math.round(MAX_ULT_CHARGE_BONUS * 100.0);
                int maxPowerPct = (int) Math.round(MAX_ULT_POWER_BONUS * 100.0);
                return new Relic("Canalizador Arcano",
                    "+" + cp + "% carga ULT (máx.+" + maxChargePct + "%) y +" + pp + "% pot. (máx.+" + maxPowerPct + "%).",
                    new Color(196, 118, 255), r, true, () -> {
                        ultimateChargeBonus = Math.min(MAX_ULT_CHARGE_BONUS, ultimateChargeBonus + cp / 100.0);
                        ultimatePowerBonus = Math.min(MAX_ULT_POWER_BONUS, ultimatePowerBonus + pp / 100.0);
                    });
            }
            case "thorns": {
                int[] dmg = {28, 40, 55, 75, 100};
                int td = dmg[idx];
                return new Relic("Espinas de Hierro",
                    "Al recibir daño estallas por " + td + " dmg alrededor.",
                    new Color(220, 92, 165), r, false, () -> thornsDamage += td);
            }
            default: { // "zephyr"
                int[] spd = {18, 26, 36, 48, 62};
                double[] dcd = {0.04, 0.06, 0.08, 0.10, 0.13};
                int s = spd[idx];
                double dc = dcd[idx];
                return new Relic("Vuelo Ligero",
                    String.format(Locale.US, "+%d vel. y -%.2fs recarga de dash.", s, dc),
                    new Color(145, 255, 175), r, false, () -> {
                        if (player != null) {
                            player.playerSpeed += s;
                            player.dashMaxCooldown = Math.min(player.dashMaxCooldown,
                                Math.max(MIN_DASH_COOLDOWN, player.dashMaxCooldown - dc));
                        }
                    });
            }
        }
    }

    /**
     * Evalúa si el jugador ya posee algún par de reliquias con sinergia oculta.
     * Llamar justo después de añadir la nueva insignia a player.activeRelics.
     */
    public List<Synergy> checkAndActivateSynergies(Player player, UltimateAbilitySystem ultimate,
                                                   List<FloatingText> texts) {
        List<Synergy> unlockedNow = new ArrayList<>();
        if (player == null) return unlockedNow;

        Set<String> owned = collectOwnedNames(player);

        for (Synergy syn : Synergy.values()) {
            if (activeSynergies.contains(syn)) continue;
            if (owned.contains(syn.reqA) && owned.contains(syn.reqB)) {
                activeSynergies.add(syn);
                unlockedNow.add(syn);
                applySynergyEffect(syn, player);
                if (texts != null) {
                    texts.add(new FloatingText(player.px - 44, player.py - 42,
                        "¡SINERGIA: " + syn.title.toUpperCase() + "!", syn.color, 2.2));
                }
            }
        }
        syncUltimateModifiers(ultimate);
        return unlockedNow;
    }

    private void applySynergyEffect(Synergy syn, Player player) {
        switch (syn) {
            case EXPLOSIVE_DASH:
                player.lightningDashMult = Math.min(2.20, player.lightningDashMult + 0.30);
                player.burnDamage = Math.max(player.burnDamage, 12);
                break;
            case VAMPIRIC_TEMPEST:
                player.vampHeal += 6;
                player.vampInterval = Math.max(3, player.vampInterval - 1);
                player.addWeaponDamageBonus(0.12);
                break;
            case ARROW_STORM:
                player.addExtraProjectiles(1);
                ricochetBounces = Math.min(MAX_RICOCHET_ROLL + 1, ricochetBounces + 1);
                player.attackInterval = Math.min(player.attackInterval,
                    Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * 0.92));
                break;
            case PHOENIX_FORTUNE:
                player.runGoldBonus += 0.20;
                break;
            case THORN_BASTION:
                aegisCooldownMax = Math.max(MIN_AEGIS_COOLDOWN, aegisCooldownMax * 0.80);
                thornsDamage = Math.max(thornsDamage, 45.0);
                break;
            case AERIAL_OVERDRIVE:
                player.maxJumps++;
                ultimateChargeBonus = Math.min(MAX_ULT_CHARGE_BONUS, ultimateChargeBonus + 0.25);
                ultimatePowerBonus = Math.min(MAX_ULT_POWER_BONUS, ultimatePowerBonus + 0.15);
                break;
        }
    }

    public void syncUltimateModifiers(UltimateAbilitySystem ultimate) {
        if (ultimate == null) return;
        ultimate.setChargeRateMult(1.0 + ultimateChargeBonus);
        ultimate.setPowerMult(1.0 + ultimatePowerBonus);
    }

    public void update(double dt, Player player) {
        if (dt <= 0) return;

        if (hasAegis && !aegisReady) {
            aegisTimer -= dt;
            if (aegisTimer <= 0) {
                aegisReady = true;
                aegisTimer = 0.0;
                if (player != null) {
                    fxRings.add(new PulseRingFx(
                        player.px + player.pw / 2.0, player.py + player.ph / 2.0,
                        42, 0.28, new Color(108, 212, 255)
                    ));
                }
            }
        }

        if (dashBurstCd > 0) dashBurstCd = Math.max(0.0, dashBurstCd - dt);

        fxRings.removeIf(r -> {
            r.life -= dt;
            return r.life <= 0;
        });
    }

    /**
     * Comprueba si el Escudo Rúnico absorbe el golpe. Si es así, activa también Bastión de Espinas.
     */
    public boolean tryAbsorbHitWithShield(Player player, List<Enemy> enemies,
                                          List<FloatingText> texts, HitCallback onHit) {
        if (!hasAegis || !aegisReady || player == null) return false;

        aegisReady = false;
        aegisTimer = aegisCooldownMax;
        player.invulnTimer = 0.90;

        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        fxRings.add(new PulseRingFx(cx, cy, 58, 0.35, new Color(108, 212, 255)));

        if (texts != null) {
            texts.add(new FloatingText(player.px - 18, player.py - 18,
                "¡ESCUDO RÚNICO!", new Color(108, 212, 255), 0.95));
        }

        if (activeSynergies.contains(Synergy.THORN_BASTION)) {
            triggerThornsBurst(cx, cy, thornsDamage * 1.6, 175.0, enemies, onHit,
                new Color(172, 132, 255), false);
        }
        return true;
    }

    /**
     * Dispara el estallido de Espinas de Hierro al recibir daño real.
     */
    public void onPlayerDamaged(Player player, List<Enemy> enemies, HitCallback onHit) {
        if (thornsDamage <= 0 || player == null) return;
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        triggerThornsBurst(cx, cy, thornsDamage, 135.0, enemies, onHit,
            new Color(220, 92, 165), false);
    }

    /**
     * Dispara explosiones de fuego mientras dura el dash si está activa la sinergia Dash Explosivo.
     */
    public void onDashActiveTick(Player player, List<Enemy> enemies, HitCallback onHit) {
        if (!activeSynergies.contains(Synergy.EXPLOSIVE_DASH) || player == null || dashBurstCd > 0) return;
        dashBurstCd = 0.08;
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        double dmg = player.weaponDamage * 0.65;
        triggerThornsBurst(cx, cy, dmg, 95.0, enemies, onHit,
            new Color(255, 132, 48), true);
    }

    private void triggerThornsBurst(double cx, double cy, double dmg, double radius,
                                    List<Enemy> enemies, HitCallback onHit, Color color,
                                    boolean applyBurn) {
        fxRings.add(new PulseRingFx(cx, cy, radius, 0.32, color));
        if (enemies == null || onHit == null) return;
        List<Enemy> snapshot = new ArrayList<>(enemies);
        for (Enemy en : snapshot) {
            if (en == null || en.hp <= 0) continue;
            double ecx = en.x + en.w / 2.0;
            double ecy = en.y + en.h / 2.0;
            if (Math.hypot(ecx - cx, ecy - cy) <= radius + Math.max(en.w, en.h) * 0.4) {
                double ang = Math.atan2(ecy - cy, ecx - cx);
                double knock = (en.type == 3 ? 110 : 250);
                onHit.onHitEnemy(en, dmg, color, Math.cos(ang) * knock, -160, applyBurn);
            }
        }
    }

    /**
     * Llamar antes de mover los proyectiles en updateProjectiles(dt):
     * invierte vx/vy antes de chocar con pared sólida para que GamePanel no los borre.
     */
    public void applyProjectileRicochet(List<PlayerProjectile> projectiles, LevelManager level, double dt) {
        if (ricochetBounces <= 0 || projectiles == null || level == null) return;

        Set<PlayerProjectile> alive = Collections.newSetFromMap(new IdentityHashMap<>());
        for (PlayerProjectile p : projectiles) {
            alive.add(p);
            int left = projBounces.getOrDefault(p, ricochetBounces);
            if (left <= 0) continue;

            double nx = p.x + p.vx * dt;
            double ny = p.y + p.vy * dt;
            if (level.isSolidTile(nx, ny)) {
                boolean hitX = level.isSolidTile(nx, p.y);
                boolean hitY = level.isSolidTile(p.x, ny);
                if (hitX) p.vx = -p.vx;
                if (hitY) p.vy = -p.vy;
                if (!hitX && !hitY) {
                    p.vx = -p.vx;
                    p.vy = -p.vy;
                }
                p.hitEnemies.clear(); // puede volver a impactar tras rebotar
                projBounces.put(p, left - 1);
                fxRings.add(new PulseRingFx(p.x, p.y, 18, 0.16,
                    p.color != null ? p.color : new Color(92, 248, 225)));
            }
        }
        projBounces.keySet().retainAll(alive);
    }

    public void onCoinCollected(Player player, List<FloatingText> texts) {
        if (!activeSynergies.contains(Synergy.PHOENIX_FORTUNE) || player == null) return;
        fortuneCoinCounter++;
        if (fortuneCoinCounter >= 8) {
            fortuneCoinCounter = 0;
            if (player.hp < player.maxHp) {
                player.hp = Math.min(player.maxHp, player.hp + 1.0);
                if (texts != null) {
                    texts.add(new FloatingText(player.px, player.py - 16,
                        "+1 HP", new Color(255, 214, 64), 0.7));
                }
            }
        }
    }

    public void drawPlayerEffects(Graphics2D g, Player player, double animTime) {
        if (player != null && hasAegis) {
            double cx = player.px + player.pw / 2.0;
            double cy = player.py + player.ph / 2.0;
            if (aegisReady) {
                int pulse = (int) (Math.sin(animTime * 5) * 2);
                int r = 32 + pulse;
                g.setColor(new Color(108, 212, 255, 130));
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    1f, new float[]{8f, 5f}, (float) (animTime * 18)));
                g.drawOval((int) (cx - r), (int) (cy - r), r * 2, r * 2);
                g.setStroke(new BasicStroke(1f));
            } else {
                // Arco fino de recarga del Escudo Rúnico
                double prog = 1.0 - Math.max(0.0, Math.min(1.0, aegisTimer / aegisCooldownMax));
                g.setColor(new Color(108, 212, 255, 85));
                g.setStroke(new BasicStroke(2f));
                g.drawArc((int) (cx - 29), (int) (cy - 29), 58, 58, 90, -(int) (360 * prog));
                g.setStroke(new BasicStroke(1f));
            }
        }

        for (PulseRingFx r : fxRings) {
            float prog = (float) Math.max(0.0, r.life / r.maxLife);
            double rad = 8 + (r.maxR - 8) * (1.0 - prog);
            int alpha = Math.max(0, Math.min(255, (int) (210 * prog)));
            g.setColor(new Color(r.color.getRed(), r.color.getGreen(), r.color.getBlue(), alpha));
            g.setStroke(new BasicStroke(Math.max(1.5f, 4.5f * prog)));
            g.drawOval((int) (r.x - rad), (int) (r.y - rad), (int) (rad * 2), (int) (rad * 2));
            g.setStroke(new BasicStroke(1f));
        }
    }

    public void drawSynergyBadges(Graphics2D g, int x, int y) {
        if (activeSynergies.isEmpty()) return;
        int cy = y;
        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        for (Synergy syn : activeSynergies) {
            String txt = "★ " + syn.title.toUpperCase();
            int w = g.getFontMetrics().stringWidth(txt) + 14;
            g.setColor(new Color(18, 16, 30, 215));
            g.fillRoundRect(x, cy, w, 19, 6, 6);
            g.setColor(syn.color);
            g.drawRoundRect(x, cy, w, 19, 6, 6);
            g.drawString(txt, x + 7, cy + 13);
            cy += 23;
        }
    }

    private Set<String> collectOwnedNames(Player player) {
        Set<String> set = new HashSet<>();
        if (player == null || player.activeRelics == null) return set;
        for (Relic.Badge badge : player.activeRelics) {
            if (badge != null && badge.name != null) set.add(badge.name);
        }
        return set;
    }

    private String displayNameOf(String id) {
        switch (id) {
            case "aegis":    return "Escudo Rúnico";
            case "ricochet": return "Proyectil Rebote";
            case "magnet":   return "Imán Ancestral";
            case "conduit":  return "Canalizador Arcano";
            case "thorns":   return "Espinas de Hierro";
            default:         return "Vuelo Ligero";
        }
    }

    public double getMagnetRadiusBonus() { return extraMagnetRadius; }
    public double getMagnetSpeedBonus() { return extraMagnetSpeed; }
    public int getRicochetBounces() { return ricochetBounces; }
    public boolean hasAegis() { return hasAegis; }
    public boolean isAegisReady() { return aegisReady; }
    public double getAegisCooldownLeft() { return aegisTimer; }
    public Set<Synergy> getActiveSynergies() { return Collections.unmodifiableSet(activeSynergies); }
}