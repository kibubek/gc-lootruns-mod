# Loot Compass · GateCraft Loot runs

Plan your next GateCraft run, follow a 3D arrow from room to room and see what you picked up along the way. Loot Compass is a client-side mod for Minecraft Java 26.3 on Fabric, Forge and NeoForge.

[Download the latest JAR](https://github.com/kibubek/gc-lootruns-mod/releases/latest) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/gatecraft-loot-runs) · [Dungeon tracker](https://gatecraft.chillenzie.cz/) · [Boss Loot](https://gatecraft.chillenzie.cz/?world=inferno&route=wither-dungeon#boss-loot)

<p align="center">
  <a href="docs/screenshots/routes.png"><img src="docs/screenshots/routes.png" width="396" alt="The J menu shows the two Inferno routes with chest progress and reset countdowns."></a>
  <a href="docs/screenshots/run-report.png"><img src="docs/screenshots/run-report.png" width="396" alt="A parchment report for a five-spot test run shows 8 emeralds, 5 diamonds and 3 gold ingots."></a>
</p>

*Pick a route with **J** and review your loot after the run. The screenshots use test routes and sample results.*

## Pick your loader

**New in [1.6.11](https://github.com/kibubek/gc-lootruns-mod/releases/tag/v1.6.11)** · Walk into any saved start zone while idle to begin its route. Open **J → Settings → Edit HUD** to drag panels away from boss bars and resize them with the mouse wheel. The **Active run** panel shows the route, progress and elapsed time. Open empty chat with **T** to click **End early**.

Press **J** in the Overworld to check dungeon timers, see which Blazing Bridges spots have returned and follow the Wither encounter. The lava pool near the Wither entrance can signal a likely encounter reset. On GateCraft, the tracker receives anonymous dungeon sightings even outside a run.

Use Minecraft Java 26.3 with Java 25. Download **one JAR** for the loader in your Minecraft instance. Close Minecraft, replace any older Loot Compass JAR in the instance's `mods` folder, then launch the game. Press **J** on GateCraft to see your routes.

| Loader | Download for 1.6.11 | Tested with |
| --- | --- | --- |
| Fabric | [Fabric JAR](https://github.com/kibubek/gc-lootruns-mod/releases/download/v1.6.11/lootcompass-fabric-1.6.11+mc26.3.jar) | Fabric Loader 0.20.1 and Fabric API 0.170.0+26.3 |
| NeoForge | [NeoForge JAR](https://github.com/kibubek/gc-lootruns-mod/releases/download/v1.6.11/lootcompass-neoforge-1.6.11+mc26.3.jar) | NeoForge 26.3.0.119 |
| Forge | [Forge JAR](https://github.com/kibubek/gc-lootruns-mod/releases/download/v1.6.11/lootcompass-forge-1.6.11+mc26.3.jar) | Forge 66.1.13 |

All three builds are client-side and use the same routes, key bindings, reports and web tracker. You move and open containers yourself. No server installation is needed. Fabric API is only required for the Fabric build.

## Start with the included GateCraft routes

This unofficial, 100% AI-generated project is made for the GateCraft community and distributed under the MIT License in `resources/LICENSE`.

Join GateCraft and enter **Inferno** (`minecraft:world_inferno_2`). In 1.6.11, enter **Wither Dungeon** at `56, 14, 169` to start and head to `288, 14, 261` to finish. On your first visit after upgrading, Loot Compass adds the missing start once to recognized Wither routes. It keeps custom starts, progress, history and extra waypoints. If you delete the new start, it stays deleted. You can also start a route manually with **J → Start**.

The Wither route has 107 active spots (64 barrels and 43 chests) across nine rooms and 11 standalone locations. It skips Chests 8, 12 and 81. Visit Chest 99 immediately before Chest 82. Chest 101 remains temporarily disabled while it has no loot. Its saved settings are kept for a future fix. The remaining labels keep their original numbers.

**Blazing Bridges** starts and finishes at `13, 48, -246` in 1.6.11. Leave the start zone, visit the 20 glowstone zones and return to finish. The update adds both points once to recognized routes that have neither. If you already set either point, your layout stays intact.

Right-click each glowstone, then walk over the drops before you finish the run. The mod watches for new stacks within three blocks of the clicked glowstone for 2.5 seconds and follows them for up to a minute while the run is active. It matches your pickups with inventory gains, even if you collect several stacks at different times. The first matched pickup sets the spot’s timer. The report shows how many preset spots had tracked loot. A checkmark alone records a visit.

In **Chaosphere** (`minecraft:world_chaos`), open **any recorded chest** in **Enderia** (10 chests), **Marshes of Oblivion** (46 chests), **Skeledar** (15 chests) or **Chaos Maze** (45 chests). The first chest you open starts the matching route and counts toward its progress, even if a different route is selected. Opening another chest in the same run never restarts it. There are no gates on these four presets. Open all the remaining chests in any order and close the final one to finish. A click without an opened container, an unrelated chest, recording mode or another active run cannot trigger this start. If you pause, use **Resume** to continue or **Reset** to arm a new attempt.

**Frost** (`minecraft:world_christmas`) has three independent routes. Open any route chest to begin **Pillager Village** (9), **Pillager Tree** (4) or **Christmas Village Tree** (4). Close the last chest to finish. Each location has its own estimated one-hour cooldown. The rotating Christmas Tree event uses separate copper chests and never counts toward a fixed route.

**Pale Cave** in Chaosphere and **Copper Dungeon** in Mining are available from 1.6.9.

- **Pale Cave** · Enter the start zone at `-77, 82, -236`. Visit the nine barrels, then return to the same zone to finish. Returning early also ends the attempt. The tracker keeps starts private in Chaosphere.
- **Copper Dungeon** · In **Mining** (`minecraft:world_mines`), open any of the seven route chests to start. That chest counts immediately. Close the last chest to finish. There is no separate start or finish zone.

Skeledar follows the numbered chests in [Gatecraft Coords](https://vlkodlak148.github.io/Gatecraft-Coords/chaosphere/Skeledar.html). Chaos Maze has 45 unique locations. The original chest numbers 1–43 are preserved, with Chest 14 corrected to X = −190. Chest 44 is at `-180, 72, -68` and Chest 45 is at `-166, 72, -40`. Neither entrance starts a run.

The complete 43-chest preset upgrades automatically on your next visit to Chaosphere. Renames, detailed room assignments and past results are kept. Old 43-chest history entries cannot be resumed on the new layout. Finish any paused Maze run before updating. The tracker continues to read older reports with their original chest count.

The routes are added once per matching GateCraft server address and dimension. Existing routes with matching names, their history and the current selection are preserved. Edits and deletions persist. To bring a missing route back, choose **J → Advanced → + Route → Restore missing GateCraft routes**. If the route list is empty, choose **+ New route** first.

These are snapshots. Markers use only saved positions. Check the server's rules before playing.

## Pick a dungeon with J

Press **J** in GateCraft's Overworld to see **All worlds** with live respawn estimates. Select **Routes** for the current dimension. In other worlds **J** opens the route list directly. Each row shows how to start or where you left off, how many spots you visited and the latest community status. Select a route to see its next step and use **History** or **Loot** to review your attempts. Pause an active run before switching routes.

Open **All worlds** to check other dungeons before travelling. Blazing Bridges has a **2-hour** reset estimate. All other tracked dungeons use **1 hour**. The tracker estimates availability from reports by other players. Someone without Loot Compass may have cleared a dungeon since the last update.

| Status | What it means |
| --- | --- |
| **Likely unlooted** | No recent clear was reported. |
| **Reset mm:ss** | Estimated time left after a full or partial run. Hover to check whether some spots may still have loot. |
| **Likely ready** | The estimated respawn time has passed. |
| **Empty container** or **Bedrock seen** | Someone saw a possible sign of looting. There is no confirmed reset time. |
| **Checking…** or **No live data** | The tracker is loading or unavailable. Wait for the next update. |
| **Offline** | Check your Minecraft sign-in and connect to GateCraft. |
| **Local route** | This route has no matching GateCraft preset for shared timers. |

Use **Advanced** for recording, room assignments, marker options and route editing. While recording, **J** opens the editor directly so you can quickly choose **Stop**.

<p align="center">
  <a href="docs/screenshots/all-worlds.png"><img src="docs/screenshots/all-worlds.png" width="396" alt="All worlds lists eight dungeons across Inferno, Chaosphere, Mining and Frost with estimated availability."></a>
  <a href="docs/screenshots/sharing.png"><img src="docs/screenshots/sharing.png" width="396" alt="Minecraft-style settings for reports, sharing and local verbose logging."></a>
</p>

*Use **All worlds** to compare timers and **Settings** to choose what you share. Anonymous sharing and loot details are both off by default.*

## Check for updates

**CurseForge builds** from 1.6.9 show **[Update]** in local chat. It opens a choice between **GitHub release** for the exact release page and **CurseForge** for the [files list](https://www.curseforge.com/minecraft/mc-mods/gatecraft-loot-runs/files/all). GitHub may have a newer version while CurseForge reviews the files. Both links open in your browser after confirmation. Use the CurseForge app once approved or replace the JAR manually. These builds do not include an installer.

### Install on exit for GitHub builds

When a newer version is available, click **[Update]** in local chat or choose **J → Update! → Update**. You can also use **View release** to read the notes on GitHub. Each version triggers one message per game session.

1. Check the version and download size. **Cancel** or **Esc** returns to the update menu without downloading anything.
2. Select **Install on exit** to download this release from GitHub. Keep playing until you see **Ready**. Loot Compass checks the file size, GitHub's SHA-256 digest, the mod ID, the Minecraft version and the required dependencies.
3. Quit Minecraft completely. A small Java helper waits for the game process to exit, verifies both files again, backs up your old JAR and moves the new one into `mods`. Start Minecraft again and check **J → Updates**. Your routes and settings stay in place.

<p align="center">
  <a href="docs/screenshots/update-menu.png"><img src="docs/screenshots/update-menu.png" width="396" alt="The Updates menu with a simulated release, manual check and Update button."></a>
  <a href="docs/screenshots/update-confirm.png"><img src="docs/screenshots/update-confirm.png" width="396" alt="Confirmation shows the JAR, its size and options to cancel or install on exit."></a>
</p>

*These examples show the NeoForge menu and the Forge confirmation screen with a simulated 9.9.9 release. Your loader stays the same throughout the update.*

**Upgrading from 1.6.2 or earlier?** Install the latest version for your loader manually once. Future versions can be installed from the game. If an update lacks a verifiable JAR, use **View release** for manual installation. A manually renamed JAR or a nonstandard launcher layout may also require a manual update.

Backups and the install log live under `lootcompass-updates/job-…` in your instance. If either JAR changes before the game exits or a second Loot Compass JAR appears, installation stops. Check `result.txt` and `install.log` in the latest job folder. To roll back, close Minecraft, move the new JAR out of `mods`, copy the previous `.jar.bak` into `mods` and remove its final `.bak` extension.

### Update checks on both platforms

Automatic checks are on by default. They start on GateCraft after you save either sharing choice and repeat every six hours while you play. **Decide later** keeps automatic checks off until you save a choice. Open **J → Updates** to see your installed version or switch **Auto checks** off. **Check now** works even with automatic checks off.

Starting with 1.6.9, the tracker's regular 30-second status response can also include the latest version number. If it is newer, the mod checks GitHub early. Players usually see a notice within one or two polls after a compatible release. Open menus, connection issues and GitHub rate limits can delay it. Only one message appears per version per game session. The tracker cannot supply a message, download address or install command.

The checker reads the 30 most recent [GitHub releases](https://github.com/kibubek/gc-lootruns-mod/releases) and looks for a stable JAR matching both your mod loader and your exact Minecraft version. It skips previews and sends no Minecraft name, UUID, credentials, routes or loot to GitHub. If a check fails, you can keep playing and see its status in **Updates**.

**In development for 1.6.12** — Open [**J → Updates → Changelog**](docs/screenshots/changelog.png) to read the notes included in your installation. Browse older versions and turn pages with the buttons, mouse wheel or Page Up and Page Down. Works offline, including with automatic checks disabled.

## Frost events

The [community tracker](https://gatecraft.chillenzie.cz/) shows one Snowy Land announcement at a time. Click the coordinates to copy X, Y, Z. The latest event stays until another replaces it. The times use your device's local clock.

![Example of a Saint Nicholas sighting with coordinates on the tracker.](docs/screenshots/frost.png)

In 1.6.12 the mod recognizes the four server announcements from anywhere on GateCraft. Nearby players in Frost can confirm an event without starting a run.

* **Grandfather Elsa and Pine Monster** show the last sighting and its age. A witnessed death or matching reward near the spawn confirms the kill. Leaving the area does not count as a kill.
* **Christmas Tree** shows nearby copper chests. Open one to check it. **Partially looted** means a decrease was observed and items remain. If the first check happened after someone took items, the original quantities are unknown. Reopening a chest updates its last observation. Both halves of a double chest count once.
* **Saint Nicholas** shows when a player last spotted the merchant.

Event observations are signed. They contain the event type, announced coordinates, time and either a predefined status or a list of chest offsets and states. **Share chest stats** also publishes remaining item names, colors and quantities per Christmas Tree chest automatically, even outside runs. Custom item names may identify you. With that option off, checks still send chest states without item details. The tracker omits your player name. The mod does not upload chat text, player coordinates or your inventory.

## Check a dungeon without starting a run

Open **J → All worlds** and select **Wither Dungeon** or **Blazing Bridges**. In the GateCraft Overworld, **J** takes you straight to the overview. In Inferno, the client reads only chunks already present in Minecraft's client cache. Two matching samples confirm a block. A missing chunk or unrecognised block supplies no evidence. Scouting leaves your checklist, leaderboard score and chest timers unchanged.

The scanner runs every 40 client ticks (about two seconds). New observations for each dungeon can go out every eight seconds. Unchanged live mobs are eligible again after 25 seconds and unchanged blocks after three minutes if still visible.

**In development for 1.6.12** — The **All worlds** overview shows the latest shared scan alongside the run status. In a dungeon tab, hover over a spot, gate, lever or boss for its local time and age. An asterisk marks a last known state that may have changed. The tracker remembers each Blazing Bridges spot for two hours, Wither Dungeon markers for one hour and the final boss for four hours. The tabs also show your own fresh observations while you are nearby.

Turn on **J → Settings → Verbose logging** and select **Save choice**. Filter the console or `logs/latest.log` for `[LootCompass/Tracker]`. The log includes dungeon scans, boss bars, tracker checks, recording, run and room progress, pickup counts and upload results. `recentBoss` shows the latest local evidence and `Upload result … observed` means the tracker accepted the update. Logging is local and off by default.

* **Blazing Bridges** shows each of the 20 preset blocks. Glowstone suggests available loot, bedrock suggests a pickup and a question mark means unknown. The percentage counts fresh glowstone sightings across all 20 points. A new bedrock-to-glowstone sighting can trigger a local chat notice. The two-hour pickup estimate remains independent.
* [**Bedrock reports**](docs/screenshots/bedrock-report.png) come from runs. A report can be newer than the last shared scan because a warning alone contains no block number. In 1.6.12, directly entering an official spot during a run also records the exact marker when its loaded block is bedrock. A report never changes the other 19 spots.
* **Wither Dungeon** shows Witherflame, Lavafang, the first gate, four levers, the arena barrier and the final loot gate. Hover over a lever to see its block coordinates. Lever numbers follow the route, so the fourth switch you activate can be Lever 3. Lever 2 requires a unique lever in the loaded area around its waypoint. A reported tally such as 1/2 or 3/4 leaves individual unseen bosses and switches unknown.
* **Lava pool** (1.6.11) checks `60, 8, 173` near the Wither entrance. Still or flowing lava means **Filled**, air means **Dry** and anything else supplies no reading. A full pool suggests a possible encounter reset. When the tracker sees a dry pool refill within five minutes, it highlights a likely reset for 90 seconds and hides older open gates, miniboss defeats and lever progress. Chest availability remains unconfirmed and both respawn estimates stay independent.
* **Wither Boss** tracks the regular, Enraged and Furious phases using the boss bar or a nearby named mob. The four-hour estimate can start from an incoming Wither's Downfall completion message backed by a recent boss sighting or 4/4 activation. It can also start if you just saw the Furious phase, the loot gate changes from closed to open in view and the boss disappears. Arriving at an already open gate, a phase change or losing the boss bar alone cannot date a kill. A fresh living sighting overrides the estimate.
* [**Boss loot**](docs/screenshots/boss-loot.png) records a separate **Wither Boss** run when you take loot from the reward chest on a gold block behind the last gate. It counts only items removed from that chest and gained in your inventory. Reopening it without taking anything adds no entry. No report opens or fanfare plays. Boss runs leave the 107 dungeon spots, leaderboards and both respawn timers unchanged.
* In **Automatic** mode, the mod sends a new pickup to [**Boss Loot**](https://gatecraft.chillenzie.cz/?world=inferno&route=wither-dungeon#boss-loot) after you close the chest. In **Ask each run** mode, open **J → All worlds → Wither Dungeon → Boss loot**, pick a run, then use **Share run → Publish**. You can review your ten most recent pickups and share eligible entries for up to 30 days. Older local records from before this feature stay on your device.
* **Share anonymously** hides your name on the web. **Share loot details** adds item names, rarity colors and quantities. With details off, only the pickup time and total count appear alongside your chosen public identity. Those items appear under **Unknown**. Drop frequency measures the share of detailed boss runs containing each item, based on what players took. Items left in the reward chest stay private.

Block and progress readings stay live for five minutes. Living mob sightings stay live for 45 seconds. **Dungeon sightings are always shared on GateCraft**, including when you choose **Decide later** or previously disabled observations. Your choices for reports, loot details and chest stats still apply.

<p align="center">
  <a href="docs/screenshots/wither-status.png"><img src="docs/screenshots/wither-status.png" width="396" alt="Wither Dungeon shows the last sighting of the boss and the age of a lava pool observation."></a>
  <a href="docs/screenshots/bridges-status.png"><img src="docs/screenshots/bridges-status.png" width="396" alt="Blazing Bridges shows fresh glowstone, historical bedrock with asterisks and unknown spots."></a>
</p>

Sightings are signed and sent automatically even outside runs. The event carries only a dungeon ID, timestamp and predefined marker states. The tracker verifies your account and publishes combined readings without a player name. Chat text, coordinates, entity IDs and inventory contents stay out of these events.

## Community timers and leaderboards

Select a dungeon name on the tracker and scroll to **Loot inventory** for all-time quantities by item name and rarity color. Select a slot to see its exact count, such as **2,000** for **2k**. Web icons use the shared item names. **Picked up** includes public clears, including anonymous and imported runs. **Unknown** combines shared item totals with no breakdown. A private timer has no item count. The percentage on a partial run is the share of the original preset spots with confirmed pickups, regardless of how many items the runner collected. After the last estimated reset, earlier partial progress is only shown in Activity.

**Share chest stats** is preselected the first time you see this option, including after upgrading from a version that did not have it. Review the checkbox and choose **Save choice**. **Decide later** keeps chest stats off and preserves earlier sharing preferences. Change it anytime in **J → Settings**. A saved off choice stays off.

When enabled, it contributes **On open** and **Unlooted** to supported trackers. It records display names, colors, quantities and preset spot numbers for opened chests and barrels. It sends these observations with public clears and automatically with eligible partial timers, even in **Ask each run** mode. A private full clear doesn't send them. Custom names may identify you. Neither your inventory slots nor item models are included.

Each preset container counts once per run. The first synchronized stock sets the original quantity. Reopening updates the amount left when you close it, up to that original quantity. Deposits with the same name and color can affect the estimate. The mod skips unverified openings. Other players can change a container too. Compare the totals with care because different runs may contribute to each. A dash means no data, and zero means no recorded items remained.

Visit [the tracker](https://gatecraft.chillenzie.cz/) without an account. Use a signed-in Minecraft Java account to contribute. No manual key is required. The first launch asks how to share runs. **Decide later** postpones the choice for run reports. Timers and anonymous dungeon sightings continue.

![The GateCraft dungeon tracker shows sample respawn timers, a partial run with four unlooted spots and filters for each world.](docs/screenshots/tracker.png)

An enabled client checks the available timers every 30 seconds while connected to GateCraft. It shows local messages when a cooldown begins, a dungeon may have respawned, or someone reports an empty spot. All times are estimates based on community observations. Submissions are restricted to matching presets in Inferno, Chaosphere, Mining and Frost. “Likely unlooted” means there is no recent evidence. “Tracking pending” marks locations without an active preset.

* **Account verification.** The mod uses Minecraft’s session service to verify your name and UUID. Your Minecraft access token goes only to the game’s session service. The tracker receives your name, a temporary public key and proof of the account from the session service. It stores a profile identifier derived from the verified UUID. Your local signing key stays in memory. An expired session renews on the next write.
* **Automatic status.** Both modes send the preset ID, the layout size for Chaos Maze and Wither Dungeon, a random run reference and signed events for the start, observations and finish. In Inferno, Mining and Frost, the tracker shows an anonymous start for up to two minutes on the website, in **J** and in local chat. Starting a route never starts or extends a cooldown. During a cooldown the timer takes priority. Chaosphere starts stay private. From 1.6.6, even private timer updates include the numbers and timing of confirmed preset pickups. Expand a timer to see each recorded spot’s first pickup and estimated reset in local time. The dungeon estimate ends at the last of those resets. Older reports without pickup times use the time the tracker received the report. A private entry shows no public player name. The host can authenticate the sender. The leaderboard uses the longer of server elapsed time (including pauses) and client play time.
* **Optional leaderboard.** At first launch, CurseForge builds suggest **Ask each run**. GitHub builds suggest **Automatic**. Select **Automatic** and **Save choice** to publish each new eligible run. **Decide later** or Escape leaves automatic sharing off. Choose **Ask each run** to decide on the report. Select **Share run**, review the public name, duration and item count, then **Publish**. In manual mode, closing the report keeps the stats private. Reopen an accepted result under **J → History → Report** to publish it later. Change the mode in **J → Settings**. Changing the mode does not publish earlier runs or remove existing scores. A different Minecraft name prompts you again. Once published, ask the host if you need removal.
* **Anonymous sharing.** Select **Share anonymously** at first launch or in **J → Settings**, then **Save choice**. This option starts off and works with both sharing modes. The tracker still verifies your Minecraft account and signed requests. The public result shows **Anonymous**, the dungeon, finish date and time, duration and item count. It counts toward dungeon rankings, records and shared totals. It has no player leaderboard entry, personal best or public link to your other runs. Changing the setting leaves existing shares unchanged. An anonymous upload stays anonymous on retry.
* **Public run details.** On the tracker, choose **View run** or browse **Shared runs**. Compare your time with the dungeon record and see your rank among all shared clears of that dungeon. Named runs also show the player's personal best. Select a player on the leaderboard to browse their named runs. Use **Copy link** to share a public result. Private timer updates and partial reports have no public result page.
* **Evidence.** Start fresh on a bundled route. Right-click every glowstone, including those checked automatically by a zone. Open every container and allow slots to load. Finish with inventory gains. The checklist tracks visits. Empty or bedrock spots show **!** and advance navigation. They block the score and generate a possible-loot warning. A warning never starts a timer. Very short or unsynchronized openings can be unverified. A filled chest is evidence of available loot, even if you leave some behind.
* **Eligibility.** You can add personal waypoints and still share a run. Keep every preset spot exactly once. Only preset spots can start a chest-triggered run or count toward shared progress and loot. Missing or duplicated preset spots, mixed presets, Quick rooms and unverified visits prevent a ranked clear. Confirmed early endings with verified pickups can still update the tracker. Renaming a route or regrouping Detailed rooms is fine. Pause and resume within one session are supported. Start fresh after restarting the game. If the automatic update fails, use **Retry timer** within 90 seconds of completion. Reports during an active cooldown do not restart it or add another score. Scores are client reports, without GateCraft verification.

### Share drops by spot

**Share loot details** is a separate checkbox in **J → Settings**. It is off by default. Leave it off to publish just the run summary, including the total item count. Turning it on lets the mod include a breakdown of drops in signed submissions for full clears you publish, whether you share automatically or approve each run. Timer updates and partial reports never include this breakdown. Older runs without spot data keep their summary.

For each drop, the public breakdown shows the item display name, quantity, rarity color and the spot number from the bundled route. Spot numbers follow the preset even if you open chests in a different order. New public totals include only pickups traced to preset spots. Other gains stay in the local report. Older reports may include **Unassigned** items. Attribution is an estimate. A stack that merged with an older drop, was picked up by someone else, or was never visible to your client may be missing from the public breakdown. The tracker cannot reconstruct missing items from an earlier run.

**Custom names can identify you even on an anonymous run.** The same loot setting applies to named and anonymous shares. Leave it off if an item name could reveal your identity. The mod does not upload raw NBT, item models, a full inventory, your exact armor or equipment setup, route coordinates or room split times.

<details>
<summary>See a sample Wither Dungeon loot breakdown</summary>

Open **View run → Loot breakdown** on the tracker. Choose a chest or barrel from **All spots** to see what came from it. In this example, the Nightfall Runes came from Barrel 1, while the gold came from both Barrel 1 and Chest 2.

![Shared Wither Dungeon report showing item quantities, source containers, unassigned crystals and a comparison with the dungeon record.](docs/screenshots/loot-breakdown.png)

</details>

## Pause or end early

Use **Pause / Break** to pause or resume. The local clock and loot recording stop while paused. The leaderboard still measures elapsed server time. Use **End** or **J → End early** to review the attempt, then choose **Confirm end** or **Cancel**. You can also end a paused run. Change either key under **Options → Controls → Key Binds → Loot Compass**.

Confirmed early endings on supported routes with a valid online start and at least one verified pickup send a partial report. Both sharing modes update the community timer. The site shows missing spot numbers without your name, score, coordinates or item list. A chest needs a detected inventory gain associated with its opening. Opening an empty container or checking a box cannot prove loot. A delayed or unrelated inventory change can affect the estimate. A running timer is never extended. Early reports cannot be resumed or published as ranked clears. If no pickups can be confirmed or the run was restored from history, the report stays local.

**Reset** saves the attempt for later and sends no partial report. A missed spot in a partial report describes the runner’s experience. Other players may have visited it since.

## Group existing spots

1. Select the route with **J**. Stand at the door of the room and choose **Advanced → Rooms → + Room**.
2. Enter a name, for example **Catacombs**. The entrance defaults to your position. **Here** refreshes it, or you can type X, Y and Z. Leave **Mode** on **Detailed** for a checklist of barrels and chests.
3. Choose **Create**. If the route already has spots and you are outside recording mode, **Assign spots** opens immediately. To change an existing room later, choose **Rooms → Spots** next to its name.
4. Click a row to select or deselect it. The list starts with the spots closest to the entrance. **By distance** switches to **Route order**. Hover over the checkbox for full coordinates.
5. Choose **Save (n)**. Moving spots out of another room requires confirmation. You can group several rooms on one route and leave other spots on their own.

| Control | What it selects |
| --- | --- |
| **+ Page** | Adds all spots on the current page. **− Page** removes that page from the selection. |
| **Unassigned** | Adds every unassigned spot on the entire route, including other pages. |
| **Clear all** | Clears the selection for this room. Changes take effect when you save. |

Deselected spots that belonged to this room return to the route as individual spots. **Edit → Ungroup → Confirm** removes only the grouping. The spots, positions and individual checkmarks stay on the route. Creating a room saves the entrance separately. Cancelling the selection can leave an empty Detailed room, which navigation skips.

## Record a new route or add to one

1. Press **J → Advanced → + New route** or **+ Route**, enter the route name and choose **Save and record**. For an existing route, pause navigation and select **J → Advanced → Record**.
2. Open barrels and chests. Recording skips Ender chests. Right-click glowstone. Each new spot is saved immediately, even outside a room. The recording panel tracks the number added.
3. At a doorway, press **H**. Your current position becomes the entrance to a new Detailed room. Record the containers and glowstone inside. Press **H** again to end the room. Recording continues for the rest of the route.
4. To add spots to an existing room during recording, use **J → Rooms → REC** on its row. Reopening an unassigned container or right-clicking an unassigned glowstone spot while recording a room adds that spot to the room. Already grouped spots stay where they are.
5. Close the container and press **J → Stop**. Rename a room via **Rooms → Edit**. Use **Start** to begin a manual run, **Resume** to continue, or **New run** after finishing. For Frost, Copper Dungeon and the four chest routes in Chaosphere, open any recorded chest to start. For Pale Cave, walk into the start zone.

The mod looks for a standard chest inventory within about three seconds of clicking a barrel or chest. It records double chests once, regardless of which half you open. Reopening a saved barrel leaves one entry. For a server object that opens a different interface, use **J → Advanced → + Spot**. The client checks synchronized contents and watches for inventory gains. It cannot verify the server’s loot ownership.

Recording and running are separate. Recording adds spots. A run activates markers, completion checks and loot tracking. Changing dimensions during an active run on the same connection ends it early and saves a report for the original route. Only loot from the previous world counts. Pause the run first if you want to resume it later. Death in the same dimension or a disconnect pauses the run. Changing worlds stops recording.

## Move and resize the HUD

In 1.6.11 open **J → Settings → Edit HUD** in a world. The editor uses sample loot and room progress, so you can arrange the display before starting a run. It leaves the game visible and does not pause it.

<p align="center">
  <a href="docs/screenshots/hud-editor.png"><img src="docs/screenshots/hud-editor.png" width="640" alt="The HUD editor with the arrow detached from the target and room panels below a boss bar."></a>
</p>

- Hold the left mouse button anywhere on a panel and drag it. Scroll over it or use **− / +** to scale it from 50% to 200%. Arrow keys move one GUI pixel at a time. Hold **Shift** for steps of ten.
- **Split** lets you move and resize the arrow, target and room breakdown separately. **Group** rejoins them at the arrow. The **Active run** panel always moves independently. Use the leftmost selector to reach overlapping panels, **Quick room** and **Recording**.
- **Move bar** or **T** moves the tools between the top and bottom. **Preview** or **H** hides the controls to check clearance around bars from other mods. You can still drag and scroll over panels. Click without dragging or press **H** again to return.
- **Save** applies the layout across worlds on this device. **Reset** previews the default layout. **Cancel** or **Esc** in the editor discards unsaved changes. HUD changes save separately from report and sharing settings.

Only Loot Compass panels move. World markers stay attached to their blocks. The editor preserves the old HUD preset until you change it.

### Active run

The panel shows the route, completed spots, total spots and elapsed time. It starts at the bottom right above the hotbar and looks for another clear corner if your existing panels occupy that space.

<p align="center">
  <a href="docs/screenshots/active-run.png"><img src="docs/screenshots/active-run.png" width="640" alt="Training Hall with two of six spots visited and the active run panel moved to the upper right."></a>
</p>

Open chat with **T** (or your bound chat key) to free the cursor. With the chat input empty, click **End early** and choose **Confirm end** to finish the run or **Cancel** to keep going. Typing hides the panel. During normal play, left click still controls your character.

## Navigate rooms

<p align="center">
  <a href="docs/screenshots/navigation.png"><img src="docs/screenshots/navigation.png" width="640" alt="In a test room, the 3D arrow points toward Barrel 2, three blocks away. The HUD tracks barrels, chests and glowstone separately."></a>
</p>

- **Detailed** shows the next entrance with the number of spots still missing. Walk into the entrance zone to target the nearest remaining spot inside. The panel shows progress by category. Open a saved barrel or chest to check it off, even if it is empty. The room closes automatically once complete and the container menu is closed.
- **Quick** counts as one goal. Enter the room, loot at your own pace, then press **V** to confirm. A Quick room works even without recorded spots. Switching modes retains the individual spots. **Rooms → Edit → Mark incomplete** reopens a confirmed Quick room.
- **Leaving early** preserves progress and shows how many goals remain. Press **H** to leave the current room manually or to enter the nearest pending room within six blocks. Opening one of a room's saved containers can also activate it.
- **Room boundaries** are estimated from the entrance and recorded positions, with four blocks of horizontal padding and three vertically. An empty Quick room uses sixteen blocks horizontally and six vertically from the entrance. The mod cannot detect dungeon walls. Use **H** if the estimate misses a corridor or an adjacent floor.

The entrance uses a 5×5×3 zone around the block at your feet. On routes with rooms, the arrow follows recording order between rooms, including standalone spots along the way. Each room takes the place of its first recorded spot. Finish the room before moving on. Quick rooms without any recorded spots come last. For example, Wither dungeon starts with Room 1, even when Room 6 is closer. After Room 7, follow Chest 99 and Chests 82–89 to Room 8. Inside a room or on a route without rooms the arrow uses 3D distance. The mod cannot calculate a walking path around walls.

**J → Advanced → Pins • 1** shows only your target through walls. Switch to **Pins • All** to see additional markers, including later entrances when outside rooms. The arrow follows the same order in both modes. Gold marks the selected target, mint marks other points and a checkered flag marks the finish. Markers appear during a run with menus closed and the HUD visible. **Behind** means turn around. A positive Y offset means the target is higher.

## Keys and spot triggers

| Default key | Action |
| --- | --- |
| **Pause / Break** | Pause or resume this attempt. |
| **End** | Review and confirm an early end. |
| **J** | Select a route, check timers or manage your run. In **Advanced**, click the route name to rename or delete it. |
| **H** | Start or end a room while recording. Enter or leave a room during a run. Open Rooms while idle with a selected route. |
| **Unbound** | Add the targeted block or your current position. |
| **V** | Check off the nearest spot within six blocks, enter a nearby room or confirm the active Quick room. |

Rebind keys in Minecraft's controls under **Loot Compass**. If Minecraft saved **N** for **Add the targeted block or current position** before the update, select that binding and press **Esc** to clear it. **Advanced → Spots → Edit HUD** opens the same layout editor. Use the mouse wheel or page buttons for longer lists.

Use **J → Advanced → + Spot** for manual coordinates. Use **…** on a spot to edit its name, location or trigger, or delete it. You can also use its checkbox to correct a Detailed or standalone spot from a distance.

| Trigger | Completion rule |
| --- | --- |
| **Open [O]** | Open the recorded barrel or chest. This is the default for newly recorded containers. |
| **5×5×3 zone [Z]** | Enter within two blocks on X and Z and one on Y, including the boundary. This is the default for recorded glowstone. Walking through is enough. Overlapping zones can complete together. |
| **Right-click [R]** | Right-click the exact saved block. This is useful for glowstone beside a busy path. A reward is not required. |
| **Standard** | Mark manually or enable **Auto** for standalone spots. Standard containers grouped into a Detailed room also count when opened. |

**Auto** is off by default. When enabled, gaining an item can check off a nearby standalone Standard spot within four blocks. Other sources of items can trigger this. Open, zone and right-click triggers work independently of Auto.

## Start, finish and reset

Routes are stored per server or local world and dimension. In 1.6.11, while idle, Loot Compass checks every saved start zone in your current dimension. Arriving inside one also counts. If entrances overlap, the selected route takes priority when it matches. A menu delays the check until you close it. During a run only its own gates apply. Recording disables automatic starts.

1. Choose **J → Advanced → Start / End**. For each optional point, use **Here** or type X, Y and Z, then **Save**. **Delete** clears that row when saved.
2. Walk into the start zone from outside. This starts a **fresh attempt** every time, including when a previous run is paused. Your timer, checklist, warnings, loot and online verification start over. An interrupted attempt goes into History. If you saved the point while inside it, step out and re-enter.
3. If both gates share a block, leave the 5×5×3 zone and return to finish the active run. Closing the report while standing in the zone leaves the run finished. Step out and return once more to start another attempt. On separate gates, entering Start again during a run starts over.
4. After the last spot, follow the flag. On Wither dungeon the finish waits for the chest in its zone. If you reach the finish with missing or unavailable spots, verified pickups can still update the tracker as a partial run without a score. If you find bedrock or an empty container and have no confirmed loot or pickups, returning to the finish ends the attempt as **Already looted**. The report keeps the actual number of spots visited. No score or respawn timer is added. With no finish point, the run finishes about three seconds after the final spot once the container closes.
5. **Pause** preserves progress. To continue, choose **J → Resume**. **Reset** asks for confirmation, archives an unfinished attempt and clears the current checklist, loot and times. It keeps the route, rooms and spots.

## Browse previous runs

Press **J → History** to browse the last ten runs per route, newest first. **All runs** shows saved attempts across dimensions on the same server, including after you return to the lobby. **This route** filters the list. Return to the original route and dimension to resume an interrupted run. Each row shows the local save date and time, duration, completed spots and total items. Mint progress means all goals were completed. Gold means some were left unfinished. The summary counts the runs and items in the list. A dash means the original version did not record time.

Select **Report** beside a run to open its parchment. **Close** or **Esc** returns to the same history page. Use the mouse wheel or page buttons for older runs. Choose **Back** to return to the route. Resetting a run with progress or loot adds it to the list too.

Use **J → History → Resume** to restore an interrupted attempt saved by beta 3 or later. This brings back the checklist, loot, split times and room progress, and saves your current attempt in its place. The restored run stays local. Resume requires the same spots, room grouping and triggers. Completed reports and older reports without saved progress remain read-only.

## Read the parchment report

When the run ends, Loot Compass saves it and posts a local chat message such as **Skeledar • Run finished. [Report]**. Open chat and click **[Report]** to see that specific attempt, even in combat. The link stays available while the report remains in your history during the same connection. It never sends a chat command. You can also use **J → History**. Opening the report does not publish it.

Under **J → Settings**, choose how new reports appear and press **Save choice**.

- **Reports • Safe** opens the parchment once other screens are closed. After a combat signal it waits for eight quiet seconds. If danger returns, an automatically opened parchment closes and remains accessible through the link. Manually opened reports stay open.
- **Reports • Manual** leaves the chat link and history available without opening a screen automatically.
- **Fanfare • On** plays a short original chime when a new full clear opens automatically. Already-looted attempts, early endings and manual views stay silent. Turn the sound off independently of sharing.

Combat signals include combat packets, player attacks, damage, nearby aggressive mobs, visible monsters and approaching projectiles. A custom enemy's target may be unknown to the client. Use Manual to prevent all automatic interruptions. Saving, timer updates and eligible automatic sharing do not wait for the screen.

Multiplayer continues in the background. Click the parchment to skip the animation. Press **Esc**, **Enter** or **Close** to return.

- The first view shows total active time, completed goals and items collected. Quick rooms count once. Use the **arrows beside the title** or **Shift + Left/Right** to see each room's time, progress and items.
- Choose **Route** or press **R** for a chronological list of room entrances, confirmed Quick rooms, spot checkmarks and the finish. **Split** shows elapsed play time since the previous point, **Total** shows time since the start. Use the arrows or wheel to browse. Hover to read long names. Choose **Loot** or press **R** again to return. The list records checkmarks, including zone entries, empty containers and manual checks. It stays on your computer. Older reports have no split times.
- Use the mouse wheel, lower page buttons or arrow keys for the item list. With a single page, Left and Right cycle between the whole run and rooms.
- Open **J → Loot → Report** to revisit a completed run. The arrows beside the date in the Loot tab select up to ten previous runs. Older reports without room data still open as a run summary.
- The timer counts active game ticks. Room loot is attributed to the active room, with about a second of grace after completion for delayed items. Items collected between rooms can appear only in the overall total. Grouping a route later cannot reconstruct historical room loot.

### Custom items and rarity

Reports and room breakdowns list Mythic, Legendary, Epic, Rare, Uncommon and Common items in that order. Ties use descending quantity and then the item name. Recognised English or Czech tier labels take priority, followed by known glow colors and Minecraft rarity.

Minecraft renders the saved item sample, including custom models, colors and enchantment effects. Keep the corresponding resource pack loaded. Hover over the icon for the in-game tooltip. Items recorded before 1.3 may show a basic icon. The glow uses recognizable rarity text in the tooltip, the dominant name color or the game's rarity color. Rarity encoded only in a texture may be missed.

The interface is in English. Existing route and spot names, server-provided names and item text stay as supplied. The game language and resource pack can affect item labels.

### What gets counted

The mod counts positive inventory changes from the start of a run. It ignores initial inventory and slot rearrangements, and waits while a stack is on the cursor. Using or losing items does not subtract from the report. Crafting, trading, retrieving stored items and picking up a dropped stack again can increase the total. The client cannot identify every source. Items differing only in durability, internal IDs or lore may merge. A changing item name can count as a new item.

## Files and rebuilding

Each instance uses its own `mods` and `config` folders. Data lives in `config/lootcompass.json`. A previous save is kept in `config/lootcompass.json.bak`. These files may include server addresses, coordinates and item metadata. Keep them private. Close the game and back up your data before editing it by hand.

To build on Windows, use PowerShell 7, JDK 25 on PATH and a CurseForge profile with the versions listed above. Launch the profile once to populate the local dependencies. Run the command for your loader from the folder containing `build.ps1`. Replace `GateCraft` with your profile folder name and adjust `-MinecraftHome` if your CurseForge installation uses a different location.

```powershell
./build.ps1 -ModLoader fabric -Instance "GateCraft"
./build.ps1 -ModLoader neoforge
./build.ps1 -ModLoader forge
```

For Forge and NeoForge, install the matching client with the official installer first. If the loader uses a separate installation, pass `-LoaderHome` pointing to its folder containing `versions` and `libraries`. Vanilla Minecraft and Java still come from `-MinecraftHome`.

For a CurseForge upload, append `-Distribution curseforge` to each build command. Use only the files under `build/curseforge`. The default GitHub build writes to `build`.

Alternatively, supply `-Ecj C:\path\to\ecj-3.45.0.jar` to use Eclipse Compiler for Java with the CurseForge Java 25 runtime. The script runs the tests and writes the mod JAR to `build`. The script compiles shared code in `src` with one platform adapter in `loaders`. Forge and NeoForge also share `loaders/fml` for update verification. The parchment textures are included. To regenerate them from the project root, run `java art/ScrollArt.java` with JDK 17 or newer.

## Publishing a GitHub release

Maintainers can use `release.ps1` with PowerShell 7, Git and an authenticated GitHub CLI. Update the version in `resources/fabric.mod.json` and both loader TOML files, prepare the release notes, commit the changes and push to `main`. From a clean checkout, run the command below. It checks the remote commit, builds and tests the mod, checks each archive for the matching loader metadata, then publishes one release with all three JARs. Use `-ForgeHome` and `-NeoForgeHome` for separate installations.

```powershell
./release.ps1 -Instance "GateCraft" -NotesFile ./CHANGELOG.md
```
