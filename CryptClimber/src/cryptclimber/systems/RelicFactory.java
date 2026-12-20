package cryptclimber.systems;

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
        poolIds.add("steel");
        poolIds.add("forge");
        poolIds.add("weapon_spec");
        poolIds.add("boots");
        poolIds.add("titan");
        poolIds.add("phoenix");
        poolIds.add("midas");
        if (!player.fireBlade) poolIds.add("fire");
        if (player.attackInterval > MIN_ATTACK_INTERVAL + 0.01) poolIds.add("reload");
        if (!player.lightningDash) poolIds.add("dash");
        if (!player.vampirism) poolIds.add("vamp");
        if (player.critChance < 0.89) poolIds.add("crit");

        Collections.shuffle(poolIds, rand);

        Rarity[] rarities = new Rarity[3];
        boolean hasRarePlus = false;
        for (int i = 0; i < 3; i++) {
            rarities[i] = rollRarity(floor, bossFloor, rand);
            if (rarities[i].ordinal() >= Rarity.RARE.ordinal()) hasRarePlus = true;
        }
        if (bossFloor && !hasRarePlus) {
            int slot = rand.nextInt(3);
            int rRoll = rand.nextInt(100);
            rarities[slot] = (rRoll < 55) ? Rarity.RARE : (rRoll < 86 ? Rarity.EPIC : Rarity.LEGENDARY);
        }

        List<Relic> choices = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            choices.add(buildRelic(poolIds.get(i), rarities[i], player, save));
        }
        return choices;
    }

    public static Rarity rollRarity(int floor, boolean bossFloor, Random rand) {
        int luck = Math.min(20, (floor - 1) * 2) + (bossFloor ? 12 : 0);
        int wCommon    = Math.max(10, Rarity.COMMON.baseWeight - luck * 2);
        int wUncommon  = Rarity.UNCOMMON.baseWeight + (bossFloor ? 0 : Math.min(6, floor / 2));
        int wRare      = Rarity.RARE.baseWeight + (int) (luck * 0.8);
        int wEpic      = Rarity.EPIC.baseWeight + (int) (luck * 0.65);
        int wLegendary = Rarity.LEGENDARY.baseWeight + (int) (luck * 0.45);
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
                int[] pct = {20, 27, 36, 48, 64};
                int p = pct[idx];
                return new Relic("Fuerza de Acero", "+" + p + "% daño total en tu arma.",
                    new Color(205, 218, 236), r, true, () -> player.weaponDamage *= (1.0 + p / 100.0));
            }
            case "forge": {
                int[] lvls = {1, 1, 2, 2, 3};
                int[] extraPct = {0, 10, 0, 12, 15};
                int lv = lvls[idx];
                int ex = extraPct[idx];
                String desc = "Sube tu arma +" + lv + (lv == 1 ? " nivel" : " niveles")
                    + (ex > 0 ? (" y +" + ex + "% daño extra.") : " (forja gratuita).");
                return new Relic("Templado Maestro", desc,
                    new Color(255, 195, 75), r, true, () -> {
                        player.upgradeWeaponLevel(save.selectedWeapon, lv);
                        if (ex > 0) player.weaponDamage *= (1.0 + ex / 100.0);
                    });
            }
            case "fire": {
                int[] bDmg = {6, 9, 13, 18, 25};
                int[] flat = {4, 6, 9, 13, 18};
                int bd = bDmg[idx];
                int fl = flat[idx];
                return new Relic("Aura de Fuego",
                    "Quema por " + bd + " daño y suma +" + fl + " daño base.",
                    new Color(255, 130, 40), r, true, () -> {
                        player.fireBlade = true;
                        player.burnDamage = bd;
                        player.weaponDamage += fl;
                    });
            }
            case "weapon_spec": {
                if (save.selectedWeapon == WeaponType.SWORD) {
                    int[] addR = {14, 19, 25, 34, 45};
                    int ar = addR[idx];
                    return new Relic("Filo Gigante", "+" + ar + " px al radio del corte circular 360°.",
                        new Color(115, 225, 255), r, true, () -> player.swordRange += ar);
                } else {
                    int[] addP = {1, 1, 2, 2, 3};
                    int[] dmgB = {0, 0, 0, 15, 20};
                    int ap = addP[idx];
                    int db = dmgB[idx];
                    boolean spd = (idx == 1);
                    String desc = "+" + ap + (ap == 1 ? " proyectil extra" : " proyectiles extra")
                        + (spd ? " y +60 vel." : (db > 0 ? (" y +" + db + "% daño.") : " en abanico."));
                    return new Relic("Disparo Múltiple", desc,
                        new Color(115, 225, 255), r, true, () -> {
                            player.extraProjectiles += ap;
                            if (spd) player.boltSpeed = Math.min(900, player.boltSpeed + 60);
                            if (db > 0) player.weaponDamage *= (1.0 + db / 100.0);
                        });
                }
            }
            case "reload": {
                int[] pct = {12, 16, 22, 29, 38};
                int p = pct[idx];
                double next = Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * (1.0 - p / 100.0));
                return new Relic("Recarga Rápida",
                    String.format("-%d%% recarga de arma (pasa a %.2fs).", p, next),
                    new Color(80, 255, 215), r, true,
                    () -> player.attackInterval = Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * (1.0 - p / 100.0)));
            }
            case "boots": {
                int[] jAdd = {1, 1, 2, 2, 3};
                int[] sAdd = {0, 20, 0, 35, 50};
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
                double[] dMult = {0.75, 1.0, 1.35, 1.8, 2.4};
                double[] cdRed = {0.0, 0.0, 0.08, 0.14, 0.22};
                double dm = dMult[idx];
                double cr = cdRed[idx];
                String desc = String.format("Atravesar enemigos hace %.0f%% daño", dm * 100)
                    + (cr > 0 ? String.format(" y -%.2fs recarga dash.", cr) : ".");
                return new Relic("Dash Relámpago", desc,
                    new Color(70, 240, 255), r, false, () -> {
                        player.lightningDash = true;
                        player.lightningDashMult = dm;
                        player.dashMaxCooldown = Math.max(0.28, player.dashMaxCooldown - cr);
                    });
            }
            case "vamp": {
                int[] heals = {12, 16, 22, 29, 38};
                int[] every = {6, 5, 5, 4, 3};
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
                int[] cAdd = {10, 14, 18, 24, 32};
                double[] cmAdd = {0.0, 0.0, 0.20, 0.35, 0.60};
                int ca = cAdd[idx];
                double cma = cmAdd[idx];
                String desc = "+" + ca + "% prob. de crítico"
                    + (cma > 0 ? String.format(" y +%.2fx daño crítico.", cma) : ".");
                return new Relic("Ojo de Halcón", desc,
                    new Color(255, 214, 64), r, true, () -> {
                        player.critChance = Math.min(0.90, player.critChance + ca / 100.0);
                        player.critMult += cma;
                    });
            }
            case "titan": {
                int[] hpAdd = {20, 27, 36, 48, 64};
                int ha = hpAdd[idx];
                return new Relic("Corazón de Titán",
                    "+" + ha + " HP máximos y te cura +" + ha + " HP.",
                    new Color(255, 95, 135), r, false, () -> {
                        player.maxHp += ha;
                        player.hp = Math.min(player.maxHp, player.hp + ha);
                    });
            }
            case "phoenix": {
                double[] reg = {0.30, 0.45, 0.65, 0.90, 1.30};
                double rg = reg[idx];
                return new Relic("Sangre Fénix",
                    String.format("+%.2f HP/s de regeneración pasiva.", rg),
                    new Color(90, 255, 140), r, false, () -> player.hpRegen += rg);
            }
            default: {
                int[] gPct = {15, 25, 35, 50, 70};
                int[] gFlat = {0, 15, 25, 40, 65};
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