package cryptclimber.ui;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.core.Assets;
import cryptclimber.core.SaveData;
import cryptclimber.systems.HeroAppearanceSystem;
import cryptclimber.systems.HeroAppearanceSystem.ActionResult;
import cryptclimber.systems.HeroAppearanceSystem.ArmorStyle;
import cryptclimber.systems.HeroAppearanceSystem.ColorSwatch;
import cryptclimber.systems.HeroAppearanceSystem.UnlockType;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

public class AppearanceEditorOverlay {

    private final HeroAppearanceSystem appearance;
    private final SaveData save;

    private boolean open = false;
    private boolean previewFacingRight = true;
    private ArmorStyle previewArmor = ArmorStyle.EXPLORER_TUNIC;
    private final Point hoverPos = new Point(-1, -1);

    private String feedback = "";
    private Color feedbackColor = Color.WHITE;
    private double feedbackTimer = 0.0;

    // Caché de miniaturas de las 13 armaduras (se regenera solo al cambiar sexo o colores)
    private String lastCacheKey = "";
    private final BufferedImage[][] cardSpriteCache = new BufferedImage[ArmorStyle.values().length][2];

    // Geometría principal (calculada dinámicamente según WIDTH/HEIGHT)
    private int panelX, panelY, panelW, panelH;
    private Rectangle closeBtn;
    private Rectangle doneBtn;
    private Rectangle flipPreviewBtn;
    private Rectangle maleBtn;
    private Rectangle femaleBtn;
    private Rectangle randomBtn;
    private Rectangle resetBtn;
    private Rectangle actionCtaBtn;
    private Rectangle previewBoxRect;
    private Rectangle actionBoxRect;

    private final Rectangle[] armorCardRects = new Rectangle[ArmorStyle.values().length];
    private final Rectangle[] skinSwatchRects = new Rectangle[HeroAppearanceSystem.SKIN_PALETTE.length];
    private final Rectangle[] hairSwatchRects = new Rectangle[HeroAppearanceSystem.HAIR_PALETTE.length];
    private final Rectangle[] primarySwatchRects = new Rectangle[HeroAppearanceSystem.PRIMARY_PALETTE.length];
    private final Rectangle[] accentSwatchRects = new Rectangle[HeroAppearanceSystem.ACCENT_PALETTE.length];
    private final Rectangle[] colorRowRects = new Rectangle[4];

    public AppearanceEditorOverlay(HeroAppearanceSystem appearance, SaveData save) {
        this.appearance = appearance;
        this.save = save;
        this.previewArmor = appearance.getSelectedArmor();
        initLayout();
    }

    private void initLayout() {
        panelW = 940;
        panelH = 588;
        panelX = (WIDTH - panelW) / 2;
        panelY = (HEIGHT - panelH) / 2;

        int headerH = 54;
        int bodyY = panelY + headerH + 8;
        int bodyH = 470;
        int footerY = bodyY + bodyH + 8;

        closeBtn = new Rectangle(panelX + panelW - 118, panelY + 13, 100, 28);
        doneBtn  = new Rectangle(panelX + panelW - 150, footerY + 4, 132, 32);

        // Columna izquierda: vista previa, sexo, paletas de color y utilidades
        int leftX = panelX + 18;
        int leftW = 316;
        previewBoxRect = new Rectangle(leftX, bodyY, leftW, 176);
        flipPreviewBtn = new Rectangle(leftX + leftW - 36, bodyY + 8, 28, 24);

        int genderY = bodyY + 184;
        maleBtn   = new Rectangle(leftX, genderY, 154, 32);
        femaleBtn = new Rectangle(leftX + 162, genderY, 154, 32);

        int colorStartY = genderY + 40;
        int colorRowH = 46;
        int colorGap = 6;
        for (int r = 0; r < 4; r++) {
            colorRowRects[r] = new Rectangle(leftX, colorStartY + r * (colorRowH + colorGap), leftW, colorRowH);
        }
        initSwatchRow(skinSwatchRects, colorRowRects[0], 28, 8);
        initSwatchRow(hairSwatchRects, colorRowRects[1], 28, 6);
        initSwatchRow(primarySwatchRects, colorRowRects[2], 24, 4);
        initSwatchRow(accentSwatchRects, colorRowRects[3], 24, 4);

        int leftBtnsY = colorStartY + 4 * colorRowH + 3 * colorGap + 10;
        randomBtn = new Rectangle(leftX, leftBtnsY, 154, 32);
        resetBtn  = new Rectangle(leftX + 162, leftBtnsY, 154, 32);

        // Columna derecha: cuadrícula 3x5 de las 13 armaduras + barra de acción
        int rightX = leftX + leftW + 18;
        int rightW = panelX + panelW - 18 - rightX;
        int gridTop = bodyY + 26;
        int cols = 3;
        int cellGapX = 8;
        int cellGapY = 6;
        int cellW = (rightW - (cols - 1) * cellGapX) / cols;
        int cellH = 68;

        ArmorStyle[] all = ArmorStyle.values();
        for (int i = 0; i < all.length; i++) {
            int col = i % cols;
            int row = i / cols;
            armorCardRects[i] = new Rectangle(
                rightX + col * (cellW + cellGapX),
                gridTop + row * (cellH + cellGapY),
                cellW,
                cellH
            );
        }

        int gridBottom = gridTop + 5 * cellH + 4 * cellGapY;
        int actionY = gridBottom + 10;
        int actionH = (bodyY + bodyH) - actionY;
        actionBoxRect = new Rectangle(rightX, actionY, rightW, actionH);
        actionCtaBtn  = new Rectangle(rightX + rightW - 170, actionY + (actionH - 44) / 2, 158, 44);
    }

    private void initSwatchRow(Rectangle[] out, Rectangle rowRect, int sw, int gap) {
        int totalW = out.length * sw + (out.length - 1) * gap;
        int startX = rowRect.x + (rowRect.width - totalW) / 2;
        int sy = rowRect.y + 21;
        for (int i = 0; i < out.length; i++) {
            out[i] = new Rectangle(startX + i * (sw + gap), sy, sw, 19);
        }
    }

    public boolean isOpen() {
        return open;
    }

    public void open() {
        this.open = true;
        this.previewArmor = appearance.getSelectedArmor();
        this.previewFacingRight = true;
        this.feedback = "";
        this.feedbackTimer = 0.0;
        this.lastCacheKey = "";
    }

    public void close() {
        this.open = false;
        this.feedbackTimer = 0.0;
    }

    public void toggle() {
        if (open) close();
        else open();
    }

    public void update(double dt) {
        if (feedbackTimer > 0) {
            feedbackTimer = Math.max(0.0, feedbackTimer - dt);
        }
    }

    public boolean handleMouseMove(int mx, int my) {
        hoverPos.setLocation(mx, my);
        return open;
    }

    public boolean handleClick(int mx, int my) {
        if (!open) return false;
        hoverPos.setLocation(mx, my);

        if (closeBtn.contains(mx, my) || doneBtn.contains(mx, my)) {
            close();
            return true;
        }
        // Clic fuera de la ventana cierra el editor
        if (mx < panelX || mx > panelX + panelW || my < panelY || my > panelY + panelH) {
            close();
            return true;
        }

        if (flipPreviewBtn.contains(mx, my)) {
            previewFacingRight = !previewFacingRight;
            return true;
        }

        if (maleBtn.contains(mx, my)) {
            if (appearance.isFemale()) {
                appearance.setFemale(false);
                showFeedback("Silueta cambiada a Masculino", new Color(115, 225, 255));
            }
            return true;
        }
        if (femaleBtn.contains(mx, my)) {
            if (!appearance.isFemale()) {
                appearance.setFemale(true);
                showFeedback("Silueta cambiada a Femenino", new Color(255, 165, 220));
            }
            return true;
        }

        for (int i = 0; i < skinSwatchRects.length; i++) {
            if (skinSwatchRects[i].contains(mx, my)) {
                appearance.setSkinIndex(i);
                showFeedback("Piel: " + HeroAppearanceSystem.SKIN_PALETTE[i].name, new Color(220, 228, 245));
                return true;
            }
        }
        for (int i = 0; i < hairSwatchRects.length; i++) {
            if (hairSwatchRects[i].contains(mx, my)) {
                appearance.setHairIndex(i);
                showFeedback("Pelo: " + HeroAppearanceSystem.HAIR_PALETTE[i].name, new Color(220, 228, 245));
                return true;
            }
        }
        for (int i = 0; i < primarySwatchRects.length; i++) {
            if (primarySwatchRects[i].contains(mx, my)) {
                appearance.setPrimaryIndex(i);
                showFeedback("Color de armadura: " + HeroAppearanceSystem.PRIMARY_PALETTE[i].name, new Color(220, 228, 245));
                return true;
            }
        }
        for (int i = 0; i < accentSwatchRects.length; i++) {
            if (accentSwatchRects[i].contains(mx, my)) {
                appearance.setAccentIndex(i);
                showFeedback("Color de capa/detalles: " + HeroAppearanceSystem.ACCENT_PALETTE[i].name, new Color(220, 228, 245));
                return true;
            }
        }

        if (randomBtn.contains(mx, my)) {
            appearance.randomizeLook();
            previewArmor = appearance.getSelectedArmor();
            showFeedback("¡Aspecto aleatorio aplicado!", new Color(115, 235, 255));
            return true;
        }
        if (resetBtn.contains(mx, my)) {
            appearance.resetDefaultLook();
            previewArmor = appearance.getSelectedArmor();
            showFeedback("Aspecto restablecido al original", new Color(255, 214, 64));
            return true;
        }

        ArmorStyle[] all = ArmorStyle.values();
        for (int i = 0; i < all.length; i++) {
            if (armorCardRects[i].contains(mx, my)) {
                ArmorStyle clicked = all[i];
                if (appearance.isUnlocked(clicked)) {
                    previewArmor = clicked;
                    ActionResult res = appearance.selectOrBuyArmor(clicked);
                    showFeedback(res.message, res.color);
                } else if (previewArmor == clicked && clicked.unlockType == UnlockType.GOLD) {
                    // Segundo clic sobre la misma armadura de tienda: intenta comprarla
                    ActionResult res = appearance.selectOrBuyArmor(clicked);
                    showFeedback(res.message, res.color);
                } else {
                    previewArmor = clicked;
                    if (clicked.unlockType == UnlockType.GOLD) {
                        showFeedback("Vista previa: " + clicked.displayName + " • Pulsa COMPRAR (" + clicked.requirement + "G)",
                            new Color(255, 214, 64));
                    } else {
                        showFeedback(appearance.getProgressHint(clicked), new Color(255, 175, 90));
                    }
                }
                return true;
            }
        }

        if (actionCtaBtn.contains(mx, my)) {
            if (appearance.getSelectedArmor() == previewArmor && appearance.isUnlocked(previewArmor)) {
                showFeedback(previewArmor.displayName + " ya está equipada.", new Color(145, 235, 185));
            } else {
                ActionResult res = appearance.selectOrBuyArmor(previewArmor);
                showFeedback(res.message, res.color);
            }
            return true;
        }

        return true;
    }

    public boolean handleKeyPressed(int keyCode) {
        if (!open) return false;

        if (keyCode == KeyEvent.VK_ESCAPE) {
            close();
            return true;
        }
        if (keyCode == KeyEvent.VK_G) {
            appearance.toggleGender();
            showFeedback("Silueta: " + (appearance.isFemale() ? "Femenino" : "Masculino"), new Color(115, 225, 255));
            return true;
        }
        if (keyCode == KeyEvent.VK_R) {
            appearance.randomizeLook();
            previewArmor = appearance.getSelectedArmor();
            showFeedback("¡Aspecto aleatorio aplicado!", new Color(115, 235, 255));
            return true;
        }
        if (keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_SPACE) {
            ActionResult res = appearance.selectOrBuyArmor(previewArmor);
            showFeedback(res.message, res.color);
            return true;
        }

        ArmorStyle[] all = ArmorStyle.values();
        int idx = previewArmor.id;
        if (keyCode == KeyEvent.VK_RIGHT) {
            idx = (idx + 1) % all.length;
            selectPreviewByKeyboard(all[idx]);
            return true;
        }
        if (keyCode == KeyEvent.VK_LEFT) {
            idx = (idx - 1 + all.length) % all.length;
            selectPreviewByKeyboard(all[idx]);
            return true;
        }
        if (keyCode == KeyEvent.VK_DOWN) {
            idx = (idx + 3 < all.length) ? (idx + 3) : (idx % 3);
            selectPreviewByKeyboard(all[idx]);
            return true;
        }
        if (keyCode == KeyEvent.VK_UP) {
            idx = (idx - 3 >= 0) ? (idx - 3) : idx;
            selectPreviewByKeyboard(all[idx]);
            return true;
        }

        return true;
    }

    private void selectPreviewByKeyboard(ArmorStyle armor) {
        previewArmor = armor;
        if (appearance.isUnlocked(armor)) {
            ActionResult res = appearance.selectOrBuyArmor(armor);
            showFeedback(res.message, res.color);
        } else {
            showFeedback(appearance.getProgressHint(armor),
                armor.unlockType == UnlockType.GOLD ? new Color(255, 214, 64) : new Color(255, 175, 90));
        }
    }

    private void showFeedback(String msg, Color col) {
        this.feedback = msg;
        this.feedbackColor = col;
        this.feedbackTimer = 3.5;
    }

    private void ensureSpriteCache() {
        String key = appearance.isFemale() + "|"
            + appearance.getSkinIndex() + "|"
            + appearance.getHairIndex() + "|"
            + appearance.getPrimaryIndex() + "|"
            + appearance.getAccentIndex();
        if (key.equals(lastCacheKey)) return;

        ArmorStyle[] all = ArmorStyle.values();
        for (int i = 0; i < all.length; i++) {
            BufferedImage[] frames = appearance.buildPreviewSprites(
                appearance.isFemale(),
                all[i],
                appearance.getSkinIndex(),
                appearance.getHairIndex(),
                appearance.getPrimaryIndex(),
                appearance.getAccentIndex()
            );
            cardSpriteCache[i][0] = frames[0];
            cardSpriteCache[i][1] = frames[1];
        }
        lastCacheKey = key;
    }

    public void render(Graphics2D g, double animTime) {
        if (!open) return;

        ensureSpriteCache();
        Object prevInterp = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Fondo oscurecido
        g.setColor(new Color(8, 7, 16, 224));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Marco principal
        g.setColor(new Color(22, 19, 36));
        g.fillRoundRect(panelX, panelY, panelW, panelH, 16, 16);
        g.setColor(new Color(115, 130, 178));
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(panelX, panelY, panelW, panelH, 16, 16);
        g.setStroke(new BasicStroke(1f));

        drawHeader(g);
        drawLeftColumn(g, animTime);
        drawRightColumn(g, animTime);
        drawFooter(g);

        if (prevInterp != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, prevInterp);
        }
    }

    private void drawHeader(Graphics2D g) {
        int hx = panelX + 18;
        g.setFont(new Font("Monospaced", Font.BOLD, 21));
        g.setColor(new Color(255, 214, 64));
        g.drawString("EDITOR DE PERSONAJE", hx, panelY + 28);

        String bossTxt = save.maxBossFloorKilled > 0 ? ("Piso " + save.maxBossFloorKilled) : "ninguno";
        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(new Color(180, 192, 220));
        g.drawString(
            "Armaduras: " + appearance.getUnlockedCount() + "/" + ArmorStyle.values().length
            + "   •   Piso máx: " + save.maxFloor
            + "   •   Bajas: " + save.totalKills
            + "   •   Jefe máx: " + bossTxt,
            hx, panelY + 46
        );

        // Pastilla de oro del banco
        String goldTxt = "BANCO: " + save.bankGold + "G";
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        FontMetrics fm = g.getFontMetrics();
        int pillW = fm.stringWidth(goldTxt) + 24;
        int pillX = closeBtn.x - pillW - 12;
        g.setColor(new Color(38, 30, 18));
        g.fillRoundRect(pillX, panelY + 13, pillW, 28, 8, 8);
        g.setColor(new Color(255, 214, 64));
        g.drawRoundRect(pillX, panelY + 13, pillW, 28, 8, 8);
        g.drawString(goldTxt, pillX + 12, panelY + 32);

        drawButton(g, closeBtn, "CERRAR [X]", new Color(68, 36, 48), new Color(255, 120, 135), 11);

        g.setColor(new Color(62, 68, 98));
        g.drawLine(panelX + 16, panelY + 55, panelX + panelW - 16, panelY + 55);
    }

    private void drawLeftColumn(Graphics2D g, double animTime) {
        int frame = ((int) (animTime * 3.5)) % 2;
        boolean unlocked = appearance.isUnlocked(previewArmor);
        boolean equipped = (appearance.getSelectedArmor() == previewArmor) && unlocked;

        // Caja de vista previa animada
        g.setColor(new Color(14, 12, 24));
        g.fillRoundRect(previewBoxRect.x, previewBoxRect.y, previewBoxRect.width, previewBoxRect.height, 12, 12);
        g.setColor(previewArmor.badgeColor);
        g.setStroke(new BasicStroke(1.8f));
        g.drawRoundRect(previewBoxRect.x, previewBoxRect.y, previewBoxRect.width, previewBoxRect.height, 12, 12);
        g.setStroke(new BasicStroke(1f));

        // Etiqueta superior izquierda
        String tagTxt = equipped ? "EQUIPADA" : (unlocked ? "DESBLOQUEADA" : "VISTA PREVIA");
        Color tagCol = equipped ? new Color(90, 255, 160) : (unlocked ? new Color(115, 225, 255) : new Color(255, 195, 75));
        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        g.setColor(new Color(tagCol.getRed(), tagCol.getGreen(), tagCol.getBlue(), 42));
        g.fillRoundRect(previewBoxRect.x + 10, previewBoxRect.y + 8, 96, 19, 6, 6);
        g.setColor(tagCol);
        g.drawRoundRect(previewBoxRect.x + 10, previewBoxRect.y + 8, 96, 19, 6, 6);
        drawCenteredInWidth(g, tagTxt, previewBoxRect.x + 10, 96, previewBoxRect.y + 21);

        // Botón girar orientación
        drawButton(g, flipPreviewBtn, "<->", new Color(34, 32, 54), new Color(140, 155, 200), 10);

        // Pedestal y halo sutil
        int sprSize = 96; // 16 * 6 para pixel art nítido
        int sx = previewBoxRect.x + (previewBoxRect.width - sprSize) / 2;
        int sy = previewBoxRect.y + 12;
        Color ac = previewArmor.badgeColor;
        g.setColor(new Color(ac.getRed(), ac.getGreen(), ac.getBlue(), 26));
        g.fillOval(sx - 10, sy + 6, sprSize + 20, sprSize - 8);
        g.setColor(new Color(44, 42, 68));
        g.fillOval(sx + 6, sy + sprSize - 10, sprSize - 12, 14);
        g.setColor(new Color(95, 105, 145));
        g.drawOval(sx + 6, sy + sprSize - 10, sprSize - 12, 14);

        BufferedImage previewSpr = cardSpriteCache[previewArmor.id][frame];
        if (!previewFacingRight) previewSpr = Assets.flipH(previewSpr);
        g.drawImage(previewSpr, sx, sy, sprSize, sprSize, null);

        // Nombre y descripción breve dentro de la vista previa
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.setColor(Color.WHITE);
        drawCenteredInWidth(g, previewArmor.displayName, previewBoxRect.x, previewBoxRect.width, previewBoxRect.y + 132);

        g.setFont(new Font("Monospaced", Font.PLAIN, 10));
        g.setColor(new Color(185, 195, 220));
        drawCenteredInWidth(g, previewArmor.shortDesc, previewBoxRect.x + 8, previewBoxRect.width - 16, previewBoxRect.y + 148);

        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        g.setColor(ac);
        drawCenteredInWidth(g, getCategoryName(previewArmor.unlockType) + "  •  " + previewArmor.getUnlockShortLabel(),
            previewBoxRect.x, previewBoxRect.width, previewBoxRect.y + 166);

        // Selector de sexo
        boolean isFem = appearance.isFemale();
        drawButton(g, maleBtn, isFem ? "MASCULINO" : "MASCULINO *",
            !isFem ? new Color(34, 72, 112) : new Color(28, 25, 44),
            !isFem ? new Color(90, 225, 255) : new Color(75, 82, 112), 12);
        drawButton(g, femaleBtn, isFem ? "FEMENINO *" : "FEMENINO",
            isFem ? new Color(102, 42, 82) : new Color(28, 25, 44),
            isFem ? new Color(255, 145, 220) : new Color(75, 82, 112), 12);

        // 4 filas de paletas de color
        drawColorRow(g, 0, "PIEL",          HeroAppearanceSystem.SKIN_PALETTE,    appearance.getSkinIndex(),    skinSwatchRects);
        drawColorRow(g, 1, "PELO",          HeroAppearanceSystem.HAIR_PALETTE,    appearance.getHairIndex(),    hairSwatchRects);
        drawColorRow(g, 2, "ARMADURA",      HeroAppearanceSystem.PRIMARY_PALETTE, appearance.getPrimaryIndex(), primarySwatchRects);
        drawColorRow(g, 3, "CAPA / DET.",   HeroAppearanceSystem.ACCENT_PALETTE,  appearance.getAccentIndex(),  accentSwatchRects);

        // Botones de utilidad
        drawButton(g, randomBtn, "[R] ALEATORIO", new Color(40, 44, 78), new Color(135, 195, 255), 11);
        drawButton(g, resetBtn, "RESTABLECER", new Color(56, 38, 52), new Color(210, 155, 180), 11);
    }

    private void drawColorRow(Graphics2D g, int rowIdx, String label, ColorSwatch[] palette,
                              int selectedIdx, Rectangle[] swatchRects) {
        Rectangle rr = colorRowRects[rowIdx];
        g.setColor(new Color(16, 14, 28));
        g.fillRoundRect(rr.x, rr.y, rr.width, rr.height, 9, 9);
        g.setColor(new Color(62, 68, 98));
        g.drawRoundRect(rr.x, rr.y, rr.width, rr.height, 9, 9);

        // Mostrar nombre del tono bajo el ratón, o del seleccionado si no se pasa por encima
        int displayIdx = selectedIdx;
        for (int i = 0; i < swatchRects.length; i++) {
            if (swatchRects[i].contains(hoverPos)) {
                displayIdx = i;
                break;
            }
        }

        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        g.setColor(new Color(190, 200, 226));
        g.drawString(label, rr.x + 10, rr.y + 15);

        String swatchName = palette[displayIdx].name;
        FontMetrics fm = g.getFontMetrics();
        g.setColor(displayIdx != selectedIdx ? new Color(255, 214, 64) : Color.WHITE);
        g.drawString(swatchName, rr.x + rr.width - fm.stringWidth(swatchName) - 10, rr.y + 15);

        for (int i = 0; i < swatchRects.length; i++) {
            Rectangle sr = swatchRects[i];
            boolean sel = (i == selectedIdx);
            boolean hov = sr.contains(hoverPos);

            g.setColor(palette[i].color);
            g.fillRoundRect(sr.x, sr.y, sr.width, sr.height, 4, 4);

            if (sel) {
                g.setColor(new Color(18, 16, 26));
                g.setStroke(new BasicStroke(3f));
                g.drawRoundRect(sr.x - 1, sr.y - 1, sr.width + 2, sr.height + 2, 5, 5);
                g.setColor(new Color(255, 214, 64));
                g.setStroke(new BasicStroke(2f));
                g.drawRoundRect(sr.x - 2, sr.y - 2, sr.width + 4, sr.height + 4, 5, 5);
                g.setStroke(new BasicStroke(1f));
            } else if (hov) {
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(1.8f));
                g.drawRoundRect(sr.x - 1, sr.y - 1, sr.width + 2, sr.height + 2, 4, 4);
                g.setStroke(new BasicStroke(1f));
            } else {
                g.setColor(new Color(18, 16, 26));
                g.drawRoundRect(sr.x, sr.y, sr.width, sr.height, 4, 4);
            }
        }
    }

    private void drawRightColumn(Graphics2D g, double animTime) {
        int frame = ((int) (animTime * 3.5)) % 2;
        int rx = actionBoxRect.x;
        int ry = previewBoxRect.y;

        // Encabezado del catálogo
        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(new Color(220, 228, 248));
        g.drawString("CATÁLOGO DE ARMADURAS", rx, ry + 15);

        g.setFont(new Font("Monospaced", Font.PLAIN, 10));
        String legend = "Gratis (4) • Tienda (3) • Piso (2) • Bajas (2) • Jefe (2)";
        FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(155, 170, 205));
        g.drawString(legend, rx + actionBoxRect.width - fm.stringWidth(legend), ry + 15);

        ArmorStyle[] all = ArmorStyle.values();
        for (int i = 0; i < all.length; i++) {
            drawArmorCard(g, all[i], armorCardRects[i], frame);
        }

        // Barra inferior de detalle y compra/equipamiento
        drawActionBar(g, frame);
    }

    private void drawArmorCard(Graphics2D g, ArmorStyle armor, Rectangle r, int frame) {
        boolean unlocked = appearance.isUnlocked(armor);
        boolean equipped = unlocked && (appearance.getSelectedArmor() == armor);
        boolean isPreview = (previewArmor == armor);
        boolean hover = r.contains(hoverPos);
        boolean canBuyGold = !unlocked && armor.unlockType == UnlockType.GOLD && save.bankGold >= armor.requirement;

        Color bg;
        Color border;
        if (equipped) {
            bg = hover ? new Color(34, 52, 68) : new Color(26, 42, 56);
            border = new Color(90, 255, 160);
        } else if (isPreview) {
            bg = hover ? new Color(42, 36, 64) : new Color(34, 29, 54);
            border = armor.badgeColor;
        } else if (!unlocked) {
            bg = hover ? new Color(28, 24, 40) : new Color(18, 16, 28);
            border = canBuyGold ? new Color(255, 214, 64) : (hover ? new Color(125, 118, 148) : new Color(56, 54, 78));
        } else {
            bg = hover ? new Color(34, 31, 54) : new Color(23, 21, 38);
            border = hover ? new Color(145, 162, 208) : new Color(70, 76, 108);
        }

        g.setColor(bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        g.setColor(border);
        g.setStroke(new BasicStroke(equipped || isPreview ? 2.4f : 1.3f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        g.setStroke(new BasicStroke(1f));

        // Mini sprite 48x48 (16 * 3 exacto)
        g.setColor(new Color(12, 11, 20));
        g.fillRoundRect(r.x + 6, r.y + 10, 48, 48, 7, 7);
        BufferedImage spr = cardSpriteCache[armor.id][frame];
        if (!unlocked) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            g.drawImage(spr, r.x + 6, r.y + 10, 48, 48, null);
            g.setComposite(old);
            // Icono de candado minimalista pixelado en la esquina inferior derecha del recuadro
            int lx = r.x + 41, ly = r.y + 45;
            g.setColor(new Color(18, 16, 26));
            g.fillRect(lx - 1, ly - 3, 12, 13);
            g.setColor(canBuyGold ? new Color(255, 214, 64) : new Color(185, 185, 205));
            g.drawRect(lx + 2, ly - 3, 6, 4);
            g.fillRect(lx, ly + 1, 10, 7);
            g.setColor(new Color(18, 16, 26));
            g.fillRect(lx + 4, ly + 3, 2, 3);
        } else {
            g.drawImage(spr, r.x + 6, r.y + 10, 48, 48, null);
        }

        // Texto lateral (nombre 1-2 líneas, etiqueta de desbloqueo y estado)
        int tx = r.x + 60;
        int tw = r.width - 66;
        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        g.setColor(unlocked ? (equipped ? new Color(130, 255, 185) : Color.WHITE) : new Color(195, 195, 215));
        drawWrappedTwoLines(g, armor.displayName, tx, r.y + 16, tw, 11);

        // Etiqueta de coste/condición
        String reqLbl = armor.getUnlockShortLabel();
        g.setFont(new Font("Monospaced", Font.BOLD, 9));
        int badgeW = Math.min(tw, g.getFontMetrics().stringWidth(reqLbl) + 10);
        Color bc = armor.badgeColor;
        g.setColor(new Color(bc.getRed(), bc.getGreen(), bc.getBlue(), 40));
        g.fillRoundRect(tx, r.y + 35, badgeW, 15, 5, 5);
        g.setColor(bc);
        g.drawRoundRect(tx, r.y + 35, badgeW, 15, 5, 5);
        g.drawString(reqLbl, tx + 5, r.y + 46);

        // Estado inferior
        g.setFont(new Font("Monospaced", Font.BOLD, 9));
        if (equipped) {
            g.setColor(new Color(90, 255, 160));
            g.drawString("* EQUIPADA", tx, r.y + 62);
        } else if (unlocked) {
            g.setColor(new Color(125, 210, 255));
            g.drawString("LISTA • EQUIPAR", tx, r.y + 62);
        } else if (canBuyGold) {
            g.setColor(new Color(255, 214, 64));
            g.drawString("DISPONIBLE", tx, r.y + 62);
        } else if (armor.unlockType == UnlockType.GOLD) {
            g.setColor(new Color(235, 125, 130));
            g.drawString("TIENDA BLOQ.", tx, r.y + 62);
        } else {
            g.setColor(new Color(155, 155, 180));
            g.drawString("BLOQUEADA", tx, r.y + 62);
        }
    }

    private void drawActionBar(Graphics2D g, int frame) {
        Rectangle r = actionBoxRect;
        boolean unlocked = appearance.isUnlocked(previewArmor);
        boolean equipped = unlocked && (appearance.getSelectedArmor() == previewArmor);
        boolean canBuyGold = !unlocked && previewArmor.unlockType == UnlockType.GOLD && save.bankGold >= previewArmor.requirement;

        g.setColor(new Color(15, 13, 25));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setColor(equipped ? new Color(90, 255, 160) : previewArmor.badgeColor);
        g.setStroke(new BasicStroke(1.8f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setStroke(new BasicStroke(1f));

        // Miniatura
        g.setColor(new Color(24, 21, 38));
        g.fillRoundRect(r.x + 10, r.y + 11, 48, 48, 8, 8);
        g.drawImage(cardSpriteCache[previewArmor.id][frame], r.x + 10, r.y + 11, 48, 48, null);

        // Datos
        int tx = r.x + 68;
        g.setFont(new Font("Monospaced", Font.BOLD, 14));
        g.setColor(Color.WHITE);
        g.drawString(previewArmor.displayName, tx, r.y + 23);

        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(new Color(185, 195, 220));
        g.drawString(previewArmor.shortDesc, tx, r.y + 41);

        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(equipped ? new Color(90, 255, 160)
            : (unlocked ? new Color(115, 225, 255)
            : (canBuyGold ? new Color(255, 214, 64) : new Color(255, 165, 95))));
        g.drawString(appearance.getProgressHint(previewArmor), tx, r.y + 59);

        // Botón principal de acción
        if (equipped) {
            drawButton(g, actionCtaBtn, "EQUIPADA", new Color(26, 68, 52), new Color(90, 255, 160), 13);
        } else if (unlocked) {
            drawButton(g, actionCtaBtn, "EQUIPAR", new Color(36, 125, 92), new Color(90, 255, 160), 14);
        } else if (previewArmor.unlockType == UnlockType.GOLD) {
            if (canBuyGold) {
                drawButton(g, actionCtaBtn, "COMPRAR " + previewArmor.requirement + "G",
                    new Color(118, 84, 20), new Color(255, 214, 64), 12);
            } else {
                drawButton(g, actionCtaBtn, "COSTE " + previewArmor.requirement + "G",
                    new Color(52, 34, 42), new Color(205, 110, 120), 12);
            }
        } else {
            drawButton(g, actionCtaBtn, "BLOQUEADA", new Color(42, 38, 54), new Color(135, 130, 155), 13);
        }
    }

    private void drawFooter(Graphics2D g) {
        int fy = doneBtn.y + 20;
        if (feedbackTimer > 0 && !feedback.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.BOLD, 12));
            g.setColor(feedbackColor);
            g.drawString(feedback, panelX + 20, fy);
        } else {
            g.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g.setColor(new Color(160, 172, 202));
            g.drawString(
                "Flechas: armaduras  •  [G] Sexo  •  [R] Aleatorio  •  [ENTER] Equipar/Comprar  •  [ESC] Cerrar",
                panelX + 20, fy
            );
        }
        drawButton(g, doneBtn, "[ESC] LISTO", new Color(36, 118, 88), new Color(90, 255, 160), 13);
    }

    private String getCategoryName(UnlockType type) {
        switch (type) {
            case FREE:       return "GRATIS";
            case GOLD:       return "TIENDA";
            case FLOOR:      return "POR PISO";
            case KILLS:      return "POR BAJAS";
            case BOSS_FLOOR: return "POR JEFE";
            default:         return "";
        }
    }

    private void drawButton(Graphics2D g, Rectangle r, String label, Color bg, Color border, int fontSize) {
        boolean hover = r.contains(hoverPos);
        g.setColor(hover ? bg.brighter() : bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        g.setColor(border);
        g.setStroke(new BasicStroke(hover ? 2.5f : 1.7f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        g.setStroke(new BasicStroke(1f));

        g.setFont(new Font("Monospaced", Font.BOLD, fontSize));
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        int tx = r.x + (r.width - fm.stringWidth(label)) / 2;
        int ty = r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(label, tx, ty);
    }

    private void drawCenteredInWidth(Graphics2D g, String text, int x, int w, int y) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, x + (w - fm.stringWidth(text)) / 2, y);
    }

    private void drawWrappedTwoLines(Graphics2D g, String text, int x, int y, int maxW, int lineH) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(text) <= maxW) {
            g.drawString(text, x, y + 6);
            return;
        }
        String[] words = text.split(" ");
        StringBuilder l1 = new StringBuilder();
        StringBuilder l2 = new StringBuilder();
        boolean onSecond = false;
        for (String w : words) {
            if (!onSecond) {
                String cand = (l1.length() == 0) ? w : (l1 + " " + w);
                if (fm.stringWidth(cand) <= maxW || l1.length() == 0) {
                    l1 = new StringBuilder(cand);
                } else {
                    onSecond = true;
                    l2.append(w);
                }
            } else {
                String cand = l2 + " " + w;
                if (fm.stringWidth(cand) <= maxW) {
                    l2 = new StringBuilder(cand);
                } else {
                    while (l2.length() > 1 && fm.stringWidth(l2 + "..") > maxW) {
                        l2.setLength(l2.length() - 1);
                    }
                    l2.append("..");
                    break;
                }
            }
        }
        g.drawString(l1.toString(), x, y);
        if (l2.length() > 0) {
            g.drawString(l2.toString(), x, y + lineH);
        }
    }
}
