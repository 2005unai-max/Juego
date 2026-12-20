package cryptclimber.systems;

import cryptclimber.core.Assets;
import cryptclimber.core.SaveData;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public class HeroAppearanceSystem {

    public enum UnlockType {
        FREE,
        GOLD,
        FLOOR,
        KILLS,
        BOSS_FLOOR
    }

    public enum ArmorStyle {
        // 4 gratis desde el inicio
        EXPLORER_TUNIC(0, "Túnica de Explorador", "Ligera, con bufanda y rostro visible",
            UnlockType.FREE, 0, new Color(110, 225, 155)),
        CHAINMAIL(1, "Cota de Malla", "Yelmo abierto y anillas reforzadas",
            UnlockType.FREE, 0, new Color(170, 200, 230)),
        ROGUE_CLOAK(2, "Capa de Pícaro", "Capucha sombría y capa rasgada",
            UnlockType.FREE, 0, new Color(165, 135, 235)),
        ARCANE_ROBE(3, "Manto Arcano", "Sombrero de mago y túnica rúnica",
            UnlockType.FREE, 0, new Color(90, 225, 255)),

        // 3 de tienda (caras)
        PLATE_ARMOR(4, "Armadura de Placas", "Yelmo cerrado con penacho y hombreras",
            UnlockType.GOLD, 2000, new Color(255, 214, 64)),
        ROYAL_GOLDEN(5, "Coraza Real Dorada", "Corona real, manto noble y ribetes de oro",
            UnlockType.GOLD, 4500, new Color(255, 195, 60)),
        VOID_ARMOR(6, "Armadura del Vacío", "Casco astral con visor luminoso",
            UnlockType.GOLD, 8000, new Color(195, 110, 255)),

        // 2 por pisos alcanzados
        OBSIDIAN_PLATE(7, "Placas de Obsidiana", "Púas volcánicas forjadas en el Piso 10",
            UnlockType.FLOOR, 10, new Color(255, 135, 65)),
        ABYSSAL_SENTINEL(8, "Centinela Abisal", "Yelmo alado de guardián del Piso 20",
            UnlockType.FLOOR, 20, new Color(80, 240, 225)),

        // 2 por bajas acumuladas
        CRIMSON_HUNTER(9, "Cazador Carmesí", "Mascara de caza y capa de veterano",
            UnlockType.KILLS, 250, new Color(245, 80, 100)),
        SOUL_REAPER(10, "Segador de Almas", "Capucha espectral con ojos brillantes",
            UnlockType.KILLS, 750, new Color(110, 255, 195)),

        // 2 por derrotar jefe de nivel alto
        DEMON_SLAYER(11, "Matademonios", "Yelmo cornudo trofeo del jefe de Piso 15+",
            UnlockType.BOSS_FLOOR, 15, new Color(255, 105, 70)),
        TYRANT_CROWN(12, "Corona del Tirano", "Armadura imperial del conquistador (Jefe 25+)",
            UnlockType.BOSS_FLOOR, 25, new Color(255, 225, 95));

        public final int id;
        public final String displayName;
        public final String shortDesc;
        public final UnlockType unlockType;
        public final int requirement;
        public final Color badgeColor;

        ArmorStyle(int id, String displayName, String shortDesc,
                   UnlockType unlockType, int requirement, Color badgeColor) {
            this.id = id;
            this.displayName = displayName;
            this.shortDesc = shortDesc;
            this.unlockType = unlockType;
            this.requirement = requirement;
            this.badgeColor = badgeColor;
        }

        public String getUnlockShortLabel() {
            switch (unlockType) {
                case FREE:       return "GRATIS";
                case GOLD:       return requirement + "G";
                case FLOOR:      return "PISO " + requirement;
                case KILLS:      return requirement + " BAJAS";
                case BOSS_FLOOR: return "JEFE P." + requirement + "+";
                default:         return "";
            }
        }

        public static ArmorStyle fromId(int id) {
            for (ArmorStyle a : values()) {
                if (a.id == id) return a;
            }
            return EXPLORER_TUNIC;
        }
    }

    public static class ColorSwatch {
        public final String name;
        public final Color color;

        public ColorSwatch(String name, Color color) {
            this.name = name;
            this.color = color;
        }
    }

    public static class ActionResult {
        public final boolean success;
        public final String message;
        public final Color color;

        public ActionResult(boolean success, String message, Color color) {
            this.success = success;
            this.message = message;
            this.color = color;
        }
    }

    public static final ColorSwatch[] SKIN_PALETTE = {
        new ColorSwatch("Clara",     new Color(246, 212, 184)),
        new ColorSwatch("Cálida",    new Color(232, 186, 146)),
        new ColorSwatch("Bronceada", new Color(204, 150, 108)),
        new ColorSwatch("Morena",    new Color(162, 108, 74)),
        new ColorSwatch("Oscura",    new Color(112, 72, 50)),
        new ColorSwatch("Pálida",    new Color(224, 224, 238))
    };

    public static final ColorSwatch[] HAIR_PALETTE = {
        new ColorSwatch("Castaño",   new Color(128, 78, 46)),
        new ColorSwatch("Negro",     new Color(44, 42, 58)),
        new ColorSwatch("Rubio",     new Color(242, 206, 98)),
        new ColorSwatch("Pelirrojo", new Color(214, 86, 48)),
        new ColorSwatch("Blanco",    new Color(235, 240, 248)),
        new ColorSwatch("Azul",      new Color(68, 165, 245)),
        new ColorSwatch("Violeta",   new Color(172, 92, 242)),
        new ColorSwatch("Esmeralda", new Color(68, 212, 138))
    };

    public static final ColorSwatch[] PRIMARY_PALETTE = {
        new ColorSwatch("Acero",     new Color(188, 202, 222)),
        new ColorSwatch("Carbón",    new Color(74, 80, 102)),
        new ColorSwatch("Cobalto",   new Color(72, 136, 228)),
        new ColorSwatch("Carmesí",   new Color(206, 56, 76)),
        new ColorSwatch("Esmeralda", new Color(56, 178, 114)),
        new ColorSwatch("Oro",       new Color(238, 194, 62)),
        new ColorSwatch("Amatista",  new Color(148, 82, 218)),
        new ColorSwatch("Marfil",    new Color(232, 226, 210)),
        new ColorSwatch("Bronce",    new Color(178, 114, 68)),
        new ColorSwatch("Turquesa",  new Color(52, 198, 208))
    };

    public static final ColorSwatch[] ACCENT_PALETTE = {
        new ColorSwatch("Rojo",      new Color(230, 52, 72)),
        new ColorSwatch("Cian",      new Color(65, 240, 255)),
        new ColorSwatch("Dorado",    new Color(255, 214, 64)),
        new ColorSwatch("Púrpura",   new Color(178, 86, 242)),
        new ColorSwatch("Bosque",    new Color(78, 218, 116)),
        new ColorSwatch("Naranja",   new Color(248, 136, 48)),
        new ColorSwatch("Fucsia",    new Color(244, 92, 188)),
        new ColorSwatch("Obsidiana", new Color(52, 54, 72)),
        new ColorSwatch("Nieve",     new Color(244, 248, 255)),
        new ColorSwatch("Marino",    new Color(58, 108, 212))
    };

    private final SaveData save;
    private final Assets assets;

    public HeroAppearanceSystem(SaveData save, Assets assets) {
        this.save = save;
        this.assets = assets;
        sanitizeSavedIndices();
        if (!isUnlocked(getSelectedArmor())) {
            save.heroArmorId = ArmorStyle.EXPLORER_TUNIC.id;
        }
        applyToAssets();
    }

    private void sanitizeSavedIndices() {
        save.heroSkinIdx    = wrapIndex(save.heroSkinIdx, SKIN_PALETTE.length);
        save.heroHairIdx    = wrapIndex(save.heroHairIdx, HAIR_PALETTE.length);
        save.heroPrimaryIdx = wrapIndex(save.heroPrimaryIdx, PRIMARY_PALETTE.length);
        save.heroAccentIdx  = wrapIndex(save.heroAccentIdx, ACCENT_PALETTE.length);
        save.heroArmorId    = ArmorStyle.fromId(save.heroArmorId).id;
    }

    public ArmorStyle getSelectedArmor() {
        return ArmorStyle.fromId(save.heroArmorId);
    }

    public boolean isFemale() {
        return save.heroFemale;
    }

    public int getSkinIndex()    { return wrapIndex(save.heroSkinIdx, SKIN_PALETTE.length); }
    public int getHairIndex()    { return wrapIndex(save.heroHairIdx, HAIR_PALETTE.length); }
    public int getPrimaryIndex() { return wrapIndex(save.heroPrimaryIdx, PRIMARY_PALETTE.length); }
    public int getAccentIndex()  { return wrapIndex(save.heroAccentIdx, ACCENT_PALETTE.length); }

    public boolean isUnlocked(ArmorStyle armor) {
        switch (armor.unlockType) {
            case FREE:
                return true;
            case GOLD:
                return save.hasPurchasedArmor(armor.id);
            case FLOOR:
                return save.maxFloor >= armor.requirement;
            case KILLS:
                return save.totalKills >= armor.requirement;
            case BOSS_FLOOR:
                return save.maxBossFloorKilled >= armor.requirement;
            default:
                return false;
        }
    }

    public int getUnlockedCount() {
        int count = 0;
        for (ArmorStyle a : ArmorStyle.values()) {
            if (isUnlocked(a)) count++;
        }
        return count;
    }

    public String getProgressHint(ArmorStyle armor) {
        if (isUnlocked(armor)) {
            return (getSelectedArmor() == armor) ? "Equipada actualmente" : "Desbloqueada • Clic para equipar";
        }
        switch (armor.unlockType) {
            case GOLD:
                int missing = Math.max(0, armor.requirement - save.bankGold);
                return missing == 0
                    ? "Disponible en tienda • Comprar por " + armor.requirement + "G"
                    : "Tienda: " + armor.requirement + "G (te faltan " + missing + "G)";
            case FLOOR:
                return "Llega al Piso " + armor.requirement + " (tu récord: Piso " + save.maxFloor + ")";
            case KILLS:
                return "Consigue " + armor.requirement + " bajas totales (" + save.totalKills + "/" + armor.requirement + ")";
            case BOSS_FLOOR:
                String cur = save.maxBossFloorKilled > 0 ? ("Piso " + save.maxBossFloorKilled) : "ninguno";
                return "Derrota al jefe del Piso " + armor.requirement + "+ (máx. jefe: " + cur + ")";
            default:
                return "";
        }
    }

    public ActionResult selectOrBuyArmor(ArmorStyle armor) {
        if (isUnlocked(armor)) {
            save.heroArmorId = armor.id;
            save.save();
            applyToAssets();
            return new ActionResult(true, "Armadura equipada: " + armor.displayName, new Color(90, 255, 160));
        }

        if (armor.unlockType == UnlockType.GOLD) {
            if (save.bankGold < armor.requirement) {
                int diff = armor.requirement - save.bankGold;
                return new ActionResult(false, "Necesitas " + diff + "G más para comprar " + armor.displayName + ".",
                    new Color(255, 105, 115));
            }
            save.bankGold -= armor.requirement;
            save.markArmorPurchased(armor.id);
            save.heroArmorId = armor.id;
            save.save();
            applyToAssets();
            return new ActionResult(true, "¡" + armor.displayName + " comprada y equipada!", new Color(255, 214, 64));
        }

        return new ActionResult(false, "Bloqueada: " + getProgressHint(armor), new Color(255, 165, 85));
    }

    public void setFemale(boolean female) {
        if (save.heroFemale != female) {
            save.heroFemale = female;
            save.save();
            applyToAssets();
        }
    }

    public void toggleGender() {
        setFemale(!save.heroFemale);
    }

    public void setSkinIndex(int idx) {
        save.heroSkinIdx = wrapIndex(idx, SKIN_PALETTE.length);
        save.save();
        applyToAssets();
    }

    public void setHairIndex(int idx) {
        save.heroHairIdx = wrapIndex(idx, HAIR_PALETTE.length);
        save.save();
        applyToAssets();
    }

    public void setPrimaryIndex(int idx) {
        save.heroPrimaryIdx = wrapIndex(idx, PRIMARY_PALETTE.length);
        save.save();
        applyToAssets();
    }

    public void setAccentIndex(int idx) {
        save.heroAccentIdx = wrapIndex(idx, ACCENT_PALETTE.length);
        save.save();
        applyToAssets();
    }

    public void cycleSkin(int delta)    { setSkinIndex(save.heroSkinIdx + delta); }
    public void cycleHair(int delta)    { setHairIndex(save.heroHairIdx + delta); }
    public void cyclePrimary(int delta) { setPrimaryIndex(save.heroPrimaryIdx + delta); }
    public void cycleAccent(int delta)  { setAccentIndex(save.heroAccentIdx + delta); }

    public void resetDefaultLook() {
        save.heroFemale = false;
        save.heroArmorId = ArmorStyle.EXPLORER_TUNIC.id;
        save.heroSkinIdx = 0;
        save.heroHairIdx = 0;
        save.heroPrimaryIdx = 0;
        save.heroAccentIdx = 0;
        save.save();
        applyToAssets();
    }

    public void randomizeLook() {
        java.util.Random r = new java.util.Random();
        save.heroFemale = r.nextBoolean();
        save.heroSkinIdx = r.nextInt(SKIN_PALETTE.length);
        save.heroHairIdx = r.nextInt(HAIR_PALETTE.length);
        save.heroPrimaryIdx = r.nextInt(PRIMARY_PALETTE.length);
        save.heroAccentIdx = r.nextInt(ACCENT_PALETTE.length);

        java.util.List<ArmorStyle> unlocked = new java.util.ArrayList<>();
        for (ArmorStyle a : ArmorStyle.values()) {
            if (isUnlocked(a)) unlocked.add(a);
        }
        if (!unlocked.isEmpty()) {
            save.heroArmorId = unlocked.get(r.nextInt(unlocked.size())).id;
        }
        save.save();
        applyToAssets();
    }

    public void applyToAssets() {
        BufferedImage[] frames = buildPreviewSprites(
            save.heroFemale, getSelectedArmor(),
            getSkinIndex(), getHairIndex(), getPrimaryIndex(), getAccentIndex()
        );
        assets.setHeroSprites(frames[0], frames[1]);
    }

    public BufferedImage[] buildPreviewSprites(boolean female, ArmorStyle armor,
                                               int skinIdx, int hairIdx, int primaryIdx, int accentIdx) {
        Map<Character, Color> pal = buildPalette(
            SKIN_PALETTE[wrapIndex(skinIdx, SKIN_PALETTE.length)].color,
            HAIR_PALETTE[wrapIndex(hairIdx, HAIR_PALETTE.length)].color,
            PRIMARY_PALETTE[wrapIndex(primaryIdx, PRIMARY_PALETTE.length)].color,
            ACCENT_PALETTE[wrapIndex(accentIdx, ACCENT_PALETTE.length)].color,
            armor
        );
        BufferedImage r1 = Assets.makeSprite(getGrid(armor, female, 0), pal);
        BufferedImage r2 = Assets.makeSprite(getGrid(armor, female, 1), pal);
        return new BufferedImage[]{ r1, r2 };
    }

    private Map<Character, Color> buildPalette(Color skin, Color hair, Color primary, Color accent, ArmorStyle armor) {
        Map<Character, Color> pal = new HashMap<>();
        pal.put('K', new Color(18, 16, 26));
        pal.put('W', new Color(248, 250, 255));
        pal.put('S', skin);
        pal.put('s', scaleColor(skin, 0.78));
        pal.put('C', hair);
        pal.put('c', scaleColor(hair, 0.68));
        pal.put('P', primary);
        pal.put('p', scaleColor(primary, 0.62));
        pal.put('H', scaleColor(primary, 1.24));
        pal.put('A', accent);
        pal.put('a', scaleColor(accent, 0.62));
        pal.put('G', new Color(255, 214, 64));
        pal.put('g', new Color(184, 134, 28));
        pal.put('B', new Color(64, 44, 34));

        // Color de ojos o visor según el estilo de armadura
        if (armor == ArmorStyle.VOID_ARMOR || armor == ArmorStyle.SOUL_REAPER || armor == ArmorStyle.ABYSSAL_SENTINEL) {
            pal.put('E', scaleColor(accent, 1.28));
        } else if (armor == ArmorStyle.DEMON_SLAYER || armor == ArmorStyle.OBSIDIAN_PLATE) {
            pal.put('E', new Color(255, 198, 64));
        } else {
            pal.put('E', new Color(34, 40, 62));
        }
        return pal;
    }

    private String[] getGrid(ArmorStyle armor, boolean female, int frame) {
        switch (armor) {
            case EXPLORER_TUNIC:   return gridExplorer(female, frame);
            case CHAINMAIL:        return gridChainmail(female, frame);
            case ROGUE_CLOAK:      return gridRogue(female, frame);
            case ARCANE_ROBE:      return gridArcane(female, frame);
            case PLATE_ARMOR:      return gridPlate(female, frame);
            case ROYAL_GOLDEN:     return gridRoyal(female, frame);
            case VOID_ARMOR:       return gridVoid(female, frame);
            case OBSIDIAN_PLATE:   return gridObsidian(female, frame);
            case ABYSSAL_SENTINEL: return gridAbyssal(female, frame);
            case CRIMSON_HUNTER:   return gridCrimsonHunter(female, frame);
            case SOUL_REAPER:      return gridSoulReaper(female, frame);
            case DEMON_SLAYER:     return gridDemonSlayer(female, frame);
            case TYRANT_CROWN:     return gridTyrantCrown(female, frame);
            default:               return gridExplorer(female, frame);
        }
    }

    // 0. Túnica de Explorador (Gratis)
    private String[] gridExplorer(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                ".....KKKKKK.....",
                "....KCCCCCCK....",
                "...KCCcCCCCCK...",
                "...KCcSSSSSSK...",
                "...KCSSESESWK...",
                "....KSSSSSsK....",
                "...KKAAAAAAKK...",
                "..KaKPPPPPPK....",
                ".KaaKPHPPpPK....",
                ".Ka.KGGGGGPK....",
                "....KPPppPPK....",
                "....Kpp..ppK....",
                "....KKK..KKK....",
                "...KBBK..KBBK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                ".....KKKKKK.....",
                "....KCCCCCCK....",
                "...KCCcCCCCCK...",
                "...KCcSSSSSSK...",
                "...KCSSESESWK...",
                "....KSSSSSsK....",
                "..KKKAAAAAAKK...",
                ".KaaKPPPPPPK....",
                "..KaKPHPPpPK....",
                "....KGGGGGPK....",
                "....KPPppPPK....",
                ".....KKppKK.....",
                "....KBBKKBBK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            ".....KKKKKK.....",
            "....KCCCCCCK....",
            "...KCCCCCCCCK...",
            "..KCCcSSSSSSK...",
            "..KCCSSESESWK...",
            "..KCcKSSSSsK....",
            "..KCKAAAAAAK....",
            ".KaCKHPPPPK.....",
            ".KaaKPPpPPK.....",
            "..K.KGGGGGK.....",
            "...KPPPPPpPK....",
            "...KppKKKppK....",
            "....KKK.KKK.....",
            "...KBBK.KBBK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            ".....KKKKKK.....",
            "....KCCCCCCK....",
            "...KCCCCCCCCK...",
            "..KCCcSSSSSSK...",
            "..KCCSSESESWK...",
            "..KCcKSSSSsK....",
            ".KKCKAAAAAAK....",
            ".KaaKHPPPPK.....",
            "..KaKPPpPPK.....",
            "....KGGGGGK.....",
            "...KPPPPPpPK....",
            "....KKpppKK.....",
            "....KBBKBBK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 1. Cota de Malla (Gratis)
    private String[] gridChainmail(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                ".....KKKKKK.....",
                "....KHHHHPPK....",
                "...KPPPPPPPPK...",
                "...KPSSSSSSPK...",
                "...KPSSESESPK...",
                "....KSSSSSsK....",
                "...KKpPAApPKK...",
                "..KaKPHpHPpPK...",
                ".KaaKpPHpPHpK...",
                ".Ka.KGGpPGGpK...",
                "....KpPppPpPK...",
                "....Kpp..ppK....",
                "....KKK..KKK....",
                "...KppK..KppK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                ".....KKKKKK.....",
                "....KHHHHPPK....",
                "...KPPPPPPPPK...",
                "...KPSSSSSSPK...",
                "...KPSSESESPK...",
                "....KSSSSSsK....",
                "..KKKpPAApPKK...",
                ".KaaKPHpHPpPK...",
                "..KaKpPHpPHpK...",
                "....KGGpPGGpK...",
                "....KpPppPpPK...",
                ".....KKppKK.....",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            ".....KKKKKK.....",
            "....KHHHHPPK....",
            "...KPPPPPPPPK...",
            "..KCPSSSSSSPK...",
            "..KCPSSESESPK...",
            "..KCcKSSSSsK....",
            "..KCKpPAApPK....",
            ".KaCKHPpHPK.....",
            ".KaaKpPHpPK.....",
            "..K.KGGpGGK.....",
            "...KPPpPPpPK....",
            "...KppKKKppK....",
            "....KKK.KKK.....",
            "...KppK.KppK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            ".....KKKKKK.....",
            "....KHHHHPPK....",
            "...KPPPPPPPPK...",
            "..KCPSSSSSSPK...",
            "..KCPSSESESPK...",
            "..KCcKSSSSsK....",
            ".KKCKpPAApPK....",
            ".KaaKHPpHPK.....",
            "..KaKpPHpPK.....",
            "....KGGpGGK.....",
            "...KPPpPPpPK....",
            "....KKpppKK.....",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 2. Capa de Pícaro (Gratis)
    private String[] gridRogue(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "....KKKKKKK.....",
                "...KAAAPPPPK....",
                "..KAApPPPPPPK...",
                "..KApKSSSSSPK...",
                "..KApKSESESPK...",
                "...KAKAAaAAK....",
                "..KaKPPPPPPPK...",
                ".KaaKPPAApPPK...",
                ".KaAKPpPPpPPK...",
                "Kaa.KBBBBBBBK...",
                ".K..KppPPppPK...",
                "....Kpp..ppK....",
                "....KKK..KKK....",
                "...KBBK..KBBK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "....KKKKKKK.....",
                "...KAAAPPPPK....",
                "..KAApPPPPPPK...",
                "..KApKSSSSSPK...",
                "..KApKSESESPK...",
                "...KAKAAaAAK....",
                ".KaaKPPPPPPPK...",
                "KaaAKPPAApPPK...",
                ".Ka.KPpPPpPPK...",
                "....KBBBBBBBK...",
                "....KppPPppPK...",
                ".....KKppKK.....",
                "....KBBKKBBK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "....KKKKKKK.....",
            "...KAAAPPPPK....",
            "..KAApPPPPPPK...",
            "..KCpKSSSSSPK...",
            "..KCpKSESESPK...",
            "..KCcKAAaAAK....",
            "..KaKPPPPPPK....",
            ".KaaKPPAApPK....",
            ".KaAKPpPPpPK....",
            "Kaa.KBBBBBBK....",
            ".K.KPPpPPpPPK...",
            "...KppKKKppK....",
            "....KKK.KKK.....",
            "...KBBK.KBBK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "....KKKKKKK.....",
            "...KAAAPPPPK....",
            "..KAApPPPPPPK...",
            "..KCpKSSSSSPK...",
            "..KCpKSESESPK...",
            "..KCcKAAaAAK....",
            ".KaaKPPPPPPK....",
            "KaaAKPPAApPK....",
            ".Ka.KPpPPpPK....",
            "....KBBBBBBK....",
            "...KPPpPPpPPK...",
            "....KKpppKK.....",
            "....KBBKBBK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 3. Manto Arcano (Gratis)
    private String[] gridArcane(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "......KKKK......",
                ".....KPPPK......",
                "....KPPPPPK.....",
                "..KKKGGGGKKK....",
                ".KPPPPPPPPPPK...",
                "...KCSSESESK....",
                "....KSSSSsK.....",
                "...KKAAAAAAKK...",
                "..KaKPPGGPPPK...",
                ".KaaKPPGGPPPK...",
                ".Ka.KPPpPpPPK...",
                "....KPPGGPPPK...",
                "....KppAAppPK...",
                "...KKppKKppKK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "......KKKK......",
                ".....KPPPK......",
                "....KPPPPPK.....",
                "..KKKGGGGKKK....",
                ".KPPPPPPPPPPK...",
                "...KCSSESESK....",
                "....KSSSSsK.....",
                "..KKKAAAAAAKK...",
                ".KaaKPPGGPPPK...",
                "..KaKPPGGPPPK...",
                "....KPPpPpPPK...",
                "....KPPGGPPPK...",
                "....KppAAppPK...",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "......KKKK......",
            ".....KPPPK......",
            "....KPPPPPK.....",
            "..KKKGGGGKKK....",
            ".KPPPPPPPPPPK...",
            "..KCCSSESESK....",
            "..KCcKSSSSsK....",
            "..KCKAAAAAAK....",
            ".KaCKPGGPPK.....",
            ".KaaKPGGPPK.....",
            "..K.KPPpPPPK....",
            "...KPPGGPPPK....",
            "...KppAAAppK....",
            "...KKppKppKK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "......KKKK......",
            ".....KPPPK......",
            "....KPPPPPK.....",
            "..KKKGGGGKKK....",
            ".KPPPPPPPPPPK...",
            "..KCCSSESESK....",
            "..KCcKSSSSsK....",
            ".KKCKAAAAAAK....",
            ".KaaKPGGPPK.....",
            "..KaKPGGPPK.....",
            "....KPPpPPPK....",
            "...KPPGGPPPK....",
            "...KppAAAppK....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 4. Armadura de Placas (Tienda 2000G)
    private String[] gridPlate(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "....KKKKKK......",
                "...KAAAAAAK.....",
                "....KKHHPPKK....",
                "...KHHPPPPPPK...",
                "...KPPKWWKPPK...",
                "....KppPPppK....",
                "..KKHHPPPPPPKK..",
                ".KaKHHPPPPpPPK..",
                "KaaKPPPHPPpPPK..",
                "Ka.KGGGGGGGGPK..",
                "...KppPPPPppPK..",
                "....Kpp..ppK....",
                "....KPK..KPK....",
                "...KppK..KppK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                ".....KKKKKK.....",
                "....KAAAAAAK....",
                "....KKHHPPKK....",
                "...KHHPPPPPPK...",
                "...KPPKWWKPPK...",
                "....KppPPppK....",
                ".KKKHHPPPPPPKK..",
                "KaaKHHPPPPpPPK..",
                ".KaKPPPHPPpPPK..",
                "...KGGGGGGGGPK..",
                "...KppPPPPppPK..",
                ".....KKppKK.....",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "....KKKKKK......",
            "...KAAAAAAK.....",
            "..KKCKHHPPKK....",
            "..KCKHPPPPPPK...",
            "..KCKPKWWKPPK...",
            "..KCcKppPPppK...",
            "..KKHHPPPPPK....",
            ".KaKHHPPpPPK....",
            "KaaKPPPHpPPK....",
            ".K.KGGGGGGGK....",
            "...KPPpPPpPPK...",
            "...KppKKKppK....",
            "....KPK.KPK.....",
            "...KppK.KppK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            ".....KKKKKK.....",
            "....KAAAAAAK....",
            "..KKCKHHPPKK....",
            "..KCKHPPPPPPK...",
            "..KCKPKWWKPPK...",
            "..KCcKppPPppK...",
            ".KKKHHPPPPPK....",
            "KaaKHHPPpPPK....",
            ".KaKPPPHpPPK....",
            "...KGGGGGGGK....",
            "...KPPpPPpPPK...",
            "....KKpppKK.....",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 5. Coraza Real Dorada (Tienda 4500G)
    private String[] gridRoyal(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "...KK.KKK.KK....",
                "...KGKGGGKGGK...",
                "...KGGGGGGGGK...",
                "...KGPSSSSPGK...",
                "...KGPSSESESK...",
                "....KSSSSsGK....",
                "..KKGGAAAAGGKK..",
                ".KaKGGHPPPPGGK..",
                "KaaKPPGGGGPPPK..",
                "KaaKGGPPPPGGPK..",
                ".KaKppGGGGppPK..",
                "....Kpp..ppK....",
                "....KGK..KGK....",
                "...KggK..KggK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "...KK.KKK.KK....",
                "...KGKGGGKGGK...",
                "...KGGGGGGGGK...",
                "...KGPSSSSPGK...",
                "...KGPSSESESK...",
                "....KSSSSsGK....",
                ".KKKGGAAAAGGKK..",
                "KaaKGGHPPPPGGK..",
                ".KaKPPGGGGPPPK..",
                "...KGGPPPPGGPK..",
                "...KppGGGGppPK..",
                ".....KKggKK.....",
                "....KggKKggK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "...KK.KKK.KK....",
            "...KGKGGGKGGK...",
            "...KGGGGGGGGK...",
            "..KCGPSSSSPGK...",
            "..KCGPSSESESK...",
            "..KCcKSSSSsK....",
            "..KKGGAAAAGGK...",
            ".KaKGGHPPPGK....",
            "KaaKPPGGGGPK....",
            "KaaKGGPPPPGK....",
            ".K.KPPGGGGPPK...",
            "...KppKKKppK....",
            "....KGK.KGK.....",
            "...KggK.KggK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "...KK.KKK.KK....",
            "...KGKGGGKGGK...",
            "...KGGGGGGGGK...",
            "..KCGPSSSSPGK...",
            "..KCGPSSESESK...",
            "..KCcKSSSSsK....",
            ".KKKGGAAAAGGK...",
            "KaaKGGHPPPGK....",
            ".KaKPPGGGGPK....",
            "...KGGPPPPGK....",
            "...KPPGGGGPPK...",
            "....KKgggKK.....",
            "....KggKggK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 6. Armadura del Vacío (Tienda 8000G)
    private String[] gridVoid(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "...KK....KK.....",
                "...KAKKKKAK.....",
                "...KPPPPPPK.....",
                "..KPPKKKKPPK....",
                "..KPKKEEEKKK....",
                "...KppPPppK.....",
                "..KKAApPPAAKK...",
                ".KaKPpPEEPpPK...",
                "KaaKPpPEEPpPK...",
                "KaAKAApPPAApK...",
                ".KaKppPPPPppK...",
                "....Kpp..ppK....",
                "....KAK..KAK....",
                "...KppK..KppK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "...KK....KK.....",
                "...KAKKKKAK.....",
                "...KPPPPPPK.....",
                "..KPPKKKKPPK....",
                "..KPKKEEEKKK....",
                "...KppPPppK.....",
                ".KKKAApPPAAKK...",
                "KaaKPpPEEPpPK...",
                ".KaKPpPEEPpPK...",
                "...KAApPPAApK...",
                "...KppPPPPppK...",
                ".....KKAAKK.....",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "...KK....KK.....",
            "...KAKKKKAK.....",
            "..KKCPPPPPPK....",
            "..KCPKKKKPPK....",
            "..KCKKEEEKKK....",
            "..KCcKppPppK....",
            "..KKAApPPAAK....",
            ".KaKPpPEEpPK....",
            "KaaKPpPEEpPK....",
            ".KaKAApPPAAK....",
            "...KPPpEEpPPK...",
            "...KppKKKppK....",
            "....KAK.KAK.....",
            "...KppK.KppK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "...KK....KK.....",
            "...KAKKKKAK.....",
            "..KKCPPPPPPK....",
            "..KCPKKKKPPK....",
            "..KCKKEEEKKK....",
            "..KCcKppPppK....",
            ".KKKAApPPAAK....",
            "KaaKPpPEEpPK....",
            ".KaKPpPEEpPK....",
            "...KAApPPAAK....",
            "...KPPpEEpPPK...",
            "....KKAAAKK.....",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 7. Placas de Obsidiana (Piso 10)
    private String[] gridObsidian(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "....KK..KK......",
                "...KPKKKKPK.....",
                "..KppPPPPppK....",
                "..KppKEKEppK....",
                "..KppPPPPppK....",
                "...KppEEppK.....",
                ".KKppPPPPppKK...",
                "KaaKPPAApPPPK...",
                ".KaKppEEppPPK...",
                ".KaKPPAApPPPK...",
                "...KppPPPPppK...",
                "....Kpp..ppK....",
                "....KPK..KPK....",
                "...KppK..KppK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "....KK..KK......",
                "...KPKKKKPK.....",
                "..KppPPPPppK....",
                "..KppKEKEppK....",
                "..KppPPPPppK....",
                "...KppEEppK.....",
                "KKKppPPPPppKK...",
                ".KaKPPAApPPPK...",
                "..KKppEEppPPK...",
                "...KPPAApPPPK...",
                "...KppPPPPppK...",
                ".....KKppKK.....",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "....KK..KK......",
            "...KPKKKKPK.....",
            "..KCppPPPppK....",
            "..KCppKEKEpK....",
            "..KCppPPPppK....",
            "..KCcKppEppK....",
            ".KKppPPPPppK....",
            "KaaKPPAApPPK....",
            ".KaKppEEppPK....",
            "..KKPPAApPPK....",
            "...KppPPPPppK...",
            "...KppKKKppK....",
            "....KPK.KPK.....",
            "...KppK.KppK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "....KK..KK......",
            "...KPKKKKPK.....",
            "..KCppPPPppK....",
            "..KCppKEKEpK....",
            "..KCppPPPppK....",
            "..KCcKppEppK....",
            "KKKppPPPPppK....",
            ".KaKPPAApPPK....",
            "..KKppEEppPK....",
            "...KPPAApPPK....",
            "...KppPPPPppK...",
            "....KKpppKK.....",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 8. Centinela Abisal (Piso 20)
    private String[] gridAbyssal(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "..KK......KK....",
                ".KAAKKKKKKAAK...",
                "..KAHHPPPPAAK...",
                "...KPPKEKEPPK...",
                "...KPPKEKEPPK...",
                "....KppEEppK....",
                "..KKHHAAAAHHKK..",
                ".KaKHHPEEPPHPK..",
                "KaaKPPPEEPPPPK..",
                "KaAKAApPPpAApK..",
                ".KaKppPPPPppPK..",
                "....Kpp..ppK....",
                "....KAK..KAK....",
                "...KppK..KppK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "..KK......KK....",
                ".KAAKKKKKKAAK...",
                "..KAHHPPPPAAK...",
                "...KPPKEKEPPK...",
                "...KPPKEKEPPK...",
                "....KppEEppK....",
                ".KKKHHAAAAHHKK..",
                "KaaKHHPEEPPHPK..",
                ".KaKPPPEEPPPPK..",
                "...KAApPPpAApK..",
                "...KppPPPPppPK..",
                ".....KKAAKK.....",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "..KK......KK....",
            ".KAAKKKKKKAAK...",
            "..KCHHPPPPAAK...",
            "..KCPPKEKEPPK...",
            "..KCPPKEKEPPK...",
            "..KCcKppEppK....",
            "..KKHHAAAAHHK...",
            ".KaKHHPEEPPK....",
            "KaaKPPPEEPPK....",
            ".KaKAApPPpAK....",
            "...KPPpEEpPPK...",
            "...KppKKKppK....",
            "....KAK.KAK.....",
            "...KppK.KppK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "..KK......KK....",
            ".KAAKKKKKKAAK...",
            "..KCHHPPPPAAK...",
            "..KCPPKEKEPPK...",
            "..KCPPKEKEPPK...",
            "..KCcKppEppK....",
            ".KKKHHAAAAHHK...",
            "KaaKHHPEEPPK....",
            ".KaKPPPEEPPK....",
            "...KAApPPpAK....",
            "...KPPpEEpPPK...",
            "....KKAAAKK.....",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 9. Cazador Carmesí (250 bajas)
    private String[] gridCrimsonHunter(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "....KKKKKKK.....",
                "...KCCCCCCCK....",
                "..KCCcPPPPPPK...",
                "..KCPSSSSSSPK...",
                "..KCPSSESESPK...",
                "...KKAAAAAAK....",
                "..KaKAApPPAAK...",
                ".KaaKPPAApPPK...",
                "KaaAKPPpPpPPK...",
                "Ka..KGGAAAGGK...",
                "....KppPPPPpK...",
                "....Kpp..ppK....",
                "....KKK..KKK....",
                "...KBBK..KBBK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "....KKKKKKK.....",
                "...KCCCCCCCK....",
                "..KCCcPPPPPPK...",
                "..KCPSSSSSSPK...",
                "..KCPSSESESPK...",
                "...KKAAAAAAK....",
                ".KaaKAApPPAAK...",
                "KaaAKPPAApPPK...",
                ".Ka.KPPpPpPPK...",
                "....KGGAAAGGK...",
                "....KppPPPPpK...",
                ".....KKppKK.....",
                "....KBBKKBBK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "....KKKKKKK.....",
            "...KCCCCCCCK....",
            "..KCCcPPPPPPK...",
            "..KCCSSSSSSPK...",
            "..KCCSSESESPK...",
            "..KCcKAAAAAK....",
            "..KaKAApPPAAK...",
            ".KaaKPPAApPK....",
            "KaaAKPPpPpPK....",
            ".Ka.KGGAAAGK....",
            "...KPPAAAppPK...",
            "...KppKKKppK....",
            "....KKK.KKK.....",
            "...KBBK.KBBK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "....KKKKKKK.....",
            "...KCCCCCCCK....",
            "..KCCcPPPPPPK...",
            "..KCCSSSSSSPK...",
            "..KCCSSESESPK...",
            "..KCcKAAAAAK....",
            ".KaaKAApPPAAK...",
            "KaaAKPPAApPK....",
            ".Ka.KPPpPpPK....",
            "....KGGAAAGK....",
            "...KPPAAAppPK...",
            "....KKpppKK.....",
            "....KBBKBBK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 10. Segador de Almas (750 bajas)
    private String[] gridSoulReaper(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "....KKKKKKK.....",
                "...KppPPPPpK....",
                "..KppKKKKKppK...",
                "..KpKKEKKEKpK...",
                "..KpKKKKKKKKK...",
                "...KppAAAApK....",
                "..KaKppEEppKK...",
                ".KaaKPPAApPPK...",
                "KaaAKppEEppPK...",
                "Ka..KppPPppPK...",
                "....KppAAppPK...",
                "...KppK..KppK...",
                "...KppK..KppK...",
                "...KKK....KKK...",
                "................",
                "................"
            } : new String[]{
                "................",
                "....KKKKKKK.....",
                "...KppPPPPpK....",
                "..KppKKKKKppK...",
                "..KpKKEKKEKpK...",
                "..KpKKKKKKKKK...",
                "...KppAAAApK....",
                ".KaaKppEEppKK...",
                "KaaAKPPAApPPK...",
                ".Ka.KppEEppPK...",
                "....KppPPppPK...",
                "....KppAAppPK...",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "....KKKKKKK.....",
            "...KppPPPPpK....",
            "..KCpKKKKKppK...",
            "..KCKKEKKEKpK...",
            "..KCKKKKKKKK....",
            "..KCcKAAAApK....",
            "..KaKppEEppK....",
            ".KaaKPPAApPK....",
            "KaaAKppEEpPK....",
            ".Ka.KppPPppPK...",
            "...KppAAAppPK...",
            "...KppK.KppK....",
            "...KppK.KppK....",
            "...KKK...KKK....",
            "................",
            "................"
        } : new String[]{
            "................",
            "....KKKKKKK.....",
            "...KppPPPPpK....",
            "..KCpKKKKKppK...",
            "..KCKKEKKEKpK...",
            "..KCKKKKKKKK....",
            "..KCcKAAAApK....",
            ".KaaKppEEppK....",
            "KaaAKPPAApPK....",
            ".Ka.KppEEpPK....",
            "...KppPPppPK....",
            "...KppAAAppPK...",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................",
            "................"
        };
    }

    // 11. Matademonios (Jefe Piso 15+)
    private String[] gridDemonSlayer(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "..KK......KK....",
                ".KGGK....KGGK...",
                "..KPKKKKKKPK....",
                "..KPPKEKEPPK....",
                "..KPPKEKEPPK....",
                "...KppGGppK.....",
                ".KKGGPPPPGGKK...",
                "KaaKGGAApPGGK...",
                "KaaKPPGGpPPPK...",
                ".KaKGGAApPGGK...",
                "...KppPPPPppK...",
                "....Kpp..ppK....",
                "....KGK..KGK....",
                "...KppK..KppK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "..KK......KK....",
                ".KGGK....KGGK...",
                "..KPKKKKKKPK....",
                "..KPPKEKEPPK....",
                "..KPPKEKEPPK....",
                "...KppGGppK.....",
                "KKKGGPPPPGGKK...",
                "KaaKGGAApPGGK...",
                ".KaKPPGGpPPPK...",
                "...KGGAApPGGK...",
                "...KppPPPPppK...",
                ".....KKggKK.....",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "..KK......KK....",
            ".KGGK....KGGK...",
            "..KCKKKKKKPK....",
            "..KCPKEKEPPK....",
            "..KCPKEKEPPK....",
            "..KCcKppGppK....",
            ".KKGGPPPPGGK....",
            "KaaKGGAApPGK....",
            "KaaKPPGGpPPK....",
            ".KaKGGAApPGK....",
            "...KppPPPPppK...",
            "...KppKKKppK....",
            "....KGK.KGK.....",
            "...KppK.KppK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "..KK......KK....",
            ".KGGK....KGGK...",
            "..KCKKKKKKPK....",
            "..KCPKEKEPPK....",
            "..KCPKEKEPPK....",
            "..KCcKppGppK....",
            "KKKGGPPPPGGK....",
            "KaaKGGAApPGK....",
            ".KaKPPGGpPPK....",
            "...KGGAApPGK....",
            "...KppPPPPppK...",
            "....KKgggKK.....",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    // 12. Corona del Tirano (Jefe Piso 25+)
    private String[] gridTyrantCrown(boolean f, int fr) {
        if (!f) {
            return fr == 0 ? new String[]{
                "..KK.KKKK.KK....",
                "..KGKGGGGKGK....",
                "..KGKAAAAKGK....",
                "..KPPKEKEPPK....",
                "..KPPKEKEPPK....",
                "...KGGppGGK.....",
                ".KKGGAAAAGGKK...",
                "KaaKGGHHPPGGK...",
                "KaaKPPGGGGPPK...",
                "KaAKGGAAAAGGK...",
                ".KaKppGGGGppK...",
                "....Kgg..ggK....",
                "....KGK..KGK....",
                "...KppK..KppK...",
                "...KKKK..KKKK...",
                "................"
            } : new String[]{
                "................",
                "..KK.KKKK.KK....",
                "..KGKGGGGKGK....",
                "..KGKAAAAKGK....",
                "..KPPKEKEPPK....",
                "..KPPKEKEPPK....",
                "...KGGppGGK.....",
                "KKKGGAAAAGGKK...",
                "KaaKGGHHPPGGK...",
                ".KaKPPGGGGPPK...",
                "...KGGAAAAGGK...",
                "...KppGGGGppK...",
                ".....KKGGKK.....",
                "....KppKKppK....",
                "....KKKKKKKK....",
                "................"
            };
        }
        return fr == 0 ? new String[]{
            "..KK.KKKK.KK....",
            "..KGKGGGGKGK....",
            "..KCKAAAAKGK....",
            "..KCPKEKEPPK....",
            "..KCPKEKEPPK....",
            "..KCcKGGpGGK....",
            ".KKGGAAAAGGK....",
            "KaaKGGHHPPGK....",
            "KaaKPPGGGGPK....",
            "KaAKGGAAAAGK....",
            ".K.KPPGGGGPPK...",
            "...KggKKKggK....",
            "....KGK.KGK.....",
            "...KppK.KppK....",
            "...KKKK.KKKK....",
            "................"
        } : new String[]{
            "................",
            "..KK.KKKK.KK....",
            "..KGKGGGGKGK....",
            "..KCKAAAAKGK....",
            "..KCPKEKEPPK....",
            "..KCPKEKEPPK....",
            "..KCcKGGpGGK....",
            "KKKGGAAAAGGK....",
            "KaaKGGHHPPGK....",
            ".KaKPPGGGGPK....",
            "...KGGAAAAGK....",
            "...KPPGGGGPPK...",
            "....KKGGGKK.....",
            "....KppKppK.....",
            "....KKKKKKK.....",
            "................"
        };
    }

    private static int wrapIndex(int idx, int len) {
        if (len <= 0) return 0;
        int m = idx % len;
        return m < 0 ? m + len : m;
    }

    private static Color scaleColor(Color c, double factor) {
        int r = Math.max(0, Math.min(255, (int) Math.round(c.getRed() * factor)));
        int g = Math.max(0, Math.min(255, (int) Math.round(c.getGreen() * factor)));
        int b = Math.max(0, Math.min(255, (int) Math.round(c.getBlue() * factor)));
        return new Color(r, g, b);
    }
}
