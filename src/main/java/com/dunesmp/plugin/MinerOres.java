package com.dunesmp.plugin;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Miner double drops. Player-placed ores are remembered in the chunk, even after restarts. */
public final class MinerOres implements Listener {
    private final DuneSMP plugin;

    MinerOres(DuneSMP plugin) {
        this.plugin = plugin;
    }

    private static boolean isOre(Material type) {
        return type.name().endsWith("_ORE") || type == Material.ANCIENT_DEBRIS;
    }

    private NamespacedKey key(Block block) {
        return new NamespacedKey(plugin, "placed_" + block.getX() + "_" + block.getY() + "_" + block.getZ());
    }

    private boolean isPlaced(Block block) {
        return isOre(block.getType()) && block.getChunk().getPersistentDataContainer().has(key(block));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        if (isOre(block.getType())) {
            block.getChunk().getPersistentDataContainer().set(key(block), PersistentDataType.BOOLEAN, true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!isOre(block.getType())) return;
        if (isPlaced(block)) {
            block.getChunk().getPersistentDataContainer().remove(key(block));
            return;
        }
        Player player = event.getPlayer();
        if (plugin.getPerk(player) != Perk.MINER || player.getGameMode() != GameMode.SURVIVAL
                || !event.isDropItems() || !Abilities.chance(0.15)) return;

        ItemStack tool = player.getInventory().getItemInMainHand();
        var drops = block.getDrops(tool, player);
        if (drops.isEmpty()) return;
        var middle = block.getLocation().add(0.5, 0.5, 0.5);
        drops.forEach(drop -> block.getWorld().dropItemNaturally(middle, drop));
        block.getWorld().spawnParticle(Particle.WAX_ON, middle, 20, 0.5, 0.5, 0.5, 1);
    }

    // Pistons can't move a placed ore, otherwise it would look natural again.
    @EventHandler(ignoreCancelled = true)
    public void onExtend(BlockPistonExtendEvent event) {
        if (anyPlaced(event.getBlocks())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onRetract(BlockPistonRetractEvent event) {
        if (anyPlaced(event.getBlocks())) event.setCancelled(true);
    }

    private boolean anyPlaced(List<Block> blocks) {
        return blocks.stream().anyMatch(this::isPlaced);
    }
}
