import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('head-admin', {players: ['player']});

let spots;

function locations() {
    return server.readYaml('hunts/default.yml').locations ?? {};
}

function uuidAt(ground) {
    return Object.entries(locations()).find(([, head]) => Math.floor(head.location.x) === ground.x
        && Math.floor(head.location.z) === ground.z)?.[0];
}

async function lookAt(ground) {
    await admin.moveTo(ground.x, ground.y + 1, ground.z - 2);
    await admin.bot.lookAt(ground.offset(0.5, 1.25, 0.5), true);
    await admin.bot.waitForTicks(2);
}

function nextWindow(action) {
    const opened = new Promise((resolve, reject) => {
        const timer = setTimeout(() => reject(new Error('No menu opened')), 10_000);
        admin.bot.once('windowOpen', window => {
            clearTimeout(timer);
            resolve(window);
        });
    });
    return Promise.resolve(action()).then(() => opened);
}

async function find(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    await player.waitForMessage(expected, {since: chat});
}

test('three heads in the default hunt', async () => {
    spots = admin.groundSpots(3);
    await admin.placeHeads(spots);
    await server.flushHuntFiles();
    assert.equal(Object.keys(locations()).length, 3);
});

test('rename gives the head you look at a name', async () => {
    await lookAt(spots[0]);
    await admin.command('hb rename Golden egg', /Successfully renamed head to Golden egg/);

    await server.flushHuntFiles();
    assert.equal(locations()[uuidAt(spots[0])].name, 'Golden egg');
});

test('the rewards of a head are given to the player who finds it', async () => {
    const uuid = uuidAt(spots[1]);
    server.editYaml('hunts/default.yml', yaml => yaml.setIn(['locations', uuid, 'rewards'], yaml.createNode([
        {type: 'MESSAGE', value: 'HB bonus for %player%'},
        {type: 'COMMAND', value: 'say HB head reward %player%'},
        {type: 'BROADCAST', value: 'HB everyone knows %player%'},
    ])));
    await admin.command('hb reload', /successfully reloaded/);

    const since = server.mark();
    const seen = admin.mark();
    await find(spots[1], /You found a new head!/);

    await player.waitForMessage(new RegExp(`HB bonus for ${player.username}`));
    await server.waitForLog(new RegExp(`HB head reward ${player.username}`), {since});
    await admin.waitForMessage(new RegExp(`HB everyone knows ${player.username}`), {since: seen});
});

test('help lists the commands', async () => {
    await admin.command('hb help', /\/hb help/);
});

test('the hint menu turns the hint of a head on', async () => {
    const menu = await nextWindow(() => admin.bot.chat('/hb options hint'));
    const slot = menu.slots.slice(0, menu.inventoryStart).findIndex(item => item?.name === 'player_head');
    assert.ok(slot >= 0, 'a head in the menu');

    await nextWindow(() => admin.bot.clickWindow(slot, 0, 0));
    admin.bot.closeWindow(admin.bot.currentWindow);

    await server.flushHuntFiles();
    assert.equal(Object.values(locations()).filter(head => head.hintSound === true).length, 1);
});

test('export writes the heads in an SQL file', async () => {
    await admin.command('hb export database SQLite', /has been successfully generated/, {timeout: 30_000});

    const file = fs.readdirSync(server.pluginDir).find(name => /^export-\d{8}\.sql$/.test(name));
    assert.ok(file, 'an export file in the plugin folder');
    assert.match(fs.readFileSync(path.join(server.pluginDir, file), 'utf8'), new RegExp(uuidAt(spots[0])));
});

test('remove deletes a head by its id, or the head you look at', async () => {
    const byId = uuidAt(spots[2]);
    assert.match(await server.console(`hb remove ${byId}`), /HeadBlock removed/);

    await lookAt(spots[0]);
    await admin.command('hb remove', /HeadBlock removed/);

    await server.flushHuntFiles();
    assert.deepEqual(Object.keys(locations()), [uuidAt(spots[1])]);
    for (const ground of [spots[0], spots[2]]) {
        assert.match(await server.console(`execute if block ${ground.x} ${ground.y + 1} ${ground.z} minecraft:air`), /Test passed/,
            `no head block left at ${ground}`);
    }
});

test('messages follow the language of config.yml', async () => {
    server.editYaml('config.yml', yaml => yaml.setIn(['language'], 'fr'));
    await admin.command('hb reload', /recharg|reload/i);

    await find(spots[1], /Vous avez déjà cliqué sur cette tête/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
