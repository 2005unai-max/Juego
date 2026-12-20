package cryptclimber.ui;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import java.awt.Rectangle;

public class UILayout {

    // Menú Principal
    public final Rectangle menuMuteBtn   = new Rectangle(WIDTH - 148, 22, 128, 38);
    public final Rectangle menuSwordBtn  = new Rectangle(190, 294, 300, 88);
    public final Rectangle menuRangedBtn = new Rectangle(510, 294, 300, 88);
    public final Rectangle menuPlayBtn   = new Rectangle(230, 436, 250, 54);
    public final Rectangle menuCharBtn   = new Rectangle(520, 436, 250, 54);

    // Personaje y mejoras permanentes (7 filas)
    public final Rectangle charWeaponToggleBtn = new Rectangle(58, 198, 254, 30);
    public final Rectangle[] upgBuyBtns = new Rectangle[7];
    public final Rectangle charBackBtn = new Rectangle(40, 568, 290, 48);
    public final Rectangle charPlayBtn = new Rectangle(355, 568, 605, 48);

    // Chips HUD clicables durante partida
    public final Rectangle hudForgeClick = new Rectangle(612, HEIGHT - 34, 148, 28);
    public final Rectangle hudPauseClick = new Rectangle(768, HEIGHT - 34, 102, 28);
    public final Rectangle hudMuteClick  = new Rectangle(878, HEIGHT - 34, 110, 28);

    // Pausa
    public final Rectangle pauseResumeBtn  = new Rectangle(555, 215, 285, 50);
    public final Rectangle pauseMuteBtn    = new Rectangle(555, 280, 285, 50);
    public final Rectangle pauseRestartBtn = new Rectangle(555, 345, 285, 50);
    public final Rectangle pauseMenuBtn    = new Rectangle(555, 410, 285, 50);

    // Altar
    public final Rectangle[] cardRects = {
        new Rectangle(108, 194, 238, 266),
        new Rectangle(381, 194, 238, 266),
        new Rectangle(654, 194, 238, 266)
    };
    public final Rectangle healBtnRect  = new Rectangle(190, 504, 290, 52);
    public final Rectangle forgeBtnRect = new Rectangle(520, 504, 290, 52);

    // Game Over
    public final Rectangle overRetryBtn = new Rectangle(175, 456, 200, 54);
    public final Rectangle overCharBtn  = new Rectangle(400, 456, 200, 54);
    public final Rectangle overMenuBtn  = new Rectangle(625, 456, 200, 54);

    public UILayout() {
        for (int i = 0; i < 7; i++) {
            int rowY = 82 + i * 65;
            upgBuyBtns[i] = new Rectangle(775, rowY + 11, 170, 36);
        }
    }
}