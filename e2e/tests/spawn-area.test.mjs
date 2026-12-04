import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import YAML from 'yaml';
import {HEAD_TEXTURE} from '../lib/bot.mjs';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('spawn-area', {players: ['player']});

const RADIUS = 2;
let center;

function columns() {
    const result = [];
    for (let dx = -RADIUS; dx <= RADIUS; dx++) {
        for (let dz = -RADIUS; dz <= RADIUS; dz++) {
            result.push(center.offset(dx, -1, dz));
        }
    }
    return result;
}

function headSpots() {
    return columns().filter(ground => player.blockAbove(ground)?.name === 'player_head');
}

function strayHeads() {
    const found = [];
    for (let dx = -RADIUS - 4; dx <= RADIUS + 4; dx++) {
        for (let dz = -RADIUS - 4; dz <= RADIUS + 4; dz++) {
            for (let dy = -2; dy <= 3; dy++) {
                const position = center.offset(dx, dy, dz);
                const inside = Math.abs(dx) <= RADIUS && Math.abs(dz) <= RADIUS && dy === 0;
                if (!inside && player.bot.blockAt(position)?.name === 'player_head') {
                    found.push(position);
                }
            }
        }
    }
    return found;
}

async function waitForHeads(count) {
    for (let i = 0; i < 40; i++) {
        if (headSpots().length === count) {
            return headSpots();
        }
        await player.bot.waitForTicks(5);
    }
    assert.equal(headSpots().length, count, 'heads present in the area');
}

async function find(count) {
    const ground = (await waitForHeads(2))[0];
    const chat = player.mark();
    await player.claimHead(ground);
    await player.waitForMessage(new RegExp(`You found a new head! \\(${count}/3\\)`), {since: chat});
}

test('a spawn hunt drawing its heads in its area', async () => {
    const origin = admin.bot.entity.position.floored();
    center = origin.offset(12, 0, 0);
    const hunt = {
        id: 'arena',
        displayName: 'Arena',
        state: 'ACTIVE',
        priority: 1,
        icon: 'CHEST_MINECART',
        requirements: {
            mode: 'ALL',
            list: {
                0: {
                    type: 'area', blockExit: false, resetOnLeave: false, messageMode: 'CHAT',
                    area: {
                        type: 'cuboid', world: 'world',
                        min: {x: center.x - RADIUS, y: center.y - 2, z: center.z - RADIUS},
                        max: {x: center.x + RADIUS, y: center.y + 3, z: center.z + RADIUS},
                    },
                },
            },
        },
        behaviors: {
            spawn: {
                placement: 'AREA',
                surface: true,
                active: 2,
                goal: 3,
                completion: 'PER_PLAYER',
                afterGoal: 'DENY',
                scoring: 'POINTS',
                respawn: {onFind: {enabled: true, delay: {min: 0, max: 0}}, onStart: true},
                templates: {basic: {weight: 1, points: 2.5, content: {kind: 'HEAD', value: HEAD_TEXTURE}}},
            },
        },
    };
    fs.writeFileSync(path.join(server.pluginDir, 'hunts', 'arena.yml'), YAML.stringify(hunt));

    await server.console(`tp ${admin.username} ${center.x + 0.5} ${center.y} ${center.z + RADIUS + 3.5}`);
    await server.console(`tp ${player.username} ${center.x + 0.5} ${center.y} ${center.z + 0.5}`);
    await player.bot.waitForTicks(20);
    await admin.command('hb reload', /successfully reloaded/);

    await waitForHeads(2);
    assert.deepEqual(strayHeads(), [], 'no head outside the area surface');
});

test('a found head is drawn again inside the area', async () => {
    await find(1);

    await waitForHeads(2);
    assert.deepEqual(strayHeads(), []);
});

test('the points of the player are shown in the hunt top and the progress', async () => {
    await find(2);

    await admin.command('hb hunt top arena', /Top - Arena/);
    await admin.waitForMessage(new RegExp(`1 - ${player.username} \\(5\\)`));
    await admin.command(`hb progress ${player.username}`, /Score: 5 point/);
});

test('the heads and the score survive a restart', async () => {
    const present = headSpots().map(ground => `${ground.x},${ground.z}`).sort();

    await restart();
    await server.console(`tp ${player.username} ${center.x + 0.5} ${center.y} ${center.z + 0.5}`);
    await player.bot.waitForTicks(20);

    assert.deepEqual((await waitForHeads(2)).map(ground => `${ground.x},${ground.z}`).sort(), present);
    const since = admin.mark();
    await admin.command('hb hunt top arena', /Top - Arena/);
    await admin.waitForMessage(new RegExp(`1 - ${player.username} \\(5\\)`), {since});
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
