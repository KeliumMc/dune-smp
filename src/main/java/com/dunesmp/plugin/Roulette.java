package com.dunesmp.plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class Roulette implements Listener {
    private static final int STEPS = 32;

    private final DuneSMP plugin;
    private final Set<UUID> spinning = new HashSet<>();

    Roulette(DuneSMP plugin) {
        this.plugin = plugin;
    }

    private static final class Menu implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    public boolean isSpinning(Player player) {
        return spinning.contains(player.getUniqueId());
    }

    /** Saves the result straight away (so leaving can't lose it), then plays the animation. */
    public void spin(Player player, Perk result) {
        if (!spinning.add(player.getUniqueId())) return;
        plugin.setPerk(player, result);

        Menu menu = new Menu();
        Inventory inv = Bukkit.createInventory(menu, 27,
                Component.text("Mystic Perks", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        menu.inventory = inv;

        ItemStack filler = item(Material.BLACK_STAINED_GLASS_PANE, Component.empty(), List.of());
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, filler);
        ItemStack pointer = item(Material.YELLOW_STAINED_GLASS_PANE, Component.empty(), List.of());
        inv.setItem(4, pointer);
        inv.setItem(22, pointer);

        // The reel: 9 visible slots, slot 4 (the middle) lands on the result.
        List<Perk> reel = new ArrayList<>();
        for (int i = 0; i < STEPS + 9; i++) reel.add(Perk.random(null));
        reel.set(STEPS + 4, result);

        player.openInventory(inv);

        new BukkitRunnable() {
            int step = 0;
            int wait = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    finish();
                    return;
                }
                if (wait-- > 0) return;

                if (step <= STEPS) {
                    for (int i = 0; i < 9; i++) inv.setItem(9 + i, icon(reel.get(step + i)));
                    player.playSound(player, Sound.UI_BUTTON_CLICK, 0.4f, 1.4f);
                    // Slows down towards the end.
                    wait = step < 18 ? 1 : (step - 16) / 2;
                    if (step == STEPS) wait = 10;
                    step++;
                    return;
                }

                player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                player.showTitle(Title.title(result.displayName(),
                        Component.text(result.rarity + " perk", result.color)));
                player.sendMessage(Component.text("Your perk is ", NamedTextColor.GRAY)
                        .append(result.displayName()));
                for (String line : result.description) {
                    player.sendMessage(Component.text(" - " + line, result.color));
                }
                if (player.getOpenInventory().getTopInventory().getHolder() == menu) {
                    player.closeInventory();
                }
                finish();
            }

            private void finish() {
                spinning.remove(player.getUniqueId());
                cancel();
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private ItemStack icon(Perk perk) {
        List<Component> lore = new ArrayList<>();
        lore.add(plain(perk.rarity, perk));
        for (String line : perk.description) lore.add(plain(line, perk));
        return item(perk.icon, perk.displayName(), lore);
    }

    private static Component plain(String text, Perk perk) {
        return Component.text(text, perk.color).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack item(Material material, Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(name);
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);
        return stack;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // The running task notices the player left and cleans up; this covers a fast rejoin.
        spinning.remove(event.getPlayer().getUniqueId());
    }
}
