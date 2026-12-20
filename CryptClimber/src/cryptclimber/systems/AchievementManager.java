package cryptclimber.systems;

import static cryptclimber.config.GameConfig.MAX_UPG_LVL;
import cryptclimber.config.GameConfig.Rarity;
import cryptclimber.core.SaveData;
import cryptclimber.model.Player;
import cryptclimber.model.Relic;
import java.awt.Color;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public class AchievementManager {

    private static final String ACH_FILE = "crypt_climber_achievements.txt";
    private static final double TOAST_DURATION = 3.2;

    public static class Achievement {
        public final String id;
        public final String title;
        public final String desc;
        public final int goldReward;
        public final Color color;

        public Achievement(String id, String title, String desc, int goldReward, Color color) {
            this.id = id;
            this.title = title;
            this.desc = desc;
            this.goldReward = goldReward;
            this.color = color;
        }
    }

    public static class Toast {
        public final Achievement achievement;
        public final double duration;

        public Toast(Achievement achievement, double duration) {
            this.achievement = achievement;
            this.duration = duration;
        }
    }

    private final List<Achievement> catalog = new ArrayList<>();
    private final Set<String> unlocked = new HashSet<>();
    private final Deque<Toast> toastQueue = new ArrayDeque<>();
    private Toast activeToast = null;
    private double toastTimer = 0;
    private int bossKills = 0;

    public AchievementManager() {
        registerAll();
    }

    private void registerAll() {
        catalog.add(new Achievement("first_blood", "Primera sangre", "Derrota a tu primer enemigo.", 25, new Color(230, 85, 95)));
        catalog.add(new Achievement("slayer_50", "Cazador de la cripta", "Acumula 50 bajas totales.", 60, new Color(235, 110, 85)));
        catalog.add(new Achievement("slayer_200", "Segador inmortal", "Acumula 200 bajas totales.", 150, new Color(255, 70, 95)));
        catalog.add(new Achievement("combo_5", "Racha imparable", "Alcanza un combo x5.", 40, new Color(255, 200, 65)));
        catalog.add(new Achievement("combo_12", "Tormenta de acero", "Alcanza un combo x12.", 100, new Color(255, 160, 45)));
        catalog.add(new Achievement("floor_3", "Sombra del Rey", "Alcanza el piso 3.", 50, new Color(115, 225, 255)));
        catalog.add(new Achievement("floor_6", "Descenso profundo", "Alcanza el piso 6.", 100, new Color(74, 174, 255)));
        catalog.add(new Achievement("floor_10", "Leyenda de la cripta", "Alcanza el piso 10.", 220, new Color(255, 214, 64)));
        catalog.add(new Achievement("boss_slayer", "Matarreyes", "Derrota al Rey Demonio.", 120, new Color(196, 102, 255)));
        catalog.add(new Achievement("forge_3", "Aprendiz de herrero", "Mejora tu arma a Nv.3 en partida.", 45, new Color(82, 232, 122)));
        catalog.add(new Achievement("forge_8", "Arma legendaria", "Evoluciona tu arma a Nv.8 en partida.", 180, new Color(255, 214, 64)));
        catalog.add(new Achievement("relic_legend", "Reliquia dorada", "Equipa una tarjeta Legendaria.", 100, new Color(255, 224, 90)));
        catalog.add(new Achievement("collector", "Coleccionista", "Reúne 5 reliquias en una partida.", 90, new Color(165, 130, 255)));
        catalog.add(new Achievement("rich_bank", "Tesoro real", "Acumula 500G en el banco.", 80, new Color(255, 210, 60)));
        catalog.add(new Achievement("max_stat", "Maestro absoluto", "Lleva una mejora permanente a Nv.10.", 160, new Color(90, 255, 170)));
    }

    public void load() {
        File f = new File(ACH_FILE);
        if (!f.exists()) return;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            bossKills = Math.max(0, parseIntSafe(p.getProperty("bossKills"), 0));
            String raw = p.getProperty("unlocked", "");
            unlocked.clear();
            if (!raw.trim().isEmpty()) {
                for (String id : raw.split(",")) {
                    String clean = id.trim();
                    if (!clean.isEmpty()) unlocked.add(clean);
                }
            }
        } catch (IOException ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("bossKills", String.valueOf(bossKills));
        StringBuilder sb = new StringBuilder();
        for (String id : unlocked) {
            if (sb.length() > 0) sb.append(",");
            sb.append(id);
        }
        p.setProperty("unlocked", sb.toString());
        try (FileOutputStream out = new FileOutputStream(ACH_FILE)) {
            p.store(out, "Crypt Climber Achievements");
        } catch (IOException ignored) {
        }
    }

    public void registerBossKill(int floor, Player player, SaveData save) {
        bossKills++;
        boolean unlockedAny = checkProgressInternal(floor, player, save);
        if (unlockedAny) save.save();
        save();
    }

    public void checkProgress(int floor, Player player, SaveData save) {
        if (checkProgressInternal(floor, player, save)) {
            save();
            save.save();
        }
    }

    private boolean checkProgressInternal(int floor, Player player, SaveData save) {
        boolean any = false;
        any |= evaluate("first_blood", save.totalKills >= 1, save);
        any |= evaluate("slayer_50", save.totalKills >= 50, save);
        any |= evaluate("slayer_200", save.totalKills >= 200, save);
        any |= evaluate("floor_3", floor >= 3 || save.maxFloor >= 3, save);
        any |= evaluate("floor_6", floor >= 6 || save.maxFloor >= 6, save);
        any |= evaluate("floor_10", floor >= 10 || save.maxFloor >= 10, save);
        any |= evaluate("boss_slayer", bossKills >= 1, save);
        any |= evaluate("rich_bank", save.bankGold >= 500, save);
        any |= evaluate("max_stat", hasMaxedPermanentUpgrade(save), save);

        if (player != null) {
            any |= evaluate("combo_5", player.runBestCombo >= 5 || save.bestCombo >= 5, save);
            any |= evaluate("combo_12", player.runBestCombo >= 12 || save.bestCombo >= 12, save);
            any |= evaluate("forge_3", player.weaponLevel >= 3, save);
            any |= evaluate("forge_8", player.weaponLevel >= 8, save);
            any |= evaluate("collector", player.activeRelics.size() >= 5, save);
            any |= evaluate("relic_legend", hasLegendaryRelic(player), save);
        }
        return any;
    }

    private boolean evaluate(String id, boolean condition, SaveData save) {
        if (!condition || unlocked.contains(id)) return false;
        Achievement a = findById(id);
        if (a == null) return false;
        unlocked.add(id);
        save.bankGold += a.goldReward;
        toastQueue.addLast(new Toast(a, TOAST_DURATION));
        return true;
    }

    private boolean hasMaxedPermanentUpgrade(SaveData save) {
        for (int i = 0; i < 7; i++) {
            if (save.getUpgradeLevel(i) >= MAX_UPG_LVL) return true;
        }
        return false;
    }

    private boolean hasLegendaryRelic(Player player) {
        for (Relic.Badge badge : player.activeRelics) {
            if (badge.rarity == Rarity.LEGENDARY) return true;
        }
        return false;
    }

    private Achievement findById(String id) {
        for (Achievement a : catalog) {
            if (a.id.equals(id)) return a;
        }
        return null;
    }

    public void update(double dt) {
        if (activeToast != null) {
            toastTimer -= dt;
            if (toastTimer <= 0) {
                activeToast = null;
                toastTimer = 0;
            }
        }
        if (activeToast == null && !toastQueue.isEmpty()) {
            activeToast = toastQueue.pollFirst();
            toastTimer = activeToast.duration;
        }
    }

    public Toast getActiveToast() {
        return activeToast;
    }

    public float getToastAlpha() {
        if (activeToast == null || toastTimer <= 0) return 0f;
        double elapsed = activeToast.duration - toastTimer;
        if (elapsed < 0.25) return (float) (elapsed / 0.25);
        if (toastTimer < 0.5) return (float) (toastTimer / 0.5);
        return 1f;
    }

    public List<Achievement> getAll() {
        return Collections.unmodifiableList(catalog);
    }

    public boolean isUnlocked(String id) {
        return unlocked.contains(id);
    }

    public int getUnlockedCount() {
        return unlocked.size();
    }

    public int getTotalCount() {
        return catalog.size();
    }

    public int getBossKills() {
        return bossKills;
    }

    private int parseIntSafe(String val, int fallback) {
        if (val == null) return fallback;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}