# QOFL

Client-side quality of life mod for Minecraft 1.21.11 (Fabric).

- FPS counter
- Better Perspective: hold Left Alt to look around in third person without turning your head
- Player health as hearts above name tags
- Spotify widget (Windows only)
- Movable widgets, potion effects included: press Right Shift
- Account switcher on the title and multiplayer screens
- Updates itself from this repository's releases when the game closes

## Install

Put the jar from the [latest release](https://github.com/Jannick05/QOFL/releases/latest) in `mods`, together with [Fabric API](https://modrinth.com/mod/fabric-api).

## Account file

Accounts are stored **unencrypted** in `qofl-accounts-DO-NOT-SHARE.json` in the game folder. Anyone who gets that file can play as those accounts.

The Microsoft login uses the app id of [In-Game Account Switcher](https://github.com/The-Fireplace-Minecraft-Mods/In-Game-Account-Switcher). This mod is not affiliated with it, Mojang or Microsoft.

## Build

Needs JDK 25: `./gradlew build`. The tests start the real game: `./gradlew runClientGameTest`.
