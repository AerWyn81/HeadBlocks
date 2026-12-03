import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('display-rendering', {players: ['player']});

let spots;

async function claimEntity(ground, expected) {
    const chat = player.mark();
    await player.claimEntityHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

async function waitForEntities(name, present) {
    for (let i = 0; i < 40; i++) {
        if (spots.every(ground => Boolean(player.entityAt(ground, name)) === present)) {
            return;
        }
        await player.bot.waitForTicks(5);
    }
    assert.fail(`${name} entities should be ${present ? 'present' : 'absent'} at every head`);
}

test('placed heads are converted to display entities', async () => {
    assert.match(await server.console('hb hunt create shown'), /has been created/);
    await admin.command('hb hunt select shown', /Active hunt set to shown/);
    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);

    await admin.command('hb hunt rendering shown display', /now rendered as display: 2 converted, 0 unchanged, 0 kept/);

    await waitForEntities('item_display', true);
    await waitForEntities('interaction', true);
    assert.deepEqual(spots.map(ground => admin.blockAbove(ground).name), ['air', 'air']);
});

test('a player finds a head rendered as an entity', async () => {
    await claimEntity(spots[0], /You found a new head! \(1\/2\)/);
    await claimEntity(spots[0], /already clicked on this head/);
});

test('entity heads come back after a restart without duplicates', async () => {
    await restart();

    await waitForEntities('item_display', true);
    for (const ground of spots) {
        const displays = Object.values(player.bot.entities).filter(entity => entity.name === 'item_display'
            && entity.position.distanceTo(ground.offset(0.5, 1, 0.5)) < 0.6);
        assert.equal(displays.length, 1, `one display at ${ground}`);
    }
    await claimEntity(spots[1], /You found a new head! \(2\/2\)/);
});

test('heads are converted back to blocks', async () => {
    await admin.command('hb hunt rendering shown block', /now rendered as block: 2 converted/);

    await waitForEntities('item_display', false);
    await waitForEntities('interaction', false);
    assert.deepEqual(spots.map(ground => admin.blockAbove(ground).name), ['player_head', 'player_head']);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
