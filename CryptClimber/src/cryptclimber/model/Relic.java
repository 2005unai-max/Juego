package cryptclimber.model;

import cryptclimber.config.GameConfig.Rarity;
import java.awt.Color;

public class Relic {
    public final String name;
    public final String desc;
    public final Color color;
    public final Rarity rarity;
    public final boolean isWeaponCard;
    public final Runnable apply;

    public Relic(String name, String desc, Color color, Rarity rarity, boolean isWeaponCard, Runnable apply) {
        this.name = name;
        this.desc = desc;
        this.color = color;
        this.rarity = rarity;
        this.isWeaponCard = isWeaponCard;
        this.apply = apply;
    }

    public static class Badge {
        public final String name;
        public final Color color;
        public final Rarity rarity;

        public Badge(String name, Color color, Rarity rarity) {
            this.name = name;
            this.color = color;
            this.rarity = rarity;
        }
    }
}