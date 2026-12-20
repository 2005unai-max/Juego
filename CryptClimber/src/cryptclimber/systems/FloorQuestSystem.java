package cryptclimber.systems;

import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Player;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class FloorQuestSystem {

    public enum QuestType {
        NO_HIT,
        SPEED_CLEAR,
        COMBO_GOAL,
        OPEN_CHEST,
        FORGE_ONCE,
        KILL_CRITS,
        BOSS_SPEED
    }

    public enum Status {
        NONE,
        ACTIVE,
        COMPLETED,
        FAILED
    }

    public static class Quest {
        public final QuestType type;
        public final String title;
        public final String objective;
        public final int target;
        public final double timeLimit;
        public final int goldReward;
        public final int healReward;
        public final Color accent;

        public int progress = 0;
        public double elapsed = 0;
        public Status status = Status.ACTIVE;

        public Quest(QuestType type, String title, String objective, int target,
                     double timeLimit, int goldReward, int healReward, Color accent) {
            this.type = type;
            this.title = title;
            this.objective = objective;
            this.target = target;
            this.timeLimit = timeLimit;
            this.goldReward = goldReward;
            this.healReward = healReward;
            this.accent = accent;
        }
    }

    private Quest current = null;
    private QuestType lastType = null;

    public void reset() {
        current = null;
        lastType = null;
    }

    public Quest generateForFloor(int floorNum, boolean isBossFloor, int totalChests, Random rand) {
        if (isBossFloor) {
            double limit = Math.max(22.0, 38.0 - Math.min(12, floorNum));
            int gold = 75 + floorNum * 10;
            current = new Quest(
                QuestType.BOSS_SPEED,
                "EJECUTOR",
                String.format("Vence al jefe en <%.0fs", limit),
                1, limit, gold, 25,
                new Color(255, 100, 130)
            );
            lastType = QuestType.BOSS_SPEED;
            return current;
        }

        List<QuestType> pool = new ArrayList<>();
        pool.add(QuestType.NO_HIT);
        pool.add(QuestType.SPEED_CLEAR);
        pool.add(QuestType.COMBO_GOAL);
        pool.add(QuestType.KILL_CRITS);
        if (totalChests > 0) pool.add(QuestType.OPEN_CHEST);
        if (floorNum >= 2) pool.add(QuestType.FORGE_ONCE);

        QuestType chosen = pool.get(rand.nextInt(pool.size()));
        if (pool.size() > 1) {
            for (int i = 0; i < 5 && chosen == lastType; i++) {
                chosen = pool.get(rand.nextInt(pool.size()));
            }
        }
        lastType = chosen;

        int bonus = (floorNum - 1) * 5;
        switch (chosen) {
            case NO_HIT:
                current = new Quest(
                    QuestType.NO_HIT,
                    "INTOCABLE",
                    "Supera el piso sin daño",
                    1, 0, 40 + bonus, 15,
                    new Color(90, 255, 175)
                );
                break;
            case SPEED_CLEAR: {
                double limit = Math.max(16.0, 26.0 - Math.min(8, floorNum / 2.0));
                current = new Quest(
                    QuestType.SPEED_CLEAR,
                    "RELÁMPAGO",
                    String.format("Limpia el piso en <%.0fs", limit),
                    1, limit, 35 + bonus, 0,
                    new Color(74, 215, 255)
                );
                break;
            }
            case COMBO_GOAL: {
                int target = Math.min(9, 4 + floorNum / 3);
                current = new Quest(
                    QuestType.COMBO_GOAL,
                    "FRENESÍ",
                    "Consigue un combo x" + target,
                    target, 0, 35 + bonus, 0,
                    new Color(255, 185, 55)
                );
                break;
            }
            case OPEN_CHEST: {
                int target = Math.max(1, totalChests);
                current = new Quest(
                    QuestType.OPEN_CHEST,
                    "CAZATESOROS",
                    target == 1 ? "Abre el cofre del piso" : "Abre " + target + " cofres",
                    target, 0, 30 + bonus, 0,
                    new Color(255, 214, 64)
                );
                break;
            }
            case FORGE_ONCE:
                current = new Quest(
                    QuestType.FORGE_ONCE,
                    "FORJADOR",
                    "Mejora tu arma 1 vez",
                    1, 0, 25 + bonus, 10,
                    new Color(255, 145, 50)
                );
                break;
            default: {
                int target = Math.min(6, 2 + floorNum / 3);
                current = new Quest(
                    QuestType.KILL_CRITS,
                    "PRECISIÓN LETAL",
                    "Haz " + target + " golpes críticos",
                    target, 0, 35 + bonus, 0,
                    new Color(196, 115, 255)
                );
                break;
            }
        }
        return current;
    }

    public void update(double dt) {
        if (current == null || current.status != Status.ACTIVE) return;
        if (current.timeLimit > 0) {
            current.elapsed += dt;
            if (current.elapsed >= current.timeLimit) {
                current.elapsed = current.timeLimit;
                current.status = Status.FAILED;
            }
        }
    }

    public void onPlayerHurt() {
        if (current != null && current.status == Status.ACTIVE && current.type == QuestType.NO_HIT) {
            current.status = Status.FAILED;
        }
    }

    public boolean onComboChanged(int comboCount, Player player, List<FloatingText> texts) {
        if (current == null || current.status != Status.ACTIVE || current.type != QuestType.COMBO_GOAL) {
            return false;
        }
        if (comboCount > current.progress) {
            current.progress = Math.min(current.target, comboCount);
        }
        if (current.progress >= current.target) {
            return complete(player, texts);
        }
        return false;
    }

    public boolean onChestOpened(Player player, List<FloatingText> texts) {
        if (current == null || current.status != Status.ACTIVE || current.type != QuestType.OPEN_CHEST) {
            return false;
        }
        current.progress = Math.min(current.target, current.progress + 1);
        if (current.progress >= current.target) {
            return complete(player, texts);
        }
        return false;
    }

    public boolean onWeaponForged(Player player, List<FloatingText> texts) {
        if (current == null || current.status != Status.ACTIVE || current.type != QuestType.FORGE_ONCE) {
            return false;
        }
        current.progress = current.target;
        return complete(player, texts);
    }

    public boolean onCritLanded(Player player, List<FloatingText> texts) {
        if (current == null || current.status != Status.ACTIVE || current.type != QuestType.KILL_CRITS) {
            return false;
        }
        current.progress = Math.min(current.target, current.progress + 1);
        if (current.progress >= current.target) {
            return complete(player, texts);
        }
        return false;
    }

    public boolean onFloorCleared(Player player, List<FloatingText> texts) {
        if (current == null || current.status != Status.ACTIVE) return false;
        if (current.type == QuestType.NO_HIT
                || current.type == QuestType.SPEED_CLEAR
                || current.type == QuestType.BOSS_SPEED) {
            current.progress = current.target;
            return complete(player, texts);
        }
        return false;
    }

    private boolean complete(Player player, List<FloatingText> texts) {
        if (current == null || current.status != Status.ACTIVE) return false;
        current.status = Status.COMPLETED;
        if (player != null) {
            player.runGold += current.goldReward;
            if (current.healReward > 0) {
                player.hp = Math.min(player.maxHp, player.hp + current.healReward);
            }
            if (texts != null) {
                String reward = "+" + current.goldReward + "G"
                    + (current.healReward > 0 ? (" +" + current.healReward + "HP") : "");
                texts.add(new FloatingText(
                    player.px - 28, player.py - 28,
                    "¡RETO " + current.title + "! " + reward,
                    new Color(90, 255, 160), 1.65
                ));
            }
        }
        return true;
    }

    public void drawHudCard(Graphics2D g, int x, int y) {
        if (current == null || current.status == Status.NONE) return;

        int w = 228;
        int h = 54;
        Color border;
        Color bg;
        if (current.status == Status.COMPLETED) {
            border = new Color(82, 232, 122);
            bg = new Color(18, 42, 28, 220);
        } else if (current.status == Status.FAILED) {
            border = new Color(210, 75, 92);
            bg = new Color(40, 18, 24, 210);
        } else {
            border = current.accent;
            bg = new Color(18, 16, 30, 215);
        }

        g.setColor(bg);
        g.fillRoundRect(x, y, w, h, 9, 9);
        g.setColor(border);
        g.setStroke(new BasicStroke(1.6f));
        g.drawRoundRect(x, y, w, h, 9, 9);
        g.setStroke(new BasicStroke(1f));

        // Título y recompensa
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(border);
        g.drawString("RETO: " + current.title, x + 9, y + 16);

        String rewardTxt = "+" + current.goldReward + "G";
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(255, 214, 64));
        g.drawString(rewardTxt, x + w - fm.stringWidth(rewardTxt) - 9, y + 16);

        // Objetivo / estado
        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(Color.WHITE);
        String line;
        if (current.status == Status.COMPLETED) {
            line = "¡Completado!";
        } else if (current.status == Status.FAILED) {
            line = "Fallido en este piso";
        } else if (current.timeLimit > 0) {
            double left = Math.max(0, current.timeLimit - current.elapsed);
            line = String.format("%s (%.1fs)", current.type == QuestType.BOSS_SPEED ? "Tiempo" : "Quedan", left);
        } else if (current.target > 1) {
            line = current.objective + " (" + current.progress + "/" + current.target + ")";
        } else {
            line = current.objective;
        }
        g.drawString(line, x + 9, y + 34);

        // Barra inferior de progreso / tiempo
        int bx = x + 9, by = y + h - 10, bw = w - 18, bh = 4;
        g.setColor(new Color(38, 36, 56));
        g.fillRect(bx, by, bw, bh);

        double ratio;
        if (current.status == Status.COMPLETED) {
            ratio = 1.0;
        } else if (current.status == Status.FAILED) {
            ratio = 0.0;
        } else if (current.timeLimit > 0) {
            ratio = Math.max(0.0, Math.min(1.0, (current.timeLimit - current.elapsed) / current.timeLimit));
        } else if (current.type == QuestType.NO_HIT) {
            ratio = 1.0;
        } else {
            ratio = Math.max(0.0, Math.min(1.0, current.progress / (double) Math.max(1, current.target)));
        }

        g.setColor(border);
        g.fillRect(bx, by, (int) (bw * ratio), bh);
    }

    public Quest getCurrent() {
        return current;
    }

    public boolean isCompleted() {
        return current != null && current.status == Status.COMPLETED;
    }

    public boolean isFailed() {
        return current != null && current.status == Status.FAILED;
    }
}