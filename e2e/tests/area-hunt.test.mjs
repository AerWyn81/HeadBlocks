import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('area-hunt', {players: ['player']});

let spots;
let origin;

function inside(position) {
    return Math.abs(position.x - origin.x) <= 8 && Math.abs(position.z - origin.z) <= 8;
}

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

async function moveTo(x, z) {
    await server.console(`tp ${player.username} ${x + 0.5} ${origin.y} ${z + 0.5}`);
    await player.bot.waitForTicks(20);
}

test('a hunt confined to an area', async () => {
    origin = admin.bot.entity.position.floored();
    assert.match(await server.console('hb hunt create arena'), /has been created/);
    await admin.command('hb hunt select arena', /Active hunt set to arena/);

    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);
    await server.flushHuntFiles();
    assert.equal(Object.keys(server.readYaml('hunts/arena.yml').locations ?? {}).length, 2);

    server.editYaml('hunts/arena.yml', yaml => {
        yaml.setIn(['requirements'], yaml.createNode({
            mode: 'ALL',
            list: {
                0: {
                    type: 'area', blockExit: true, resetOnLeave: true, messageMode: 'CHAT',
                    area: {
                        type: 'cuboid', world: 'world',
                        min: {x: origin.x - 8, y: origin.y - 3, z: origin.z - 8},
                        max: {x: origin.x + 8, y: origin.y + 6, z: origin.z + 8},
                    },
                    returnPoint: {world: 'world', x: origin.x + 0.5, y: origin.y, z: origin.z + 0.5, yaw: 0, pitch: 0},
                },
            },
        }));
    });
    await moveTo(origin.x + 20, origin.z);
    await admin.command('hb reload', /successfully reloaded/);
});

test('a head cannot be placed outside the area, the selected hunt kept after a reload', async () => {
    await server.console(`tp ${admin.username} ${origin.x + 20.5} ${origin.y} ${origin.z + 0.5}`);
    await admin.bot.waitForTicks(20);
    const outside = admin.groundSpots(1)[0];

    await admin.placeHeads([outside], {expect: /Cannot place a head outside the area of hunt arena/});
    assert.notEqual(admin.blockAbove(outside).name, 'player_head');

    await server.console(`tp ${admin.username} ${origin.x + 0.5} ${origin.y} ${origin.z + 0.5}`);
    await admin.bot.waitForTicks(20);
});

test('a player entering the area is told how to leave it', async () => {
    const chat = player.mark();

    await moveTo(origin.x, origin.z);

    await player.waitForMessage(/You are entering the area of hunt .*Use \/hb leave to leave it/, {since: chat});
});

test('a player cannot get out of the area', async () => {
    await moveTo(origin.x + 20, origin.z);
    await player.bot.waitForTicks(40);

    assert.ok(inside(player.bot.entity.position), `sent back inside, now at ${player.bot.entity.position}`);
});

test('a head found inside the area counts', async () => {
    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('/hb leave resets the progress and frees the player', async () => {
    const chat = player.mark();
    await player.command('hb leave', /You have left the area/);
    await player.waitForMessage(/Your progress on hunt .* has been reset/, {since: chat});

    await moveTo(origin.x + 20, origin.z);
    await player.bot.waitForTicks(40);
    assert.ok(!inside(player.bot.entity.position), 'the player walked out freely');

    await moveTo(origin.x, origin.z);
    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
