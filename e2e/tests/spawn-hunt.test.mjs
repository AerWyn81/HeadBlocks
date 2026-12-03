import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import YAML from 'yaml';
import {HEAD_TEXTURE} from '../lib/bot.mjs';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('spawn-hunt', {players: ['player']});

let spots;

function headSpots() {
    return spots.filter(ground => player.blockAbove(ground)?.name === 'player_head');
}

function key(ground) {
    return `${ground.x},${ground.y},${ground.z}`;
}

async function waitForHeads(count) {
    for (let i = 0; i < 40; i++) {
        if (headSpots().length === count) {
            return headSpots();
        }
        await player.bot.waitForTicks(5);
    }
    assert.equal(headSpots().length, count, 'heads present at the spawn points');
}

test('a spawn hunt shows its active heads on its points', async () => {
    spots = admin.groundSpots(3);
    const hunt = {
        id: 'race',
        displayName: 'Race',
        state: 'ACTIVE',
        priority: 1,
        icon: 'CHEST_MINECART',
        behaviors: {
            spawn: {
                placement: 'POINTS',
                points: spots.map(ground => ({world: 'world', x: ground.x, y: ground.y + 1, z: ground.z})),
                active: 2,
                goal: 2,
                completion: 'PER_PLAYER',
                afterGoal: 'DENY',
                respawn: {onFind: {enabled: true, delay: {min: 0, max: 0}}, onStart: true},
                templates: {basic: {weight: 1, content: {kind: 'HEAD', value: HEAD_TEXTURE}}},
            },
        },
    };
    fs.writeFileSync(path.join(server.pluginDir, 'hunts', 'race.yml'), YAML.stringify(hunt));

    await admin.command('hb reload', /successfully reloaded/);

    await waitForHeads(2);
});

test('a found head disappears and another one appears', async () => {
    const before = headSpots();
    const chat = player.mark();

    await player.claimHead(before[0]);

    await player.waitForMessage(/You found a new head! \(1\/2\)/, {since: chat});
    const after = await waitForHeads(2);
    assert.ok(!after.some(ground => key(ground) === key(before[0])), 'the found head moved elsewhere');
});

test('the heads stay the same after a reload and a restart', async () => {
    const present = headSpots().map(key).sort();

    await admin.command('hb reload', /successfully reloaded/);
    assert.deepEqual((await waitForHeads(2)).map(key).sort(), present);

    await restart();
    assert.deepEqual((await waitForHeads(2)).map(key).sort(), present);
});

test('a player who reached the goal cannot find more heads', async () => {
    const chat = player.mark();
    await player.claimHead(headSpots()[0]);
    await player.waitForMessage(/You found a new head! \(2\/2\)/, {since: chat});

    const denied = player.mark();
    await player.claimHead((await waitForHeads(2))[0]);
    await player.waitForMessage(/already found all the heads required for hunt Race/, {since: denied});
    await player.bot.waitForTicks(20);
    assert.ok(!player.messages.slice(denied).some(message => /You found a new head/.test(message)));
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
