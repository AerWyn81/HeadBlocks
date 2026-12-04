import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, alice, bob, restart} = scenario('progress-top', {players: ['alice', 'bob']});

let spots;

async function find(bot, ground, count) {
    const chat = bot.mark();
    await bot.claimHead(ground);
    await bot.waitForMessage(new RegExp(`You found a new head! \\(${count}/3\\)`), {since: chat});
}

async function top() {
    const reply = await server.console('hb top');
    return [...reply.matchAll(/(\d+) - (\w+) \((\d+)\)/g)].map(match => `${match[1]} ${match[2]} ${match[3]}`);
}

test('two players find heads', async () => {
    spots = admin.groundSpots(3);
    await admin.placeHeads(spots);

    await find(alice, spots[0], 1);
    await find(alice, spots[1], 2);
    await find(bob, spots[0], 1);
});

test('/hb progress shows the heads of a player', async () => {
    await admin.command(`hb progress ${alice.username}`, /Number of heads collected: 2\/3/);
    await admin.command(`hb progress ${bob.username}`, /Number of heads collected: 1\/3/);
});

test('/hb top ranks the players', async () => {
    assert.deepEqual(await top(), [`1 ${alice.username} 2`, `2 ${bob.username} 1`]);
});

test('/hb top follows a new find', async () => {
    await find(bob, spots[1], 2);
    await find(bob, spots[2], 3);

    assert.deepEqual(await top(), [`1 ${bob.username} 3`, `2 ${alice.username} 2`]);
});

test('/hb top follows a reset and a restart', async () => {
    assert.match(await server.console(`hb reset ${bob.username}`), new RegExp(`The ${bob.username} data has been reset`));
    assert.deepEqual(await top(), [`1 ${alice.username} 2`]);

    await restart();

    assert.deepEqual(await top(), [`1 ${alice.username} 2`]);
    await admin.command(`hb progress ${bob.username}`, /Number of heads collected: 0\/3/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
