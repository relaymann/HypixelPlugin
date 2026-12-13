package dev.relaymann.hypixel.murdermystery;

import org.bukkit.plugin.java.JavaPlugin;

public final class MurderMysteryPlugin extends JavaPlugin {
    private GameManager games;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        games = new GameManager(this);
        getServer().getPluginManager().registerEvents(new MurderMysteryListener(games), this);
        if (getCommand("mm") != null) {
            getCommand("mm").setExecutor(new MurderMysteryCommand(this, games));
        }
        getLogger().info("Murder Mystery enabled.");
    }

    @Override
    public void onDisable() {
        if (games != null) {
            games.forceStop();
        }
    }
}
