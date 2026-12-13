package dev.relaymann.hypixel.murdermystery;

import java.util.Locale;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

final class MurderMysteryCommand implements CommandExecutor {
    private final GameManager games;

    MurderMysteryCommand(GameManager games) {
        this.games = games;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /mm <join|leave|start|stop|status|setspawn|addgold>");
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "join" -> {
                if (sender instanceof Player player) games.join(player);
                else sender.sendMessage("Only players can join a game.");
            }
            case "leave" -> {
                if (sender instanceof Player player) games.leave(player);
                else sender.sendMessage("Only players can leave a game.");
            }
            case "start" -> {
                if (requireAdmin(sender)) games.startRound();
            }
            case "stop" -> {
                if (requireAdmin(sender)) games.forceStop();
            }
            case "status" -> sender.sendMessage(ChatColor.GOLD + "Murder Mystery: "
                    + ChatColor.YELLOW + games.getState() + ChatColor.GRAY + " | Players: " + games.getPlayerCount());
            case "setspawn" -> {
                if (!requireAdmin(sender)) return true;
                if (!(sender instanceof Player player) || args.length != 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /mm setspawn <lobby|murderer|detective|innocent>");
                    return true;
                }
                String key = args[1].toLowerCase(Locale.ROOT);
                if (!key.matches("lobby|murderer|detective|innocent")) {
                    sender.sendMessage(ChatColor.RED + "Unknown spawn type.");
                    return true;
                }
                games.setSpawn(key, player.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Set the " + key + " spawn.");
            }
            case "addgold" -> {
                if (!requireAdmin(sender)) return true;
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(ChatColor.RED + "Only players can add gold spawn points.");
                    return true;
                }
                games.addGoldSpawn(player.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Added a gold spawn point at your location.");
            }
            default -> sender.sendMessage(ChatColor.RED + "Unknown subcommand.");
        }
        return true;
    }

    private boolean requireAdmin(CommandSender sender) {
        if (sender.hasPermission("hypixel.murdermystery.admin")) return true;
        sender.sendMessage(ChatColor.RED + "You don't have permission to do that.");
        return false;
    }
}
