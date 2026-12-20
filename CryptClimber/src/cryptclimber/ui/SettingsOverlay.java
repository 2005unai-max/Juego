package cryptclimber.ui;

import static cryptclimber.config.GameConfig.*;
import cryptclimber.config.KeybindManager;
import cryptclimber.config.KeybindManager.Action;
import cryptclimber.config.KeybindManager.Context;
import cryptclimber.config.KeybindManager.RebindResult;
import cryptclimber.config.KeybindManager.RebindStatus;
import cryptclimber.config.SettingsManager;
import cryptclimber.config.SettingsManager.SettingId;
import java.awt.*;
import java.awt.event.KeyEvent;

public class SettingsOverlay {

    private enum Tab {
        GENERAL,
        CONTROLS
    }

    private final SettingsManager settings;
    private final KeybindManager keybinds;
    private Runnable onSettingsChanged = null;

    private boolean open = false;
    private Tab tab = Tab.GENERAL;
    private int selectedSettingIdx = 0;
    private int selectedActionIdx = 0;

    private boolean confirmReset = false;
    private double confirmResetTimer = 0;
    private String feedback = "";
    private Color feedbackColor = new Color(90, 255, 160);
    private double feedbackTimer = 0;

    private int mouseX = -1, mouseY = -1;

    // Layout dinámico
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeXBtn = new Rectangle();
    private final Rectangle tabGeneralBtn = new Rectangle();
    private final Rectangle tabControlsBtn = new Rectangle();
    private final Rectangle resetBtn = new Rectangle();
    private final Rectangle closeBtn = new Rectangle();

    private int innerX, innerW, colW, colGap, contentTop;

    public SettingsOverlay(SettingsManager settings, KeybindManager keybinds) {
        this.settings = settings;
        this.keybinds = keybinds;
        updateLayout();
    }

    public void setOnSettingsChanged(Runnable callback) {
        this.onSettingsChanged = callback;
    }

    private void notifySettingsChanged() {
        if (onSettingsChanged != null) onSettingsChanged.run();
    }

    private void updateLayout() {
        int panelW = Math.min(920, WIDTH - 40);
        int panelH = Math.min(548, HEIGHT - 44);
        int px = (WIDTH - panelW) / 2;
        int py = (HEIGHT - panelH) / 2;
        panelRect.setBounds(px, py, panelW, panelH);

        closeXBtn.setBounds(px + panelW - 44, py + 12, 30, 30);

        tabGeneralBtn.setBounds(px + 18, py + 50, 174, 32);
        tabControlsBtn.setBounds(px + 198, py + 50, 174, 32);

        innerX = px + 18;
        innerW = panelW - 36;
        colGap = 14;
        colW = (innerW - colGap) / 2;
        contentTop = py + 94;

        int botY = py + panelH - 46;
        resetBtn.setBounds(px + 18, botY, 224, 34);
        closeBtn.setBounds(px + panelW - 178, botY, 160, 34);
    }

    // =========================================================================
    // ESTADO Y CONTROL
    // =========================================================================
    public boolean isOpen() {
        return open;
    }

    public void open() {
        updateLayout();
        open = true;
        confirmReset = false;
        confirmResetTimer = 0;
        keybinds.cancelRebind();
    }

    public void close() {
        keybinds.cancelRebind();
        open = false;
        confirmReset = false;
        confirmResetTimer = 0;
    }

    public void toggle() {
        if (open) close();
        else open();
    }

    public void update(double dt) {
        if (feedbackTimer > 0) feedbackTimer -= dt;
        if (confirmReset) {
            confirmResetTimer -= dt;
            if (confirmResetTimer <= 0) confirmReset = false;
        }
    }

    private void showFeedback(String msg, Color col, double duration) {
        feedback = msg;
        feedbackColor = col;
        feedbackTimer = duration;
    }

    public boolean handleKeyPress(int keyCode) {
        if (!open) return false;

        // Prioridad absoluta durante la reasignación de una tecla
        if (keybinds.isRebinding()) {
            RebindResult res = keybinds.consumeRebindKey(keyCode);
            if (res.status == RebindStatus.ASSIGNED || res.status == RebindStatus.SWAPPED) {
                showFeedback(res.message, new Color(90, 255, 160), 2.5);
            } else if (res.status == RebindStatus.INVALID) {
                showFeedback(res.message, new Color(255, 110, 120), 2.2);
            } else if (res.status == RebindStatus.CANCELLED) {
                showFeedback(res.message, new Color(200, 205, 225), 1.6);
            }
            return true;
        }

        if (keyCode == KeyEvent.VK_ESCAPE || keybinds.matches(Action.TOGGLE_SETTINGS, keyCode)) {
            close();
            return true;
        }
        if (keyCode == KeyEvent.VK_1 || keyCode == KeyEvent.VK_Q) {
            switchTab(Tab.GENERAL);
            return true;
        }
        if (keyCode == KeyEvent.VK_2 || keyCode == KeyEvent.VK_E) {
            switchTab(Tab.CONTROLS);
            return true;
        }

        if (tab == Tab.GENERAL) {
            SettingId[] ids = SettingId.values();
            if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_W) {
                selectedSettingIdx = (selectedSettingIdx - 1 + ids.length) % ids.length;
            } else if (keyCode == KeyEvent.VK_DOWN || keyCode == KeyEvent.VK_S) {
                selectedSettingIdx = (selectedSettingIdx + 1) % ids.length;
            } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
                settings.cycleSetting(ids[selectedSettingIdx], -1);
                notifySettingsChanged();
            } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D
                    || keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_SPACE) {
                settings.cycleSetting(ids[selectedSettingIdx], 1);
                notifySettingsChanged();
            }
        } else {
            Action[] actions = Action.values();
            if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_W) {
                selectedActionIdx = (selectedActionIdx - 1 + actions.length) % actions.length;
            } else if (keyCode == KeyEvent.VK_DOWN || keyCode == KeyEvent.VK_S) {
                selectedActionIdx = (selectedActionIdx + 1) % actions.length;
            } else if (keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_SPACE) {
                keybinds.startRebind(actions[selectedActionIdx], false);
                confirmReset = false;
            } else if (keyCode == KeyEvent.VK_TAB) {
                keybinds.startRebind(actions[selectedActionIdx], true);
                confirmReset = false;
            }
        }
        return true;
    }

    public boolean handleMouseClick(int mx, int my) {
        if (!open) return false;
        updateLayout();

        if (!panelRect.contains(mx, my) || closeXBtn.contains(mx, my) || closeBtn.contains(mx, my)) {
            close();
            return true;
        }
        if (tabGeneralBtn.contains(mx, my)) {
            switchTab(Tab.GENERAL);
            return true;
        }
        if (tabControlsBtn.contains(mx, my)) {
            switchTab(Tab.CONTROLS);
            return true;
        }
        if (resetBtn.contains(mx, my)) {
            keybinds.cancelRebind();
            if (!confirmReset) {
                confirmReset = true;
                confirmResetTimer = 3.5;
                String target = (tab == Tab.GENERAL) ? "los ajustes" : "los controles";
                showFeedback("Pulsa de nuevo para restaurar " + target + ".", new Color(255, 200, 90), 3.5);
            } else {
                confirmReset = false;
                confirmResetTimer = 0;
                if (tab == Tab.GENERAL) {
                    settings.resetDefaults();
                    notifySettingsChanged();
                    showFeedback("Ajustes restaurados por defecto.", new Color(90, 255, 160), 2.2);
                } else {
                    keybinds.resetDefaults();
                    showFeedback("Controles restaurados por defecto.", new Color(90, 255, 160), 2.2);
                }
            }
            return true;
        }

        if (tab == Tab.GENERAL) {
            SettingId[] ids = SettingId.values();
            for (int i = 0; i < ids.length; i++) {
                Rectangle row = getSettingRowBounds(i);
                if (!row.contains(mx, my)) continue;
                selectedSettingIdx = i;
                confirmReset = false;
                SettingId id = ids[i];
                if (isToggleSetting(id)) {
                    settings.cycleSetting(id, 1);
                } else if (getSettingPrevBtn(row).contains(mx, my)) {
                    settings.cycleSetting(id, -1);
                } else {
                    settings.cycleSetting(id, 1);
                }
                notifySettingsChanged();
                return true;
            }
        } else {
            Action[] actions = Action.values();
            for (int i = 0; i < actions.length; i++) {
                Rectangle row = getActionRowBounds(i);
                if (getPrimaryKeyBtn(row).contains(mx, my)) {
                    selectedActionIdx = i;
                    confirmReset = false;
                    keybinds.startRebind(actions[i], false);
                    return true;
                }
                if (getSecondaryKeyBtn(row).contains(mx, my)) {
                    selectedActionIdx = i;
                    confirmReset = false;
                    keybinds.startRebind(actions[i], true);
                    return true;
                }
            }
            if (keybinds.isRebinding()) {
                keybinds.cancelRebind();
                showFeedback("Reasignación cancelada.", new Color(200, 205, 225), 1.4);
            }
        }
        return true;
    }

    public void handleMouseMove(int mx, int my) {
        this.mouseX = mx;
        this.mouseY = my;
        if (!open) return;
        updateLayout();

        if (tab == Tab.GENERAL) {
            SettingId[] ids = SettingId.values();
            for (int i = 0; i < ids.length; i++) {
                if (getSettingRowBounds(i).contains(mx, my)) {
                    selectedSettingIdx = i;
                    break;
                }
            }
        } else if (!keybinds.isRebinding()) {
            Action[] actions = Action.values();
            for (int i = 0; i < actions.length; i++) {
                if (getActionRowBounds(i).contains(mx, my)) {
                    selectedActionIdx = i;
                    break;
                }
            }
        }
    }

    private void switchTab(Tab next) {
        if (tab == next) return;
        tab = next;
        confirmReset = false;
        confirmResetTimer = 0;
        keybinds.cancelRebind();
    }

    private Rectangle getSettingRowBounds(int index) {
        int col = (index < 7) ? 0 : 1;
        int row = (index < 7) ? index : (index - 7);
        int rx = innerX + col * (colW + colGap);
        int ry = contentTop + row * 54;
        return new Rectangle(rx, ry, colW, 44);
    }

    private Rectangle getSettingToggleBtn(Rectangle row) {
        return new Rectangle(row.x + row.width - 114, row.y + 8, 102, 28);
    }

    private Rectangle getSettingPrevBtn(Rectangle row) {
        return new Rectangle(row.x + row.width - 196, row.y + 8, 28, 28);
    }

    private Rectangle getSettingNextBtn(Rectangle row) {
        return new Rectangle(row.x + row.width - 38, row.y + 8, 28, 28);
    }

    private Rectangle getActionRowBounds(int index) {
        int col = (index < 8) ? 0 : 1;
        int row = (index < 8) ? index : (index - 8);
        int rx = innerX + col * (colW + colGap);
        int ry = contentTop + row * 46;
        return new Rectangle(rx, ry, colW, 40);
    }

    private Rectangle getPrimaryKeyBtn(Rectangle row) {
        return new Rectangle(row.x + row.width - 208, row.y + 6, 96, 28);
    }

    private Rectangle getSecondaryKeyBtn(Rectangle row) {
        return new Rectangle(row.x + row.width - 104, row.y + 6, 96, 28);
    }

    // =========================================================================
    // RENDERIZADO
    // =========================================================================
    public void render(Graphics2D g, double animTime) {
        if (!open) return;
        updateLayout();

        boolean hc = settings.isHighContrastCards();
        Color gold = settings.applyColorblindFilter(new Color(255, 214, 64));
        Color cyan = settings.applyColorblindFilter(new Color(70, 240, 255));
        Color green = settings.applyColorblindFilter(new Color(90, 255, 160));
        Color red = settings.applyColorblindFilter(new Color(255, 105, 120));

        g.setColor(new Color(6, 6, 14, 224));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Panel principal
        g.setColor(hc ? new Color(14, 13, 22) : new Color(22, 19, 36));
        g.fillRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 16, 16);
        g.setColor(cyan);
        g.setStroke(new BasicStroke(hc ? 3f : 2f));
        g.drawRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 16, 16);
        g.setStroke(new BasicStroke(1f));

        // Título y botón cerrar
        g.setFont(new Font("Monospaced", Font.BOLD, 24));
        g.setColor(cyan);
        String title = "AJUSTES Y CONTROLES";
        FontMetrics tfm = g.getFontMetrics();
        g.drawString(title, panelRect.x + (panelRect.width - tfm.stringWidth(title)) / 2, panelRect.y + 34);
        drawBtn(g, closeXBtn, "X", new Color(56, 30, 42), red, 14, false);

        // Pestañas y ayuda contextual
        drawBtn(g, tabGeneralBtn, "[1] AJUSTES",
            tab == Tab.GENERAL ? new Color(34, 62, 86) : new Color(30, 28, 48),
            tab == Tab.GENERAL ? cyan : new Color(86, 94, 134), 12, tab == Tab.GENERAL);
        drawBtn(g, tabControlsBtn, "[2] CONTROLES",
            tab == Tab.CONTROLS ? new Color(56, 42, 86) : new Color(30, 28, 48),
            tab == Tab.CONTROLS ? gold : new Color(86, 94, 134), 12, tab == Tab.CONTROLS);

        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(new Color(175, 185, 215));
        String hint = (tab == Tab.GENERAL)
            ? "Clic o ◄/► para cambiar  •  Guardado automático"
            : "Col. 1: Principal  •  Col. 2: Secundaria  •  ESC cancela";
        FontMetrics hfm = g.getFontMetrics();
        g.drawString(hint, panelRect.x + panelRect.width - 18 - hfm.stringWidth(hint), panelRect.y + 70);

        if (tab == Tab.GENERAL) {
            renderGeneralTab(g, hc, gold, cyan, green, red);
        } else {
            renderControlsTab(g, animTime, hc, gold, cyan);
        }

        // Franja de estado / reasignación
        int fbY = panelRect.y + 471;
        String statusText = "";
        Color statusCol = feedbackColor;
        if (keybinds.isRebinding()) {
            Action target = keybinds.getRebindingAction();
            String slot = keybinds.isRebindingSecondary() ? "secundaria" : "principal";
            statusText = "Pulsa una tecla para [" + target.label + "] (" + slot
                + ")  •  ESC cancela" + (keybinds.isRebindingSecondary() ? "  •  RETRO quita tecla" : "");
            statusCol = gold;
        } else if (feedbackTimer > 0 && !feedback.isEmpty()) {
            statusText = feedback;
        }

        if (!statusText.isEmpty()) {
            g.setColor(new Color(14, 12, 26, 220));
            g.fillRoundRect(innerX, fbY, innerW, 24, 6, 6);
            g.setColor(statusCol);
            g.setFont(new Font("Monospaced", Font.BOLD, 12));
            FontMetrics fm = g.getFontMetrics();
            g.drawString(truncate(fm, statusText, innerW - 18),
                innerX + Math.max(8, (innerW - fm.stringWidth(statusText)) / 2), fbY + 16);
        }

        // Pie
        String resetLabel = confirmReset
            ? "¿CONFIRMAR RESTAURAR?"
            : (tab == Tab.GENERAL ? "RESTAURAR AJUSTES" : "RESTAURAR CONTROLES");
        drawBtn(g, resetBtn, resetLabel,
            confirmReset ? new Color(110, 32, 42) : new Color(46, 30, 44),
            confirmReset ? gold : red, 12, confirmReset);
        drawBtn(g, closeBtn, "CERRAR [ESC]", new Color(48, 42, 68), new Color(195, 200, 225), 13, false);
    }

    private void renderGeneralTab(Graphics2D g, boolean hc, Color gold, Color cyan, Color green, Color red) {
        SettingId[] ids = SettingId.values();
        for (int i = 0; i < ids.length; i++) {
            SettingId id = ids[i];
            Rectangle row = getSettingRowBounds(i);
            boolean selected = (i == selectedSettingIdx);
            boolean dimmed = (id == SettingId.SHAKE_INTENSITY && !settings.isScreenShakeEnabled());

            g.setColor(selected
                ? (hc ? new Color(34, 46, 68) : new Color(38, 36, 68))
                : (hc ? new Color(18, 16, 28) : new Color(28, 24, 46)));
            g.fillRoundRect(row.x, row.y, row.width, row.height, 8, 8);
            g.setColor(selected ? cyan : new Color(68, 74, 108));
            g.setStroke(new BasicStroke(selected ? 2f : 1f));
            g.drawRoundRect(row.x, row.y, row.width, row.height, 8, 8);
            g.setStroke(new BasicStroke(1f));

            g.setFont(new Font("Monospaced", Font.BOLD, 12));
            g.setColor(dimmed ? Color.GRAY : Color.WHITE);
            String val = settings.getDisplayValue(id);

            if (isToggleSetting(id)) {
                g.drawString(truncate(g.getFontMetrics(), id.label, row.width - 138), row.x + 12, row.y + 27);
                boolean isOn = "ON".equals(val);
                drawBtn(g, getSettingToggleBtn(row), val,
                    isOn ? new Color(32, 92, 64) : new Color(56, 30, 42),
                    isOn ? green : red, 12, false);
            } else {
                g.drawString(truncate(g.getFontMetrics(), id.label, row.width - 214), row.x + 12, row.y + 27);
                Rectangle prev = getSettingPrevBtn(row);
                Rectangle next = getSettingNextBtn(row);
                drawBtn(g, prev, "◄", new Color(34, 32, 56), dimmed ? Color.DARK_GRAY : cyan, 11, false);

                Rectangle valBox = new Rectangle(prev.x + prev.width + 2, row.y + 8, 126, 28);
                g.setColor(new Color(14, 12, 24));
                g.fillRoundRect(valBox.x, valBox.y, valBox.width, valBox.height, 6, 6);
                g.setColor(dimmed ? new Color(65, 65, 82) : new Color(84, 92, 128));
                g.drawRoundRect(valBox.x, valBox.y, valBox.width, valBox.height, 6, 6);
                g.setFont(new Font("Monospaced", Font.BOLD, 11));
                g.setColor(dimmed ? Color.GRAY : gold);
                FontMetrics vfm = g.getFontMetrics();
                g.drawString(val, valBox.x + (valBox.width - vfm.stringWidth(val)) / 2, valBox.y + 18);

                drawBtn(g, next, "►", new Color(34, 32, 56), dimmed ? Color.DARK_GRAY : cyan, 11, false);
            }
        }
    }

    private void renderControlsTab(Graphics2D g, double animTime, boolean hc, Color gold, Color cyan) {
        Action[] actions = Action.values();
        boolean pulse = ((int) (animTime * 4) % 2 == 0);

        for (int i = 0; i < actions.length; i++) {
            Action act = actions[i];
            Rectangle row = getActionRowBounds(i);
            boolean selected = (i == selectedActionIdx);

            g.setColor(selected
                ? (hc ? new Color(34, 46, 68) : new Color(38, 36, 68))
                : (hc ? new Color(18, 16, 28) : new Color(28, 24, 46)));
            g.fillRoundRect(row.x, row.y, row.width, row.height, 8, 8);
            g.setColor(selected ? gold : new Color(68, 74, 108));
            g.setStroke(new BasicStroke(selected ? 2f : 1f));
            g.drawRoundRect(row.x, row.y, row.width, row.height, 8, 8);
            g.setStroke(new BasicStroke(1f));

            g.setFont(new Font("Monospaced", Font.BOLD, 12));
            g.setColor(Color.WHITE);
            g.drawString(truncate(g.getFontMetrics(), act.label, row.width - 224), row.x + 10, row.y + 17);

            g.setFont(new Font("Monospaced", Font.PLAIN, 10));
            g.setColor(contextColor(act.context, cyan, gold));
            g.drawString("Contexto: " + contextLabel(act.context), row.x + 10, row.y + 32);

            boolean waitingPri = keybinds.isRebinding()
                && keybinds.getRebindingAction() == act && !keybinds.isRebindingSecondary();
            boolean waitingSec = keybinds.isRebinding()
                && keybinds.getRebindingAction() == act && keybinds.isRebindingSecondary();

            String priTxt = waitingPri ? (pulse ? "PULSA..." : "...") : KeybindManager.getKeyLabel(keybinds.getPrimary(act));
            String secTxt = waitingSec ? (pulse ? "PULSA..." : "...") : KeybindManager.getKeyLabel(keybinds.getSecondary(act));

            drawBtn(g, getPrimaryKeyBtn(row), priTxt,
                waitingPri ? new Color(96, 74, 20) : new Color(26, 28, 48),
                waitingPri ? gold : cyan, 11, waitingPri);
            drawBtn(g, getSecondaryKeyBtn(row), secTxt,
                waitingSec ? new Color(96, 74, 20) : new Color(24, 24, 42),
                waitingSec ? gold : new Color(110, 120, 160), 11, waitingSec);
        }
    }

    private void drawBtn(Graphics2D g, Rectangle r, String label, Color bg, Color border,
                         int fontSize, boolean active) {
        boolean hover = r.contains(mouseX, mouseY);
        g.setColor(hover ? bg.brighter() : bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setColor(border);
        g.setStroke(new BasicStroke((hover || active) ? 2.5f : 1.5f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g.setStroke(new BasicStroke(1f));
        g.setFont(new Font("Monospaced", Font.BOLD, fontSize));
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        int tx = r.x + (r.width - fm.stringWidth(label)) / 2;
        int ty = r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent();
        g.drawString(label, tx, ty);
    }

    private static boolean isToggleSetting(SettingId id) {
        return id != SettingId.SFX_VOLUME
            && id != SettingId.SHAKE_INTENSITY
            && id != SettingId.COLORBLIND_MODE
            && id != SettingId.TARGET_FPS;
    }

    private static String contextLabel(Context c) {
        switch (c) {
            case GAMEPLAY: return "Juego";
            case MENU:     return "Menú";
            default:       return "Global";
        }
    }

    private static Color contextColor(Context c, Color cyan, Color gold) {
        switch (c) {
            case GAMEPLAY: return cyan;
            case MENU:     return gold;
            default:       return new Color(190, 165, 255);
        }
    }

    private static String truncate(FontMetrics fm, String text, int maxW) {
        if (text == null) return "";
        if (maxW <= 12 || fm.stringWidth(text) <= maxW) return text;
        String dots = "…";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end) + dots) > maxW) end--;
        return (end == 0) ? "" : text.substring(0, end) + dots;
    }
}