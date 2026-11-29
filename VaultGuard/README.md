# VaultGuard (Paper 26.3)

A simple Paper plugin that gives each player one private 54-slot virtual vault.

## Features
- `/vault` opens the player's own virtual double-chest-sized inventory.
- Each player's items are stored separately by UUID in `plugins/VaultGuard/vaults/`.
- Vault contents save when the GUI closes, when a player leaves, and during plugin shutdown.
- When a player is damaged by another player, **the victim only** is blocked from `/vault` for 50 seconds.
- Each additional player-caused hit on that victim refreshes their 50-second timer.
- Direct player attacks and player-fired projectiles count. Mob damage does not count.
- The attacker is not locked out unless they are themselves later attacked.

## Build
Requirements: JDK 25 and Maven.

From this folder, run:

```bash
mvn package
```

The plugin jar will be at `target/vaultguard-1.0.0.jar`.

Copy that jar into your Paper server's `plugins` folder and restart the server.

## Notes
- Back up `plugins/VaultGuard/` before removing or replacing the plugin.
- This is a source project; the jar must be built with Maven and JDK 25.
