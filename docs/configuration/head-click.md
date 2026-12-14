# Head Click

This section covers all interactions when a player clicks on a head. All options are under the `headClick` key in `config.yml`.

{% hint style="info" %}
These settings are the default of every hunt. A hunt can set its own in its [hunt file](hunts.md#per-hunt-configuration) or with [`/hb hunt edit`](hunt-edit-gui.md).
{% endhint %}

## Messages

```yaml
headClick:
  messages:
    - '&aFirstLineMessage'
    - '{#aa41d5}SecondLineMessage'
    - '&aProgression of &e%player%&7: %progress% &e%current%&7/&e%max%'
```

Send multi-line messages to players when they click on a head. Supports color codes, plugin placeholders, and [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) placeholders.

## Title

```yaml
headClick:
  title:
    enabled: false
    firstLine: ''
    subTitle: ''
    fadeIn: 0
    stay: 50
    fadeOut: 0
```

Display a title on the player's screen when they click a head:

- **firstLine**: main title text
- **subTitle**: subtitle text
- **fadeIn / stay / fadeOut**: duration in ticks (20 ticks = 1 second)

{% hint style="info" %}
Hex colors (`{#ffffff}`), placeholders, and text centering (`{center}`) are supported.
{% endhint %}

## Firework

```yaml
headClick:
  firework:
    enabled: false
    colors:
      - '121, 51, 32'
      - '10, 154, 15'
    fadeColors:
      - '121, 51, 32'
      - '10, 154, 15'
    flicker: true
    power: 0
```

Create a firework explosion when a head is clicked:

- **colors / fadeColors**: list of RGB colors (format: `'R, G, B'`). Leave empty for random colors.
- **flicker**: whether the particles flicker
- **power**: `0` = explodes at head location, `1+` = explodes at height based on power

## Particles

```yaml
headClick:
  particles:
    enabled: false
    alreadyOwn:
      type: VILLAGER_ANGRY
      colors:
        - '121, 51, 32'
        - '10, 154, 15'
      amount: 1
```

Particles displayed when a player clicks a head they've already found:

- **type**: particle type (see [Particles Reference](../reference/particles.md))
- **colors**: only works for `REDSTONE` type (format: `'R, G, B'`)
- **amount**: number of particles

## Sound

```yaml
headClick:
  sounds:
    alreadyOwn: block_note_block_didgeridoo
    notOwn: block_note_block_bell
```

Play different [sounds](../reference/sounds.md) depending on whether the player has already found the head. Leave empty for no sound.

## Melody

```yaml
headClick:
  melody:
    - BLOCK_NOTE_BLOCK_BELL:0.89:0
    - BLOCK_NOTE_BLOCK_BELL:0.89:6
    - BLOCK_NOTE_BLOCK_BELL:1.06:12
```

A short tune played to the player when they find a head, on top of the sound. One note per line, `SOUND:pitch:tick`:

- **SOUND**: any [sound](../reference/sounds.md), the `BLOCK_NOTE_BLOCK_*` ones give a note block tune. A sound of a resource pack works too with its key, for example `myserver:jingle.bell:1.0:0`
- **pitch**: from `0.5` to `2.0`, `1.0` being F#. Each semitone multiplies it by 1.0595: G = 1.06, A = 1.19, C = 0.71, D = 0.79, E = 0.89
- **tick**: when the note plays after the click, 20 ticks = 1 second. Notes sharing a tick play together

Invalid notes are skipped with a warning in the console. Keep `[]` for no melody. Can be set per hunt under `config.headClick.melody`.

```yaml
headClick:
  melodySpeed: 0.5
```

`melodySpeed` changes the tempo without rewriting the notes: `1.0` (default) plays the ticks as written, `0.5` twice slower, `2.0` twice faster, from `0.25` to `4.0`. Can be set per hunt under `config.headClick.melodySpeed`.

## Commands

```yaml
headClick:
  commands:
    - "give %player% diamond"
  randomizeCommands: false
  slotsRequired: -1
```

Execute commands when a player clicks on a head:

- **slotsRequired**: ensure the player has enough inventory space (`-1` = no check)
- **randomizeCommands**: execute commands in random order

## Pushback

```yaml
headClick:
  pushBack:
    enabled: false
    power: 1
```

Pushes the player back when they click on a head they've already found. The `power` value controls the strength of the pushback.
