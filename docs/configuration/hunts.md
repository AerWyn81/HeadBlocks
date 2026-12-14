# Hunt Files

Each hunt is stored as a separate YAML file in the `plugins/HeadBlocks/hunts/` directory. On first start, a `default.yml` file is generated for the default hunt. A setting a hunt file leaves out follows `config.yml`.

## File Structure

```
plugins/HeadBlocks/
  hunts/
    default.yml
    christmas.yml
    halloween.yml
    ...
```

Each file defines one hunt. The filename must match the hunt ID (e.g., `christmas.yml` for hunt ID `christmas`).

## Full Example

```yaml
id: christmas
displayName: "Christmas Hunt"
state: ACTIVE
priority: 1
icon: PLAYER_HEAD

behaviors:
  scheduled:
    start:
      date: "12/01/2026"
      time: "00:00"
    end:
      date: "12/31/2026"
      time: "23:59"

requirements:
  mode: ALL
  list:
    '0':
      type: permission
      permission: headblocks.christmas

config:
  headClick:
    messages:
      - "&aYou found a Christmas head!"
      - "&7Progress: %progress% &e%current%&7/&e%max%"
    title:
      enabled: true
      firstLine: "&c&lChristmas Hunt"
      subTitle: "&aHead found!"
      fadeIn: 10
      stay: 40
      fadeOut: 10
    sound:
      found: block_note_block_bell
      alreadyOwn: block_note_block_didgeridoo
    firework:
      enabled: true
    commands:
      - "give %player% diamond"
    eject:
      enabled: false
      power: 1

  holograms:
    found:
      enabled: true
      lines:
        - "&a&lFound"
    notFound:
      enabled: true
      lines:
        - "&c&lNot found"

  hints:
    distance: 20
    frequency: 15

  spin:
    enabled: true
    speed: 20
    linked: true

  rendering:
    mode: DISPLAY
    scale: 1.5
    glow: true

  particles:
    found:
      enabled: false
      type: REDSTONE
      amount: 1
    notFound:
      enabled: true
      type: REDSTONE
      amount: 1

  tieredRewards:
    5:
      messages:
        - "%prefix% &aYou found &e5 &aChristmas heads!"
      commands:
        - "give %player% diamond 5"
    10:
      messages:
        - "%prefix% &6%player% &afound all &e10 &aChristmas heads!"
      commands:
        - "give %player% diamond 10"
      broadcast:
        - "%prefix% &6%player% &acompleted the Christmas Hunt!"
```

## Hunt Identity

| Field         | Description                                                      | Required |
|---------------|------------------------------------------------------------------|----------|
| `id`          | Unique identifier (lowercase, alphanumeric + hyphens)            | Yes      |
| `displayName` | Name shown to players in messages and GUIs                       | Yes      |
| `state`       | Hunt state: `ACTIVE`, `INACTIVE`, or `ARCHIVED`                  | Yes      |
| `priority`    | Integer priority for display conflicts (lower = higher priority) | Yes      |
| `icon`        | Material type for GUIs (default: `PLAYER_HEAD`)                  | No       |

## States

| State        | Description                                                                                |
|--------------|--------------------------------------------------------------------------------------------|
| **ACTIVE**   | Players can interact with the hunt's heads. Holograms, particles, and hints are displayed. |
| **INACTIVE** | Players cannot interact with heads. Display elements are suppressed.                       |
| **ARCHIVED** | Preserved but not active. Functionally similar to INACTIVE.                                |

Use `/hb hunt enable <name>` and `/hb hunt disable <name>` to change state at runtime.

## Behaviors

Behaviors control how players can interact with a hunt's heads. They are evaluated as a chain — if any behavior denies a click, the entire chain denies it.

Behaviors are normally selected and configured through the in-game menus opened by `/hb hunt create` — see the [Behavior GUI](behaviors-gui.md) for every clickable element. The YAML below is the on-disk result you can also edit by hand.

Behaviors describe *how the hunt plays*; the conditions a player must meet to claim a head live in [Requirements](#requirements) instead.

### Free

No constraints. Players can click heads at any time. This is the default behavior.

```yaml
behaviors:
  free:
```

### Ordered

Players must find heads in a specific order. Configure the order via `/hb options order`.

```yaml
behaviors:
  ordered:
```

- Heads with `orderIndex <= 0` are always clickable
- Clicking a head while lower-order heads are unfound shows the `Messages.OrderClickError` message

### Scheduled

The scheduled behavior restricts when a hunt is active. It supports three modes: **range**, **slots**, and **recurring
**.

#### Range mode

Active between specific start and end dates. This is the default mode and is backward compatible with existing
configurations.

```yaml
behaviors:
  scheduled:
    mode: range          # optional, defaults to "range" if omitted
    start:
      date: "12/01/2026"
      time: "00:00"      # optional, defaults to 00:00
    end:
      date: "12/31/2026"
      time: "23:59"      # optional, defaults to 00:00
```

- **date**: required, format `MM/dd/yyyy`
- **time**: optional, format `HH:mm` — if omitted, defaults to `00:00`
- Both `start` and `end` are optional — omit one to leave that bound open

You can optionally add **time slots** to a range to restrict activity to specific hours on certain days:

```yaml
behaviors:
  scheduled:
    mode: range
    start:
      date: "03/01/2026"
    end:
      date: "03/31/2026"
    slots:
      - days: [ SATURDAY, SUNDAY ]
        from: "14:00"
        to: "18:00"
```

This means the hunt is only active on weekends between 2pm and 6pm during March 2026.

#### Slots mode

Active during recurring weekly time windows. No start/end date by default, but you can optionally bound it with
`activeFrom` / `activeUntil`.

```yaml
behaviors:
  scheduled:
    mode: slots
    slots:
      - days: [ MONDAY, WEDNESDAY, FRIDAY ]
        from: "14:00"
        to: "18:00"
      - days: [ SATURDAY, SUNDAY ]
        from: "10:00"
        to: "20:00"
    activeFrom:
      date: "03/01/2026"    # optional
    activeUntil:
      date: "06/30/2026"    # optional
```

- **slots**: list of time windows with `days` (list of day names), `from` and `to` (format `HH:mm`)
- **activeFrom** / **activeUntil**: optional date bounds (format `MM/dd/yyyy`)

#### Recurring mode

The hunt automatically recurs on a yearly, monthly, or weekly cycle.

```yaml
behaviors:
  scheduled:
    mode: recurring
    every: year            # year, month, or week
    startRef: "12/01"      # MM/dd for year, day number for month, day name for week
    duration: "31d"        # supports d (days), w (weeks), h (hours)
```

**Examples:**

| Use case                   | `every` | `startRef` | `duration` |
|----------------------------|---------|------------|------------|
| Christmas event (Dec 1-31) | `year`  | `12/01`    | `31d`      |
| First 3 days of each month | `month` | `1`        | `3d`       |
| Every weekend (Sat-Sun)    | `week`  | `SATURDAY` | `2d`       |

Recurring mode also supports optional `slots` for further restricting activity hours within the active period:

```yaml
behaviors:
  scheduled:
    mode: recurring
    every: year
    startRef: "12/01"
    duration: "31d"
    slots:
      - days: [ SATURDAY, SUNDAY ]
        from: "14:00"
        to: "18:00"
```

{% hint style="info" %}
Duration can span across boundaries (e.g., a yearly recurrence starting December 15 with `30d` duration will extend into
January).
{% endhint %}

### Timed

Players race against the clock. A pressure plate starts the timer.

```yaml
behaviors:
  timed:
    startPlate:
      world: default
      x: 100
      y: 64
      z: 200
    repeatable: true
```

- **startPlate**: location of the pressure plate that starts the timed run
- **repeatable**: if `true`, players can replay after completion (progress is reset)
- Players can leave a run with `/hb leave`

### Spawning heads

Heads appear a few at a time, on spots you define or anywhere in the hunt's area. When someone finds one, it disappears for everybody and a new one appears elsewhere. Every player collects heads until they reach the goal.

```yaml
behaviors:
  spawn:
    placement: POINTS
    points:
      - {world: world, x: 10, y: 64, z: 10}
      - {world: world, x: 20, y: 64, z: 15, yaw: 90}
      - {world: world, x: 30, y: 65, z: -5}
    active: 2
    goal: 5
    maxTotalSpawns: -1
    completion: PER_PLAYER
    afterGoal: DENY
    announce: false
    log: false
    debug: false
    scoring: HEADS
    resetOnActivate: false
    respawn:
      onFind:
        enabled: true
        delay: {min: 0, max: 0}
      interval:
        enabled: false
        seconds: 3600
        resetProgress: false
      onStart: true
    templates:
      gold:
        name: "Golden head"
        weight: 1
        content: {kind: HEAD, value: "<texture>"}
        points: 5
        rewards:
          - {type: COMMAND, value: "give %player% diamond 1"}
          - {type: COMMAND, value: "give %player% emerald 3"}
        randomReward: true
        rewardChance: 50
        particle: {name: DUST, amount: 5, colors: ["255,215,0"]}
      basic:
        weight: 10
        content: {kind: HEAD, value: "<texture>"}
      trap:
        weight: 2
        content: {kind: HEAD, value: "<texture>"}
        trap:
          chance: 100
          commands:
            - "effect give %player% minecraft:slowness 5"
```

- **placement**: `POINTS` (heads appear on `points`) or `AREA` (heads appear anywhere in the hunt's [area](#area), see [Placement in the area](#placement-in-the-area))
- **points**: the spots where heads can appear with `POINTS`. Add them in game with [`/hb spawn <hunt> point add`](../getting-started/commands.md#hb-spawn) rather than by hand
- **active**: heads present at the same time
- **goal**: heads a player must find to complete the hunt. Progress, placeholders, timed runs and areas use this number instead of the number of placed heads
- **maxTotalSpawns**: total heads that can appear, `-1` for no limit
- **completion**: `PER_PLAYER` (everyone plays until their own goal) or `FIRST_WINS` (the first player to reach the goal wins, the hunt is closed and its heads removed)
- **afterGoal**: `DENY` (a player who reached the goal cannot click anymore) or `CONTINUE` (they keep finding heads)
- **announce**: broadcast a message when heads appear (`Messages.SpawnHeadAppeared` / `SpawnHeadsAppeared`)
- **log**: write every spawn, find and trap to `spawns/<hunt>.log`
- **debug**: tell admins (`headblocks.admin`) where each head appeared, with a clickable teleport, and print it in the console
- **scoring**: `HEADS` (the top counts found heads) or `POINTS` (the top sums the `points` of the found heads, see `%headblocks_hunt_<hunt>_score%`)
- **resetOnActivate**: every time the hunt is enabled again, the progress of every player is reset. Useful with `FIRST_WINS` to start a new round after a winner closed the hunt. Off by default
- **respawn.onFind**: a found head reappears elsewhere after a random delay between `min` and `max` seconds (`0` is instant)
- **respawn.interval**: every `seconds`, all heads are drawn again; with `resetProgress`, every draw starts a new round
- **respawn.onStart**: heads appear as soon as the hunt is active. Otherwise they only appear with an interval draw or `/hb spawn <hunt> reroll`
- **templates**: what can appear, picked by `weight`. `content` uses the same format as the placed heads. Each template has:
  - **rewards**: given to the finder. With **randomReward**, only one of them, picked at random. **rewardChance** (0 to 100) is the chance the head carries rewards at all
  - **points**: the score of the head when `scoring: POINTS` (decimals allowed, default `1`). A negative value makes the head take points away: it still counts as a found head and still gives its rewards
  - **trap.chance** (0 to 100): chance that the head is a trap. A trapped head breaks without counting, runs **trap.commands** from the console (placeholders like `%player%` work) and respawns elsewhere
  - **particle**: replaces the hunt particles for this template: `name`, `amount`, and `colors` (`r,g,b`) for dust particles

Everything above can also be edited in game with [`/hb spawn <hunt> config`](../getting-started/commands.md#hb-spawn).

Heads that appeared are not placed heads: they are not saved in the hunt file, cannot be renamed, moved or given rewards per head, and are removed when the hunt is disabled or deleted. Their state is kept in `spawns/<hunt>.yml`, so a restart or a reload brings back the same heads.

{% hint style="warning" %} Spawning heads cannot be combined with the ordered behavior. If the hunt has an area, every spot must be inside it. {% endhint %}

#### Heads per player

With `perPlayer: true`, the heads are no longer shared: each player has their own heads to find, the other players' ones are hidden from them.

```yaml
behaviors:
  spawn:
    placement: AREA
    perPlayer: true
    pool: 60
    goal: 20
    templates: { ... }
```

- **pool**: heads placed once, in the area (with its placement options) or one on each spawn point with `POINTS`. `0` places 3 times the goal
- **goal**: heads each player draws from the pool and must find. The draw depends only on the player and the heads: it never changes for a player, needs no storage, and differs from one player to another
- A found head disappears for its finder only, even with `hideFoundHeads: false`
- The heads are rendered as entities (the hunt switches to `DISPLAY` if needed): a block cannot be hidden from a single player
- Clicking a head of someone else shows `Messages.SpawnHeadNotYours`
- `/hb spawn <hunt> reroll` removes the pool and places a new one (the progress on the old heads is lost), `add [n]` adds heads to it, `clear` removes it, `heads` lists it
- `active`, `maxTotalSpawns`, `afterGoal`, the respawn options, `announce`, `log`, `debug`, `scoring` and `resetOnActivate` only apply to shared heads. Template points, traps and particles are not used either
- Saving new settings from `/hb spawn <hunt> config` places the pool again, like `reroll`, and switching the hunt back to shared heads removes the pool: both wipe the progress on the old heads, so they wait for `/hb spawn <hunt> config --confirm`

It combines with scheduled and timed like shared heads. The [christmas preset](../getting-started/presets.md#christmas) uses it.

#### Placement in the area

With `placement: AREA`, there are no spots to define: heads appear anywhere in the hunt's [area](#area) (cuboid or WorldGuard region). The hunt **must** have an area requirement.

```yaml
behaviors:
  spawn:
    placement: AREA
    surface: true
    maxTries: 20
    blocks:
      mode: BLACKLIST
      list: [WATER, LAVA, OAK_LEAVES]
```

- **surface**: `true` puts heads on the ground, under the trees rather than on their leaves. `false` puts them anywhere with room, caves included
- **maxTries**: spots tested for one head. If none fits, it tries again 3 seconds later
- **blocks.mode**: `BLACKLIST` (heads never stand on the listed blocks) or `WHITELIST` (heads only stand on the listed blocks)
- **blocks.list**: block names

A spot is valid when it is inside the area, is air, and stands on a solid block allowed by `blocks`. Grass, flowers, snow layers or vines block a spot: keep the area clear where heads should appear. Heads only appear in loaded chunks, so no chunk is ever loaded or generated for them.

{% hint style="warning" %} A hunt file placing heads in the area without an area requirement logs a warning and shows no head. The creation menu asks for the area before creating the hunt. {% endhint %}

{% hint style="info" %} The **bounded zone** behavior of earlier versions is now the [area requirement](#requirements). Existing hunt files are converted automatically the first time they are loaded. {% endhint %}

## Requirements

Requirements are the conditions checked when a player **clicks a head** of the hunt. They live in their own `requirements` section, and are configured through the Requirements menu of `/hb hunt create` (see [Behavior GUI](behaviors-gui.md)).

```yaml
requirements:
  mode: ALL
  list:
    '0':
      type: permission
      permission: headblocks.vip
    '1':
      type: playtime
      minutes: 120
```

- **mode**: `ALL` (every requirement must be met, default) or `ANY` (at least one)
- **list**: the requirements, under numeric keys; each has a `type` plus its own fields

When a player is blocked, the click sends **every** blocking reason at once, so they know exactly what is missing.

A requirement the server cannot check right now — an area whose world is not loaded, a deleted previous hunt, a missing PlaceholderAPI — never blocks a click, and under `ANY` it does not count as met either. A requirement the plugin cannot read at all is left in the file untouched rather than removed.

### Area

The player must stand inside a delimited area. It can be a **cuboid** (two corners) or a **WorldGuard region** (soft dependency — WorldGuard must be installed for that mode). A hunt holds at most one area requirement.

On top of the click check, the area carries the confinement options: a player who enters is engaged and confined until they complete the hunt — if they try to leave, they are pushed back at the border, and teleported to a return point if they end up outside (ender pearl, portal, respawn…).

```yaml
# Cuboid area
requirements:
  mode: ALL
  list:
    '0':
      type: area
      blockExit: true
      resetOnLeave: true
      messageMode: CHAT
      area:
        type: cuboid
        world: default
        min: { x: 0, y: 60, z: 0 }
        max: { x: 50, y: 90, z: 50 }
      returnPoint:
        world: default
        x: 25.5
        y: 65.0
        z: 25.5
        yaw: 90.0
        pitch: 0.0
```

```yaml
# WorldGuard region area
requirements:
  mode: ALL
  list:
    '0':
      type: area
      area:
        type: worldguard
        world: default
        region: arena
```

- **blockExit** (default `false`): if `true`, players are physically confined (pushed back at the border, teleported to the return point if caught outside). If `false`, players may leave freely — crossing out just triggers the leave consequences below.
- **resetOnLeave** (default `false`): resets the player's progress in this hunt when they leave — via `/hb leave` **or** by crossing out of the area.
- **messageMode** (default `CHAT`): where the entry message is shown — `CHAT`, `ACTION_BAR`, or `TITLE`. In `TITLE` mode, a `\n` in the message splits it: the part before goes to the title, the part after to the subtitle.
- **area.type**: `cuboid` or `worldguard`
- **area.min / area.max** (cuboid): opposite corners, inclusive (order does not matter)
- **area.region** (worldguard): the WorldGuard region id
- **returnPoint**: where players are teleported when caught outside — **must be inside the area**. Required only when `blockExit: true`.
- Players can leave an area with `/hb leave`; they can then walk out freely until they re-enter
- Players with `headblocks.area.bypass` (and spectators) are never confined
- If a WorldGuard region is missing or WorldGuard is not loaded, the area fails open (no confinement, click allowed) rather than trapping players

{% hint style="warning" %} To avoid soft-locking players, an area requirement is **disabled at load (with a warning)** if it has no area, no heads, any head located outside the area, or (when `blockExit: true`) no `returnPoint`. Placing a head outside the selected hunt's area is blocked, and reassigning a head outside such a hunt is refused (mass `assign` skips them).
{% endhint %}

{% hint style="info" %} An area combines with the behaviors: area + `timed` confines players to an arena during a timed run.

A player can only be confined to **one** area at a time. If two hunt areas overlap, the engaged hunt is chosen by **highest priority**; on equal priority a **blocking** area (`blockExit: true`) wins over a non-blocking one. Note that a player who enters through a spot covered by only one area engages that one and stays engaged until they leave it — so avoid overlapping areas with mixed settings for hunts meant to be played in parallel.
{% endhint %}

### Previous hunt

The player must have progressed in another hunt first.

```yaml
requirements:
  mode: ALL
  list:
    '0':
      type: hunt
      hunt: tutorial
      heads: 0
```

- **hunt**: id of the hunt to progress in
- **heads** (default `0`): number of heads to find there. `0` means the whole hunt, and keeps following the target hunt as heads are added to it.
- If the referenced hunt no longer exists, the requirement is ignored (with a warning) rather than blocking players forever

### Permission

The player must hold a permission node.

```yaml
requirements:
  mode: ALL
  list:
    '0':
      type: permission
      permission: headblocks.vip
```

The node is checked as-is: no `headblocks.admin` or wildcard fallback applies, so you keep full control over who passes.

### Playtime

The player must have spent a minimum time on the server, read from the vanilla play time statistic.

```yaml
requirements:
  mode: ALL
  list:
    '0':
      type: playtime
      minutes: 120
```

- **minutes**: required playtime, in minutes

### PlaceholderAPI

Compares a PlaceholderAPI value with the expected one. Requires **PlaceholderAPI** to be installed — the type is hidden from the menu otherwise.

```yaml
requirements:
  mode: ALL
  list:
    '0':
      type: placeholder
      placeholder: "%vault_eco_balance%"
      operator: ">="
      value: "1000"
```

- **placeholder**: the placeholder to resolve for the clicking player
- **operator**: `=`, `!=`, `>`, `>=`, `<`, `<=`, or `contains`
- **value**: the expected value

The ordering operators (`>`, `>=`, `<`, `<=`) need numbers on both sides: a placeholder that fails to resolve never satisfies the requirement. If PlaceholderAPI is uninstalled after the fact, the requirement is ignored (with a warning).

## Per-Hunt Configuration

Each setting under `config:` overrides the global `config.yml` value for this hunt only. **Any field left out inherits from `config.yml` at runtime.** This means hunt files stay lightweight — only override what you need.

See [Head Click](head-click.md), [Holograms](holograms.md), [Effects](effects.md), [Rewards](rewards.md) and [Rendering](rendering.md#rendering) for the available options.

Every setting of a hunt can be changed in game with [`/hb hunt edit`](hunt-edit-gui.md). The table lists each key of the hunt file and the `config.yml` key it falls back to. A few keys are named differently in the two files.

| Hunt file (`config.`…)                                             | Default from `config.yml`                       |
|--------------------------------------------------------------------|-------------------------------------------------|
| `headClick.messages`                                               | `headClick.messages`                            |
| `headClick.title.*`                                                | `headClick.title.*`                             |
| `headClick.sound.found`                                            | `headClick.sounds.notOwn`                       |
| `headClick.sound.alreadyOwn`                                       | `headClick.sounds.alreadyOwn`                   |
| `headClick.melody`                                                 | `headClick.melody`                              |
| `headClick.melodySpeed`                                            | `headClick.melodySpeed`                         |
| `headClick.firework.enabled, colors, fadeColors, flicker, power`   | `headClick.firework.*`                          |
| `headClick.particles.enabled`                                      | `headClick.particles.enabled`                   |
| `headClick.particles.alreadyOwn.type, amount, colors`              | `headClick.particles.alreadyOwn.*`              |
| `headClick.commands`                                               | `headClick.commands`                            |
| `headClick.randomizeCommands`                                      | `headClick.randomizeCommands`                   |
| `headClick.slotsRequired`                                          | `headClick.slotsRequired`                       |
| `headClick.eject.enabled, power`                                   | `headClick.pushBack.enabled, power`             |
| `holograms.enabled`                                                | *(on when a found or not found hologram is on)* |
| `holograms.found.enabled, lines`                                   | `holograms.found.*`                             |
| `holograms.notFound.enabled, lines`                                | `holograms.notFound.*`                          |
| `holograms.advanced.lines, foundPlaceholder, notFoundPlaceholder`  | `holograms.advanced.*`                          |
| `particles.found.enabled, type, amount, colors`                    | `floatingParticles.found.*`                     |
| `particles.notFound.enabled, type, amount, colors`                 | `floatingParticles.notFound.*`                  |
| `hints.enabled`                                                    | *(on when `hint.distance` is above 0)*          |
| `hints.distance`                                                   | `hint.distance`                                 |
| `hints.frequency`                                                  | `hint.frequency`                                |
| `hints.mode`                                                       | *(none: hints set per head)*                    |
| `hints.message`                                                    | `hint.actionBarMessage`                         |
| `hints.sound.sound, volume`                                        | `hint.sound.sound, volume`                      |
| `spin.enabled, speed, linked`                                      | *(hunt only: off, 20, true)*                    |
| `rendering.mode, scale, glow, revealDistance`                      | `rendering.*`                                   |
| `hideFoundHeads`                                                   | `hideFoundHeads`                                |
| `progressBar.totalBars, symbol, completedColor, notCompletedColor` | `progressBar.*`                                 |
| `tieredRewards`                                                    | `tieredRewards`                                 |
| `preventCommandsOnTieredRewardsLevel`                              | `preventCommandsOnTieredRewardsLevel`           |
| `preventMessagesOnTieredRewardsLevel`                              | `preventMessagesOnTieredRewardsLevel`           |

Hints can also be tuned per hunt, including the action bar message (`hint.actionBarMessage` in `config.yml`):

```yaml
config:
  hints:
    enabled: true
    mode: ACTIONBAR
    distance: 10
    frequency: 1
    message: '%prefix% &bA hidden gift is close! &7(%arrow%)'
```

`mode` (`ACTIONBAR` or `SOUND`) gives that hint to every head of the hunt that has no hint of its own set with `/hb options hint`, including the heads placed later or spawned. Leave it out to keep the hints per head only.

## Linking Heads to a Hunt

Instead of switching hunts with `/hb hunt select` before placing heads, you can take heads already linked to a hunt: open the catalog with `/hb give`, choose the hunt with its hunt button, then take the items.

A linked head shows its hunt in its lore and is always placed in that hunt, whatever hunt is currently selected. This is handy to keep one head per hunt in your hotbar (e.g. head 1 → `ab1`, head 2 → `ab2`).

{% hint style="info" %} The link is stored on the item, not on the head texture: the same texture can still be used in any hunt. If the linked hunt is deleted, placing the head is refused with a message; renaming the hunt keeps the link but the lore still shows the old name. {% endhint %}

## Default Hunt

The `default` hunt is special:

- Created automatically on first start, with no setting of its own: it follows `config.yml`
- Cannot be deleted
- Newly placed heads go into `default` unless another hunt is selected or the head was given linked to a hunt
- When a hunt is deleted with `--keepHeads`, its heads and progress are reassigned to `default` (or to a specified `--fallback` hunt)
- When a hunt is deleted without `--keepHeads`, its heads are physically removed and player progress is reset

## Backward Compatibility

If only the `default` hunt exists, the plugin behaves identically to previous versions. All commands work as before. No configuration changes needed.
