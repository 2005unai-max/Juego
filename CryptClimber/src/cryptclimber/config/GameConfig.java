package cryptclimber.config;

import java.awt.Color;

public final class GameConfig {

    public static final int TILE = 40;
    public static final int COLS = 25;
    public static final int ROWS = 16;
    public static final int WIDTH = COLS * TILE;   // 1000
    public static final int HEIGHT = ROWS * TILE;  // 640
    public static final int MAX_UPG_LVL = 10;
    public static final double MIN_ATTACK_INTERVAL = 0.32;
    public static final int MAX_WEAPON_LEVEL = 12;
    public static final double MAX_WEAPON_DMG_BONUS = 2.00;
    public static final double MAX_CRIT_MULT = 2.60;
    public static final int MAX_EXTRA_PROJECTILES = 4;
    public static final int SHRINE_HEAL_COST = 45;
    public static final int SHRINE_HEAL_AMOUNT = 35;
    public static final String SAVE_FILE = "crypt_climber_save.txt";

    public enum State { MENU, CHARACTER, PLAYING, PAUSED, SHRINE, GAME_OVER }
    public enum WeaponType { SWORD, RANGED }

    public enum Rarity {
        COMMON("COMÚN", new Color(185, 198, 214), new Color(34, 36, 52), 1.0, 52, 1, "C"),
        UNCOMMON("POCO COMÚN", new Color(82, 232, 122), new Color(22, 46, 34), 1.35, 28, 2, "P"),
        RARE("RARA", new Color(74, 174, 255), new Color(20, 36, 62), 1.8, 13, 3, "R"),
        EPIC("ÉPICA", new Color(196, 102, 255), new Color(44, 22, 62), 2.4, 5, 4, "É"),
        LEGENDARY("LEGENDARIA", new Color(255, 214, 64), new Color(60, 44, 16), 3.2, 2, 5, "L");

        public final String label;
        public final Color color;
        public final Color bg;
        public final double mult;
        public final int baseWeight;
        public final int stars;
        public final String tag;

        Rarity(String label, Color color, Color bg, double mult, int baseWeight, int stars, String tag) {
            this.label = label;
            this.color = color;
            this.bg = bg;
            this.mult = mult;
            this.baseWeight = baseWeight;
            this.stars = stars;
            this.tag = tag;
        }
    }

    public static final String[] BIOME_NAMES = {
        "CRIPTA ANTIGUA",
        "CATACUMBAS DE LAVA",
        "ABISMO GLACIAL",
        "SANCTUM ASTRAL"
    };

    public static final Color[] BIOME_BG = {
        new Color(18, 16, 28),
        new Color(30, 14, 16),
        new Color(12, 22, 36),
        new Color(22, 16, 38)
    };

    public static final Color[] BIOME_PILLAR = {
        new Color(26, 22, 42),
        new Color(44, 20, 22),
        new Color(20, 34, 52),
        new Color(36, 26, 58)
    };

    public static final Color[] BIOME_TINT = {
        new Color(80, 60, 120, 22),
        new Color(220, 65, 30, 42),
        new Color(65, 190, 255, 36),
        new Color(210, 170, 65, 28)
    };

    public static final Color[] BIOME_DUST = {
        new Color(165, 155, 200, 120),
        new Color(255, 135, 50, 170),
        new Color(200, 240, 255, 170),
        new Color(255, 225, 120, 160)
    };

    public static int getBiomeIndex(int floor) {
        return ((Math.max(1, floor) - 1) / 3) % BIOME_NAMES.length;
    }

    private GameConfig() {}
}