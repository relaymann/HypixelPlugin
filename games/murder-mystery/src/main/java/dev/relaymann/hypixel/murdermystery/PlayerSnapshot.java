package dev.relaymann.hypixel.murdermystery;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

final class PlayerSnapshot {
    private final Location location;
    private final ItemStack[] contents;
    private final ItemStack[] armor;
    private final ItemStack offhand;
    private final GameMode gameMode;
    private final double health;
    private final int food;
    private final float saturation;
    private final int level;
    private final float experience;

    PlayerSnapshot(Player player) {
        this.location = player.getLocation().clone();
        PlayerInventory inventory = player.getInventory();
        this.contents = inventory.getContents();
        this.armor = inventory.getArmorContents();
        this.offhand = inventory.getItemInOffHand();
        this.gameMode = player.getGameMode();
        this.health = player.getHealth();
        this.food = player.getFoodLevel();
        this.saturation = player.getSaturation();
        this.level = player.getLevel();
        this.experience = player.getExp();
    }

    void restore(Player player) {
        player.getInventory().clear();
        player.getInventory().setContents(contents);
        player.getInventory().setArmorContents(armor);
        player.getInventory().setItemInOffHand(offhand);
        player.setGameMode(gameMode);
        player.setFoodLevel(food);
        player.setSaturation(saturation);
        player.setLevel(level);
        player.setExp(experience);
        player.setHealth(Math.min(health, player.getMaxHealth()));
        player.teleport(location);
        player.setFallDistance(0);
        player.setFireTicks(0);
    }
}
