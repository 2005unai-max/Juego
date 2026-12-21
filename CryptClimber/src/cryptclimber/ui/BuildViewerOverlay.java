package cryptclimber.ui;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.config.GameConfig.Rarity;
import cryptclimber.config.GameConfig.WeaponType;
import cryptclimber.config.SettingsManager;
import cryptclimber.model.Player;
import cryptclimber.model.Relic;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BuildViewerOverlay {

    public static class Entry {
        public final String title;
        public final String subtitle;
        public final String tag;
        public final Color color;
        public final boolean isCurse;

        public Entry(String title, String subtitle, String tag, Color color, boolean isCurse) {
            this.title = (title != null) ? title : "";
            this.subtitle = (subtitle != null) ? subtitle : "";
            this.tag = (tag != null) ? tag : (isCurse ? "MALDICIÓN" : "SINERGIA");
            this.color = (color != null) ? color : (isCurse ? new Color(255, 92, 118) : new Color(255, 214, 64));
            this.isCurse = isCurse;
        }
    }

    public static class BuildExtras {
        public final List<Entry> synergies = new ArrayList<>();
        public final List<Entry> curses = new ArrayList<>();

        public String weaponFullName = null;
        public String weaponDetail = null;
        public String className = null;
        public String ultStatus = null;
        public String ultCostText = null;
        public int ultUses = 0;
        public boolean hasFloorShield = false;
        public Boolean aegisReady = null; // null = sin Escudo Rúnico
        public double aegisCooldownLeft = 0.0;
        public int ricochetBounces = 0;
        public double ricochetDmgMult = 0.0;
        public double totalGoldBonusPct = Double.NaN;

        public void clear() {
            synergies.clear();
            curses.clear();
            weaponFullName = null;
            weaponDetail = null;
            className = null;
            ultStatus = null;
            ultCostText = null;
            ultUses = 0;
            hasFloorShield = false;
            aegisReady = null;
            aegisCooldownLeft = 0.0;
            ricochetBounces = 0;
            ricochetDmgMult = 0.0;
            totalGoldBonusPct = Double.NaN;
        }

        public void addSynergy(String title, String subtitle, Color color) {
            synergies.add(new Entry(title, subtitle, "SINERGIA", color, false));
        }

        public void addCurse(String title, String subtitle, Color color) {
            curses.add(new Entry(title, subtitle, "MALDICIÓN", color, true));
        }

        public int totalEffects() {
            return synergies.size() + curses.size();
        }
    }

    private static final int RELICS_PER_PAGE = 8;
    private static final int EFFECTS_PER_PAGE = 4;

    // Márgenes seguros para que ningún borde se recorte dentro de 1000x640
    private static final int MX = 24;
    private static final int MY = 20;
    private static final int MW = WIDTH - MX * 2;
    private static final int MH = HEIGHT - MY * 2;

    private static final int COL_Y = MY + 78;
    private static final int LX = MX + 22;
    private static final int LW = 358;
    private static final int RX = LX + LW + 18;
    private static final int RW = MW - (RX - MX) - 22;

    private final Rectangle closeXBtn = new Rectangle(MX + MW - 48, MY + 14, 34, 32);
    private final Rectangle closeFooterBtn = new Rectangle(MX + MW - 216, MY + MH - 50, 194, 34);
    private final Rectangle tabRelicsBtn = new Rectangle(RX, COL_Y, (RW - 16) / 2, 34);
    private final Rectangle tabSynergiesBtn = new Rectangle(RX + (RW - 16) / 2 + 16, COL_Y, RW - (RW - 16) / 2 - 16, 34);
    private final Rectangle prevPageBtn = new Rectangle(RX + RW / 2 - 96, COL_Y + 394, 42, 32);
    private final Rectangle nextPageBtn = new Rectangle(RX + RW / 2 + 54, COL_Y + 394, 42, 32);

    private static final Font FONT_TITLE = new Font("Monospaced", Font.BOLD, 28);
    private static final Font FONT_HDR = new Font("Monospaced", Font.BOLD, 12);
    private static final Font FONT_HDR_SM = new Font("Monospaced", Font.BOLD, 11);
    private static final Font FONT_BODY = new Font("Monospaced", Font.PLAIN, 12);
    private static final Font FONT_BODY_BOLD = new Font("Monospaced", Font.BOLD, 12);
    private static final Font FONT_WEAPON = new Font("Monospaced", Font.BOLD, 17);
    private static final Font FONT_CARD_TITLE = new Font("Monospaced", Font.BOLD, 13);
    private static final Font FONT_CARD_DESC = new Font("Monospaced", Font.PLAIN, 11);
    private static final Font FONT_CHIP = new Font("Monospaced", Font.BOLD, 10);

    private static final BasicStroke STROKE_1 = new BasicStroke(1f);
    private static final BasicStroke STROKE_1_8 = new BasicStroke(1.8f);
    private static final BasicStroke STROKE_2_4 = new BasicStroke(2.4f);

    private boolean open = false;
    private int activeTab = 0; // 0 = Reliquias, 1 = Sinergias y Maldiciones
    private int page = 0;
    private int lastTotalPages = 1;
    private int lastRelicCount = 0;
    private int lastEffectCount = 0;
    private final Point hoverPos = new Point(-1, -1);

    public boolean isOpen() {
        return open;
    }

    public void open() {
        open = true;
        page = 0;
    }

    public void close() {
        open = false;
        hoverPos.setLocation(-1, -1);
    }

    public void handleKeyPress(int keyCode) {
        if (!open) return;
        if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_TAB) {
            close();
        } else if (keyCode == KeyEvent.VK_1) {
            activeTab = 0;
            page = 0;
        } else if (keyCode == KeyEvent.VK_2) {
            activeTab = 1;
            page = 0;
        } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A || keyCode == KeyEvent.VK_UP) {
            if (page > 0) page--;
        } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D || keyCode == KeyEvent.VK_DOWN) {
            if (page + 1 < lastTotalPages) page++;
        }
    }

    public void handleMouseClick(int x, int y) {
        if (!open) return;
        if (closeXBtn.contains(x, y) || closeFooterBtn.contains(x, y)) {
            close();
            return;
        }
        if (tabRelicsBtn.contains(x, y)) {
            activeTab = 0;
            page = 0;
            return;
        }
        if (tabSynergiesBtn.contains(x, y)) {
            activeTab = 1;
            page = 0;
            return;
        }
        if (prevPageBtn.contains(x, y) && page > 0) {
            page--;
            return;
        }
        if (nextPageBtn.contains(x, y) && page + 1 < lastTotalPages) {
            page++;
        }
    }

    public void handleMouseMove(int x, int y) {
        hoverPos.setLocation(x, y);
    }

    public void handleMouseWheel(int wheelRotation) {
        if (!open || wheelRotation == 0) return;
        int count = (activeTab == 0) ? lastRelicCount : lastEffectCount;
        int perPage = (activeTab == 0) ? RELICS_PER_PAGE : EFFECTS_PER_PAGE;
        int totalPages = Math.max(1, (count + perPage - 1) / perPage);
        lastTotalPages = totalPages;
        if (wheelRotation > 0 && page + 1 < totalPages) page++;
        else if (wheelRotation < 0 && page > 0) page--;
    }

    public void render(Graphics2D g, Player player, WeaponType weapon, int floor,
                       String modeLabel, String seedCode, BuildExtras extras,
                       double animTime, SettingsManager settings) {
        if (!open || player == null) return;

        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        WeaponType safeWeapon = (weapon != null) ? weapon : WeaponType.SWORD;
        BuildExtras safeExtras = (extras != null) ? extras : new BuildExtras();
        boolean hc = (settings != null && settings.isHighContrastCards());

        Color cyan = cb(settings, new Color(70, 240, 255));
        Color gold = cb(settings, new Color(255, 214, 64));
        Color green = cb(settings, new Color(90, 255, 160));
        Color red = cb(settings, new Color(235, 72, 92));

        // Fondo oscurecido
        g.setColor(new Color(6, 5, 14, 216));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Panel principal
        g.setColor(hc ? new Color(13, 12, 22) : new Color(19, 17, 32));
        g.fillRoundRect(MX, MY, MW, MH, 16, 16);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(cyan);
            g.setStroke(STROKE_2_4);
            g.drawRoundRect(MX, MY, MW, MH, 16, 16);
        } finally {
            g.setStroke(oldStroke);
        }

        // Cabecera
        g.setFont(FONT_TITLE);
        g.setColor(cyan);
        drawCenteredIn(g, "RESUMEN DE BUILD", MX, MW, MY + 38);

        g.setFont(FONT_BODY_BOLD);
        g.setColor(new Color(195, 204, 226));
        String safeMode = (modeLabel != null && !modeLabel.isEmpty()) ? modeLabel : "NORM";
        String safeSeed = (seedCode != null && !seedCode.isEmpty()) ? seedCode : "----";
        drawCenteredIn(g, "Piso " + floor + "  •  Modo: " + safeMode + "  •  Semilla: #" + safeSeed,
            MX, MW, MY + 60);

        drawButton(g, closeXBtn, "X", new Color(72, 28, 42), red, FONT_HDR, settings);

        // Columna izquierda: arma y estadísticas
        drawWeaponCard(g, player, safeWeapon, safeExtras, animTime, settings, hc);
        drawStatsCard(g, player, safeWeapon, safeExtras, settings, hc, gold, cyan, green);

        // Columna derecha: pestañas
        lastRelicCount = player.activeRelics.size();
        lastEffectCount = safeExtras.totalEffects();

        String effectsTabLabel = safeExtras.curses.isEmpty()
            ? ("SINERGIAS (" + lastEffectCount + ")")
            : ("SIN./MALD. (" + lastEffectCount + ")");
        drawTabButton(g, tabRelicsBtn, "RELIQUIAS (" + lastRelicCount + ")", activeTab == 0, gold, cyan, settings);
        drawTabButton(g, tabSynergiesBtn, effectsTabLabel, activeTab == 1, gold, cyan, settings);

        Rectangle contentBox = new Rectangle(RX, COL_Y + 46, RW, 336);
        g.setColor(hc ? new Color(16, 15, 26) : new Color(24, 22, 40));
        g.fillRoundRect(contentBox.x, contentBox.y, contentBox.width, contentBox.height, 12, 12);
        try {
            g.setColor(new Color(86, 98, 134));
            g.setStroke(STROKE_1_8);
            g.drawRoundRect(contentBox.x, contentBox.y, contentBox.width, contentBox.height, 12, 12);
        } finally {
            g.setStroke(oldStroke);
        }

        if (activeTab == 0) {
            drawRelicsTab(g, contentBox, player.activeRelics, settings, hc);
        } else {
            drawEffectsTab(g, contentBox, safeExtras, settings, hc);
        }

        // Paginación
        drawButton(g, prevPageBtn, "<", page > 0 ? new Color(46, 44, 72) : new Color(28, 26, 42),
            page > 0 ? new Color(165, 180, 220) : new Color(75, 78, 98), FONT_HDR, settings);
        g.setFont(FONT_BODY_BOLD);
        g.setColor(Color.WHITE);
        String pageStr = (page + 1) + " / " + lastTotalPages;
        drawCenteredIn(g, pageStr, prevPageBtn.x + prevPageBtn.width,
            nextPageBtn.x - (prevPageBtn.x + prevPageBtn.width), prevPageBtn.y + 21);
        drawButton(g, nextPageBtn, ">", page + 1 < lastTotalPages ? new Color(46, 44, 72) : new Color(28, 26, 42),
            page + 1 < lastTotalPages ? new Color(165, 180, 220) : new Color(75, 78, 98), FONT_HDR, settings);

        // Pie inferior: recuento por rareza y cierre
        drawRaritySummary(g, player.activeRelics, LX, MY + MH - 28, settings);
        drawButton(g, closeFooterBtn, "CERRAR [TAB/ESC]",
            new Color(38, 36, 58), new Color(195, 205, 232), FONT_HDR, settings);
    }

    private void drawWeaponCard(Graphics2D g, Player p, WeaponType weapon, BuildExtras extras,
                                double animTime, SettingsManager settings, boolean hc) {
        Rarity wr = p.getWeaponRarity();
        Color wrCol = cb(settings, wr.color);
        Rectangle r = new Rectangle(LX, COL_Y, LW, 108);

        g.setColor(hc ? new Color(20, 18, 30) : new Color(34, 30, 44));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(wrCol);
            g.setStroke(STROKE_2_4);
            g.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        } finally {
            g.setStroke(oldStroke);
        }

        Shape oldClip = g.getClip();
        g.clipRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4);
        try {
            g.setFont(FONT_CHIP);
            g.setColor(wrCol);
            g.drawString("ARMA EQUIPADA  •  " + wr.label, r.x + 14, r.y + 22);
            drawStars(g, r.x + r.width - 88, r.y + 18, wr.stars, wrCol, 15, 5.5, 2.5);

            String wName = (extras.weaponFullName != null && !extras.weaponFullName.isEmpty())
                ? extras.weaponFullName
                : p.getWeaponFullName(weapon);
            g.setFont(FONT_WEAPON);
            g.setColor(Color.WHITE);
            g.drawString(fitText(g.getFontMetrics(), wName, r.width - 28), r.x + 14, r.y + 50);

            String forgeInfo = p.isMaxWeaponLevel()
                ? "Nv." + p.weaponLevel + "  •  Forjas: " + p.weaponForgeCount + "  •  MÁX"
                : "Nv." + p.weaponLevel + "  •  Forjas: " + p.weaponForgeCount + "  •  Sig.: " + p.getForgeCost() + "G";
            g.setFont(FONT_BODY);
            g.setColor(new Color(205, 212, 232));
            g.drawString(fitText(g.getFontMetrics(), forgeInfo, r.width - 28), r.x + 14, r.y + 74);

            String detail;
            if (extras.weaponDetail != null && !extras.weaponDetail.isEmpty()) {
                detail = extras.weaponDetail;
            } else if (weapon == WeaponType.RANGED) {
                detail = "Ballesta (" + (1 + p.extraProjectiles) + " proy. • perf. " + p.boltPierce + ")";
            } else {
                detail = "Espada (radio " + (int) Math.round(p.swordRange) + " px)";
            }
            g.setFont(FONT_HDR_SM);
            g.setColor(wrCol);
            g.drawString(fitText(g.getFontMetrics(), detail, r.width - 28), r.x + 14, r.y + 96);
        } finally {
            g.setClip(oldClip);
        }
    }

    private void drawStatsCard(Graphics2D g, Player p, WeaponType weapon, BuildExtras extras,
                               SettingsManager settings, boolean hc, Color gold, Color cyan, Color green) {
        Rectangle r = new Rectangle(LX, COL_Y + 120, LW, 306);
        g.setColor(hc ? new Color(16, 15, 26) : new Color(24, 22, 40));
        g.fillRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        Stroke oldStroke = g.getStroke();
        try {
            g.setColor(new Color(86, 98, 134));
            g.setStroke(STROKE_1_8);
            g.drawRoundRect(r.x, r.y, r.width, r.height, 12, 12);
        } finally {
            g.setStroke(oldStroke);
        }

        Shape oldClip = g.getClip();
        g.clipRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4);
        try {
            g.setFont(FONT_HDR);
            g.setColor(gold);
            g.drawString("ESTADÍSTICAS DE PARTIDA", r.x + 14, r.y + 24);

            String dmgStr = (settings != null) ? settings.formatDamage(p.weaponDamage)
                : String.valueOf((int) Math.round(p.weaponDamage));
            double goldPct = !Double.isNaN(extras.totalGoldBonusPct)
                ? extras.totalGoldBonusPct
                : p.runGoldBonus * 100.0;

            int y = r.y + 49;
            int step = 21;
            drawStatRow(g, r, y, "Vida actual",
                (int) Math.ceil(Math.max(0, p.hp)) + " / " + (int) Math.round(p.maxHp) + " HP", green); y += step;
            drawStatRow(g, r, y, "Regeneración",
                String.format(Locale.US, "+%.2f HP/s", p.hpRegen), green); y += step;
            drawStatRow(g, r, y, "Daño / Recarga",
                String.format(Locale.US, "%s  •  %.2fs", dmgStr, p.attackInterval), Color.WHITE); y += step;
            drawStatRow(g, r, y, "Crítico",
                String.format(Locale.US, "%d%%  (x%.2f)", (int) Math.round(p.critChance * 100), p.critMult), gold); y += step;
            drawStatRow(g, r, y, "Velocidad / Saltos",
                (int) Math.round(p.playerSpeed) + "  •  " + p.maxJumps + "x", cyan); y += step;
            drawStatRow(g, r, y, "Dash / Bonus oro",
                String.format(Locale.US, "%.2fs  •  +%d%%", p.dashMaxCooldown, (int) Math.round(goldPct)), cyan); y += step;
            drawStatRow(g, r, y, "Oro / Bajas / Combo",
                p.runGold + "G  •  " + p.kills + "  •  x" + p.runBestCombo, gold); y += step;

            String extraLabel;
            String extraVal;
            if (extras.className != null && !extras.className.isEmpty()) {
                extraLabel = "Clase / Ultimate";
                String u = (extras.ultStatus != null && !extras.ultStatus.isEmpty())
                    ? extras.ultStatus
                    : ("Usos: " + extras.ultUses);
                extraVal = extras.className + "  •  " + u;
            } else if (extras.ultCostText != null && !extras.ultCostText.isEmpty()) {
                extraLabel = "Ultimate";
                extraVal = extras.ultCostText;
            } else {
                extraLabel = "Rebotes activos";
                extraVal = extras.ricochetBounces > 0
                    ? ("x" + extras.ricochetBounces + (extras.ricochetDmgMult > 0
                        ? String.format(Locale.US, " (%d%%)", (int) Math.round(extras.ricochetDmgMult * 100)) : ""))
                    : "Ninguno";
            }
            drawStatRow(g, r, y, extraLabel, extraVal, cb(settings, new Color(210, 175, 255)));

            int divY = r.y + 210;
            g.setColor(new Color(56, 62, 92));
            g.drawLine(r.x + 14, divY, r.x + r.width - 14, divY);

            g.setFont(FONT_CHIP);
            g.setColor(cyan);
            g.drawString("EFECTOS Y ESTADO", r.x + 14, divY + 18);

            List<String[]> chips = new ArrayList<>();
            if (p.fireBlade) {
                chips.add(new String[]{"Quemadura " + (int) Math.round(p.burnDamage) + "/t", "FIRE"});
            }
            if (p.lightningDash) {
                chips.add(new String[]{"Dash Rayo " + (int) Math.round(p.lightningDashMult * 100) + "%", "LIGHT"});
            }
            if (p.vampirism) {
                chips.add(new String[]{"Vamp +" + (int) Math.round(p.vampHeal) + "/" + p.vampInterval + " bajas", "VAMP"});
            }
            if (extras.hasFloorShield) {
                chips.add(new String[]{"Escudo piso", "SHIELD"});
            }
            if (extras.aegisReady != null) {
                String aTxt = extras.aegisReady
                    ? "Égida lista"
                    : String.format(Locale.US, "Égida %.1fs", Math.max(0.0, extras.aegisCooldownLeft));
                chips.add(new String[]{aTxt, "SHIELD"});
            }
            if (extras.ricochetBounces > 0) {
                String pct = (extras.ricochetDmgMult > 0)
                    ? " " + (int) Math.round(extras.ricochetDmgMult * 100) + "%" : "";
                chips.add(new String[]{"Rebote x" + extras.ricochetBounces + pct, "GOLD"});
            }
            if (extras.className != null && extras.ultCostText != null && !extras.ultCostText.isEmpty()) {
                String uChip = "ULT " + extras.ultCostText
                    + (extras.ultUses > 0 ? " (" + extras.ultUses + "x)" : "");
                chips.add(new String[]{uChip, "ULT"});
            } else if (extras.className != null && extras.ultUses > 0) {
                chips.add(new String[]{"ULT " + extras.ultUses + "x", "ULT"});
            } else if (extras.ultStatus != null && !extras.ultStatus.isEmpty() && extras.className == null) {
                chips.add(new String[]{"ULT " + extras.ultStatus, "ULT"});
            }
            if (weapon == WeaponType.RANGED && (extras.weaponDetail == null
                    || !extras.weaponDetail.toLowerCase(Locale.ROOT).contains("orbe"))) {
                chips.add(new String[]{"Vel. proy. " + (int) Math.round(p.boltSpeed), "NEUT"});
            }

            if (chips.isEmpty()) {
                g.setFont(FONT_CARD_DESC);
                g.setColor(new Color(145, 152, 178));
                g.drawString("Sin efectos pasivos especiales.", r.x + 14, divY + 40);
            } else {
                drawChipsFlow(g, r.x + 14, divY + 28, r.width - 28, r.y + r.height - 10, chips, settings);
            }
        } finally {
            g.setClip(oldClip);
        }
    }

    private void drawStatRow(Graphics2D g, Rectangle r, int y, String label, String value, Color valCol) {
        g.setFont(FONT_BODY);
        int labelW = g.getFontMetrics().stringWidth(label);
        g.setColor(new Color(186, 194, 218));
        g.drawString(label, r.x + 14, y);
        g.setFont(FONT_BODY_BOLD);
        g.setColor(valCol);
        FontMetrics fm = g.getFontMetrics();
        int maxValW = Math.max(40, r.width - 28 - labelW - 10);
        String fitted = fitText(fm, value, maxValW);
        g.drawString(fitted, r.x + r.width - 14 - fm.stringWidth(fitted), y);
    }

    private void drawChipsFlow(Graphics2D g, int startX, int startY, int maxW, int maxY,
                               List<String[]> chips, SettingsManager settings) {
        g.setFont(FONT_CHIP);
        FontMetrics fm = g.getFontMetrics();
        int cx = startX;
        int cy = startY;
        int chipH = 21;
        int gapX = 6;
        int gapY = 6;

        for (String[] ch : chips) {
            String txt = ch[0];
            String kind = ch[1];
            Color accent;
            Color bg;
            if ("FIRE".equals(kind)) {
                accent = cb(settings, new Color(255, 145, 58));
                bg = new Color(68, 34, 16);
            } else if ("LIGHT".equals(kind)) {
                accent = cb(settings, new Color(70, 232, 255));
                bg = new Color(18, 52, 68);
            } else if ("SHIELD".equals(kind)) {
                accent = cb(settings, new Color(108, 212, 255));
                bg = new Color(20, 44, 68);
            } else if ("VAMP".equals(kind)) {
                accent = cb(settings, new Color(92, 255, 148));
                bg = new Color(20, 60, 38);
            } else if ("GOLD".equals(kind)) {
                accent = cb(settings, new Color(255, 214, 64));
                bg = new Color(62, 50, 18);
            } else if ("ULT".equals(kind)) {
                accent = cb(settings, new Color(202, 130, 255));
                bg = new Color(46, 26, 68);
            } else {
                accent = new Color(152, 165, 206);
                bg = new Color(34, 36, 56);
            }

            int cw = Math.min(maxW, fm.stringWidth(txt) + 14);
            if (cx + cw > startX + maxW) {
                cx = startX;
                cy += chipH + gapY;
            }
            if (cy + chipH > maxY) break;

            g.setColor(bg);
            g.fillRoundRect(cx, cy, cw, chipH, 6, 6);
            Stroke old = g.getStroke();
            try {
                g.setColor(accent);
                g.setStroke(STROKE_1);
                g.drawRoundRect(cx, cy, cw, chipH, 6, 6);
            } finally {
                g.setStroke(old);
            }
            g.setColor(Color.WHITE);
            g.drawString(fitText(fm, txt, cw - 10), cx + 7, cy + 14);
            cx += cw + gapX;
        }
    }

    private void drawRelicsTab(Graphics2D g, Rectangle box, List<Relic.Badge> relics,
                               SettingsManager settings, boolean hc) {
        int totalPages = Math.max(1, (relics.size() + RELICS_PER_PAGE - 1) / RELICS_PER_PAGE);
        lastTotalPages = totalPages;
        if (page >= totalPages) page = totalPages - 1;
        if (page < 0) page = 0;

        if (relics.isEmpty()) {
            g.setFont(FONT_BODY_BOLD);
            g.setColor(Color.WHITE);
            drawCenteredIn(g, "Aún no has recogido reliquias en esta partida.", box.x, box.width, box.y + box.height / 2 - 6);
            g.setFont(FONT_CARD_DESC);
            g.setColor(new Color(150, 160, 188));
            drawCenteredIn(g, "Supera un piso para abrir el Altar y elegir tu primera mejora.",
                box.x, box.width, box.y + box.height / 2 + 16);
            return;
        }

        int pad = 12;
        int gapX = 12;
        int gapY = 8;
        int cardW = (box.width - pad * 2 - gapX) / 2;
        int cardH = 72;

        int start = page * RELICS_PER_PAGE;
        int end = Math.min(relics.size(), start + RELICS_PER_PAGE);

        for (int i = start; i < end; i++) {
            int local = i - start;
            int col = local % 2;
            int row = local / 2;
            int cx = box.x + pad + col * (cardW + gapX);
            int cy = box.y + pad + row * (cardH + gapY);

            Relic.Badge rb = relics.get(i);
            Rarity rr = (rb != null && rb.rarity != null) ? rb.rarity : Rarity.COMMON;
            Color rc = cb(settings, rr.color);
            Color bg = hc ? new Color(18, 17, 28) : rr.bg;

            g.setColor(bg);
            g.fillRoundRect(cx, cy, cardW, cardH, 10, 10);
            Stroke old = g.getStroke();
            try {
                g.setColor(rc);
                g.setStroke(STROKE_1_8);
                g.drawRoundRect(cx, cy, cardW, cardH, 10, 10);
            } finally {
                g.setStroke(old);
            }

            Shape clip = g.getClip();
            g.clipRect(cx + 2, cy + 2, cardW - 4, cardH - 4);
            try {
                g.setFont(FONT_CHIP);
                g.setColor(rc);
                g.drawString(rr.label, cx + 10, cy + 17);
                drawStars(g, cx + cardW - 68, cy + 13, rr.stars, rc, 12, 4.5, 2.0);

                String name = (rb != null && rb.name != null) ? rb.name : "Reliquia";
                g.setFont(FONT_CARD_TITLE);
                g.setColor(Color.WHITE);
                drawWrappedText(g, name, cx + 10, cy + 38, cardW - 20, 16, 2);
            } finally {
                g.setClip(clip);
            }
        }
    }

    private void drawEffectsTab(Graphics2D g, Rectangle box, BuildExtras extras,
                                SettingsManager settings, boolean hc) {
        List<Entry> all = new ArrayList<>(extras.curses.size() + extras.synergies.size());
        all.addAll(extras.curses);
        all.addAll(extras.synergies);

        int totalPages = Math.max(1, (all.size() + EFFECTS_PER_PAGE - 1) / EFFECTS_PER_PAGE);
        lastTotalPages = totalPages;
        if (page >= totalPages) page = totalPages - 1;
        if (page < 0) page = 0;

        if (all.isEmpty()) {
            g.setFont(FONT_BODY_BOLD);
            g.setColor(Color.WHITE);
            drawCenteredIn(g, "No hay sinergias ni maldiciones activas.",
                box.x, box.width, box.y + box.height / 2 - 8);
            g.setFont(FONT_CARD_DESC);
            g.setColor(new Color(150, 160, 188));
            drawCenteredIn(g, "Combina reliquias o acepta pactos en salas especiales para activarlas.",
                box.x, box.width, box.y + box.height / 2 + 16);
            return;
        }

        int pad = 12;
        int gapY = 8;
        int cardW = box.width - pad * 2;
        int cardH = 72;

        int start = page * EFFECTS_PER_PAGE;
        int end = Math.min(all.size(), start + EFFECTS_PER_PAGE);

        for (int i = start; i < end; i++) {
            int row = i - start;
            int cx = box.x + pad;
            int cy = box.y + pad + row * (cardH + gapY);
            Entry e = all.get(i);
            Color ac = cb(settings, e.color);
            Color bg = e.isCurse
                ? (hc ? new Color(34, 14, 22) : new Color(46, 20, 30))
                : (hc ? new Color(22, 20, 34) : new Color(32, 28, 48));

            g.setColor(bg);
            g.fillRoundRect(cx, cy, cardW, cardH, 10, 10);
            Stroke old = g.getStroke();
            try {
                g.setColor(ac);
                g.setStroke(STROKE_1_8);
                g.drawRoundRect(cx, cy, cardW, cardH, 10, 10);
            } finally {
                g.setStroke(old);
            }

            Shape clip = g.getClip();
            g.clipRect(cx + 2, cy + 2, cardW - 4, cardH - 4);
            try {
                g.setFont(FONT_CHIP);
                FontMetrics tfm = g.getFontMetrics();
                int tw = tfm.stringWidth(e.tag) + 12;
                g.setColor(new Color(ac.getRed(), ac.getGreen(), ac.getBlue(), 45));
                g.fillRoundRect(cx + 10, cy + 8, tw, 17, 5, 5);
                g.setColor(ac);
                g.drawString(e.tag, cx + 16, cy + 20);

                g.setFont(FONT_CARD_TITLE);
                g.setColor(Color.WHITE);
                g.drawString(fitText(g.getFontMetrics(), e.title, cardW - tw - 32), cx + tw + 20, cy + 22);

                g.setFont(FONT_CARD_DESC);
                g.setColor(new Color(205, 212, 232));
                String sub = e.subtitle.isEmpty() ? (e.isCurse ? "Efecto negativo activo." : "Sinergia activa.") : e.subtitle;
                drawWrappedText(g, sub, cx + 12, cy + 44, cardW - 24, 15, 2);
            } finally {
                g.setClip(clip);
            }
        }
    }

    private void drawRaritySummary(Graphics2D g, List<Relic.Badge> relics, int startX, int baselineY,
                                   SettingsManager settings) {
        Rarity[] all = Rarity.values();
        int[] counts = new int[all.length];
        for (Relic.Badge rb : relics) {
            if (rb != null && rb.rarity != null) counts[rb.rarity.ordinal()]++;
        }
        g.setFont(FONT_HDR_SM);
        int x = startX;
        for (int i = 0; i < all.length; i++) {
            Rarity rr = all[i];
            Color rc = cb(settings, rr.color);
            g.setColor(rc);
            g.fillRect(x, baselineY - 9, 9, 9);
            String shortTag = (rr == Rarity.COMMON ? "C"
                : rr == Rarity.UNCOMMON ? "P"
                : rr == Rarity.RARE ? "R"
                : rr == Rarity.EPIC ? "É" : "L") + ":" + counts[i];
            g.setColor(rc);
            g.drawString(shortTag, x + 13, baselineY);
            x += g.getFontMetrics().stringWidth(shortTag) + 30;
        }
    }

    private void drawTabButton(Graphics2D g, Rectangle r, String text, boolean active,
                               Color gold, Color cyan, SettingsManager settings) {
        boolean hover = r.contains(hoverPos);
        Color bg = active ? new Color(40, 38, 66) : (hover ? new Color(34, 32, 54) : new Color(24, 22, 40));
        Color border = active ? gold : (hover ? cyan : new Color(78, 86, 118));
        drawButton(g, r, text, bg, border, FONT_HDR, settings);
    }

    private void drawButton(Graphics2D g, Rectangle r, String text, Color bg, Color border,
                            Font font, SettingsManager settings) {
        boolean hover = r.contains(hoverPos);
        g.setColor(hover ? bg.brighter() : bg);
        g.fillRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        Stroke old = g.getStroke();
        try {
            g.setColor(border);
            g.setStroke(hover ? STROKE_2_4 : STROKE_1_8);
            g.drawRoundRect(r.x, r.y, r.width, r.height, 9, 9);
        } finally {
            g.setStroke(old);
        }
        g.setFont(font);
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        String txt = fitText(fm, text, r.width - 12);
        g.drawString(txt, r.x + (r.width - fm.stringWidth(txt)) / 2,
            r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent());
    }

    private void drawStars(Graphics2D g, int startX, int centerY, int filled, Color fillCol,
                           int spacing, double outerR, double innerR) {
        for (int i = 0; i < 5; i++) {
            Polygon star = makeStar(startX + i * spacing, centerY, outerR, innerR);
            if (i < filled) {
                g.setColor(fillCol);
                g.fillPolygon(star);
                g.setColor(Color.WHITE);
                g.drawPolygon(star);
            } else {
                g.setColor(new Color(38, 38, 54));
                g.fillPolygon(star);
                g.setColor(new Color(82, 86, 114));
                g.drawPolygon(star);
            }
        }
    }

    private Polygon makeStar(double cx, double cy, double outerR, double innerR) {
        int[] xs = new int[10];
        int[] ys = new int[10];
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            double rad = (i % 2 == 0) ? outerR : innerR;
            xs[i] = (int) Math.round(cx + Math.cos(ang) * rad);
            ys[i] = (int) Math.round(cy + Math.sin(ang) * rad);
        }
        return new Polygon(xs, ys, 10);
    }

    private void drawCenteredIn(Graphics2D g, String text, int x, int w, int y) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, x + (w - fm.stringWidth(text)) / 2, y);
    }

    private void drawWrappedText(Graphics2D g, String text, int x, int y, int maxWidth, int lineH, int maxLines) {
        if (text == null || text.isEmpty() || maxWidth <= 0 || maxLines <= 0) return;
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int lineIdx = 0;
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            String cand = (line.length() == 0) ? w : (line + " " + w);
            if (fm.stringWidth(cand) > maxWidth && line.length() > 0) {
                if (lineIdx == maxLines - 1) {
                    g.drawString(fitText(fm, line + " " + w, maxWidth), x, y + lineIdx * lineH);
                    return;
                }
                g.drawString(line.toString(), x, y + lineIdx * lineH);
                line = new StringBuilder(w);
                lineIdx++;
            } else {
                line = new StringBuilder(cand);
            }
        }
        if (line.length() > 0 && lineIdx < maxLines) {
            g.drawString(fitText(fm, line.toString(), maxWidth), x, y + lineIdx * lineH);
        }
    }

    private static String fitText(FontMetrics fm, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) return "";
        if (fm.stringWidth(text) <= maxWidth) return text;
        final String ell = "...";
        int ellW = fm.stringWidth(ell);
        if (ellW >= maxWidth) return "";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end)) + ellW > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ell;
    }

    private static Color cb(SettingsManager s, Color c) {
        if (c == null) return Color.WHITE;
        return (s != null) ? s.applyColorblindFilter(c) : c;
    }
}