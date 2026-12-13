import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import YAML from 'yaml';
import {HEAD_TEXTURE} from '../lib/bot.mjs';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('folia', {players: ['player'], platform: 'folia'});

let spots;
let points;

function spawnedHeads() {
    return points.filter(ground => player.blockAbove(ground)?.name === 'player_head');
}

async function waitForSpawnedHeads(count) {
    for (let i = 0; i < 40; i++) {
        if (spawnedHeads().length === count) {
            return spawnedHeads();
        }
        await player.bot.waitForTicks(5);
    }
    assert.equal(spawnedHeads().length, count, 'heads present at the spawn points');
}

test('the plugin starts on Folia', async () => {
    await server.waitForLog(/Folia/i, {timeout: 1000});
    await admin.command('hb version', /HeadBlocks/);
});

test('a player finds a placed head and gets its reward', async () => {
    server.editYaml('hunts/default.yml', yaml => {
        yaml.setIn(['config', 'headClick', 'commands'], ['say HB reward %player%']);
    });
    await admin.command('hb reload', /successfully reloaded/);

    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);

    const since = server.mark();
    const chat = player.mark();
    await player.claimHead(spots[0]);
    await player.waitForMessage(/You found a new head! \(1\/2\)/, {since: chat});
    await server.waitForLog(new RegExp(`HB reward ${player.username}`), {since});
});

test('a reload from the console replaces the holograms without leftovers', async () => {
    const holograms = () => Object.values(player.bot.entities).filter(entity => entity.name === 'text_display').length;
    const waitForHolograms = async count => {
        for (let i = 0; i < 40 && holograms() !== count; i++) {
            await player.bot.waitForTicks(5);
        }
        assert.equal(holograms(), count, 'holograms above the heads');
    };
    await waitForHolograms(spots.length);
    const since = server.mark();

    await server.flushHuntFiles();
    await player.bot.waitForTicks(40);

    await waitForHolograms(spots.length);
    assert.deepEqual(server.errors(since), []);
});

test('a spawn hunt draws and moves its heads', async () => {
    points = admin.groundSpots(3, 5);
    const hunt = {
        id: 'race',
        displayName: 'Race',
        state: 'ACTIVE',
        priority: 1,
        icon: 'CHEST_MINECART',
        behaviors: {
            spawn: {
                placement: 'POINTS',
                points: points.map(ground => ({world: 'world', x: ground.x, y: ground.y + 1, z: ground.z})),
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

    const before = await waitForSpawnedHeads(2);
    const chat = player.mark();
    await player.claimHead(before[0]);
    await player.waitForMessage(/You found a new head! \(1\/2\)/, {since: chat});
    await waitForSpawnedHeads(2);
});

test('heads, progress and spawned heads survive a restart', async () => {
    const present = spawnedHeads().map(ground => `${ground.x},${ground.z}`).sort();

    await restart();

    assert.deepEqual((await waitForSpawnedHeads(2)).map(ground => `${ground.x},${ground.z}`).sort(), present);
    await admin.command(`hb hunt progress default ${player.username}`, /1\/2/);
    await admin.command(`hb hunt progress race ${player.username}`, /1\/2/);

    const chat = player.mark();
    await player.claimHead(spots[1]);
    await player.waitForMessage(/You found a new head! \(2\/2\)/, {since: chat});
});

function withArea(hunt, radius) {
    const origin = admin.bot.entity.position.floored();
    server.editYaml(`hunts/${hunt}.yml`, yaml => {
        yaml.deleteIn(['behaviors', 'scheduled']);
        yaml.setIn(['requirements'], yaml.createNode({
            mode: 'ALL',
            list: {
                0: {
                    type: 'area', blockExit: false, resetOnLeave: false, messageMode: 'CHAT',
                    area: {
                        type: 'cuboid', world: 'world',
                        min: {x: origin.x - radius, y: origin.y - 3, z: origin.z - radius},
                        max: {x: origin.x + radius, y: origin.y + 3, z: origin.z + radius}
                    }
                }
            },
        }));
    });
    return origin;
}

async function headsOf(hunt, count) {
    for (let i = 0; i < 60; i++) {
        const reply = await server.console('hb hunt list');
        if (Number(reply.match(new RegExp(`- ${hunt} \\(.*Heads: (\\d+)`))?.[1] ?? 0) >= count) {
            break;
        }
        await admin.bot.waitForTicks(10);
    }
    await server.flushHuntFiles();
    return Object.keys(server.readYaml(`hunts/${hunt}.yml`)?.locations ?? {});
}

test('heads per player fill their pool on the region threads', async () => {
    assert.match(await server.console('hb hunt create gifts christmas'), /has been created/);
    withArea('gifts', 12);
    server.editYaml('hunts/gifts.yml', yaml => {
        yaml.setIn(['behaviors', 'spawn', 'pool'], 6);
        yaml.setIn(['behaviors', 'spawn', 'goal'], 2);
    });
    await admin.command('hb reload', /successfully reloaded/);

    assert.equal((await headsOf('gifts', 6)).length, 6);
});

test('hunt place scatters heads on the region threads', async () => {
    assert.match(await server.console('hb hunt create scatter'), /has been created/);
    withArea('scatter', 12);
    await admin.command('hb reload', /successfully reloaded/);
    await admin.holdHead();

    await admin.command('hb hunt place scatter 8', /8\/8 head\(s\) placed in the area/, {timeout: 30_000});
    assert.equal((await headsOf('scatter', 8)).length, 8);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
