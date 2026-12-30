package com.dunesmp.plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Perk roulette shown as big text in the middle of the screen. */
public final class Roulette implements Listener {
    private static final int STEPS = 32;

    private final DuneSMP plugin;
    private final Set<UUID> spinning = new HashSet<>();

    Roulette(DuneSMP plugin) {
        this.plugin = plugin;
    }

    public boolean isSpinning(Player player) {
        return spinning.contains(player.getUniqueId());
    }

    /** Saves the result straight away (so leaving can't lose it), then plays the animation. */
    public void spin(Player player, Perk result) {
        if (!spinning.add(player.getUniqueId())) return;
        plugin.setPerk(player, result);
        player.closeInventory();

        new BukkitRunnable() {
            final Perk[] perks = Perk.values();
            int step = 0;
            int wait = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    finish();
                    return;
                }
                if (wait-- > 0) return;

                if (step < STEPS) {
                    // Cycles through the perks in order.
                    Perk shown = perks[step % perks.length];
                    show(shown, Component.text("Rolling...", NamedTextColor.GRAY), 2000);
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.4f, 1.4f);
                    // Slows down towards the end.
                    wait = step < 18 ? 1 : (step - 16) / 2;
                    step++;
                    return;
                }

                show(result, Component.text("Your new perk!", result.color), 3000);
                player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                player.sendMessage(Component.text("Your perk is ", NamedTextColor.GRAY)
                        .append(result.displayName()));
                for (String line : result.description) {
                    player.sendMessage(Component.text(" - " + line, result.color));
                }
                finish();
            }

            private void show(Perk perk, Component subtitle, long stayMillis) {
                player.showTitle(Title.title(perk.displayName(), subtitle,
                        Title.Times.times(Duration.ZERO, Duration.ofMillis(stayMillis), Duration.ofMillis(500))));
            }

            private void finish() {
                spinning.remove(player.getUniqueId());
                cancel();
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        spinning.remove(event.getPlayer().getUniqueId());
    }
}
