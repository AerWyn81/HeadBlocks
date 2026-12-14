# Permissions and Commands

## Permissions

| Permission                           | Description                             | Default  |
|--------------------------------------|-----------------------------------------|----------|
| `headblocks.use`                     | Interact with heads and see progress    | everyone |
| `headblocks.commands.top`            | See the leaderboard                     | everyone |
| `headblocks.commands.progress`       | See own progress                        | everyone |
| `headblocks.commands.progress.other` | See another player's progress           | op       |
| `headblocks.area.bypass`             | Bypass hunt area confinement (builders) | op       |
| `headblocks.admin`                   | Access all admin commands               | op       |
| `headblocks.admin.edit`              | Edit an existing hunt with a menu       | op       |

{% hint style="info" %}
`headblocks.area.bypass` was named `headblocks.zone.bypass` before the areas became requirements. The old node still works, so existing permission setups need no change. {% endhint %}

`headblocks.admin` includes `headblocks.admin.edit`. To let an admin use every command except the hunt edit menu, set `headblocks.admin.edit` to false for them.

{% hint style="info" %}
Arguments with `<>` are required and `()` are optional parameters.
{% endhint %}

## Player Commands

### /hb help

Display command help.

|                |                  |
|----------------|------------------|
| **Alias**      | `h`              |
| **Permission** | `headblocks.use` |

### /hb progress

Show heads found for the executing player or another player.

|                  |                                      |
|------------------|--------------------------------------|
| **Alias**        | `p`                                  |
| **Arguments**    | `(player)`                           |
| **Sender**       | Player                               |
| **Permission**   | `headblocks.commands.progress`       |
| **Other player** | `headblocks.commands.progress.other` |

### /hb top

Display leaderboard of heads found.

|                |                           |
|----------------|---------------------------|
| **Alias**      | `t`                       |
| **Arguments**  | `(limit)`                 |
| **Permission** | `headblocks.commands.top` |

### /hb leave

Leave the current timed run, or the hunt area you are confined to.

|                |                  |
|----------------|------------------|
| **Permission** | `headblocks.use` |
| **Sender**     | Player           |

## Admin Commands

All admin commands require `headblocks.admin`.

### /hb give

Opens the catalog to pick the items and the hunt they are linked to (see [Heads, Blocks and Mobs](../configuration/rendering.md#taking-the-items)). With a player name, the catalog opens for that player instead.

|               |            |
|---------------|------------|
| **Alias**     | `g`        |
| **Arguments** | `(player)` |

### /hb remove

Remove head by UUID or remove targeted head.

|               |              |
|---------------|--------------|
| **Arguments** | `(headUUID)` |

### /hb removeAll

Remove all spawned heads.

|               |             |
|---------------|-------------|
| **Arguments** | `--confirm` |

### /hb reset

Reset a player's progress. With `--head` followed by a head name or UUID, only that head is reset; with `--head` and no value, the head you are looking at is reset (in-game only).

|               |                                  |
|---------------|----------------------------------|
| **Arguments** | `<player> (--head (name\|uuid))` |

{% hint style="info" %}
Usable from the console. Only `--head` with no value requires a player, since it targets the block you are looking at.
{% endhint %}

### /hb resetAll

Reset all player progress. With `--head` followed by a head name or UUID, only that head is reset for everyone; with `--head` and no value, the head you are looking at is reset (in-game only).

|               |                                   |
|---------------|-----------------------------------|
| **Arguments** | `--confirm (--head (name\|uuid))` |

{% hint style="info" %}
Usable from the console. Only `--head` with no value requires a player, since it targets the block you are looking at.
{% endhint %}

### /hb list

List all spawned heads (grouped by hunt, filterable).

|               |                   |
|---------------|-------------------|
| **Alias**     | `l`               |
| **Arguments** | `(huntId) (page)` |

### /hb stats

Show heads found by player (grouped by hunt, filterable).

|               |                            |
|---------------|----------------------------|
| **Alias**     | `s`                        |
| **Arguments** | `(player) (huntId) (page)` |

### /hb reload

Reload configuration and language files.

### /hb move

Move targeted HeadBlock to another location.

|               |                        |
|---------------|------------------------|
| **Alias**     | `m`                    |
| **Arguments** | `--confirm / --cancel` |
| **Sender**    | Player                 |

### /hb export

Export database to SQL file with player data.

|               |                                |
|---------------|--------------------------------|
| **Alias**     | `e`                            |
| **Arguments** | `<database> <MySQL or SQLite>` |

### /hb rename

Rename targeted head.

|               |          |
|---------------|----------|
| **Alias**     | `r`      |
| **Arguments** | `(name)` |
| **Sender**    | Player   |

### /hb options

Configure head mechanics via GUI.

|               |                          |
|---------------|--------------------------|
| **Alias**     | `o`                      |
| **Arguments** | `hint / order / rewards` |
| **Sender**    | Player                   |

See [Options GUI](../configuration/options-gui.md) for every clickable element and its click/drop action.

### /hb version

Show current plugin version.

|           |     |
|-----------|-----|
| **Alias** | `v` |

## Spawn Commands

For hunts using the [spawning heads](../configuration/hunts.md#spawning-heads) behavior. The `point` subcommands only exist when the heads are placed on points. All spawn commands require `headblocks.admin`.

### /hb spawn

| Subcommand                              | Action                                                                                                    |
|-----------------------------------------|-----------------------------------------------------------------------------------------------------------|
| `/hb spawn <hunt> point add`            | Add a spot on the block you look at (the head appears on top of it, facing you)                           |
| `/hb spawn <hunt> point remove [index]` | Remove the spot you look at, or the spot with this number                                                 |
| `/hb spawn <hunt> point list`           | List the spots with their number                                                                          |
| `/hb spawn <hunt> point show`           | Highlight the spots with particles for 15 seconds                                                         |
| `/hb spawn <hunt> config`               | Open the [configuration menu](../configuration/behaviors-gui.md#spawning-heads-configuration) of the hunt |
| `/hb spawn <hunt> config --confirm`     | Apply the settings saved from the menu that place the heads per player again (their progress is lost)     |
| `/hb spawn <hunt> add [n]`              | Make `n` extra heads appear now (1 by default). They are not replaced once found                          |
| `/hb spawn <hunt> heads`                | List the heads currently present, click one to teleport to it                                             |
| `/hb spawn <hunt> reroll [reset]`       | Draw all heads again, and reset the progress of every player with `reset`                                 |
| `/hb spawn <hunt> clear`                | Remove the heads currently present. They come back with the next draw                                     |

With [heads per player](../configuration/hunts.md#heads-per-player), these commands act on the pool: `add` places more heads in it, `heads` lists it, `reroll` replaces it with a new one (the progress on the old heads is lost) and `clear` removes it until the next start or `reroll`.

## Hunt Commands

All hunt commands require `headblocks.admin`.

### /hb hunt create

Create a new hunt (alphanumeric + hyphens only). Omit the name and the hunt is named with the lowest free number (`1`, then `2`, `3`, ...).

With a [preset](presets.md), the hunt is created from it right away and selected. Without one, players get the [Behavior GUI](../configuration/behaviors-gui.md).

|               |                   |
|---------------|-------------------|
| **Arguments** | `[name] [preset]` |

### /hb hunt place

Place `count` copies of the head held in hand at random spots of the hunt's [area](../configuration/hunts.md#area). Hold a head taken from `/hb give`, any content works except item frames. The heads are placed one per tick, a message tells how many could be placed.

|               |                                                                  |
|---------------|------------------------------------------------------------------|
| **Arguments** | `<hunt> <count> [surface\|anywhere] [on:<blocks>\|not:<blocks>]` |

- `surface` (default): on top of the ground. `anywhere`: at any height of the area, caves included.
- `on:STONE,GRASS_BLOCK`: only on these blocks. `not:SAND,WATER`: never on these blocks.
- Not available for hunts with spawning heads, which place their heads themselves.

```
/hb hunt place christmas 150 on:SNOW_BLOCK,GRASS_BLOCK
```

### /hb hunt delete

Delete a hunt. Default: removes heads from world and resets progress. With `--keepHeads`: moves heads and progress to fallback hunt.

|               |                                              |
|---------------|----------------------------------------------|
| **Arguments** | `<name> --confirm [--keepHeads] [--fallback <hunt>]` |

{% hint style="warning" %}
The default hunt cannot be deleted.
{% endhint %}

### /hb hunt enable

Set a hunt state to ACTIVE.

|               |          |
|---------------|----------|
| **Arguments** | `<name>` |

### /hb hunt disable

Set a hunt state to INACTIVE.

|               |          |
|---------------|----------|
| **Arguments** | `<name>` |

### /hb hunt edit

Open the menu to edit an existing hunt: general settings, behaviors, requirements and every setting of the hunt file. Changes apply without `/hb reload`. See [Hunt Edit GUI](../configuration/hunt-edit-gui.md).

|                |                                                |
|----------------|------------------------------------------------|
| **Arguments**  | `<name>`                                       |
| **Sender**     | Player                                         |
| **Permission** | `headblocks.admin` and `headblocks.admin.edit` |

{% hint style="warning" %}
The menu writes the hunt file from what the server has in memory. If you edited a hunt file by hand, run `/hb reload` before opening the menu, or your changes are overwritten. Hunt files are local to each server: on a network, a change made with the menu only affects the server where it was made.
{% endhint %}

### /hb hunt list

List all hunts with state and head count. With `headblocks.admin.edit`, click a line to open the edit menu of that hunt.

### /hb hunt info

Show detailed hunt info (state, priority, behaviors, heads, players).

|               |          |
|---------------|----------|
| **Arguments** | `<name>` |

### /hb hunt select

Set the active hunt for head placement. No argument resets to "default". Heads taken from the catalog with a hunt linked ignore the selection.

|               |          |
|---------------|----------|
| **Arguments** | `(name)` |
| **Sender**    | Player   |

### /hb hunt active

Display your currently selected hunt.

|            |        |
|------------|--------|
| **Sender** | Player |

### /hb hunt set

Reassign the targeted head to the specified hunt.

|               |          |
|---------------|----------|
| **Arguments** | `<name>` |
| **Sender**    | Player   |

### /hb hunt assign

Mass-assign heads to a hunt.

|               |                        |
|---------------|------------------------|
| **Arguments** | `<name> <all\|radius> (N)` |

### /hb hunt transfer

Transfer a specific head (by UUID) to a different hunt.

|               |                |
|---------------|----------------|
| **Arguments** | `<uuid> <name>` |

### /hb hunt progress

Show progression for a specific hunt.

|               |                    |
|---------------|--------------------|
| **Arguments** | `<name> (player)`  |

### /hb hunt top

Show leaderboard for a specific hunt. For a spawn hunt with `scoring: POINTS`, players are ranked by their points.

|               |                   |
|---------------|-------------------|
| **Arguments** | `<name> (limit)`  |

### /hb hunt reset

Reset a player's progress in a specific hunt.

|               |                    |
|---------------|--------------------|
| **Arguments** | `<name> <player>`  |

### /hb hunt rendering

Show or change how the heads of a hunt are rendered. Changing it converts the heads already placed (see [Heads, Blocks and Mobs](../configuration/rendering.md#changing-the-mode-of-an-existing-hunt)).

|               |                           |
|---------------|---------------------------|
| **Arguments** | `<name> (block\|display)` |

### /hb hunt schedule

Manage the scheduled behavior of a hunt. Supports three scheduling modes: **range** (date bounds), **slots** (weekly time windows), and **recurring** (yearly/monthly/weekly cycles).

|               |                             |
|---------------|-----------------------------|
| **Arguments** | `<name> <action> (args...)` |

**Sub-actions:**

| Action        | Arguments                   | Description                                                |
|---------------|-----------------------------|------------------------------------------------------------|
| `start`       | `<MM/dd/yyyy> (HH:mm)`      | Set the range start date (time defaults to 00:00)          |
| `end`         | `<MM/dd/yyyy> (HH:mm)`      | Set the range end date (time defaults to 00:00)            |
| `clear`       | `(start\|end)`              | Remove the schedule entirely, or only the start/end        |
| `mode`        | `<range\|slots\|recurring>` | Switch the scheduling mode (resets mode config)            |
| `addslot`     | `<DAYS> <from> <to>`        | Add a time slot (e.g., `MON,WED,FRI 14:00 18:00`)          |
| `removeslot`  | `<index>`                   | Remove a time slot by its 1-based index                    |
| `every`       | `<year\|month\|week>`       | Set the recurrence unit (recurring mode)                   |
| `startref`    | `<ref>`                     | Set the start reference (`MM/dd`, day number, or day name) |
| `duration`    | `<duration>`                | Set the duration (`31d`, `2w`, `48h`)                      |
| `activefrom`  | `<MM/dd/yyyy>`              | Set the active-from bound (slots mode)                     |
| `activeuntil` | `<MM/dd/yyyy>`              | Set the active-until bound (slots mode)                    |
| `info`        |                             | Display the current schedule configuration                 |

**Examples:**

```
# Range mode (default)
/hb hunt schedule christmas start 12/01/2025
/hb hunt schedule christmas end 12/31/2025 23:59
/hb hunt schedule christmas clear
/hb hunt schedule christmas clear start

# Slots mode
/hb hunt schedule weekend mode slots
/hb hunt schedule weekend addslot SAT,SUN 10:00 20:00
/hb hunt schedule weekend addslot MON,WED,FRI 14:00 18:00
/hb hunt schedule weekend activefrom 03/01/2026
/hb hunt schedule weekend activeuntil 06/30/2026
/hb hunt schedule weekend removeslot 1
/hb hunt schedule weekend info

# Recurring mode
/hb hunt schedule xmas mode recurring
/hb hunt schedule xmas every year
/hb hunt schedule xmas startref 12/01
/hb hunt schedule xmas duration 31d
/hb hunt schedule xmas addslot SAT,SUN 14:00 18:00
/hb hunt schedule xmas info
```
