package cryptclimber.model;

public final class WorldItems {

    public static class Spike {
        public int x, y, w, h;
        public Spike(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    public static class Chest {
        public double x, y;
        public boolean opened = false;
        public Chest(double x, double y) {
            this.x = x;
            this.y = y;
        }
    }

    public static class Coin {
        public double x, y, vx, vy;
        public Coin(double x, double y, double vx, double vy) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
        }
    }

    public static class Potion {
        public double x, y, vx, vy;
        public Potion(double x, double y, double vx, double vy) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
        }
    }

    private WorldItems() {}
}