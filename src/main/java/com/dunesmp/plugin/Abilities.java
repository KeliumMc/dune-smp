package com.dunesmp.plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootContext;
import org.bukkit.loot.LootTable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class Abilities implements Listener {
    private static final long DASH_COOLDOWN = 60_000;
    private static final long BERSERK_COOLDOWN = 10_000;
    private static final long COMBAT_TIME = 10_000;
    private static final int EFFECT_TICKS = 220;

    private static final Set<String> SNOWY = Set.of(
            "snowy_plains", "ice_spikes", "snowy_taiga", "snowy_beach", "snowy_slopes",
            "frozen_peaks", "jagged_peaks", "grove", "frozen_river", "frozen_ocean", "deep_frozen_ocean");

    private final DuneSMP plugin;
    private final NamespacedKey dashKey;
    private final Map<UUID, Long> lastCombat = new HashMap<>();
    private final Map<UUID, Long> berserkReady = new HashMap<>();
    private final Map<UUID, Location> lastSpot = new HashMap<>();

    Abilities(DuneSMP plugin) {
        this.plugin = plugin;
        this.dashKey = new NamespacedKey(plugin, "dash_ready_at");
    }

    void startTasks() {
        // Every second: effects and the text above the hotbar.
        repeat(20, () -> plugin.getServer().getOnlinePlayers().forEach(this::everySecond));
        // Every 3 seconds: Vitality out-of-combat healing (half a heart).
        repeat(60, () -> plugin.getServer().getOnlinePlayers().forEach(this::heal));
        // 4 times a second: Frost snow trail.
        repeat(5, () -> plugin.getServer().getOnlinePlayers().forEach(this::snowTrail));
    }

    private void repeat(long ticks, Runnable task) {
        plugin.getServer().getScheduler().runTaskTimer(plugin, task, ticks, ticks);
    }

    private void everySecond(Player player) {
        Perk perk = plugin.getPerk(player);
        if (perk == null || plugin.roulette().isSpinning(player)) return;

        String biome = player.getLocation().getBlock().getBiome().getKey().getKey();
        boolean speed = perk == Perk.PHANTOM || (perk == Perk.FROST && SNOWY.contains(biome));
        boolean haste = perk == Perk.MINER && isUnderground(player);
        effect(player, PotionEffectType.SPEED, speed);
        effect(player, PotionEffectType.HASTE, haste);

        if (perk == Perk.PHANTOM) {
            long left = dashReadyAt(player) - System.currentTimeMillis();
            String text = left <= 0 ? "Press F to Dash" : "Dash ready in " + ((left + 999) / 1000) + "s";
            player.sendActionBar(Component.text(text, perk.color).decoration(TextDecoration.BOLD, true));
        }
    }

    // Our effects are "ambient with no particles", so potions and beacons are never removed.
    private void effect(Player player, PotionEffectType type, boolean wanted) {
        if (wanted) {
            player.addPotionEffect(new PotionEffect(type, EFFECT_TICKS, 0, true, false, true));
            return;
        }
        PotionEffect current = player.getPotionEffect(type);
        if (current != null && current.isAmbient() && !current.hasParticles()
                && current.getAmplifier() == 0 && current.getDuration() <= EFFECT_TICKS) {
            player.removePotionEffect(type);
        }
    }

    private boolean isUnderground(Player player) {
        return player.getWorld().getEnvironment() == World.Environment.NORMAL
                && player.getLocation().getY() < 60
                && player.getEyeLocation().getBlock().getLightFromSky() == 0;
    }

    // ---- Phantom ----

    private long dashReadyAt(Player player) {
        return player.getPersistentDataContainer().getOrDefault(dashKey, PersistentDataType.LONG, 0L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (plugin.getPerk(player) != Perk.PHANTOM) return;
        event.setCancelled(true);

        long now = System.currentTimeMillis();
        if (now < dashReadyAt(player) || plugin.roulette().isSpinning(player)
                || player.getGameMode() == GameMode.SPECTATOR
                || player.isGliding() || player.isInsideVehicle()) return;

        player.getPersistentDataContainer().set(dashKey, PersistentDataType.LONG, now + DASH_COOLDOWN);
        Vector push = player.getLocation().getDirection().multiply(1.5);
        push.setY(Math.max(-0.4, Math.min(0.6, push.getY() + 0.2)));
        player.setVelocity(push);
        player.playSound(player, Sound.ENTITY_PHANTOM_FLAP, 1f, 1.2f);

        Particle.DustOptions purple = new Particle.DustOptions(Color.fromRGB(0xAA55FF), 1.4f);
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || ticks++ >= 12) {
                    cancel();
                    return;
                }
                player.getWorld().spawnParticle(Particle.DUST,
                        player.getLocation().add(0, 1, 0), 10, 0.25, 0.4, 0.25, 0, purple);
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    // ---- Vitality ----

    private void heal(Player player) {
        if (plugin.getPerk(player) != Perk.VITALITY || player.isDead()) return;
        if (System.currentTimeMillis() - lastCombat.getOrDefault(player.getUniqueId(), 0L) < COMBAT_TIME) return;
        var max = player.getAttribute(Attribute.MAX_HEALTH);
        if (max == null || player.getHealth() >= max.getValue()) return;
        player.setHealth(Math.min(max.getValue(), player.getHealth() + 1));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFight(EntityDamageByEntityEvent event) {
        Entity attacker = event.getDamager();
        if (attacker instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            attacker = shooter;
        }
        long now = System.currentTimeMillis();
        if (event.getEntity() instanceof Player victim) lastCombat.put(victim.getUniqueId(), now);
        if (attacker instanceof Player player && event.getEntity() instanceof LivingEntity) {
            lastCombat.put(player.getUniqueId(), now);
        }
    }

    // ---- Berserker and Lucky ----

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        LivingEntity dead = event.getEntity();
        Player killer = dead.getKiller();
        if (killer == null || killer.equals(dead) || dead instanceof ArmorStand) return;
        Perk perk = plugin.getPerk(killer);

        if (perk == Perk.BERSERKER) {
            long now = System.currentTimeMillis();
            if (now < berserkReady.getOrDefault(killer.getUniqueId(), 0L)) return;
            berserkReady.put(killer.getUniqueId(), now + BERSERK_COOLDOWN);
            killer.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 100, 0));
            burst(killer.getLocation(), 0xFF5555);
        } else if (perk == Perk.LUCKY && dead instanceof Mob mob && chance(0.10)) {
            // Rolls fresh loot instead of copying drops, so held items can't be duplicated.
            LootTable table = mob.getLootTable();
            if (table == null) return;
            LootContext context = new LootContext.Builder(mob.getLocation())
                    .lootedEntity(mob).killer(killer).build();
            var loot = table.populateLoot(ThreadLocalRandom.current(), context);
            if (loot.isEmpty()) return;
            event.getDrops().addAll(loot);
            burst(mob.getLocation(), 0x55FF55);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) return;
        Player player = event.getPlayer();
        if (plugin.getPerk(player) != Perk.LUCKY || !(event.getCaught() instanceof Item item) || !chance(0.05)) return;
        ItemStack extra = item.getItemStack().clone();
        player.getInventory().addItem(extra).values()
                .forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
        burst(player.getLocation(), 0x55FF55);
    }

    // ---- Frost ----

    @EventHandler(ignoreCancelled = true)
    public void onFreeze(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FREEZE
                && event.getEntity() instanceof Player player
                && plugin.getPerk(player) == Perk.FROST) {
            event.setDamage(event.getDamage() * 0.5);
        }
    }

    private void snowTrail(Player player) {
        if (plugin.getPerk(player) != Perk.FROST || player.getGameMode() == GameMode.SPECTATOR
                || player.isInvisible()) return;
        Location now = player.getLocation();
        Location before = lastSpot.put(player.getUniqueId(), now);
        if (before == null || before.getWorld() != now.getWorld() || before.distanceSquared(now) < 0.04) return;
        player.getWorld().spawnParticle(Particle.SNOWFLAKE, now.clone().add(0, 0.15, 0), 4, 0.2, 0.05, 0.2, 0.01);
    }

    // ---- Helpers ----

    static boolean chance(double probability) {
        return ThreadLocalRandom.current().nextDouble() < probability;
    }

    static void burst(Location location, int rgb) {
        location.getWorld().spawnParticle(Particle.DUST, location.clone().add(0, 1, 0), 30,
                0.4, 0.6, 0.4, 0, new Particle.DustOptions(Color.fromRGB(rgb), 1.3f));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastSpot.remove(event.getPlayer().getUniqueId());
    }
}
