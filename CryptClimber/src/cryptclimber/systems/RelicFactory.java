package cryptclimber.systems;

import static cryptclimber.config.GameConfig.MAX_CRIT_MULT;
import static cryptclimber.config.GameConfig.MAX_EXTRA_PROJECTILES;
import static cryptclimber.config.GameConfig.MAX_WEAPON_DMG_BONUS;
import static cryptclimber.config.GameConfig.MAX_WEAPON_LEVEL;
import static cryptclimber.config.GameConfig.MIN_ATTACK_INTERVAL;
import cryptclimber.config.GameConfig.Rarity;
import cryptclimber.config.GameConfig.WeaponType;
import cryptclimber.core.SaveData;
import cryptclimber.model.Player;
import cryptclimber.model.Relic;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class RelicFactory {

    public static List<Relic> generateChoices(int floor, boolean bossFloor, Player player,
                                              SaveData save, Random rand) {
        List<String> poolIds = new ArrayList<>();
        if (player.weaponDamageBonus < MAX_WEAPON_DMG_BONUS - 0.001) poolIds.add("steel");
        if (!player.isMaxWeaponLevel()) poolIds.add("forge");
        if (save.selectedWeapon == WeaponType.SWORD) {
            if (player.swordRange < 200) poolIds.add("weapon_spec");
        } else {
            if (player.extraProjectiles < MAX_EXTRA_PROJECTILES) poolIds.add("weapon_spec");
        }
        poolIds.add("boots");
        poolIds.add("titan");
        poolIds.add("phoenix");
        poolIds.add("midas");
        if (!player.fireBlade) poolIds.add("fire");
        if (player.attackInterval > MIN_ATTACK_INTERVAL + 0.01) poolIds.add("reload");
        if (!player.lightningDash) poolIds.add("dash");
        if (!player.vampirism) poolIds.add("vamp");
        if (player.critChance < 0.84 || player.critMult < MAX_CRIT_MULT - 0.001) poolIds.add("crit");

        Collections.shuffle(poolIds, rand);

        List<Relic> choices = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            Rarity rarity = rollRarity(floor, bossFloor, rand);
            choices.add(buildRelic(poolIds.get(i), rarity, player, save));
        }
        return choices;
    }

    public static Rarity rollRarity(int floor, boolean bossFloor, Random rand) {
        int luck = Math.min(14, Math.max(0, floor - 1)) + (bossFloor ? 6 : 0);
        int wCommon    = Math.max(24, Rarity.COMMON.baseWeight - (int) (luck * 1.4));
        int wUncommon  = Rarity.UNCOMMON.baseWeight + (bossFloor ? 0 : Math.min(4, floor / 4));
        int wRare      = Rarity.RARE.baseWeight + (int) (luck * 0.70);
        int wEpic      = Rarity.EPIC.baseWeight + (int) (luck * 0.45);
        int wLegendary = Rarity.LEGENDARY.baseWeight + (int) (luck * 0.25);
        int total = wCommon + wUncommon + wRare + wEpic + wLegendary;
        int roll = rand.nextInt(total);
        if ((roll -= wCommon) < 0) return Rarity.COMMON;
        if ((roll -= wUncommon) < 0) return Rarity.UNCOMMON;
        if ((roll -= wRare) < 0) return Rarity.RARE;
        if ((roll -= wEpic) < 0) return Rarity.EPIC;
        return Rarity.LEGENDARY;
    }

    private static Relic buildRelic(String id, Rarity r, Player player, SaveData save) {
        int idx = r.ordinal();
        switch (id) {
            case "steel": {
                int[] pct = {10, 14, 18, 24, 30};
                int p = pct[idx];
                return new Relic("Fuerza de Acero", "+" + p + "% bono de daño (tope +200%).",
                    new Color(205, 218, 236), r, true, () -> player.addWeaponDamageBonus(p / 100.0));
            }
            case "forge": {
                int[] lvls = {1, 1, 1, 2, 2};
                int[] extraPct = {0, 5, 10, 8, 14};
                int lv = Math.max(1, Math.min(lvls[idx], MAX_WEAPON_LEVEL - player.weaponLevel));
                int ex = extraPct[idx];
                String desc = "Sube tu arma +" + lv + (lv == 1 ? " nivel" : " niveles")
                    + (ex > 0 ? (" y +" + ex + "% bono daño.") : " (forja gratuita).");
                return new Relic("Templado Maestro", desc,
                    new Color(255, 195, 75), r, true, () -> {
                        player.upgradeWeaponLevel(save.selectedWeapon, lv);
                        if (ex > 0) player.addWeaponDamageBonus(ex / 100.0);
                    });
            }
            case "fire": {
                int[] bDmg = {5, 8, 11, 15, 21};
                int[] flat = {2, 3, 5, 7, 10};
                int bd = bDmg[idx];
                int fl = flat[idx];
                return new Relic("Aura de Fuego",
                    "Quema por " + bd + " daño y suma +" + fl + " daño base.",
                    new Color(255, 130, 40), r, true, () -> {
                        player.fireBlade = true;
                        player.burnDamage = bd;
                        player.addFlatWeaponDamage(fl);
                    });
            }
            case "weapon_spec": {
                if (save.selectedWeapon == WeaponType.SWORD) {
                    int[] addR = {10, 14, 18, 24, 30};
                    int ar = addR[idx];
                    return new Relic("Filo Gigante", "+" + ar + " px al radio del corte 360° (máx. 200).",
                        new Color(115, 225, 255), r, true,
                        () -> player.swordRange = Math.min(200, player.swordRange + ar));
                } else {
                    int[] addP = {1, 1, 1, 2, 2};
                    int[] dmgB = {0, 0, 6, 8, 12};
                    int ap = Math.max(1, Math.min(addP[idx], MAX_EXTRA_PROJECTILES - player.extraProjectiles));
                    int db = dmgB[idx];
                    boolean spd = (idx == 1);
                    String desc = "+" + ap + (ap == 1 ? " proyectil extra" : " proyectiles extra")
                        + (spd ? " y +50 vel." : (db > 0 ? (" y +" + db + "% bono daño.") : " en abanico."));
                    return new Relic("Disparo Múltiple", desc,
                        new Color(115, 225, 255), r, true, () -> {
                            player.addExtraProjectiles(ap);
                            if (spd) player.boltSpeed = Math.min(860, player.boltSpeed + 50);
                            if (db > 0) player.addWeaponDamageBonus(db / 100.0);
                        });
                }
            }
            case "reload": {
                int[] pct = {8, 11, 15, 20, 25};
                int p = pct[idx];
                double next = Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * (1.0 - p / 100.0));
                return new Relic("Recarga Rápida",
                    String.format("-%d%% recarga de arma (pasa a %.2fs).", p, next),
                    new Color(80, 255, 215), r, true,
                    () -> player.attackInterval = Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * (1.0 - p / 100.0)));
            }
            case "boots": {
                int[] jAdd = {1, 1, 2, 2, 2};
                int[] sAdd = {0, 18, 0, 28, 40};
                int ja = jAdd[idx];
                int sa = sAdd[idx];
                String desc = "+" + ja + (ja == 1 ? " salto aéreo" : " saltos aéreos")
                    + (sa > 0 ? (" y +" + sa + " velocidad.") : " extra.");
                return new Relic("Botas Aladas", desc,
                    new Color(90, 240, 150), r, false, () -> {
                        player.maxJumps += ja;
                        player.playerSpeed += sa;
                    });
            }
            case "dash": {
                double[] dMult = {0.65, 0.85, 1.10, 1.40, 1.75};
                double[] cdRed = {0.0, 0.0, 0.06, 0.10, 0.16};
                double dm = dMult[idx];
                double cr = cdRed[idx];
                String desc = String.format("Atravesar enemigos hace %.0f%% daño", dm * 100)
                    + (cr > 0 ? String.format(" y -%.2fs recarga dash.", cr) : ".");
                return new Relic("Dash Relámpago", desc,
                    new Color(70, 240, 255), r, false, () -> {
                        player.lightningDash = true;
                        player.lightningDashMult = dm;
                        player.dashMaxCooldown = Math.max(0.30, player.dashMaxCooldown - cr);
                    });
            }
            case "vamp": {
                int[] heals = {10, 14, 18, 24, 30};
                int[] every = {7, 6, 5, 5, 4};
                int h = heals[idx];
                int ev = every[idx];
                return new Relic("Colmillo Vampiro",
                    "Cura +" + h + " HP cada " + ev + " enemigos derrotados.",
                    new Color(230, 52, 72), r, false, () -> {
                        player.vampirism = true;
                        player.vampHeal = h;
                        player.vampInterval = ev;
                        player.vampCounter = 0;
                    });
            }
            case "crit": {
                int[] cAdd = {6, 9, 12, 16, 20};
                double[] cmAdd = {0.0, 0.0, 0.10, 0.20, 0.30};
                int ca = cAdd[idx];
                double cma = cmAdd[idx];
                String desc = "+" + ca + "% prob. de crítico"
                    + (cma > 0 ? String.format(" y +%.2fx daño crít. (máx. 2.6x).", cma) : ".");
                return new Relic("Ojo de Halcón", desc,
                    new Color(255, 214, 64), r, true, () -> {
                        player.critChance = Math.min(0.85, player.critChance + ca / 100.0);
                        if (cma > 0) player.addCritMult(cma);
                    });
            }
            case "titan": {
                int[] hpAdd = {20, 26, 34, 44, 56};
                int ha = hpAdd[idx];
                return new Relic("Corazón de Titán",
                    "+" + ha + " HP máximos y te cura +" + ha + " HP.",
                    new Color(255, 95, 135), r, false, () -> {
                        player.maxHp += ha;
                        player.hp = Math.min(player.maxHp, player.hp + ha);
                    });
            }
            case "phoenix": {
                double[] reg = {0.25, 0.38, 0.55, 0.75, 1.05};
                double rg = reg[idx];
                return new Relic("Sangre Fénix",
                    String.format("+%.2f HP/s de regeneración pasiva.", rg),
                    new Color(90, 255, 140), r, false, () -> player.hpRegen += rg);
            }
            default: {
                int[] gPct = {10, 16, 24, 32, 45};
                int[] gFlat = {0, 10, 18, 28, 45};
                int gp = gPct[idx];
                int gf = gFlat[idx];
                String desc = "+" + gp + "% valor de monedas"
                    + (gf > 0 ? (" y +" + gf + "G al instante.") : " durante la partida.");
                return new Relic("Toque de Midas", desc,
                    new Color(255, 210, 60), r, false, () -> {
                        player.runGoldBonus += gp / 100.0;
                        player.runGold += gf;
                    });
            }
        }
    }

    private RelicFactory() {}
}