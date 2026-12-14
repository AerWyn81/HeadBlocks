import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin} = scenario('creation-menu', {});

const ORDERED = 10;
const SPAWN = 13;
const PRESETS = 19;
const SETTINGS = 16;
const VALIDATE = 25;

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

function click(slot, {right = false, shift = false} = {}) {
    return nextWindow(() => admin.bot.clickWindow(slot, right ? 1 : 0, shift ? 1 : 0));
}

function slotNamed(pattern) {
    const window = admin.bot.currentWindow;
    return window.slots.slice(0, window.inventoryStart)
        .findIndex(item => item && pattern.test(JSON.stringify([item.customName, item.components, item.nbt])));
}

function itemAt(slot) {
    return admin.bot.currentWindow?.slots[slot]?.name;
}

async function create(name) {
    return nextWindow(() => admin.bot.chat(`/hb hunt create ${name}`));
}

async function validate(name) {
    const chat = admin.mark();
    await admin.bot.clickWindow(VALIDATE, 0, 0);
    await admin.waitForMessage(new RegExp(`${name}.*has been created`, 'i'), {since: chat});
    await server.flushHuntFiles();
    return server.readYaml(`hunts/${name}.yml`);
}

const CLICK_PAGE = 10;
const DISPLAY_PAGE = 14;
const MELODY_SPEED = 12;
const RENDERING = 1;

function back() {
    const slot = slotNamed(/Back/);
    assert.notEqual(slot, -1, 'a back button');
    return click(slot);
}

test('the settings of the creation are the pages of the edit menu', async () => {
    await create('tuned');
    await click(SETTINGS);

    await click(CLICK_PAGE);
    await click(MELODY_SPEED, {right: true});
    await click(MELODY_SPEED, {right: true});
    await back();

    await click(DISPLAY_PAGE);
    await click(RENDERING);
    await back();
    await back();

    const hunt = await validate('tuned');
    assert.equal(hunt.config.headClick.melodySpeed, 0.5);
    assert.equal(hunt.config.rendering.mode, 'DISPLAY');
});

test('opening the settings without changing anything keeps config.yml', async () => {
    await create('plain');
    await click(SETTINGS);
    await click(CLICK_PAGE);
    await back();
    await back();

    const hunt = await validate('plain');
    assert.equal(hunt.config?.headClick, undefined, 'no click setting written');
    assert.equal(hunt.config?.rendering, undefined, 'no rendering written');
});

test('spawning heads and ordered replace each other', async () => {
    await create('race');
    await click(ORDERED);
    await click(SPAWN);
    assert.equal(itemAt(ORDERED), 'gray_dye', 'ordered unselected by spawn');
    assert.equal(itemAt(SPAWN), 'lime_dye');

    await click(ORDERED);
    assert.equal(itemAt(SPAWN), 'gray_dye', 'spawn unselected by ordered');
    admin.bot.closeWindow(admin.bot.currentWindow);
});

function presetSlot(window, icon) {
    return window.slots.slice(0, window.inventoryStart).findIndex(item => item?.name === icon);
}

test('a preset fills the menu and the hunt is created on validate', async () => {
    await create('spawn');
    const presets = await click(PRESETS);
    const lobby = presetSlot(presets, 'beacon');
    assert.notEqual(lobby, -1, 'lobby shown with its icon');
    assert.match(JSON.stringify([presets.slots[lobby].customName, presets.slots[lobby].components, presets.slots[lobby].nbt]), /Lobby heads/, 'its name');
    assert.match(JSON.stringify([presets.slots[lobby].components, presets.slots[lobby].nbt]), /Heads hidden around the spawn/, 'its description as lore');

    const chat = admin.mark();
    await click(lobby);
    await admin.waitForMessage(/Preset Lobby heads loaded/, {since: chat});
    assert.equal(itemAt(PRESETS), 'enchanted_book', 'the loaded preset is shown');
    assert.equal(server.readYaml('hunts/spawn.yml'), null, 'nothing created yet');

    const hunt = await validate('spawn');
    await admin.waitForMessage(/Active hunt set to/, {since: chat});
    assert.equal(hunt.icon, 'BEACON');
    assert.deepEqual(Object.keys(hunt.behaviors), ['free']);
    assert.equal(hunt.config.spin.enabled, true);
    assert.equal(hunt.config.hints.mode, 'ACTIONBAR');
});

test('a preset with spawning heads opens their menu filled with its values', async () => {
    await create('eggs');
    const presets = await click(PRESETS);
    await click(presetSlot(presets, 'egg'));
    assert.equal(itemAt(SPAWN), 'lime_dye', 'spawning heads selected by the preset');

    const spawnMenu = await click(VALIDATE);
    assert.match(JSON.stringify([spawnMenu.slots[11].components, spawnMenu.slots[11].nbt]), /15/, 'goal of the preset');
    assert.equal(itemAt(4), 'ender_pearl', 'shared mode');

    const chat = admin.mark();
    await admin.bot.clickWindow(43, 0, 0);
    await admin.waitForMessage(/eggs.*has been created/i, {since: chat});
    await server.flushHuntFiles();
    const hunt = server.readYaml('hunts/eggs.yml');
    assert.equal(hunt.behaviors.spawn.goal, 15);
    assert.equal(hunt.behaviors.spawn.placement, 'POINTS');
    assert.ok(hunt.behaviors.spawn.templates.rotten, 'templates of the preset');
    assert.equal(hunt.config.headClick.firework.enabled, true);
});

test('a scheduled preset opens the schedule menu filled with its dates', async () => {
    await create('pumpkins');
    const presets = await click(PRESETS);
    await click(presetSlot(presets, 'jack_o_lantern'));
    assert.equal(itemAt(11), 'lime_dye', 'scheduled selected by the preset');

    const schedule = await click(VALIDATE);
    const lore = slot => JSON.stringify([schedule.slots[slot].components, schedule.slots[slot].nbt]);
    assert.match(lore(11), /year/, 'every year');
    assert.match(lore(12), /10\/24/, 'start of the preset');
    assert.match(lore(13), /15d/, 'duration of the preset');

    const chat = admin.mark();
    await admin.bot.clickWindow(15, 0, 0);
    await admin.waitForMessage(/pumpkins.*has been created/i, {since: chat});
    await server.flushHuntFiles();
    const hunt = server.readYaml('hunts/pumpkins.yml');
    assert.equal(hunt.behaviors.scheduled.mode, 'recurring');
    assert.equal(hunt.behaviors.scheduled.startRef, '10/24');
    assert.equal(hunt.config.particles.notFound.type, 'FLAME');
});

test('a preset left unfinished does not fill the next hunt', async () => {
    await create('abandoned');
    const presets = await click(PRESETS);
    await click(presetSlot(presets, 'jack_o_lantern'));
    const schedule = await click(VALIDATE);
    assert.equal(schedule.slots[11].name, 'compass', 'recurring page of the preset');
    admin.bot.closeWindow(schedule);
    await admin.bot.waitForTicks(5);

    await create('fresh');
    await click(11);
    const next = await click(VALIDATE);
    assert.equal(next.slots[11].name, 'clock', 'the schedule menu starts from the mode choice');
    admin.bot.closeWindow(next);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
