import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, restart} = scenario('presets', {});

function preset(name) {
    return path.join(server.pluginDir, 'presets', `${name}.yml`);
}

test('the bundled presets are installed', () => {
    for (const name of ['lobby', 'trail', 'speedrun', 'easter', 'halloween', 'christmas']) {
        assert.ok(fs.existsSync(preset(name)), `${name}.yml installed`);
    }
});

test('a hunt created from the console with the christmas preset', async () => {
    assert.match(await server.console('hb hunt create xmas christmas'), /has been created/);
    await server.flushHuntFiles();

    const hunt = server.readYaml('hunts/xmas.yml');
    assert.equal(hunt.id, 'xmas');
    assert.equal(hunt.state, 'ACTIVE');
    assert.equal(hunt.preset, undefined, 'the description stays in the preset');
    assert.equal(hunt.behaviors.spawn.perPlayer, true);
    assert.equal(hunt.behaviors.spawn.goal, 20);
    assert.equal(hunt.behaviors.scheduled.every, 'year');
    assert.equal(hunt.config.rendering.revealDistance, 4);
    assert.equal(hunt.config.hints.mode, 'ACTIONBAR');
    assert.equal(hunt.config.headClick.melody.length, 11);
});

test('the easter preset spawns its eggs on the spots added in game', async () => {
    assert.match(await server.console('hb hunt create eggs easter'), /has been created/);
    const spots = admin.groundSpots(3, 6);
    for (const ground of spots) {
        await admin.moveTo(ground.x, ground.y + 1, ground.z - 2);
        await admin.bot.lookAt(ground.offset(0.5, 0.5, 0.5), true);
        await admin.bot.waitForTicks(5);
        await admin.command('hb spawn eggs point add', /Spawn point #\d+ added/);
    }
    await admin.command('hb spawn eggs reroll', /drawn again/);

    let eggs = [];
    for (let i = 0; i < 40 && eggs.length < 3; i++) {
        await admin.bot.waitForTicks(5);
        eggs = spots.filter(ground => Object.values(admin.bot.entities).some(entity => entity.name === 'item_display'
            && entity.position.distanceTo(ground.offset(0.5, 1, 0.5)) < 1));
    }
    assert.equal(eggs.length, 3, 'an egg on each of the 3 spots (3 at once)');
});

test('an unknown preset lists the available ones', async () => {
    assert.match(await server.console('hb hunt create nope unknown'), /Unknown preset unknown.*christmas, easter, halloween, lobby, speedrun, trail/);
    assert.ok(!fs.existsSync(path.join(server.pluginDir, 'hunts', 'nope.yml')));
});

test('a player creating a hunt from a preset gets it selected', async () => {
    const chat = admin.mark();
    admin.bot.chat('/hb hunt create path trail');
    await admin.waitForMessage(/has been created/, {since: chat});
    await admin.waitForMessage(/Active hunt set to Path \(path\)/i, {since: chat});

    await admin.placeHeads(admin.groundSpots(1));
    await server.flushHuntFiles();
    assert.equal(Object.keys(server.readYaml('hunts/path.yml').locations).length, 1);
    assert.deepEqual(Object.keys(server.readYaml('hunts/path.yml').behaviors), ['free', 'ordered']);
});

test('a preset of the server, and edited presets kept after a restart', async () => {
    fs.writeFileSync(preset('mine'), 'icon: STONE\nbehaviors:\n  ordered: {}\nconfig:\n  hints:\n    distance: 3\n');
    fs.appendFileSync(preset('lobby'), '\n# edited\n');
    const lobby = fs.readFileSync(preset('lobby'), 'utf8');

    assert.match(await server.console('hb hunt create custom mine'), /has been created/);
    await restart();

    assert.equal(fs.readFileSync(preset('lobby'), 'utf8'), lobby);
    const custom = server.readYaml('hunts/custom.yml');
    assert.equal(custom.icon, 'STONE');
    assert.equal(custom.config.hints.distance, 3);
    const list = await server.console('hb hunt list');
    for (const id of ['xmas', 'path', 'custom']) {
        assert.match(list, new RegExp(id));
    }
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
