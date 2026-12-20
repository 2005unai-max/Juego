package cryptclimber.ui;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.core.Assets;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Properties;

public class BestiaryOverlay {

    private static final String BESTIARY_FILE = "crypt_climber_bestiary.txt";
    private static final int MIN_PREVIEW_FLOOR = 1;
    private static final int MAX_PREVIEW_FLOOR = 30;

    private static class Entry {
        final int enemyType;
        final String name;
        final String role;
        final String spawnText;
        final String behavior;
        final String drops;
        final int baseHp;
        final int speed;
        final int contactDmg;
        final int orbDmg;
        final int drawW;
        final int drawH;
        final Color accent;

        Entry(int enemyType, String name, String role, String spawnText, String behavior,
              String drops, int baseHp, int speed, int contactDmg, int orbDmg,
              int drawW, int drawH, Color accent) {
            this.enemyType = enemyType;
            this.name = name;
            this.role = role;
            this.spawnText = spawnText;
            this.behavior = behavior;
            this.drops = drops;
            this.baseHp = baseHp;
            this.speed = speed;
            this.contactDmg = contactDmg;
            this.orbDmg = orbDmg;
            this.drawW = drawW;
            this.drawH = drawH;
            this.accent = accent;
        }
    }

    private static final Entry[] ENTRIES = {
        new Entry(
            0, "Slime de la Cripta", "Saltador básico",
            "Desde Piso 1 (pisos normales)",
            "Salta a intervalos cortos hacia tu posición y frena al tocar suelo. Frena sus rebotes manteniendo la distancia o con el giro 360°.",
            "2–4 monedas · 12% prob. poción",
            44, 78, 15, 0, 34, 30, new Color(92, 232, 112)
        ),
        new Entry(
            1, "Esqueleto Guerrero", "Perseguidor ágil",
            "Desde Piso 1 (pisos normales)",
            "Avanza de forma constante hacia ti y salta cuando quedas por encima en una plataforma. Aprovecha los descensos con S/↓ para esquivarlo.",
            "2–4 monedas · 12% prob. poción",
            58, 105, 15, 0, 30, 38, new Color(210, 218, 236)
        ),
        new Entry(
            2, "Murciélago Sombrío", "Acechador volador",
            "Desde Piso 1 (pisos normales)",
            "Ignora gravedad y plataformas, planeando en zigzag directo hacia ti. Es frágil pero rápido: el dash o la ballesta lo cortan en seco.",
            "2–4 monedas · 12% prob. poción",
            36, 125, 15, 0, 32, 26, new Color(165, 130, 255)
        ),
        new Entry(
            4, "Mago Arcano", "Tirador a distancia",
            "Desde Piso 2 (pisos normales)",
            "Mantiene distancia media (retrocede si te acercas) y lanza orbes arcanos dirigidos cada ~2.5s. Atraviesa el orbe con dash para cerrarle el paso.",
            "2–4 monedas · 12% prob. poción",
            48, 82, 15, 14, 32, 38, new Color(175, 90, 255)
        ),
        new Entry(
            3, "Rey Demonio", "Jefe de cripta",
            "Cada 3 pisos (3, 6, 9, ...)",
            "Salta hacia ti mientras desata abanicos de 5 orbes ígneos cada ~1.85s. Mide bien el dash en el aire y aprovecha los descansos entre saltos.",
            "14 monedas · 2 pociones garantizadas",
            230, 115, 22, 18, 56, 56, new Color(255, 80, 95)
        )
    };

    private final int[] killsByType = new int[5];

    private final Rectangle panelRect     = new Rectangle(80, 44, 840, 552);
    private final Rectangle[] rowRects    = new Rectangle[ENTRIES.length];
    private final Rectangle detailRect    = new Rectangle(366, 126, 528, 388);
    private final Rectangle floorMinusBtn = new Rectangle(624, 226, 36, 30);
    private final Rectangle floorPlusBtn  = new Rectangle(770, 226, 36, 30);
    private final Rectangle closeBtn      = new Rectangle(694, 536, 200, 40);

    private int selectedIdx = 0;
    private int previewFloor = 1;

    public BestiaryOverlay() {
        for (int i = 0; i < ENTRIES.length; i++) {
            rowRects[i] = new Rectangle(106, 126 + i * 78, 238, 68);
        }
    }

    public void load() {
        File f = new File(BESTIARY_FILE);
        if (!f.exists()) return;
        Properties p = new Properties();
        try (FileInputStream in = new FileInputStream(f)) {
            p.load(in);
            for (int t = 0; t < killsByType.length; t++) {
                killsByType[t] = Math.max(0, parseIntSafe(p.getProperty("kills_" + t), 0));
            }
        } catch (IOException ignored) {
        }
    }

    public void save() {
        Properties p = new Properties();
        for (int t = 0; t < killsByType.length; t++) {
            p.setProperty("kills_" + t, String.valueOf(killsByType[t]));
        }
        try (FileOutputStream out = new FileOutputStream(BESTIARY_FILE)) {
            p.store(out, "Crypt Climber Bestiary");
        } catch (IOException ignored) {
        }
    }

    /**
     * Registra una baja de enemigo y devuelve true si es la primera vez que se descubre.
     */
    public boolean recordKill(int enemyType) {
        if (enemyType < 0 || enemyType >= killsByType.length) return false;
        boolean newlyDiscovered = (killsByType[enemyType] == 0);
        killsByType[enemyType]++;
        save();
        return newlyDiscovered;
    }

    public String getEnemyName(int enemyType) {
        for (Entry e : ENTRIES) {
            if (e.enemyType == enemyType) return e.name;
        }
        return "Desconocido";
    }

    public int getKills(int enemyType) {
        if (enemyType < 0 || enemyType >= killsByType.length) return 0;
        return killsByType[enemyType];
    }

    public int getDiscoveredCount() {
        int count = 0;
        for (Entry e : ENTRIES) {
            if (killsByType[e.enemyType] > 0) count++;
        }
        return count;
    }

    public int getTotalTrackedKills() {
        int sum = 0;
        for (Entry e : ENTRIES) {
            sum += killsByType[e.enemyType];
        }
        return sum;
    }

    public void open(int currentFloor) {
        previewFloor = Math.max(MIN_PREVIEW_FLOOR, Math.min(MAX_PREVIEW_FLOOR, currentFloor));
        if (selectedIdx < 0 || selectedIdx >= ENTRIES.length) selectedIdx = 0;
    }

    public boolean handleKey(int keyCode) {
        if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_B) {
            return true;
        }
        if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_W) {
            selectedIdx = (selectedIdx - 1 + ENTRIES.length) % ENTRIES.length;
        } else if (keyCode == KeyEvent.VK_DOWN || keyCode == KeyEvent.VK_S) {
            selectedIdx = (selectedIdx + 1) % ENTRIES.length;
        } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
            previewFloor = Math.max(MIN_PREVIEW_FLOOR, previewFloor - 1);
        } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
            previewFloor = Math.min(MAX_PREVIEW_FLOOR, previewFloor + 1);
        }
        return false;
    }

    public boolean handleClick(Point pt) {
        if (closeBtn.contains(pt) || !panelRect.contains(pt)) {
            return true;
        }
        for (int i = 0; i < rowRects.length; i++) {
            if (rowRects[i].contains(pt)) {
                selectedIdx = i;
                return false;
            }
        }
        if (floorMinusBtn.contains(pt)) {
            previewFloor = Math.max(MIN_PREVIEW_FLOOR, previewFloor - 1);
        } else if (floorPlusBtn.contains(pt)) {
            previewFloor = Math.min(MAX_PREVIEW_FLOOR, previewFloor + 1);
        }
        return false;
    }

    public void render(Graphics2D g, Assets assets, Point mousePos, double animTime) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Fondo atenuado
        g.setColor(new Color(8, 7, 16, 224));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Panel principal
        g.setColor(new Color(22, 19, 36));
        g.fillRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 18, 18);
        g.setColor(new Color(115, 225, 255));
        g.setStroke(new BasicStroke(2.5f));
        g.drawRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 18, 18);
        g.setStroke(new BasicStroke(1f));

        // Cabecera
        g.setFont(new Font("Monospaced", Font.BOLD, 28));
        g.setColor(new Color(115, 225, 255));
        drawCentered(g, "BESTIARIO DE LA CRIPTA", panelRect.y + 38);

        g.setFont(new Font("Monospaced", Font.PLAIN, 13));
        g.setColor(new Color(185, 195, 220));
        drawCentered(g, "Registro de criaturas y escalado real por piso (+22% HP por piso)", panelRect.y + 62);

        int frame2 = (int) (animTime * 4) % 2;

        // Lista izquierda de enemigos
        for (int i = 0; i < ENTRIES.length; i++) {
            drawListRow(g, assets, ENTRIES[i], rowRects[i], i == selectedIdx,
                mousePos != null && rowRects[i].contains(mousePos), frame2);
        }

        // Ficha derecha detallada
        drawDetailPanel(g, assets, ENTRIES[selectedIdx], mousePos, frame2, animTime);

        // Pie inferior
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.setColor(new Color(255, 214, 64));
        g.drawString("Descubiertos: " + getDiscoveredCount() + " / " + ENTRIES.length
            + "   •   Bajas en bestiario: " + getTotalTrackedKills(), 106, 553);

        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(new Color(165, 175, 200));
        g.drawString("W/S o ↑/↓: cambiar criatura   •   A/D o ←/→: simular piso", 106, 571);

        drawButton(g, mousePos, closeBtn, "[ESC / B] CERRAR", true,
            new Color(74, 42, 56), new Color(255, 130, 145), 14);
    }

    private void drawListRow(Graphics2D g, Assets assets, Entry e, Rectangle r,
                             boolean selected, boolean hover, int frame2) {
        int kills = killsByType[e.enemyType];
        boolean discovered = kills > 0;

        Color bg = selected
            ? new Color(36, 38, 64)
            : (hover ? new Color(30, 28, 50) : new Color(18, 16, 28));
        Color border = selected ? e.accent : (hover ? new Color(125, 135, 170) : new Color(64, 68, 94));

        g.setColor(bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        g.setColor(border);
        g.setStroke(new BasicStroke(selected ? 2.6f : 1.5f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        g.setStroke(new BasicStroke(1f));

        // Mini recuadro de sprite
        int bx = r.x + 10, by = r.y + 10, bs = 48;
        g.setColor(new Color(12, 10, 22));
        g.fillRoundRect(bx, by, bs, bs, 8, 8);
        g.setColor(discovered ? e.accent : new Color(62, 66, 90));
        g.drawRoundRect(bx, by, bs, bs, 8, 8);

        if (discovered) {
            drawScaledSprite(g, getSprite(assets, e, frame2), e, bx + 6, by + 6, bs - 12, bs - 12);
        } else {
            g.setFont(new Font("Monospaced", Font.BOLD, 22));
            g.setColor(new Color(95, 100, 125));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("?", bx + (bs - fm.stringWidth("?")) / 2,
                by + (bs - fm.getHeight()) / 2 + fm.getAscent());
        }

        // Texto de fila
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.setColor(discovered ? (selected ? e.accent : Color.WHITE) : new Color(145, 150, 175));
        g.drawString(discovered ? e.name : "Criatura ???", r.x + 68, r.y + 29);

        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(discovered ? new Color(190, 200, 220) : new Color(112, 116, 140));
        g.drawString(discovered ? ("Abatidos: " + kills) : "Sin avistar aún", r.x + 68, r.y + 49);
    }

    private void drawDetailPanel(Graphics2D g, Assets assets, Entry e, Point mousePos,
                                 int frame2, double animTime) {
        int kills = killsByType[e.enemyType];
        boolean discovered = kills > 0;
        double scale = 1.0 + (previewFloor - 1) * 0.22;

        g.setColor(new Color(18, 16, 30));
        g.fillRoundRect(detailRect.x, detailRect.y, detailRect.width, detailRect.height, 14, 14);
        g.setColor(discovered ? e.accent : new Color(78, 82, 110));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(detailRect.x, detailRect.y, detailRect.width, detailRect.height, 14, 14);
        g.setStroke(new BasicStroke(1f));

        // Escaparate del sprite
        int sx = 388, sy = 148, ss = 116;
        g.setColor(new Color(12, 10, 22));
        g.fillRoundRect(sx, sy, ss, ss, 12, 12);
        if (discovered) {
            int pulse = (int) (Math.sin(animTime * 4) * 14);
            g.setColor(new Color(e.accent.getRed(), e.accent.getGreen(), e.accent.getBlue(), Math.max(20, 40 + pulse)));
            g.fillOval(sx + 10, sy + 10, ss - 20, ss - 20);
            drawScaledSprite(g, getSprite(assets, e, frame2), e, sx + 14, sy + 14, ss - 28, ss - 28);
        } else {
            g.setFont(new Font("Monospaced", Font.BOLD, 54));
            g.setColor(new Color(85, 90, 116));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("?", sx + (ss - fm.stringWidth("?")) / 2,
                sy + (ss - fm.getHeight()) / 2 + fm.getAscent());
        }
        g.setColor(discovered ? e.accent : new Color(68, 72, 98));
        g.drawRoundRect(sx, sy, ss, ss, 12, 12);

        // Nombre, rol y registro
        g.setFont(new Font("Monospaced", Font.BOLD, 21));
        g.setColor(discovered ? e.accent : new Color(165, 172, 196));
        g.drawString(discovered ? e.name : "Criatura Desconocida", 522, 172);

        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(discovered ? Color.WHITE : new Color(125, 130, 155));
        g.drawString(discovered ? ("ROL: " + e.role + "   •   Abatidos: " + kills)
            : "Derrota a esta criatura para desbloquear su ficha", 522, 198);

        // Selector de piso para previsualizar escalado
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(new Color(180, 190, 215));
        g.drawString("ESCALA EN:", 522, 245);

        drawButton(g, mousePos, floorMinusBtn, "-", previewFloor > MIN_PREVIEW_FLOOR,
            new Color(42, 40, 68), new Color(115, 210, 255), 15);

        g.setColor(new Color(28, 26, 46));
        g.fillRoundRect(666, 226, 98, 30, 8, 8);
        g.setColor(new Color(115, 210, 255));
        g.drawRoundRect(666, 226, 98, 30, 8, 8);
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.setColor(Color.WHITE);
        String floorTxt = "Piso " + previewFloor;
        FontMetrics ffm = g.getFontMetrics();
        g.drawString(floorTxt, 666 + (98 - ffm.stringWidth(floorTxt)) / 2, 246);

        drawButton(g, mousePos, floorPlusBtn, "+", previewFloor < MAX_PREVIEW_FLOOR,
            new Color(42, 40, 68), new Color(115, 210, 255), 15);

        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(new Color(255, 214, 64));
        g.drawString(String.format(Locale.US, "x%.2f", scale), 816, 245);

        // Cajas de estadísticas
        int scaledHp = (int) Math.round(e.baseHp * scale);
        drawStatBox(g, 388, 282, 113, 58, "VIDA (HP)",
            discovered ? String.valueOf(scaledHp) : "???", e.accent);
        drawStatBox(g, 511, 282, 113, 58, "VELOCIDAD",
            discovered ? String.valueOf(e.speed) : "???", new Color(115, 225, 255));
        drawStatBox(g, 634, 282, 113, 58, "CONTACTO",
            discovered ? (e.contactDmg + " dmg") : "???", new Color(255, 110, 125));
        String orbText = !discovered ? "???"
            : (e.orbDmg == 0 ? "No usa" : (e.enemyType == 3 ? (e.orbDmg + " x5") : (e.orbDmg + " dmg")));
        drawStatBox(g, 757, 282, 113, 58, "PROYECTIL",
            orbText, new Color(255, 185, 65));

        // Bloque de comportamiento y consejos
        g.setColor(new Color(24, 21, 40));
        g.fillRoundRect(388, 354, 484, 86, 10, 10);
        g.setColor(new Color(70, 74, 104));
        g.drawRoundRect(388, 354, 484, 86, 10, 10);

        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(new Color(145, 220, 255));
        g.drawString("COMPORTAMIENTO Y TÁCTICA", 402, 373);

        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        g.setColor(discovered ? Color.WHITE : new Color(135, 140, 165));
        String body = discovered ? e.behavior
            : "Encuentra y vence a esta criatura en la cripta para revelar sus patrones de ataque y consejos de combate.";
        drawWrappedText(g, body, 402, 394, 456, 17);

        // Aparición y botín
        g.setColor(new Color(24, 21, 40));
        g.fillRoundRect(388, 452, 484, 46, 10, 10);
        g.setColor(new Color(70, 74, 104));
        g.drawRoundRect(388, 452, 484, 46, 10, 10);

        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(new Color(255, 214, 64));
        g.drawString("APARICIÓN: " + (discovered ? e.spawnText : "???"), 402, 471);
        g.setColor(new Color(90, 255, 160));
        g.drawString("BOTÍN:     " + (discovered ? e.drops : "???"), 402, 489);
    }

    private void drawStatBox(Graphics2D g, int x, int y, int w, int h,
                             String label, String value, Color accent) {
        g.setColor(new Color(24, 21, 40));
        g.fillRoundRect(x, y, w, h, 10, 10);
        g.setColor(accent);
        g.drawRoundRect(x, y, w, h, 10, 10);

        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        g.setColor(new Color(180, 190, 215));
        FontMetrics lfm = g.getFontMetrics();
        g.drawString(label, x + (w - lfm.stringWidth(label)) / 2, y + 20);

        g.setFont(new Font("Monospaced", Font.BOLD, 16));
        g.setColor(Color.WHITE);
        FontMetrics vfm = g.getFontMetrics();
        g.drawString(value, x + (w - vfm.stringWidth(value)) / 2, y + 44);
    }

    private BufferedImage getSprite(Assets assets, Entry e, int frame2) {
        if (assets == null) return null;
        if (e.enemyType == 0) return (frame2 == 0) ? assets.slime1 : assets.slime2;
        if (e.enemyType == 1) return (frame2 == 0) ? assets.skelR1 : assets.skelR2;
        if (e.enemyType == 2) return (frame2 == 0) ? assets.bat1 : assets.bat2;
        if (e.enemyType == 4) return (frame2 == 0) ? assets.mageR1 : assets.mageR2;
        return (frame2 == 0) ? assets.bossR1 : assets.bossR2;
    }

    private void drawScaledSprite(Graphics2D g, BufferedImage sp, Entry e,
                                  int boxX, int boxY, int maxW, int maxH) {
        if (sp == null) return;
        double ratio = Math.min(maxW / (double) e.drawW, maxH / (double) e.drawH);
        int dw = Math.max(1, (int) Math.round(e.drawW * ratio));
        int dh = Math.max(1, (int) Math.round(e.drawH * ratio));
        int dx = boxX + (maxW - dw) / 2;
        int dy = boxY + (maxH - dh) / 2;
        g.drawImage(sp, dx, dy, dw, dh, null);
    }

    private void drawButton(Graphics2D g, Point mousePos, Rectangle r, String label,
                            boolean enabled, Color bg, Color border, int fontSize) {
        boolean hover = enabled && mousePos != null && r.contains(mousePos);
        Color fill = !enabled ? new Color(34, 32, 48) : (hover ? bg.brighter() : bg);
        Color line = !enabled ? new Color(75, 78, 102) : border;
        g.setColor(fill);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        g.setColor(line);
        g.setStroke(new BasicStroke(hover ? 2.4f : 1.6f));
        g.drawRoundRect(r.x, r.y, r.width, r.height, 9, 9);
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

    private int parseIntSafe(String val, int fallback) {
        if (val == null) return fallback;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}