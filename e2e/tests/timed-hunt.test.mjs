import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('timed-hunt', {players: ['player']});

let spots;
let plate;

async function claim(ground, expected) {
    const chat = player.mark();
    await player.claimHead(ground);
    return player.waitForMessage(expected, {since: chat});
}

async function stepOnPlate(expected) {
    const chat = player.mark();
    await server.console(`tp ${player.username} ${plate.x + 0.5} ${plate.y} ${plate.z + 0.5} 45 0`);
    const message = await player.waitForMessage(expected, {since: chat});
    await player.teleportTo(admin);
    await player.bot.waitForTicks(30);
    return message;
}

test('a timed hunt with a start plate', async () => {
    const origin = admin.bot.entity.position.floored();
    plate = origin.offset(0, 0, -2);
    spots = admin.groundSpots(2);

    await server.console(`setblock ${plate.x} ${plate.y} ${plate.z} minecraft:stone_pressure_plate`);
    assert.match(await server.console('hb hunt create timed'), /has been created/);

    server.editYaml('hunts/timed.yml', yaml => {
        yaml.setIn(['behaviors'], yaml.createNode({
            timed: {
                startPlate: {world: 'world', x: plate.x, y: plate.y, z: plate.z},
                repeatable: true,
                limitSeconds: 3,
                resetOnExpire: true,
            },
        }));
    });
    await admin.command('hb reload', /successfully reloaded/);

    await admin.command('hb hunt select timed', /Active hunt set to timed/);
    await admin.placeHeads(spots);
});

test('heads cannot be found before the timer starts', async () => {
    await claim(spots[0], /must step on the start plate/);
});

test('a run started on the plate completes when every head is found', async () => {
    await stepOnPlate(/Timer started for hunt timed/);

    await claim(spots[0], /You found a new head! \(1\/2\)/);

    const chat = player.mark();
    await claim(spots[1], /Run complete! Your time: .+ for hunt timed! \(Completion #1\)/);
    const messages = player.messages.slice(chat);
    const found = messages.findIndex(message => /You found a new head! \(2\/2\)/.test(message));
    const complete = messages.findIndex(message => /Run complete/.test(message));
    assert.ok(found !== -1 && found < complete, `the last head shows 2/2 before the run completes:\n${messages.join('\n')}`);
});

test('a repeatable run can be played again', async () => {
    await stepOnPlate(/Timer (started|restarted) for hunt timed/);

    await claim(spots[0], /You found a new head! \(1\/2\)/);
});

test('a run that runs out of time is reset without starting again', async () => {
    const chat = player.mark();
    await player.waitForMessage(/Time's up! You ran out of time for hunt timed/, {since: chat, timeout: 10_000});

    await player.bot.waitForTicks(60);
    assert.ok(!player.messages.slice(chat).some(message => /Timer (started|restarted)/.test(message)),
        `the return spot must not trigger the start plate:\n${player.messages.slice(chat).join('\n')}`);

    await player.teleportTo(admin);
    await claim(spots[0], /must step on the start plate/);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
