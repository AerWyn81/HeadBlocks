import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin} = scenario('per-player-lifecycle', {});

const RADIUS = 10;
const MODE = 4;
const POOL = 10;
const VALIDATE = 43;

function nextWindow(action) {
    const opened = new Promise((resolve, reject) => {
        const timer = setTimeout(() => reject(new Error('No menu opened')), 10_000);
        admin.bot.once('windowOpen', window => {
            clearTimeout(timer);
            resolve(window);
        });
    });
    return Promise.resolve(action()).then(() => opened);
}

function click(slot, {right = false, shift = false} = {}) {
    return nextWindow(() => admin.bot.clickWindow(slot, right ? 1 : 0, shift ? 1 : 0));
}

async function headsOf(hunt) {
    await server.flushHuntFiles();
    return Object.keys(server.readYaml(`hunts/${hunt}.yml`)?.locations ?? {});
}

async function headCount(hunt) {
    const reply = await server.console('hb hunt list');
    return Number(reply.match(new RegExp(`- ${hunt} \\(.*Heads: (\\d+)`))?.[1] ?? 0);
}

async function waitForHeads(hunt, count) {
    let found = 0;
    for (let i = 0; i < 120; i++) {
        found = await headCount(hunt);
        if (found === count) {
            const heads = await headsOf(hunt);
            assert.equal(heads.length, count, `heads of ${hunt} in its file`);
            return heads;
        }
        await admin.bot.waitForTicks(10);
    }
    assert.fail(`expected ${count} heads in ${hunt}, found ${found}`);
}

function perPlayerHunt(name, {pool, goal, radius = RADIUS}) {
    const origin = admin.bot.entity.position.floored();
    server.editYaml(`hunts/${name}.yml`, yaml => {
        yaml.deleteIn(['behaviors', 'scheduled']);
        yaml.setIn(['behaviors', 'spawn', 'pool'], pool);
        yaml.setIn(['behaviors', 'spawn', 'goal'], goal);
        yaml.setIn(['requirements'], yaml.createNode({
            mode: 'ALL',
            list: {
                0: {
                    type: 'area', blockExit: false, resetOnLeave: false, messageMode: 'CHAT',
                    area: {
                        type: 'cuboid', world: 'world',
                        min: {x: origin.x - radius, y: origin.y - 5, z: origin.z - radius},
                        max: {x: origin.x + radius, y: origin.y + 5, z: origin.z + radius}
                    }
                }
            },
        }));
    });
}

async function openConfig(hunt) {
    return nextWindow(() => admin.bot.chat(`/hb spawn ${hunt} config`));
}

async function saveAndConfirmConfig(hunt) {
    const chat = admin.mark();
    await admin.bot.clickWindow(VALIDATE, 0, 0);
    await admin.waitForMessage(/config --confirm/, {since: chat});
    await admin.command(`hb spawn ${hunt} config --confirm`, /saved/);
}

test('a per player hunt places its pool', async () => {
    assert.match(await server.console('hb hunt create gifts christmas'), /has been created/);
    perPlayerHunt('gifts', {pool: 4, goal: 2});
    await admin.command('hb reload', /successfully reloaded/);

    await waitForHeads('gifts', 4);
});

test('a bigger pool saved from the menu places the missing heads', async () => {
    const menu = await openConfig('gifts');
    assert.equal(menu.slots[POOL].name, 'chest_minecart', 'heads placed in per player mode');
    for (const slot of [12, 14, 28, 37]) {
        assert.equal(menu.slots[slot].name, 'light_gray_stained_glass_pane', `shared option ${slot} greyed out`);
    }
    await click(POOL);
    await click(POOL);
    await saveAndConfirmConfig('gifts');

    await waitForHeads('gifts', 6);
    assert.equal(server.readYaml('hunts/gifts.yml').behaviors.spawn.pool, 6);
});

test('spawn add places more heads in the pool', async () => {
    await server.console('hb spawn gifts add 2');
    await waitForHeads('gifts', 8);
});

test('switching the hunt to shared removes the heads placed per player', async () => {
    const pooled = await headsOf('gifts');
    assert.ok(pooled.length > 0);

    const menu = await openConfig('gifts');
    assert.equal(menu.slots[MODE].name, 'ender_eye', 'per player mode');
    await click(MODE);
    assert.equal(admin.bot.currentWindow.slots[MODE].name, 'ender_pearl', 'shared mode');
    await saveAndConfirmConfig('gifts');

    await admin.bot.waitForTicks(20);
    const left = await headsOf('gifts');
    assert.deepEqual(left.filter(uuid => pooled.includes(uuid)), [], 'no head of the pool is left');
});

test('deleting a hunt while its pool is being placed leaves no head behind', async () => {
    assert.match(await server.console('hb hunt create big christmas'), /has been created/);
    perPlayerHunt('big', {pool: 300, goal: 2, radius: 30});
    await admin.command('hb reload', /successfully reloaded/);

    assert.match(await server.console('hb hunt delete big --confirm'), /delet/i);
    await admin.bot.waitForTicks(200);
    await server.flushHuntFiles();

    assert.equal(server.readYaml('hunts/big.yml'), null, 'the hunt file is not written again');
    assert.doesNotMatch(await server.console('hb hunt list'), /\bbig\b/);
});

test('a reroll while the pool is being placed ends with a full pool', async () => {
    assert.match(await server.console('hb hunt create roll christmas'), /has been created/);
    perPlayerHunt('roll', {pool: 60, goal: 2, radius: 30});
    await admin.command('hb reload', /successfully reloaded/);

    await server.console('hb spawn roll reroll');
    await waitForHeads('roll', 60);
    await admin.bot.waitForTicks(100);
    assert.equal((await headsOf('roll')).length, 60, 'the first placement did not add more heads');
});

test('a reload while the pool is being placed still ends with a full pool', async () => {
    assert.match(await server.console('hb hunt create cut christmas'), /has been created/);
    perPlayerHunt('cut', {pool: 60, goal: 2, radius: 30});
    await admin.command('hb reload', /successfully reloaded/);

    await admin.command('hb reload', /successfully reloaded/, {settle: false});
    assert.ok(await headCount('cut') < 60, 'the reload stopped the placement');

    await waitForHeads('cut', 60);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
