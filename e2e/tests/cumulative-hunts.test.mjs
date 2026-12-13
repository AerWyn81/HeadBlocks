import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import YAML from 'yaml';
import {HEAD_TEXTURE} from '../lib/bot.mjs';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('cumulative-hunts', {players: ['player']});

const ORDER = /Another HeadBlock needs to be found before this one/;

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

function day(offset) {
    const date = new Date(Date.now() + offset * 24 * 3600 * 1000);
    const pad = value => String(value).padStart(2, '0');
    return `${pad(date.getMonth() + 1)}/${pad(date.getDate())}/${date.getFullYear()}`;
}

async function freshArea() {
    const base = admin.bot.entity.position.floored();
    await admin.moveTo(base.x + 30, base.y, base.z);
    await player.teleportTo(admin);
    return admin.bot.entity.position.floored();
}

async function orderedHunt(id, spots, behaviors) {
    assert.match(await server.console(`hb hunt create ${id}`), /has been created/);
    await admin.command(`hb hunt select ${id}`, /Active hunt set to/);
    await admin.placeHeads(spots);
    await server.flushHuntFiles();

    const hunt = server.readYaml(`hunts/${id}.yml`);
    server.editYaml(`hunts/${id}.yml`, yaml => {
        yaml.setIn(['behaviors'], yaml.createNode({...behaviors, ordered: {}}));
        for (const [uuid, location] of Object.entries(hunt.locations)) {
            const index = spots.findIndex(ground =>
                ground.x === Math.floor(location.location.x) && ground.z === Math.floor(location.location.z));
            yaml.setIn(['locations', uuid, 'orderIndex'], index + 1);
        }
    });
    await admin.command('hb reload', /successfully reloaded/);
}

test('ordered + timed: the run starts on the plate, then the heads are found in order', async () => {
    const origin = await freshArea();
    const plate = origin.offset(0, 0, -2);
    await server.console(`setblock ${plate.x} ${plate.y} ${plate.z} minecraft:stone_pressure_plate`);

    const spots = admin.groundSpots(3);
    await orderedHunt('sprint', spots, {
        timed: {
            startPlate: {world: 'world', x: plate.x, y: plate.y, z: plate.z},
            repeatable: true,
            limitSeconds: 120,
            resetOnExpire: false
        },
    });

    await claim(spots[0], /must step on the start plate/);

    const chat = player.mark();
    await server.console(`tp ${player.username} ${plate.x + 0.5} ${plate.y} ${plate.z + 0.5} 45 0`);
    await player.waitForMessage(/Timer started for hunt sprint/, {since: chat});
    await player.teleportTo(admin);
    await player.bot.waitForTicks(30);

    await claim(spots[1], ORDER);
    await claim(spots[0], /You found a new head! \(1\/3\)/);
    await claim(spots[2], ORDER);
    await claim(spots[1], /You found a new head! \(2\/3\)/);
    await claim(spots[2], /Run complete! Your time: .+ for hunt sprint/);
    await server.console('hb hunt disable sprint');
});

test('ordered + scheduled: the order applies while the hunt is open, nothing once it is closed', async () => {
    await freshArea();
    const spots = admin.groundSpots(3);
    await orderedHunt('advent', spots, {scheduled: {mode: 'range', start: {date: day(-1)}, end: {date: day(2)}}});

    await claim(spots[1], ORDER);
    await claim(spots[0], /You found a new head! \(1\/3\)/);

    server.editYaml('hunts/advent.yml', yaml => {
        yaml.setIn(['behaviors', 'scheduled', 'start'], yaml.createNode({date: day(2)}));
        yaml.setIn(['behaviors', 'scheduled', 'end'], yaml.createNode({date: day(4)}));
    });
    await admin.command('hb reload', /successfully reloaded/);

    await claim(spots[1], /has not started yet/);
    await server.console('hb hunt disable advent');
});

test('spawn + ordered: spawned heads have no order, ordered is ignored', async () => {
    await freshArea();
    const spots = admin.groundSpots(3);
    const since = server.mark();
    const hunt = {
        id: 'shared', displayName: 'Shared', state: 'ACTIVE', priority: 1, icon: 'CHEST_MINECART',
        behaviors: {
            ordered: {},
            spawn: {
                placement: 'POINTS',
                points: spots.map(ground => ({world: 'world', x: ground.x, y: ground.y + 1, z: ground.z})),
                active: 2, goal: 2, completion: 'PER_PLAYER', afterGoal: 'DENY',
                respawn: {onFind: {enabled: false, delay: {min: 0, max: 0}}, onStart: true},
                templates: {basic: {weight: 1, content: {kind: 'HEAD', value: HEAD_TEXTURE}}},
            },
        },
    };
    fs.writeFileSync(path.join(server.pluginDir, 'hunts', 'shared.yml'), YAML.stringify(hunt));
    await admin.command('hb reload', /successfully reloaded/);
    await server.waitForLog(/shared: the ordered behavior cannot be combined with spawned heads/, {since});

    let present = [];
    for (let i = 0; i < 40 && present.length !== 2; i++) {
        await player.bot.waitForTicks(5);
        present = spots.filter(ground => player.blockAbove(ground)?.name === 'player_head');
    }
    assert.equal(present.length, 2, 'both spawned heads are there');

    await claim(present[1], /You found a new head! \(1\/2\)/);
    await claim(present[0], /You found a new head! \(2\/2\)/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
