package cryptclimber.config;

import java.awt.Color;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;

public class SettingsManager {

    private static final String SETTINGS_FILE = "cryptclimber_settings.properties";

    public enum ColorblindMode {
        NONE("Ninguno"),
        PROTANOPIA("Protanopia"),
        DEUTERANOPIA("Deuteranopia"),
        TRITANOPIA("Tritanopia");

        public final String label;

        ColorblindMode(String label) {
            this.label = label;
        }
    }

    public enum UltimateChargeMode {
        HYBRID("Híbrida"),
        KILLS_ONLY("Solo bajas"),
        DAMAGE_ONLY("Solo daño");

        public final String label;

        UltimateChargeMode(String label) {
            this.label = label;
        }
    }

    public enum SettingId {
        SFX_VOLUME("Volumen SFX"),
        SCREEN_SHAKE("Temblor de cámara"),
        SHAKE_INTENSITY("Intensidad temblor"),
        HIT_STOP("Pausa de impacto"),
        PARTICLES("Partículas"),
        FLOATING_TEXT("Texto flotante"),
        COMPACT_NUMBERS("Daño compacto"),
        HIGH_CONTRAST_CARDS("Tarjetas alto contraste"),
        COLORBLIND_MODE("Daltonismo"),
        SHOW_FPS("Mostrar FPS"),
        SHOW_COMBO_BADGE("Insignia de combo"),
        AUTO_PAUSE_FOCUS("Auto-pausa sin foco"),
        TARGET_FPS("Objetivo de FPS"),
        ULTIMATE_CHARGE_MODE("Recarga Ultimate");

        public final String label;

        SettingId(String label) {
            this.label = label;
        }
    }

    // Audio
    private double sfxVolume = 1.0;

    // Visuales y Game Feel
    private boolean screenShakeEnabled = true;
    private double shakeIntensity = 1.0;
    private boolean hitStopEnabled = true;
    private boolean particlesEnabled = true;
    private boolean floatingTextEnabled = true;
    private boolean compactDamageNumbers = false;
    private boolean highContrastCards = false;
    private ColorblindMode colorblindMode = ColorblindMode.NONE;

    // Calidad de vida, rendimiento y jugabilidad
    private boolean showFpsCounter = false;
    private boolean showComboBadge = true;
    private boolean autoPauseOnFocusLoss = true;
    private int targetFps = 60;
    private UltimateChargeMode ultimateChargeMode = UltimateChargeMode.HYBRID;

    public void load() {
        File file = new File(SETTINGS_FILE);
        if (!file.exists()) return;

        Properties props = new Properties();
        try (InputStream in = new FileInputStream(file);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
            sfxVolume = clampDouble(parseDouble(props.getProperty("sfxVolume"), 1.0), 0.0, 1.0);
            screenShakeEnabled = parseBool(props.getProperty("screenShakeEnabled"), true);
            shakeIntensity = clampDouble(parseDouble(props.getProperty("shakeIntensity"), 1.0), 0.25, 1.5);
            hitStopEnabled = parseBool(props.getProperty("hitStopEnabled"), true);
            particlesEnabled = parseBool(props.getProperty("particlesEnabled"), true);
            floatingTextEnabled = parseBool(props.getProperty("floatingTextEnabled"), true);
            compactDamageNumbers = parseBool(props.getProperty("compactDamageNumbers"), false);
            highContrastCards = parseBool(props.getProperty("highContrastCards"), false);
            colorblindMode = parseEnum(ColorblindMode.class, props.getProperty("colorblindMode"), ColorblindMode.NONE);
            showFpsCounter = parseBool(props.getProperty("showFpsCounter"), false);
            showComboBadge = parseBool(props.getProperty("showComboBadge"), true);
            autoPauseOnFocusLoss = parseBool(props.getProperty("autoPauseOnFocusLoss"), true);
            int fps = parseInt(props.getProperty("targetFps"), 60);
            targetFps = (fps >= 100) ? 120 : 60;
            ultimateChargeMode = parseEnum(
                UltimateChargeMode.class,
                props.getProperty("ultimateChargeMode"),
                UltimateChargeMode.HYBRID
            );
        } catch (IOException ignored) {
            // Si el archivo falla al leer, se mantienen los valores por defecto.
        }
    }

    public void save() {
        Properties props = new Properties();
        props.setProperty("sfxVolume", String.format(Locale.ROOT, "%.2f", sfxVolume));
        props.setProperty("screenShakeEnabled", Boolean.toString(screenShakeEnabled));
        props.setProperty("shakeIntensity", String.format(Locale.ROOT, "%.2f", shakeIntensity));
        props.setProperty("hitStopEnabled", Boolean.toString(hitStopEnabled));
        props.setProperty("particlesEnabled", Boolean.toString(particlesEnabled));
        props.setProperty("floatingTextEnabled", Boolean.toString(floatingTextEnabled));
        props.setProperty("compactDamageNumbers", Boolean.toString(compactDamageNumbers));
        props.setProperty("highContrastCards", Boolean.toString(highContrastCards));
        props.setProperty("colorblindMode", colorblindMode.name());
        props.setProperty("showFpsCounter", Boolean.toString(showFpsCounter));
        props.setProperty("showComboBadge", Boolean.toString(showComboBadge));
        props.setProperty("autoPauseOnFocusLoss", Boolean.toString(autoPauseOnFocusLoss));
        props.setProperty("targetFps", Integer.toString(targetFps));
        props.setProperty("ultimateChargeMode", ultimateChargeMode.name());

        try (OutputStream out = new FileOutputStream(SETTINGS_FILE);
             Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
            props.store(writer, "Crypt Climber - Configuracion de usuario");
        } catch (IOException ignored) {
        }
    }

    public void resetDefaults() {
        sfxVolume = 1.0;
        screenShakeEnabled = true;
        shakeIntensity = 1.0;
        hitStopEnabled = true;
        particlesEnabled = true;
        floatingTextEnabled = true;
        compactDamageNumbers = false;
        highContrastCards = false;
        colorblindMode = ColorblindMode.NONE;
        showFpsCounter = false;
        showComboBadge = true;
        autoPauseOnFocusLoss = true;
        targetFps = 60;
        ultimateChargeMode = UltimateChargeMode.HYBRID;
        save();
    }

    public void cycleSetting(SettingId id, int dir) {
        int step = (dir >= 0) ? 1 : -1;
        switch (id) {
            case SFX_VOLUME:
                sfxVolume = clampDouble(Math.round((sfxVolume + step * 0.1) * 10.0) / 10.0, 0.0, 1.0);
                break;
            case SCREEN_SHAKE:
                screenShakeEnabled = !screenShakeEnabled;
                break;
            case SHAKE_INTENSITY:
                shakeIntensity = clampDouble(Math.round((shakeIntensity + step * 0.25) * 100.0) / 100.0, 0.25, 1.5);
                break;
            case HIT_STOP:
                hitStopEnabled = !hitStopEnabled;
                break;
            case PARTICLES:
                particlesEnabled = !particlesEnabled;
                break;
            case FLOATING_TEXT:
                floatingTextEnabled = !floatingTextEnabled;
                break;
            case COMPACT_NUMBERS:
                compactDamageNumbers = !compactDamageNumbers;
                break;
            case HIGH_CONTRAST_CARDS:
                highContrastCards = !highContrastCards;
                break;
            case COLORBLIND_MODE: {
                ColorblindMode[] vals = ColorblindMode.values();
                int next = (colorblindMode.ordinal() + step + vals.length) % vals.length;
                colorblindMode = vals[next];
                break;
            }
            case SHOW_FPS:
                showFpsCounter = !showFpsCounter;
                break;
            case SHOW_COMBO_BADGE:
                showComboBadge = !showComboBadge;
                break;
            case AUTO_PAUSE_FOCUS:
                autoPauseOnFocusLoss = !autoPauseOnFocusLoss;
                break;
            case TARGET_FPS:
                targetFps = (targetFps == 60) ? 120 : 60;
                break;
            case ULTIMATE_CHARGE_MODE: {
                UltimateChargeMode[] vals = UltimateChargeMode.values();
                int next = (ultimateChargeMode.ordinal() + step + vals.length) % vals.length;
                ultimateChargeMode = vals[next];
                break;
            }
        }
        save();
    }

    public String getDisplayValue(SettingId id) {
        switch (id) {
            case SFX_VOLUME:           return Math.round(sfxVolume * 100) + "%";
            case SCREEN_SHAKE:         return onOff(screenShakeEnabled);
            case SHAKE_INTENSITY:      return Math.round(shakeIntensity * 100) + "%";
            case HIT_STOP:             return onOff(hitStopEnabled);
            case PARTICLES:            return onOff(particlesEnabled);
            case FLOATING_TEXT:        return onOff(floatingTextEnabled);
            case COMPACT_NUMBERS:      return onOff(compactDamageNumbers);
            case HIGH_CONTRAST_CARDS:  return onOff(highContrastCards);
            case COLORBLIND_MODE:      return colorblindMode.label;
            case SHOW_FPS:             return onOff(showFpsCounter);
            case SHOW_COMBO_BADGE:     return onOff(showComboBadge);
            case AUTO_PAUSE_FOCUS:     return onOff(autoPauseOnFocusLoss);
            case TARGET_FPS:           return targetFps + " FPS";
            case ULTIMATE_CHARGE_MODE: return ultimateChargeMode.label;
            default:                   return "";
        }
    }

    /**
     * Ajusta un color de acento/rareza para mejorar contraste según el modo de daltonismo.
     */
    public Color applyColorblindFilter(Color c) {
        if (c == null || colorblindMode == ColorblindMode.NONE) return c;
        double r = c.getRed();
        double g = c.getGreen();
        double b = c.getBlue();
        double nr = r, ng = g, nb = b;

        switch (colorblindMode) {
            case PROTANOPIA: {
                nr = 0.567 * r + 0.433 * g;
                ng = 0.558 * r + 0.442 * g;
                nb = 0.242 * g + 0.758 * b;
                double ep = r - nr;
                ng += ep * 0.7;
                nb += ep * 0.7;
                break;
            }
            case DEUTERANOPIA: {
                nr = 0.625 * r + 0.375 * g;
                ng = 0.700 * r + 0.300 * g;
                nb = 0.300 * g + 0.700 * b;
                double ed = g - ng;
                nr += ed * 0.7;
                nb += ed * 0.7;
                break;
            }
            case TRITANOPIA: {
                nr = 0.950 * r + 0.050 * g;
                ng = 0.433 * g + 0.567 * b;
                nb = 0.475 * g + 0.525 * b;
                double et = b - nb;
                nr += et * 0.7;
                ng += et * 0.7;
                break;
            }
            default:
                return c;
        }
        return new Color(clampByte(nr), clampByte(ng), clampByte(nb), c.getAlpha());
    }

    public String formatDamage(double amount) {
        long val = Math.round(amount);
        if (!compactDamageNumbers || val < 1000) return Long.toString(val);
        if (val < 10000) return String.format(Locale.ROOT, "%.1fk", val / 1000.0);
        return (val / 1000) + "k";
    }

    public double scaleShakePower(double basePower) {
        return screenShakeEnabled ? basePower * shakeIntensity : 0.0;
    }

    public int getFrameDelayMs() {
        return (targetFps >= 120) ? 8 : 16;
    }

    // Getters
    public double getSfxVolume() { return sfxVolume; }
    public boolean isScreenShakeEnabled() { return screenShakeEnabled; }
    public double getShakeIntensity() { return shakeIntensity; }
    public boolean isHitStopEnabled() { return hitStopEnabled; }
    public boolean isParticlesEnabled() { return particlesEnabled; }
    public boolean isFloatingTextEnabled() { return floatingTextEnabled; }
    public boolean isCompactDamageNumbers() { return compactDamageNumbers; }
    public boolean isHighContrastCards() { return highContrastCards; }
    public ColorblindMode getColorblindMode() { return colorblindMode; }
    public boolean isShowFpsCounter() { return showFpsCounter; }
    public boolean isShowComboBadge() { return showComboBadge; }
    public boolean isAutoPauseOnFocusLoss() { return autoPauseOnFocusLoss; }
    public int getTargetFps() { return targetFps; }
    public UltimateChargeMode getUltimateChargeMode() { return ultimateChargeMode; }

    private static String onOff(boolean v) {
        return v ? "ON" : "OFF";
    }

    private static int clampByte(double v) {
        return Math.max(0, Math.min(255, (int) Math.round(v)));
    }

    private static double clampDouble(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static boolean parseBool(String s, boolean fallback) {
        if (s == null) return fallback;
        return Boolean.parseBoolean(s.trim());
    }

    private static int parseInt(String s, int fallback) {
        if (s == null) return fallback;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String s, double fallback) {
        if (s == null) return fallback;
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String s, E fallback) {
        if (s == null) return fallback;
        try {
            return Enum.valueOf(type, s.trim());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}