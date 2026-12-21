package cryptclimber.core;

import static cryptclimber.config.GameConfig.MAX_UPG_LVL;
import static cryptclimber.config.GameConfig.SAVE_FILE;
import cryptclimber.config.GameConfig.WeaponType;
import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

public class SaveData {

    private static final String[] DEFAULT_WEAPON_KEYS = {
        "SWORD", "CROSSBOW", "SPEAR", "ORBS"
    };

    public int bankGold = 0;
    public int maxFloor = 0;
    public int maxBossFloorKilled = 0;
    public int totalKills = 0;
    public int bestCombo = 0;
    public boolean muted = false;

    // Mejoras globales
    public int lvlHp = 0;
    public int lvlRegen = 0;
    public int lvlSpeed = 0;
    public int lvlGold = 0;

    // Reflejo sincronizado de las 3 mejoras de combate del arma activa
    public int lvlDmg = 0;
    public int lvlRange = 0;
    public int lvlCrit = 0;

    public WeaponType selectedWeapon = WeaponType.SWORD;

    // Mejoras de combate independientes por arma: [0]=dmg, [1]=range, [2]=crit
    private final Map<String, int[]> weaponUpgrades = new LinkedHashMap<>();
    private String activeWeaponKey = "SWORD";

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

    public SaveData() {
        for (String key : DEFAULT_WEAPON_KEYS) {
            weaponUpgrades.put(key, new int[]{0, 0, 0});
        }
    }

    public static boolean isWeaponSpecificUpgrade(int idx) {
        return idx == 2 || idx == 3 || idx == 4;
    }

    public String getActiveWeaponKey() {
        return activeWeaponKey;
    }

    public void setActiveWeaponKey(String weaponKey) {
        String key = normalizeWeaponKey(weaponKey);
        ensureWeaponEntry(key);
        activeWeaponKey = key;
        selectedWeapon = toWeaponType(key);
        syncActiveWeaponFields();
    }

    public int getWeaponDmgLevel(String weaponKey) {
        return ensureWeaponEntry(normalizeWeaponKey(weaponKey))[0];
    }

    public int getWeaponRangeLevel(String weaponKey) {
        return ensureWeaponEntry(normalizeWeaponKey(weaponKey))[1];
    }

    public int getWeaponCritLevel(String weaponKey) {
        return ensureWeaponEntry(normalizeWeaponKey(weaponKey))[2];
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
            lvlSpeed           = clampLvl(parseIntSafe(p.getProperty("lvlSpeed"), 0));
            lvlGold            = clampLvl(parseIntSafe(p.getProperty("lvlGold"), 0));

            int legacyDmg      = clampLvl(parseIntSafe(p.getProperty("lvlDmg"), 0));
            int legacyRange    = clampLvl(parseIntSafe(p.getProperty("lvlRange"), 0));
            int legacyCrit     = clampLvl(parseIntSafe(p.getProperty("lvlCrit"), 0));

            String wStr        = p.getProperty("weapon", "SWORD");
            selectedWeapon     = "RANGED".equalsIgnoreCase(wStr) ? WeaponType.RANGED : WeaponType.SWORD;

            String savedActive = p.getProperty("activeWeaponKey");
            if (savedActive != null && !savedActive.trim().isEmpty()) {
                activeWeaponKey = normalizeWeaponKey(savedActive);
            } else {
                activeWeaponKey = (selectedWeapon == WeaponType.RANGED) ? "CROSSBOW" : "SWORD";
            }

            // Carga por arma con migración automática si el archivo proviene de una versión anterior
            for (String key : DEFAULT_WEAPON_KEYS) {
                int[] levels = ensureWeaponEntry(key);
                String pDmg   = p.getProperty("weapon." + key + ".lvlDmg");
                String pRange = p.getProperty("weapon." + key + ".lvlRange");
                String pCrit  = p.getProperty("weapon." + key + ".lvlCrit");

                levels[0] = clampLvl(pDmg != null ? parseIntSafe(pDmg, legacyDmg) : legacyDmg);
                levels[1] = clampLvl(pRange != null ? parseIntSafe(pRange, legacyRange) : legacyRange);
                levels[2] = clampLvl(pCrit != null ? parseIntSafe(pCrit, legacyCrit) : legacyCrit);
            }
            ensureWeaponEntry(activeWeaponKey);
            if (isLegacyWeaponKey(activeWeaponKey)) {
                selectedWeapon = toWeaponType(activeWeaponKey);
            }
            syncActiveWeaponFields();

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
        syncActiveWeaponFields();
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
        p.setProperty("activeWeaponKey",    activeWeaponKey);

        for (Map.Entry<String, int[]> entry : weaponUpgrades.entrySet()) {
            String key = entry.getKey();
            int[] lvls = entry.getValue();
            p.setProperty("weapon." + key + ".lvlDmg",   String.valueOf(lvls[0]));
            p.setProperty("weapon." + key + ".lvlRange", String.valueOf(lvls[1]));
            p.setProperty("weapon." + key + ".lvlCrit",  String.valueOf(lvls[2]));
        }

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
        if (w == null) return false;
        boolean typeMismatch = isLegacyWeaponKey(activeWeaponKey) && toWeaponType(activeWeaponKey) != w;
        if (selectedWeapon != w || typeMismatch) {
            selectedWeapon = w;
            if (typeMismatch) {
                activeWeaponKey = (w == WeaponType.RANGED) ? "CROSSBOW" : "SWORD";
                syncActiveWeaponFields();
            }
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
        String key = (w == WeaponType.RANGED) ? "CROSSBOW" : "SWORD";
        int dmgLvl = getWeaponDmgLevel(key);
        return (w == WeaponType.SWORD) ? (24 + dmgLvl * 4) : (32 + dmgLvl * 5);
    }

    public double getBaseAttackInterval(WeaponType w) {
        return (w == WeaponType.SWORD) ? 1.0 : 2.0;
    }

    public String getWeaponName(WeaponType w) {
        return (w == WeaponType.SWORD) ? "Espada 360°" : "Ballesta Arcana";
    }

    public int getUpgradeLevel(int idx) {
        return getUpgradeLevel(idx, activeWeaponKey);
    }

    public int getUpgradeLevel(int idx, String weaponKey) {
        switch (idx) {
            case 0: return lvlHp;
            case 1: return lvlRegen;
            case 2: return getWeaponDmgLevel(weaponKey);
            case 3: return getWeaponRangeLevel(weaponKey);
            case 4: return getWeaponCritLevel(weaponKey);
            case 5: return lvlSpeed;
            case 6: return lvlGold;
            default: return 0;
        }
    }

    public int getUpgradeCost(int idx) {
        return getUpgradeCost(idx, activeWeaponKey);
    }

    public int getUpgradeCost(int idx, String weaponKey) {
        int lvl = getUpgradeLevel(idx, weaponKey);
        return 35 + lvl * 35;
    }

    public UpgradeResult buyUpgrade(int idx) {
        return buyUpgrade(idx, activeWeaponKey, null);
    }

    public UpgradeResult buyUpgrade(int idx, String weaponKey, String weaponDisplayName) {
        if (idx < 0 || idx > 6) {
            return new UpgradeResult(false, "", Color.WHITE);
        }
        String key = normalizeWeaponKey(weaponKey);
        int lvl = getUpgradeLevel(idx, key);
        if (lvl >= MAX_UPG_LVL) {
            return new UpgradeResult(false, "Esa mejora ya está al máximo.", new Color(255, 214, 64));
        }
        int cost = getUpgradeCost(idx, key);
        if (bankGold < cost) {
            return new UpgradeResult(false, "Te falta oro (" + (cost - bankGold) + "G más).", new Color(255, 95, 110));
        }

        bankGold -= cost;
        String wLabel = (weaponDisplayName != null && !weaponDisplayName.trim().isEmpty())
            ? weaponDisplayName.trim()
            : defaultWeaponLabel(key);

        String msg = "";
        int[] wLvls = ensureWeaponEntry(key);
        switch (idx) {
            case 0:
                lvlHp++;
                msg = "¡Vitalidad mejorada (+12 HP máx)!";
                break;
            case 1:
                lvlRegen++;
                msg = "¡Regeneración mejorada (+0.15 HP/s)!";
                break;
            case 2:
                wLvls[0]++;
                syncActiveWeaponFields();
                msg = "¡Fuerza de " + wLabel + " mejorada (Nv." + wLvls[0] + ")!";
                break;
            case 3:
                wLvls[1]++;
                syncActiveWeaponFields();
                msg = "¡Alcance/Perf. de " + wLabel + " mejorado (Nv." + wLvls[1] + ")!";
                break;
            case 4:
                wLvls[2]++;
                syncActiveWeaponFields();
                msg = "¡Crítico de " + wLabel + " mejorado (+5%, Nv." + wLvls[2] + ")!";
                break;
            case 5:
                lvlSpeed++;
                msg = "¡Agilidad mejorada (+25 velocidad)!";
                break;
            case 6:
                lvlGold++;
                msg = "¡Codicia mejorada (+10% oro)!";
                break;
        }
        save();
        return new UpgradeResult(true, msg, new Color(90, 255, 140));
    }

    private void syncActiveWeaponFields() {
        int[] lvls = ensureWeaponEntry(activeWeaponKey);
        lvlDmg = lvls[0];
        lvlRange = lvls[1];
        lvlCrit = lvls[2];
    }

    private static boolean isLegacyWeaponKey(String normalizedKey) {
        return "SWORD".equals(normalizedKey) || "CROSSBOW".equals(normalizedKey);
    }

    private static WeaponType toWeaponType(String normalizedKey) {
        return "CROSSBOW".equals(normalizedKey) ? WeaponType.RANGED : WeaponType.SWORD;
    }

    private int[] ensureWeaponEntry(String normalizedKey) {
        return weaponUpgrades.computeIfAbsent(normalizedKey, k -> new int[]{0, 0, 0});
    }

    private String normalizeWeaponKey(String key) {
        if (key == null || key.trim().isEmpty()) {
            return (activeWeaponKey != null && !activeWeaponKey.isEmpty()) ? activeWeaponKey : "SWORD";
        }
        String norm = key.trim().toUpperCase(Locale.ROOT);
        if ("RANGED".equals(norm)) return "CROSSBOW";
        return norm;
    }

    private String defaultWeaponLabel(String key) {
        switch (key) {
            case "CROSSBOW": return "Ballesta Arcana";
            case "SPEAR":    return "Lanza Astral";
            case "ORBS":     return "Orbes Orbitales";
            default:         return "Espada 360°";
        }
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