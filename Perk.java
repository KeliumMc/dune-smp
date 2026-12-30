package com.dunesmp.plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** All perks. Every perk has the same chance. */
public enum Perk {
    MINER("Miner", 0xFFAA00, "15% chance of double ore drops", "Haste I underground"),
    FROST("Frost", 0x55FFFF, "Speed I in snowy biomes", "Half freezing damage"),
    LUCKY("Lucky", 0x55FF55, "10% chance of extra mob loot", "5% chance of extra fishing loot"),
    VITALITY("Vitality", 0xFF77B7, "2 extra hearts", "Faster healing out of combat"),
    PHANTOM("Phantom", 0xAA55FF, "Speed I", "Press F to dash (60s cooldown)"),
    BERSERKER("Berserker", 0xFF5555, "Strength I for 5s after a kill", "10s cooldown");

    public final String title;
    public final TextColor color;
    public final List<String> description;

    Perk(String title, int rgb, String... description) {
        this.title = title;
        this.color = TextColor.color(rgb);
        this.description = List.of(description);
    }

    public Component displayName() {
        return Component.text(title, color)
                .decoration(TextDecoration.BOLD, true)
                .decoration(TextDecoration.ITALIC, false);
    }

    /** Random perk with equal chances, never returning {@code exclude} (may be null). */
    public static Perk random(Perk exclude) {
        List<Perk> choices = Arrays.stream(values()).filter(p -> p != exclude).toList();
        return choices.get(ThreadLocalRandom.current().nextInt(choices.size()));
    }
}
