# Presets

A preset is a ready-made hunt for a common use case. Create a hunt from one, place the heads, and adjust the texts: everything else is already set.

```
/hb hunt create <name> <preset>
```

The new hunt is selected right away, so the heads you place next go into it. Without a preset, `/hb hunt create <name>` opens the [Behavior GUI](../configuration/behaviors-gui.md) as usual.

In game, picking a preset from the **Behaviors** menu does not create the hunt yet: it fills the menu with the behaviors and settings of the preset. **Validate** then opens the menus that need something from you, filled with the values of the preset: the Spawning heads menu, the Timed menu to place the start plate, the Scheduled menu with the dates of the preset, and the Requirements menu when the heads are placed in an area. Change anything on the way, the hunt is created at the end.

## Bundled presets

| Preset      | Icon           | Use case                                                                                    |
|-------------|----------------|---------------------------------------------------------------------------------------------|
| `lobby`     | Beacon         | Heads hidden around the spawn, spinning, action bar hint, rewards at 5, 10 and 20           |
| `trail`     | Compass        | Heads to find in a set order, the action bar points to the next one                         |
| `speedrun`  | Clock          | A timed run started on a pressure plate, 5 minutes to find every head                       |
| `easter`    | Egg            | Eggs appear 3 at a time on your spots for everyone, rotten eggs break, a rare dragon egg    |
| `halloween` | Jack o'Lantern | Pumpkins to find, open every year from October 24 to November 7                             |
| `christmas` | Snowball       | Every December, each player has their own gifts in an area, revealed up close, Jingle Bells |

In the Behaviors menu, the preset picker shows the name and the description of each preset.

### lobby

1. `/hb hunt create spawn lobby`
2. Place the heads. They spin, and the action bar warns a player 12 blocks away.
3. Adjust the texts and the [tiered rewards](../configuration/rewards.md) in `hunts/spawn.yml`, then `/hb reload`.

### trail

1. `/hb hunt create path trail`
2. Place the heads, then set their order with `/hb options order`.
3. Adjust the texts in `hunts/path.yml`, then `/hb reload`.

### speedrun

1. `/hb hunt create run speedrun`
2. Set the start plate: pick the preset from the Behaviors menu, the Timed menu opened by Validate places it in game. From the console, put its position under `behaviors.timed.startPlate` (`world`, `x`, `y`, `z`) in `hunts/run.yml` and `/hb reload`.
3. Place the heads. Change `limitSeconds` (300 by default) to fit the course.

### easter

[Spawning heads](../configuration/hunts.md#spawning-heads) shared by every player: eggs appear 3 at a time, a found egg reappears elsewhere 5 to 20 seconds later, and the first player to find an egg takes it.

1. `/hb hunt create eggs easter`
2. Stand on each spot and run `/hb spawn eggs point add`, 20 spots or more.
3. `/hb spawn eggs reroll` draws the first eggs.
4. Tune the eggs with `/hb spawn eggs config`: the rotten egg (a trap that gives nausea) and the dragon egg (rare, with rewards) are templates.

Easter moves every year: add a [scheduled](../configuration/hunts.md#scheduled) range with this year's dates if the hunt should close by itself.

### halloween

1. `/hb hunt create pumpkins halloween`
2. Take a pumpkin from `/hb give` and place the pumpkins, or give the hunt an [area](../configuration/hunts.md#area) and scatter them with `/hb hunt place pumpkins 30` while holding one.
3. The hunt opens every year on October 24 for 15 days, see the [recurring schedule](../configuration/hunts.md#recurring-mode).

### christmas

The event style seen on many servers: gifts float in an area, each player has their own ones to find, a gift only appears when the player comes close, an action bar warns them a few blocks before, and finding one plays a short tune.

1. Create the hunt with its area:
    - from the Behaviors menu: `/hb hunt create christmas`, pick the `christmas` preset and validate. After the Spawning heads menu, the Requirements menu asks for the **Area** (turn *block exit* off so players are free to leave);
    - from the console: `/hb hunt create christmas christmas`, add the area under `requirements` in `hunts/christmas.yml`, then `/hb reload`.
2. 60 gifts are placed in the area and each player draws their own 20, see [heads per player](../configuration/hunts.md#heads-per-player). `/hb spawn christmas reroll` places a new pool.
3. The hunt opens every year on December 1 for 31 days.

What it sets:

```yaml
behaviors:
  scheduled: {mode: recurring, every: year, startRef: '12/01', duration: '31d'}
  spawn:
    placement: AREA
    perPlayer: true        # each player has their own gifts
    pool: 60               # gifts placed in the area
    goal: 20               # gifts each player draws and must find
    templates: { ... }     # red, green and snow gifts
config:
  rendering:
    mode: DISPLAY          # floating gifts
    revealDistance: 4      # a gift appears 4 blocks away
  hints:
    mode: ACTIONBAR        # every gift gives an action bar hint
    distance: 10
    message: '%prefix% &bA gift is close! &7(%arrow%)'
  headClick:
    melody: [ ... ]        # a short Jingle Bells
```

## Your own presets

Presets are the files of the `plugins/HeadBlocks/presets/` folder. A preset is a [hunt file](../configuration/hunts.md) without `id`, `displayName`, `state` and `locations` (they are ignored if present): copy a hunt file you like there, remove its heads, and it becomes a preset named after the file.

A preset can name and describe itself in the picker with `preset.name` and a `preset.description` list, removed from the hunt it creates. Without a name, the file name is shown with a capital letter:

```yaml
preset:
  name: 'Lobby heads'
  description:
    - "Heads hidden around the spawn"
    - "Rewards at 5, 10 and 20 heads found"
```

The bundled presets are written to the folder when they are missing: edit them freely, they are never overwritten. Delete one to get it back as shipped on the next start or `/hb reload`.
