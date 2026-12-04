import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('tiered-rewards', {players: ['player']});

let spots;

function tiers(since) {
    return server.logs.slice(since)
        .map(line => line.match(/HB tier (\d+) (\w+)/))
        .filter(Boolean)
        .map(match => `${match[1]} ${match[2]}`);
}

async function find(ground, count) {
    const chat = player.mark();
    await player.claimHead(ground);
    await player.waitForMessage(new RegExp(`You found a new head! \\(${count}/3\\)`), {since: chat});
    await player.bot.waitForTicks(20);
}

test('a hunt with a reward at 2 heads and one at 3 heads', async () => {
    server.editYaml('hunts/default.yml', yaml => {
        yaml.setIn(['config', 'tieredRewards'], yaml.createNode({
            2: {commands: ['say HB tier 2 %player%']},
            3: {commands: ['say HB tier 3 %player%'], messages: ['Tier three reached']},
        }));
    });
    await admin.command('hb reload', /successfully reloaded/);

    spots = admin.groundSpots(3);
    await admin.placeHeads(spots);
});

test('no tier is given before its level', async () => {
    const since = server.mark();

    await find(spots[0], 1);

    assert.deepEqual(tiers(since), []);
});

test('the tier of the level reached is given once', async () => {
    const since = server.mark();

    await find(spots[1], 2);

    assert.deepEqual(tiers(since), [`2 ${player.username}`]);
});

test('after a restart only the next tier is given', async () => {
    await restart();
    const since = server.mark();
    const chat = player.mark();

    await find(spots[2], 3);

    assert.deepEqual(tiers(since), [`3 ${player.username}`]);
    await player.waitForMessage(/Tier three reached/, {since: chat});
});

test('a player reset can earn the tiers again', async () => {
    assert.match(await server.console(`hb reset ${player.username}`), new RegExp(`The ${player.username} data has been reset`));
    const since = server.mark();

    await find(spots[0], 1);
    await find(spots[1], 2);

    assert.deepEqual(tiers(since), [`2 ${player.username}`]);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
