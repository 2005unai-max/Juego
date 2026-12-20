package cryptclimber.systems;

import cryptclimber.config.GameConfig.WeaponType;
import cryptclimber.core.SaveData;
import cryptclimber.model.Player;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

public class RunHistoryManager {

    private static final String HISTORY_FILE = "crypt_climber_history.txt";
    private static final int MAX_ENTRIES = 20;

    public static class RunRecord {
        public final String date;
        public final int floor;
        public final int kills;
        public final int goldEarned;
        public final int goldBanked;
        public final int bestCombo;
        public final String weaponId;
        public final int weaponLevel;
        public final int relicCount;
        public final int bossKills;
        public final double damageDealt;
        public final double damageTaken;
        public final double durationSec;

        public RunRecord(String date, int floor, int kills, int goldEarned, int goldBanked,
                         int bestCombo, String weaponId, int weaponLevel, int relicCount,
                         int bossKills, double damageDealt, double damageTaken, double durationSec) {
            this.date = date;
            this.floor = floor;
            this.kills = kills;
            this.goldEarned = goldEarned;
            this.goldBanked = goldBanked;
            this.bestCombo = bestCombo;
            this.weaponId = weaponId;
            this.weaponLevel = weaponLevel;
            this.relicCount = relicCount;
            this.bossKills = bossKills;
            this.damageDealt = damageDealt;
            this.damageTaken = damageTaken;
            this.durationSec = durationSec;
        }

        public String getWeaponLabel() {
            return "RANGED".equals(weaponId) ? "Ballesta" : "Espada";
        }

        String serialize() {
            return String.format(Locale.US,
                "%s|%d|%d|%d|%d|%d|%s|%d|%d|%d|%.1f|%.1f|%.1f",
                date, floor, kills, goldEarned, goldBanked, bestCombo,
                weaponId, weaponLevel, relicCount, bossKills,
                damageDealt, damageTaken, durationSec
            );
        }

        static RunRecord deserialize(String raw) {
            if (raw == null || raw.trim().isEmpty()) return null;
            String[] parts = raw.split("\\|");
            if (parts.length < 13) return null;
            try {
                return new RunRecord(
                    parts[0],
                    Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2]),
                    Integer.parseInt(parts[3]),
                    Integer.parseInt(parts[4]),
                    Integer.parseInt(parts[5]),
                    parts[6],
                    Integer.parseInt(parts[7]),
                    Integer.parseInt(parts[8]),
                    Integer.parseInt(parts[9]),
                    Double.parseDouble(parts[10]),
                    Double.parseDouble(parts[11]),
                    Double.parseDouble(parts[12])
                );
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    private final List<RunRecord> runs = new ArrayList<>();

    // Acumulados históricos
    private int totalRuns = 0;
    private int cumulativeFloors = 0;
    private double totalPlaySeconds = 0;
    private double totalDamageDealt = 0;
    private double totalDamageTaken = 0;
    private int bestGoldRun = 0;
    private int bestKillsRun = 0;
    private int swordRuns = 0;
    private int rangedRuns = 0;
    private int highestFloorSeen = 0;

    // Estado de la partida en curso
    private boolean runActive = false;
    private WeaponType curWeapon = WeaponType.SWORD;
    private int curGoldEarned = 0;
    private int curBossKills = 0;
    private double curDamageDealt = 0;
    private double curDamageTaken = 0;
    private double curDurationSec = 0;

    public void load() {
        File f = new File(HISTORY_FILE);
        if (!f.exists()) return;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            totalRuns = Math.max(0, parseIntSafe(p.getProperty("totalRuns"), 0));
            cumulativeFloors = Math.max(0, parseIntSafe(p.getProperty("cumulativeFloors"), 0));
            totalPlaySeconds = Math.max(0.0, parseDoubleSafe(p.getProperty("totalPlaySeconds"), 0.0));
            totalDamageDealt = Math.max(0.0, parseDoubleSafe(p.getProperty("totalDamageDealt"), 0.0));
            totalDamageTaken = Math.max(0.0, parseDoubleSafe(p.getProperty("totalDamageTaken"), 0.0));
            bestGoldRun = Math.max(0, parseIntSafe(p.getProperty("bestGoldRun"), 0));
            bestKillsRun = Math.max(0, parseIntSafe(p.getProperty("bestKillsRun"), 0));
            swordRuns = Math.max(0, parseIntSafe(p.getProperty("swordRuns"), 0));
            rangedRuns = Math.max(0, parseIntSafe(p.getProperty("rangedRuns"), 0));
            highestFloorSeen = Math.max(0, parseIntSafe(p.getProperty("highestFloorSeen"), 0));

            runs.clear();
            int count = Math.min(MAX_ENTRIES, Math.max(0, parseIntSafe(p.getProperty("runCount"), 0)));
            for (int i = 0; i < count; i++) {
                RunRecord rec = RunRecord.deserialize(p.getProperty("run_" + i));
                if (rec != null) runs.add(rec);
            }
        } catch (IOException ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("totalRuns", String.valueOf(totalRuns));
        p.setProperty("cumulativeFloors", String.valueOf(cumulativeFloors));
        p.setProperty("totalPlaySeconds", String.format(Locale.US, "%.1f", totalPlaySeconds));
        p.setProperty("totalDamageDealt", String.format(Locale.US, "%.1f", totalDamageDealt));
        p.setProperty("totalDamageTaken", String.format(Locale.US, "%.1f", totalDamageTaken));
        p.setProperty("bestGoldRun", String.valueOf(bestGoldRun));
        p.setProperty("bestKillsRun", String.valueOf(bestKillsRun));
        p.setProperty("swordRuns", String.valueOf(swordRuns));
        p.setProperty("rangedRuns", String.valueOf(rangedRuns));
        p.setProperty("highestFloorSeen", String.valueOf(highestFloorSeen));
        p.setProperty("runCount", String.valueOf(runs.size()));
        for (int i = 0; i < runs.size(); i++) {
            p.setProperty("run_" + i, runs.get(i).serialize());
        }
        try (FileOutputStream out = new FileOutputStream(HISTORY_FILE)) {
            p.store(out, "Crypt Climber Run History");
        } catch (IOException ignored) {
        }
    }

    public void beginRun(WeaponType weapon) {
        runActive = true;
        curWeapon = (weapon != null) ? weapon : WeaponType.SWORD;
        curGoldEarned = 0;
        curBossKills = 0;
        curDamageDealt = 0;
        curDamageTaken = 0;
        curDurationSec = 0;
    }

    public void updateRun(double dt) {
        if (runActive && dt > 0) {
            curDurationSec += dt;
        }
    }

    public void recordGoldEarned(int amount) {
        if (runActive && amount > 0) {
            curGoldEarned += amount;
        }
    }

    public void recordDamageDealt(double amount) {
        if (runActive && amount > 0) {
            curDamageDealt += amount;
        }
    }

    public void recordDamageTaken(double amount) {
        if (runActive && amount > 0) {
            curDamageTaken += amount;
        }
    }

    public void recordBossKill() {
        if (runActive) {
            curBossKills++;
        }
    }

    public RunRecord finishRun(int floorReached, int bankedGold, Player player, SaveData save) {
        if (!runActive) return null;
        runActive = false;

        WeaponType usedWeapon = (curWeapon != null)
            ? curWeapon
            : (save != null && save.selectedWeapon != null ? save.selectedWeapon : WeaponType.SWORD);
        int safeFloor = Math.max(1, floorReached);
        int kills = (player != null) ? Math.max(0, player.kills) : 0;
        int bestCombo = (player != null) ? Math.max(0, player.runBestCombo) : 0;
        int weaponLevel = (player != null) ? Math.max(1, player.weaponLevel) : 1;
        int relicCount = (player != null && player.activeRelics != null) ? player.activeRelics.size() : 0;
        int safeBanked = Math.max(0, bankedGold);
        int safeEarned = Math.max(curGoldEarned, safeBanked);
        String date = new SimpleDateFormat("dd/MM/yy HH:mm", Locale.US).format(new Date());

        RunRecord record = new RunRecord(
            date, safeFloor, kills, safeEarned, safeBanked, bestCombo,
            usedWeapon.name(), weaponLevel, relicCount, curBossKills,
            curDamageDealt, curDamageTaken, curDurationSec
        );

        totalRuns++;
        cumulativeFloors += safeFloor;
        totalPlaySeconds += curDurationSec;
        totalDamageDealt += curDamageDealt;
        totalDamageTaken += curDamageTaken;
        if (safeEarned > bestGoldRun) bestGoldRun = safeEarned;
        if (kills > bestKillsRun) bestKillsRun = kills;
        if (safeFloor > highestFloorSeen) highestFloorSeen = safeFloor;
        if (usedWeapon == WeaponType.RANGED) rangedRuns++;
        else swordRuns++;

        runs.add(0, record);
        while (runs.size() > MAX_ENTRIES) {
            runs.remove(runs.size() - 1);
        }

        save();
        return record;
    }

    public void cancelRun() {
        runActive = false;
    }

    public boolean isRunActive() {
        return runActive;
    }

    public List<RunRecord> getRecentRuns() {
        return Collections.unmodifiableList(runs);
    }

    public RunRecord getBestRunByFloor() {
        RunRecord best = null;
        for (RunRecord r : runs) {
            if (best == null
                    || r.floor > best.floor
                    || (r.floor == best.floor && r.kills > best.kills)) {
                best = r;
            }
        }
        return best;
    }

    public int getTotalRuns() { return totalRuns; }
    public double getTotalPlaySeconds() { return totalPlaySeconds; }
    public double getTotalDamageDealt() { return totalDamageDealt; }
    public double getTotalDamageTaken() { return totalDamageTaken; }
    public int getBestGoldRun() { return bestGoldRun; }
    public int getBestKillsRun() { return bestKillsRun; }
    public int getHighestFloorSeen() { return highestFloorSeen; }
    public int getSwordRuns() { return swordRuns; }
    public int getRangedRuns() { return rangedRuns; }
    public double getCurrentDurationSec() { return curDurationSec; }
    public int getCurrentGoldEarned() { return curGoldEarned; }
    public double getCurrentDamageDealt() { return curDamageDealt; }

    public double getAverageFloor() {
        return (totalRuns == 0) ? 0.0 : (cumulativeFloors / (double) totalRuns);
    }

    public String getFavoriteWeaponLabel() {
        if (swordRuns == 0 && rangedRuns == 0) return "Sin datos";
        if (swordRuns == rangedRuns) return "Equilibrado";
        return (swordRuns > rangedRuns) ? "Espada 360°" : "Ballesta Arcana";
    }

    public static String formatDuration(double seconds) {
        int total = Math.max(0, (int) Math.floor(seconds));
        int hrs = total / 3600;
        int mins = (total % 3600) / 60;
        int secs = total % 60;
        if (hrs > 0) {
            return String.format(Locale.US, "%dh %02dm %02ds", hrs, mins, secs);
        }
        return String.format(Locale.US, "%02d:%02d", mins, secs);
    }

    public static String toCompactSummary(RunRecord r) {
        if (r == null) return "";
        return String.format(Locale.US,
            "Piso %d · %d bajas · %dG · %s Nv.%d · %s",
            r.floor, r.kills, r.goldEarned, r.getWeaponLabel(), r.weaponLevel, formatDuration(r.durationSec)
        );
    }

    private int parseIntSafe(String val, int fallback) {
        if (val == null) return fallback;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private double parseDoubleSafe(String val, double fallback) {
        if (val == null) return fallback;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}