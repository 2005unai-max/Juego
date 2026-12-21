package cryptclimber.world;

import static cryptclimber.config.GameConfig.HEIGHT;
import static cryptclimber.config.GameConfig.MAX_WEAPON_DMG_BONUS;
import static cryptclimber.config.GameConfig.MIN_ATTACK_INTERVAL;
import static cryptclimber.config.GameConfig.WIDTH;
import cryptclimber.config.GameConfig.Rarity;
import cryptclimber.model.Effects.FloatingText;
import cryptclimber.model.Player;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class SpecialRoomSystem {

    public enum RoomType {
        NORMAL_ALTAR,
        MERCHANT,
        CURSED_ALTAR
    }

    /**
     * Callbacks opcionales para que ofertas como Forja, Escudo o ULT conecten
     * con los sistemas de GamePanel sin acoplar dependencias.
     */
    public static class RoomCallbacks {
        public Runnable onForgeWeapon;
        public Runnable onGrantFloorShield;
        public Runnable onFillUltimate;
        public Runnable onMysteryRelic;
    }

    public static class ActionResult {
        public final boolean consumed;
        public final boolean shouldCloseRoom;
        public final int goldSpent;
        public final String message;

        ActionResult(boolean consumed, boolean shouldCloseRoom, int goldSpent, String message) {
            this.consumed = consumed;
            this.shouldCloseRoom = shouldCloseRoom;
            this.goldSpent = goldSpent;
            this.message = message;
        }

        public static ActionResult none() {
            return new ActionResult(false, false, 0, null);
        }
    }

    private static class Offer {
        final String iconId;
        final String title;
        final String desc;
        final String penaltyText;
        final Rarity rarity;
        final Color accent;
        final int goldCost;
        final boolean fullHealCheck;
        final boolean maxHpFloorCheck;
        final boolean dmgBonusCapCheck;
        final boolean mysteryRelic;
        final Runnable applyBenefit;
        final Runnable applyCurse;
        boolean purchased = false;

        Offer(String iconId, String title, String desc, String penaltyText,
              Rarity rarity, Color accent, int goldCost,
              boolean fullHealCheck, boolean maxHpFloorCheck,
              boolean dmgBonusCapCheck, boolean mysteryRelic,
              Runnable applyBenefit, Runnable applyCurse) {
            this.iconId = iconId;
            this.title = title;
            this.desc = desc;
            this.penaltyText = penaltyText;
            this.rarity = rarity;
            this.accent = accent;
            this.goldCost = goldCost;
            this.fullHealCheck = fullHealCheck;
            this.maxHpFloorCheck = maxHpFloorCheck;
            this.dmgBonusCapCheck = dmgBonusCapCheck;
            this.mysteryRelic = mysteryRelic;
            this.applyBenefit = applyBenefit;
            this.applyCurse = applyCurse;
        }
    }

    private static final double MAX_CRIT_CHANCE = 0.85;
    private static final double MIN_DASH_COOLDOWN = 0.24;

    private RoomType currentRoom = RoomType.NORMAL_ALTAR;
    private RoomType lastRoomType = RoomType.NORMAL_ALTAR;
    private boolean open = false;
    private int currentFloor = 1;

    private final List<Offer> offers = new ArrayList<>();
    private final List<Rectangle> cardBounds = new ArrayList<>();
    private final Rectangle continueBtn = new Rectangle((WIDTH - 300) / 2, 514, 300, 44);
    private int hoveredIdx = 0;
    private boolean continueHovered = false;

    private String statusMsg = "";
    private Color statusColor = Color.WHITE;
    private double statusTimer = 0.0;

    // Maldiciones acumuladas durante la partida actual
    private double curseEnemyHpMult = 1.0;
    private double curseEnemySpeedMult = 1.0;
    private double cursePlayerDmgTakenMult = 1.0;
    private final List<String> activeCurses = new ArrayList<>();

    public void resetForRun() {
        currentRoom = RoomType.NORMAL_ALTAR;
        lastRoomType = RoomType.NORMAL_ALTAR;
        open = false;
        currentFloor = 1;
        offers.clear();
        cardBounds.clear();
        hoveredIdx = 0;
        continueHovered = false;
        statusMsg = "";
        statusTimer = 0.0;

        curseEnemyHpMult = 1.0;
        curseEnemySpeedMult = 1.0;
        cursePlayerDmgTakenMult = 1.0;
        activeCurses.clear();
    }

    /**
     * Decide qué sala aparecerá tras despejar un piso y actualiza el historial.
     * En pisos de jefe y en el piso 1 se mantiene el Altar normal; a partir del piso 2
     * evita repetir el mismo tipo de sala especial dos veces seguidas.
     */
    public RoomType rollNextRoomType(int floorCleared, boolean wasBossFloor, Random rand) {
        if (wasBossFloor || floorCleared <= 1 || rand == null) {
            lastRoomType = RoomType.NORMAL_ALTAR;
            return RoomType.NORMAL_ALTAR;
        }
        if (floorCleared == 2) {
            lastRoomType = RoomType.MERCHANT;
            return RoomType.MERCHANT;
        }
        double roll = rand.nextDouble();
        RoomType chosen;
        if (lastRoomType == RoomType.MERCHANT) {
            chosen = (roll < 0.45) ? RoomType.CURSED_ALTAR : RoomType.NORMAL_ALTAR;
        } else if (lastRoomType == RoomType.CURSED_ALTAR) {
            chosen = (roll < 0.50) ? RoomType.MERCHANT : RoomType.NORMAL_ALTAR;
        } else if (roll < 0.42) {
            chosen = RoomType.MERCHANT;
        } else if (roll < 0.75) {
            chosen = RoomType.CURSED_ALTAR;
        } else {
            chosen = RoomType.NORMAL_ALTAR;
        }
        lastRoomType = chosen;
        return chosen;
    }

    public void openRoom(RoomType type, int floorNum, Player player,
                         RoomCallbacks callbacks, Random rand) {
        this.currentRoom = (type == null) ? RoomType.NORMAL_ALTAR : type;
        this.lastRoomType = this.currentRoom;
        this.currentFloor = Math.max(1, floorNum);
        this.offers.clear();
        this.cardBounds.clear();
        this.hoveredIdx = 0;
        this.continueHovered = false;
        this.statusMsg = "";
        this.statusTimer = 0.0;

        if (currentRoom == RoomType.NORMAL_ALTAR) {
            this.open = false;
            return;
        }

        Random safeRand = (rand != null) ? rand : new Random();
        if (currentRoom == RoomType.MERCHANT) {
            buildMerchantOffers(player, callbacks, safeRand);
            layoutCards(offers.size(), 205, 266, 20, 174);
        } else {
            buildCursedOffers(player, callbacks, safeRand);
            layoutCards(offers.size(), 264, 296, 28, 174);
        }
        this.open = true;
    }

    public void close() {
        this.open = false;
        this.offers.clear();
        this.cardBounds.clear();
    }

    private void buildMerchantOffers(Player player, RoomCallbacks cb, Random rand) {
        double priceScale = 1.0 + Math.min(0.85, (currentFloor - 1) * 0.08);
        boolean hasShieldCb = (cb != null && cb.onGrantFloorShield != null);
        boolean hasUltCb = (cb != null && cb.onFillUltimate != null);
        boolean weaponMaxed = (player != null && player.isMaxWeaponLevel());
        List<Offer> pool = new ArrayList<>();

        pool.add(new Offer("potion", "Elixir Vital",
            "Restaura el 100% de tu vida actual.", null,
            Rarity.COMMON, new Color(92, 245, 148),
            scalePrice(32, priceScale), true, false, false, false,
            () -> { if (player != null) player.hp = player.maxHp; }, null));

        pool.add(new Offer("heart", "Corazón Forjado",
            "+25 HP máx y cura 25 HP al instante.", null,
            Rarity.UNCOMMON, new Color(255, 102, 128),
            scalePrice(52, priceScale), false, false, false, false,
            () -> {
                if (player != null) {
                    player.maxHp += 25;
                    player.hp = Math.min(player.maxHp, player.hp + 25);
                }
            }, null));

        pool.add(new Offer("forge", "Piedra de Afilar",
            weaponMaxed
                ? "Arma MÁX: +18% bono daño (o +15 HP máx)."
                : "Mejora +1 nivel tu arma equipada (o +18% si MÁX).",
            null,
            Rarity.RARE, new Color(255, 198, 72),
            scalePrice(64, priceScale), false, false, false, false,
            () -> {
                if (cb != null && cb.onForgeWeapon != null) cb.onForgeWeapon.run();
                else if (player != null) player.addWeaponDamageBonus(0.18);
            }, null));

        if (player == null || player.weaponDamageBonus < MAX_WEAPON_DMG_BONUS - 0.001) {
            pool.add(new Offer("blade", "Tónico de Acero",
                "+18% bono de daño para toda la partida.", null,
                Rarity.UNCOMMON, new Color(255, 138, 62),
                scalePrice(48, priceScale), false, false, true, false,
                () -> { if (player != null) player.addWeaponDamageBonus(0.18); }, null));
        }

        pool.add(new Offer("crit", "Lente de Precisión",
            "+8% prob. crítico y +0.15x daño crítico.", null,
            Rarity.RARE, new Color(255, 224, 96),
            scalePrice(54, priceScale), false, false, false, false,
            () -> {
                if (player != null) {
                    player.critChance = Math.min(MAX_CRIT_CHANCE, player.critChance + 0.08);
                    player.addCritMult(0.15);
                }
            }, null));

        pool.add(new Offer("boots", "Botas de Seda",
            "+26 velocidad y -0.08s recarga de dash.", null,
            Rarity.COMMON, new Color(115, 225, 255),
            scalePrice(38, priceScale), false, false, false, false,
            () -> {
                if (player != null) {
                    player.playerSpeed += 26;
                    player.dashMaxCooldown = Math.min(player.dashMaxCooldown,
                        Math.max(MIN_DASH_COOLDOWN, player.dashMaxCooldown - 0.08));
                }
            }, null));

        pool.add(new Offer("shield", "Égida Portátil",
            hasShieldCb
                ? "Reactiva el escudo de piso y +0.15 HP/s."
                : "+0.35 HP/s de regen y cura +20 HP.",
            null,
            Rarity.UNCOMMON, new Color(108, 196, 255),
            scalePrice(46, priceScale), false, false, false, false,
            () -> {
                if (hasShieldCb) {
                    if (player != null) player.hpRegen += 0.15;
                    cb.onGrantFloorShield.run();
                } else if (player != null) {
                    player.hpRegen += 0.35;
                    player.hp = Math.min(player.maxHp, player.hp + 20);
                }
            }, null));

        pool.add(new Offer("ult", "Frasco de Éter",
            hasUltCb
                ? "Carga ULT al 100% y -10% recarga de arma."
                : "-10% recarga de arma y -0.08s recarga de dash.",
            null,
            Rarity.RARE, new Color(196, 118, 255),
            scalePrice(44, priceScale), false, false, false, false,
            () -> {
                if (player != null) {
                    player.attackInterval = Math.min(player.attackInterval,
                        Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * 0.90));
                    if (!hasUltCb) {
                        player.dashMaxCooldown = Math.min(player.dashMaxCooldown,
                            Math.max(MIN_DASH_COOLDOWN, player.dashMaxCooldown - 0.08));
                    }
                }
                if (hasUltCb) cb.onFillUltimate.run();
            }, null));

        // 3 ofertas aleatorias del catálogo + Reliquia Misteriosa fija en la 4.ª casilla
        Collections.shuffle(pool, rand);
        for (int i = 0; i < 3 && i < pool.size(); i++) {
            offers.add(pool.get(i));
        }

        offers.add(new Offer("mystery", "Reliquia Misteriosa",
            "Otorga la mejor reliquia entre 3 tiradas aleatorias.", null,
            Rarity.EPIC, new Color(214, 108, 255),
            scalePrice(76, priceScale), false, false, false, true,
            () -> {
                if (cb != null && cb.onMysteryRelic != null) {
                    cb.onMysteryRelic.run();
                } else if (player != null) {
                    player.addWeaponDamageBonus(0.22);
                }
            }, null));
    }

    private void buildCursedOffers(Player player, RoomCallbacks cb, Random rand) {
        boolean weaponMaxed = (player != null && player.isMaxWeaponLevel());
        List<Offer> pool = new ArrayList<>();

        pool.add(new Offer("skull", "Pacto del Rey Caído",
            "+40% bono de daño y +12% prob. crítica.",
            "-25 HP máx permanente.",
            Rarity.LEGENDARY, new Color(255, 86, 108), 0, false, true, false, false,
            () -> {
                if (player != null) {
                    player.addWeaponDamageBonus(0.40);
                    player.critChance = Math.min(MAX_CRIT_CHANCE, player.critChance + 0.12);
                }
            },
            () -> {
                if (player != null) {
                    player.maxHp = Math.max(40, player.maxHp - 25);
                    player.hp = Math.min(player.hp, player.maxHp);
                }
                activeCurses.add("Sangre Menguada");
            }));

        pool.add(new Offer("heart", "Sangre de Basalto",
            "+55 HP máx y cura 55 HP al instante.",
            "Enemigos +20% HP toda la partida.",
            Rarity.EPIC, new Color(212, 92, 255), 0, false, false, false, false,
            () -> {
                if (player != null) {
                    player.maxHp += 55;
                    player.hp = Math.min(player.maxHp, player.hp + 55);
                }
            },
            () -> {
                curseEnemyHpMult += 0.20;
                activeCurses.add("Furia Bastión");
            }));

        pool.add(new Offer("blade", "Hoja del Vacío",
            "-28% recarga y +1 proyectil extra (máx. +4).",
            "Recibes +22% de daño.",
            Rarity.LEGENDARY, new Color(255, 168, 62), 0, false, false, false, false,
            () -> {
                if (player != null) {
                    player.attackInterval = Math.min(player.attackInterval,
                        Math.max(MIN_ATTACK_INTERVAL, player.attackInterval * 0.72));
                    player.addExtraProjectiles(1);
                }
            },
            () -> {
                cursePlayerDmgTakenMult += 0.22;
                activeCurses.add("Piel de Cristal");
            }));

        pool.add(new Offer("forge", "Corona Avariciosa",
            weaponMaxed
                ? "+65% oro y +18% bono daño (o +15 HP máx)."
                : "+65% oro y +1 nivel de arma (o +18% si MÁX).",
            "Enemigos +16% velocidad.",
            Rarity.EPIC, new Color(255, 214, 72), 0, false, false, false, false,
            () -> {
                if (player != null) player.runGoldBonus += 0.65;
                if (cb != null && cb.onForgeWeapon != null) cb.onForgeWeapon.run();
                else if (player != null) player.addWeaponDamageBonus(0.18);
            },
            () -> {
                curseEnemySpeedMult += 0.16;
                activeCurses.add("Acecho Sombrío");
            }));

        pool.add(new Offer("crit", "Alma Efímera",
            "+0.45x daño crítico y +15% prob. crítica.",
            "Pierdes el 45% de tu HP actual.",
            Rarity.LEGENDARY, new Color(115, 232, 255), 0, false, false, false, false,
            () -> {
                if (player != null) {
                    player.addCritMult(0.45);
                    player.critChance = Math.min(MAX_CRIT_CHANCE, player.critChance + 0.15);
                }
            },
            () -> {
                if (player != null) {
                    player.hp = Math.max(1.0, player.hp * 0.55);
                }
                activeCurses.add("Tributo Vital");
            }));

        pool.add(new Offer("boots", "Ceniza Maldita",
            "+1 salto aéreo y -0.12s recarga de dash.",
            "Enemigos +15% HP y +10% vel.",
            Rarity.EPIC, new Color(128, 255, 178), 0, false, false, false, false,
            () -> {
                if (player != null) {
                    player.maxJumps++;
                    player.dashMaxCooldown = Math.min(player.dashMaxCooldown,
                        Math.max(MIN_DASH_COOLDOWN, player.dashMaxCooldown - 0.12));
                }
            },
            () -> {
                curseEnemyHpMult += 0.15;
                curseEnemySpeedMult += 0.10;
                activeCurses.add("Eco Maldito");
            }));

        Collections.shuffle(pool, rand);
        for (int i = 0; i < 3 && i < pool.size(); i++) {
            offers.add(pool.get(i));
        }
    }

    private void layoutCards(int count, int cardW, int cardH, int gap, int startY) {
        cardBounds.clear();
        int totalW = count * cardW + Math.max(0, count - 1) * gap;
        int startX = (WIDTH - totalW) / 2;
        for (int i = 0; i < count; i++) {
            cardBounds.add(new Rectangle(startX + i * (cardW + gap), startY, cardW, cardH));
        }
    }

    public void update(double dt) {
        if (statusTimer > 0) {
            statusTimer = Math.max(0.0, statusTimer - dt);
        }
    }

    public void handleMouseMove(int mx, int my) {
        if (!open) return;
        for (int i = 0; i < cardBounds.size(); i++) {
            if (cardBounds.get(i).contains(mx, my)) {
                hoveredIdx = i;
                break;
            }
        }
        continueHovered = continueBtn.contains(mx, my);
    }

    public ActionResult handleMouseClick(int mx, int my, int availableGold, Player player,
                                         List<FloatingText> texts, RoomCallbacks cb) {
        if (!open) return ActionResult.none();

        if (continueBtn.contains(mx, my)) {
            close();
            return new ActionResult(false, true, 0, "Continuando al siguiente piso");
        }

        for (int i = 0; i < cardBounds.size(); i++) {
            if (cardBounds.get(i).contains(mx, my)) {
                hoveredIdx = i;
                return selectOffer(i, availableGold, player, texts);
            }
        }
        return ActionResult.none();
    }

    public ActionResult handleKeyPress(int keyCode, int availableGold, Player player,
                                       List<FloatingText> texts, RoomCallbacks cb) {
        if (!open) return ActionResult.none();

        if (keyCode == KeyEvent.VK_ESCAPE || keyCode == KeyEvent.VK_SPACE) {
            close();
            return new ActionResult(false, true, 0, "Continuando");
        }

        if (offers.isEmpty()) return ActionResult.none();

        if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_A) {
            hoveredIdx = (hoveredIdx - 1 + offers.size()) % offers.size();
            return ActionResult.none();
        }
        if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_D) {
            hoveredIdx = (hoveredIdx + 1) % offers.size();
            return ActionResult.none();
        }
        if (keyCode == KeyEvent.VK_ENTER) {
            return selectOffer(hoveredIdx, availableGold, player, texts);
        }

        if (keyCode >= KeyEvent.VK_1 && keyCode <= KeyEvent.VK_4) {
            int idx = keyCode - KeyEvent.VK_1;
            if (idx < offers.size()) {
                hoveredIdx = idx;
                return selectOffer(idx, availableGold, player, texts);
            }
        }
        return ActionResult.none();
    }

    private ActionResult selectOffer(int idx, int availableGold, Player player, List<FloatingText> texts) {
        if (idx < 0 || idx >= offers.size()) return ActionResult.none();
        Offer off = offers.get(idx);

        if (off.purchased) {
            showStatus("Ya adquirido.", new Color(185, 185, 200));
            return ActionResult.none();
        }

        if (currentRoom == RoomType.MERCHANT) {
            if (off.fullHealCheck && player != null && player.hp >= player.maxHp - 0.5) {
                showStatus("¡Tu vida ya está al máximo!", new Color(255, 212, 96));
                return ActionResult.none();
            }
            if (off.dmgBonusCapCheck && player != null
                    && player.weaponDamageBonus >= MAX_WEAPON_DMG_BONUS - 0.001) {
                showStatus("¡Tu bono de daño ya está al máximo!", new Color(255, 212, 96));
                return ActionResult.none();
            }
            if (availableGold < off.goldCost) {
                showStatus("¡Oro insuficiente! (" + off.goldCost + " oro)", new Color(255, 98, 108));
                return ActionResult.none();
            }

            off.purchased = true;
            if (off.applyBenefit != null) off.applyBenefit.run();
            if (texts != null && player != null) {
                texts.add(new FloatingText(player.px - 18, player.py - 22,
                    "¡" + off.title.toUpperCase(Locale.ROOT) + "!", off.accent, 1.1));
            }
            showStatus("¡Compra realizada: " + off.title + "!", new Color(115, 255, 178));
            return new ActionResult(true, false, off.goldCost, off.title);
        }

        // Altar Maldito: impide pactos sin coste cuando el HP máx ya tocó el suelo de 40
        if (off.maxHpFloorCheck && player != null && player.maxHp <= 40.0) {
            showStatus("Tu HP máx ya está en el límite (40).", new Color(255, 148, 162));
            return ActionResult.none();
        }

        // Permite un solo pacto y luego cierra la sala
        off.purchased = true;
        if (off.applyBenefit != null) off.applyBenefit.run();
        if (off.applyCurse != null) off.applyCurse.run();
        if (texts != null && player != null) {
            texts.add(new FloatingText(player.px - 36, player.py - 26,
                "¡PACTO: " + off.title.toUpperCase(Locale.ROOT) + "!", off.accent, 1.8));
        }
        close();
        return new ActionResult(true, true, 0, "¡Pacto sellado!");
    }

    private void showStatus(String msg, Color col) {
        this.statusMsg = msg;
        this.statusColor = col;
        this.statusTimer = 1.65;
    }

    public void renderOverlay(Graphics2D g, int availableGold, Player player, double animTime) {
        if (!open) return;

        boolean isMerchant = (currentRoom == RoomType.MERCHANT);
        Color theme = isMerchant ? new Color(255, 198, 72) : new Color(224, 68, 118);

        // Fondo oscuro translúcido
        g.setColor(isMerchant ? new Color(14, 12, 22, 226) : new Color(24, 8, 18, 232));
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // Halo central sutil
        int glowR = 260 + (int) (Math.sin(animTime * 2.5) * 14);
        g.setColor(new Color(theme.getRed(), theme.getGreen(), theme.getBlue(), 22));
        g.fillOval(WIDTH / 2 - glowR, 280 - glowR, glowR * 2, glowR * 2);

        // Encabezado
        g.setFont(new Font("Monospaced", Font.BOLD, 30));
        String title = isMerchant ? "MERCADER ERRANTE" : "ALTAR MALDITO";
        drawCenteredString(g, title, WIDTH / 2, 74, theme);

        g.setFont(new Font("Monospaced", Font.PLAIN, 14));
        String sub = isMerchant
            ? "Gasta tu oro antes de bajar al siguiente piso"
            : "Elige 1 pacto Épico o Legendario... o rechaza el sacrificio";
        drawCenteredString(g, sub, WIDTH / 2, 100, new Color(220, 215, 235));

        // Indicador de oro o de vida/maldiciones
        String badgeText = isMerchant
            ? ("ORO DISPONIBLE: " + availableGold + "g")
            : String.format(Locale.US, "HP: %d/%d  •  MALDICIONES: %d",
                (player != null ? (int) Math.ceil(player.hp) : 0),
                (player != null ? (int) Math.ceil(player.maxHp) : 0),
                activeCurses.size());
        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        FontMetrics bfm = g.getFontMetrics();
        int bw = bfm.stringWidth(badgeText) + 28;
        int bx = (WIDTH - bw) / 2;
        g.setColor(new Color(28, 22, 42, 230));
        g.fillRoundRect(bx, 114, bw, 26, 8, 8);
        g.setColor(theme);
        g.drawRoundRect(bx, 114, bw, 26, 8, 8);
        g.setColor(isMerchant ? new Color(255, 228, 128) : new Color(255, 192, 205));
        g.drawString(badgeText, bx + 14, 132);

        // Resumen acumulado de maldiciones activas
        if (!isMerchant && !activeCurses.isEmpty()) {
            int hpPct = (int) Math.round((curseEnemyHpMult - 1.0) * 100.0);
            int spdPct = (int) Math.round((curseEnemySpeedMult - 1.0) * 100.0);
            int dmgPct = (int) Math.round((cursePlayerDmgTakenMult - 1.0) * 100.0);
            String summary = String.format(Locale.US,
                "Acumulado:  HP enem. +%d%%  •  Vel. enem. +%d%%  •  Daño recibido +%d%%",
                hpPct, spdPct, dmgPct);
            g.setFont(new Font("Monospaced", Font.PLAIN, 11));
            drawCenteredString(g, summary, WIDTH / 2, 158, new Color(255, 152, 168));
        }

        // Tarjetas
        for (int i = 0; i < offers.size(); i++) {
            Offer off = offers.get(i);
            Rectangle r = cardBounds.get(i);
            boolean hovered = (i == hoveredIdx);
            boolean canAfford = !isMerchant || (availableGold >= off.goldCost);

            Color cardBg = off.purchased
                ? new Color(24, 24, 30, 195)
                : (hovered ? new Color(42, 34, 62, 246) : new Color(26, 22, 40, 238));
            g.setColor(cardBg);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);

            Color border = off.purchased
                ? new Color(92, 92, 108)
                : (hovered ? off.accent : new Color(off.accent.getRed(), off.accent.getGreen(), off.accent.getBlue(), 165));
            g.setColor(border);
            g.setStroke(new BasicStroke(hovered ? 3.0f : 1.8f));
            g.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14);
            g.setStroke(new BasicStroke(1f));

            // Etiqueta de tecla rápida [1..4]
            g.setFont(new Font("Monospaced", Font.BOLD, 11));
            g.setColor(new Color(200, 195, 220));
            g.drawString("[" + (i + 1) + "]", r.x + 12, r.y + 20);

            // Etiqueta de rareza sincronizada con GameConfig.Rarity
            String rarTxt = rarityLabel(off.rarity);
            FontMetrics rfm = g.getFontMetrics();
            g.setColor(off.accent);
            g.drawString(rarTxt, r.x + r.width - rfm.stringWidth(rarTxt) - 12, r.y + 20);

            // Icono vectorial
            int iconCx = r.x + r.width / 2;
            int iconCy = r.y + 66;
            g.setColor(new Color(off.accent.getRed(), off.accent.getGreen(), off.accent.getBlue(), 42));
            g.fillOval(iconCx - 28, iconCy - 28, 56, 56);
            drawOfferIcon(g, off.iconId, off.purchased ? Color.GRAY : off.accent, iconCx, iconCy);

            // Título
            g.setFont(new Font("Monospaced", Font.BOLD, isMerchant ? 14 : 16));
            drawCenteredString(g, off.title, iconCx, r.y + 116,
                off.purchased ? Color.GRAY : Color.WHITE);

            // Descripción envuelta
            g.setFont(new Font("Monospaced", Font.PLAIN, 12));
            drawWrappedText(g, off.desc, r.x + 16, r.y + 144, r.width - 32, 16,
                off.purchased ? Color.GRAY : new Color(224, 222, 238));

            // Coste o sacrificio
            if (isMerchant) {
                int pillY = r.y + r.height - 46;
                String priceTxt = off.purchased ? "AGOTADO" : (off.goldCost + " ORO");
                Color pillColor = off.purchased
                    ? new Color(84, 84, 98)
                    : (canAfford ? new Color(255, 198, 72) : new Color(210, 72, 86));
                g.setColor(new Color(pillColor.getRed(), pillColor.getGreen(), pillColor.getBlue(), 42));
                g.fillRoundRect(r.x + 24, pillY, r.width - 48, 30, 8, 8);
                g.setColor(pillColor);
                g.drawRoundRect(r.x + 24, pillY, r.width - 48, 30, 8, 8);
                g.setFont(new Font("Monospaced", Font.BOLD, 13));
                drawCenteredString(g, priceTxt, iconCx, pillY + 20, pillColor);
            } else {
                int penY = r.y + r.height - 80;
                g.setColor(new Color(145, 24, 48, 135));
                g.fillRoundRect(r.x + 14, penY, r.width - 28, 62, 8, 8);
                g.setColor(new Color(255, 92, 118));
                g.drawRoundRect(r.x + 14, penY, r.width - 28, 62, 8, 8);
                g.setFont(new Font("Monospaced", Font.BOLD, 11));
                drawCenteredString(g, "SACRIFICIO:", iconCx, penY + 18, new Color(255, 148, 162));
                g.setFont(new Font("Monospaced", Font.PLAIN, 11));
                drawWrappedText(g, off.penaltyText, r.x + 22, penY + 35, r.width - 44, 15, Color.WHITE);
            }
        }

        // Mensaje de estado temporal
        if (statusTimer > 0 && !statusMsg.isEmpty()) {
            g.setFont(new Font("Monospaced", Font.BOLD, 14));
            drawCenteredString(g, statusMsg, WIDTH / 2, 494, statusColor);
        }

        // Botón continuar / rechazar
        g.setColor(continueHovered ? new Color(68, 58, 92) : new Color(36, 30, 52));
        g.fillRoundRect(continueBtn.x, continueBtn.y, continueBtn.width, continueBtn.height, 10, 10);
        g.setColor(continueHovered ? theme : new Color(165, 158, 192));
        g.setStroke(new BasicStroke(continueHovered ? 2.4f : 1.5f));
        g.drawRoundRect(continueBtn.x, continueBtn.y, continueBtn.width, continueBtn.height, 10, 10);
        g.setStroke(new BasicStroke(1f));

        g.setFont(new Font("Monospaced", Font.BOLD, 13));
        String btnTxt = isMerchant ? "CONTINUAR [ESPACIO / ESC]" : "RECHAZAR PACTO [ESPACIO / ESC]";
        drawCenteredString(g, btnTxt, continueBtn.x + continueBtn.width / 2, continueBtn.y + 27, Color.WHITE);
    }

    public void drawCurseHudBadge(Graphics2D g, int x, int y) {
        if (activeCurses.isEmpty()) return;
        String txt = "MALDICIÓN x" + activeCurses.size();
        g.setFont(new Font("Monospaced", Font.BOLD, 10));
        int w = g.getFontMetrics().stringWidth(txt) + 14;
        g.setColor(new Color(42, 14, 24, 220));
        g.fillRoundRect(x, y, w, 19, 6, 6);
        g.setColor(new Color(255, 86, 118));
        g.drawRoundRect(x, y, w, 19, 6, 6);
        g.drawString(txt, x + 7, y + 13);
    }

    private void drawOfferIcon(Graphics2D g, String id, Color c, int cx, int cy) {
        g.setColor(c);
        switch (id) {
            case "potion":
                g.fillOval(cx - 11, cy - 4, 22, 18);
                g.fillRect(cx - 5, cy - 14, 10, 12);
                g.setColor(Color.WHITE);
                g.fillRect(cx - 7, cy - 16, 14, 3);
                break;
            case "heart":
                g.fillOval(cx - 12, cy - 10, 13, 13);
                g.fillOval(cx - 1, cy - 10, 13, 13);
                g.fillPolygon(new int[]{cx - 12, cx + 12, cx}, new int[]{cy - 1, cy - 1, cy + 14}, 3);
                break;
            case "forge":
                g.fillRect(cx - 12, cy - 2, 24, 7);
                g.fillRect(cx - 6, cy + 5, 12, 8);
                g.setColor(Color.WHITE);
                g.fillRect(cx - 14, cy - 5, 18, 4);
                break;
            case "blade":
                Polygon blade = new Polygon(
                    new int[]{cx + 12, cx + 4, cx - 12, cx - 8},
                    new int[]{cy - 12, cy + 2, cy + 12, cy + 4},
                    4
                );
                g.fillPolygon(blade);
                g.setColor(Color.WHITE);
                g.drawLine(cx - 8, cy + 8, cx + 10, cy - 10);
                break;
            case "crit":
                Polygon star = new Polygon(
                    new int[]{cx, cx + 4, cx + 14, cx + 4, cx, cx - 4, cx - 14, cx - 4},
                    new int[]{cy - 14, cy - 4, cy, cy + 4, cy + 14, cy + 4, cy, cy - 4},
                    8
                );
                g.fillPolygon(star);
                break;
            case "boots":
                g.fillRect(cx - 10, cy - 12, 10, 18);
                g.fillRect(cx - 10, cy + 2, 22, 9);
                g.setColor(Color.WHITE);
                g.drawLine(cx - 14, cy - 2, cx - 11, cy - 2);
                g.drawLine(cx - 15, cy + 4, cx - 11, cy + 4);
                break;
            case "shield":
                Polygon shield = new Polygon(
                    new int[]{cx - 11, cx + 11, cx + 11, cx, cx - 11},
                    new int[]{cy - 12, cy - 12, cy + 2, cy + 14, cy + 2},
                    5
                );
                g.fillPolygon(shield);
                g.setColor(Color.WHITE);
                g.drawPolygon(shield);
                break;
            case "ult":
                g.setStroke(new BasicStroke(2.2f));
                g.drawOval(cx - 12, cy - 12, 24, 24);
                g.setStroke(new BasicStroke(1f));
                g.fillOval(cx - 6, cy - 6, 12, 12);
                g.setColor(Color.WHITE);
                g.fillOval(cx - 2, cy - 2, 4, 4);
                break;
            case "skull":
                g.fillOval(cx - 11, cy - 12, 22, 18);
                g.fillRect(cx - 7, cy + 3, 14, 9);
                g.setColor(new Color(24, 8, 18));
                g.fillOval(cx - 7, cy - 4, 5, 5);
                g.fillOval(cx + 2, cy - 4, 5, 5);
                break;
            default: // "mystery"
                Polygon chest = new Polygon(
                    new int[]{cx - 13, cx + 13, cx + 13, cx - 13},
                    new int[]{cy - 8, cy - 8, cy + 10, cy + 10},
                    4
                );
                g.fillPolygon(chest);
                g.setFont(new Font("Monospaced", Font.BOLD, 16));
                drawCenteredString(g, "?", cx, cy + 7, new Color(26, 22, 40));
                break;
        }
    }

    private String rarityLabel(Rarity r) {
        return (r != null) ? r.label : Rarity.COMMON.label;
    }

    private void drawCenteredString(Graphics2D g, String text, int cx, int y, Color col) {
        FontMetrics fm = g.getFontMetrics();
        int x = cx - fm.stringWidth(text) / 2;
        g.setColor(Color.BLACK);
        g.drawString(text, x + 1, y + 1);
        g.setColor(col);
        g.drawString(text, x, y);
    }

    private void drawWrappedText(Graphics2D g, String text, int x, int y,
                                 int maxWidth, int lineHeight, Color col) {
        if (text == null || text.isEmpty()) return;
        g.setColor(col);
        FontMetrics fm = g.getFontMetrics();
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int cy = y;

        for (String word : words) {
            String candidate = (line.length() == 0) ? word : (line + " " + word);
            if (fm.stringWidth(candidate) > maxWidth && line.length() > 0) {
                g.drawString(line.toString(), x, cy);
                line = new StringBuilder(word);
                cy += lineHeight;
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (line.length() > 0) {
            g.drawString(line.toString(), x, cy);
        }
    }

    private int scalePrice(int base, double mult) {
        return Math.max(15, (int) Math.round((base * mult) / 5.0) * 5);
    }

    public boolean isOpen() { return open; }
    public RoomType getCurrentRoom() { return currentRoom; }
    public double getEnemyHpMult() { return curseEnemyHpMult; }
    public double getEnemySpeedMult() { return curseEnemySpeedMult; }
    public double getPlayerDmgTakenMult() { return cursePlayerDmgTakenMult; }
    public int getCurseCount() { return activeCurses.size(); }
    public List<String> getActiveCurses() { return Collections.unmodifiableList(activeCurses); }
}