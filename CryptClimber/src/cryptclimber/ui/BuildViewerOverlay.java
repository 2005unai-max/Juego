package cryptclimber.ui;

import static cryptclimber.config.GameConfig.*;
import cryptclimber.config.SettingsManager;
import cryptclimber.model.Player;
import cryptclimber.model.Relic;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BuildViewerOverlay {

    private static final int RELIC_COLS = 2;
    private static final int RELIC_ROWS = 5;
    private static final int RELICS_PER_PAGE = RELIC_COLS * RELIC_ROWS;
    private static final int SYNERGIES_PER_PAGE = 5;

    private enum RightTab {
        RELICS,
        SYNERGIES
    }

    public static final class SynergyEntry {
        public final String tag;
        public final String name;
        public final String summary;
        public final Color color;
        public final boolean active;

        public SynergyEntry(String tag, String name, String summary, Color color, boolean active) {
            this.tag = (tag == null) ? "" : tag;
            this.name = (name == null) ? "" : name;
            this.summary = (summary == null) ? "" : summary;
            this.color = (color == null) ? new Color(115, 220, 255) : color;
            this.active = active;
        }
    }

    /**
     * Contenedor opcional para conectar clase, definitiva, sinergias y maldiciones
     * sin acoplar esta interfaz a clases específicas de systems/ o world/.
     */
    public static final class BuildExtras {
        public String heroClassName = "";
        public String heroPassiveDesc = "";
        public String ultimateName = "";
        public String ultimateStatus = "";
        public final List<SynergyEntry> synergies = new ArrayList<>();
        public final List<String> activeCurses = new ArrayList<>();
    }

    private static final class RelicStack {
        final String name;
        final Rarity rarity;
        final Color color;
        int count = 1;

        RelicStack(String name, Rarity rarity, Color color) {
            this.name = name;
            this.rarity = rarity;
            this.color = color;
        }
    }

    private boolean open = false;
    private RightTab tab = RightTab.RELICS;
    private boolean rarePlusOnly = false;
    private int page = 0;

    private int hoveredSlot = -1;
    private int mouseX = -1, mouseY = -1;

    // Layout dinámico
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeXBtn = new Rectangle();
    private final Rectangle tabRelicsBtn = new Rectangle();
    private final Rectangle tabSynergiesBtn = new Rectangle();
    private final Rectangle filterBtn = new Rectangle();
    private final Rectangle prevPageBtn = new Rectangle();
    private final Rectangle nextPageBtn = new Rectangle();
    private final Rectangle closeBtn = new Rectangle();
    private final Rectangle leftColRect = new Rectangle();
    private final Rectangle rightColRect = new Rectangle();
    private final Rectangle contentRect = new Rectangle();

    public BuildViewerOverlay() {
        updateLayout();
    }

    private void updateLayout() {
        int panelW = Math.min(920, WIDTH - 40);
        int panelH = Math.min(548, HEIGHT - 44);
        int px = (WIDTH - panelW) / 2;
        int py = (HEIGHT - panelH) / 2;
        panelRect.setBounds(px, py, panelW, panelH);

        closeXBtn.setBounds(px + panelW - 44, py + 12, 30, 30);

        int colY = py + 72;
        int colH = panelH - 134;
        int leftW = 356;
        leftColRect.setBounds(px + 20, colY, leftW, colH);

        int rightX = px + 20 + leftW + 18;
        int rightW = panelW - 40 - leftW - 18;
        rightColRect.setBounds(rightX, colY, rightW, colH);

        tabRelicsBtn.setBounds(rightX, colY, 152, 32);
        tabSynergiesBtn.setBounds(rightX + 158, colY, 166, 32);
        filterBtn.setBounds(rightX + rightW - 142, colY, 142, 32);

        contentRect.setBounds(rightX, colY + 42, rightW, colH - 80);

        int pagY = colY + colH - 30;
        prevPageBtn.setBounds(rightX, pagY, 38, 28);
        nextPageBtn.setBounds(rightX + 108, pagY, 38, 28);

        closeBtn.setBounds(px + panelW - 192, py + panelH - 46, 172, 34);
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
        hoveredSlot = -1;
    }

    public void close() {
        open = false;
        hoveredSlot = -1;
    }

    public void toggle() {
        if (open) close();
        else open();
    }

    public boolean handleKeyPress(int keyCode) {
        if (!open) return false;

        if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_TAB) {
            close();
            return true;
        }
        if (keyCode == KeyEvent.VK_1 || keyCode == KeyEvent.VK_Q) {
            tab = RightTab.RELICS;
            page = 0;
            hoveredSlot = -1;
            return true;
        }
        if (keyCode == KeyEvent.VK_2 || keyCode == KeyEvent.VK_E) {
            tab = RightTab.SYNERGIES;
            page = 0;
            hoveredSlot = -1;
            return true;
        }
        if (keyCode == KeyEvent.VK_F && tab == RightTab.RELICS) {
            rarePlusOnly = !rarePlusOnly;
            page = 0;
            hoveredSlot = -1;
            return true;
        }
        if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
            if (page > 0) page--;
            return true;
        }
        if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
            page++;
            return true;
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
        if (tabRelicsBtn.contains(mx, my)) {
            tab = RightTab.RELICS;
            page = 0;
            hoveredSlot = -1;
            return true;
        }
        if (tabSynergiesBtn.contains(mx, my)) {
            tab = RightTab.SYNERGIES;
            page = 0;
            hoveredSlot = -1;
            return true;
        }
        if (tab == RightTab.RELICS && filterBtn.contains(mx, my)) {
            rarePlusOnly = !rarePlusOnly;
            page = 0;
            hoveredSlot = -1;
            return true;
        }
        if (prevPageBtn.contains(mx, my)) {
            if (page > 0) page--;
            return true;
        }
        if (nextPageBtn.contains(mx, my)) {
            page++;
            return true;
        }
        return true;
    }

    public void handleMouseMove(int mx, int my) {
        this.mouseX = mx;
        this.mouseY = my;
        hoveredSlot = -1;
        if (!open) return;
        updateLayout();

        if (tab == RightTab.RELICS) {
            for (int i = 0; i < RELICS_PER_PAGE; i++) {
                if (getRelicCardBounds(i).contains(mx, my)) {
                    hoveredSlot = i;
                    break;
                }
            }
        }
    }

    public boolean handleMouseWheel(int wheelRotation) {
        if (!open) return false;
        if (wheelRotation > 0) page++;
        else if (wheelRotation < 0 && page > 0) page--;
        return true;
    }

    private Rectangle getRelicCardBounds(int slotIndex) {
        int col = slotIndex % RELIC_COLS;
        int row = slotIndex / RELIC_COLS;
        int gapX = 10;
        int gapY = 8;
        int cardW = (contentRect.width - gapX) / RELIC_COLS;
        int cardH = 56;
        return new Rectangle(
            contentRect.x + col * (cardW + gapX),
            contentRect.y + 4 + row * (cardH + gapY),
            cardW,
            cardH
        );
    }

    // =========================================================================
    // RENDERIZADO
    // =========================================================================
    public void render(Graphics2D g, Player p, WeaponType weapon, int floorNum,
                       String modeLabel, String seedCode, BuildExtras extras,
                       double animTime, SettingsManager settings) {
        if (!open || p == null) return;
        updateLayout();

        boolean hc = (settings != null && settings.isHighContrastCards());
        Color gold = tint(new Color(255, 214, 64), settings);
        Color cyan = tint(new Color(70, 240, 255), settings);
        Color green = tint(new Color(90, 255, 160), settings);
        Color red = tint(new Color(255, 105, 120), settings);

        g.setColor(new Color(6, 6, 14, 224));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Panel principal
        g.setColor(hc ? new Color(14, 13, 22) : new Color(22, 19, 36));
        g.fillRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 16, 16);
        g.setColor(cyan);
        g.setStroke(new BasicStroke(hc ? 3f : 2f));
        g.drawRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 16, 16);
        g.setStroke(new BasicStroke(1f));

        // Título y subtítulo
        g.setFont(new Font("Monospaced", Font.BOLD, 24));
        g.setColor(cyan);
        String title = "RESUMEN DE BUILD";
        FontMetrics tfm = g.getFontMetrics();
        g.drawString(title, panelRect.x + (panelRect.width - tfm.stringWidth(title)) / 2, panelRect.y + 34);

        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(new Color(185, 195, 225));
        String mode = (modeLabel == null || modeLabel.isEmpty()) ? "Normal" : modeLabel;
        String seed = (seedCode == null || seedCode.isEmpty()) ? "------" : seedCode;
        String sub = "Piso " + floorNum + "   •   Modo: " + mode + "   •   Semilla: #" + seed;
        FontMetrics sfm = g.getFontMetrics();
        g.drawString(sub, panelRect.x + (panelRect.width - sfm.stringWidth(sub)) / 2, panelRect.y + 56);

        drawBtn(g, closeXBtn, "X", new Color(56, 30, 42), red, 14, false);

        // Columna izquierda: Arma y estadísticas
        drawLeftColumn(g, p, weapon, extras, hc, gold, cyan, green, settings);

        // Columna derecha: Reliquias y sinergias
        drawRightColumn(g, p, extras, animTime, hc, gold, cyan, green, red, settings);

        // Barra inferior: conteo por rareza + cerrar
        drawRaritySummary(g, p, panelRect.x + 20, panelRect.y + panelRect.height - 23, settings);
        drawBtn(g, closeBtn, "CERRAR [TAB/ESC]", new Color(48, 42, 68), new Color(195, 200, 225), 12, false);
    }

    private void drawLeftColumn(Graphics2D g, Player p, WeaponType weapon, BuildExtras extras,
                                boolean hc, Color gold, Color cyan, Color green, SettingsManager settings) {
        int lx = leftColRect.x;
        int ly = leftColRect.y;
        int lw = leftColRect.width;

        // Tarjeta de arma
        Rarity wr = p.getWeaponRarity();
        Color wrCol = tint(wr.color, settings);
        int weaponH = 98;
        g.setColor(hc ? new Color(18, 16, 28) : wr.bg);
        g.fillRoundRect(lx, ly, lw, weaponH, 12, 12);
        g.setColor(wrCol);
        g.setStroke(new BasicStroke(2.2f));
        g.drawRoundRect(lx, ly, lw, weaponH, 12, 12);
        g.setStroke(new BasicStroke(1f));

        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(wrCol);
        g.drawString("ARMA EQUIPADA  •  " + wr.label, lx + 14, ly + 22);
        drawStars(g, lx + lw - 62, ly + 18, wr.stars, wrCol);

        g.setFont(new Font("Monospaced", Font.BOLD, 16));
        g.setColor(Color.WHITE);
        String wName = p.getWeaponFullName(weapon);
        g.drawString(truncate(g.getFontMetrics(), wName, lw - 28), lx + 14, ly + 48);

        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        g.setColor(new Color(210, 218, 238));
        g.drawString("Nv." + p.weaponLevel + "  •  Forjas: " + p.weaponForgeCount
            + "  •  Sig.: " + p.getForgeCost() + "G", lx + 14, ly + 70);

        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(gold);
        String wMode = (weapon == WeaponType.SWORD)
            ? String.format("Espada 360° (%.0f px)", p.swordRange)
            : String.format("Ballesta (%d proy. • perf. %d)", 1 + p.extraProjectiles, p.boltPierce);
        g.drawString(wMode, lx + 14, ly + 88);

        // Caja de estadísticas
        int sy = ly + weaponH + 8;
        int sh = leftColRect.height - weaponH - 8;
        g.setColor(hc ? new Color(18, 16, 28) : new Color(28, 24, 44));
        g.fillRoundRect(lx, sy, lw, sh, 12, 12);
        g.setColor(new Color(86, 94, 134));
        g.drawRoundRect(lx, sy, lw, sh, 12, 12);

        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(gold);
        g.drawString("ESTADÍSTICAS DE PARTIDA", lx + 14, sy + 22);

        String dmgStr = (settings != null)
            ? settings.formatDamage(p.weaponDamage)
            : Long.toString(Math.round(p.weaponDamage));

        int y0 = sy + 46;
        int step = 21;
        drawStatLine(g, lx + 14, y0, lw - 28, "Vida actual",
            String.format("%d / %d HP", (int) Math.ceil(p.hp), (int) p.maxHp), green); y0 += step;
        drawStatLine(g, lx + 14, y0, lw - 28, "Regeneración",
            String.format("+%.2f HP/s", p.hpRegen), green); y0 += step;
        drawStatLine(g, lx + 14, y0, lw - 28, "Daño / Recarga",
            String.format("%s  •  %.2fs", dmgStr, p.attackInterval), Color.WHITE); y0 += step;
        drawStatLine(g, lx + 14, y0, lw - 28, "Crítico",
            String.format("%d%%  (x%.2f)", (int) Math.round(p.critChance * 100), p.critMult), gold); y0 += step;
        drawStatLine(g, lx + 14, y0, lw - 28, "Velocidad / Saltos",
            String.format("%.0f  •  %dx", p.playerSpeed, p.maxJumps), cyan); y0 += step;
        drawStatLine(g, lx + 14, y0, lw - 28, "Dash / Bonus oro",
            String.format("%.2fs  •  +%d%%", p.dashMaxCooldown, (int) Math.round(p.runGoldBonus * 100)), cyan); y0 += step;
        drawStatLine(g, lx + 14, y0, lw - 28, "Oro / Bajas / Combo",
            String.format("%dG • %d • x%d", p.runGold, p.kills, p.runBestCombo), gold);

        int divY = y0 + 12;
        g.setColor(new Color(58, 62, 92));
        g.drawLine(lx + 14, divY, lx + lw - 14, divY);

        int ey = divY + 18;
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(cyan);
        g.drawString("EFECTOS Y ESTADO", lx + 14, ey);
        ey += 16;

        if (extras != null && extras.heroClassName != null && !extras.heroClassName.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.BOLD, 11));
            g.setColor(Color.WHITE);
            String cls = "Clase: " + extras.heroClassName;
            if (extras.heroPassiveDesc != null && !extras.heroPassiveDesc.isEmpty()) {
                cls += " — " + extras.heroPassiveDesc;
            }
            g.drawString(truncate(g.getFontMetrics(), cls, lw - 28), lx + 14, ey);
            ey += 16;
        }
        if (extras != null && extras.ultimateName != null && !extras.ultimateName.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g.setColor(gold);
            String ult = "ULT: " + extras.ultimateName
                + (extras.ultimateStatus == null || extras.ultimateStatus.isEmpty() ? "" : " (" + extras.ultimateStatus + ")");
            g.drawString(truncate(g.getFontMetrics(), ult, lw - 28), lx + 14, ey);
            ey += 18;
        }

        // Pastillas de efectos pasivos activos en Player
        List<String> effects = new ArrayList<>();
        List<Color> effectCols = new ArrayList<>();
        if (p.fireBlade) {
            String burn = (settings != null) ? settings.formatDamage(p.burnDamage) : Long.toString(Math.round(p.burnDamage));
            effects.add("Quemadura " + burn + "/t");
            effectCols.add(tint(new Color(255, 145, 50), settings));
        }
        if (p.lightningDash) {
            effects.add("Dash Rayo " + Math.round(p.lightningDashMult * 100) + "%");
            effectCols.add(cyan);
        }
        if (p.vampirism) {
            effects.add("Vamp +" + Math.round(p.vampHeal) + "/" + p.vampInterval + " bajas");
            effectCols.add(green);
        }
        if (weapon == WeaponType.RANGED && p.boltSpeed > 0) {
            effects.add("Vel. proy. " + Math.round(p.boltSpeed));
            effectCols.add(new Color(180, 195, 235));
        }

        if (effects.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g.setColor(Color.GRAY);
            g.drawString("Sin efectos elementales activos todavía.", lx + 14, ey + 6);
        } else {
            g.setFont(new Font("Monospaced", Font.BOLD, 11));
            FontMetrics fm = g.getFontMetrics();
            int chipX = lx + 14;
            int chipY = ey;
            int maxBottom = sy + sh - 22;
            for (int i = 0; i < effects.size(); i++) {
                String txt = effects.get(i);
                Color ec = effectCols.get(i);
                int cw = fm.stringWidth(txt) + 14;
                if (chipX + cw > lx + lw - 14) {
                    chipX = lx + 14;
                    chipY += 22;
                }
                if (chipY > maxBottom) break;
                g.setColor(new Color(ec.getRed(), ec.getGreen(), ec.getBlue(), 38));
                g.fillRoundRect(chipX, chipY - 12, cw, 18, 6, 6);
                g.setColor(ec);
                g.drawRoundRect(chipX, chipY - 12, cw, 18, 6, 6);
                g.drawString(txt, chipX + 7, chipY + 1);
                chipX += cw + 6;
            }
        }
    }

    private void drawRightColumn(Graphics2D g, Player p, BuildExtras extras, double animTime,
                                 boolean hc, Color gold, Color cyan, Color green, Color red,
                                 SettingsManager settings) {
        int extraCount = (extras == null) ? 0 : (extras.synergies.size() + extras.activeCurses.size());

        drawBtn(g, tabRelicsBtn, "RELIQUIAS (" + p.activeRelics.size() + ")",
            tab == RightTab.RELICS ? new Color(34, 62, 86) : new Color(30, 28, 48),
            tab == RightTab.RELICS ? cyan : new Color(86, 94, 134), 12, tab == RightTab.RELICS);

        drawBtn(g, tabSynergiesBtn, "SINERGIAS (" + extraCount + ")",
            tab == RightTab.SYNERGIES ? new Color(56, 40, 86) : new Color(30, 28, 48),
            tab == RightTab.SYNERGIES ? gold : new Color(86, 94, 134), 12, tab == RightTab.SYNERGIES);

        if (tab == RightTab.RELICS) {
            drawBtn(g, filterBtn, rarePlusOnly ? "[F] RARA+" : "[F] TODAS",
                rarePlusOnly ? new Color(54, 42, 86) : new Color(30, 28, 48),
                rarePlusOnly ? tint(Rarity.RARE.color, settings) : new Color(110, 120, 160), 11, rarePlusOnly);
        }

        int totalPages = 1;
        String hoverInfo = "";

        if (tab == RightTab.RELICS) {
            List<RelicStack> stacks = buildRelicStacks(p);
            totalPages = Math.max(1, (stacks.size() + RELICS_PER_PAGE - 1) / RELICS_PER_PAGE);
            if (page >= totalPages) page = totalPages - 1;

            if (stacks.isEmpty()) {
                drawEmptyRightBox(g, hc,
                    p.activeRelics.isEmpty()
                        ? "Todavía no has recogido reliquias en esta partida."
                        : "No hay reliquias Raras o superiores todavía.",
                    "Usa el Altar al completar un piso para añadir reliquias a tu build.");
            } else {
                int start = page * RELICS_PER_PAGE;
                for (int i = 0; i < RELICS_PER_PAGE; i++) {
                    int idx = start + i;
                    if (idx >= stacks.size()) break;
                    RelicStack st = stacks.get(idx);
                    Rectangle card = getRelicCardBounds(i);
                    boolean hover = (i == hoveredSlot);
                    Color rc = tint(st.rarity.color, settings);

                    g.setColor(hc ? new Color(18, 16, 28) : (hover ? st.rarity.bg.brighter() : st.rarity.bg));
                    g.fillRoundRect(card.x, card.y, card.width, card.height, 10, 10);
                    g.setColor(rc);
                    g.setStroke(new BasicStroke(hover ? 2.5f : 1.6f));
                    g.drawRoundRect(card.x, card.y, card.width, card.height, 10, 10);
                    g.setStroke(new BasicStroke(1f));

                    // Gema / icono de rareza
                    g.setColor(new Color(14, 12, 24, 185));
                    g.fillRoundRect(card.x + 8, card.y + 10, 36, 36, 8, 8);
                    g.setColor(tint(st.color, settings));
                    g.fillOval(card.x + 17, card.y + 19, 18, 18);
                    g.setColor(Color.WHITE);
                    g.drawOval(card.x + 17, card.y + 19, 18, 18);

                    g.setFont(new Font("Monospaced", Font.BOLD, 12));
                    g.setColor(st.rarity == Rarity.COMMON ? Color.WHITE : rc);
                    int textW = card.width - (st.count > 1 ? 92 : 56);
                    g.drawString(truncate(g.getFontMetrics(), st.name, textW), card.x + 52, card.y + 24);

                    g.setFont(new Font("Monospaced", Font.PLAIN, 10));
                    g.setColor(new Color(195, 204, 228));
                    g.drawString(st.rarity.label + String.format(" • x%.2f", st.rarity.mult), card.x + 52, card.y + 42);

                    if (st.count > 1) {
                        g.setFont(new Font("Monospaced", Font.BOLD, 13));
                        g.setColor(gold);
                        String cnt = "x" + st.count;
                        FontMetrics cfm = g.getFontMetrics();
                        g.drawString(cnt, card.x + card.width - cfm.stringWidth(cnt) - 10, card.y + 33);
                    }

                    if (hover) {
                        hoverInfo = st.name + " [" + st.rarity.label + "] x" + st.count;
                    }
                }
            }
        } else {
            List<SynergyEntry> combined = new ArrayList<>();
            if (extras != null) {
                combined.addAll(extras.synergies);
                for (String curse : extras.activeCurses) {
                    if (curse == null || curse.trim().isEmpty()) continue;
                    combined.add(new SynergyEntry("MALD.", curse, "Modificador activo de sala especial", red, true));
                }
            }
            totalPages = Math.max(1, (combined.size() + SYNERGIES_PER_PAGE - 1) / SYNERGIES_PER_PAGE);
            if (page >= totalPages) page = totalPages - 1;

            if (combined.isEmpty()) {
                drawEmptyRightBox(g, hc,
                    "No hay sinergias ni maldiciones activas registradas.",
                    "Conecta BuildExtras desde GamePanel para listarlas en esta pestaña.");
            } else {
                int start = page * SYNERGIES_PER_PAGE;
                int cardH = 56;
                int gapY = 8;
                for (int i = 0; i < SYNERGIES_PER_PAGE; i++) {
                    int idx = start + i;
                    if (idx >= combined.size()) break;
                    SynergyEntry se = combined.get(idx);
                    int cy = contentRect.y + 4 + i * (cardH + gapY);
                    Color sc = tint(se.color, settings);

                    g.setColor(hc ? new Color(18, 16, 28) : new Color(28, 24, 46));
                    g.fillRoundRect(contentRect.x, cy, contentRect.width, cardH, 10, 10);
                    g.setColor(se.active ? sc : new Color(75, 80, 110));
                    g.setStroke(new BasicStroke(se.active ? 2f : 1.2f));
                    g.drawRoundRect(contentRect.x, cy, contentRect.width, cardH, 10, 10);
                    g.setStroke(new BasicStroke(1f));

                    g.setFont(new Font("Monospaced", Font.BOLD, 12));
                    g.setColor(se.active ? sc : Color.LIGHT_GRAY);
                    String head = (se.tag.isEmpty() ? "" : "[" + se.tag + "] ") + se.name;
                    g.drawString(truncate(g.getFontMetrics(), head, contentRect.width - 108), contentRect.x + 12, cy + 23);

                    g.setFont(new Font("Monospaced", Font.BOLD, 10));
                    g.setColor(se.active ? green : Color.GRAY);
                    String stLabel = se.active ? "ACTIVA" : "PARCIAL";
                    FontMetrics stfm = g.getFontMetrics();
                    g.drawString(stLabel, contentRect.x + contentRect.width - stfm.stringWidth(stLabel) - 12, cy + 23);

                    g.setFont(new Font("Monospaced", Font.PLAIN, 11));
                    g.setColor(new Color(205, 212, 232));
                    g.drawString(truncate(g.getFontMetrics(), se.summary, contentRect.width - 24), contentRect.x + 12, cy + 43);
                }
            }
        }

        // Paginación derecha
        drawBtn(g, prevPageBtn, "◄", page > 0 ? new Color(38, 34, 62) : new Color(28, 26, 38),
            page > 0 ? cyan : Color.DARK_GRAY, 12, false);
        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(Color.WHITE);
        String pTxt = (page + 1) + " / " + totalPages;
        FontMetrics pfm = g.getFontMetrics();
        g.drawString(pTxt, prevPageBtn.x + prevPageBtn.width + (nextPageBtn.x - (prevPageBtn.x + prevPageBtn.width) - pfm.stringWidth(pTxt)) / 2,
            prevPageBtn.y + 19);
        drawBtn(g, nextPageBtn, "►", page + 1 < totalPages ? new Color(38, 34, 62) : new Color(28, 26, 38),
            page + 1 < totalPages ? cyan : Color.DARK_GRAY, 12, false);

        if (!hoverInfo.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g.setColor(new Color(210, 220, 245));
            int hx = nextPageBtn.x + nextPageBtn.width + 14;
            int maxW = (rightColRect.x + rightColRect.width) - hx;
            g.drawString(truncate(g.getFontMetrics(), hoverInfo, maxW), hx, prevPageBtn.y + 19);
        }
    }

    private void drawEmptyRightBox(Graphics2D g, boolean hc, String line1, String line2) {
        g.setColor(hc ? new Color(18, 16, 28) : new Color(28, 24, 44));
        g.fillRoundRect(contentRect.x, contentRect.y + 4, contentRect.width, 130, 10, 10);
        g.setColor(new Color(66, 72, 106));
        g.drawRoundRect(contentRect.x, contentRect.y + 4, contentRect.width, 130, 10, 10);
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        g.setColor(new Color(180, 190, 220));
        g.drawString(truncate(g.getFontMetrics(), line1, contentRect.width - 28), contentRect.x + 14, contentRect.y + 58);
        g.setFont(new Font("Monospaced", Font.PLAIN, 11));
        g.setColor(new Color(130, 140, 175));
        g.drawString(truncate(g.getFontMetrics(), line2, contentRect.width - 28), contentRect.x + 14, contentRect.y + 84);
    }

    private void drawRaritySummary(Graphics2D g, Player p, int x, int baselineY, SettingsManager settings) {
        Rarity[] vals = Rarity.values();
        int[] counts = new int[vals.length];
        for (Relic.Badge rb : p.activeRelics) {
            if (rb != null && rb.rarity != null) {
                counts[rb.rarity.ordinal()]++;
            }
        }
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        FontMetrics fm = g.getFontMetrics();
        int cx = x;
        for (int i = 0; i < vals.length; i++) {
            Color rc = tint(vals[i].color, settings);
            g.setColor(rc);
            g.fillRect(cx, baselineY - 9, 10, 10);
            String txt = vals[i].tag + ":" + counts[i];
            g.setColor(counts[i] > 0 ? rc : new Color(115, 120, 145));
            g.drawString(txt, cx + 14, baselineY);
            cx += fm.stringWidth(txt) + 30;
        }
    }

    private List<RelicStack> buildRelicStacks(Player p) {
        Map<String, RelicStack> map = new LinkedHashMap<>();
        for (Relic.Badge rb : p.activeRelics) {
            if (rb == null || rb.rarity == null) continue;
            if (rarePlusOnly && rb.rarity.ordinal() < Rarity.RARE.ordinal()) continue;
            String key = rb.rarity.ordinal() + "|" + rb.name;
            RelicStack existing = map.get(key);
            if (existing != null) existing.count++;
            else map.put(key, new RelicStack(rb.name, rb.rarity, rb.color == null ? rb.rarity.color : rb.color));
        }
        return new ArrayList<>(map.values());
    }

    private void drawStatLine(Graphics2D g, int x, int y, int w, String label, String value, Color valCol) {
        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        g.setColor(new Color(175, 185, 212));
        g.drawString(label, x, y);
        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(valCol);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(value, x + w - fm.stringWidth(value), y);
    }

    private void drawStars(Graphics2D g, int startX, int cy, int filled, Color fillCol) {
        for (int i = 0; i < 5; i++) {
            int cx = startX + i * 12;
            g.setColor(i < filled ? fillCol : new Color(55, 58, 82));
            g.fillOval(cx - 3, cy - 3, 6, 6);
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

    private static Color tint(Color c, SettingsManager settings) {
        return (settings != null) ? settings.applyColorblindFilter(c) : c;
    }

    private static String truncate(FontMetrics fm, String text, int maxW) {
        if (text == null) return "";
        if (maxW <= 12 || fm.stringWidth(text) <= maxW) return text;
        String dots = "…";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end) + dots) > maxW) {
            end--;
        }
        return (end == 0) ? "" : text.substring(0, end) + dots;
    }
}