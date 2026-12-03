# End-to-end tests

Starts a real Paper server with the plugin, connects a [mineflayer](https://github.com/PrismarineJS/mineflayer) bot and drives scenarios through the bot (player) and RCON (console).

## Run

```sh
cd e2e
npm install
npm test
```

`npm test` builds the plugin (`gradlew paperJar`), prepares a fresh server in `.work/<scenario>`, runs every `tests/**/*.test.mjs` and stops the server.

| Variable         | Default  | Purpose                                                        |
|------------------|----------|----------------------------------------------------------------|
| `MC_VERSION`     | `26.1.2` | Paper version of the server                                    |
| `BOT_VERSION`    | `26.1`   | Protocol version of the bot, the latest mineflayer supports    |
| `PAPER_JAR`      |          | Use this server jar instead of the run-paper cache or download |
| `E2E_SKIP_BUILD` |          | Reuse the jar already in `build/`                              |
| `E2E_VERBOSE`    |          | `1` prints the server console and the chat, `raw` adds JSON    |

Requirements: Node 22+, Java 25. The Paper jar is taken from the run-paper cache when present, else downloaded once into `.cache/`.

## Write a scenario

```js
const server = new TestServer('my-scenario');
const bot = new TestBot(server);

before(async () => {
    await server.prepare();
    await server.start();
    await bot.join();
    await bot.becomeAdmin();
});

after(async () => {
    bot.quit();
    await server.stop();
});

test('...', async () => {
    await bot.placeHeads(bot.groundSpots(3));
    await bot.command('hb list', /HeadBlocks \(3\)/);
});
```

- `server.console(cmd)` runs a console command, `server.restart()` stops and starts the server, `server.errors()` lists the error lines of the console.
- `bot.command(cmd, pattern)` sends a command and waits for a chat line matching `pattern`.
- `bot.placeHeads(spots)` gives HeadBlocks heads to the bot and places one on top of each ground block.
