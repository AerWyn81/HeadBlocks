# End-to-end tests

Starts a real Paper server with the plugin, connects a [mineflayer](https://github.com/PrismarineJS/mineflayer) bot and drives scenarios through the bot (player) and RCON (console).

## Run

```sh
cd e2e
npm install
npm test
```

`npm test` builds the plugin once (`gradlew paperJar`), then runs every `tests/**/*.test.mjs`. Each file starts its own fresh server in `.work/<scenario>` and stops it at the end.

`npm test` also serves a live dashboard at http://localhost:4370 (`E2E_DASHBOARD_PORT` to change it) and opens it in your browser: every scenario and test, the one running with its timer, failures with their error. The page keeps the final result when the run ends. `npm run test:ui` keeps serving it until Ctrl+C. Set `E2E_DASHBOARD=0` to run without it, `E2E_DASHBOARD_OPEN=0` to not open the browser; with `CI` set there is no dashboard.
Run a single file with `E2E_SKIP_BUILD=1 node --test tests/head-claim.test.mjs` after a build.

## Scenarios

| File                               | Covers                                                                                                                                                                                                                                                                                                 |
|------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `head-count-after-reload.test.mjs` | `/hb stats` and `/hb list` counts after a `/hb reload`, then after a restart                                                                                                                                                                                                                           |
| `head-claim.test.mjs`              | Reward command read from the hunt file, finding a head, a second click, progress after a restart                                                                                                                                                                                                       |
| `head-removal.test.mjs`            | Breaking a head as an admin, the head staying removed after an immediate restart                                                                                                                                                                                                                       |
| `multi-hunt.test.mjs`              | Hunt created from the console, heads placed in the selected hunt, progress per hunt, disabled hunt, `/hb hunt reset` of one hunt, progress of every hunt after a restart                                                                                                                               |
| `timed-hunt.test.mjs`              | Start plate, run completed with the last head shown `N/N` before the run complete message, repeatable run, run out of time without starting again                                                                                                                                                      |
| `requirements.test.mjs`            | Permission requirement: missing permission reported without reward, granted permission accepted                                                                                                                                                                                                        |
| `reset.test.mjs`                   | `/hb reset` and `/hb resetAll` taking effect right away and after a restart                                                                                                                                                                                                                            |
| `scheduled-hunt.test.mjs`          | Date range: hunt not started yet, ended, then open right now                                                                                                                                                                                                                                           |
| `area-hunt.test.mjs`               | Cuboid area: head refused outside it after a reload, entry message, player sent back inside, `/hb leave` resetting the progress and freeing the player                                                                                                                                                 |
| `display-rendering.test.mjs`       | `/hb hunt rendering` to display entities and back to blocks, finding an entity head, entities respawned once after a restart                                                                                                                                                                           |
| `ordered-hunt.test.mjs`            | Order set in the hunt file: heads refused before the previous ones, then found in their order                                                                                                                                                                                                          |
| `hunt-delete.test.mjs`             | Default hunt protected, `--keepHeads` moving heads and progress to the default hunt, heads removed from the world otherwise, after a restart too                                                                                                                                                       |
| `spawn-first-wins.test.mjs`        | Trapped head breaking without counting and moving, `/hb spawn clear`, `add` and `reroll`, first player to the goal winning and closing the hunt                                                                                                                                                        |
| `spawn-hunt.test.mjs`              | Spawning heads on points: active heads, a found head moving elsewhere, same heads after a reload and a restart, goal reached                                                                                                                                                                           |
| `spawn-area.test.mjs`              | Spawning heads in the area of the hunt: heads drawn on its surface only, a found head drawn again inside, points in `/hb hunt top` and `/hb progress`, after a restart                                                                                                                                 |
| `tiered-rewards.test.mjs`          | Tiered rewards of a hunt file: nothing before the level, each level given once, only the next one after a restart, given again after `/hb reset`                                                                                                                                                       |
| `head-move.test.mjs`               | `/hb move` selecting the head looked at, refused onto another head, moved with `--confirm`, found at its new spot, after a restart                                                                                                                                                                     |
| `progress-top.test.mjs`            | `/hb progress` and `/hb top` for two players, following new finds, a `/hb reset` and a restart                                                                                                                                                                                                         |
| `upgrade-from-3.5.test.mjs`        | Heads and progress made with the released 3.5.2, SQLite backup and migration on the first start of the build, global spin moved to the hunts, new config keys, progress kept per hunt, old and new heads found, after a restart                                                                        |
| `cumulative-hunts.test.mjs`        | Behaviors combined: ordered + timed (plate first, then order, run complete on the last), ordered + scheduled (order while open, closed once out of range), spawn + ordered (ordered ignored with a warning)                                                                                            |
| `hunt-place.test.mjs`              | `/hb hunt place`: refusals (console, no item, no area, bad option), heads scattered on allowed ground inside the area, none on forbidden ground, found and kept after a restart, `anywhere` inside the height of the area, the per-command limit                                                       |
| `creation-menu.test.mjs`           | Behaviors menu clicked in game: Settings menu values written to the hunt, Back keeping the defaults, spawn and ordered replacing each other, a preset loaded then created on Validate, spawning heads and schedule menus filled by the preset, an unfinished preset not leaking into the next creation |
| `presets.test.mjs`                 | Bundled presets installed, christmas preset created from the console, easter eggs spawned on spots added in game, unknown preset, preset created in game (selected), server preset, edited preset kept after a restart                                                                                 |
| `preset-flows.test.mjs`            | Presets created entirely from the menus: speedrun (Timed menu filled, start plate placed in game), christmas (Spawning heads menu, area captured with two corners, dates of the preset, gifts placed in the area)                                                                                      |
| `per-player-lifecycle.test.mjs`    | Heads per player over time: pool placed, Spawning heads menu (per player slots, shared options greyed out), a bigger pool placing the missing heads, `spawn add`, switching to shared removing the pool, deleting a hunt or rerolling while the pool is being placed                                   |
| `hunt-effects.test.mjs`            | Per hunt effects: reveal distance hiding an entity head until close, sound hints without action bar, melody slowed down by `melodySpeed`, spin on one hunt and not on another                                                                                                                          |
| `christmas-hunt.test.mjs`          | Christmas preset with heads per player: pool placed in the area, each of two players sees only their own 2 gifts up close, action bar hint from afar, title, firework and the tune on find, found gift hidden for its finder only, same draws after a restart                                          |
| `found-heads-hidden.test.mjs`      | `hideFoundHeads`: a found entity head hidden for its finder only, still hidden after a reload and a restart                                                                                                                                                                                            |
| `head-admin.test.mjs`              | `/hb rename`, rewards of one head (message, command, broadcast), `/hb help`, hint turned on from `/hb options hint`, `/hb export`, `/hb remove` by id and by look, messages in French                                                                                                                  |
| `folia.test.mjs`                   | The same build on Folia: head found with its reward, `/hb reload` from the console with holograms shown, spawn hunt, progress and spawned heads after a restart, heads per player pool and `/hb hunt place` on the region threads, clean shutdown                                                      |

Each scenario also checks that the console has no HeadBlocks error.

| Variable         | Default  | Purpose                                                        |
|------------------|----------|----------------------------------------------------------------|
| `MC_VERSION`     | `26.1.2` | Paper version of the server                                    |
| `BOT_VERSION`    | `26.1`   | Protocol version of the bot, the latest mineflayer supports    |
| `PAPER_JAR`      |          | Use this server jar instead of the run-paper cache or download |
| `FOLIA_JAR`      |          | Same for the Folia scenario                                    |
| `E2E_PREVIOUS_VERSION` | `3.5.2` | Released version the upgrade scenario starts from, downloaded once into `.cache/` |
| `E2E_SKIP_BUILD` |          | Reuse the jar already in `build/`                              |
| `E2E_VERBOSE`    |          | `1` prints the server console and the chat, `raw` adds JSON    |

Requirements: Node 22+, Java 25. The Paper jar is taken from the run-paper cache when present, else downloaded once into `.cache/`.

## Write a scenario

```js
const {server, admin, player, restart} = scenario('my-scenario', {players: ['player']});

test('...', async () => {
    const spots = admin.groundSpots(3);
    await admin.placeHeads(spots);
    await player.claimHead(spots[0]);
    await player.waitForMessage(/You found a new head! \(1\/3\)/);
    await restart();
    await admin.command('hb list', /HeadBlocks \(3\)/);
});
```

`scenario(name, {players})` starts a server with an op bot in creative (`admin`) and one regular bot per name in `players`, teleported next to the admin so they can reach its heads, and stops everything after the file. `restart()` reconnects every bot.

The server uses the default `config.yml`: finding the first head also triggers the `tieredRewards` level 1 (a message and a diamond), on top of the hunt messages and commands.

- Never read or edit a hunt file while the plugin may still be writing it: on Windows an open file cannot be replaced, so the plugin save fails. Call `server.flushHuntFiles()` first (a `/hb reload`, which writes every pending save before answering), or edit the file before placing heads.
- `server.console(cmd)` runs a console command, `server.readYaml(path)` and `server.editYaml(path, edit)` read and edit a file of the plugin folder, `server.waitForLog(pattern, {since})` waits for a console line, `server.errors()` lists the error lines.
- `bot.command(cmd, pattern)` sends a command and waits for a chat line matching `pattern`, `bot.waitForMessage(pattern, {since})` waits for a chat line.
- `bot.placeHeads(spots)` gives HeadBlocks heads to the bot and places one on top of each ground block, `bot.claimHead(spot)` right clicks it, `bot.breakHead(spot)` breaks it while crouching.
- `server.mark()` and `bot.mark()` return the current position in the console or the chat, to only look at what comes after.
