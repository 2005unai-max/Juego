package cryptclimber.ui;

import cryptclimber.config.GameConfig;
import static cryptclimber.config.GameConfig.*;
import cryptclimber.config.KeybindManager;
import cryptclimber.config.KeybindManager.Action;
import cryptclimber.config.SettingsManager;
import cryptclimber.core.Assets;
import cryptclimber.core.GameModeSystem;
import cryptclimber.core.SaveData;
import cryptclimber.core.SoundFX;
import cryptclimber.model.Effects.*;
import cryptclimber.model.Enemy;
import cryptclimber.model.Player;
import cryptclimber.model.Projectiles.*;
import cryptclimber.model.Relic;
import cryptclimber.model.WorldItems.*;
import cryptclimber.systems.BiomeBossSystem;
import cryptclimber.systems.ExtraEnemySystem;
import cryptclimber.systems.HeroAppearanceSystem;
import cryptclimber.systems.HeroClassSystem;
import cryptclimber.systems.SynergyRelicSystem;
import cryptclimber.systems.UltimateAbilitySystem;
import cryptclimber.systems.WeaponSystem;
import cryptclimber.world.DynamicWorldSystem;
import cryptclimber.world.LevelManager;
import cryptclimber.world.SpecialRoomSystem;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

public class GamePanel extends JPanel implements ActionListener, KeyListener, MouseListener, MouseMotionListener, MouseWheelListener, FocusListener {

    final Timer timer;
    final Random rand = new Random();
    final Set<Integer> keys = new HashSet<>();
    final Point mousePos = new Point(-1, -1);

    // Escalado proporcional de ventana y pantalla completa (F11)
    private double renderScale = 1.0;
    private double renderOffsetX = 0.0;
    private double renderOffsetY = 0.0;
    private boolean isFullscreen = false;
    private boolean togglingFullscreen = false;
    private Rectangle windowedBounds = null;
    private int prevExtendedState = Frame.NORMAL;

    final SaveData save = new SaveData();
    final Assets assets = new Assets();
    final Player player = new Player();
    final LevelManager level = new LevelManager();
    final UILayout ui = new UILayout();
    final GameRenderer renderer = new GameRenderer();

    // Personalización del héroe y editor de aspecto
    final HeroAppearanceSystem appearance;
    final AppearanceEditorOverlay appearanceEditor;

    // Módulos integrados
    final GameModeSystem gameModes = new GameModeSystem();
    final DynamicWorldSystem dynamicWorld = new DynamicWorldSystem();
    final SpecialRoomSystem specialRooms = new SpecialRoomSystem();
    final AltarControlSystem altarControl = new AltarControlSystem();
    final SpecialRoomSystem.RoomCallbacks roomCallbacks = new SpecialRoomSystem.RoomCallbacks();

    // Los 6 sistemas conectados
    final WeaponSystem weaponSystem = new WeaponSystem();
    final HeroClassSystem heroClass = new HeroClassSystem();
    final UltimateAbilitySystem ultimate = new UltimateAbilitySystem();
    final SynergyRelicSystem synergies = new SynergyRelicSystem();
    final BiomeBossSystem biomeBoss = new BiomeBossSystem();
    final ExtraEnemySystem extraEnemies = new ExtraEnemySystem();

    final AltarControlSystem.ChoiceGenerator altarChoiceGen =
        (f, b, p, s, r) -> synergies.generateEnhancedChoices(f, b, p, s, r);

    // Áreas clicables nuevas (evitan editar UILayout.java)
    final Rectangle menuAppearanceBtn = new Rectangle(16, 22, 180, 44);
    final Rectangle charAppearanceBtn = new Rectangle(40, 14, 160, 36);
    final Rectangle menuMuteSafeBtn = new Rectangle(GameConfig.WIDTH - 156, 22, 140, 44);
    final Rectangle[] menuWeaponRects = {
        new Rectangle(42, 270, 220, 78),
        new Rectangle(274, 270, 220, 78),
        new Rectangle(506, 270, 220, 78),
        new Rectangle(738, 270, 220, 78)
    };
    final Rectangle[] menuClassRects = {
        new Rectangle(42, 356, 220, 48),
        new Rectangle(274, 356, 220, 48),
        new Rectangle(506, 356, 220, 48),
        new Rectangle(738, 356, 220, 48)
    };
    final Rectangle charClassToggleBtn = new Rectangle(58, 504, 254, 26);
    final Rectangle hudUltClick = new Rectangle(512, 9, 96, 22);

    // Calidad de vida, ajustes y overlays (Lote 3)
    final SettingsManager settings = new SettingsManager();
    final KeybindManager keybinds = new KeybindManager();
    final RunHistoryOverlay runHistory = new RunHistoryOverlay();
    final BuildViewerOverlay buildViewer = new BuildViewerOverlay();
    final SettingsOverlay settingsOverlay = new SettingsOverlay(settings, keybinds);
    final BuildViewerOverlay.BuildExtras buildExtras = new BuildViewerOverlay.BuildExtras();

    State state = State.MENU;
    int floor = 1;
    int bossKillsRun = 0;
    boolean newRecordThisRun = false;
    double animTime = 0;

    // Seguimiento de partida y FPS
    double runElapsedSeconds = 0;
    int runTotalGoldEarned = 0;
    boolean runRecorded = false;
    long lastFrameNs = System.nanoTime();
    double fpsAccumTime = 0;
    int fpsFrameCount = 0;
    int currentFps = 60;

    // Feedback temporal
    String menuFeedback = "";
    Color menuFeedbackColor = new Color(90, 255, 160);
    double menuFeedbackTimer = 0;
    String upgFeedback = "";
    Color upgFeedbackColor = new Color(90, 255, 140);
    double upgFeedbackTimer = 0;
    String shrineFeedback = "";
    Color shrineFeedbackColor = new Color(90, 255, 140);
    double shrineFeedbackTimer = 0;
    String pendingFloorNotice = "";
    boolean shrineWasBoss = false;
    String floorBannerText = "";
    double floorBannerTimer = 0;

    // Game feel
    double hitStopTimer = 0;
    double shakeTimer = 0, shakePower = 0;
    private boolean castingUltimate = false;

    // Cooldowns y rastreo para enemigos extra
    private final Map<ExtraEnemySystem.ExtraEnemy, Double> extraOrbHitCooldowns = new IdentityHashMap<>();
    private final Map<ExtraEnemySystem.ExtraEnemy, Double> extraDashHitCooldowns = new IdentityHashMap<>();
    private final Map<PlayerProjectile, Set<ExtraEnemySystem.ExtraEnemy>> projExtraHits = new IdentityHashMap<>();

    // Entidades activas
    final List<Enemy> enemies = new ArrayList<>();
    final List<EnemyOrb> enemyOrbs = new ArrayList<>();
    final List<PlayerProjectile> playerProjectiles = new ArrayList<>();
    final List<Chest> chests = new ArrayList<>();
    final List<Coin> coins = new ArrayList<>();
    final List<Potion> potions = new ArrayList<>();
    final List<Particle> particles = new ArrayList<>();
    final List<AmbientParticle> ambient = new ArrayList<>();
    final List<Afterimage> ghosts = new ArrayList<>();
    final List<FloatingText> texts = new ArrayList<>();
    List<Relic> shrineChoices = new ArrayList<>();

    public GamePanel() {
        setPreferredSize(new Dimension(GameConfig.WIDTH, GameConfig.HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        addKeyListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        addMouseWheelListener(this);
        addFocusListener(this);
        setFocusTraversalKeysEnabled(false); // Necesario para capturar TAB

        for (int i = 0; i < 28; i++) {
            ambient.add(new AmbientParticle(
                rand.nextDouble() * GameConfig.WIDTH,
                rand.nextDouble() * GameConfig.HEIGHT,
                1 + rand.nextInt(3),
                0.4 + rand.nextDouble() * 1.1
            ));
        }

        save.load();
        appearance = new HeroAppearanceSystem(save, assets);
        appearanceEditor = new AppearanceEditorOverlay(appearance, save);
        weaponSystem.load(save);
        save.setActiveWeaponKey(weaponSystem.getSelected().name());
        heroClass.load();
        checkAndFormatUnlocks();

        gameModes.load();
        settings.load();
        ultimate.setChargeMode(settings.getUltimateChargeMode());
        keybinds.load();
        runHistory.load();
        settingsOverlay.setOnSettingsChanged(this::applySettings);

        roomCallbacks.onForgeWeapon = () -> {
            if (player.weaponLevel >= MAX_WEAPON_LEVEL) {
                double prevDmg = player.weaponDamage;
                player.addWeaponDamageBonus(0.18);
                if (player.weaponDamage > prevDmg + 0.01) {
                    playSfx("upgrade");
                    texts.add(new FloatingText(player.px - 24, player.py - 28,
                        "ARMA MÁX: +18% bono daño", new Color(255, 214, 96), 1.4));
                } else {
                    player.maxHp += 15;
                    player.hp = Math.min(player.maxHp, player.hp + 15);
                    playSfx("potion");
                    texts.add(new FloatingText(player.px - 24, player.py - 28,
                        "ARMA Y DAÑO MÁX: +15 HP máx", new Color(90, 255, 145), 1.4));
                }
                return;
            }
            player.weaponForgeCount++;
            Player.UpgradeSummary sum = weaponSystem.upgradeWeaponLevel(player, save, 1);
            ultimate.setScaling(floor, player.weaponLevel);
            playSfx("forge");
            String fullName = weaponSystem.getWeaponFullName(player)
                + (player.weaponLevel >= MAX_WEAPON_LEVEL ? " [MÁX]" : "");
            texts.add(new FloatingText(player.px - 24, player.py - 28,
                "¡" + fullName + "!", sum.after.color, 1.4));
        };
        roomCallbacks.onMysteryRelic = () -> {
            List<Relic> pool = altarControl.generateFilteredChoices(
                floor, true, player, save, rand, altarChoiceGen, null
            );
            Relic best = null;
            if (pool != null) {
                for (Relic r : pool) {
                    if (r != null && (best == null || r.rarity.ordinal() > best.rarity.ordinal())) {
                        best = r;
                    }
                }
            }
            if (best != null) {
                best.apply.run();
                player.activeRelics.add(new Relic.Badge(best.name, best.color, best.rarity));
                ultimate.setScaling(floor, player.weaponLevel);
                List<SynergyRelicSystem.Synergy> unlockedSyns =
                    synergies.checkAndActivateSynergies(player, ultimate, texts);
                synergies.syncUltimateModifiers(ultimate);
                playSfx((best.isWeaponCard || !unlockedSyns.isEmpty()) ? "forge" : "upgrade");
                texts.add(new FloatingText(player.px - 24, player.py - 28,
                    "¡" + best.name + "!", best.rarity.color, 1.4));
            }
        };
        roomCallbacks.onGrantFloorShield = () -> {
            heroClass.grantFloorShield();
            playSfx("select");
            texts.add(new FloatingText(player.px - 24, player.py - 28,
                "¡ESCUDO DEL PISO ACTIVO!", new Color(115, 195, 255), 1.4));
        };
        roomCallbacks.onFillUltimate = () -> {
            ultimate.fillCharge();
            playSfx("forge");
            texts.add(new FloatingText(player.px - 24, player.py - 28,
                "¡ULTIMATE AL 100%!", new Color(196, 118, 255), 1.4));
        };

        timer = new Timer(settings.getFrameDelayMs(), this);
        timer.start();
    }

    private void applySettings() {
        timer.setDelay(settings.getFrameDelayMs());
        ultimate.setChargeMode(settings.getUltimateChargeMode());
    }

    void refreshBuildExtras() {
        buildExtras.clear();

        buildExtras.weaponFullName = weaponSystem.getWeaponFullName(player);
        switch (weaponSystem.getSelected()) {
            case SPEAR:
                buildExtras.weaponDetail = String.format(Locale.US, "Lanza (alcance %.0f px)",
                    weaponSystem.getSpearLength(player, save));
                break;
            case ORBS:
                buildExtras.weaponDetail = String.format(Locale.US, "Orbes (%d orbes • radio %.0f px)",
                    weaponSystem.getOrbCount(player), weaponSystem.getOrbitRadius(player, save));
                break;
            case CROSSBOW:
                buildExtras.weaponDetail = "Ballesta (" + (1 + player.extraProjectiles)
                    + " proy. • perf. " + player.boltPierce + ")";
                break;
            default:
                buildExtras.weaponDetail = "Espada (radio " + (int) Math.round(player.swordRange) + " px)";
                break;
        }

        buildExtras.className = heroClass.getSelected().displayName;
        buildExtras.hasFloorShield = heroClass.hasFloorShield();
        buildExtras.ultStatus = ultimate.isReady()
            ? "LISTA [E]"
            : String.format(Locale.US, "%d%%", Math.min(99, (int) Math.floor(ultimate.getChargeRatio() * 100.0)));
        buildExtras.ultCostText = ultimate.getCostText();
        buildExtras.ultUses = ultimate.getTimesUsed();

        if (synergies.hasAegis()) {
            buildExtras.aegisReady = synergies.isAegisReady();
            buildExtras.aegisCooldownLeft = synergies.getAegisCooldownLeft();
        }
        buildExtras.ricochetBounces = synergies.getRicochetBounces();
        buildExtras.totalGoldBonusPct = (save.lvlGold * 0.15 + player.runGoldBonus) * 100.0;

        for (SynergyRelicSystem.Synergy syn : synergies.getActiveSynergies()) {
            buildExtras.addSynergy(syn.title, syn.effectDesc, syn.color);
        }
        for (String curseName : specialRooms.getActiveCurses()) {
            buildExtras.addCurse(curseName, "Efecto de pacto maldito activo.", new Color(255, 86, 118));
        }
    }

    private Point toGamePoint(Point p) {
        double s = (renderScale > 0) ? renderScale : 1.0;
        int gx = (int) Math.round((p.x - renderOffsetX) / s);
        int gy = (int) Math.round((p.y - renderOffsetY) / s);
        return new Point(gx, gy);
    }

    private void toggleFullscreen() {
        Window w = SwingUtilities.getWindowAncestor(this);
        if (!(w instanceof JFrame)) return;
        JFrame f = (JFrame) w;

        togglingFullscreen = true;
        keys.clear();
        try {
            if (!isFullscreen) {
                prevExtendedState = f.getExtendedState();
                if ((prevExtendedState & Frame.MAXIMIZED_BOTH) == 0) {
                    windowedBounds = f.getBounds();
                }
                GraphicsConfiguration gc = f.getGraphicsConfiguration();
                Rectangle screenBounds = (gc != null)
                    ? gc.getBounds()
                    : GraphicsEnvironment.getLocalGraphicsEnvironment()
                        .getDefaultScreenDevice().getDefaultConfiguration().getBounds();

                f.dispose();
                f.setUndecorated(true);
                f.setExtendedState(Frame.NORMAL);
                f.setBounds(screenBounds);
                f.setVisible(true);
                isFullscreen = true;
            } else {
                f.dispose();
                f.setUndecorated(false);
                if (windowedBounds != null) {
                    f.setBounds(windowedBounds);
                } else {
                    f.pack();
                    f.setLocationRelativeTo(null);
                }
                f.setExtendedState(
                    (prevExtendedState & Frame.MAXIMIZED_BOTH) != 0 ? Frame.MAXIMIZED_BOTH : Frame.NORMAL
                );
                f.setVisible(true);
                isFullscreen = false;
            }
        } finally {
            lastFrameNs = System.nanoTime();
            SwingUtilities.invokeLater(() -> {
                requestFocusInWindow();
                togglingFullscreen = false;
                repaint();
            });
        }
    }

    private String checkAndFormatUnlocks() {
        List<WeaponSystem.WeaponKind> newWeapons = weaponSystem.checkAutoUnlocks(save);
        List<HeroClassSystem.HeroClass> newClasses = heroClass.checkAutoUnlocks(save, bossKillsRun);
        if (newWeapons.isEmpty() && newClasses.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (WeaponSystem.WeaponKind wk : newWeapons) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append("¡Arma: ").append(wk.displayName).append("!");
        }
        for (HeroClassSystem.HeroClass hc : newClasses) {
            if (sb.length() > 0) sb.append(" • ");
            sb.append("¡Clase: ").append(hc.displayName).append("!");
        }
        return sb.toString();
    }

    private void recordCurrentRun(boolean victory) {
        if (runRecorded) return;
        runRecorded = true;
        runHistory.recordRun(RunHistoryOverlay.RunRecord.createNow(
            gameModes.getShortModeLabel(),
            gameModes.getActiveSeedCode(),
            weaponSystem.getWeaponFullName(player) + " (" + heroClass.getSelected().displayName + ")",
            floor,
            player.kills,
            player.runBestCombo,
            runTotalGoldEarned,
            player.activeRelics.size(),
            victory,
            (int) Math.round(runElapsedSeconds)
        ));
    }

    private void playSfx(String type) {
        if (settings.getSfxVolume() <= 0.001) return;
        SoundFX.play(type, save.muted);
    }

    private void toggleMute() {
        save.toggleMute();
        if (!save.muted) playSfx("select");
    }

    private void setMenuFeedback(String msg, Color col, double dur) {
        menuFeedback = msg;
        menuFeedbackColor = col;
        menuFeedbackTimer = dur;
    }

    private void selectWeaponKind(WeaponSystem.WeaponKind kind) {
        if (kind == null) return;
        if (weaponSystem.selectWeapon(kind, save)) {
            save.setActiveWeaponKey(kind.name());
            playSfx("select");
            setMenuFeedback("Arma equipada: " + kind.displayName, kind.accent, 1.4);
        }
    }

    private void cycleWeapon(int dir) {
        WeaponSystem.WeaponKind wk = weaponSystem.cycleWeapon(dir, save);
        save.setActiveWeaponKey(wk.name());
        playSfx("select");
        setMenuFeedback("Arma equipada: " + wk.displayName, wk.accent, 1.4);
    }

    private void pickMenuWeapon(int idx) {
        WeaponSystem.WeaponKind[] all = WeaponSystem.WeaponKind.values();
        if (idx < 0 || idx >= all.length) return;
        WeaponSystem.WeaponKind kind = all[idx];
        if (weaponSystem.isUnlocked(kind)) {
            selectWeaponKind(kind);
        } else if (weaponSystem.unlockWithGold(kind, save)) {
            weaponSystem.selectWeapon(kind, save);
            save.setActiveWeaponKey(kind.name());
            playSfx("upgrade");
            setMenuFeedback("¡Desbloqueada y equipada: " + kind.displayName + "!", kind.accent, 2.2);
        } else {
            int missing = Math.max(0, kind.goldUnlockCost - save.bankGold);
            setMenuFeedback("Bloqueada: faltan " + missing + "G (o " + kind.unlockHint + ")",
                new Color(255, 110, 120), 2.2);
        }
    }

    private void cycleHeroClass(int dir) {
        HeroClassSystem.HeroClass hc = heroClass.cycleClass(dir);
        playSfx("select");
        setMenuFeedback("Clase elegida: " + hc.displayName + " — " + hc.passiveName, hc.accent, 1.6);
    }

    private void pickMenuClass(int idx) {
        HeroClassSystem.HeroClass[] all = HeroClassSystem.HeroClass.values();
        if (idx < 0 || idx >= all.length) return;
        HeroClassSystem.HeroClass hc = all[idx];
        if (heroClass.isUnlocked(hc)) {
            if (heroClass.selectClass(hc)) playSfx("select");
            setMenuFeedback("Clase elegida: " + hc.displayName + " — " + hc.passiveName, hc.accent, 1.6);
        } else if (heroClass.unlockWithGold(hc, save)) {
            heroClass.selectClass(hc);
            playSfx("upgrade");
            setMenuFeedback("¡Clase desbloqueada: " + hc.displayName + "!", hc.accent, 2.2);
        } else {
            int missing = Math.max(0, hc.goldUnlockCost - save.bankGold);
            setMenuFeedback("Bloqueada: faltan " + missing + "G (o " + hc.unlockHint + ")",
                new Color(255, 110, 120), 2.2);
        }
    }

    private void bankRunGold() {
        player.lastRunGold = player.runGold;
        save.bankGold += player.runGold;
        player.runGold = 0;
        save.save();
        String unlockMsg = checkAndFormatUnlocks();
        if (!unlockMsg.isEmpty()) {
            setMenuFeedback(unlockMsg, new Color(255, 214, 64), 3.4);
        }
    }

    private void buyUpgrade(int idx) {
        WeaponSystem.WeaponKind wk = weaponSystem.getSelected();
        save.setActiveWeaponKey(wk.name());
        SaveData.UpgradeResult res = save.buyUpgrade(idx, wk.name(), wk.displayName);
        upgFeedback = res.message;
        upgFeedbackColor = res.color;
        upgFeedbackTimer = res.success ? 1.8 : 1.6;
        if (res.success) playSfx("upgrade");
    }

    private void startNewRun() {
        keys.clear();
        WeaponSystem.WeaponKind wk = weaponSystem.getSelected();
        save.setActiveWeaponKey(wk.name());
        player.resetForRun(save, wk.name());

        // Orden requerido: resetForRun -> weaponSystem.applyBaseStats -> heroClass.applyToPlayer
        weaponSystem.resetForRun();
        weaponSystem.applyBaseStats(player, save);
        heroClass.applyToPlayer(player);
        ultimate.resetForRun();
        ultimate.setChargeMode(settings.getUltimateChargeMode());
        synergies.resetForRun();
        synergies.syncUltimateModifiers(ultimate);
        biomeBoss.clear();
        extraEnemies.clear();
        extraOrbHitCooldowns.clear();
        extraDashHitCooldowns.clear();
        projExtraHits.clear();
        castingUltimate = false;

        rand.setSeed(gameModes.beginRun());
        gameModes.applyStartingModifiers(player);
        dynamicWorld.resetForRun();
        specialRooms.resetForRun();
        altarControl.resetForRun(3, gameModes.getBossRushStartingFreeRerolls());

        floor = 1;
        bossKillsRun = 0;
        newRecordThisRun = false;
        runElapsedSeconds = 0;
        runTotalGoldEarned = 0;
        runRecorded = false;
        settingsOverlay.close();
        buildViewer.close();
        runHistory.close();
        appearanceEditor.close();

        hitStopTimer = 0;
        shakeTimer = 0;
        shakePower = 0;
        shrineWasBoss = false;
        shrineChoices.clear();
        shrineFeedback = "";
        shrineFeedbackTimer = 0;
        pendingFloorNotice = "";
        texts.clear();
        lastFrameNs = System.nanoTime();

        playSfx("select");
        generateFloor(floor);
        state = State.PLAYING;
    }

    private void generateFloor(int floorNum) {
        if (gameModes.getSelectedMode() != GameModeSystem.GameMode.BOSS_RUSH && floorNum > save.maxFloor) {
            save.maxFloor = floorNum;
            newRecordThisRun = true;
            save.save();
        }

        enemyOrbs.clear();
        playerProjectiles.clear();
        coins.clear();
        potions.clear();
        particles.clear();
        ghosts.clear();
        extraOrbHitCooldowns.clear();
        extraDashHitCooldowns.clear();
        projExtraHits.clear();
        biomeBoss.clear();
        extraEnemies.clear();

        player.attackCooldown = Math.min(0.3, player.attackInterval);
        player.attackTimer = 0;
        player.dashTimer = 0;
        player.jumpBuffer = 0;
        player.dropThroughTimer = 0;
        player.onGround = false;

        int effectiveFloor = gameModes.getEffectiveFloorNumber(floorNum);
        Random floorRand = gameModes.createFloorRandom(floorNum);

        int biome = getBiomeIndex(effectiveFloor);
        boolean isBossFloor = level.generateFloor(effectiveFloor, floorRand, enemies, chests, texts);
        double hpMult = gameModes.getEnemyHpMult() * specialRooms.getEnemyHpMult();
        double spdMult = gameModes.getEnemySpeedMult() * specialRooms.getEnemySpeedMult();
        Enemy floorBoss = null;
        for (Enemy en : enemies) {
            en.maxHp *= hpMult;
            en.hp = en.maxHp;
            en.speed *= spdMult;
            if (en.type == 3 && floorBoss == null) floorBoss = en;
        }

        if (floorBoss != null) {
            biomeBoss.attachBoss(floorBoss, effectiveFloor);
            floorBannerText = gameModes.getFloorProgressLabel(floorNum) + "  —  " + biomeBoss.getBossName();
        } else {
            floorBannerText = gameModes.getFloorProgressLabel(floorNum) + "  —  " + BIOME_NAMES[biome];
        }
        floorBannerTimer = 2.4;

        if (isBossFloor) {
            triggerShake(0.35, 8);
            playSfx("boss");
        }

        player.px = TILE * 2.2;
        player.py = GameConfig.HEIGHT - TILE * 2 - 2;
        player.vx = 0;
        player.vy = 0;
        player.facingRight = true;
        player.invulnTimer = 0.7;

        heroClass.onFloorStart(player, floorNum);
        ultimate.setScaling(floorNum, player.weaponLevel);
        extraEnemies.spawnForFloor(effectiveFloor, isBossFloor, level, player, floorRand, hpMult, spdMult);
        dynamicWorld.spawnForFloor(effectiveFloor, isBossFloor, level, player, floorRand);

        if (!pendingFloorNotice.isEmpty()) {
            texts.add(new FloatingText(player.px - 20, player.py - 32,
                pendingFloorNotice, new Color(255, 175, 82), 2.2));
            pendingFloorNotice = "";
        }
    }

    private void tryForgeWeapon(boolean fromShrine) {
        if (player.weaponLevel >= MAX_WEAPON_LEVEL) {
            String msg = "Tu arma ya está al nivel máximo (Nv." + MAX_WEAPON_LEVEL + ").";
            if (fromShrine) {
                altarControl.clearStatus();
                shrineFeedback = msg;
                shrineFeedbackColor = new Color(220, 204, 150);
                shrineFeedbackTimer = 1.9;
            } else {
                texts.add(new FloatingText(player.px - 22, player.py - 14,
                    "Arma al MÁX (Nv." + MAX_WEAPON_LEVEL + ")", new Color(220, 204, 150), 1.0));
            }
            return;
        }
        int cost = player.getForgeCost();
        if (cost <= 0) {
            if (fromShrine) {
                altarControl.clearStatus();
                shrineFeedback = "No se puede forjar más este arma.";
                shrineFeedbackColor = new Color(220, 204, 150);
                shrineFeedbackTimer = 1.9;
            }
            return;
        }
        if (player.runGold < cost) {
            if (fromShrine) {
                altarControl.clearStatus();
                shrineFeedback = "Te faltan " + (cost - player.runGold) + "G para forjar el arma.";
                shrineFeedbackColor = new Color(255, 95, 110);
                shrineFeedbackTimer = 1.9;
            } else {
                texts.add(new FloatingText(player.px - 18, player.py - 14,
                    "Faltan " + (cost - player.runGold) + "G", new Color(255, 110, 120), 0.85));
            }
            return;
        }
        player.runGold -= cost;
        player.weaponForgeCount++;
        Player.UpgradeSummary sum = weaponSystem.upgradeWeaponLevel(player, save, 1);
        ultimate.setScaling(floor, player.weaponLevel);
        playSfx("forge");

        boolean evolved = (sum.after != sum.before);
        String fullName = weaponSystem.getWeaponFullName(player)
            + (player.weaponLevel >= MAX_WEAPON_LEVEL ? " [MÁX]" : "");
        if (fromShrine) {
            altarControl.clearStatus();
            shrineFeedback = "¡" + fullName + "!  (" + sum.statsText + ")";
            shrineFeedbackColor = sum.after.color;
            shrineFeedbackTimer = 2.6;
        } else {
            spawnParticles(player.px + player.pw / 2.0, player.py + player.ph / 2.0, sum.after.color, evolved ? 26 : 16);
            triggerShake(0.14, evolved ? 6 : 3.5);
            String banner = evolved
                ? "¡EVOLUCIÓN: " + fullName + "!"
                : "¡" + fullName + "!";
            texts.add(new FloatingText(player.px - 28, player.py - 26, banner, sum.after.color, 1.45));
            texts.add(new FloatingText(player.px - 16, player.py - 8, sum.statsText, Color.WHITE, 1.1));
        }
    }

    private void spawnPropLoot(double cx, double cy, int coinCount, boolean dropPotion) {
        for (int i = 0; i < coinCount; i++) {
            coins.add(new Coin(cx, cy, rand.nextInt(150) - 75, -170 - rand.nextInt(110)));
        }
        if (dropPotion) {
            potions.add(new Potion(cx, cy, rand.nextInt(80) - 40, -210));
        }
        playSfx("hit");
    }

    private void advanceToNextFloor() {
        floor++;
        generateFloor(floor);
        state = State.PLAYING;
    }

    private void applyAltarAction(AltarControlSystem.AltarAction act) {
        if (act == null) return;
        if (act.consumed) {
            shrineFeedback = "";
            shrineFeedbackTimer = 0;
        }
        if (act.goldSpent > 0) player.runGold -= act.goldSpent;
        if (act.newChoices != null) shrineChoices = act.newChoices;
        if (act.type == AltarControlSystem.ActionType.REROLL) playSfx("select");
        else if (act.type == AltarControlSystem.ActionType.BANISH_CARD) playSfx("hit");
    }

    private void onSystemEnemyHit(Enemy target, double damage, Color color,
                                  double knockX, double knockY, boolean applyBurn) {
        if (target == null || target.hp <= 0) return;
        damageEnemy(target, damage, color);
        target.vx = knockX;
        target.vy = knockY;
        if (applyBurn) target.burnTimer = 2.5;
    }

    private void handleExtraEnemyKill(double cx, double cy, int coinCount, boolean dropPotion) {
        player.kills++;
        save.totalKills++;
        player.comboCount++;
        player.comboTimer = 3.5;
        if (player.comboCount > player.runBestCombo) player.runBestCombo = player.comboCount;
        if (player.comboCount > save.bestCombo) save.bestCombo = player.comboCount;
        ultimate.onEnemyKilled(false);

        for (int i = 0; i < coinCount; i++) {
            coins.add(new Coin(cx, cy, rand.nextInt(180) - 90, -180 - rand.nextInt(140)));
        }
        if (dropPotion) {
            potions.add(new Potion(cx, cy, rand.nextInt(100) - 50, -220));
        }
        if (player.vampirism) {
            player.vampCounter++;
            if (player.vampCounter >= player.vampInterval) {
                player.vampCounter = 0;
                if (player.hp < player.maxHp) {
                    player.hp = Math.min(player.maxHp, player.hp + player.vampHeal);
                    texts.add(new FloatingText(player.px, player.py - 12,
                        "+" + (int) Math.round(player.vampHeal) + " HP", new Color(90, 255, 140), 0.9));
                }
            }
        }
    }

    private void tryActivateUltimate() {
        if (state != State.PLAYING || !ultimate.isReady()) return;

        WeaponSystem.WeaponKind wk = weaponSystem.getSelected();
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        Enemy nearest = findNearestEnemy();
        double[] nearestPos = findNearestTargetPos();
        double aimAngle = (nearestPos != null)
            ? Math.atan2(nearestPos[1] - cy, nearestPos[0] - cx)
            : (player.facingRight ? 0.0 : Math.PI);

        castingUltimate = true;
        boolean fired;
        try {
            fired = ultimate.tryActivate(
                wk, player, enemies, enemyOrbs, playerProjectiles,
                nearest, this::onSystemEnemyHit, texts
            );
            if (fired) {
                playSfx("forge");
                triggerShake(0.26, 7.5);
                double ultPower = ultimate.getPowerMult();
                if (wk == WeaponSystem.WeaponKind.SWORD) {
                    double rad = Math.min(280.0, Math.max(185.0, player.swordRange * 1.95));
                    biomeBoss.deflectOrbsInRadius(cx, cy, rad * 0.90, this::spawnParticles);
                    extraEnemies.deflectBoltsInRadius(cx, cy, rad * 0.90, this::spawnParticles);
                    extraEnemies.hitInCircle(cx, cy, rad, player.weaponDamage * 2.0 * ultPower,
                        player.fireBlade, player.burnDamage, true,
                        texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
                } else if (wk == WeaponSystem.WeaponKind.SPEAR) {
                    double[] offsets = {0.0, 0.22, -0.22, 0.48, -0.48};
                    double baseLen = Math.max(340.0, Math.min(500.0, player.swordRange * 1.9));
                    double baseDmg = player.weaponDamage * 1.85 * ultPower;
                    Set<ExtraEnemySystem.ExtraEnemy> hitExtras =
                        Collections.newSetFromMap(new IdentityHashMap<>());
                    for (int i = 0; i < offsets.length; i++) {
                        double ang = aimAngle + offsets[i];
                        double len = (i == 0) ? baseLen * 1.18 : baseLen * 0.92;
                        double width = (i == 0) ? 26.0 : 16.0;
                        double ex = cx + Math.cos(ang) * len;
                        double ey = cy + Math.sin(ang) * len;
                        double beamDmg = (i == 0) ? baseDmg * 1.20 : baseDmg * 0.75;
                        List<ExtraEnemySystem.ExtraEnemy> snap = new ArrayList<>(extraEnemies.getEnemies());
                        for (ExtraEnemySystem.ExtraEnemy ee : snap) {
                            if (ee.lethalPrimed || hitExtras.contains(ee)
                                    || !extraEnemies.getEnemies().contains(ee)) continue;
                            if (distancePointToSegment(ee.centerX(), ee.centerY(), cx, cy, ex, ey)
                                    <= width + Math.max(ee.w, ee.h) * 0.42) {
                                hitExtras.add(ee);
                                extraEnemies.damage(ee, beamDmg, cx, cy, Math.cos(ang) * 260, -150,
                                    player.fireBlade, player.burnDamage, true,
                                    texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
                            }
                        }
                    }
                    biomeBoss.deflectOrbsInRadius(cx, cy, 120, this::spawnParticles);
                    extraEnemies.deflectBoltsInRadius(cx, cy, 120, this::spawnParticles);
                } else if (wk == WeaponSystem.WeaponKind.ORBS) {
                    double rad = 240.0;
                    biomeBoss.deflectOrbsInRadius(cx, cy, rad * 1.25, this::spawnParticles);
                    extraEnemies.deflectBoltsInRadius(cx, cy, rad * 1.25, this::spawnParticles);
                    extraEnemies.hitInCircle(cx, cy, rad, player.weaponDamage * 1.75 * ultPower,
                        player.fireBlade, player.burnDamage, true,
                        texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
                }
            }
        } finally {
            castingUltimate = false;
        }
    }

    // =========================================================================
    // BUCLE PRINCIPAL Y FÍSICAS
    // =========================================================================
    @Override
    public void actionPerformed(ActionEvent e) {
        long nowNs = System.nanoTime();
        double dt = Math.max(0.001, Math.min(0.05, (nowNs - lastFrameNs) / 1_000_000_000.0));
        lastFrameNs = nowNs;

        fpsAccumTime += dt;
        fpsFrameCount++;
        if (fpsAccumTime >= 0.5) {
            currentFps = (int) Math.round(fpsFrameCount / fpsAccumTime);
            fpsAccumTime = 0;
            fpsFrameCount = 0;
        }

        boolean uiOverlayOpen = settingsOverlay.isOpen() || buildViewer.isOpen()
            || runHistory.isOpen() || appearanceEditor.isOpen();
        if (state == State.PLAYING && !uiOverlayOpen) {
            if (hitStopTimer > 0) hitStopTimer = Math.max(0, hitStopTimer - dt);
            else updateGame(dt);
        } else if (state != State.PAUSED) {
            animTime += dt;
            int ambBiome = (state == State.MENU) ? 0 : getBiomeIndex(gameModes.getEffectiveFloorNumber(floor));
            updateAmbient(dt, ambBiome);
            if (gameModes.isSelectorOpen()) gameModes.update(dt);
            if (specialRooms.isOpen()) specialRooms.update(dt);
            else if (state == State.SHRINE) altarControl.update(dt);
        }
        if (buildViewer.isOpen()) refreshBuildExtras();
        if (settingsOverlay.isOpen()) settingsOverlay.update(dt);
        if (runHistory.isOpen()) runHistory.update(dt);
        if (appearanceEditor.isOpen()) appearanceEditor.update(dt);
        if (menuFeedbackTimer > 0) menuFeedbackTimer -= dt;
        if (upgFeedbackTimer > 0) upgFeedbackTimer -= dt;
        if (shrineFeedbackTimer > 0) shrineFeedbackTimer -= dt;
        repaint();
    }

    private void updateAmbient(double dt, int biome) {
        for (AmbientParticle ap : ambient) {
            if (biome == 1) {
                ap.y -= (24 * ap.speed) * dt;
                ap.x += Math.sin(animTime * 2 + ap.size) * 14 * dt;
                if (ap.y < -10) { ap.y = GameConfig.HEIGHT + 10; ap.x = rand.nextDouble() * GameConfig.WIDTH; }
            } else if (biome == 2) {
                ap.y += (26 * ap.speed) * dt;
                ap.x += Math.sin(animTime * 1.5 + ap.size) * 20 * dt;
                if (ap.y > GameConfig.HEIGHT + 10) { ap.y = -10; ap.x = rand.nextDouble() * GameConfig.WIDTH; }
            } else {
                ap.y -= (10 * ap.speed) * dt;
                ap.x += Math.cos(animTime + ap.size) * 8 * dt;
                if (ap.y < -10) { ap.y = GameConfig.HEIGHT + 10; ap.x = rand.nextDouble() * GameConfig.WIDTH; }
            }
            if (ap.x < -10) ap.x = GameConfig.WIDTH + 10;
            if (ap.x > GameConfig.WIDTH + 10) ap.x = -10;
        }
    }

    private void updateGame(double dt) {
        runElapsedSeconds += dt;
        animTime += dt;
        updateAmbient(dt, getBiomeIndex(gameModes.getEffectiveFloorNumber(floor)));

        heroClass.update(dt);
        ultimate.update(dt);
        synergies.update(dt, player);
        tickCooldownMap(extraOrbHitCooldowns, dt);
        tickCooldownMap(extraDashHitCooldowns, dt);

        double enemyDt = dt * ultimate.getEnemyTimeScale();

        if (floorBannerTimer > 0) floorBannerTimer -= dt;
        if (shakeTimer > 0) {
            shakeTimer -= dt;
            if (shakeTimer <= 0) {
                shakeTimer = 0;
                shakePower = 0;
            }
        }
        if (player.invulnTimer > 0) player.invulnTimer -= dt;
        if (player.dashCooldown > 0) player.dashCooldown -= dt;
        if (player.attackCooldown > 0) player.attackCooldown -= dt;
        if (player.attackTimer > 0) player.attackTimer -= dt;
        if (player.coyoteTimer > 0) player.coyoteTimer -= dt;
        if (player.jumpBuffer > 0) player.jumpBuffer -= dt;
        if (player.dropThroughTimer > 0) player.dropThroughTimer -= dt;

        if (player.comboTimer > 0) {
            player.comboTimer -= dt;
            if (player.comboTimer <= 0) player.comboCount = 0;
        }

        if (player.hp > 0 && player.hp < player.maxHp) {
            player.hp = Math.min(player.maxHp, player.hp + player.hpRegen * dt);
        }

        double moveDir = 0;
        if (keybinds.isPressed(Action.MOVE_LEFT, keys)) moveDir -= 1;
        if (keybinds.isPressed(Action.MOVE_RIGHT, keys)) moveDir += 1;

        if (player.dashTimer > 0) {
            player.dashTimer -= dt;
            player.vx = (player.facingRight ? 1 : -1) * 690;
            player.vy = 0;
            ghosts.add(new Afterimage(player.px, player.py, player.facingRight, 0.16));
            synergies.onDashActiveTick(player, enemies, this::onSystemEnemyHit);
            if (player.lightningDash) {
                for (Enemy en : enemies) {
                    if (en.hp <= 0 || en.dashHitCd > 0) continue;
                    if (intersects(player.px, player.py, player.pw, player.ph, en.x, en.y, en.w, en.h)) {
                        damageEnemy(en, player.weaponDamage * player.lightningDashMult, new Color(70, 240, 255));
                        en.dashHitCd = 0.25;
                    }
                }
                List<ExtraEnemySystem.ExtraEnemy> snap = new ArrayList<>(extraEnemies.getEnemies());
                for (ExtraEnemySystem.ExtraEnemy ee : snap) {
                    if (ee.lethalPrimed || !extraEnemies.getEnemies().contains(ee)
                            || extraDashHitCooldowns.containsKey(ee)) continue;
                    if (intersects(player.px, player.py, player.pw, player.ph, ee.x, ee.y, ee.w, ee.h)) {
                        extraEnemies.damage(ee, player.weaponDamage * player.lightningDashMult,
                            player.px + player.pw / 2.0, player.py + player.ph / 2.0,
                            (player.facingRight ? 1 : -1) * 180, -100,
                            player.fireBlade, player.burnDamage, false,
                            texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
                        extraDashHitCooldowns.put(ee, 0.25);
                    }
                }
            }
        } else {
            player.vx = moveDir * player.playerSpeed;
            if (moveDir != 0) player.facingRight = moveDir > 0;
            player.vy = Math.min(780, player.vy + 1500 * dt);
        }

        if (player.jumpBuffer > 0) {
            if (player.coyoteTimer > 0) {
                player.vy = -565;
                player.dashTimer = 0;
                player.coyoteTimer = 0;
                player.jumpBuffer = 0;
                player.jumpsLeft = Math.max(0, player.maxJumps - 1);
                playSfx("jump");
                spawnParticles(player.px + player.pw / 2.0, player.py + player.ph, new Color(210, 215, 230), 6);
            } else if (player.jumpsLeft > 0) {
                player.vy = -525;
                player.dashTimer = 0;
                player.jumpsLeft--;
                player.jumpBuffer = 0;
                playSfx("double");
                spawnParticles(player.px + player.pw / 2.0, player.py + player.ph, new Color(70, 240, 255), 8);
            }
        }

        dynamicWorld.update(dt, player, texts, dmg -> hurtPlayer(0, dmg), this::spawnPropLoot);
        if (state != State.PLAYING) return;

        movePlayerWithCollisions(dt);

        if (player.invulnTimer <= 0 && player.dashTimer <= 0) {
            for (Spike sp : level.spikes) {
                if (intersects(player.px + 4, player.py + 4, player.pw - 8, player.ph - 4,
                        sp.x + 5, sp.y + 5, sp.w - 10, sp.h - 5)) {
                    hurtPlayer(0, 12);
                    player.vy = -340;
                    if (state == State.GAME_OVER) return;
                    break;
                }
            }
        }

        boolean anyLivingRegular = false;
        for (Enemy en : enemies) {
            if (en.hp > 0) {
                anyLivingRegular = true;
                break;
            }
        }
        boolean anyEnemyAlive = anyLivingRegular || !extraEnemies.isClear();
        if (player.attackCooldown <= 0 && anyEnemyAlive) {
            WeaponSystem.WeaponKind wk = weaponSystem.getSelected();
            if (wk == WeaponSystem.WeaponKind.SWORD) {
                performSwordAttack();
                player.attackCooldown = player.attackInterval;
            } else if (wk == WeaponSystem.WeaponKind.CROSSBOW) {
                double[] targetPos = findNearestTargetPos();
                if (targetPos != null) {
                    performRangedAttack(targetPos[0], targetPos[1]);
                    player.attackCooldown = player.attackInterval;
                }
            } else if (wk == WeaponSystem.WeaponKind.SPEAR) {
                performSpearAttack();
            }
        }

        // Física continua de orbes orbitales y efectos de Lanza Astral
        weaponSystem.update(dt, player, save, enemies, enemyOrbs, this::onSystemEnemyHit, (ox, oy) -> {
            ultimate.onOrbBlocked();
            spawnParticles(ox, oy, new Color(165, 240, 255), 5);
            playSfx("hit");
        });
        if (weaponSystem.getSelected() == WeaponSystem.WeaponKind.ORBS) {
            updateOrbsVsExtraEnemies();
        }

        updateProjectiles(dt);
        updateEnemies(enemyDt);
        if (state != State.PLAYING) return;

        biomeBoss.update(dt, enemyDt, enemies, player, level, texts,
            dmg -> hurtPlayer(0, dmg), this::spawnParticles, rand);
        if (state != State.PLAYING) return;

        extraEnemies.update(dt, enemyDt, 1.0, player, level, enemies, texts,
            dmg -> hurtPlayer(0, dmg),
            this::handleExtraEnemyKill,
            (en, dmg, col, kx, ky) -> onSystemEnemyHit(en, dmg, col, kx, ky, false),
            this::spawnParticles, rand);
        if (state != State.PLAYING) return;

        if (!level.portalOpen && enemies.isEmpty() && extraEnemies.isClear()) {
            level.portalOpen = true;
            playSfx("portal");
            texts.add(new FloatingText(level.portal.x - 52, level.portal.y - 16, "¡PORTAL ABIERTO!", new Color(70, 240, 255), 1.8));
            spawnParticles(level.portal.getCenterX(), level.portal.getCenterY(), new Color(70, 240, 255), 20);
        }

        if (level.portalOpen && level.portal.intersects(player.px, player.py, player.pw, player.ph)) {
            openShrine();
            return;
        }

        updateEnemyOrbs(enemyDt);
        if (state != State.PLAYING) return;

        for (Chest ch : chests) {
            if (!ch.opened && (intersects(player.px, player.py, player.pw, player.ph, ch.x, ch.y, 36, 30)
                    || (weaponSystem.isCustomWeapon() && weaponSystem.hitsRect(ch.x, ch.y, 36, 30, player, save)))) {
                openChest(ch);
            }
        }

        updateLoot(dt);

        particles.removeIf(pt -> { pt.x += pt.vx * dt; pt.y += pt.vy * dt; pt.vy += 320 * dt; pt.life -= dt; return pt.life <= 0; });
        ghosts.removeIf(gh -> { gh.life -= dt; return gh.life <= 0; });
        texts.removeIf(t -> { t.y -= 36 * dt; t.life -= dt; return t.life <= 0; });
    }

    private void tickCooldownMap(Map<ExtraEnemySystem.ExtraEnemy, Double> map, double dt) {
        if (map.isEmpty()) return;
        map.replaceAll((enemy, left) -> left - dt);
        map.entrySet().removeIf(entry -> entry.getValue() <= 0 || !extraEnemies.getEnemies().contains(entry.getKey()));
    }

    private void updateOrbsVsExtraEnemies() {
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        double orbitR = weaponSystem.getOrbitRadius(player, save);
        double orbHitR = weaponSystem.getOrbVisualRadius(player) + 5.0;
        double hitCd = Math.max(0.28, player.attackInterval * 0.85);
        List<ExtraEnemySystem.ExtraEnemy> snap = new ArrayList<>(extraEnemies.getEnemies());
        for (ExtraEnemySystem.ExtraEnemy ee : snap) {
            if (ee.lethalPrimed || !extraEnemies.getEnemies().contains(ee)
                    || extraOrbHitCooldowns.containsKey(ee)) continue;
            double d = Math.hypot(ee.centerX() - cx, ee.centerY() - cy);
            if (Math.abs(d - orbitR) <= Math.max(ee.w, ee.h) * 0.55 + orbHitR) {
                extraOrbHitCooldowns.put(ee, hitCd);
                double knockDir = (ee.centerX() >= cx) ? 1.0 : -1.0;
                extraEnemies.damage(ee, player.weaponDamage, cx, cy, knockDir * 140, -90,
                    player.fireBlade, player.burnDamage, false,
                    texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
                ultimate.onEnemyHit(false);
            }
        }
    }

    private void performSpearAttack() {
        Enemy regularTarget = findNearestEnemy();
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;

        double regDist = (regularTarget != null)
            ? Math.hypot((regularTarget.x + regularTarget.w / 2.0) - cx,
                         (regularTarget.y + regularTarget.h / 2.0) - cy)
            : Double.MAX_VALUE;
        ExtraEnemySystem.ExtraEnemy nearestExtra = extraEnemies.findNearest(cx, cy, regDist);

        double baseAngle;
        boolean callCustomAttack = (regularTarget != null && nearestExtra == null);
        if (callCustomAttack) {
            double rcx = regularTarget.x + regularTarget.w / 2.0;
            double rcy = regularTarget.y + regularTarget.h / 2.0;
            baseAngle = Math.atan2(rcy - cy, rcx - cx);
            weaponSystem.tryCustomAttack(player, save, enemies, regularTarget, this::onSystemEnemyHit);
        } else if (nearestExtra != null) {
            baseAngle = Math.atan2(nearestExtra.centerY() - cy, nearestExtra.centerX() - cx);
            player.facingRight = Math.cos(baseAngle) >= 0;
            player.attackTimer = 0.20;
            player.attackCooldown = player.attackInterval;
            spawnParticles(cx + Math.cos(baseAngle) * 56, cy + Math.sin(baseAngle) * 56,
                player.fireBlade ? new Color(255, 138, 42) : weaponSystem.getSelected().accent, 6);
        } else {
            return;
        }

        double spearLen = weaponSystem.getSpearLength(player, save);
        double halfWidth = 14 + Math.min(8, (player.weaponLevel - 1) * 1.2);
        int thrustCount = 1 + Math.min(2, player.extraProjectiles);
        playSfx("sword");

        // Impactos de la lanza contra enemigos extra, enemigos normales (si apunta a extra), cofres y props
        Set<ExtraEnemySystem.ExtraEnemy> hitExtras = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Enemy> hitRegulars = Collections.newSetFromMap(new IdentityHashMap<>());
        List<ExtraEnemySystem.ExtraEnemy> snap = new ArrayList<>(extraEnemies.getEnemies());
        boolean landedFallbackHit = false;
        Color tierCol = player.weaponLevel >= 2 ? player.getWeaponRarity().color : Color.WHITE;

        for (int i = 0; i < thrustCount; i++) {
            double spread = (i == 0) ? 0.0 : ((i == 1) ? 0.16 : -0.16);
            double ang = baseAngle + spread;
            double dmgMult = (i == 0) ? 1.0 : 0.65;
            double len = (i == 0) ? spearLen : spearLen * 0.85;
            double ex = cx + Math.cos(ang) * len;
            double ey = cy + Math.sin(ang) * len;

            for (double dist = 16.0; dist <= len; dist += 24.0) {
                double sx = cx + Math.cos(ang) * dist;
                double sy = cy + Math.sin(ang) * dist;
                dynamicWorld.hitPropsByPoint(sx, sy, halfWidth, texts, this::spawnPropLoot);
            }
            dynamicWorld.hitPropsByPoint(ex, ey, halfWidth, texts, this::spawnPropLoot);

            if (!callCustomAttack) {
                for (Enemy en : enemies) {
                    if (en.hp <= 0 || hitRegulars.contains(en)) continue;
                    if (distancePointToSegment(en.x + en.w / 2.0, en.y + en.h / 2.0, cx, cy, ex, ey)
                            <= halfWidth + Math.max(en.w, en.h) * 0.44) {
                        hitRegulars.add(en);
                        damageEnemy(en, player.weaponDamage * dmgMult, tierCol);
                        en.vx = Math.cos(ang) * (en.type == 3 ? 95 : 210);
                        en.vy = -120;
                        if (player.fireBlade) en.burnTimer = 2.5;
                        landedFallbackHit = true;
                    }
                }
                for (Chest ch : chests) {
                    if (!ch.opened && distancePointToSegment(ch.x + 18, ch.y + 15, cx, cy, ex, ey) <= halfWidth + 20) {
                        openChest(ch);
                    }
                }
            }

            for (ExtraEnemySystem.ExtraEnemy ee : snap) {
                if (ee.lethalPrimed || !extraEnemies.getEnemies().contains(ee) || hitExtras.contains(ee)) continue;
                if (distancePointToSegment(ee.centerX(), ee.centerY(), cx, cy, ex, ey)
                        <= halfWidth + Math.max(ee.w, ee.h) * 0.44) {
                    hitExtras.add(ee);
                    extraEnemies.damage(ee, player.weaponDamage * dmgMult, cx, cy,
                        Math.cos(ang) * 210, -120, player.fireBlade, player.burnDamage, false,
                        texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
                    ultimate.onEnemyHit(false);
                    landedFallbackHit = true;
                }
            }
        }
        if (landedFallbackHit) {
            triggerShake(0.08, 3.0);
        }
    }

    private void updateProjectiles(double dt) {
        Map<PlayerProjectile, double[]> prevVel = null;
        if (synergies.getRicochetBounces() > 0 && !playerProjectiles.isEmpty()) {
            prevVel = new IdentityHashMap<>();
            for (PlayerProjectile pp : playerProjectiles) {
                prevVel.put(pp, new double[]{pp.vx, pp.vy});
            }
        }
        synergies.applyProjectileRicochet(playerProjectiles, level, dt);
        if (!projExtraHits.isEmpty()) {
            Set<PlayerProjectile> alive = Collections.newSetFromMap(new IdentityHashMap<>());
            alive.addAll(playerProjectiles);
            projExtraHits.keySet().removeIf(pp -> !alive.contains(pp));
        }
        if (prevVel != null) {
            for (PlayerProjectile pp : playerProjectiles) {
                double[] old = prevVel.get(pp);
                if (old != null && (pp.vx != old[0] || pp.vy != old[1])) {
                    projExtraHits.remove(pp);
                }
            }
        }

        Iterator<PlayerProjectile> pit = playerProjectiles.iterator();
        while (pit.hasNext()) {
            PlayerProjectile p = pit.next();
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.life -= dt;

            if (p.life <= 0 || level.isSolidTile(p.x, p.y)) {
                spawnParticles(p.x, p.y, p.burning ? new Color(255, 130, 40) : p.color, 5);
                projExtraHits.remove(p);
                pit.remove();
                continue;
            }

            for (Chest ch : chests) {
                if (!ch.opened && intersects(p.x - p.radius, p.y - p.radius, p.radius * 2, p.radius * 2, ch.x, ch.y, 36, 30)) {
                    openChest(ch);
                }
            }
            dynamicWorld.hitPropsByPoint(p.x, p.y, p.radius + 4, texts, this::spawnPropLoot);

            boolean removed = false;
            for (Enemy en : enemies) {
                if (en.hp <= 0) continue;
                if (!p.hitEnemies.contains(en)
                        && intersects(p.x - p.radius, p.y - p.radius, p.radius * 2, p.radius * 2, en.x, en.y, en.w, en.h)) {
                    p.hitEnemies.add(en);
                    damageEnemy(en, p.damage, p.color);
                    en.vx = (p.vx >= 0 ? 1 : -1) * (en.type == 3 ? 70 : 160);
                    en.vy = -100;
                    if (p.burning) en.burnTimer = 2.5;
                    triggerShake(0.08, 2.5);

                    if (p.pierceLeft <= 0) {
                        projExtraHits.remove(p);
                        pit.remove();
                        removed = true;
                        break;
                    } else {
                        p.pierceLeft--;
                    }
                }
            }
            if (removed) continue;

            ExtraEnemySystem.ExtraEnemy hitExtra = extraEnemies.findHitByPoint(p.x, p.y, p.radius + 4);
            if (hitExtra != null) {
                Set<ExtraEnemySystem.ExtraEnemy> already =
                    projExtraHits.computeIfAbsent(p, k -> Collections.newSetFromMap(new IdentityHashMap<>()));
                if (!already.contains(hitExtra)) {
                    already.add(hitExtra);
                    extraEnemies.damage(hitExtra, p.damage, p.x - p.vx * 0.05, p.y - p.vy * 0.05,
                        (p.vx >= 0 ? 1 : -1) * 160, -100, p.burning, player.burnDamage, false,
                        texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
                    if (!castingUltimate) ultimate.onEnemyHit(false);
                    triggerShake(0.08, 2.5);
                    if (p.pierceLeft <= 0) {
                        projExtraHits.remove(p);
                        pit.remove();
                    } else {
                        p.pierceLeft--;
                    }
                }
            }
        }
    }

    private void updateEnemies(double dt) {
        Iterator<Enemy> eit = enemies.iterator();
        while (eit.hasNext()) {
            Enemy en = eit.next();
            if (en.flashTimer > 0) en.flashTimer -= dt;
            if (en.dashHitCd > 0) en.dashHitCd -= dt;
            if (en.burnTimer > 0) {
                en.burnTimer -= dt;
                en.burnTick -= dt;
                if (en.burnTick <= 0) {
                    en.burnTick = 0.4;
                    double prevHp = Math.max(0.0, en.hp);
                    en.hp -= player.burnDamage;
                    double dealt = Math.min(prevHp, player.burnDamage);
                    if (dealt > 0 && !castingUltimate) {
                        ultimate.onEnemyDamaged(dealt, en.maxHp, false, en.type == 3);
                    }
                    spawnParticles(en.x + en.w / 2.0, en.y + en.h / 2.0, new Color(255, 130, 40), 4);
                    if (settings.isFloatingTextEnabled()) {
                        texts.add(new FloatingText(en.x + 8, en.y - 4,
                            settings.formatDamage(player.burnDamage), new Color(255, 150, 50), 0.45));
                    }
                }
            }

            if (en.hp <= 0) {
                handleEnemyDeath(en);
                eit.remove();
                continue;
            }

            updateEnemyAI(en, dt);

            if (player.invulnTimer <= 0 && player.dashTimer <= 0
                    && intersects(player.px + 4, player.py + 4, player.pw - 8, player.ph - 6,
                        en.x + 3, en.y + 3, en.w - 6, en.h - 6)) {
                double dmg = (en.type == 3) ? 22 : 15;
                hurtPlayer(en.x < player.px ? 1 : -1, dmg);
                if (state == State.GAME_OVER) return;
            }
        }
    }

    private void handleEnemyDeath(Enemy en) {
        player.kills++;
        save.totalKills++;
        boolean isBoss = (en.type == 3);
        if (isBoss) {
            bossKillsRun++;
            if (gameModes.getSelectedMode() != GameModeSystem.GameMode.BOSS_RUSH) {
                save.recordBossKillFloor(floor);
            }
        }
        player.comboCount++;
        player.comboTimer = 3.5;
        if (player.comboCount > player.runBestCombo) player.runBestCombo = player.comboCount;
        if (player.comboCount > save.bestCombo) save.bestCombo = player.comboCount;
        ultimate.onEnemyKilled(isBoss);

        if (isBoss) {
            String unlockMsg = checkAndFormatUnlocks();
            if (!unlockMsg.isEmpty()) {
                texts.add(new FloatingText(player.px - 36, player.py - 40,
                    unlockMsg, new Color(255, 214, 64), 2.4));
            }
        }

        Color pCol = en.type == 0 ? new Color(92, 232, 112)
            : (en.type == 4 ? new Color(175, 90, 255) : new Color(230, 52, 72));
        spawnParticles(en.x + en.w / 2.0, en.y + en.h / 2.0, pCol, isBoss ? 32 : 12);

        int dropCount = isBoss ? 14 : 2 + rand.nextInt(3);
        for (int c = 0; c < dropCount; c++) {
            coins.add(new Coin(en.x + en.w / 2.0, en.y + en.h / 2.0, rand.nextInt(180) - 90, -180 - rand.nextInt(140)));
        }
        if (isBoss) {
            potions.add(new Potion(en.x + 12, en.y + 10, -70, -240));
            potions.add(new Potion(en.x + 36, en.y + 10, 70, -240));
        } else if (rand.nextDouble() < 0.12) {
            potions.add(new Potion(en.x + en.w / 2.0, en.y + en.h / 2.0, rand.nextInt(100) - 50, -220));
        }
        if (player.vampirism) {
            player.vampCounter++;
            if (player.vampCounter >= player.vampInterval) {
                player.vampCounter = 0;
                if (player.hp < player.maxHp) {
                    player.hp = Math.min(player.maxHp, player.hp + player.vampHeal);
                    texts.add(new FloatingText(player.px, player.py - 12,
                        "+" + (int) Math.round(player.vampHeal) + " HP", new Color(90, 255, 140), 0.9));
                }
            }
        }
    }

    private void updateEnemyOrbs(double dt) {
        Iterator<EnemyOrb> oit = enemyOrbs.iterator();
        while (oit.hasNext()) {
            EnemyOrb o = oit.next();
            o.x += o.vx * dt;
            o.y += o.vy * dt;
            o.life -= dt;
            if (o.life <= 0 || level.isSolidTile(o.x, o.y)) {
                spawnParticles(o.x, o.y, o.outerColor, 5);
                oit.remove();
                continue;
            }
            if (player.invulnTimer <= 0 && player.dashTimer <= 0
                    && intersects(player.px, player.py, player.pw, player.ph, o.x - 7, o.y - 7, 14, 14)) {
                hurtPlayer(o.vx > 0 ? 1 : -1, o.damage);
                oit.remove();
                if (state == State.GAME_OVER) return;
            }
        }
    }

    private void updateLoot(double dt) {
        double magnetDist = level.portalOpen ? 2000 : (125 + synergies.getMagnetRadiusBonus());
        double magnetSpeed = level.portalOpen ? 640 : (420 + synergies.getMagnetSpeedBonus());
        Iterator<Coin> cit = coins.iterator();
        while (cit.hasNext()) {
            Coin c = cit.next();
            double dist = Math.hypot((player.px + player.pw / 2.0) - c.x, (player.py + player.ph / 2.0) - c.y);
            if (!level.portalOpen) {
                double prevX = c.x;
                double prevBottom = c.y + 8;
                c.vy = Math.min(500, c.vy + 900 * dt);
                c.x += c.vx * dt;
                if (c.x < TILE + 6) {
                    c.x = TILE + 6;
                    c.vx = Math.abs(c.vx) * 0.5;
                } else if (c.x > GameConfig.WIDTH - TILE - 6) {
                    c.x = GameConfig.WIDTH - TILE - 6;
                    c.vx = -Math.abs(c.vx) * 0.5;
                } else if (level.isSolidTile(c.x, c.y)) {
                    c.x = prevX;
                    c.vx *= -0.5;
                }

                c.y += c.vy * dt;
                if (c.vy > 0) {
                    int row = (int) ((c.y + 8) / TILE);
                    int col = (int) (c.x / TILE);
                    boolean hitSolid = level.isSolidCell(col, row);
                    boolean hitPlat = level.isPlatformCell(col, row) && prevBottom <= row * TILE + 8;
                    if (hitSolid || hitPlat) {
                        c.y = row * TILE - 8;
                        c.vy = (Math.abs(c.vy) > 45) ? -c.vy * 0.35 : 0;
                        c.vx *= 0.6;
                    }
                } else if (c.vy < 0 && level.isSolidTile(c.x, c.y - 8)) {
                    int row = (int) ((c.y - 8) / TILE);
                    c.y = Math.max(TILE + 8, (row + 1) * TILE + 8);
                    c.vy = 0;
                }
                if (c.y > GameConfig.HEIGHT - TILE - 8) {
                    c.y = GameConfig.HEIGHT - TILE - 8;
                    c.vy = 0;
                    c.vx *= 0.6;
                }
            }
            if (dist < magnetDist) {
                double ang = Math.atan2((player.py + player.ph / 2.0) - c.y, (player.px + player.pw / 2.0) - c.x);
                c.x += Math.cos(ang) * magnetSpeed * dt;
                c.y += Math.sin(ang) * magnetSpeed * dt;
            }
            if (dist < 24) {
                int baseVal = 5 + Math.min(5, player.comboCount / 2);
                int goldVal = (int) Math.round(baseVal * (1.0 + save.lvlGold * 0.15 + player.runGoldBonus));
                goldVal = gameModes.scaleGoldDrop(goldVal);
                player.runGold += goldVal;
                runTotalGoldEarned += goldVal;
                synergies.onCoinCollected(player, texts);
                ultimate.onCoinCollected();
                playSfx("coin");
                texts.add(new FloatingText(c.x, c.y - 8, "+" + goldVal + "G", new Color(255, 220, 70), 0.55));
                cit.remove();
            }
        }

        Iterator<Potion> potIt = potions.iterator();
        while (potIt.hasNext()) {
            Potion pot = potIt.next();
            double dist = Math.hypot((player.px + player.pw / 2.0) - pot.x, (player.py + player.ph / 2.0) - pot.y);
            if (!level.portalOpen) {
                double prevX = pot.x;
                double prevBottom = pot.y + 9;
                pot.vy = Math.min(500, pot.vy + 900 * dt);
                pot.x += pot.vx * dt;
                if (pot.x < TILE + 6) {
                    pot.x = TILE + 6;
                    pot.vx = Math.abs(pot.vx) * 0.5;
                } else if (pot.x > GameConfig.WIDTH - TILE - 6) {
                    pot.x = GameConfig.WIDTH - TILE - 6;
                    pot.vx = -Math.abs(pot.vx) * 0.5;
                } else if (level.isSolidTile(pot.x, pot.y)) {
                    pot.x = prevX;
                    pot.vx *= -0.5;
                }

                pot.y += pot.vy * dt;
                if (pot.vy > 0) {
                    int row = (int) ((pot.y + 9) / TILE);
                    int col = (int) (pot.x / TILE);
                    boolean hitSolid = level.isSolidCell(col, row);
                    boolean hitPlat = level.isPlatformCell(col, row) && prevBottom <= row * TILE + 8;
                    if (hitSolid || hitPlat) {
                        pot.y = row * TILE - 9;
                        pot.vy = (Math.abs(pot.vy) > 45) ? -pot.vy * 0.25 : 0;
                        pot.vx *= 0.5;
                    }
                } else if (pot.vy < 0 && level.isSolidTile(pot.x, pot.y - 9)) {
                    int row = (int) ((pot.y - 9) / TILE);
                    pot.y = Math.max(TILE + 9, (row + 1) * TILE + 9);
                    pot.vy = 0;
                }
                if (pot.y > GameConfig.HEIGHT - TILE - 9) {
                    pot.y = GameConfig.HEIGHT - TILE - 9;
                    pot.vy = 0;
                    pot.vx *= 0.5;
                }
            }
            if (dist < (level.portalOpen ? 2000 : (80 + synergies.getMagnetRadiusBonus() * 0.7))) {
                double ang = Math.atan2((player.py + player.ph / 2.0) - pot.y, (player.px + player.pw / 2.0) - pot.x);
                pot.x += Math.cos(ang) * (level.portalOpen ? 560 : (300 + synergies.getMagnetSpeedBonus() * 0.7)) * dt;
                pot.y += Math.sin(ang) * (level.portalOpen ? 560 : (300 + synergies.getMagnetSpeedBonus() * 0.7)) * dt;
            }
            if (dist < 26) {
                double heal = Math.min(player.maxHp - player.hp, 20);
                player.hp = Math.min(player.maxHp, player.hp + 20);
                playSfx("potion");
                spawnParticles(player.px + player.pw / 2.0, player.py + player.ph / 2.0, new Color(90, 255, 145), 10);
                texts.add(new FloatingText(player.px, player.py - 14,
                    heal > 0 ? "+" + (int) Math.ceil(heal) + " HP" : "HP LLENO", new Color(90, 255, 145), 0.85));
                potIt.remove();
            }
        }
    }

    private void movePlayerWithCollisions(double dt) {
        player.px += player.vx * dt;
        int rTop = (int) ((player.py + 4) / TILE);
        int rBot = Math.max(rTop, (int) ((player.py + player.ph - 4) / TILE));
        if (player.vx > 0) {
            int col = (int) ((player.px + player.pw) / TILE);
            for (int r = rTop; r <= rBot; r++) {
                if (level.isSolidCell(col, r)) {
                    player.px = col * TILE - player.pw - 0.01;
                    break;
                }
            }
        } else if (player.vx < 0) {
            int col = (int) (player.px / TILE);
            for (int r = rTop; r <= rBot; r++) {
                if (level.isSolidCell(col, r)) {
                    player.px = (col + 1) * TILE + 0.01;
                    break;
                }
            }
        }

        double prevBottom = player.py + player.ph;
        player.py += player.vy * dt;
        player.onGround = false;

        int cLeft = (int) ((player.px + 4) / TILE);
        int cRight = Math.max(cLeft, (int) ((player.px + player.pw - 4) / TILE));
        if (player.vy > 0) {
            int row = (int) ((player.py + player.ph) / TILE);
            boolean hitSolid = false;
            boolean hitPlat = false;
            for (int c = cLeft; c <= cRight; c++) {
                if (level.isSolidCell(c, row)) hitSolid = true;
                if (level.isPlatformCell(c, row)) hitPlat = true;
            }
            hitPlat = hitPlat && (player.dropThroughTimer <= 0) && prevBottom <= row * TILE + 6;
            if (hitSolid || hitPlat) {
                player.py = row * TILE - player.ph;
                player.vy = 0;
                player.onGround = true;
                player.coyoteTimer = 0.11;
                player.jumpsLeft = player.maxJumps;
            }
        } else if (player.vy < 0) {
            int row = (int) (player.py / TILE);
            boolean hitCeil = false;
            for (int c = cLeft; c <= cRight; c++) {
                if (level.isSolidCell(c, row)) {
                    hitCeil = true;
                    break;
                }
            }
            if (hitCeil) {
                player.py = (row + 1) * TILE + 0.01;
                player.vy = 0;
            }
        }

        DynamicWorldSystem.PlatformResult pr = dynamicWorld.resolvePlayerPlatforms(player, player.vy, prevBottom);
        if (pr.bounced) {
            player.py = pr.newY;
            player.vy = pr.bounceVy;
            player.dashTimer = 0;
            player.onGround = false;
            player.coyoteTimer = 0;
            player.jumpsLeft = Math.max(0, player.maxJumps - 1);
            playSfx("double");
            spawnParticles(player.px + player.pw / 2.0, player.py + player.ph, new Color(115, 255, 196), 10);
        } else if (pr.landed && player.dropThroughTimer <= 0) {
            player.py = pr.newY;
            if (pr.carryDx != 0) {
                double carriedX = Math.max(TILE, Math.min(GameConfig.WIDTH - TILE - player.pw, player.px + pr.carryDx));
                int colCheck = (int) ((pr.carryDx > 0 ? carriedX + player.pw : carriedX) / TILE);
                int crTop = (int) ((player.py + 4) / TILE);
                int crBot = Math.max(crTop, (int) ((player.py + player.ph - 4) / TILE));
                boolean blocked = false;
                for (int r = crTop; r <= crBot; r++) {
                    if (level.isSolidCell(colCheck, r)) {
                        blocked = true;
                        break;
                    }
                }
                if (!blocked) player.px = carriedX;
            }
            player.vy = 0;
            player.onGround = true;
            player.coyoteTimer = 0.11;
            player.jumpsLeft = player.maxJumps;
        }
    }

    private void tryDropThrough() {
        if (!player.onGround) return;
        int footRow = (int) ((player.py + player.ph + 2) / TILE);
        int cLeft = (int) ((player.px + 4) / TILE);
        int cRight = (int) ((player.px + player.pw - 4) / TILE);
        boolean standingOnSolid = level.isSolidCell(cLeft, footRow) || level.isSolidCell(cRight, footRow);
        boolean standingOnPlat = level.isPlatformCell(cLeft, footRow) || level.isPlatformCell(cRight, footRow);

        boolean standingOnDynamic = false;
        if (!standingOnSolid) {
            for (DynamicWorldSystem.MovingPlatform mp : dynamicWorld.getMovingPlatforms()) {
                if (player.px + player.pw > mp.x + 3 && player.px < mp.x + mp.w - 3
                        && Math.abs((player.py + player.ph) - mp.y) <= 6) {
                    standingOnDynamic = true;
                    break;
                }
            }
            if (!standingOnDynamic) {
                for (DynamicWorldSystem.CrumblePlatform cp : dynamicWorld.getCrumblePlatforms()) {
                    if (cp.isSolid() && player.px + player.pw > cp.x + 3 && player.px < cp.x + cp.w - 3
                            && Math.abs((player.py + player.ph) - cp.y) <= 6) {
                        standingOnDynamic = true;
                        break;
                    }
                }
            }
        }

        if ((standingOnPlat || standingOnDynamic) && !standingOnSolid) {
            player.dropThroughTimer = 0.24;
            player.py += 4;
            player.vy = 90;
            player.onGround = false;
        }
    }

    private void updateEnemyAI(Enemy en, double dt) {
        en.aiTimer -= dt;
        en.facingRight = (player.px > en.x);

        if (en.type == 2) {
            double ang = Math.atan2(player.py - en.y, player.px - en.x);
            en.x += Math.cos(ang) * en.speed * dt;
            en.y += (Math.sin(ang) * en.speed + Math.sin(animTime * 8 + en.phase) * 50) * dt;
            en.x = Math.max(TILE + 4, Math.min(GameConfig.WIDTH - TILE - en.w - 4, en.x));
            en.y = Math.max(TILE + 4, Math.min(GameConfig.HEIGHT - TILE - en.h - 4, en.y));
            return;
        }

        en.vy = Math.min(720, en.vy + 1350 * dt);
        if (en.type == 0) {
            if (en.onGround && en.aiTimer <= 0) {
                en.vy = -390;
                en.vx = (player.px > en.x ? 1 : -1) * (en.speed + 55);
                en.aiTimer = 0.8 + rand.nextDouble() * 0.6;
            } else if (en.onGround) {
                en.vx *= 0.85;
            }
        } else if (en.type == 1) {
            double dir = (player.px > en.x) ? 1 : -1;
            en.vx = en.vx * 0.8 + (dir * en.speed) * 0.2;
            if (en.onGround && player.py + 30 < en.y && en.aiTimer <= 0) {
                en.vy = -500;
                en.aiTimer = 1.4;
            }
        } else if (en.type == 4) {
            double distX = player.px - en.x;
            double absDist = Math.abs(distX);
            double targetVx = 0;
            if (absDist < 200) targetVx = (distX > 0 ? -1 : 1) * en.speed;
            else if (absDist > 360) targetVx = (distX > 0 ? 1 : -1) * en.speed;
            en.vx = en.vx * 0.82 + targetVx * 0.18;

            if (en.aiTimer <= 0) {
                en.aiTimer = 2.3 + rand.nextDouble() * 0.5;
                double ang = Math.atan2((player.py + player.ph / 2.0) - (en.y + en.h / 2.0),
                    (player.px + player.pw / 2.0) - (en.x + en.w / 2.0));
                enemyOrbs.add(new EnemyOrb(
                    en.x + en.w / 2.0, en.y + 12,
                    Math.cos(ang) * 235, Math.sin(ang) * 235,
                    14, new Color(175, 70, 255), new Color(120, 240, 255)
                ));
                spawnParticles(en.x + en.w / 2.0, en.y + 12, new Color(175, 70, 255), 5);
            }
        } else if (en.type == 3) {
            double dir = (player.px > en.x) ? 1 : -1;
            if (en.onGround) {
                en.vx = en.vx * 0.85 + dir * en.speed * 0.15;
                if (en.aiTimer <= 0) {
                    en.vy = -560;
                    en.vx = dir * 240;
                    en.aiTimer = 1.85;
                    // Si BiomeBossSystem está activo, él gestiona los patrones temáticos
                    if (!biomeBoss.isActive()) {
                        for (int i = -2; i <= 2; i++) {
                            double ang = Math.atan2(player.py - en.y, player.px - en.x) + i * 0.28;
                            enemyOrbs.add(new EnemyOrb(
                                en.x + en.w / 2.0, en.y + en.h / 2.0,
                                Math.cos(ang) * 290, Math.sin(ang) * 290,
                                18, new Color(255, 90, 30), new Color(255, 230, 90)
                            ));
                        }
                    }
                    triggerShake(0.2, 5);
                }
            }
        }

        en.x += en.vx * dt;
        if (en.x < TILE) {
            en.x = TILE;
            en.vx = Math.abs(en.vx);
        } else if (en.x + en.w > GameConfig.WIDTH - TILE) {
            en.x = GameConfig.WIDTH - TILE - en.w;
            en.vx = -Math.abs(en.vx);
        } else if (en.vx != 0) {
            int rTop = (int) ((en.y + 4) / TILE);
            int rBot = Math.max(rTop, (int) ((en.y + en.h - 4) / TILE));
            if (en.vx > 0) {
                int col = (int) ((en.x + en.w) / TILE);
                for (int r = rTop; r <= rBot; r++) {
                    if (level.isSolidCell(col, r)) {
                        en.x = col * TILE - en.w - 0.01;
                        en.vx = -en.vx;
                        break;
                    }
                }
            } else {
                int col = (int) (en.x / TILE);
                for (int r = rTop; r <= rBot; r++) {
                    if (level.isSolidCell(col, r)) {
                        en.x = (col + 1) * TILE + 0.01;
                        en.vx = -en.vx;
                        break;
                    }
                }
            }
        }

        double prevB = en.y + en.h;
        en.y += en.vy * dt;
        en.onGround = false;
        if (en.y < TILE) {
            en.y = TILE;
            if (en.vy < 0) en.vy = 0;
        }
        int c1 = (int) ((en.x + 4) / TILE);
        int c2 = Math.max(c1, (int) ((en.x + en.w - 4) / TILE));
        if (en.vy > 0) {
            int row = (int) ((en.y + en.h) / TILE);
            boolean hitS = false;
            boolean hitP = false;
            for (int c = c1; c <= c2; c++) {
                if (level.isSolidCell(c, row)) hitS = true;
                if (level.isPlatformCell(c, row)) hitP = true;
            }
            hitP = hitP && prevB <= row * TILE + 8;
            if (hitS || hitP) {
                en.y = row * TILE - en.h;
                en.vy = 0;
                en.onGround = true;
            } else if (en.y + en.h > GameConfig.HEIGHT - TILE) {
                en.y = GameConfig.HEIGHT - TILE - en.h;
                en.vy = 0;
                en.onGround = true;
            }
        } else if (en.vy < 0) {
            int row = (int) (en.y / TILE);
            boolean hitCeil = false;
            for (int c = c1; c <= c2; c++) {
                if (level.isSolidCell(c, row)) {
                    hitCeil = true;
                    break;
                }
            }
            if (hitCeil) {
                en.y = (row + 1) * TILE + 0.01;
                en.vy = 0;
            }
        }
    }

    private Enemy findNearestEnemy() {
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        Enemy best = null;
        double minDist = Double.MAX_VALUE;
        for (Enemy en : enemies) {
            if (en.hp <= 0) continue;
            double d = Math.hypot((en.x + en.w / 2.0) - cx, (en.y + en.h / 2.0) - cy);
            if (d < minDist) {
                minDist = d;
                best = en;
            }
        }
        return best;
    }

    private double[] findNearestTargetPos() {
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        double minDist = Double.MAX_VALUE;
        double[] best = null;

        Enemy rBest = findNearestEnemy();
        if (rBest != null) {
            double rx = rBest.x + rBest.w / 2.0;
            double ry = rBest.y + rBest.h / 2.0;
            minDist = Math.hypot(rx - cx, ry - cy);
            best = new double[]{rx, ry};
        }

        ExtraEnemySystem.ExtraEnemy eBest = extraEnemies.findNearest(cx, cy, minDist);
        if (eBest != null) {
            best = new double[]{eBest.centerX(), eBest.centerY()};
        }
        return best;
    }

    private void performSwordAttack() {
        player.attackTimer = 0.2;
        playSfx("sword");

        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;
        double radius = player.swordRange;
        Color tierCol = player.getWeaponRarity().color;

        boolean landedHit = false;
        for (Enemy en : enemies) {
            if (en.hp <= 0) continue;
            double closestX = Math.max(en.x, Math.min(cx, en.x + en.w));
            double closestY = Math.max(en.y, Math.min(cy, en.y + en.h));
            if (Math.hypot(cx - closestX, cy - closestY) <= radius) {
                damageEnemy(en, player.weaponDamage, player.weaponLevel >= 2 ? tierCol : Color.WHITE);
                double knockDir = (en.x + en.w / 2.0 >= cx) ? 1 : -1;
                en.vx = knockDir * (en.type == 3 ? 110 : 250);
                en.vy = -170;
                if (player.fireBlade) en.burnTimer = 2.5;
                landedHit = true;
            }
        }
        int extraHits = extraEnemies.hitInCircle(cx, cy, radius, player.weaponDamage,
            player.fireBlade, player.burnDamage, false,
            texts, this::handleExtraEnemyKill, this::spawnParticles, rand);
        if (extraHits > 0) {
            ultimate.onEnemyHit(false);
            landedHit = true;
        }

        for (Chest ch : chests) {
            double closestX = Math.max(ch.x, Math.min(cx, ch.x + 36));
            double closestY = Math.max(ch.y, Math.min(cy, ch.y + 30));
            if (!ch.opened && Math.hypot(cx - closestX, cy - closestY) <= radius) {
                openChest(ch);
            }
        }
        dynamicWorld.hitPropsInCircle(cx, cy, radius, texts, this::spawnPropLoot);

        if (landedHit) {
            if (settings.isHitStopEnabled()) hitStopTimer = 0.035;
            triggerShake(0.12, 4.5);
        }
    }

    private void performRangedAttack(double tx, double ty) {
        player.attackTimer = 0.14;
        playSfx("shoot");
        double cx = player.px + player.pw / 2.0;
        double cy = player.py + player.ph / 2.0;

        player.facingRight = (tx >= cx);
        double baseAngle = Math.atan2(ty - cy, tx - cx);
        int count = 1 + player.extraProjectiles;
        double spread = (count > 3) ? 0.13 : 0.16;
        int rangeLvl = save.getWeaponRangeLevel(weaponSystem.getSelected().name());
        int radius = 7 + Math.min(5, rangeLvl / 3 + (player.weaponLevel - 1) / 3);
        Color pCol = (player.weaponLevel >= 2) ? player.getWeaponRarity().color : new Color(65, 240, 255);

        for (int i = 0; i < count; i++) {
            double offset = (i - (count - 1) / 2.0) * spread;
            double a = baseAngle + offset;
            playerProjectiles.add(new PlayerProjectile(
                cx + Math.cos(a) * 14, cy + Math.sin(a) * 14,
                Math.cos(a) * player.boltSpeed, Math.sin(a) * player.boltSpeed,
                player.weaponDamage, radius, player.boltPierce, player.fireBlade, pCol
            ));
        }
        spawnParticles(cx + Math.cos(baseAngle) * 18, cy + Math.sin(baseAngle) * 18,
            player.fireBlade ? new Color(255, 160, 50) : pCol, 5);
    }

    private void performDash() {
        if (player.dashCooldown > 0) return;
        player.dashTimer = 0.14;
        player.dashCooldown = player.dashMaxCooldown;
        player.invulnTimer = Math.max(player.invulnTimer, 0.22);
        playSfx("dash");
        spawnParticles(player.px + player.pw / 2.0, player.py + player.ph / 2.0, new Color(70, 240, 255), 8);
    }

    private void damageEnemy(Enemy en, double baseDmg, Color col) {
        if (en == null || en.hp <= 0) return;
        boolean crit = rand.nextDouble() < player.critChance;
        double dmg = crit ? baseDmg * player.critMult : baseDmg;
        double prevHp = Math.max(0.0, en.hp);
        en.hp -= dmg;
        double dealt = Math.min(prevHp, dmg);
        en.flashTimer = 0.1;
        if (!castingUltimate && dealt > 0) {
            ultimate.onEnemyDamaged(dealt, en.maxHp, crit, en.type == 3);
        }
        playSfx(crit ? "crit" : "hit");
        spawnParticles(en.x + en.w / 2.0, en.y + en.h / 2.0, crit ? new Color(255, 220, 60) : Color.WHITE, 7);
        if (settings.isFloatingTextEnabled()) {
            texts.add(new FloatingText(en.x + en.w / 2.0 - 8, en.y - 6,
                (crit ? "CRIT " : "") + settings.formatDamage(dmg),
                crit ? new Color(255, 225, 65) : col, 0.65));
        }
    }

    private void hurtPlayer(int knockDir, double dmg) {
        // Primero intentan absorber el golpe el escudo de clase y el Escudo Rúnico
        if (heroClass.tryAbsorbHit(player, texts)) {
            playSfx("select");
            triggerShake(0.12, 4);
            return;
        }
        if (synergies.tryAbsorbHitWithShield(player, enemies, texts, this::onSystemEnemyHit)) {
            playSfx("select");
            triggerShake(0.14, 5);
            return;
        }

        dmg *= gameModes.getEnemyDmgMult() * specialRooms.getPlayerDmgTakenMult();
        player.hp -= dmg;
        player.invulnTimer = 1.05;
        player.dashTimer = 0;
        if (knockDir != 0) player.vx = knockDir * 240;
        player.vy = -260;
        player.comboCount = 0;
        player.comboTimer = 0;
        playSfx("hurt");
        triggerShake(0.25, 8);
        spawnParticles(player.px + player.pw / 2.0, player.py + player.ph / 2.0, new Color(230, 52, 72), 14);
        texts.add(new FloatingText(player.px, player.py - 12, "-" + (int) Math.round(dmg) + " HP", new Color(255, 70, 90), 0.8));

        if (player.hp > 0) {
            synergies.onPlayerDamaged(player, enemies, this::onSystemEnemyHit);
        } else {
            player.hp = 0;
            keys.clear();
            recordCurrentRun(false);
            bankRunGold();
            playSfx("gameover");
            state = State.GAME_OVER;
        }
    }

    private void openChest(Chest ch) {
        ch.opened = true;
        playSfx("chest");
        triggerShake(0.1, 3);
        for (int i = 0; i < 6; i++) {
            coins.add(new Coin(ch.x + 18, ch.y + 8, rand.nextInt(200) - 100, -240 - rand.nextInt(120)));
        }
        if (rand.nextDouble() < 0.45) {
            potions.add(new Potion(ch.x + 18, ch.y + 6, rand.nextInt(80) - 40, -250));
        }
        texts.add(new FloatingText(ch.x - 10, ch.y - 12, "¡TESORO!", new Color(255, 215, 60), 1.0));
    }

    // =========================================================================
    // ALTAR DE RELIQUIAS Y SALAS ESPECIALES
    // =========================================================================
    private void openShrine() {
        keys.clear();
        shrineWasBoss = gameModes.isBossFloor(floor);
        shrineFeedback = "";
        shrineFeedbackTimer = 0;
        pendingFloorNotice = "";

        boolean unlockedAsc = gameModes.onFloorCleared(floor, bossKillsRun);
        String unlockAscMsg = unlockedAsc
            ? "¡Nueva Ascensión desbloqueada: A" + gameModes.getMaxAscensionUnlocked() + "!"
            : "";
        String unlockSysMsg = checkAndFormatUnlocks();
        String combinedUnlock = unlockAscMsg.isEmpty() ? unlockSysMsg
            : (unlockSysMsg.isEmpty() ? unlockAscMsg : unlockAscMsg + " • " + unlockSysMsg);

        SpecialRoomSystem.RoomType rt = specialRooms.rollNextRoomType(floor, shrineWasBoss, rand);
        if (rt != SpecialRoomSystem.RoomType.NORMAL_ALTAR) {
            shrineChoices.clear();
            altarControl.clearStatus();
            if (!combinedUnlock.isEmpty()) pendingFloorNotice = combinedUnlock;
            specialRooms.openRoom(rt, floor, player, roomCallbacks, rand);
        } else {
            if (!combinedUnlock.isEmpty()) {
                shrineFeedback = combinedUnlock;
                shrineFeedbackColor = new Color(255, 165, 82);
                shrineFeedbackTimer = 3.0;
            }
            shrineChoices = altarControl.openAltar(floor, shrineWasBoss, player, save, rand, altarChoiceGen);
            if (shrineChoices == null) shrineChoices = new ArrayList<>();
        }
        state = State.SHRINE;
    }

    private void pickRelic(int idx) {
        if (state != State.SHRINE || specialRooms.isOpen() || idx < 0 || idx >= shrineChoices.size()) return;
        Relic r = shrineChoices.get(idx);
        if (r == null) return;
        r.apply.run();
        player.activeRelics.add(new Relic.Badge(r.name, r.color, r.rarity));
        playSfx(r.isWeaponCard ? "forge" : "upgrade");
        altarControl.clearStatus();
        advanceToNextFloor();
        List<SynergyRelicSystem.Synergy> newSyns =
            synergies.checkAndActivateSynergies(player, ultimate, texts);
        synergies.syncUltimateModifiers(ultimate);
        if (!newSyns.isEmpty()) playSfx("forge");
        if (r.isWeaponCard) {
            texts.add(new FloatingText(player.px - 22, player.py - 24,
                "¡" + weaponSystem.getWeaponFullName(player) + "!", player.getWeaponRarity().color, 1.4));
        }
    }

    private void buyHealAtShrine() {
        if (state != State.SHRINE || specialRooms.isOpen()) return;
        altarControl.clearStatus();
        if (player.hp >= player.maxHp) {
            shrineFeedback = "Ya tienes la vida al máximo.";
            shrineFeedbackColor = new Color(255, 214, 64);
            shrineFeedbackTimer = 1.6;
            return;
        }
        if (player.runGold < SHRINE_HEAL_COST) {
            shrineFeedback = "Te faltan " + (SHRINE_HEAL_COST - player.runGold) + "G para curarte.";
            shrineFeedbackColor = new Color(255, 95, 110);
            shrineFeedbackTimer = 1.6;
            return;
        }
        player.runGold -= SHRINE_HEAL_COST;
        double healed = Math.min(player.maxHp - player.hp, SHRINE_HEAL_AMOUNT);
        player.hp = Math.min(player.maxHp, player.hp + SHRINE_HEAL_AMOUNT);
        playSfx("potion");
        shrineFeedback = "Curado +" + (int) Math.ceil(healed) + " HP.";
        shrineFeedbackColor = new Color(90, 255, 145);
        shrineFeedbackTimer = 1.8;
    }

    // =========================================================================
    // HELPERS
    // =========================================================================
    private void spawnParticles(double x, double y, Color color, int count) {
        if (!settings.isParticlesEnabled()) return;
        for (int i = 0; i < count; i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0;
            double spd = 50 + rand.nextDouble() * 190;
            particles.add(new Particle(
                x, y, Math.cos(ang) * spd, Math.sin(ang) * spd - 60, color, 0.25 + rand.nextDouble() * 0.35
            ));
        }
    }

    private void triggerShake(double dur, double power) {
        double scaled = settings.scaleShakePower(power);
        if (scaled <= 0.001) return;
        if (shakeTimer <= 0) shakePower = scaled;
        else shakePower = Math.max(shakePower, scaled);
        shakeTimer = Math.max(shakeTimer, dur);
    }

    private boolean intersects(double ax, double ay, double aw, double ah,
                               double bx, double by, double bw, double bh) {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
    }

    private double distancePointToSegment(double px, double py, double x1, double y1, double x2, double y2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lenSq = dx * dx + dy * dy;
        if (lenSq <= 0.0001) return Math.hypot(px - x1, py - y1);
        double t = Math.max(0.0, Math.min(1.0, ((px - x1) * dx + (py - y1) * dy) / lenSq));
        return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
    }

    // =========================================================================
    // RENDER Y CONTROLES
    // =========================================================================
    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g2 = (Graphics2D) g0.create();

        int pw = getWidth();
        int ph = getHeight();
        if (pw <= 0 || ph <= 0) {
            g2.dispose();
            return;
        }

        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, pw, ph);

        renderScale = Math.min((double) pw / GameConfig.WIDTH, (double) ph / GameConfig.HEIGHT);
        if (renderScale <= 0) renderScale = 1.0;

        int drawW = (int) Math.round(GameConfig.WIDTH * renderScale);
        int drawH = (int) Math.round(GameConfig.HEIGHT * renderScale);
        renderOffsetX = (pw - drawW) / 2.0;
        renderOffsetY = (ph - drawH) / 2.0;

        g2.translate(renderOffsetX, renderOffsetY);
        g2.scale(renderScale, renderScale);
        g2.setClip(0, 0, GameConfig.WIDTH, GameConfig.HEIGHT);

        renderer.render(g2, this);
        g2.dispose();
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int c = e.getKeyCode();

        if (c == KeyEvent.VK_F11) {
            toggleFullscreen();
            return;
        }

        if (appearanceEditor.isOpen()) {
            appearanceEditor.handleKeyPressed(c);
            return;
        }
        if (settingsOverlay.isOpen()) {
            settingsOverlay.handleKeyPress(c);
            return;
        }
        if (buildViewer.isOpen()) {
            buildViewer.handleKeyPress(c);
            return;
        }
        if (runHistory.isOpen()) {
            runHistory.handleKeyPress(c);
            return;
        }
        // Antes de los atajos globales para poder escribir letras en la semilla
        if (state == State.MENU && gameModes.isSelectorOpen()) {
            gameModes.handleKeyPress(c);
            return;
        }

        if (keybinds.matches(Action.TOGGLE_MUTE, c)) {
            toggleMute();
            return;
        }
        if (keybinds.matches(Action.TOGGLE_SETTINGS, c)) {
            keys.clear();
            settingsOverlay.open();
            return;
        }
        if (keybinds.matches(Action.TOGGLE_BUILD, c)
                && (state == State.PLAYING || state == State.PAUSED || state == State.SHRINE)) {
            keys.clear();
            refreshBuildExtras();
            buildViewer.open();
            return;
        }

        if (state == State.MENU) {
            if (keybinds.matches(Action.MENU_SWORD, c)) cycleWeapon(-1);
            else if (keybinds.matches(Action.MENU_RANGED, c)) cycleWeapon(1);
            else if (c >= KeyEvent.VK_1 && c <= KeyEvent.VK_4) pickMenuWeapon(c - KeyEvent.VK_1);
            else if (c == KeyEvent.VK_Z) cycleHeroClass(-1);
            else if (c == KeyEvent.VK_X) cycleHeroClass(1);
            else if (c >= KeyEvent.VK_5 && c <= KeyEvent.VK_8) pickMenuClass(c - KeyEvent.VK_5);
            else if (c == KeyEvent.VK_V) { keys.clear(); appearanceEditor.open(); playSfx("select"); }
            else if (keybinds.matches(Action.OPEN_MODES, c)) gameModes.openSelector();
            else if (keybinds.matches(Action.OPEN_HISTORY, c)) runHistory.open();
            else if (c == KeyEvent.VK_SPACE || c == KeyEvent.VK_ENTER) startNewRun();
            else if (c == KeyEvent.VK_C) { upgFeedbackTimer = 0; state = State.CHARACTER; }
            return;
        }
        if (state == State.CHARACTER) {
            if (c == KeyEvent.VK_Q) cycleWeapon(-1);
            else if (c == KeyEvent.VK_E) cycleWeapon(1);
            else if (c == KeyEvent.VK_Z) cycleHeroClass(-1);
            else if (c == KeyEvent.VK_X) cycleHeroClass(1);
            else if (c == KeyEvent.VK_V) { keys.clear(); appearanceEditor.open(); playSfx("select"); }
            else if (c == KeyEvent.VK_ESCAPE || c == KeyEvent.VK_B) state = State.MENU;
            else if (c == KeyEvent.VK_SPACE || c == KeyEvent.VK_ENTER) startNewRun();
            else if (c >= KeyEvent.VK_1 && c <= KeyEvent.VK_7) buyUpgrade(c - KeyEvent.VK_1);
            return;
        }
        if (state == State.PAUSED) {
            if (keybinds.matches(Action.PAUSE, c)) {
                keys.clear();
                state = State.PLAYING;
            } else if (c == KeyEvent.VK_R) {
                if (floor > 1 || player.kills > 0 || runTotalGoldEarned > 0) recordCurrentRun(false);
                bankRunGold();
                startNewRun();
            } else if (c == KeyEvent.VK_I) {
                if (floor > 1 || player.kills > 0 || runTotalGoldEarned > 0) recordCurrentRun(false);
                bankRunGold();
                state = State.MENU;
            }
            return;
        }
        if (state == State.GAME_OVER) {
            if (c == KeyEvent.VK_R || c == KeyEvent.VK_SPACE) startNewRun();
            else if (c == KeyEvent.VK_C) { upgFeedbackTimer = 0; state = State.CHARACTER; }
            else if (c == KeyEvent.VK_ESCAPE || c == KeyEvent.VK_I) state = State.MENU;
            return;
        }
        if (state == State.SHRINE) {
            if (specialRooms.isOpen()) {
                SpecialRoomSystem.ActionResult res =
                    specialRooms.handleKeyPress(c, player.runGold, player, texts, roomCallbacks);
                if (res.goldSpent > 0) player.runGold -= res.goldSpent;
                if (res.consumed) playSfx("select");
                if (res.shouldCloseRoom) advanceToNextFloor();
                return;
            }
            AltarControlSystem.AltarAction act = altarControl.handleKeyPress(
                c, player.runGold, shrineChoices, player, save, rand, altarChoiceGen
            );
            if (act.consumed) {
                applyAltarAction(act);
                return;
            }
            if (c == KeyEvent.VK_1) pickRelic(0);
            else if (c == KeyEvent.VK_2) pickRelic(1);
            else if (c == KeyEvent.VK_3) pickRelic(2);
            else if (c == KeyEvent.VK_H) buyHealAtShrine();
            else if (c == KeyEvent.VK_F) tryForgeWeapon(true);
            return;
        }

        if (keybinds.matches(Action.PAUSE, c)) {
            keys.clear();
            state = State.PAUSED;
            return;
        }
        if (!keys.contains(c)) {
            boolean handled = false;
            if (keybinds.matches(Action.JUMP, c)) { player.jumpBuffer = 0.11; handled = true; }
            if (keybinds.matches(Action.DROP_THROUGH, c)) { tryDropThrough(); handled = true; }
            if (keybinds.matches(Action.DASH, c)) { performDash(); handled = true; }
            if (keybinds.matches(Action.FORGE_WEAPON, c)) { tryForgeWeapon(false); handled = true; }
            if (!handled && c == KeyEvent.VK_E) tryActivateUltimate();
        }
        keys.add(c);
    }

    @Override
    public void keyReleased(KeyEvent e) {
        keys.remove(e.getKeyCode());
    }

    @Override
    public void keyTyped(KeyEvent e) {
        if (state == State.MENU && gameModes.isSelectorOpen()
                && !settingsOverlay.isOpen() && !runHistory.isOpen() && !appearanceEditor.isOpen()) {
            gameModes.handleKeyTyped(e.getKeyChar());
        }
    }

    @Override
    public void mousePressed(MouseEvent e) {
        Point pt = toGamePoint(e.getPoint());

        if (appearanceEditor.isOpen()) { appearanceEditor.handleClick(pt.x, pt.y); return; }
        if (settingsOverlay.isOpen()) { settingsOverlay.handleMouseClick(pt.x, pt.y); return; }
        if (buildViewer.isOpen()) { buildViewer.handleMouseClick(pt.x, pt.y); return; }
        if (runHistory.isOpen()) { runHistory.handleMouseClick(pt.x, pt.y); return; }

        if (state == State.MENU) {
            if (gameModes.isSelectorOpen()) {
                gameModes.handleMouseClick(pt.x, pt.y);
                return;
            }
            if (menuAppearanceBtn.contains(pt)) { keys.clear(); appearanceEditor.open(); playSfx("select"); return; }
            if (menuMuteSafeBtn.contains(pt)) { toggleMute(); return; }
            for (int i = 0; i < menuWeaponRects.length; i++) {
                if (menuWeaponRects[i].contains(pt)) { pickMenuWeapon(i); return; }
            }
            for (int i = 0; i < menuClassRects.length; i++) {
                if (menuClassRects[i].contains(pt)) { pickMenuClass(i); return; }
            }
            if (ui.menuPlayBtn.contains(pt)) startNewRun();
            else if (ui.menuCharBtn.contains(pt)) { upgFeedbackTimer = 0; state = State.CHARACTER; }
            return;
        }
        if (state == State.CHARACTER) {
            if (charAppearanceBtn.contains(pt)) {
                keys.clear();
                appearanceEditor.open();
                playSfx("select");
            } else if (ui.charWeaponToggleBtn.contains(pt)) {
                cycleWeapon(1);
            } else if (charClassToggleBtn.contains(pt)) {
                cycleHeroClass(1);
            } else if (ui.charBackBtn.contains(pt)) {
                state = State.MENU;
            } else if (ui.charPlayBtn.contains(pt)) {
                startNewRun();
            } else {
                for (int i = 0; i < ui.upgBuyBtns.length; i++) {
                    if (ui.upgBuyBtns[i].contains(pt)) {
                        buyUpgrade(i);
                        break;
                    }
                }
            }
            return;
        }
        if (state == State.PLAYING) {
            if (ui.hudMuteClick.contains(pt)) {
                toggleMute();
            } else if (ui.hudPauseClick.contains(pt)) {
                keys.clear();
                state = State.PAUSED;
            } else if (ui.hudForgeClick.contains(pt)) {
                tryForgeWeapon(false);
            } else if (hudUltClick.contains(pt)) {
                tryActivateUltimate();
            } else if (SwingUtilities.isRightMouseButton(e)) {
                performDash();
            }
            return;
        }
        if (state == State.PAUSED) {
            if (ui.pauseResumeBtn.contains(pt)) {
                keys.clear();
                state = State.PLAYING;
            } else if (ui.pauseMuteBtn.contains(pt)) {
                toggleMute();
            } else if (ui.pauseRestartBtn.contains(pt)) {
                if (floor > 1 || player.kills > 0 || runTotalGoldEarned > 0) recordCurrentRun(false);
                bankRunGold();
                startNewRun();
            } else if (ui.pauseMenuBtn.contains(pt)) {
                if (floor > 1 || player.kills > 0 || runTotalGoldEarned > 0) recordCurrentRun(false);
                bankRunGold();
                state = State.MENU;
            }
            return;
        }
        if (state == State.SHRINE) {
            if (specialRooms.isOpen()) {
                SpecialRoomSystem.ActionResult res =
                    specialRooms.handleMouseClick(pt.x, pt.y, player.runGold, player, texts, roomCallbacks);
                if (res.goldSpent > 0) player.runGold -= res.goldSpent;
                if (res.consumed) playSfx("select");
                if (res.shouldCloseRoom) advanceToNextFloor();
                return;
            }
            AltarControlSystem.AltarAction act = altarControl.handleButtonClick(
                pt.x, pt.y, player.runGold, shrineChoices, player, save, rand, altarChoiceGen
            );
            if (act.consumed) {
                applyAltarAction(act);
                return;
            }
            for (int i = 0; i < shrineChoices.size() && i < ui.cardRects.length; i++) {
                if (ui.cardRects[i].contains(pt)) {
                    if (altarControl.isBanishMode()) {
                        applyAltarAction(altarControl.tryBanishSlot(
                            i, shrineChoices, player, save, rand, altarChoiceGen
                        ));
                    } else {
                        pickRelic(i);
                    }
                    return;
                }
            }
            if (ui.healBtnRect.contains(pt)) buyHealAtShrine();
            else if (ui.forgeBtnRect.contains(pt)) tryForgeWeapon(true);
            return;
        }
        if (state == State.GAME_OVER) {
            if (ui.overRetryBtn.contains(pt)) startNewRun();
            else if (ui.overCharBtn.contains(pt)) { upgFeedbackTimer = 0; state = State.CHARACTER; }
            else if (ui.overMenuBtn.contains(pt)) state = State.MENU;
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        Point pt = toGamePoint(e.getPoint());
        mousePos.setLocation(pt);
        if (appearanceEditor.isOpen()) { appearanceEditor.handleMouseMove(pt.x, pt.y); return; }
        if (settingsOverlay.isOpen()) { settingsOverlay.handleMouseMove(pt.x, pt.y); return; }
        if (buildViewer.isOpen()) { buildViewer.handleMouseMove(pt.x, pt.y); return; }
        if (runHistory.isOpen()) { runHistory.handleMouseMove(pt.x, pt.y); return; }

        if (state == State.MENU && gameModes.isSelectorOpen()) {
            gameModes.handleMouseMove(pt.x, pt.y);
        } else if (state == State.SHRINE) {
            if (specialRooms.isOpen()) specialRooms.handleMouseMove(pt.x, pt.y);
            else altarControl.handleMouseMove(pt.x, pt.y);
        }
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        mouseMoved(e);
    }

    @Override
    public void mouseWheelMoved(MouseWheelEvent e) {
        if (runHistory.isOpen()) runHistory.handleMouseWheel(e.getWheelRotation());
        else if (buildViewer.isOpen()) buildViewer.handleMouseWheel(e.getWheelRotation());
    }

    @Override
    public void focusGained(FocusEvent e) {
        lastFrameNs = System.nanoTime();
    }

    @Override
    public void focusLost(FocusEvent e) {
        if (togglingFullscreen) return;
        keys.clear();
        if (settings.isAutoPauseOnFocusLoss() && state == State.PLAYING
                && !settingsOverlay.isOpen() && !buildViewer.isOpen()
                && !runHistory.isOpen() && !appearanceEditor.isOpen()) {
            state = State.PAUSED;
        }
    }

    @Override public void mouseReleased(MouseEvent e) {}
    @Override public void mouseClicked(MouseEvent e) {}
    @Override public void mouseEntered(MouseEvent e) {}
    @Override public void mouseExited(MouseEvent e) {}
}