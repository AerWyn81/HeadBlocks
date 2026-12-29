# HeadBlocks v3.7.1

## What's New

### ✨ New Features

- **Presets**: ready-made hunts (`lobby`, `trail`, `speedrun`, `easter`, `halloween`, `christmas`) from `/hb hunt create <name> <preset>` or the picker of the Behaviors menu. Your own go in `plugins/HeadBlocks/presets/`.
- **Heads per player** for spawning heads: a pool is placed once and each player gets their own heads from it.
- **Reveal distance**: heads rendered as entities only appear when the player comes close.
- **Melody**: a short tune played when a head is found.
- **`/hb hunt place <hunt> <count>`**: scatters the head held in hand at random spots of the hunt's area.

### 🚀 Improvements

- Added support for Paper 26.4.1.
- **Spin is now set per hunt**. On the first start, the former settings of `config.yml` are copied to every hunt: a server that had spin enabled keeps it.
- Behaviors menu: a new **Settings** menu (spin, reveal distance, hint distance, melody speed).
- Spawning heads menu: a **Mode** switches between shared heads and heads per player.
- Hint message and hint mode can be set per hunt.
- Hunt files are written in the background: placing or removing many heads no longer lags the server.

### 🐛 Bug Fixes

- On Paper 26.3, closing a menu while editing an area raised an error and could leave the area editor stuck.
- The hunt selected after creating a hunt showed `%displayName%` instead of its name.
- A head spawned in an area could appear on top of another head.
- Some French messages were missing.
- A hunt enabling holograms showed none when they were disabled in `config.yml`, and ADVANCED holograms ignored the settings of their hunt.
- Two `/hb reload` in a row could disable the storage until the next reload.

Everything is detailed in the [documentation](https://aerwyn81.gitbook.io/headblocks).

---

Thank you for using HeadBlocks ❤️

If you find a bug or have a question, don't hesitate to :

- open an issue in [**Github**](https://github.com/AerWyn81/HeadBlocks/issues)
- or in the [**Discord**](https://discord.gg/f3d848XsQt)
- or in the [**Spigot discussion**](https://www.spigotmc.org/threads/headblocks-christmas-event-1-20-easter-eggs-multi-server-support-fully-translatable-free.533826/)
