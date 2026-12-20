package cryptclimber.model;

public class Enemy {
    public double x, y, vx, vy, hp, maxHp, speed;
    public int type, w, h; // 0=Slime, 1=Esqueleto, 2=Murciélago, 3=Jefe, 4=Mago Oscuro
    public boolean onGround = false, facingRight = false;
    public double aiTimer = 0.8, flashTimer = 0, dashHitCd = 0, burnTimer = 0, burnTick = 0;
    public double phase = Math.random() * 6.28;

    public Enemy(double x, double y, int type, int w, int h, double hp, double speed) {
        this.x = x;
        this.y = y;
        this.type = type;
        this.w = w;
        this.h = h;
        this.hp = hp;
        this.maxHp = hp;
        this.speed = speed;
    }
}