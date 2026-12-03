import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, restart} = scenario('head-removal');

let spots;

test('an admin breaks a head to remove it', async () => {
    spots = admin.groundSpots(3);
    await admin.placeHeads(spots);

    const chat = admin.mark();
    await admin.breakHead(spots[1]);

    await admin.waitForMessage(/HeadBlock removed/, {since: chat});
    await admin.command('hb list', /HeadBlocks \(2\)/);
    await admin.command(`hb stats ${admin.username}`, new RegExp(`${admin.username}\\s*»\\s*0/2\\s*heads`));
});

test('a head removed right before a restart does not come back', async () => {
    await restart();

    await admin.command('hb list', /HeadBlocks \(2\)/);
    await admin.command(`hb stats ${admin.username}`, new RegExp(`${admin.username}\\s*»\\s*0/2\\s*heads`));
    assert.equal(admin.blockAbove(spots[1]).name, 'air');
    assert.equal(admin.blockAbove(spots[0]).name, 'player_head');
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
