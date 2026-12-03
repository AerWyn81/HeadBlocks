import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, restart} = scenario('head-count');

async function expectHeadCount(count) {
    await admin.command(`hb stats ${admin.username}`, new RegExp(`${admin.username}\\s*»\\s*0/${count}\\s*heads`));
    await admin.command('hb list', new RegExp(`HeadBlocks \\(${count}\\)`));
}

test('heads placed before a reload are still counted', async () => {
    const spots = admin.groundSpots(6);

    await admin.placeHeads(spots.slice(0, 4));
    await expectHeadCount(4);

    await admin.command('hb reload', /successfully reloaded/);
    await admin.placeHeads(spots.slice(4));

    await expectHeadCount(6);
});

test('the head count survives a restart', async () => {
    await restart();

    await expectHeadCount(6);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
