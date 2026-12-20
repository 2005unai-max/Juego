package cryptclimber.ui;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.systems.AchievementManager;
import cryptclimber.systems.AchievementManager.Achievement;
import cryptclimber.systems.AchievementManager.Toast;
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
import java.util.List;

public class AchievementsOverlay {

    private static final int PAGE_SIZE = 6; // 2 columnas x 3 filas

    private final Rectangle panelRect = new Rectangle(80, 44, 840, 552);
    private final Rectangle prevBtn   = new Rectangle(106, 538, 120, 40);
    private final Rectangle nextBtn   = new Rectangle(238, 538, 120, 40);
    private final Rectangle closeBtn  = new Rectangle(694, 538, 200, 40);

    private int page = 0;

    public void open() {
        page = 0;
    }

    public boolean handleKey(int keyCode, int totalItems) {
        int totalPages = getTotalPages(totalItems);
        if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_L) {
            return true; // cerrar
        }
        if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
            if (page > 0) page--;
        } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
            if (page < totalPages - 1) page++;
        }
        return false;
    }

    public boolean handleClick(Point pt, int totalItems) {
        int totalPages = getTotalPages(totalItems);
        if (closeBtn.contains(pt) || !panelRect.contains(pt)) {
            return true; // cerrar
        }
        if (prevBtn.contains(pt) && page > 0) {
            page--;
        } else if (nextBtn.contains(pt) && page < totalPages - 1) {
            page++;
        }
        return false;
    }

    public void render(Graphics2D g, AchievementManager mgr, Point mousePos, double animTime) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        List<Achievement> all = mgr.getAll();
        int total = mgr.getTotalCount();
        int unlockedCount = mgr.getUnlockedCount();
        int totalPages = getTotalPages(total);
        if (page >= totalPages) page = Math.max(0, totalPages - 1);

        // Fondo atenuado
        g.setColor(new Color(8, 7, 16, 224));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Panel principal
        g.setColor(new Color(22, 19, 36));
        g.fillRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 18, 18);
        g.setColor(new Color(255, 214, 64));
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 18, 18);
        g.setStroke(new BasicStroke(1f));

        // Título y resumen
        g.setFont(new Font("Monospaced", Font.BOLD, 28));
        g.setColor(new Color(255, 214, 64));
        drawCentered(g, "LOGROS DE LA CRIPTA", panelRect.y + 38);

        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.setColor(new Color(145, 225, 255));
        String stats = "Desbloqueados: " + unlockedCount + " / " + total
            + "   •   Jefes abatidos: " + mgr.getBossKills();
        drawCentered(g, stats, panelRect.y + 62);

        // Barra global de progreso
        int barX = panelRect.x + 26, barY = panelRect.y + 76, barW = panelRect.width - 52, barH = 14;
        g.setColor(new Color(38, 34, 58));
        g.fillRoundRect(barX, barY, barW, barH, 8, 8);
        double pct = (total == 0) ? 0.0 : (unlockedCount / (double) total);
        if (pct > 0) {
            g.setColor(new Color(82, 232, 122));
            g.fillRoundRect(barX, barY, Math.max(12, (int) (barW * pct)), barH, 8, 8);
        }
        g.setColor(new Color(120, 130, 165));
        g.drawRoundRect(barX, barY, barW, barH, 8, 8);

        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(Color.WHITE);
        drawCentered(g, Math.round(pct * 100) + "% completado", barY + 11);

        // Rejilla 2x3 de tarjetas
        int cardW = 382;
        int cardH = 112;
        int gapX = 24;
        int gapY = 16;
        int startX = panelRect.x + 26;
        int startY = 156;
        int startIdx = page * PAGE_SIZE;

        for (int i = 0; i < PAGE_SIZE; i++) {
            int idx = startIdx + i;
            if (idx >= all.size()) break;

            Achievement a = all.get(idx);
            boolean done = mgr.isUnlocked(a.id);

            int col = i % 2;
            int row = i / 2;
            int cx = startX + col * (cardW + gapX);
            int cy = startY + row * (cardH + gapY);

            drawAchievementCard(g, a, done, cx, cy, cardW, cardH, animTime);
        }

        // Navegación inferior
        drawButton(g, mousePos, prevBtn, "< ANTERIOR", page > 0,
            new Color(48, 44, 78), new Color(115, 210, 255), 13);
        drawButton(g, mousePos, nextBtn, "SIGUIENTE >", page < totalPages - 1,
            new Color(48, 44, 78), new Color(115, 210, 255), 13);

        g.setFont(new Font("Monospaced", Font.BOLD, 14));
        g.setColor(new Color(220, 225, 240));
        String pageStr = "Página " + (page + 1) + " / " + totalPages;
        FontMetrics fm = g.getFontMetrics();
        int centerMid = (nextBtn.x + nextBtn.width + closeBtn.x) / 2;
        g.drawString(pageStr, centerMid - fm.stringWidth(pageStr) / 2, 563);

        drawButton(g, mousePos, closeBtn, "[ESC / L] CERRAR", true,
            new Color(74, 42, 56), new Color(255, 130, 145), 14);
    }

    private void drawAchievementCard(Graphics2D g, Achievement a, boolean done,
                                     int x, int y, int w, int h, double animTime) {
        Color border = done ? a.color : new Color(68, 72, 98);
        Color bg = done ? new Color(34, 30, 52) : new Color(18, 16, 28);

        if (done) {
            int pulse = (int) (Math.sin(animTime * 4 + a.title.length()) * 14);
            g.setColor(new Color(a.color.getRed(), a.color.getGreen(), a.color.getBlue(), Math.max(20, 42 + pulse)));
            g.fillRoundRect(x - 3, y - 3, w + 6, h + 6, 15, 15);
        }

        g.setColor(bg);
        g.fillRoundRect(x, y, w, h, 12, 12);
        g.setColor(border);
        g.setStroke(new BasicStroke(done ? 2.4f : 1.5f));
        g.drawRoundRect(x, y, w, h, 12, 12);
        g.setStroke(new BasicStroke(1f));

        // Emblema izquierdo
        int ix = x + 14, iy = y + 30, is = 52;
        g.setColor(done ? new Color(a.color.getRed(), a.color.getGreen(), a.color.getBlue(), 45) : new Color(28, 28, 42));
        g.fillRoundRect(ix, iy, is, is, 10, 10);
        g.setColor(border);
        g.drawRoundRect(ix, iy, is, is, 10, 10);

        g.setFont(new Font("Monospaced", Font.BOLD, 24));
        g.setColor(done ? a.color : new Color(95, 100, 126));
        String sym = done ? "★" : "?";
        FontMetrics sfm = g.getFontMetrics();
        g.drawString(sym, ix + (is - sfm.stringWidth(sym)) / 2, iy + (is - sfm.getHeight()) / 2 + sfm.getAscent());

        // Título y recompensa
        int tx = x + 78;
        g.setFont(new Font("Monospaced", Font.BOLD, 15));
        g.setColor(done ? a.color : new Color(165, 172, 195));
        g.drawString(a.title, tx, y + 29);

        String reward = "+" + a.goldReward + "G";
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        FontMetrics rfm = g.getFontMetrics();
        g.setColor(done ? new Color(255, 214, 64) : new Color(130, 120, 88));
        g.drawString(reward, x + w - rfm.stringWidth(reward) - 14, y + 29);

        // Descripción con ajuste de línea
        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        g.setColor(done ? Color.WHITE : new Color(135, 140, 165));
        drawWrappedText(g, a.desc, tx, y + 52, w - 92, 17);

        // Estado inferior
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(done ? new Color(82, 232, 122) : new Color(112, 116, 142));
        g.drawString(done ? "DESBLOQUEADO" : "BLOQUEADO", tx, y + h - 14);
    }

    public void renderToast(Graphics2D g, AchievementManager mgr) {
        Toast toast = mgr.getActiveToast();
        if (toast == null) return;
        float alpha = Math.max(0f, Math.min(1f, mgr.getToastAlpha()));
        if (alpha <= 0.01f) return;

        Achievement a = toast.achievement;
        int tw = 344;
        int th = 66;
        int tx = (WIDTH - tw) / 2;
        int ty = HEIGHT - th - 48;

        Composite oldComp = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

        g.setColor(new Color(18, 16, 30, 240));
        g.fillRoundRect(tx, ty, tw, th, 12, 12);
        g.setColor(a.color);
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(tx, ty, tw, th, 12, 12);
        g.setStroke(new BasicStroke(1f));

        // Estrella izquierda
        g.setColor(new Color(a.color.getRed(), a.color.getGreen(), a.color.getBlue(), 50));
        g.fillRoundRect(tx + 10, ty + 11, 44, 44, 9, 9);
        g.setFont(new Font("Monospaced", Font.BOLD, 22));
        g.setColor(a.color);
        g.drawString("★", tx + 21, ty + 41);

        // Textos
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(new Color(255, 214, 64));
        g.drawString("¡LOGRO DESBLOQUEADO!  +" + a.goldReward + "G BANCO", tx + 64, ty + 23);

        g.setFont(new Font("Monospaced", Font.BOLD, 14));
        g.setColor(Color.WHITE);
        g.drawString(a.title, tx + 64, ty + 43);

        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(new Color(200, 206, 228));
        g.drawString(a.desc, tx + 64, ty + 58);

        g.setComposite(oldComp);
    }

    private int getTotalPages(int totalItems) {
        return Math.max(1, (totalItems + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private void drawButton(Graphics2D g, Point mousePos, Rectangle r, String label,
                            boolean enabled, Color bg, Color border, int fontSize) {
        boolean hover = enabled && mousePos != null && r.contains(mousePos);
        Color fill = !enabled ? new Color(34, 32, 48) : (hover ? bg.brighter() : bg);
        Color line = !enabled ? new Color(75, 78, 102) : border;
        g.setColor(fill);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setColor(line);
        g.setStroke(new BasicStroke(hover ? 2.5f : 1.8f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
        g.setStroke(new BasicStroke(1f));

        g.setFont(new Font("Monospaced", Font.BOLD, fontSize));
        g.setColor(enabled ? Color.WHITE : new Color(115, 120, 142));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2,
            r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent());
    }

    private void drawWrappedText(Graphics2D g, String text, int x, int y, int maxWidth, int lineHeight) {
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int cy = y;
        for (String w : words) {
            String candidate = (line.length() == 0) ? w : (line + " " + w);
            if (fm.stringWidth(candidate) > maxWidth && line.length() > 0) {
                g.drawString(line.toString(), x, cy);
                line = new StringBuilder(w);
                cy += lineHeight;
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0) {
            g.drawString(line.toString(), x, cy);
        }
    }

    private void drawCentered(Graphics2D g, String text, int y) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (WIDTH - fm.stringWidth(text)) / 2, y);
    }
}