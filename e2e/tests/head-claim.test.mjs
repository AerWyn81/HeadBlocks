import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('head-claim', {players: ['player']});

let spots;

test('a reward command set in the hunt file is loaded by a reload', async () => {
    server.editYaml('hunts/default.yml', yaml => {
        yaml.setIn(['config', 'headClick', 'commands'], ['say HB reward %player%']);
    });

    await admin.command('hb reload', /successfully reloaded/);

    spots = admin.groundSpots(3);
    await admin.placeHeads(spots);
});

test('a player finds a head and gets its reward', async () => {
    const since = server.mark();
    const chat = player.mark();

    await player.claimHead(spots[0]);

    await player.waitForMessage(/You found a new head! \(1\/3\)/, {since: chat});
    await server.waitForLog(new RegExp(`HB reward ${player.username}`), {since});
});

test('the same head cannot be found twice', async () => {
    const since = server.mark();
    const chat = player.mark();

    await player.claimHead(spots[0]);

    await player.waitForMessage(/already clicked on this head/, {since: chat});
    await player.bot.waitForTicks(20);
    assert.equal(server.logs.slice(since).filter(line => /HB reward/.test(line)).length, 0);
});

test('the progress survives a restart', async () => {
    await admin.command(`hb stats ${player.username}`, new RegExp(`${player.username}\\s*»\\s*1/3\\s*heads`));

    await restart();

    await admin.command(`hb stats ${player.username}`, new RegExp(`${player.username}\\s*»\\s*1/3\\s*heads`));
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
