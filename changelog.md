# HeadBlocks v3.6.0

## What's New

### ✨ New Features

- **Spawning heads hunts**: heads appear a few at a time, disappear for everybody once found and reappear elsewhere. Players race to the goal. See the [documentation](https://aerwyn81.gitbook.io/headblocks) (Hunt Files, Spawning heads).
  - Number of heads present at once, goal per player, optional limit of total spawns.
  - Ends per player, or the first player to the goal wins (`FIRST_WINS`).
  - Respawn instantly or after a random delay, redraw at an interval (optionally as a new round), on start or on demand.
  - Heads appear on spots placed in game, or anywhere in the hunt's area (cuboid or WorldGuard region), on the surface or in caves, with allowed or forbidden blocks.
  - Spawned heads survive restarts and reloads.
- **Spawn templates**, picked by weight, each with:
  - its own content (head, block, item, mob, other plugins) and rewards, or one random reward, with a chance to carry rewards at all;
  - a score in **points**, shown in `/hb hunt top`, `/hb progress` and placeholders;
  - **traps**: the head breaks without counting, runs commands and moves elsewhere;
  - its own **particles**.
- **Spawn options**: progress reset when the hunt is enabled again, broadcast on spawn, log file (`spawns/<hunt>.log`), admin debug traces.
- **Spawning heads menu** in the behavior menu to configure all of the above.
- **`/hb spawn <hunt>`**: `point add|remove|list|show`, `config`, `add [n]`, `heads`, `reroll [reset]`, `clear`.
- **Placeholders**: `%headblocks_hunt_<hunt>_spawned%`, `_active%`, `_score%` (with `_formatted`), `_scoreposition%` and `_scoretop_<pos>_<name|score>%`.
- **MythicCrucible** support (5.13.1+): custom items (`mythiccrucible:<id>`) and furniture, with its barriers and lights.

### 🚀 Improvements

- Progress, timed runs, areas, the previous hunt requirement and per-hunt placeholders count the heads to find, which is the goal for a spawn hunt.
- Spawned heads are protected from `rename`, `move`, hunt transfer and per-head rewards. An admin breaking one makes it appear elsewhere.
- `/hb list` shows the number of heads in its title (`Chat.ListTitle`).
- Hunt, spawn and schedule messages show the hunt name next to its id (new `%displayName%` placeholder). Custom language files keep working.

### 🐛 Bug Fixes

- `%headblocks_current%`, `%headblocks_left%` and `%current%` only count placed heads, like `%headblocks_max%`.
- A database created before version 4 skipped a migration step.
- A player's progress cache could be incomplete after finding a head.
- A message missing from a custom language file showed its key instead of the English text.
- After `/hb reload`, earlier heads were missing from `/hb stats` and the total placeholders until a restart.
- A head placed or removed right before a stop could be missing from its hunt file.
- The last head of a repeatable timed run showed `0/N` instead of `N/N`. A `FIRST_WINS` winner is now announced after the winning head's message.
- A timed run that ran out of time could send the player back onto the start plate and restart right away.
- `/hb reset` and `/hb resetAll` only applied after a restart.
- `/hb reload` reset the hunt selected with `/hb hunt select` to `default`. The selection is now kept, and the admin is told if its hunt no longer exists.
- Folia: stopping the server raised an error on holograms and skipped the rest of the plugin shutdown.
- Folia: `/hb reload` from the console failed on holograms in other regions.

### ⚠️ Breaking Changes

- The database is migrated to version 7 on first start. SQLite databases are backed up first.
- A hunt cannot combine the ordered behavior with spawning heads: the ordered behavior is ignored.

---

Thank you for using HeadBlocks ❤️

If you find a bug or have a question, don't hesitate to :

- open an issue in [**Github**](https://github.com/AerWyn81/HeadBlocks/issues)
- or in the [**Discord**](https://discord.gg/f3d848XsQt)
- or in the [**Spigot discussion**](https://www.spigotmc.org/threads/headblocks-christmas-event-1-20-easter-eggs-multi-server-support-fully-translatable-free.533826/)
