import {test} from 'node:test';
import assert from 'node:assert/strict';
import vec3 from 'vec3';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, alice, bob, restart} = scenario('christmas-hunt', {players: ['alice', 'bob']});

const RADIUS = 10;
let origin;
let gifts;
const draws = new Map();

function containsInOrder(heard, expected) {
    let next = 0;
    for (const pitch of heard) {
        if (pitch === expected[next]) {
            next++;
        }
    }
    return next === expected.length;
}

function key(gift) {
    return `${gift.x},${gift.z}`;
}

function sees(bot, gift) {
    return Object.values(bot.bot.entities).some(entity => entity.name === 'block_display'
        && Math.floor(entity.position.x + 1e-3) === gift.x
        && Math.floor(entity.position.z + 1e-3) === gift.z);
}

async function seesAfterAWhile(bot, gift, expected) {
    for (let i = 0; i < 30; i++) {
        if (sees(bot, gift) === expected) {
            return expected;
        }
        await bot.bot.waitForTicks(5);
    }
    return sees(bot, gift);
}

async function near(bot, gift, distance) {
    const towardsCenter = gift.x > origin.x ? -1 : 1;
    await bot.moveTo(gift.x + towardsCenter * distance, origin.y, gift.z);
}

async function placedGifts(count) {
    for (let i = 0; i < 40; i++) {
        await server.flushHuntFiles();
        const locations = Object.values(server.readYaml('hunts/christmas.yml').locations ?? {});
        if (locations.length === count) {
            return locations.map(head => ({
                x: Math.floor(head.location.x),
                y: Math.floor(head.location.y),
                z: Math.floor(head.location.z)
            }));
        }
        await admin.bot.waitForTicks(10);
    }
    assert.fail('the pool was not placed');
}

test('the christmas preset places its pool of gifts in the area', async () => {
    origin = admin.bot.entity.position.floored();
    assert.match(await server.console('hb hunt create christmas christmas'), /has been created/);

    server.editYaml('hunts/christmas.yml', yaml => {
        yaml.deleteIn(['behaviors', 'scheduled']);
        yaml.setIn(['behaviors', 'spawn', 'pool'], 4);
        yaml.setIn(['behaviors', 'spawn', 'goal'], 2);
        yaml.setIn(['requirements'], yaml.createNode({
            mode: 'ALL',
            list: {
                0: {
                    type: 'area', blockExit: false, resetOnLeave: false, messageMode: 'CHAT',
                    area: {
                        type: 'cuboid', world: 'world',
                        min: {x: origin.x - RADIUS, y: origin.y - 5, z: origin.z - RADIUS},
                        max: {x: origin.x + RADIUS, y: origin.y + 5, z: origin.z + RADIUS}
                    }
                }
            },
        }));
    });
    await admin.command('hb reload', /successfully reloaded/);

    gifts = await placedGifts(4);
    for (const gift of gifts) {
        assert.ok(Math.abs(gift.x - origin.x) <= RADIUS && Math.abs(gift.z - origin.z) <= RADIUS, 'inside the area');
    }
    await server.console(`tp ${admin.username} ${origin.x + 60} ${origin.y} ${origin.z}`);
});

test('each player sees only their own 2 gifts, up close', async () => {
    for (const bot of [alice, bob]) {
        const mine = [];
        for (const gift of gifts) {
            await near(bot, gift, 2);
            if (await seesAfterAWhile(bot, gift, true)) {
                mine.push(key(gift));
            }
        }
        assert.equal(mine.length, 2, `${bot.username} sees 2 gifts`);
        draws.set(bot.username, mine);
    }
});

test('far from her gift, alice does not see it but the action bar tells her it is close', async () => {
    const gift = gifts.find(candidate => draws.get('alice').includes(key(candidate)));
    await near(alice, gift, 8);

    assert.equal(await seesAfterAWhile(alice, gift, false), false);
    await alice.waitForMessage(/A gift is close!/, {since: alice.mark(), timeout: 15_000});
});

test('finding a gift shows the title, launches a firework, plays the tune, and hides it for her only', async () => {
    const gift = gifts.find(candidate => draws.get('alice').includes(key(candidate)));
    await near(alice, gift, 2);
    await seesAfterAWhile(alice, gift, true);

    const chat = alice.mark();
    const titles = alice.titles.length;
    const sounds = alice.sounds.length;
    const spawned = alice.spawned.length;
    await alice.claimEntityHead(vec3(gift.x, gift.y - 1, gift.z));
    await alice.waitForMessage(/You found a gift! \(1\/2\)/, {since: chat});
    await alice.bot.waitForTicks(100);

    assert.ok(alice.titles.slice(titles).some(title => /Found!/.test(title.text)), 'title shown');
    assert.ok(alice.spawned.slice(spawned).includes('firework_rocket'), 'firework launched');
    const heard = alice.sounds.slice(sounds).map(sound => sound.pitch.toFixed(2));
    assert.ok(containsInOrder(heard, ['0.89', '0.89', '0.89', '0.89', '0.89', '0.89', '0.89', '1.06', '0.71', '0.79', '0.89']), `tune heard: ${heard}`);

    assert.equal(await seesAfterAWhile(alice, gift, false), false, 'found gift hidden for alice');
    if (draws.get('bob').includes(key(gift))) {
        await near(bob, gift, 2);
        assert.equal(await seesAfterAWhile(bob, gift, true), true, 'still there for bob');
    }
});

test('the draws are the same after a restart', async () => {
    await restart();

    const remaining = gifts.find(candidate => draws.get('alice').includes(key(candidate))
        && candidate !== gifts.find(first => draws.get('alice').includes(key(first))));
    const notMine = gifts.find(candidate => !draws.get('alice').includes(key(candidate)));
    await near(alice, remaining, 2);
    assert.equal(await seesAfterAWhile(alice, remaining, true), true, 'her other gift is still hers');
    await near(alice, notMine, 2);
    assert.equal(await seesAfterAWhile(alice, notMine, false), false, 'the others are still hidden');
    await admin.command(`hb hunt progress christmas ${alice.username}`, /1\/2/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
