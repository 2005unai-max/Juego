package cryptclimber.config;

import java.awt.event.KeyEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

public class KeybindManager {

    private static final String KEYBINDS_FILE = "cryptclimber_keybinds.properties";
    public static final int UNBOUND = -1;

    public enum Context {
        GLOBAL,
        GAMEPLAY,
        MENU
    }

    public enum Action {
        MOVE_LEFT("Mover izquierda", Context.GAMEPLAY, KeyEvent.VK_A, KeyEvent.VK_LEFT),
        MOVE_RIGHT("Mover derecha", Context.GAMEPLAY, KeyEvent.VK_D, KeyEvent.VK_RIGHT),
        JUMP("Saltar", Context.GAMEPLAY, KeyEvent.VK_W, KeyEvent.VK_SPACE),
        DROP_THROUGH("Bajar plataforma", Context.GAMEPLAY, KeyEvent.VK_S, KeyEvent.VK_DOWN),
        DASH("Dash / Esquiva", Context.GAMEPLAY, KeyEvent.VK_K, KeyEvent.VK_SHIFT),
        FORGE_WEAPON("Forjar arma", Context.GAMEPLAY, KeyEvent.VK_F, UNBOUND),
        ULTIMATE("Habilidad definitiva", Context.GAMEPLAY, KeyEvent.VK_E, UNBOUND),
        PAUSE("Pausa", Context.GAMEPLAY, KeyEvent.VK_P, KeyEvent.VK_ESCAPE),

        MENU_SWORD("Elegir Espada", Context.MENU, KeyEvent.VK_Q, UNBOUND),
        MENU_RANGED("Elegir Ballesta", Context.MENU, KeyEvent.VK_E, UNBOUND),
        OPEN_MODES("Modos y semilla", Context.MENU, KeyEvent.VK_G, UNBOUND),
        OPEN_HISTORY("Historial de runs", Context.MENU, KeyEvent.VK_L, UNBOUND),

        TOGGLE_BUILD("Ver build / sinergias", Context.GLOBAL, KeyEvent.VK_TAB, UNBOUND),
        TOGGLE_SETTINGS("Ajustes y controles", Context.GLOBAL, KeyEvent.VK_O, UNBOUND),
        TOGGLE_MUTE("Silenciar audio", Context.GLOBAL, KeyEvent.VK_M, UNBOUND);

        public final String label;
        public final Context context;
        public final int defaultPrimary;
        public final int defaultSecondary;

        Action(String label, Context context, int defaultPrimary, int defaultSecondary) {
            this.label = label;
            this.context = context;
            this.defaultPrimary = defaultPrimary;
            this.defaultSecondary = defaultSecondary;
        }
    }

    public enum RebindStatus {
        NONE,
        CANCELLED,
        ASSIGNED,
        SWAPPED,
        INVALID
    }

    public static final class RebindResult {
        public final RebindStatus status;
        public final String message;

        public RebindResult(RebindStatus status, String message) {
            this.status = status;
            this.message = message;
        }
    }

    private final Map<Action, Integer> primaryKeys = new EnumMap<>(Action.class);
    private final Map<Action, Integer> secondaryKeys = new EnumMap<>(Action.class);

    private Action rebindingAction = null;
    private boolean rebindingSecondary = false;

    public KeybindManager() {
        applyDefaultsInMemory();
    }

    private void applyDefaultsInMemory() {
        for (Action a : Action.values()) {
            primaryKeys.put(a, a.defaultPrimary);
            secondaryKeys.put(a, a.defaultSecondary);
        }
    }

    public void load() {
        applyDefaultsInMemory();
        File file = new File(KEYBINDS_FILE);
        if (!file.exists()) return;

        Properties props = new Properties();
        try (InputStream in = new FileInputStream(file);
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            props.load(reader);
            for (Action a : Action.values()) {
                primaryKeys.put(a, parseKey(props.getProperty(a.name() + ".primary"), a.defaultPrimary));
                secondaryKeys.put(a, parseKey(props.getProperty(a.name() + ".secondary"), a.defaultSecondary));
            }
        } catch (IOException ignored) {
        }
    }

    public void save() {
        Properties props = new Properties();
        for (Action a : Action.values()) {
            props.setProperty(a.name() + ".primary", Integer.toString(getPrimary(a)));
            props.setProperty(a.name() + ".secondary", Integer.toString(getSecondary(a)));
        }
        try (OutputStream out = new FileOutputStream(KEYBINDS_FILE);
             Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
            props.store(writer, "Crypt Climber - Controles personalizados");
        } catch (IOException ignored) {
        }
    }

    public void resetDefaults() {
        cancelRebind();
        applyDefaultsInMemory();
        save();
    }

    public int getPrimary(Action action) {
        return primaryKeys.getOrDefault(action, action.defaultPrimary);
    }

    public int getSecondary(Action action) {
        return secondaryKeys.getOrDefault(action, action.defaultSecondary);
    }

    public boolean matches(Action action, int keyCode) {
        if (keyCode == UNBOUND) return false;
        return getPrimary(action) == keyCode || getSecondary(action) == keyCode;
    }

    public boolean isPressed(Action action, Set<Integer> pressedKeys) {
        int p = getPrimary(action);
        int s = getSecondary(action);
        return (p != UNBOUND && pressedKeys.contains(p))
            || (s != UNBOUND && pressedKeys.contains(s));
    }

    public void startRebind(Action action, boolean secondarySlot) {
        this.rebindingAction = action;
        this.rebindingSecondary = secondarySlot;
    }

    public void cancelRebind() {
        this.rebindingAction = null;
        this.rebindingSecondary = false;
    }

    public boolean isRebinding() {
        return rebindingAction != null;
    }

    public Action getRebindingAction() {
        return rebindingAction;
    }

    public boolean isRebindingSecondary() {
        return rebindingSecondary;
    }

    public RebindResult consumeRebindKey(int keyCode) {
        if (rebindingAction == null) {
            return new RebindResult(RebindStatus.NONE, "");
        }
        if (keyCode == KeyEvent.VK_ESCAPE) {
            cancelRebind();
            return new RebindResult(RebindStatus.CANCELLED, "Reasignación cancelada.");
        }
        if (keyCode == KeyEvent.VK_BACK_SPACE || keyCode == KeyEvent.VK_DELETE) {
            if (rebindingSecondary) {
                secondaryKeys.put(rebindingAction, UNBOUND);
                String name = rebindingAction.label;
                cancelRebind();
                save();
                return new RebindResult(RebindStatus.ASSIGNED, "Tecla secundaria eliminada en " + name + ".");
            }
            return new RebindResult(RebindStatus.INVALID, "La tecla principal no puede quedar vacía.");
        }
        if (isInvalidKey(keyCode)) {
            return new RebindResult(RebindStatus.INVALID, "Tecla no válida. Pulsa otra o ESC.");
        }

        Action target = rebindingAction;
        boolean secSlot = rebindingSecondary;
        Map<Action, Integer> targetMap = secSlot ? secondaryKeys : primaryKeys;
        Map<Action, Integer> oppositeMap = secSlot ? primaryKeys : secondaryKeys;
        int previousKey = targetMap.getOrDefault(target, UNBOUND);

        // Si el jugador pulsa la tecla del otro hueco de la misma acción, se intercambian.
        if (oppositeMap.getOrDefault(target, UNBOUND) == keyCode) {
            oppositeMap.put(target, previousKey);
            targetMap.put(target, keyCode);
            cancelRebind();
            save();
            return new RebindResult(RebindStatus.SWAPPED,
                "Intercambiado en " + target.label + " → " + getKeyLabel(keyCode));
        }

        // Resolución de conflicto solo con acciones que compartan contexto.
        String swappedWith = null;
        for (Action other : Action.values()) {
            if (other == target || !contextsOverlap(target.context, other.context)) continue;
            if (getPrimary(other) == keyCode) {
                primaryKeys.put(other, previousKey);
                swappedWith = other.label;
                break;
            }
            if (getSecondary(other) == keyCode) {
                secondaryKeys.put(other, previousKey);
                swappedWith = other.label;
                break;
            }
        }

        targetMap.put(target, keyCode);
        cancelRebind();
        save();

        if (swappedWith != null) {
            return new RebindResult(RebindStatus.SWAPPED,
                target.label + " → " + getKeyLabel(keyCode) + " (intercambiada con " + swappedWith + ")");
        }
        return new RebindResult(RebindStatus.ASSIGNED,
            target.label + " asignada a " + getKeyLabel(keyCode));
    }

    public String getBindingSummary(Action action) {
        int p = getPrimary(action);
        int s = getSecondary(action);
        if (s == UNBOUND) return getKeyLabel(p);
        return getKeyLabel(p) + " / " + getKeyLabel(s);
    }

    public static String getKeyLabel(int keyCode) {
        if (keyCode == UNBOUND) return "---";
        switch (keyCode) {
            case KeyEvent.VK_SPACE:   return "ESPACIO";
            case KeyEvent.VK_ENTER:   return "INTRO";
            case KeyEvent.VK_ESCAPE:  return "ESC";
            case KeyEvent.VK_SHIFT:   return "SHIFT";
            case KeyEvent.VK_CONTROL: return "CTRL";
            case KeyEvent.VK_ALT:     return "ALT";
            case KeyEvent.VK_TAB:     return "TAB";
            case KeyEvent.VK_LEFT:    return "IZQ";
            case KeyEvent.VK_RIGHT:   return "DER";
            case KeyEvent.VK_UP:      return "ARRIBA";
            case KeyEvent.VK_DOWN:    return "ABAJO";
            default: {
                String txt = KeyEvent.getKeyText(keyCode);
                return txt.length() > 8 ? txt.substring(0, 8) : txt.toUpperCase();
            }
        }
    }

    private static boolean contextsOverlap(Context a, Context b) {
        return a == Context.GLOBAL || b == Context.GLOBAL || a == b;
    }

    private static boolean isInvalidKey(int keyCode) {
        return keyCode == KeyEvent.VK_UNDEFINED
            || keyCode == KeyEvent.VK_WINDOWS
            || keyCode == KeyEvent.VK_CONTEXT_MENU
            || keyCode == KeyEvent.VK_META;
    }

    private static int parseKey(String raw, int fallback) {
        if (raw == null) return fallback;
        try {
            int val = Integer.parseInt(raw.trim());
            return (val == UNBOUND || val > 0) ? val : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}