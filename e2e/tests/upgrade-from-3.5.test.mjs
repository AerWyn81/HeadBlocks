import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {pluginJar, releasedPluginJar} from '../lib/server.mjs';
import {scenario} from '../lib/scenario.mjs';

const PREVIOUS = process.env.E2E_PREVIOUS_VERSION ?? '3.5.2';

const {server, admin, player, restart} = scenario('upgrade-from-3.5', {
    players: ['player'],
    plugin: () => releasedPluginJar(PREVIOUS),
});

let defaultSpots;
let legacySpots;

async function find(ground, count, total) {
    const chat = player.mark();
    await player.claimHead(ground);
    await player.waitForMessage(new RegExp(`You found a new head! \\(${count}/${total}\\)`), {since: chat});
}

function backups() {
    return fs.readdirSync(server.pluginDir).filter(name => name.startsWith('headblocks.db.save-'));
}

test(`heads and progress made with ${PREVIOUS}`, async () => {
    await server.waitForLog(new RegExp(`HeadBlocks v?${PREVIOUS.replace(/\./g, '\\.')}`), {timeout: 1000}).catch(() => {
        throw new Error(`The server did not start HeadBlocks ${PREVIOUS}`);
    });

    defaultSpots = admin.groundSpots(2);
    await admin.placeHeads(defaultSpots);

    assert.match(await server.console('hb hunt create legacy'), /has been created/);
    await admin.command('hb hunt select legacy', /legacy/);
    legacySpots = admin.groundSpots(2, 4);
    await admin.placeHeads(legacySpots);

    await find(defaultSpots[0], 1, 2);
    await find(legacySpots[0], 1, 2);
    assert.deepEqual(backups(), []);
});

let defaultSpinBefore;
let legacySpinBefore;

test(`the database of ${PREVIOUS} is backed up and migrated on the first start`, async () => {
    const since = server.mark();
    await server.flushHuntFiles();
    server.editYaml('config.yml', yaml => yaml.setIn(['spin', 'enabled'], true));
    defaultSpinBefore = server.readYaml('hunts/default.yml').config?.spin?.enabled;
    legacySpinBefore = server.readYaml('hunts/legacy.yml').config?.spin?.enabled;

    await restart({plugin: pluginJar()});

    assert.equal(backups().length, 1, 'one backup of the SQLite database');
    assert.deepEqual(server.errors(since), []);
});

test('the global spin of config.yml moved to the hunts', async () => {
    assert.equal(server.readYaml('config.yml').spin, undefined, 'no spin left in config.yml');
    assert.equal(server.readYaml('hunts/legacy.yml').config.spin.enabled, legacySpinBefore ?? true,
        'a hunt without its own spin now spins');
    assert.equal(server.readYaml('hunts/default.yml').config.spin.enabled, defaultSpinBefore ?? true,
        'a hunt that set its own spin keeps it');
    assert.ok(server.readYaml('config.yml').headClick.melody !== undefined, 'the new keys are added');
    assert.equal(server.readYaml('config.yml').rendering.revealDistance, 0);
});

test('the progress made before the upgrade is kept per hunt', async () => {
    await admin.command(`hb hunt progress legacy ${player.username}`, /1\/2/);
    await admin.command(`hb hunt progress default ${player.username}`, /1\/2/);

    const chat = player.mark();
    await player.claimHead(defaultSpots[0]);
    await player.waitForMessage(/already clicked on this head/, {since: chat});
});

test('the heads placed before the upgrade can still be found', async () => {
    await find(defaultSpots[1], 2, 2);
    await find(legacySpots[1], 2, 2);
});

test('a head placed after the upgrade works and everything survives another restart', async () => {
    await admin.command('hb hunt select default', /default/);
    const added = [admin.groundSpots(3)[2]];
    await admin.placeHeads(added);
    await find(added[0], 3, 3);

    await restart();

    assert.equal(backups().length, 1, 'no new backup once migrated');
    await admin.command(`hb hunt progress default ${player.username}`, /3\/3/);
    await admin.command(`hb hunt progress legacy ${player.username}`, /2\/2/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
