package cryptclimber.core;

import static cryptclimber.config.GameConfig.MAX_UPG_LVL;
import static cryptclimber.config.GameConfig.SAVE_FILE;
import cryptclimber.config.GameConfig.WeaponType;
import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

public class SaveData {

    public int bankGold = 0;
    public int maxFloor = 0;
    public int maxBossFloorKilled = 0;
    public int totalKills = 0;
    public int bestCombo = 0;
    public boolean muted = false;

    public int lvlHp = 0;
    public int lvlRegen = 0;
    public int lvlDmg = 0;
    public int lvlRange = 0;
    public int lvlCrit = 0;
    public int lvlSpeed = 0;
    public int lvlGold = 0;

    public WeaponType selectedWeapon = WeaponType.SWORD;

    // Personalización del héroe y armaduras compradas
    public boolean heroFemale = false;
    public int heroArmorId = 0;
    public int heroSkinIdx = 0;
    public int heroHairIdx = 0;
    public int heroPrimaryIdx = 0;
    public int heroAccentIdx = 0;
    public int purchasedArmorsMask = 0;

    public static class UpgradeResult {
        public final boolean success;
        public final String message;
        public final Color color;

        public UpgradeResult(boolean success, String message, Color color) {
            this.success = success;
            this.message = message;
            this.color = color;
        }
    }

    public void load() {
        File f = new File(SAVE_FILE);
        if (!f.exists()) return;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            bankGold           = Math.max(0, parseIntSafe(p.getProperty("bankGold"), 0));
            maxFloor           = Math.max(0, parseIntSafe(p.getProperty("maxFloor"), 0));
            maxBossFloorKilled = Math.max(0, parseIntSafe(p.getProperty("maxBossFloorKilled"), 0));
            totalKills         = Math.max(0, parseIntSafe(p.getProperty("totalKills"), 0));
            bestCombo          = Math.max(0, parseIntSafe(p.getProperty("bestCombo"), 0));
            muted              = Boolean.parseBoolean(p.getProperty("muted", "false"));
            lvlHp              = clampLvl(parseIntSafe(p.getProperty("lvlHp"), 0));
            lvlRegen           = clampLvl(parseIntSafe(p.getProperty("lvlRegen"), 0));
            lvlDmg             = clampLvl(parseIntSafe(p.getProperty("lvlDmg"), 0));
            lvlRange           = clampLvl(parseIntSafe(p.getProperty("lvlRange"), 0));
            lvlCrit            = clampLvl(parseIntSafe(p.getProperty("lvlCrit"), 0));
            lvlSpeed           = clampLvl(parseIntSafe(p.getProperty("lvlSpeed"), 0));
            lvlGold            = clampLvl(parseIntSafe(p.getProperty("lvlGold"), 0));
            String wStr        = p.getProperty("weapon", "SWORD");
            selectedWeapon     = "RANGED".equalsIgnoreCase(wStr) ? WeaponType.RANGED : WeaponType.SWORD;

            heroFemale          = Boolean.parseBoolean(p.getProperty("heroFemale", "false"));
            heroArmorId         = Math.max(0, Math.min(12, parseIntSafe(p.getProperty("heroArmorId"), 0)));
            heroSkinIdx         = Math.max(0, parseIntSafe(p.getProperty("heroSkinIdx"), 0));
            heroHairIdx         = Math.max(0, parseIntSafe(p.getProperty("heroHairIdx"), 0));
            heroPrimaryIdx      = Math.max(0, parseIntSafe(p.getProperty("heroPrimaryIdx"), 0));
            heroAccentIdx       = Math.max(0, parseIntSafe(p.getProperty("heroAccentIdx"), 0));
            purchasedArmorsMask = Math.max(0, parseIntSafe(p.getProperty("purchasedArmorsMask"), 0));
        } catch (IOException ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("bankGold",           String.valueOf(bankGold));
        p.setProperty("maxFloor",           String.valueOf(maxFloor));
        p.setProperty("maxBossFloorKilled", String.valueOf(maxBossFloorKilled));
        p.setProperty("totalKills",         String.valueOf(totalKills));
        p.setProperty("bestCombo",          String.valueOf(bestCombo));
        p.setProperty("muted",              String.valueOf(muted));
        p.setProperty("lvlHp",              String.valueOf(lvlHp));
        p.setProperty("lvlRegen",           String.valueOf(lvlRegen));
        p.setProperty("lvlDmg",             String.valueOf(lvlDmg));
        p.setProperty("lvlRange",           String.valueOf(lvlRange));
        p.setProperty("lvlCrit",            String.valueOf(lvlCrit));
        p.setProperty("lvlSpeed",           String.valueOf(lvlSpeed));
        p.setProperty("lvlGold",            String.valueOf(lvlGold));
        p.setProperty("weapon",             selectedWeapon.name());

        p.setProperty("heroFemale",          String.valueOf(heroFemale));
        p.setProperty("heroArmorId",         String.valueOf(heroArmorId));
        p.setProperty("heroSkinIdx",         String.valueOf(heroSkinIdx));
        p.setProperty("heroHairIdx",         String.valueOf(heroHairIdx));
        p.setProperty("heroPrimaryIdx",      String.valueOf(heroPrimaryIdx));
        p.setProperty("heroAccentIdx",       String.valueOf(heroAccentIdx));
        p.setProperty("purchasedArmorsMask", String.valueOf(purchasedArmorsMask));

        try (FileOutputStream out = new FileOutputStream(SAVE_FILE)) {
            p.store(out, "Crypt Climber Save Data");
        } catch (IOException ignored) {
        }
    }

    public boolean hasPurchasedArmor(int armorId) {
        if (armorId < 0 || armorId >= 31) return false;
        return (purchasedArmorsMask & (1 << armorId)) != 0;
    }

    public void markArmorPurchased(int armorId) {
        if (armorId < 0 || armorId >= 31) return;
        purchasedArmorsMask |= (1 << armorId);
        save();
    }

    public boolean recordBossKillFloor(int floorNum) {
        if (floorNum > maxBossFloorKilled) {
            maxBossFloorKilled = floorNum;
            save();
            return true;
        }
        return false;
    }

    public boolean setWeapon(WeaponType w) {
        if (selectedWeapon != w) {
            selectedWeapon = w;
            save();
            return true;
        }
        return false;
    }

    public void toggleMute() {
        muted = !muted;
        save();
    }

    public double getBaseDamage(WeaponType w) {
        return (w == WeaponType.SWORD) ? (24 + lvlDmg * 4) : (32 + lvlDmg * 5);
    }

    public double getBaseAttackInterval(WeaponType w) {
        return (w == WeaponType.SWORD) ? 1.0 : 2.0;
    }

    public String getWeaponName(WeaponType w) {
        return (w == WeaponType.SWORD) ? "Espada 360°" : "Ballesta Arcana";
    }

    public int getUpgradeLevel(int idx) {
        switch (idx) {
            case 0: return lvlHp;
            case 1: return lvlRegen;
            case 2: return lvlDmg;
            case 3: return lvlRange;
            case 4: return lvlCrit;
            case 5: return lvlSpeed;
            case 6: return lvlGold;
            default: return 0;
        }
    }

    public int getUpgradeCost(int idx) {
        int lvl = getUpgradeLevel(idx);
        return 35 + lvl * 35;
    }

    public UpgradeResult buyUpgrade(int idx) {
        if (idx < 0 || idx > 6) {
            return new UpgradeResult(false, "", Color.WHITE);
        }
        int lvl = getUpgradeLevel(idx);
        if (lvl >= MAX_UPG_LVL) {
            return new UpgradeResult(false, "Esa mejora ya está al máximo.", new Color(255, 214, 64));
        }
        int cost = getUpgradeCost(idx);
        if (bankGold < cost) {
            return new UpgradeResult(false, "Te falta oro (" + (cost - bankGold) + "G más).", new Color(255, 95, 110));
        }

        bankGold -= cost;
        String msg = "";
        switch (idx) {
            case 0: lvlHp++;    msg = "¡Vitalidad mejorada (+20 HP máx)!"; break;
            case 1: lvlRegen++; msg = "¡Regeneración mejorada (+0.25 HP/s)!"; break;
            case 2: lvlDmg++;   msg = "¡Fuerza mejorada (+4 espada / +5 ballesta)!"; break;
            case 3: lvlRange++; msg = "¡Alcance mejorado (+10 px / perforación)!"; break;
            case 4: lvlCrit++;  msg = "¡Crítico mejorado (+5%)!"; break;
            case 5: lvlSpeed++; msg = "¡Agilidad mejorada (+25 velocidad)!"; break;
            case 6: lvlGold++;  msg = "¡Codicia mejorada (+10% oro)!"; break;
        }
        save();
        return new UpgradeResult(true, msg, new Color(90, 255, 140));
    }

    private int parseIntSafe(String val, int fallback) {
        if (val == null) return fallback;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private int clampLvl(int lvl) {
        return Math.max(0, Math.min(MAX_UPG_LVL, lvl));
    }
}