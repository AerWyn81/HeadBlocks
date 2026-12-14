import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, finder} = scenario('hunt-edit', {players: ['finder']});

const IDENTITY = 11;
const BEHAVIORS = 13;
const ORDERED = 10;
const CONFIRM = 11;
const CLICK_PAGE = 19;
const MESSAGES = 1;
const NAME = 10;
const ICON = 12;
const PRIORITY = 14;
const STATE = 16;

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

function click(slot, {right = false, shift = false, drop = false} = {}) {
    return nextWindow(() => admin.bot.clickWindow(slot, right ? 1 : 0, drop ? 4 : shift ? 1 : 0));
}

function itemAt(slot) {
    return admin.bot.currentWindow?.slots[slot]?.name;
}

async function createHunt(name) {
    assert.match(await server.console(`hb hunt create ${name}`), /has been created/);
}

async function openIdentity(name) {
    await nextWindow(() => admin.bot.chat(`/hb hunt edit ${name}`));
    return click(IDENTITY);
}

test('the identity menu edits an existing hunt without reload', async () => {
    await createHunt('easter');
    await server.console(`give ${admin.username} minecraft:gold_block 1`);
    await admin.bot.waitForTicks(10);
    await admin.bot.equip(admin.bot.inventory.items().find(item => item.name === 'gold_block'), 'hand');
    await openIdentity('easter');

    const prompted = admin.mark();
    await admin.bot.clickWindow(NAME, 0, 0);
    await admin.waitForMessage(/new display name/i, {since: prompted});
    await nextWindow(() => admin.bot.chat('&6Easter 2027'));

    await click(ICON);
    assert.equal(itemAt(ICON), 'gold_block');

    await click(PRIORITY, {shift: true});
    await click(STATE);
    assert.equal(itemAt(STATE), 'gray_dye');
    admin.bot.closeWindow(admin.bot.currentWindow);

    await server.flushHuntFiles();
    const hunt = server.readYaml('hunts/easter.yml');
    assert.equal(hunt.displayName, '&6Easter 2027');
    assert.equal(hunt.icon, 'GOLD_BLOCK');
    assert.equal(hunt.priority, 11);
    assert.equal(hunt.state, 'INACTIVE');

    await admin.command('hb hunt info easter', /State:.*Inactive/i);
    await admin.command('hb hunt enable easter', /has been enabled/);
});

test('each change of the identity is saved at once, without a validate button', async () => {
    await createHunt('untouched');
    await openIdentity('untouched');
    await click(PRIORITY);
    admin.bot.closeWindow(admin.bot.currentWindow);

    await server.flushHuntFiles();
    assert.equal(server.readYaml('hunts/untouched.yml').priority, 2);
});

test('the hunt list offers to edit each hunt', async () => {
    const lines = [];
    const onMessage = json => lines.push(JSON.stringify(json));
    admin.bot.on('message', onMessage);
    await admin.command('hb hunt list', /untouched/);
    await admin.bot.waitForTicks(5);
    admin.bot.off('message', onMessage);

    assert.ok(lines.some(line => line.includes('/hb hunt edit untouched')), 'a line runs the edit command');
});

test('the behaviors menu adds ordered, then removes it after a confirmation that resets the progress', async () => {
    await createHunt('trail');
    await admin.command('hb hunt select trail', /Active hunt set to/);
    const spots = admin.groundSpots(1);
    await admin.placeHeads(spots);
    let chat = finder.mark();
    await finder.claimHead(spots[0]);
    await finder.waitForMessage(/You found a new head! \(1\/1\)/, {since: chat});

    await nextWindow(() => admin.bot.chat('/hb hunt edit trail'));
    await click(BEHAVIORS);
    const added = admin.mark();
    await click(ORDERED);
    await admin.waitForMessage(/Ordered added/, {since: added});
    const back = admin.bot.currentWindow.slots.findIndex(item => item && /Back/.test(JSON.stringify([item.customName, item.components, item.nbt])));
    assert.notEqual(back, -1, 'the order menu has a back button');
    await click(back);
    assert.equal(itemAt(ORDERED), 'lime_dye', 'back on the behaviors menu');
    await server.flushHuntFiles();
    assert.ok(server.readYaml('hunts/trail.yml').behaviors.ordered !== undefined, 'ordered written to the file');

    await click(ORDERED, {right: true, shift: true});
    const removed = admin.mark();
    await click(CONFIRM);
    await admin.waitForMessage(/progress was reset/, {since: removed});
    assert.equal(itemAt(ORDERED), 'gray_dye');
    admin.bot.closeWindow(admin.bot.currentWindow);
    await server.flushHuntFiles();
    assert.equal(server.readYaml('hunts/trail.yml').behaviors.ordered, undefined, 'ordered removed from the file');

    await finder.bot.waitForTicks(20);
    chat = finder.mark();
    await finder.claimHead(spots[0]);
    await finder.waitForMessage(/You found a new head! \(1\/1\)/, {since: chat});
});

test('a message added in the click page is shown at once, and the drop key goes back to config.yml', async () => {
    await createHunt('greeting');
    await admin.command('hb hunt select greeting', /Active hunt set to/);
    const spots = admin.groundSpots(1, 4);
    await admin.placeHeads(spots);

    await nextWindow(() => admin.bot.chat('/hb hunt edit greeting'));
    await click(CLICK_PAGE);
    const prompted = admin.mark();
    await admin.bot.clickWindow(MESSAGES, 0, 0);
    await admin.waitForMessage(/line to add/i, {since: prompted});
    await nextWindow(() => admin.bot.chat('Hello from the menu'));
    admin.bot.closeWindow(admin.bot.currentWindow);

    await server.flushHuntFiles();
    const messages = server.readYaml('hunts/greeting.yml').config.headClick.messages;
    assert.equal(messages.at(-1), 'Hello from the menu', 'the line is added to the messages of config.yml');
    assert.ok(messages.length > 1, 'the inherited messages are kept');

    const chat = finder.mark();
    await finder.claimHead(spots[0]);
    await finder.waitForMessage(/Hello from the menu/, {since: chat});

    await nextWindow(() => admin.bot.chat('/hb hunt edit greeting'));
    await click(CLICK_PAGE);
    await click(MESSAGES, {drop: true});
    admin.bot.closeWindow(admin.bot.currentWindow);
    await server.flushHuntFiles();
    assert.equal(server.readYaml('hunts/greeting.yml').config?.headClick?.messages, undefined, 'back to config.yml');
});

test('changing the identity of a deleted hunt is refused', async () => {
    await createHunt('gone');
    await openIdentity('gone');

    await server.console('hb hunt delete gone --confirm');
    for (let i = 0; i < 40 && !/not found/.test(await server.console('hb hunt info gone')); i++) {
        await admin.bot.waitForTicks(5);
    }

    const chat = admin.mark();
    await admin.bot.clickWindow(PRIORITY, 0, 0);
    await admin.waitForMessage(/gone.*no longer exists/, {since: chat});
    assert.equal(server.readYaml('hunts/gone.yml'), null, 'the file is not recreated');
});
