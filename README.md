# Hypixel Network Recreation

A public Minecraft minigame network inspired by the breadth and gameplay of Hypixel. This project uses original implementations and assets.

## Initial development scope

- Murder Mystery
- SkyWars
- Duels
- Arcade

BedWars is planned for a later phase and will use Screaming BedWars with a separate expansion plugin.

## Architecture

The network is organized into independently deployable game plugins backed by shared network services. The initial implementation target is Paper 26.3 with Java 25. Velocity, persistent player data, matchmaking, parties, friends, cosmetics, statistics, and moderation will be integrated as the shared network foundation matures.

## Development status

Murder Mystery is the first game implementation. The other initial games are planned as separate modules and will be added after the shared conventions are established.
