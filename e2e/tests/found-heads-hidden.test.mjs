import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, restart} = scenario('found-heads-hidden', {players: ['player']});

let spots;

async function shown(bot, ground, expected) {
    for (let i = 0; i < 40; i++) {
        if (Boolean(bot.entityAt(ground, 'item_display')) === expected) {
            return expected;
        }
        await bot.bot.waitForTicks(5);
    }
    return Boolean(bot.entityAt(ground, 'item_display'));
}

test('a hunt rendered as entities, with found heads hidden', async () => {
    server.editYaml('config.yml', yaml => yaml.setIn(['hideFoundHeads'], true));
    await admin.command('hb reload', /successfully reloaded/);
    assert.match(await server.console('hb hunt create hidden'), /has been created/);
    await admin.command('hb hunt select hidden', /Active hunt set to hidden/);
    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);
    await admin.command('hb hunt rendering hidden display', /2 converted/);

    assert.equal(await shown(player, spots[0], true), true);
});

test('a found head disappears for the player who found it only', async () => {
    const chat = player.mark();
    await player.claimEntityHead(spots[0]);
    await player.waitForMessage(/You found a new head! \(1\/2\)/, {since: chat});

    assert.equal(await shown(player, spots[0], false), false, 'hidden for the player');
    assert.equal(await shown(player, spots[1], true), true, 'the other head stays');
    assert.equal(await shown(admin, spots[0], true), true, 'still shown to the admin');
});

test('the found head stays hidden after a reload and a restart', async () => {
    await admin.command('hb reload', /successfully reloaded/);
    assert.equal(await shown(player, spots[0], false), false, 'hidden after a reload');

    await restart();

    assert.equal(await shown(player, spots[0], false), false, 'hidden after a restart');
    assert.equal(await shown(player, spots[1], true), true, 'the other head is back');
    assert.equal(await shown(admin, spots[0], true), true, 'still shown to the admin');
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
