# Hunt Edit GUI

**`/hb hunt edit <hunt>`** opens the menu to change an existing hunt. It needs the `headblocks.admin.edit` permission, which `headblocks.admin` includes. With that permission, the lines of `/hb hunt list` are clickable and open the same menu.

Every change applies at once, without `/hb reload`: holograms are rebuilt, floating heads are redrawn, and online players see the found heads hidden or shown again.

Simple settings are saved on click. Forms that configure a whole behavior or the requirements are saved with their **Validate** button.

{% hint style="warning" %}
The menu writes the hunt file from what the server has in memory. After editing a hunt file by hand, run `/hb reload` before opening the menu, or your changes are overwritten. Hunt files are local to each server: on a network, a change made with the menu only affects the server where it was made.
{% endhint %}

If the hunt is deleted while the menu is open, nothing is saved and a message says so. A disabled hunt stays editable, so you can enable it again from the General menu.

## Main menu

| Element          | Icon       | Action                                                     |
|------------------|------------|------------------------------------------------------------|
| **Summary**      | Hunt icon  | Id, state and head count                                   |
| **General**      | Name Tag   | LEFT CLICK → display name, icon, priority and state        |
| **Behaviors**    | Repeater   | LEFT CLICK → add, configure or remove behaviors            |
| **Requirements** | Book       | LEFT CLICK → the [Requirements](behaviors-gui.md) menu     |
| **Click**        | Golden Hoe | LEFT CLICK → messages, title, sounds, firework, particles  |
| **Rewards**      | Diamond    | LEFT CLICK → commands, their options and tiered rewards    |
| **Display**      | Item Frame | LEFT CLICK → rendering, holograms, particles, progress bar |
| **Hints**        | Spyglass   | LEFT CLICK → hint distance, frequency, mode and sound      |

## General

| Element          | Action                                                                |
|------------------|-----------------------------------------------------------------------|
| **Display name** | LEFT CLICK → type the new name in the chat (color codes allowed)      |
| **Icon**         | LEFT CLICK → use the item in your hand                                |
| **Priority**     | LEFT CLICK +1 · RIGHT CLICK -1 · with SHIFT ±10                       |
| **State**        | LEFT CLICK → active or inactive, like `/hb hunt enable` and `disable` |

Each change is saved at once.

The hunt id never changes, the `default` hunt included.

## Behaviors

| Input                   | On a behavior the hunt does not have | On a behavior the hunt has |
|-------------------------|--------------------------------------|----------------------------|
| **LEFT CLICK**          | Adds it                              | Opens its configuration    |
| **SHIFT + RIGHT CLICK** | —                                    | Removes it                 |

- Scheduled, Timed and Spawning heads open their configuration menu, filled with the values of the hunt. Adding Ordered opens the Order menu of the hunt, to set the order of the heads already placed.
- Removing Ordered, Timed or Spawning heads asks for a confirmation and **resets the progress of every player in the hunt**. Running timed runs stop, the start plate is removed, and spawned heads are removed. Removing Scheduled keeps the progress.
- Ordered and Spawning heads cannot be combined: remove one before adding the other.
- Spawning heads place their own heads: they can only be added to a hunt that has no head yet.

## Requirements

The same menu as at creation, filled with the requirements of the hunt. Changing the area checks again the heads and spawn points outside of it: if some are, the area is disabled and the message tells you why, as at startup.

## Click, Rewards, Display and Hints

Each item is one setting of the [hunt file](hunts.md), grouped by theme on one row each. Its name shows the current value, and it glows when the hunt has its own value. Its lore says where the value comes from:

- **Inherited from config.yml**: the hunt has no value of its own and follows `config.yml`.
- **Set for this hunt**: the hunt overrides `config.yml`.

| Kind of setting         | Input                                                                                                  |
|-------------------------|--------------------------------------------------------------------------------------------------------|
| On / off                | LEFT CLICK → toggle                                                                                    |
| Number                  | LEFT CLICK + · RIGHT CLICK - · with SHIFT a bigger step                                                |
| Text, sound, particle   | LEFT CLICK → type the value in the chat (`none` for no sound)                                          |
| Colors                  | LEFT CLICK → type `r,g,b` colors separated by spaces, e.g. `255,0,0 0,0,255`                           |
| List of lines           | LEFT CLICK → type a line to add · RIGHT CLICK → remove the last line · SHIFT + LEFT CLICK → empty list |
| Choice                  | LEFT CLICK → next value                                                                                |
| Any setting of the hunt | **Drop key (Q)** → go back to `config.yml`                                                             |

Only the settings that matter for the hunt are shown: scale, glow and reveal distance need the DISPLAY rendering, the lines of an option appear once it is on, the advanced hologram lines need the ADVANCED hologram type. Hide found heads is locked on for spawning heads given to each player.

Sounds, particles and colors are checked when typed: an unknown name is refused with a message.

An empty list is kept as a value of the hunt: a hunt with no commands while `config.yml` has some is written `commands: []`. Going back to `config.yml` removes the key from the hunt file.

- **Rendering** asks for a confirmation, then converts every head already placed in the hunt, like `/hb hunt rendering`.
- **Tiered rewards** (Rewards page) opens a menu listing the tiers. Add a tier by typing its number of heads in the chat, click a tier to edit its messages, commands, broadcast, free slots and random command, SHIFT + RIGHT CLICK to remove it. Each change is saved at once. Removing every tier goes back to the tiers of `config.yml`.
