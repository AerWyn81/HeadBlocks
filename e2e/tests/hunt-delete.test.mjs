import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('hunt-delete', {players: ['player']});

let kept;
let dropped;

async function deleteHunt(command, hunt) {
    await server.console(command);
    for (let i = 0; i < 40; i++) {
        if (!new RegExp(`\\b${hunt}\\b`).test(await server.console('hb hunt list'))) {
            return;
        }
        await admin.bot.waitForTicks(5);
    }
    assert.fail(`hunt ${hunt} is still listed after ${command}`);
}

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

test('the default hunt cannot be deleted', async () => {
    assert.doesNotMatch(await server.console('hb hunt delete default --confirm'), /has been deleted/);
});

test('deleting a hunt asks for a confirmation', async () => {
    assert.match(await server.console('hb hunt create kept'), /has been created/);
    await admin.command('hb hunt select kept', /Active hunt set to kept/);
    const spots = admin.groundSpots(4);
    kept = spots.slice(0, 2);
    dropped = spots.slice(2);
    await admin.placeHeads(kept);
    await claim(kept[0], /You found a new head! \(1\/2\)/);

    assert.match(await server.console('hb hunt delete kept --keepHeads'), /2 head\(s\) and player progress will be moved to default/);
    await admin.command('hb list kept', /HeadBlocks \(2\)/);
});

test('--keepHeads moves the heads and the progress to the default hunt', async () => {
    await deleteHunt('hb hunt delete kept --confirm --keepHeads', 'kept');

    await admin.command('hb list default', /HeadBlocks \(2\)/);
    await claim(kept[0], /already clicked on this head/);
    await claim(kept[1], /You found a new head! \(2\/2\)/);
});

test('deleting a hunt without --keepHeads removes its heads from the world', async () => {
    assert.match(await server.console('hb hunt create dropped'), /has been created/);
    await admin.command('hb hunt select dropped', /Active hunt set to dropped/);
    await admin.placeHeads(dropped);

    await deleteHunt('hb hunt delete dropped --confirm', 'dropped');
    await admin.bot.waitForTicks(10);

    assert.equal(admin.blockAbove(dropped[0]).name, 'air');
    assert.equal(admin.blockAbove(dropped[1]).name, 'air');
    assert.equal(admin.blockAbove(kept[0]).name, 'player_head');
});

test('the deleted hunts stay deleted after a restart', async () => {
    await restart();

    assert.doesNotMatch(await server.console('hb hunt list'), /\b(kept|dropped)\b/);
    assert.equal(admin.blockAbove(dropped[0]).name, 'air');
    await admin.command('hb list default', /HeadBlocks \(2\)/);
    await claim(kept[1], /already clicked on this head/);
});

test('an admin is told when the reload drops their selected hunt', async () => {
    assert.match(await server.console('hb hunt create gone'), /has been created/);
    await admin.command('hb hunt select gone', /Active hunt set to gone/);
    fs.rmSync(path.join(server.pluginDir, 'hunts', 'gone.yml'));

    const chat = admin.mark();
    await admin.command('hb reload', /successfully reloaded/);
    await admin.waitForMessage(/Your active hunt gone no longer exists after the reload/, {since: chat});

    const spot = admin.groundSpots(5)[4];
    await admin.placeHeads([spot]);
    await admin.command('hb list default', /HeadBlocks \(3\)/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
