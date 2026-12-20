package cryptclimber.world;

import static cryptclimber.config.GameConfig.*;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Enemy;
import cryptclimber.model.WorldItems.Chest;
import cryptclimber.model.WorldItems.Spike;
import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class LevelManager {

    private static final Color[] BOSS_ANNOUNCE_COLORS = {
        new Color(235, 68, 96),
        new Color(255, 108, 36),
        new Color(92, 218, 255),
        new Color(198, 108, 255)
    };

    // 0 = vacío, 1 = piedra sólida, 2 = plataforma atravesable
    public final int[][] map = new int[ROWS][COLS];
    public final List<Point> torches = new ArrayList<>();
    public final List<Spike> spikes = new ArrayList<>();
    public final Rectangle portal = new Rectangle(WIDTH - TILE * 3, HEIGHT - TILE * 3 - 8, 52, 88);
    public boolean portalOpen = false;

    public boolean generateFloor(int floorNum, Random rand, List<Enemy> enemies,
                                 List<Chest> chests, List<FloatingText> texts) {
        int safeFloor = Math.max(1, floorNum);
        enemies.clear();
        chests.clear();
        torches.clear();
        spikes.clear();
        portalOpen = false;

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (r == 0 || r == ROWS - 1 || c == 0 || c == COLS - 1) map[r][c] = 1;
                else map[r][c] = 0;
            }
        }

        boolean isBossFloor = (safeFloor % 3 == 0);
        int layout = isBossFloor ? 0 : rand.nextInt(3);

        int chestCol;
        int chestRow;
        if (layout == 0) {
            placePlatform(12, 4, 8);
            placePlatform(12, 16, 20);
            placePlatform(9, 9, 15);
            placePlatform(6, 4, 8);
            placePlatform(6, 16, 20);
            chestCol = 12;
            chestRow = 9;
        } else if (layout == 1) {
            placePlatform(12, 3, 7);
            placePlatform(10, 10, 14);
            placePlatform(12, 17, 21);
            placePlatform(7, 5, 10);
            placePlatform(7, 14, 19);
            placeSolidBlock(13, 12);
            placeSolidBlock(14, 12);
            chestCol = 12;
            chestRow = 10;
        } else {
            placePlatform(12, 5, 10);
            placePlatform(10, 13, 18);
            placePlatform(8, 5, 11);
            placePlatform(6, 14, 20);
            placePlatform(12, 18, 22);
            chestCol = 16;
            chestRow = 10;
        }

        if (!isBossFloor && safeFloor >= 2) {
            int spikeCount = Math.min(4, 1 + safeFloor / 2);
            Set<Integer> usedCols = new HashSet<>();
            for (int i = 0; i < spikeCount * 4 && spikes.size() < spikeCount; i++) {
                int col = 7 + rand.nextInt(11);
                if (usedCols.contains(col) || map[ROWS - 2][col] != 0) continue;
                usedCols.add(col);
                spikes.add(new Spike(col * TILE, (ROWS - 1) * TILE - 20, TILE, 20));
            }
        }

        torches.add(new Point(3 * TILE, 10 * TILE));
        torches.add(new Point(12 * TILE, 5 * TILE));
        torches.add(new Point(21 * TILE, 10 * TILE));

        chests.add(new Chest(chestCol * TILE - 18, chestRow * TILE - 30));

        double scale = 1.0 + (safeFloor - 1) * 0.22;
        double hpScale = scale * (1.0 + Math.max(0, safeFloor - 4) * 0.04);

        if (isBossFloor) {
            int biomeIdx = getBiomeIndex(safeFloor);
            Color announceCol = BOSS_ANNOUNCE_COLORS[biomeIdx % BOSS_ANNOUNCE_COLORS.length];
            enemies.add(new Enemy(WIDTH - TILE * 5, HEIGHT - TILE * 3, 3, 56, 56, 230 * scale, 115));
            texts.add(new FloatingText(WIDTH / 2.0 - 155, 155,
                "¡JEFE DE " + BIOME_NAMES[biomeIdx] + " (P" + safeFloor + ")!", announceCol, 2.3));
        } else {
            int count = 4 + Math.min(8, safeFloor);
            for (int i = 0; i < count; i++) {
                int roll = (safeFloor >= 2) ? rand.nextInt(4) : rand.nextInt(3);
                int col = 7 + rand.nextInt(15);
                int row = (roll == 2) ? (3 + rand.nextInt(6)) : (4 + rand.nextInt(8));
                for (int tries = 0; tries < 10 && isSolidCell(col, row); tries++) {
                    col = 7 + rand.nextInt(15);
                    row = (roll == 2) ? (3 + rand.nextInt(6)) : (4 + rand.nextInt(8));
                }
                double ex = col * TILE;
                double ey = row * TILE;
                if (roll == 0)      enemies.add(new Enemy(ex, ey, 0, 34, 30, 44 * hpScale, 78));
                else if (roll == 1) enemies.add(new Enemy(ex, ey, 1, 30, 38, 58 * hpScale, 105));
                else if (roll == 2) enemies.add(new Enemy(ex, ey, 2, 32, 26, 36 * hpScale, 125));
                else                enemies.add(new Enemy(ex, ey, 4, 32, 38, 48 * hpScale, 82));
            }
        }
        return isBossFloor;
    }

    private void placePlatform(int row, int colStart, int colEnd) {
        if (row < 0 || row >= ROWS) return;
        int start = Math.max(0, colStart);
        int end = Math.min(COLS - 1, colEnd);
        for (int c = start; c <= end; c++) map[row][c] = 2;
    }

    private void placeSolidBlock(int row, int col) {
        if (row >= 0 && row < ROWS && col >= 0 && col < COLS) {
            map[row][col] = 1;
        }
    }

    public boolean isSolidCell(int c, int r) {
        if (r < 0 || r >= ROWS || c < 0 || c >= COLS) return true;
        return map[r][c] == 1;
    }

    public boolean isPlatformCell(int c, int r) {
        if (r < 0 || r >= ROWS || c < 0 || c >= COLS) return false;
        return map[r][c] == 2;
    }

    public boolean isSolidTile(double x, double y) {
        return isSolidCell((int) Math.floor(x / TILE), (int) Math.floor(y / TILE));
    }

    public boolean isSolidOrPlatform(double x, double y) {
        int c = (int) Math.floor(x / TILE);
        int r = (int) Math.floor(y / TILE);
        return isSolidCell(c, r) || isPlatformCell(c, r);
    }
}