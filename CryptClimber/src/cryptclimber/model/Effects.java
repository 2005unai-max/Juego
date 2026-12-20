package cryptclimber.model;

import java.awt.Color;

public final class Effects {

    public static class Particle {
        public double x, y, vx, vy, life;
        public Color color;
        public Particle(double x, double y, double vx, double vy, Color color, double life) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.color = color;
            this.life = life;
        }
    }

    public static class AmbientParticle {
        public double x, y, speed;
        public int size;
        public AmbientParticle(double x, double y, int size, double speed) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.speed = speed;
        }
    }

    public static class Afterimage {
        public double x, y, life;
        public boolean facingRight;
        public Afterimage(double x, double y, boolean facingRight, double life) {
            this.x = x;
            this.y = y;
            this.facingRight = facingRight;
            this.life = life;
        }
    }

    public static class FloatingText {
        public double x, y, life;
        public String text;
        public Color color;
        public FloatingText(double x, double y, String text, Color color, double life) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.color = color;
            this.life = life;
        }
    }

    private Effects() {}
}