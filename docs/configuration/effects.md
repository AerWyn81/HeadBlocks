# Effects

Visual and audio effects displayed around heads.

{% hint style="info" %}
These settings are the default of every hunt. A hunt can set its own in its [hunt file](hunts.md#per-hunt-configuration) or with [`/hb hunt edit`](hunt-edit-gui.md).
{% endhint %}

## Floating Particles

Particles that float above heads based on whether the player has found them.

```yaml
floatingParticles:
  notFound:
    enabled: true
    type: REDSTONE
    colors:
      - 255,0,0
      - 255,50,0
      - 255,0,50
    amount: 3
  found:
    enabled: false
    type: REDSTONE
    colors:
      - 0,255,0
      - 50,255,0
      - 0,255,50
    amount: 3
```

| Option      | Description                                                          |
|-------------|----------------------------------------------------------------------|
| **enabled** | Enable/disable for found/not found heads separately                  |
| **type**    | Particle type (see [Particles Reference](../reference/particles.md)) |
| **colors**  | RGB color list — only works for `REDSTONE` type (format: `R,G,B`)    |
| **amount**  | Number of particles per effect                                       |

{% hint style="info" %}
The display frequency and view distance are controlled by [internalTask](global-settings.md#internaltask).
{% endhint %}

## Spin

```yaml
# in a hunt file
config:
  spin:
    enabled: false
    speed: 20
    linked: true
```

Make the heads of a hunt rotate continuously. Spin is set per hunt, in its [hunt file](hunts.md#per-hunt-configuration): a hunt that does not set it does not spin.

| Option      | Description                                                                                                                                |
|-------------|--------------------------------------------------------------------------------------------------------------------------------------------|
| **enabled** | Enable/disable spin animation (default `false`)                                                                                            |
| **speed**   | Rotation speed in ticks, only used when `linked` is `false` (default `20`)                                                                 |
| **linked**  | `true` (default): all heads rotate synchronously using `internalTask.delay`. `false`: each head rotates independently with a 5-tick offset |

{% hint style="info" %}
Before 3.7.0, spin was a global `spin` section of `config.yml`. On the first start of 3.7.0, its values are copied to every hunt that did not set its own, then the section is removed from `config.yml`: a server that had spin enabled keeps it on all its hunts.
{% endhint %}

## Hint

```yaml
hint:
  distance: 16
  frequency: 20
  sound:
    volume: 1
    sound: BLOCK_AMETHYST_BLOCK_CHIME
  actionBarMessage: "%prefix% &aPssst, a mystery block is near! &7(%arrow%)"
```

Audio and visual hints to help players locate unfound heads. To enable hints for a specific head, use `/hb options` → Hint tab (see the [click/drop reference](options-gui.md#hint-menu-hb-options-hint)).

| Option               | Description                                                                                                                    |
|----------------------|--------------------------------------------------------------------------------------------------------------------------------|
| **distance**         | How close (in blocks) a player must be to receive hints                                                                        |
| **frequency**        | Chance of a hint: 1 in `frequency` at each run of the [internal task](global-settings.md#internaltask) (lower = more frequent) |
| **sound.volume**     | Sound volume                                                                                                                   |
| **sound.sound**      | Sound type to play                                                                                                             |
| **actionBarMessage** | Message shown in action bar. Supports `%position%`, `%distance%`, `%arrow%` and standard placeholders                          |

{% hint style="info" %}
A head uses either the sound or the action bar. For action bar hints, set `frequency: 1`: the message is then refreshed at each run of the internal task and stays on screen, the distance and the arrow following the player.

`frequency` is shared by all heads (or set per hunt), so with `1` the heads using the sound hint will also play it at each run. The action bar stays on screen only if `internalTask.delay` is short enough (around 40 ticks max), otherwise the message blinks.
{% endhint %}
