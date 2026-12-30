package com.dunesmp.plugin;

import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class DuneSMP extends JavaPlugin implements Listener {
    private NamespacedKey perkKey;
    private NamespacedKey heartsKey;
    private Roulette roulette;

    @Override
    public void onEnable() {
        perkKey = new NamespacedKey(this, "perk");
        heartsKey = new NamespacedKey(this, "vitality_hearts");

        roulette = new Roulette(this);
        WardenShard shard = new WardenShard(this);
        Abilities abilities = new Abilities(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(this, this);
        pm.registerEvents(roulette, this);
        pm.registerEvents(shard, this);
        pm.registerEvents(abilities, this);
        pm.registerEvents(new MinerOres(this), this);

        shard.registerRecipe();
        abilities.startTasks();

        DuneCommand command = new DuneCommand(this);
        getCommand("dune").setExecutor(command);
        getCommand("dune").setTabCompleter(command);
    }

    public Roulette roulette() {
        return roulette;
    }

    /** The player's perk, or null if they have none yet. */
    public Perk getPerk(Player player) {
        String name = player.getPersistentDataContainer().get(perkKey, PersistentDataType.STRING);
        if (name == null) return null;
        try {
            return Perk.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void setPerk(Player player, Perk perk) {
        player.getPersistentDataContainer().set(perkKey, PersistentDataType.STRING, perk.name());
        updateHearts(player);
    }

    private void updateHearts(Player player) {
        AttributeInstance health = player.getAttribute(Attribute.MAX_HEALTH);
        if (health == null) return;
        for (AttributeModifier modifier : health.getModifiers().stream()
                .filter(m -> m.getKey().equals(heartsKey)).toList()) {
            health.removeModifier(modifier);
        }
        if (getPerk(player) == Perk.VITALITY) {
            health.addModifier(new AttributeModifier(heartsKey, 4.0,
                    AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY));
        }
        if (player.getHealth() > health.getValue()) player.setHealth(health.getValue());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (getPerk(player) != null) return;
        // Short delay so the player has finished loading before the menu opens.
        getServer().getScheduler().runTaskLater(this, () -> {
            if (player.isOnline() && getPerk(player) == null) roulette.spin(player, Perk.random(null));
        }, 40L);
    }
}
