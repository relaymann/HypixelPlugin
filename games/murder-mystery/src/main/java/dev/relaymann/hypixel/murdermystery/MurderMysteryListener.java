package dev.relaymann.hypixel.murdermystery;

import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

final class MurderMysteryListener implements Listener {
    private final GameManager games;

    MurderMysteryListener(GameManager games) {
        this.games = games;
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = null;
        boolean projectile = false;
        if (event.getDamager() instanceof Player player) {
            attacker = player;
        } else if (event.getDamager() instanceof Arrow arrow && arrow.getShooter() instanceof Player shooter) {
            attacker = shooter;
            projectile = true;
        }
        if (attacker == null) {
            if (games.isParticipant(victim)) {
                event.setCancelled(true);
            }
            return;
        }
        if (games.isParticipant(attacker) || games.isParticipant(victim)) {
            event.setCancelled(!games.canDamage(attacker, victim, projectile));
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (!games.isParticipant(player)) {
            return;
        }
        event.getDrops().clear();
        event.setDroppedExp(0);
        event.setKeepInventory(true);
        games.handleDeath(player);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        games.handleRespawn(event.getPlayer(), event);
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player) || !games.isParticipant(player)) {
            return;
        }
        if (event.getItem().getItemStack().getType() == org.bukkit.Material.GOLD_INGOT) {
            event.setCancelled(true);
            games.handleGoldPickup(player, event.getItem());
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        games.restoreOnJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        games.handleQuit(event.getPlayer());
    }
}
