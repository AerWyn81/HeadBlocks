import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('requirements', {players: ['player']});

let spots;

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

test('a hunt requiring a permission', async () => {
    server.editYaml('hunts/default.yml', yaml => {
        yaml.setIn(['requirements'], yaml.createNode({
            mode: 'ALL',
            list: {0: {type: 'permission', permission: 'headblocks.vip'}},
        }));
    });
    await admin.command('hb reload', /successfully reloaded/);

    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);
});

test('a player without the permission is told what is missing', async () => {
    const since = server.mark();

    await claim(spots[0], /You lack the permission headblocks\.vip/);

    await player.bot.waitForTicks(20);
    assert.ok(!player.messages.some(message => /You found a new head/.test(message)));
    assert.ok(!server.logs.slice(since).some(line => /Gave .* to player/.test(line)), 'no reward without the permission');
});

test('the same player can play once granted the permission', async () => {
    await server.console(`op ${player.username}`);

    await claim(spots[0], /You found a new head! \(1\/2\)/);

    await server.console(`deop ${player.username}`);
    await claim(spots[1], /You lack the permission headblocks\.vip/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
