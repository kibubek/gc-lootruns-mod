# Loot Compass 1.6.5 · GateCraft Loot runs

For Minecraft Java 26.3 with Java 25. Choose one build for Fabric, NeoForge or Forge.

- Chaos Maze now has 45 unique chests. Chest 14 moves to the correct side of the map and two new chests join the route. Open any of the 45 to start.
- The original complete preset upgrades once. Previous reports keep their original chest numbers. Finish a paused 43-chest run before updating, as it cannot be resumed on the new layout.
- The tracker estimates two hours for Blazing Bridges and one hour for every other active dungeon. Long countdowns now show hours, minutes and seconds.
- CurseForge builds open the CurseForge files page for updates and start with **Ask each run** selected. GitHub builds keep the optional install-on-exit flow. Existing sharing preferences stay in place.

## 1.6.4

For Minecraft Java 26.3 and Java 25.

- Loot Compass now supports NeoForge 26.3.0.119 and Forge 66.1.13 alongside Fabric Loader 0.20.1 with Fabric API 0.170.0+26.3.
- Download **one** JAR marked with your loader. All builds include the same GateCraft presets, navigation, recording, reports, privacy options and community tracker.
- In-game updates only offer files for the active loader and Minecraft version. Fabric users on 1.6.3 can update through **J → Updates**. On older versions, replace your JAR manually with the Fabric build.
- When changing instances, back up your data and copy `config/lootcompass.json` while both games are closed. Each instance has its own local history and preferences.

## 1.6.3

For Minecraft Java 26.3 with Fabric.

- Click **[Update]** in chat or **J → Update! → Update**. Review the version and size, then choose **Install on exit**. **Cancel** and **Esc** leave the file untouched.
- Keep playing while Loot Compass downloads and verifies the selected GitHub release. When you see **Ready**, quit Minecraft completely. The installer backs up the old JAR and replaces it after the game closes.
- A changed JAR, a conflicting file or a failed verification stops the update. Backups and logs are in `lootcompass-updates` inside your instance. Your routes and settings stay in place.
- Install 1.6.3 manually if you're on an earlier version. In-game installation is available for future updates.

## 1.6.2

For Minecraft Java 26.3 with Fabric.

- New stable versions appear in local chat with a clickable **[View release]** link. Each version triggers one message per game session.
- Open **J → Updates** to check manually or turn off automatic checks. A gold **Update!** button means a compatible JAR is available.
- Automatic checks start on GateCraft after you save a sharing choice and repeat every six hours. The checker skips previews and other Minecraft versions. It sends no player or run data to GitHub.
- Updates are manual. Close Minecraft, replace the old Loot Compass JAR in your `mods` folder and restart. Version 1.6.2 is the first version with notifications.

## 1.6.1

For Minecraft Java 26.3 with Fabric.

- Press **J** to pick a route, check your progress and see estimated dungeon resets. Hover over a route for details or open **All worlds** to plan your next trip. If the tracker goes offline, the menu makes that clear.
- Find route recording, editing, rooms and marker controls under **Advanced**. While recording, **J** still takes you straight to the editor.
- Enable **Share anonymously** at first launch or in **J → Settings**. This works with **Automatic** and **Ask each run**. The tracker still verifies your Minecraft account and signature. Public results show **Anonymous** with the dungeon, finish date and time, duration and item count. Anonymous clears count toward dungeon records and totals without appearing on the player leaderboard. Existing shares stay unchanged.
- On the [community tracker](https://gatecraft.chillenzie.cz/), open **Shared runs** or choose **View run** to see a public clear, compare its time with the dungeon best and copy a direct link. Named runs also show the player's personal best.
- **Share loot details** is off by default. Enable it to include item display names, quantities and rarity colors by preset spot number when publishing a full clear. **Unassigned** (spot 0) covers uncertain sources. Older runs without spot data keep their summary.
- This option applies to named and anonymous runs. Custom item names can identify you. Raw NBT, your exact armor and equipment setup, and route splits stay in the game.
