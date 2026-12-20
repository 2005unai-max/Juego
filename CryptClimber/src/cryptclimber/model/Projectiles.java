package cryptclimber.model;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

public final class Projectiles {

    public static class PlayerProjectile {
        public double x, y, vx, vy, damage, life = 3.5;
        public int radius, pierceLeft;
        public boolean burning;
        public Color color;
        public final Set<Enemy> hitEnemies = new HashSet<>();

        public PlayerProjectile(double x, double y, double vx, double vy, double damage,
                                int radius, int pierceLeft, boolean burning, Color color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.damage = damage;
            this.radius = radius;
            this.pierceLeft = pierceLeft;
            this.burning = burning;
            this.color = color;
        }
    }

    public static class EnemyOrb {
        public double x, y, vx, vy, damage, life = 3.5;
        public Color outerColor, innerColor;

        public EnemyOrb(double x, double y, double vx, double vy, double damage,
                        Color outerColor, Color innerColor) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.damage = damage;
            this.outerColor = outerColor;
            this.innerColor = innerColor;
        }
    }

    private Projectiles() {}
}