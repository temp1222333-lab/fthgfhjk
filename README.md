# StrikePractice Full Custom Kit (source project)

This addon is designed for Paper 1.21.11 + StrikePractice.

## What it is intended to do
- Intercepts `/customkit` and opens a paginated item catalogue/editor.
- Lists Bukkit/Paper item materials available on the running server.
- Lets players add items to a 36-slot kit and save the result through StrikePractice's `PlayerKits.setCustomKit(...)` API.
- Stores the kit through StrikePractice's `savePlayerKitsToFile()` method.

## Important status
This is a **source project**, not a precompiled/tested JAR. It has not been compiled against your exact StrikePractice JAR or tested on your server. StrikePractice's API documentation exposes the BattleKit and PlayerKits methods used here, but the exact installed plugin build still needs a compile/runtime test.

## Requirements
- Java 21
- Paper 1.21.11
- StrikePractice installed
- Maven
- StrikePractice API JAR

## Build
1. Download `strikepractice-api.jar` from https://strikepractice-api.toppe.dev/strikepractice-api.jar
2. Put it in this project's `libs/` folder.
3. Run `mvn clean package`.
4. Put `target/StrikePracticeFullCustomKit-1.0.0.jar` in `plugins/`.
5. Start the server and grant players `strikepractice.customkit` and `fullcustomkit.use`.

## Notes
- The plugin currently supplies a searchable material catalogue and item-selection GUI, including armor-piece selection. It does not implement item amount editing, enchantment editing, potion-effect editing, shulker contents, or a separate armor-picker yet.
- The native StrikePractice `/customkit` command is intercepted so the new editor opens. Keep StrikePractice's own `custom-kit.enabled: true`.
- Back up `plugins/StrikePractice/playerkits.yml` and your server before testing.
- Test on a staging server first. If your StrikePractice build does not expose the documented API exactly, the build will fail and needs adjustment for that version.
