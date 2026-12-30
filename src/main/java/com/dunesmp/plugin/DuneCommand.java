package com.dunesmp.plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** /dune reroll <player> <perk> */
public final class DuneCommand implements TabExecutor {
    private final DuneSMP plugin;

    DuneCommand(DuneSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 3 || !args[0].equalsIgnoreCase("reroll")) return false;

        Player target = plugin.getServer().getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("That player isn't online.", NamedTextColor.RED));
            return true;
        }
        Perk perk;
        try {
            perk = Perk.valueOf(args[2].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            sender.sendMessage(Component.text("Unknown perk: " + args[2], NamedTextColor.RED));
            return true;
        }
        if (plugin.roulette().isSpinning(target)) {
            sender.sendMessage(Component.text("They're mid-spin. Try again in a few seconds.", NamedTextColor.RED));
            return true;
        }
        plugin.roulette().spin(target, perk);
        sender.sendMessage(Component.text("Rerolling " + target.getName() + " to ", NamedTextColor.GRAY)
                .append(perk.displayName()));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = switch (args.length) {
            case 1 -> List.of("reroll");
            case 2 -> plugin.getServer().getOnlinePlayers().stream().map(Player::getName).toList();
            case 3 -> Arrays.stream(Perk.values()).map(p -> p.name().toLowerCase(Locale.ROOT)).toList();
            default -> List.of();
        };
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }
}
