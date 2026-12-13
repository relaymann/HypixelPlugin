package dev.relaymann.hypixel.murdermystery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.event.player.PlayerRespawnEvent;

final class GameManager {
    private final MurderMysteryPlugin plugin;
    private final NamespacedKey goldKey;
    private final Set<UUID> participants = new HashSet<>();
    private final Set<UUID> alive = new HashSet<>();
    private final Map<UUID, Role> roles = new HashMap<>();
    private final Map<UUID, Integer> gold = new HashMap<>();
    private final Map<UUID, PlayerSnapshot> snapshots = new HashMap<>();
    private GameState state = GameState.WAITING;
    private BukkitTask timer;
    private BukkitTask goldTask;
    private int secondsRemaining;

    GameManager(MurderMysteryPlugin plugin) {
        this.plugin = plugin;
        this.goldKey = new NamespacedKey(plugin, "murder_mystery_gold");
    }

    GameState getState() { return state; }
    int getPlayerCount() { return participants.size(); }
    boolean isParticipant(Player player) { return participants.contains(player.getUniqueId()); }
    boolean isAlive(Player player) { return alive.contains(player.getUniqueId()); }
    Role getRole(Player player) { return roles.get(player.getUniqueId()); }

    boolean isGoldItem(Item item) {
        return item.getItemStack().getType() == Material.GOLD_INGOT
                && item.getPersistentDataContainer().has(goldKey, PersistentDataType.BYTE);
    }

    boolean join(Player player) {
        if (state == GameState.ACTIVE || state == GameState.ENDING) {
            player.sendMessage(prefix() + ChatColor.RED + "A round is already in progress.");
            return false;
        }
        if (!participants.add(player.getUniqueId())) {
            player.sendMessage(prefix() + ChatColor.YELLOW + "You are already in the queue.");
            return false;
        }
        snapshots.put(player.getUniqueId(), new PlayerSnapshot(player));
        alive.add(player.getUniqueId());
        player.getInventory().clear();
        player.setHealth(player.getMaxHealth());
        player.setFoodLevel(20);
        teleport(player, "lobby");
        player.sendMessage(prefix() + ChatColor.GREEN + "You joined Murder Mystery.");
        if (state == GameState.WAITING && participants.size() >= plugin.getConfig().getInt("minimum-players", 3)) {
            startCountdown();
        }
        return true;
    }

    void leave(Player player) {
        UUID id = player.getUniqueId();
        if (!participants.remove(id)) {
            player.sendMessage(prefix() + ChatColor.RED + "You are not in a round or queue.");
            return;
        }
        alive.remove(id);
        roles.remove(id);
        gold.remove(id);
        PlayerSnapshot snapshot = snapshots.remove(id);
        if (snapshot != null) snapshot.restore(player);
        player.sendMessage(prefix() + ChatColor.YELLOW + "You left Murder Mystery.");
        if (state == GameState.ACTIVE) {
            checkWinConditions();
        } else if (state == GameState.COUNTDOWN
                && participants.size() < plugin.getConfig().getInt("minimum-players", 3)) {
            cancelCountdown();
        }
    }

    void startCountdown() {
        if (state != GameState.WAITING || participants.size() < plugin.getConfig().getInt("minimum-players", 3)) return;
        state = GameState.COUNTDOWN;
        secondsRemaining = Math.max(5, plugin.getConfig().getInt("countdown-seconds", 15));
        broadcast(ChatColor.YELLOW + "The game starts in " + secondsRemaining + " seconds.");
        timer = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (participants.size() < plugin.getConfig().getInt("minimum-players", 3)) {
                cancelCountdown();
                return;
            }
            if (secondsRemaining <= 0) {
                if (timer != null) { timer.cancel(); timer = null; }
                startRound();
                return;
            }
            if (secondsRemaining <= 5 || secondsRemaining % 5 == 0) {
                broadcast(ChatColor.YELLOW + "The game starts in " + secondsRemaining + " seconds.");
            }
            secondsRemaining--;
        }, 20L, 20L);
    }

    void cancelCountdown() {
        if (timer != null) { timer.cancel(); timer = null; }
        if (state == GameState.COUNTDOWN) {
            state = GameState.WAITING;
            broadcast(ChatColor.RED + "Countdown cancelled. More players are needed.");
        }
    }

    void startRound() {
        if (state == GameState.ACTIVE || state == GameState.ENDING) return;
        if (participants.size() < plugin.getConfig().getInt("minimum-players", 3)) {
            cancelCountdown();
            state = GameState.WAITING;
            return;
        }
        if (timer != null) { timer.cancel(); timer = null; }
        state = GameState.ACTIVE;
        alive.clear();
        alive.addAll(participants);
        roles.clear();
        gold.clear();

        List<UUID> shuffled = new ArrayList<>(participants);
        Collections.shuffle(shuffled);
        UUID murderer = shuffled.get(0);
        UUID detective = shuffled.get(1);
        for (UUID id : shuffled) {
            roles.put(id, id.equals(murderer) ? Role.MURDERER : id.equals(detective) ? Role.DETECTIVE : Role.INNOCENT);
            gold.put(id, 0);
            Player player = Bukkit.getPlayer(id);
            if (player == null) { alive.remove(id); continue; }
            player.getInventory().clear();
            player.setGameMode(GameMode.ADVENTURE);
            player.setHealth(player.getMaxHealth());
            player.setFoodLevel(20);
            Role role = roles.get(id);
            teleport(player, role.name().toLowerCase());
            equip(player, role);
            player.sendTitle(roleTitle(role), ChatColor.GRAY + "Find your role and survive.", 10, 50, 10);
        }

        secondsRemaining = Math.max(60, plugin.getConfig().getInt("round-seconds", 240));
        broadcast(ChatColor.GREEN + "The round has started!");
        startGoldSpawning();
        timer = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (state != GameState.ACTIVE) {
                if (timer != null) { timer.cancel(); timer = null; }
                return;
            }
            if (secondsRemaining <= 0) {
                endRound("The innocents survived until time ran out!", true);
                return;
            }
            if (secondsRemaining == 60 || secondsRemaining == 30 || secondsRemaining <= 10) {
                broadcast(ChatColor.YELLOW + secondsRemaining + " seconds remaining.");
            }
            secondsRemaining--;
        }, 20L, 20L);
        checkWinConditions();
    }

    private void startGoldSpawning() {
        if (goldTask != null) goldTask.cancel();
        goldTask = Bukkit.getScheduler().runTaskTimer(plugin, this::spawnGold, 40L, 80L);
    }

    private void spawnGold() {
        List<Location> points = plugin.getConfig().getLocationList("gold-spawns");
        if (points == null || points.isEmpty()) return;
        for (Location location : points) {
            if (location == null || location.getWorld() == null) continue;
            boolean exists = location.getWorld().getNearbyEntities(location, 0.6, 0.6, 0.6).stream()
                    .filter(entity -> entity instanceof Item)
                    .map(entity -> (Item) entity)
                    .anyMatch(this::isGoldItem);
            if (exists) continue;
            Item item = location.getWorld().dropItem(location, new ItemStack(Material.GOLD_INGOT));
            item.setPickupDelay(0);
            item.getPersistentDataContainer().set(goldKey, PersistentDataType.BYTE, (byte) 1);
        }
    }

    private void equip(Player player, Role role) {
        if (role == Role.MURDERER) {
            ItemStack knife = new ItemStack(Material.IRON_SWORD);
            ItemMeta meta = knife.getItemMeta();
            meta.setDisplayName(ChatColor.RED + "Murderer's Knife");
            knife.setItemMeta(meta);
            player.getInventory().setItem(0, knife);
        } else if (role == Role.DETECTIVE) {
            player.getInventory().setItem(0, new ItemStack(Material.BOW));
            player.getInventory().setItem(1, new ItemStack(Material.ARROW));
        }
    }

    private String roleTitle(Role role) {
        return switch (role) {
            case MURDERER -> ChatColor.RED + "MURDERER";
            case DETECTIVE -> ChatColor.AQUA + "DETECTIVE";
            case INNOCENT -> ChatColor.GREEN + "INNOCENT";
        };
    }

    void handleGoldPickup(Player player, Item item) {
        if (!isGoldItem(item) || state != GameState.ACTIVE || !isAlive(player)
                || getRole(player) == Role.MURDERER) return;
        item.remove();
        int total = gold.merge(player.getUniqueId(), 1, Integer::sum);
        int required = Math.max(1, plugin.getConfig().getInt("innocent-gold-for-bow", 10));
        if (total >= required) {
            gold.put(player.getUniqueId(), 0);
            if (getRole(player) == Role.INNOCENT) {
                player.getInventory().addItem(new ItemStack(Material.BOW));
            }
            int arrows = Math.max(1, plugin.getConfig().getInt("bow-arrows-per-purchase", 1));
            player.getInventory().addItem(new ItemStack(Material.ARROW, arrows));
            player.sendMessage(prefix() + ChatColor.GREEN + "You earned " +
                    (getRole(player) == Role.INNOCENT ? "a bow and " : "") + arrows + " arrow(s)!");
        } else {
            player.sendMessage(prefix() + ChatColor.GOLD + "Gold: " + total + "/" + required);
        }
    }

    boolean canDamage(Player attacker, Player victim, boolean projectile) {
        if (state != GameState.ACTIVE || !isAlive(attacker) || !isAlive(victim)) return false;
        Role attackerRole = getRole(attacker);
        Role victimRole = getRole(victim);
        if (attackerRole == Role.MURDERER) return victimRole != Role.MURDERER;
        return projectile && victimRole == Role.MURDERER
                && (attackerRole == Role.DETECTIVE || attackerRole == Role.INNOCENT);
    }

    void handleDeath(Player player) {
        UUID id = player.getUniqueId();
        if (state != GameState.ACTIVE || !participants.contains(id)) return;
        alive.remove(id);
        for (UUID participant : participants) {
            Player viewer = Bukkit.getPlayer(participant);
            if (viewer != null && !viewer.equals(player)) {
                viewer.sendMessage(prefix() + ChatColor.GRAY + player.getName() + " was eliminated.");
            }
        }
        if (roles.get(id) == Role.MURDERER) {
            endRound("The murderer was eliminated. The innocents win!", true);
        } else {
            checkWinConditions();
        }
    }

    void handleQuit(Player player) {
        UUID id = player.getUniqueId();
        if (!participants.remove(id)) return;
        alive.remove(id);
        roles.remove(id);
        gold.remove(id);
        if (state == GameState.ACTIVE) {
            checkWinConditions();
        } else if (state == GameState.COUNTDOWN
                && participants.size() < plugin.getConfig().getInt("minimum-players", 3)) {
            cancelCountdown();
        }
    }

    void restoreOnJoin(Player player) {
        PlayerSnapshot snapshot = snapshots.remove(player.getUniqueId());
        if (snapshot != null) Bukkit.getScheduler().runTask(plugin, () -> snapshot.restore(player));
    }

    void handleRespawn(Player player, PlayerRespawnEvent event) {
        UUID id = player.getUniqueId();
        if (state == GameState.ACTIVE && participants.contains(id) && !alive.contains(id)) {
            Location spectatorSpawn = plugin.getConfig().getLocation("spawns.innocent");
            if (spectatorSpawn == null) spectatorSpawn = plugin.getConfig().getLocation("spawns.lobby");
            if (spectatorSpawn != null) event.setRespawnLocation(spectatorSpawn);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && state == GameState.ACTIVE && participants.contains(id) && !alive.contains(id)) {
                    player.setGameMode(GameMode.SPECTATOR);
                }
            });
            return;
        }
        restoreAfterRespawn(player);
    }

    void checkWinConditions() {
        if (state != GameState.ACTIVE) return;
        boolean murdererAlive = alive.stream().anyMatch(id -> roles.get(id) == Role.MURDERER);
        boolean innocentsAlive = alive.stream().anyMatch(id -> roles.get(id) != Role.MURDERER);
        if (!murdererAlive) endRound("The murderer was eliminated. The innocents win!", true);
        else if (!innocentsAlive) endRound("The murderer eliminated everyone. The murderer wins!", false);
    }

    void endRound(String message, boolean innocentsWon) {
        if (state == GameState.ENDING || state == GameState.WAITING) return;
        state = GameState.ENDING;
        if (timer != null) { timer.cancel(); timer = null; }
        if (goldTask != null) { goldTask.cancel(); goldTask = null; }
        removeSpawnedGold();
        broadcast(ChatColor.GOLD + message);
        for (UUID id : new HashSet<>(participants)) {
            Player player = Bukkit.getPlayer(id);
            if (player == null) continue;
            PlayerSnapshot snapshot = snapshots.remove(id);
            if (snapshot != null && !player.isDead()) snapshot.restore(player);
            if (snapshot != null && player.isDead()) snapshots.put(id, snapshot);
            player.sendTitle(innocentsWon ? ChatColor.GREEN + "INNOCENTS WIN" : ChatColor.RED + "MURDERER WINS",
                    ChatColor.GRAY + "Returning to the lobby...", 10, 50, 10);
        }
        participants.clear();
        alive.clear();
        roles.clear();
        gold.clear();
        state = GameState.WAITING;
    }

    private void removeSpawnedGold() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item item && item.getPersistentDataContainer().has(goldKey, PersistentDataType.BYTE)) {
                    item.remove();
                }
            }
        }
    }

    void restoreAfterRespawn(Player player) {
        PlayerSnapshot snapshot = snapshots.remove(player.getUniqueId());
        if (snapshot != null) Bukkit.getScheduler().runTask(plugin, () -> snapshot.restore(player));
    }

    void forceStop() {
        if (state != GameState.WAITING) endRound("The game was stopped by an administrator.", false);
    }

    void setSpawn(String key, Location location) {
        plugin.getConfig().set("spawns." + key, location);
        plugin.saveConfig();
    }

    void addGoldSpawn(Location location) {
        List<Location> points = plugin.getConfig().getLocationList("gold-spawns");
        if (points == null) points = new ArrayList<>();
        points.add(location.clone());
        plugin.getConfig().set("gold-spawns", points);
        plugin.saveConfig();
    }

    private void teleport(Player player, String key) {
        Location location = plugin.getConfig().getLocation("spawns." + key);
        if (location == null) location = plugin.getConfig().getLocation("spawns.lobby");
        if (location != null && location.getWorld() != null) player.teleport(location);
    }

    private void broadcast(String message) {
        for (UUID id : participants) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) player.sendMessage(prefix() + message);
        }
    }

    private String prefix() {
        return ChatColor.translateAlternateColorCodes('&',
                plugin.getConfig().getString("messages.prefix", "&8[&cMurder Mystery&8] "));
    }
}
