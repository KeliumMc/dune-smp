package com.dunesmp.plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** All perks. Change colours, rarity and chances here (chances add up to 100). */
public enum Perk {
    MINER("Miner", 0xFFAA00, "Common", 25, Material.IRON_PICKAXE,
            "15% chance of double ore drops", "Haste I underground"),
    FROST("Frost", 0x55FFFF, "Common", 25, Material.SNOWBALL,
            "Speed I in snowy biomes", "Half freezing damage"),
    LUCKY("Lucky", 0x55FF55, "Uncommon", 18, Material.RABBIT_FOOT,
            "10% chance of extra mob loot", "5% chance of extra fishing loot"),
    VITALITY("Vitality", 0xFF77B7, "Uncommon", 15, Material.GOLDEN_APPLE,
            "2 extra hearts", "Faster healing out of combat"),
    PHANTOM("Phantom", 0xAA55FF, "Rare", 10, Material.FEATHER,
            "Speed I", "Press F to dash (60s cooldown)"),
    BERSERKER("Berserker", 0xFF5555, "Legendary", 7, Material.IRON_SWORD,
            "Strength I for 5s after a kill", "10s cooldown");

    public final String title;
    public final TextColor color;
    public final String rarity;
    public final int weight;
    public final Material icon;
    public final List<String> description;

    Perk(String title, int rgb, String rarity, int weight, Material icon, String... description) {
        this.title = title;
        this.color = TextColor.color(rgb);
        this.rarity = rarity;
        this.weight = weight;
        this.icon = icon;
        this.description = List.of(description);
    }

    public Component displayName() {
        return Component.text(title, color)
                .decoration(TextDecoration.BOLD, true)
                .decoration(TextDecoration.ITALIC, false);
    }

    /** Weighted random perk, never returning {@code exclude} (may be null). */
    public static Perk random(Perk exclude) {
        int total = 0;
        for (Perk p : values()) if (p != exclude) total += p.weight;
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (Perk p : values()) {
            if (p == exclude) continue;
            roll -= p.weight;
            if (roll < 0) return p;
        }
        throw new IllegalStateException("No perk to pick");
    }
}
