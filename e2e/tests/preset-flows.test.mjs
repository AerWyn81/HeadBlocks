import {test} from 'node:test';
import assert from 'node:assert/strict';
import vec3 from 'vec3';
import {scenario} from '../lib/scenario.mjs';

const {server, admin} = scenario('preset-flows', {});

const PRESETS = 19;
const VALIDATE = 25;
const SPAWN_POOL = 10;
const SPAWN_GOAL = 11;
const SPAWN_VALIDATE = 43;
const REQUIREMENT_ADD = 30;
const REQUIREMENT_VALIDATE = 32;
const AREA_TYPE = 10;
const AREA_CORNER1 = 12;
const AREA_CORNER2 = 21;
const AREA_VALIDATE = 31;
const TIMED_PLATE = 11;
const TIMED_LIMIT = 15;
const TIMED_VALIDATE = 31;
const SCHEDULE_VALIDATE = 15;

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

function slotOf(window, name) {
    return window.slots.slice(0, window.inventoryStart).findIndex(item => item?.name === name);
}

function lore(window, slot) {
    const item = window.slots[slot];
    return JSON.stringify([item?.components, item?.nbt]);
}

async function pickPreset(hunt, icon) {
    await nextWindow(() => admin.bot.chat(`/hb hunt create ${hunt}`));
    const presets = await click(PRESETS);
    const slot = slotOf(presets, icon);
    assert.notEqual(slot, -1, `${icon} preset listed`);
    return click(slot);
}

async function leftClick(position) {
    const block = admin.bot.blockAt(position);
    await admin.bot.lookAt(position.offset(0.5, 0.5, 0.5), true);
    admin.bot.dig(block, true).catch(() => {
    });
}

async function captureCorner(slot, position) {
    const chat = admin.mark();
    await admin.bot.clickWindow(slot, 0, 0);
    await admin.waitForMessage(/Left-click/, {since: chat});
    return nextWindow(() => leftClick(position));
}

test('speedrun from the menu: the timed menu is filled and places the start plate', async () => {
    await pickPreset('run', 'clock');

    const timed = await click(VALIDATE);
    assert.match(lore(timed, TIMED_LIMIT), /300|5m|5:00/, 'time limit of the preset');

    const chat = admin.mark();
    await admin.bot.clickWindow(TIMED_PLATE, 0, 0);
    await admin.waitForMessage(/plate/i, {since: chat});
    await server.console(`give ${admin.username} minecraft:heavy_weighted_pressure_plate 1`);
    await admin.bot.waitForTicks(10);
    await admin.bot.equip(admin.bot.inventory.items().find(item => item.name === 'heavy_weighted_pressure_plate'), 'hand');

    const ground = admin.groundSpots(1, 3)[0];
    const reopened = nextWindow(async () => {
        await admin.bot.lookAt(ground.offset(0.5, 1, 0.5), true);
        await admin.bot.placeBlock(admin.bot.blockAt(ground), vec3(0, 1, 0)).catch(() => {
        });
    });
    await reopened;

    const created = admin.mark();
    await admin.bot.clickWindow(TIMED_VALIDATE, 0, 0);
    await admin.waitForMessage(/run.*has been created/i, {since: created});
    await server.flushHuntFiles();

    const hunt = server.readYaml('hunts/run.yml');
    assert.equal(hunt.behaviors.timed.limitSeconds, 300);
    assert.equal(hunt.behaviors.timed.repeatable, true);
    assert.equal(hunt.behaviors.timed.startPlate.x, ground.x);
    assert.equal(hunt.config.hints.mode, 'SOUND');
});

test('christmas from the menu: spawning heads, area, dates, then the gifts are placed', async () => {
    const origin = admin.bot.entity.position.floored();
    const corner1 = origin.offset(-2, -1, -2);
    const corner2 = origin.offset(2, 3, 2);
    await server.console(`setblock ${corner2.x} ${corner2.y} ${corner2.z} minecraft:stone`);
    await admin.bot.waitForTicks(10);

    await pickPreset('noel', 'snowball');

    const spawn = await click(VALIDATE);
    assert.equal(spawn.slots[4].name, 'ender_eye', 'per player mode of the preset');
    await click(SPAWN_GOAL, {right: true, shift: true});
    for (let i = 0; i < 5; i++) {
        await click(SPAWN_POOL, {right: true, shift: true});
    }

    const chat = admin.mark();
    const requirements = await click(SPAWN_VALIDATE);
    await admin.waitForMessage(/area/i, {since: chat});
    assert.ok(requirements, 'the requirements menu asks for the area');

    await click(REQUIREMENT_ADD);
    const editor = await click(AREA_TYPE);
    assert.equal(editor.slots[15].name, 'gray_dye', 'players can leave the area');
    await captureCorner(AREA_CORNER1, corner1);
    await captureCorner(AREA_CORNER2, corner2);
    await click(AREA_VALIDATE);
    await click(REQUIREMENT_VALIDATE);

    const schedule = await click(VALIDATE);
    assert.match(lore(schedule, 12), /12\/01/, 'dates of the preset');

    const created = admin.mark();
    await admin.bot.clickWindow(SCHEDULE_VALIDATE, 0, 0);
    await admin.waitForMessage(/noel.*has been created/i, {since: created});

    let locations = [];
    for (let i = 0; i < 40 && locations.length === 0; i++) {
        await server.flushHuntFiles();
        locations = Object.values(server.readYaml('hunts/noel.yml').locations ?? {});
        await admin.bot.waitForTicks(10);
    }
    const hunt = server.readYaml('hunts/noel.yml');
    assert.equal(hunt.behaviors.spawn.perPlayer, true);
    assert.equal(hunt.behaviors.scheduled.startRef, '12/01');
    assert.equal(hunt.requirements.list[0].type, 'area');
    assert.ok(locations.length > 0, 'gifts placed in the area');
    for (const head of locations) {
        assert.ok(Math.abs(head.location.x - origin.x) <= 3 && Math.abs(head.location.z - origin.z) <= 3, 'inside the area');
    }
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
