package cryptclimber.ui;

import static cryptclimber.config.GameConfig.*;
import cryptclimber.config.SettingsManager;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

public class RunHistoryOverlay {

    private static final String HISTORY_FILE = "cryptclimber_history.properties";
    private static final int MAX_RECORDS = 30;
    private static final int ROWS_PER_PAGE = 6;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    public enum FilterMode {
        ALL("Todas"),
        VICTORIES("Victorias");

        public final String label;

        FilterMode(String label) {
            this.label = label;
        }
    }

    public enum SortMode {
        RECENT("Recientes"),
        BEST_FLOOR("Mejor piso"),
        MOST_KILLS("Más bajas");

        public final String label;

        SortMode(String label) {
            this.label = label;
        }
    }

    public static final class RunRecord {
        public final String timestamp;
        public final String modeLabel;
        public final String seedCode;
        public final String weaponName;
        public final int floor;
        public final int kills;
        public final int bestCombo;
        public final int goldEarned;
        public final int relicCount;
        public final boolean victory;
        public final int durationSeconds;

        public RunRecord(String timestamp, String modeLabel, String seedCode, String weaponName,
                         int floor, int kills, int bestCombo, int goldEarned,
                         int relicCount, boolean victory, int durationSeconds) {
            this.timestamp = safe(timestamp, "--/-- --:--");
            this.modeLabel = safe(modeLabel, "Normal");
            this.seedCode = safe(seedCode, "000000");
            this.weaponName = safe(weaponName, "Arma");
            this.floor = Math.max(1, floor);
            this.kills = Math.max(0, kills);
            this.bestCombo = Math.max(0, bestCombo);
            this.goldEarned = Math.max(0, goldEarned);
            this.relicCount = Math.max(0, relicCount);
            this.victory = victory;
            this.durationSeconds = Math.max(0, durationSeconds);
        }

        public static RunRecord createNow(String modeLabel, String seedCode, String weaponName,
                                          int floor, int kills, int bestCombo, int goldEarned,
                                          int relicCount, boolean victory, int durationSeconds) {
            return new RunRecord(
                LocalDateTime.now().format(DATE_FMT),
                modeLabel, seedCode, weaponName,
                floor, kills, bestCombo, goldEarned, relicCount, victory, durationSeconds
            );
        }

        private static String safe(String s, String fallback) {
            return (s == null || s.trim().isEmpty()) ? fallback : s.trim();
        }
    }

    private final List<RunRecord> records = new ArrayList<>();
    private final List<RunRecord> viewList = new ArrayList<>();

    private boolean open = false;
    private FilterMode filterMode = FilterMode.ALL;
    private SortMode sortMode = SortMode.RECENT;
    private int page = 0;
    private int selectedInView = 0;
    private int hoveredRow = -1;

    private boolean confirmClear = false;
    private double confirmClearTimer = 0;
    private String feedback = "";
    private Color feedbackColor = new Color(90, 255, 160);
    private double feedbackTimer = 0;

    // Rectángulos calculados dinámicamente desde WIDTH / HEIGHT
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeXBtn = new Rectangle();
    private final Rectangle filterAllBtn = new Rectangle();
    private final Rectangle filterWinBtn = new Rectangle();
    private final Rectangle sortBtn = new Rectangle();
    private final Rectangle clearBtn = new Rectangle();
    private final Rectangle copySeedBtn = new Rectangle();
    private final Rectangle prevPageBtn = new Rectangle();
    private final Rectangle nextPageBtn = new Rectangle();
    private final Rectangle closeBtn = new Rectangle();
    private final Rectangle tableArea = new Rectangle();

    private int mouseX = -1, mouseY = -1;

    public RunHistoryOverlay() {
        updateLayout();
    }

    private void updateLayout() {
        int panelW = Math.min(920, WIDTH - 40);
        int panelH = Math.min(548, HEIGHT - 44);
        int px = (WIDTH - panelW) / 2;
        int py = (HEIGHT - panelH) / 2;
        panelRect.setBounds(px, py, panelW, panelH);

        closeXBtn.setBounds(px + panelW - 44, py + 12, 30, 30);

        int toolY = py + 110;
        filterAllBtn.setBounds(px + 18, toolY, 94, 32);
        filterWinBtn.setBounds(px + 118, toolY, 114, 32);
        sortBtn.setBounds(px + 240, toolY, 186, 32);
        clearBtn.setBounds(px + panelW - 152, toolY, 134, 32);

        tableArea.setBounds(px + 18, py + 186, panelW - 36, ROWS_PER_PAGE * 46 - 4);

        int detailY = py + 465;
        copySeedBtn.setBounds(px + panelW - 170, detailY + 1, 152, 28);

        int botY = py + panelH - 46;
        prevPageBtn.setBounds(px + 18, botY, 112, 34);
        nextPageBtn.setBounds(px + 224, botY, 112, 34);
        closeBtn.setBounds(px + panelW - 160, botY, 142, 34);
    }

    // =========================================================================
    // PERSISTENCIA Y DATOS
    // =========================================================================
    public void load() {
        records.clear();
        File file = new File(HISTORY_FILE);
        if (!file.exists()) {
            rebuildView();
            return;
        }
        Properties props = new Properties();
        try (InputStream in = new FileInputStream(file);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
            int count = Math.min(MAX_RECORDS, parseInt(props.getProperty("count"), 0));
            for (int i = 0; i < count; i++) {
                String prefix = "r" + i + ".";
                records.add(new RunRecord(
                    props.getProperty(prefix + "ts"),
                    props.getProperty(prefix + "mode"),
                    props.getProperty(prefix + "seed"),
                    props.getProperty(prefix + "weapon"),
                    parseInt(props.getProperty(prefix + "floor"), 1),
                    parseInt(props.getProperty(prefix + "kills"), 0),
                    parseInt(props.getProperty(prefix + "combo"), 0),
                    parseInt(props.getProperty(prefix + "gold"), 0),
                    parseInt(props.getProperty(prefix + "relics"), 0),
                    Boolean.parseBoolean(props.getProperty(prefix + "win", "false")),
                    parseInt(props.getProperty(prefix + "dur"), 0)
                ));
            }
        } catch (IOException ignored) {
        }
        rebuildView();
    }

    public void save() {
        Properties props = new Properties();
        int count = Math.min(MAX_RECORDS, records.size());
        props.setProperty("count", Integer.toString(count));
        for (int i = 0; i < count; i++) {
            RunRecord r = records.get(i);
            String prefix = "r" + i + ".";
            props.setProperty(prefix + "ts", r.timestamp);
            props.setProperty(prefix + "mode", r.modeLabel);
            props.setProperty(prefix + "seed", r.seedCode);
            props.setProperty(prefix + "weapon", r.weaponName);
            props.setProperty(prefix + "floor", Integer.toString(r.floor));
            props.setProperty(prefix + "kills", Integer.toString(r.kills));
            props.setProperty(prefix + "combo", Integer.toString(r.bestCombo));
            props.setProperty(prefix + "gold", Integer.toString(r.goldEarned));
            props.setProperty(prefix + "relics", Integer.toString(r.relicCount));
            props.setProperty(prefix + "win", Boolean.toString(r.victory));
            props.setProperty(prefix + "dur", Integer.toString(r.durationSeconds));
        }
        try (OutputStream out = new FileOutputStream(HISTORY_FILE);
             Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
            props.store(writer, "Crypt Climber - Historial de partidas");
        } catch (IOException ignored) {
        }
    }

    public void recordRun(RunRecord record) {
        if (record == null) return;
        records.add(0, record);
        while (records.size() > MAX_RECORDS) {
            records.remove(records.size() - 1);
        }
        save();
        rebuildView();
    }

    public void clearHistory() {
        records.clear();
        confirmClear = false;
        confirmClearTimer = 0;
        page = 0;
        selectedInView = 0;
        save();
        rebuildView();
        showFeedback("Historial vaciado.", new Color(255, 165, 95));
    }

    public List<RunRecord> getRecords() {
        return new ArrayList<>(records);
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
        confirmClear = false;
        confirmClearTimer = 0;
        rebuildView();
    }

    public void close() {
        open = false;
        confirmClear = false;
        confirmClearTimer = 0;
    }

    public void toggle() {
        if (open) close();
        else open();
    }

    public void update(double dt) {
        if (feedbackTimer > 0) feedbackTimer -= dt;
        if (confirmClear) {
            confirmClearTimer -= dt;
            if (confirmClearTimer <= 0) confirmClear = false;
        }
    }

    private void rebuildView() {
        viewList.clear();
        for (RunRecord r : records) {
            if (filterMode == FilterMode.VICTORIES && !r.victory) continue;
            viewList.add(r);
        }
        if (sortMode == SortMode.BEST_FLOOR) {
            viewList.sort(Comparator.comparingInt((RunRecord r) -> r.floor)
                .reversed()
                .thenComparingInt(r -> -r.kills));
        } else if (sortMode == SortMode.MOST_KILLS) {
            viewList.sort(Comparator.comparingInt((RunRecord r) -> r.kills)
                .reversed()
                .thenComparingInt(r -> -r.floor));
        }

        int totalPages = getTotalPages();
        if (page >= totalPages) page = Math.max(0, totalPages - 1);
        if (page < 0) page = 0;

        if (viewList.isEmpty()) {
            selectedInView = -1;
        } else if (selectedInView < 0 || selectedInView >= viewList.size()) {
            selectedInView = page * ROWS_PER_PAGE;
        }
    }

    private int getTotalPages() {
        if (viewList.isEmpty()) return 1;
        return (viewList.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE;
    }

    private void showFeedback(String msg, Color col) {
        feedback = msg;
        feedbackColor = col;
        feedbackTimer = 2.2;
    }

    private void copySelectedSeed() {
        if (selectedInView < 0 || selectedInView >= viewList.size()) return;
        String seed = viewList.get(selectedInView).seedCode;
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(seed), null);
            showFeedback("Semilla #" + seed + " copiada.", new Color(90, 255, 160));
        } catch (Exception ex) {
            showFeedback("No se pudo copiar la semilla.", new Color(255, 110, 120));
        }
    }

    public boolean handleKeyPress(int keyCode) {
        if (!open) return false;

        if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_L) {
            close();
            return true;
        }
        if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
            if (page > 0) {
                page--;
                selectedInView = page * ROWS_PER_PAGE;
            }
            return true;
        }
        if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
            if (page + 1 < getTotalPages()) {
                page++;
                selectedInView = page * ROWS_PER_PAGE;
            }
            return true;
        }
        if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_W) {
            if (!viewList.isEmpty() && selectedInView > 0) {
                selectedInView--;
                page = selectedInView / ROWS_PER_PAGE;
            }
            return true;
        }
        if (keyCode == KeyEvent.VK_DOWN || keyCode == KeyEvent.VK_S) {
            if (!viewList.isEmpty() && selectedInView + 1 < viewList.size()) {
                selectedInView++;
                page = selectedInView / ROWS_PER_PAGE;
            }
            return true;
        }
        if (keyCode == KeyEvent.VK_C) {
            copySelectedSeed();
            return true;
        }
        if (keyCode == KeyEvent.VK_F) {
            filterMode = (filterMode == FilterMode.ALL) ? FilterMode.VICTORIES : FilterMode.ALL;
            page = 0;
            selectedInView = 0;
            rebuildView();
            return true;
        }
        if (keyCode == KeyEvent.VK_O) {
            SortMode[] vals = SortMode.values();
            sortMode = vals[(sortMode.ordinal() + 1) % vals.length];
            page = 0;
            selectedInView = 0;
            rebuildView();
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
        if (filterAllBtn.contains(mx, my)) {
            filterMode = FilterMode.ALL;
            page = 0;
            selectedInView = 0;
            rebuildView();
            return true;
        }
        if (filterWinBtn.contains(mx, my)) {
            filterMode = FilterMode.VICTORIES;
            page = 0;
            selectedInView = 0;
            rebuildView();
            return true;
        }
        if (sortBtn.contains(mx, my)) {
            SortMode[] vals = SortMode.values();
            sortMode = vals[(sortMode.ordinal() + 1) % vals.length];
            page = 0;
            selectedInView = 0;
            rebuildView();
            return true;
        }
        if (clearBtn.contains(mx, my)) {
            if (records.isEmpty()) return true;
            if (!confirmClear) {
                confirmClear = true;
                confirmClearTimer = 3.5;
                showFeedback("Pulsa de nuevo para borrar el historial.", new Color(255, 200, 90));
            } else {
                clearHistory();
            }
            return true;
        }
        if (copySeedBtn.contains(mx, my)) {
            copySelectedSeed();
            return true;
        }
        if (prevPageBtn.contains(mx, my)) {
            if (page > 0) {
                page--;
                selectedInView = page * ROWS_PER_PAGE;
            }
            return true;
        }
        if (nextPageBtn.contains(mx, my)) {
            if (page + 1 < getTotalPages()) {
                page++;
                selectedInView = page * ROWS_PER_PAGE;
            }
            return true;
        }

        int start = page * ROWS_PER_PAGE;
        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= viewList.size()) break;
            if (getRowBounds(i).contains(mx, my)) {
                selectedInView = idx;
                confirmClear = false;
                return true;
            }
        }
        return true;
    }

    public void handleMouseMove(int mx, int my) {
        this.mouseX = mx;
        this.mouseY = my;
        hoveredRow = -1;
        if (!open) return;
        updateLayout();
        int start = page * ROWS_PER_PAGE;
        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            if (start + i >= viewList.size()) break;
            if (getRowBounds(i).contains(mx, my)) {
                hoveredRow = i;
                break;
            }
        }
    }

    public boolean handleMouseWheel(int wheelRotation) {
        if (!open) return false;
        if (wheelRotation > 0 && page + 1 < getTotalPages()) {
            page++;
            selectedInView = page * ROWS_PER_PAGE;
        } else if (wheelRotation < 0 && page > 0) {
            page--;
            selectedInView = page * ROWS_PER_PAGE;
        }
        return true;
    }

    private Rectangle getRowBounds(int visibleRow) {
        return new Rectangle(tableArea.x, tableArea.y + visibleRow * 46, tableArea.width, 42);
    }

    // =========================================================================
    // RENDERIZADO
    // =========================================================================
    public void render(Graphics2D g, double animTime, SettingsManager settings) {
        if (!open) return;
        updateLayout();

        boolean highContrast = (settings != null && settings.isHighContrastCards());
        Color gold = tint(new Color(255, 214, 64), settings);
        Color cyan = tint(new Color(70, 240, 255), settings);
        Color green = tint(new Color(90, 255, 160), settings);
        Color red = tint(new Color(255, 105, 120), settings);

        g.setColor(new Color(6, 6, 14, 224));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Panel principal
        g.setColor(highContrast ? new Color(14, 13, 22) : new Color(22, 19, 36));
        g.fillRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 16, 16);
        g.setColor(gold);
        g.setStroke(new BasicStroke(highContrast ? 3f : 2f));
        g.drawRoundRect(panelRect.x, panelRect.y, panelRect.width, panelRect.height, 16, 16);
        g.setStroke(new BasicStroke(1f));

        // Título y botón cerrar
        g.setFont(new Font("Monospaced", Font.BOLD, 24));
        g.setColor(gold);
        String title = "HISTORIAL DE PARTIDAS";
        FontMetrics tfm = g.getFontMetrics();
        g.drawString(title, panelRect.x + (panelRect.width - tfm.stringWidth(title)) / 2, panelRect.y + 34);

        drawBtn(g, closeXBtn, "X", new Color(56, 30, 42), red, 14, false);

        // Resumen estadístico global
        drawSummaryStrip(g, panelRect.x + 18, panelRect.y + 50, panelRect.width - 36, 48,
            gold, cyan, green, highContrast);

        // Barra de filtros y ordenación
        drawBtn(g, filterAllBtn, "TODAS (" + records.size() + ")",
            filterMode == FilterMode.ALL ? new Color(36, 72, 86) : new Color(30, 28, 48),
            filterMode == FilterMode.ALL ? cyan : new Color(90, 96, 130), 12,
            filterMode == FilterMode.ALL);

        int wins = 0;
        for (RunRecord r : records) if (r.victory) wins++;
        drawBtn(g, filterWinBtn, "VICTORIAS (" + wins + ")",
            filterMode == FilterMode.VICTORIES ? new Color(34, 82, 62) : new Color(30, 28, 48),
            filterMode == FilterMode.VICTORIES ? green : new Color(90, 96, 130), 12,
            filterMode == FilterMode.VICTORIES);

        drawBtn(g, sortBtn, "Orden: " + sortMode.label + " [O]",
            new Color(34, 30, 58), new Color(140, 155, 210), 12, false);

        drawBtn(g, clearBtn,
            confirmClear ? "¿CONFIRMAR?" : "LIMPIAR",
            confirmClear ? new Color(110, 32, 42) : new Color(46, 30, 44),
            confirmClear ? gold : (records.isEmpty() ? Color.DARK_GRAY : red),
            12, confirmClear);

        // Cabecera de tabla
        int hx = tableArea.x;
        int hy = panelRect.y + 152;
        int hw = tableArea.width;
        g.setColor(new Color(14, 12, 24));
        g.fillRoundRect(hx, hy, hw, 28, 6, 6);
        g.setColor(new Color(70, 76, 112));
        g.drawRoundRect(hx, hy, hw, 28, 6, 6);

        int[] colX = computeColumnX(hx, hw);
        String[] headers = {"FECHA", "MODO", "PISO", "ARMA", "BAJAS", "COMBO", "ORO", "REL.", "SEMILLA"};
        g.setFont(new Font("Monospaced", Font.BOLD, 11));
        g.setColor(new Color(175, 190, 225));
        for (int i = 0; i < headers.length; i++) {
            g.drawString(headers[i], colX[i] + 6, hy + 18);
        }

        // Filas
        if (viewList.isEmpty()) {
            g.setColor(highContrast ? new Color(18, 16, 28) : new Color(28, 24, 44));
            g.fillRoundRect(tableArea.x, tableArea.y, tableArea.width, 120, 10, 10);
            g.setFont(new Font("Monospaced", Font.BOLD, 15));
            g.setColor(new Color(155, 165, 195));
            String emptyMsg = records.isEmpty()
                ? "Todavía no hay partidas registradas."
                : "No hay partidas que coincidan con este filtro.";
            FontMetrics efm = g.getFontMetrics();
            g.drawString(emptyMsg, tableArea.x + (tableArea.width - efm.stringWidth(emptyMsg)) / 2, tableArea.y + 56);
            g.setFont(new Font("Monospaced", Font.PLAIN, 12));
            g.setColor(new Color(120, 130, 160));
            String sub = "Al terminar una partida se guardará aquí con su semilla y build.";
            efm = g.getFontMetrics();
            g.drawString(sub, tableArea.x + (tableArea.width - efm.stringWidth(sub)) / 2, tableArea.y + 82);
        } else {
            int start = page * ROWS_PER_PAGE;
            Font rowFont = new Font("Monospaced", Font.PLAIN, 12);
            Font rowBold = new Font("Monospaced", Font.BOLD, 12);
            for (int i = 0; i < ROWS_PER_PAGE; i++) {
                int idx = start + i;
                if (idx >= viewList.size()) break;
                RunRecord r = viewList.get(idx);
                Rectangle row = getRowBounds(i);
                boolean selected = (idx == selectedInView);
                boolean hover = (i == hoveredRow);

                Color bg;
                if (selected) bg = highContrast ? new Color(36, 48, 72) : new Color(40, 44, 78);
                else if (hover) bg = new Color(36, 32, 58);
                else bg = (i % 2 == 0) ? new Color(28, 24, 44) : new Color(24, 21, 38);

                g.setColor(bg);
                g.fillRoundRect(row.x, row.y, row.width, row.height, 8, 8);
                g.setColor(selected ? cyan : (r.victory ? new Color(65, 165, 120) : new Color(56, 58, 88)));
                g.setStroke(new BasicStroke(selected ? 2f : 1f));
                g.drawRoundRect(row.x, row.y, row.width, row.height, 8, 8);
                g.setStroke(new BasicStroke(1f));

                int ty = row.y + 26;
                g.setFont(rowFont);
                FontMetrics fm = g.getFontMetrics();

                g.setColor(new Color(185, 192, 215));
                g.drawString(truncate(fm, r.timestamp, colX[1] - colX[0] - 10), colX[0] + 6, ty);

                g.setColor(Color.WHITE);
                g.drawString(truncate(fm, r.modeLabel, colX[2] - colX[1] - 10), colX[1] + 6, ty);

                g.setFont(rowBold);
                fm = g.getFontMetrics();
                g.setColor(r.victory ? green : cyan);
                String floorTxt = r.victory ? ("V·P" + r.floor) : ("P" + r.floor);
                g.drawString(truncate(fm, floorTxt, colX[3] - colX[2] - 10), colX[2] + 6, ty);

                g.setFont(rowFont);
                fm = g.getFontMetrics();
                g.setColor(new Color(225, 225, 240));
                g.drawString(truncate(fm, r.weaponName, colX[4] - colX[3] - 10), colX[3] + 6, ty);

                g.setColor(Color.WHITE);
                g.drawString(Integer.toString(r.kills), colX[4] + 6, ty);

                g.setColor(tint(new Color(255, 185, 80), settings));
                g.drawString("x" + r.bestCombo, colX[5] + 6, ty);

                g.setColor(gold);
                g.drawString(r.goldEarned + "G", colX[6] + 6, ty);

                g.setColor(new Color(190, 200, 235));
                g.drawString(Integer.toString(r.relicCount), colX[7] + 6, ty);

                g.setFont(rowBold);
                fm = g.getFontMetrics();
                g.setColor(cyan);
                g.drawString(truncate(fm, "#" + r.seedCode, (hx + hw) - colX[8] - 10), colX[8] + 6, ty);
            }
        }

        // Franja de detalle de partida seleccionada + botón copiar semilla
        int detailY = panelRect.y + 465;
        g.setColor(new Color(16, 14, 28));
        g.fillRoundRect(panelRect.x + 18, detailY, panelRect.width - 36, 30, 8, 8);
        g.setFont(new Font("Monospaced", Font.PLAIN, 12));
        if (selectedInView >= 0 && selectedInView < viewList.size()) {
            RunRecord sel = viewList.get(selectedInView);
            String dur = sel.durationSeconds > 0
                ? String.format("  •  Duración: %02d:%02d", sel.durationSeconds / 60, sel.durationSeconds % 60)
                : "";
            String stateTxt = sel.victory ? "Victoria" : "Derrota/Retirada";
            g.setColor(new Color(205, 212, 235));
            String info = stateTxt + "  •  " + sel.modeLabel + "  •  Semilla #" + sel.seedCode + dur;
            g.drawString(truncate(g.getFontMetrics(), info, panelRect.width - 216), panelRect.x + 30, detailY + 19);
            drawBtn(g, copySeedBtn, "[C] COPIAR SEMILLA", new Color(36, 62, 82), cyan, 11, false);
        } else {
            g.setColor(Color.GRAY);
            g.drawString("Selecciona una partida para consultar sus detalles o copiar su semilla.", panelRect.x + 30, detailY + 19);
        }

        // Pie: paginación, feedback y cerrar
        int totalPages = getTotalPages();
        drawBtn(g, prevPageBtn, "◄ ANTERIOR", page > 0 ? new Color(38, 34, 62) : new Color(28, 26, 38),
            page > 0 ? cyan : Color.DARK_GRAY, 12, false);
        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(Color.WHITE);
        String pageStr = (page + 1) + " / " + totalPages;
        FontMetrics pfm = g.getFontMetrics();
        g.drawString(pageStr, prevPageBtn.x + prevPageBtn.width + (nextPageBtn.x - (prevPageBtn.x + prevPageBtn.width) - pfm.stringWidth(pageStr)) / 2,
            prevPageBtn.y + 22);
        drawBtn(g, nextPageBtn, "SIGUIENTE ►", page + 1 < totalPages ? new Color(38, 34, 62) : new Color(28, 26, 38),
            page + 1 < totalPages ? cyan : Color.DARK_GRAY, 12, false);

        if (feedbackTimer > 0 && !feedback.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.BOLD, 12));
            g.setColor(feedbackColor);
            FontMetrics fbm = g.getFontMetrics();
            int availLeft = nextPageBtn.x + nextPageBtn.width + 12;
            int availRight = closeBtn.x - 12;
            int fx = availLeft + Math.max(0, (availRight - availLeft - fbm.stringWidth(feedback)) / 2);
            g.drawString(truncate(fbm, feedback, availRight - availLeft), fx, prevPageBtn.y + 22);
        }

        drawBtn(g, closeBtn, "CERRAR [ESC]", new Color(48, 42, 68), new Color(195, 200, 225), 13, false);
    }

    private void drawSummaryStrip(Graphics2D g, int x, int y, int w, int h,
                                  Color gold, Color cyan, Color green, boolean highContrast) {
        int totalRuns = records.size();
        int wins = 0;
        int bestFloor = 0;
        int totalKills = 0;
        int bestCombo = 0;
        int totalGold = 0;

        for (RunRecord r : records) {
            if (r.victory) wins++;
            if (r.floor > bestFloor) bestFloor = r.floor;
            totalKills += r.kills;
            if (r.bestCombo > bestCombo) bestCombo = r.bestCombo;
            totalGold += r.goldEarned;
        }
        int avgGold = (totalRuns == 0) ? 0 : (totalGold / totalRuns);

        String[] labels = {"PARTIDAS", "VICTORIAS", "MEJOR PISO", "BAJAS (HIST.)", "COMBO MÁX", "ORO MEDIO"};
        String[] values = {
            Integer.toString(totalRuns),
            Integer.toString(wins),
            bestFloor == 0 ? "-" : "P" + bestFloor,
            Integer.toString(totalKills),
            "x" + bestCombo,
            avgGold + "G"
        };
        Color[] cols = {Color.WHITE, green, cyan, Color.WHITE, gold, gold};

        int gap = 8;
        int cardW = (w - gap * (labels.length - 1)) / labels.length;
        for (int i = 0; i < labels.length; i++) {
            int cx = x + i * (cardW + gap);
            g.setColor(highContrast ? new Color(20, 18, 32) : new Color(30, 26, 48));
            g.fillRoundRect(cx, y, cardW, h, 8, 8);
            g.setColor(new Color(72, 78, 114));
            g.drawRoundRect(cx, y, cardW, h, 8, 8);

            g.setFont(new Font("Monospaced", Font.PLAIN, 10));
            g.setColor(new Color(165, 175, 205));
            FontMetrics lfm = g.getFontMetrics();
            g.drawString(labels[i], cx + (cardW - lfm.stringWidth(labels[i])) / 2, y + 17);

            g.setFont(new Font("Monospaced", Font.BOLD, 16));
            g.setColor(cols[i]);
            FontMetrics vfm = g.getFontMetrics();
            g.drawString(values[i], cx + (cardW - vfm.stringWidth(values[i])) / 2, y + 38);
        }
    }

    private int[] computeColumnX(int startX, int totalW) {
        double[] weights = {0.135, 0.145, 0.080, 0.210, 0.075, 0.075, 0.090, 0.065, 0.125};
        int[] xs = new int[weights.length];
        double acc = 0;
        for (int i = 0; i < weights.length; i++) {
            xs[i] = startX + (int) Math.round(totalW * acc);
            acc += weights[i];
        }
        return xs;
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

    private static int parseInt(String raw, int fallback) {
        if (raw == null) return fallback;
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}