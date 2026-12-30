package com.dunesmp.plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Crafter;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public final class WardenShard implements Listener {
    private final DuneSMP plugin;
    private final NamespacedKey itemKey;
    private final NamespacedKey recipeKey;

    WardenShard(DuneSMP plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "warden_shard");
        this.recipeKey = new NamespacedKey(plugin, "warden_shard_recipe");
    }

    private ItemStack create() {
        ItemStack stack = new ItemStack(Material.ECHO_SHARD);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("Warden Shard", NamedTextColor.DARK_AQUA, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text("Right-click to reroll your perk", NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false)));
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.BOOLEAN, true);
        stack.setItemMeta(meta);
        return stack;
    }

    private boolean isShard(ItemStack stack) {
        return stack != null && stack.hasItemMeta()
                && stack.getItemMeta().getPersistentDataContainer().has(itemKey);
    }

    void registerRecipe() {
        ShapedRecipe recipe = new ShapedRecipe(recipeKey, create());
        recipe.shape("HNH", "NAN", "HNH");
        recipe.setIngredient('H', new RecipeChoice.MaterialChoice(Material.PLAYER_HEAD));
        recipe.setIngredient('N', Material.NETHERITE_INGOT);
        recipe.setIngredient('A', Material.AMETHYST_SHARD);
        plugin.getServer().addRecipe(recipe);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipe(recipeKey);
    }

    // Not ignoreCancelled: right-clicking air counts as "cancelled" by default.
    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack stack = event.getItem();
        if (!isShard(stack) || event.useItemInHand() == Event.Result.DENY) return;

        Player player = event.getPlayer();
        // Opening a chest, door etc. while holding a shard must not use it up.
        if (action == Action.RIGHT_CLICK_BLOCK && !player.isSneaking()
                && event.getClickedBlock().getType().isInteractable()) return;

        event.setCancelled(true);
        if (plugin.roulette().isSpinning(player)) return;

        stack.setAmount(stack.getAmount() - 1);
        plugin.roulette().spin(player, Perk.random(plugin.getPerk(player)));
    }

    // Stops a Warden Shard being wasted as a normal echo shard (recovery compass).
    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack stack : event.getInventory().getMatrix()) {
            if (isShard(stack)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler
    public void onCrafter(CrafterCraftEvent event) {
        if (!(event.getBlock().getState() instanceof Crafter crafter)) return;
        for (ItemStack stack : crafter.getInventory().getContents()) {
            if (isShard(stack)) {
                event.setCancelled(true);
                return;
            }
        }
    }
}
