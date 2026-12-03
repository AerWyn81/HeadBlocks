import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('multi-hunt', {players: ['player']});

let defaultSpots;
let secondSpots;

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

test('heads are placed in the selected hunt', async () => {
    assert.match(await server.console('hb hunt create second'), /Hunt second \(second\) has been created/);

    const spots = admin.groundSpots(4);
    defaultSpots = spots.slice(0, 2);
    secondSpots = spots.slice(2);

    await admin.placeHeads(defaultSpots);
    await admin.command('hb hunt select second', /Active hunt set to second/);
    await admin.placeHeads(secondSpots);

    await admin.command('hb list default', /HeadBlocks \(2\)/);
    await admin.command('hb list second', /HeadBlocks \(2\)/);
});

test('the progress is counted per hunt', async () => {
    await claim(defaultSpots[0], /You found a new head! \(1\/2\)/);
    await claim(secondSpots[0], /You found a new head! \(1\/2\)/);
});

test('a disabled hunt cannot be played until it is enabled again', async () => {
    assert.match(await server.console('hb hunt disable second'), /has been disabled/);
    await claim(secondSpots[1], /part of an inactive hunt/);

    assert.match(await server.console('hb hunt enable second'), /has been enabled/);
    await claim(secondSpots[1], /You found a new head! \(2\/2\)/);
});

test('resetting a hunt leaves the other hunts untouched', async () => {
    assert.match(await server.console(`hb hunt reset second ${player.username}`), /progress in hunt second \(second\) has been reset/);

    await claim(secondSpots[0], /You found a new head! \(1\/2\)/);
    await claim(defaultSpots[0], /already clicked on this head/);
});

test('the progress of every hunt survives a restart', async () => {
    await restart();

    await claim(defaultSpots[0], /already clicked on this head/);
    await claim(secondSpots[0], /already clicked on this head/);
    await claim(secondSpots[1], /You found a new head! \(2\/2\)/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
