import {test} from 'node:test';
import assert from 'node:assert/strict';
import path from 'node:path';
import {DatabaseSync} from 'node:sqlite';
import vec3 from 'vec3';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('hunt-place', {players: ['player']});

const RADIUS = 10;
let origin;

function groundOf(at) {
    return vec3(Math.floor(at.x), Math.floor(at.y) - 1, Math.floor(at.z));
}

function locations() {
    return Object.values(server.readYaml('hunts/scatter.yml').locations ?? {}).map(head => head.location);
}

test('a hunt with an area', async () => {
    origin = admin.bot.entity.position.floored();
    assert.match(await server.console('hb hunt create scatter'), /has been created/);
    assert.match(await server.console('hb hunt create nowhere'), /has been created/);

    server.editYaml('hunts/scatter.yml', yaml => {
        yaml.setIn(['requirements'], yaml.createNode({
            mode: 'ALL',
            list: {
                0: {
                    type: 'area', blockExit: false, resetOnLeave: false, messageMode: 'CHAT',
                    area: {
                        type: 'cuboid', world: 'world',
                        min: {x: origin.x - RADIUS, y: origin.y - 5, z: origin.z - RADIUS},
                        max: {x: origin.x + RADIUS, y: origin.y + 5, z: origin.z + RADIUS},
                    },
                },
            },
        }));
    });
    await admin.command('hb reload', /successfully reloaded/);
});

test('the command is refused without what it needs', async () => {
    assert.match(await server.console('hb hunt place scatter 2'), /can only be executed by a player/);
    await admin.command('hb hunt place scatter 2', /Hold a head from \/hb give/);

    await admin.holdHead();
    await admin.command('hb hunt place nowhere 2', /has no area requirement to place heads in/);
    await admin.command('hb hunt place scatter 2 sky', /Unknown option or block: sky/);
    await admin.command('hb hunt place scatter 2 on:NOPE', /Unknown option or block: on:NOPE/);
});

test('heads are scattered on the ground of the area', async () => {
    await admin.command('hb hunt place scatter 6 on:GRASS_BLOCK', /6\/6 head\(s\) placed in the area/, {timeout: 30_000});
    await server.flushHuntFiles();

    const placed = locations();
    assert.equal(placed.length, 6);
    assert.equal(new Set(placed.map(at => `${at.x},${at.y},${at.z}`)).size, 6, 'no two heads on the same spot');
    for (const at of placed) {
        assert.ok(Math.abs(Math.floor(at.x) - origin.x) <= RADIUS && Math.abs(Math.floor(at.z) - origin.z) <= RADIUS, `inside the area: ${JSON.stringify(at)}`);
        assert.equal(Math.floor(at.y), origin.y, 'on top of the ground');
        const ground = admin.bot.blockAt(groundOf(at));
        assert.equal(ground.name, 'grass_block');
        assert.equal(admin.bot.blockAt(ground.position.offset(0, 1, 0)).name, 'player_head');
    }
});

test('ground the hunt cannot use places nothing', async () => {
    await admin.holdHead();
    await admin.command('hb hunt place scatter 3 not:GRASS_BLOCK', /0\/3 head\(s\) placed in the area/, {timeout: 30_000});
    await admin.command('hb hunt place scatter 3 on:SAND', /0\/3 head\(s\) placed in the area/, {timeout: 30_000});
    await server.flushHuntFiles();
    assert.equal(locations().length, 6);
});

test('a scattered head can be found, and stays after a restart', async () => {
    const at = locations()[0];
    const ground = groundOf(at);
    const towardsCenter = Math.floor(at.x) > origin.x ? -1 : 1;
    await player.moveTo(Math.floor(at.x) + towardsCenter, origin.y, Math.floor(at.z));

    const chat = player.mark();
    await player.claimHead(ground);
    await player.waitForMessage(/You found a new head! \(1\/6\)/, {since: chat});

    await restart();
    await server.flushHuntFiles();
    assert.equal(locations().length, 6);
    await admin.command(`hb hunt progress scatter ${player.username}`, /1\/6/);
});

test('anywhere places heads inside the area without needing the surface', async () => {
    await admin.holdHead();
    await admin.command('hb hunt place scatter 2 anywhere', /2\/2 head\(s\) placed in the area/, {timeout: 30_000});
    await server.flushHuntFiles();

    const placed = locations();
    assert.equal(placed.length, 8);
    for (const at of placed) {
        assert.ok(Math.floor(at.y) >= origin.y - 5 && Math.floor(at.y) <= origin.y + 5, `inside the height of the area: ${JSON.stringify(at)}`);
    }
});

test('heads placed right before a stop are all saved in the hunt file and the database', async () => {
    await admin.holdHead();
    const reply = await admin.command('hb hunt place scatter 300 anywhere', /\d+\/300 head\(s\) placed in the area/, {timeout: 60_000});
    const placed = Number(reply.match(/(\d+)\/300/)[1]);
    assert.ok(placed >= 250, `most of the heads placed: ${placed}`);

    let inFile;
    let inDatabase;
    await restart({
        whileStopped: () => {
            inFile = Object.keys(server.readYaml('hunts/scatter.yml').locations ?? {});
            const database = new DatabaseSync(path.join(server.pluginDir, 'headblocks.db'), {readOnly: true});
            const stored = new Set(database.prepare('SELECT hUUID FROM hb_heads').all().map(row => row.hUUID));
            database.close();
            inDatabase = inFile.filter(uuid => stored.has(uuid));
        },
    });

    assert.equal(inFile.length, 8 + placed);
    assert.equal(inDatabase.length, inFile.length);
});

test('too many heads at once are refused', async () => {
    const before = locations().length;
    await admin.command('hb hunt place scatter 1001', /At most 1000 heads can be placed at once/);
    await server.flushHuntFiles();
    assert.equal(locations().length, before);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
