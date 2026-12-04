import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('head-move', {players: ['player']});

let spots;
let moved;
let other;
let target;

async function lookAtBlock(position, {top = false} = {}) {
    await admin.bot.lookAt(position.offset(0.5, top ? 0.95 : 0.5, 0.5), true);
    await admin.bot.waitForTicks(5);
}

test('two heads placed', async () => {
    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);
    moved = spots[1];
    other = spots[0];
    target = moved.offset(4, 0, -4);
});

test('/hb move selects the head looked at', async () => {
    await lookAtBlock(moved.offset(0, 1, 0));

    await admin.command('hb move', /You have selected a HeadBlock/);
    await admin.command('hb move', /already have a HeadBlock move in progress/);
});

test('a head cannot be moved onto another head', async () => {
    await lookAtBlock(other.offset(0, 1, 0));

    await admin.command('hb move --confirm', /block above the targeted block is invalid/);
});

test('/hb move --confirm moves the head onto the block looked at', async () => {
    await lookAtBlock(target, {top: true});

    await admin.command('hb move --confirm', /successfully moved/);
    await admin.bot.waitForTicks(10);

    assert.equal(player.blockAbove(moved)?.name, 'air', 'the old spot is empty');
    assert.equal(player.blockAbove(target)?.name, 'player_head', 'the head is on the new spot');
});

test('the moved head counts at its new spot', async () => {
    const chat = player.mark();

    await player.claimHead(target);

    await player.waitForMessage(/You found a new head! \(1\/2\)/, {since: chat});
});

test('the head stays on its new spot after a restart', async () => {
    await restart();

    assert.equal(player.blockAbove(moved)?.name, 'air');
    assert.equal(player.blockAbove(target)?.name, 'player_head');
    await admin.command('hb list', /HeadBlocks \(2\)/);

    const chat = player.mark();
    await player.claimHead(target);
    await player.waitForMessage(/already clicked on this head/, {since: chat});
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
