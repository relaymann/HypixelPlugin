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

## Build requirements

- JDK 25
- Gradle 9.2.1 or newer
- Paper 26.3 API

Build all modules from the repository root:

```bash
gradle build
```

The Murder Mystery plugin JAR is produced in `games/murder-mystery/build/libs/`.

## Murder Mystery setup

1. Install the built `HypixelMurderMystery` JAR in a Paper 26.3 server's `plugins` folder.
2. Start the server once to generate its configuration.
3. Stand at the waiting area and run `/mm setspawn lobby`.
4. Set the role locations with `/mm setspawn murderer`, `/mm setspawn detective`, and `/mm setspawn innocent`.
5. Stand at each gold pickup location and run `/mm addgold` to register a gold spawn point.
6. Players join with `/mm join`. The countdown begins when the configured minimum player count is reached.

Administrative commands require `hypixel.murdermystery.admin` (operators by default). Available commands are `/mm start`, `/mm stop`, `/mm status`, `/mm setspawn`, and `/mm addgold`.

## Development status

Murder Mystery is the first game implementation. Its initial round loop includes role assignment, basic combat rules, timed rounds, gold pickups, bow rewards, elimination, spectator respawns, and restoration of player inventory and location. Map rotation, multiple simultaneous arenas, additional Murder Mystery modes, cosmetics, statistics, and network matchmaking remain to be implemented.

SkyWars, Duels, and Arcade will be added as independent game modules after the initial Murder Mystery conventions are established.
