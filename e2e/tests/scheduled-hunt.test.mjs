import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('scheduled-hunt', {players: ['player']});

let spots;

function day(offset) {
    const date = new Date(Date.now() + offset * 24 * 3600 * 1000);
    const pad = value => String(value).padStart(2, '0');
    return `${pad(date.getMonth() + 1)}/${pad(date.getDate())}/${date.getFullYear()}`;
}

async function schedule(range) {
    server.editYaml('hunts/event.yml', yaml => {
        yaml.setIn(['behaviors'], yaml.createNode({scheduled: {mode: 'range', ...range}}));
    });
    await admin.command('hb reload', /successfully reloaded/);
}

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

test('a hunt with heads', async () => {
    assert.match(await server.console('hb hunt create event'), /has been created/);
    await admin.command('hb hunt select event', /Active hunt set to event/);

    spots = admin.groundSpots(2);
    await admin.placeHeads(spots);
    await server.flushHuntFiles();
    assert.equal(Object.keys(server.readYaml('hunts/event.yml').locations ?? {}).length, 2);
});

test('a hunt that has not started yet refuses its heads', async () => {
    await schedule({start: {date: day(2)}, end: {date: day(4)}});

    await claim(spots[0], /The hunt event has not started yet/);
});

test('a hunt that has ended refuses its heads', async () => {
    await schedule({start: {date: day(-4)}, end: {date: day(-2)}});

    await claim(spots[0], /The hunt event has ended/);
});

test('a hunt open right now can be played', async () => {
    await schedule({start: {date: day(-1)}, end: {date: day(1)}});

    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
