package cryptclimber.model;

import static cryptclimber.config.GameConfig.MAX_CRIT_MULT;
import static cryptclimber.config.GameConfig.MAX_EXTRA_PROJECTILES;
import static cryptclimber.config.GameConfig.MAX_WEAPON_DMG_BONUS;
import static cryptclimber.config.GameConfig.MAX_WEAPON_LEVEL;
import static cryptclimber.config.GameConfig.MIN_ATTACK_INTERVAL;
import cryptclimber.config.GameConfig.Rarity;
import cryptclimber.config.GameConfig.WeaponType;
import cryptclimber.core.SaveData;
import java.util.ArrayList;
import java.util.List;

public class Player {

    public double px, py, vx, vy;
    public final int pw = 28, ph = 38;
    public boolean facingRight = true;
    public boolean onGround = false;
    public double coyoteTimer = 0;
    public double jumpBuffer = 0;
    public double dropThroughTimer = 0;
    public int jumpsLeft = 2, maxJumps = 2;
    public double playerSpeed = 290;

    // Combate automático y Dash
    public double dashTimer = 0, dashCooldown = 0;
    public double dashMaxCooldown = 0.62;
    public double attackTimer = 0;
    public double attackCooldown = 0;
    public double attackInterval = 1.0;
    public double invulnTimer = 0;

    // Stats de partida
    public double hp = 100, maxHp = 100;
    public double hpRegen = 0.5;
    public int runGold = 0;
    public int lastRunGold = 0;
    public double runGoldBonus = 0;
    public int kills = 0;
    public int comboCount = 0;
    public int runBestCombo = 0;
    public double comboTimer = 0;

    // Arma y pasivas
    public int weaponLevel = 1;
    public int weaponForgeCount = 0;
    public double baseWeaponDamage = 24;
    public double weaponDamageBonus = 0.0;
    public double weaponDamage = 24;
    public double swordRange = 64;
    public double boltSpeed = 560;
    public int extraProjectiles = 0;
    public int boltPierce = 0;
    public boolean fireBlade = false;
    public double burnDamage = 8;
    public boolean lightningDash = false;
    public double lightningDashMult = 0.85;
    public boolean vampirism = false;
    public double vampHeal = 15;
    public int vampInterval = 6;
    public int vampCounter = 0;
    public double critChance = 0.15;
    public double critMult = 1.80;

    public final List<Relic.Badge> activeRelics = new ArrayList<>();

    public static class UpgradeSummary {
        public final Rarity before;
        public final Rarity after;
        public final String statsText;

        public UpgradeSummary(Rarity before, Rarity after, String statsText) {
            this.before = before;
            this.after = after;
            this.statsText = statsText;
        }
    }

    public void resetForRun(SaveData save) {
        resetForRun(save, save.getActiveWeaponKey());
    }

    public void resetForRun(SaveData save, String weaponKey) {
        maxHp = 100 + save.lvlHp * 12;
        hp = maxHp;
        hpRegen = 0.5 + save.lvlRegen * 0.15;

        weaponLevel = 1;
        weaponForgeCount = 0;
        baseWeaponDamage = save.getBaseDamage(save.selectedWeapon);
        weaponDamageBonus = 0.0;
        recalculateWeaponDamage();
        attackInterval = save.getBaseAttackInterval(save.selectedWeapon);
        boltSpeed = 560;
        extraProjectiles = 0;
        critMult = 1.80;
        applyWeaponCombatUpgrades(save, weaponKey);
        playerSpeed = 290 + save.lvlSpeed * 25;

        runGold = 0;
        lastRunGold = 0;
        runGoldBonus = 0;
        kills = 0;
        comboCount = 0;
        runBestCombo = 0;
        comboTimer = 0;
        maxJumps = 2;

        fireBlade = false;
        burnDamage = 8;
        lightningDash = false;
        lightningDashMult = 0.85;
        dashMaxCooldown = 0.62;
        vampirism = false;
        vampHeal = 15;
        vampInterval = 6;
        vampCounter = 0;

        dropThroughTimer = 0;
        dashTimer = 0;
        dashCooldown = 0;
        attackCooldown = 0;
        attackTimer = 0;
        activeRelics.clear();
    }

    public void applyWeaponCombatUpgrades(SaveData save, String weaponKey) {
        int rangeLvl = save.getWeaponRangeLevel(weaponKey);
        int critLvl = save.getWeaponCritLevel(weaponKey);
        swordRange = 64 + rangeLvl * 10;
        boltPierce = Math.min(6, rangeLvl / 2);
        critChance = Math.min(0.85, 0.15 + critLvl * 0.05);
    }

    public double getWeaponLevelScale() {
        return 1.0 + Math.max(0, weaponLevel - 1) * 0.10;
    }

    public void setBaseWeaponDamage(double baseDmg) {
        this.baseWeaponDamage = Math.max(1.0, baseDmg);
        recalculateWeaponDamage();
    }

    public void addFlatWeaponDamage(double flat) {
        this.baseWeaponDamage = Math.max(1.0, this.baseWeaponDamage + flat);
        recalculateWeaponDamage();
    }

    public void addWeaponDamageBonus(double bonus) {
        this.weaponDamageBonus = Math.max(-0.50, Math.min(MAX_WEAPON_DMG_BONUS, this.weaponDamageBonus + bonus));
        recalculateWeaponDamage();
    }

    public void recalculateWeaponDamage() {
        double mult = Math.max(0.50, 1.0 + weaponDamageBonus);
        this.weaponDamage = Math.max(1.0, baseWeaponDamage * getWeaponLevelScale() * mult);
    }

    public void addCritMult(double delta) {
        this.critMult = Math.max(1.0, Math.min(MAX_CRIT_MULT, this.critMult + delta));
    }

    public void addExtraProjectiles(int delta) {
        this.extraProjectiles = Math.max(0, Math.min(MAX_EXTRA_PROJECTILES, this.extraProjectiles + delta));
    }

    public boolean isMaxWeaponLevel() {
        return weaponLevel >= MAX_WEAPON_LEVEL;
    }

    public Rarity getWeaponRarity() {
        if (weaponLevel <= 1) return Rarity.COMMON;
        if (weaponLevel <= 3) return Rarity.UNCOMMON;
        if (weaponLevel <= 5) return Rarity.RARE;
        if (weaponLevel <= 7) return Rarity.EPIC;
        return Rarity.LEGENDARY;
    }

    public String getWeaponFullName(WeaponType weapon) {
        Rarity wr = getWeaponRarity();
        String adj;
        if (wr == Rarity.COMMON) adj = (weapon == WeaponType.SWORD) ? "de Hierro" : "Básica";
        else if (wr == Rarity.UNCOMMON) adj = "Reforzada";
        else if (wr == Rarity.RARE) adj = "Rúnica";
        else if (wr == Rarity.EPIC) adj = "Mítica";
        else adj = "Legendaria";
        String base = (weapon == WeaponType.SWORD) ? "Espada" : "Ballesta";
        return base + " " + adj + " Nv." + weaponLevel;
    }

    public int getForgeCost() {
        return 55 + weaponForgeCount * 45;
    }

    public UpgradeSummary upgradeWeaponLevel(WeaponType weapon, int levels) {
        Rarity before = getWeaponRarity();
        boolean gainedPierce = false;
        boolean gainedProj = false;
        boolean gainedCrit = false;
        boolean gainedCritMult = false;
        boolean hitMax = false;

        for (int i = 0; i < levels; i++) {
            if (weaponLevel >= MAX_WEAPON_LEVEL) {
                hitMax = true;
                break;
            }
            weaponLevel++;
            if (weapon == WeaponType.SWORD) {
                swordRange = Math.min(200, swordRange + 6);
                attackInterval = Math.max(MIN_ATTACK_INTERVAL, attackInterval * 0.96);
                if (weaponLevel >= 3 && weaponLevel % 2 == 1) {
                    critChance = Math.min(0.85, critChance + 0.03);
                    gainedCrit = true;
                }
                if (weaponLevel == 5 || weaponLevel == 9) {
                    double prev = critMult;
                    addCritMult(0.15);
                    if (critMult > prev) gainedCritMult = true;
                }
            } else {
                boltSpeed = Math.min(860, boltSpeed + 28);
                attackInterval = Math.max(MIN_ATTACK_INTERVAL, attackInterval * 0.95);
                if (weaponLevel >= 3 && weaponLevel % 2 == 1 && boltPierce < 6) {
                    boltPierce++;
                    gainedPierce = true;
                }
                if (weaponLevel == 4 || weaponLevel == 8 || weaponLevel == 12) {
                    int prev = extraProjectiles;
                    addExtraProjectiles(1);
                    if (extraProjectiles > prev) gainedProj = true;
                }
            }
        }

        recalculateWeaponDamage();

        StringBuilder sb = new StringBuilder();
        if (weapon == WeaponType.SWORD) {
            sb.append(String.format("Daño %.0f • Radio %.0f", weaponDamage, swordRange));
            if (gainedCrit) sb.append(" • +3% crit");
            if (gainedCritMult) sb.append(" • +0.15x crit");
        } else {
            sb.append(String.format("Daño %.0f • Vel. %.0f", weaponDamage, boltSpeed));
            if (gainedPierce) sb.append(" • +1 perf.");
            if (gainedProj) sb.append(" • +1 proy.");
        }
        if (hitMax || isMaxWeaponLevel()) sb.append(" • MÁX");

        return new UpgradeSummary(before, getWeaponRarity(), sb.toString());
    }
}