import {after, before, test} from 'node:test';
import assert from 'node:assert/strict';
import {buildPlugin, TestServer} from '../lib/server.mjs';
import {TestBot} from '../lib/bot.mjs';

const server = new TestServer('head-count');
const bot = new TestBot(server);

async function expectHeadCount(count) {
    await bot.command(`hb stats ${bot.username}`, new RegExp(`${bot.username}\\s*»\\s*0/${count}\\s*heads`));
    await bot.command('hb list', new RegExp(`HeadBlocks \\(${count}\\)`));
}

before(async () => {
    if (!process.env.E2E_SKIP_BUILD) {
        buildPlugin();
    }
    await server.prepare();
    await server.start();
    await bot.join();
    await bot.becomeAdmin();
});

after(async () => {
    bot.quit();
    await server.stop();
});

test('heads placed before a reload are still counted', async () => {
    const spots = bot.groundSpots(6);

    await bot.placeHeads(spots.slice(0, 4));
    await expectHeadCount(4);

    await bot.command('hb reload', /successfully reloaded/);
    await bot.placeHeads(spots.slice(4));

    await expectHeadCount(6);
});

test('the head count survives a restart', async () => {
    bot.quit();
    await bot.disconnected();
    await server.restart();
    await bot.join();

    await expectHeadCount(6);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
