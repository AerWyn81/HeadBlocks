import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('ordered-hunt', {players: ['player']});

let spots;

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

test('an ordered hunt with three heads', async () => {
    assert.match(await server.console('hb hunt create ordered'), /has been created/);
    await admin.command('hb hunt select ordered', /Active hunt set to ordered/);

    spots = admin.groundSpots(3);
    await admin.placeHeads(spots);
    await server.flushHuntFiles();
    const hunt = server.readYaml('hunts/ordered.yml');
    assert.equal(Object.keys(hunt.locations ?? {}).length, 3);

    server.editYaml('hunts/ordered.yml', yaml => {
        yaml.setIn(['behaviors'], yaml.createNode({ordered: {}}));
        for (const [uuid, location] of Object.entries(hunt.locations)) {
            const index = spots.findIndex(ground =>
                ground.x === Math.floor(location.location.x) && ground.z === Math.floor(location.location.z));
            assert.notEqual(index, -1, `head ${uuid} matches a placed spot`);
            yaml.setIn(['locations', uuid, 'orderIndex'], index + 1);
        }
    });
    await admin.command('hb reload', /successfully reloaded/);
});

test('a head cannot be found before the previous ones', async () => {
    await claim(spots[1], /Another HeadBlock needs to be found before this one/);
    await claim(spots[2], /Another HeadBlock needs to be found before this one/);
});

test('heads are found in their order', async () => {
    await claim(spots[0], /You found a new head! \(1\/3\)/);
    await claim(spots[2], /Another HeadBlock needs to be found before this one/);
    await claim(spots[1], /You found a new head! \(2\/3\)/);
    await claim(spots[2], /You found a new head! \(3\/3\)/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
