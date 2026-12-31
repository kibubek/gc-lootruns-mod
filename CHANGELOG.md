# Loot Compass 1.6.12 · In development

- **Frost** adds Pillager Village (9 chests), Pillager Tree (4) and Christmas Village Tree (4). Open any chest on a route to start it. Each location has its own estimated one-hour reset, independent of the rotating event.

- **Frost events** show the latest Snowy Land announcement and its coordinates on the tracker. See sightings of Grandfather Elsa, Pine Monster and Saint Nicholas, confirmed boss defeats and checked copper chests at the Christmas Tree. Each new announcement replaces the previous event.
- **Christmas Tree** shows **Partially looted** when players take some items and leave others. With **Share chest stats** enabled, the tracker shows the last observed items and quantities in each chest.
- Read the bundled **Changelog** in **J → Updates**, including past versions, even offline.

- **J → All worlds** shows the last shared observation alongside run starts and respawn timers. Hover over individual markers in either dungeon tab for the exact local time and age. An asterisk marks older observations.
- **Blazing Bridges** keeps the last reading per spot for two hours. Bedrock warnings and shared block scans have separate timestamps. Entering a loaded preset spot during a run records bedrock even between passive scans.
- **Wither Dungeon** keeps observations for one hour and the final boss for four hours. A confirmed reset clears outdated progress. Older readings cannot start a timer or repeat a chat announcement.

## 1.6.11

For Minecraft Java 26.3 with Java 25. Install one build for your loader. Fabric also requires Fabric API.

- The **Active run** panel shows the route, spot count, progress bar and time. Drag or resize it independently. Open empty chat with **T** to click **End early** and confirm or cancel.
- Fixed left-click handling in the HUD editor, history, reports and room assignment on Minecraft 26.3. You can also drag and resize panels with the editor controls hidden.
- Open **J → Settings → Edit HUD** to drag and resize panels over the game. Split the arrow, target and room progress or move them together. Quick room prompts and the recording panel have their own previews. Existing HUD positions are preserved.
- Enter any saved start zone to begin a fresh run, even with another route selected in **J**. If multiple entrances overlap, the selected matching route takes priority. Another route's entrance cannot interrupt a run. Chest starts still work from any recorded chest on supported routes.
- Wither Dungeon starts at `56, 14, 169` and finishes at `288, 14, 261`. Recognized routes with a missing start receive it once. Custom starts, progress and previous reports stay in place.
- Blazing Bridges starts and finishes at `13, 48, -246`. Leave the zone and return to finish. Existing routes receive both points once if neither was set.
- The Wither screen and tracker show the lava pool at `60, 8, 173`. A dry pool refilling within five minutes suggests an encounter reset. The tracker hides older open gates, miniboss defeats and lever progress. The chest and boss timers stay independent.
- Open a dungeon by name on the web to browse its loot inventory. Select a slot for exact quantities behind short counts such as **2k**.

## 1.6.10

For Minecraft Java 26.3 with Java 25. Choose one build for Fabric, NeoForge or Forge.

- **J** opens **All worlds** in the GateCraft Overworld, with respawn estimates and separate **Blazing Bridges** and **Wither Dungeon** tabs. Use **Routes** to return to the route list. Menus use Minecraft's own button and checkbox sprites.
- Inferno scans now run every 40 client ticks (about two seconds). Only chunks in the client cache count. Unloaded areas no longer look like open gates.
- Blazing Bridges tracks glowstone and bedrock at the 20 preset blocks in loaded chunks. A new sighting can announce returning glowstone. Pickup timers remain separate.
- Wither Dungeon tracks both entry bosses, four levers, the arena barrier, the loot gate and all three known Wither Boss phases. Hover over a lever for its position. The boss chest is optional and its detected coordinates stay local.
- A confirmed quest kill or an observed loot gate opening as the Furious boss disappears starts a separate four-hour estimate. Arriving at an already open gate leaves the kill time unknown.
- On GateCraft the mod always sends anonymous dungeon sightings, including outside a run. Run publishing, item details and chest statistics keep their separate settings.
- **Wither Boss** records items taken from the reward chest as a separate run. View the last ten pickups in **Wither Dungeon → Boss loot**. Automatic and manual sharing use your anonymity and item detail settings. The tracker lists shared boss runs and item frequencies separately, with no change to rankings or respawn timers. There is no automatic report or fanfare.
- Wither Dungeon has 107 active spots. Chest 81 is removed and Chest 99 now comes immediately before Chest 82. Existing reports retain their original labels. Recording skips Ender chests.
- Run and room reports show the rarest items first, then larger stacks and item names.
- Adding a waypoint has no default shortcut. Assign one in **Controls → Key Binds → Loot Compass** or use **J → Advanced → + Spot**. Minecraft keeps previously saved bindings.
- **J → Settings → Verbose logging** writes scans, tracker checks, uploads, route changes, room progress and pickup counts to the console and `logs/latest.log`. It starts off and leaves sharing settings unchanged.

## 1.6.9

- **Copper Dungeon** in Mining starts when you open any of its seven chests. The tracker can show an anonymous start for up to two minutes.
- **Pale Cave** in Chaosphere has nine barrels. Select it in **J**, enter the zone at `-77, 82, -236` and return there to finish. Starts stay private.
- **Share chest stats** is preselected during setup. Choose **Save choice** to confirm or uncheck it first. Existing choices stay in place. Each chest or barrel contributes its opening quantity once per run. Reopening updates the remaining quantity on close.
- **Materials** on the tracker shows all-time totals for picked up items, opening stock and unlooted loot. Chest statistics are sent with shared clears and eligible partial runs, including in **Ask each run** mode. **Share loot details** stays separate and defaults to off.
- Dungeon cards show the percentage of preset spots with confirmed pickups for partial runs. The card clears partial progress when its reset estimate expires. The original run stays in Activity.
- Select **Loot Compass** or **Dungeon Tracker** to return to **All worlds**.
- New releases can trigger an early update check while you play on GateCraft. The mod verifies that GitHub has a compatible file for your loader and Minecraft version before showing a local message.
- On CurseForge builds, **[Update]** opens the choice of the GitHub release page or CurseForge files while approval is pending. GitHub builds still offer installation on exit after confirmation.
- **J → Updates → Auto checks** controls early and scheduled checks. Manual checks remain available.

## 1.6.8

- Changing dimensions ends an active run early and saves the original route's report. Pause before leaving to keep a run resumable.
- Wither Dungeon now has 108 active spots. Chest 12 is removed, Chest 11 stays, and Chest 101 is temporarily disabled. Older reports keep their original numbers.
- Blazing Bridges and Wither Dungeon show anonymous start notices for up to two minutes on the tracker, in the route menu and in local chat. A start never changes the reset timer. Chaosphere starts stay private.

## 1.6.7

- Fixed missing Blazing Bridges loot when drops land on the ground and you collect them later. Multiple stacks from one glowstone can now arrive separately.
- The mod matches newly dropped items to your own pickups and inventory gains. The first matched pickup starts the spot’s two-hour reset estimate.
- The in-game report shows how many preset spots contributed loot. Existing sharing preferences stay in place. Earlier reports remain unchanged.

## 1.6.6

- Open **J → History** in the lobby or another dimension on the same server. Choose **All runs** to browse saved reports.
- Personal waypoints can coexist with a complete preset. Only loot traced to preset spots counts toward the shared total. Other items remain in your local report.
- Wither Dungeon has 110 spots. The complete preset drops Chest 8 on your next visit to Inferno and keeps older reports intact.
- The tracker estimates each reset from the first confirmed pickup at that spot. Expand a dungeon timer to see the individual times. Private timer updates include spot numbers and pickup timing. Item details remain opt-in.
- Finishing with missing or unavailable spots can send an unranked partial update when the run has a verified start and confirmed pickups.

## 1.6.5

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
