import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('reset', {players: ['player']});

let spots;

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

test('a player finds a head', async () => {
    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);

    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('/hb reset clears the progress of one player', async () => {
    assert.match(await server.console(`hb reset ${player.username}`), /The player data has been reset/);

    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('/hb resetAll asks for a confirmation', async () => {
    assert.match(await server.console('hb resetAll'), /reset \d+ player\(s\) data\. Add --confirm/);

    await claim(spots[0], /already clicked on this head/);
});

test('/hb resetAll --confirm clears everybody right away', async () => {
    assert.match(await server.console('hb resetAll --confirm'), /Data of \d+ player\(s\) successfully reset/);

    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('/hb resetAll --confirm is kept after a restart', async () => {
    assert.match(await server.console('hb resetAll --confirm'), /Data of \d+ player\(s\) successfully reset/);

    await restart();

    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
