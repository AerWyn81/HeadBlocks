import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import YAML from 'yaml';
import {HEAD_TEXTURE} from '../lib/bot.mjs';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player, rival} = scenario('spawn-first-wins', {players: ['player', 'rival']});

let raceSpots;
let trapSpots;

function headsAt(spots) {
    return spots.filter(ground => player.blockAbove(ground)?.name === 'player_head');
}

async function waitForHeads(spots, count) {
    for (let i = 0; i < 40; i++) {
        if (headsAt(spots).length === count) {
            return headsAt(spots);
        }
        await player.bot.waitForTicks(5);
    }
    assert.equal(headsAt(spots).length, count, 'heads present at the spawn points');
}

function spawnHunt(id, displayName, spots, spawn) {
    const hunt = {
        id, displayName, state: 'ACTIVE', priority: 1, icon: 'CHEST_MINECART',
        behaviors: {
            spawn: {
                placement: 'POINTS',
                points: spots.map(ground => ({world: 'world', x: ground.x, y: ground.y + 1, z: ground.z})),
                respawn: {onFind: {enabled: true, delay: {min: 0, max: 0}}, onStart: true},
                ...spawn,
            },
        },
    };
    fs.writeFileSync(path.join(server.pluginDir, 'hunts', `${id}.yml`), YAML.stringify(hunt));
}

test('a first wins hunt and a hunt of traps', async () => {
    const spots = admin.groundSpots(5);
    raceSpots = spots.slice(0, 3);
    trapSpots = spots.slice(3);

    spawnHunt('race', 'Race', raceSpots, {
        active: 2, goal: 2, completion: 'FIRST_WINS', afterGoal: 'DENY',
        templates: {basic: {weight: 1, content: {kind: 'HEAD', value: HEAD_TEXTURE}}},
    });
    spawnHunt('traps', 'Traps', trapSpots, {
        active: 1, goal: 5,
        templates: {trap: {weight: 1, content: {kind: 'HEAD', value: HEAD_TEXTURE}, trap: {chance: 100, commands: ['say TRAP %player%']}}},
    });
    await admin.command('hb reload', /successfully reloaded/);

    await waitForHeads(raceSpots, 2);
    await waitForHeads(trapSpots, 1);
});

test('a trapped head breaks without counting and moves elsewhere', async () => {
    const [trap] = headsAt(trapSpots);
    const since = server.mark();
    const chat = player.mark();

    await player.claimHead(trap);

    await player.waitForMessage(/It was a trap! This head broke/, {since: chat});
    await server.waitForLog(/TRAP player/, {since});
    const [moved] = await waitForHeads(trapSpots, 1);
    assert.notDeepEqual(moved, trap, 'the trap moved to the other point');
    assert.ok(!player.messages.slice(chat).some(message => /You found a new head/.test(message)));
});

test('/hb spawn clear, add and reroll manage the heads', async () => {
    assert.match(await server.console('hb spawn race clear'), /Spawned heads of hunt Race \(race\) were removed/);
    await waitForHeads(raceSpots, 0);

    assert.match(await server.console('hb spawn race add 1'), /1\/1 head\(s\) added to hunt Race \(race\)/);
    await waitForHeads(raceSpots, 1);

    assert.match(await server.console('hb spawn race reroll'), /Heads of hunt Race \(race\) were drawn again/);
    await waitForHeads(raceSpots, 2);
});

test('the first player to reach the goal wins and closes the hunt', async () => {
    const rivalChat = rival.mark();

    const first = player.mark();
    await player.claimHead(headsAt(raceSpots)[0]);
    await player.waitForMessage(/You found a new head! \(1\/2\)/, {since: first});

    const second = player.mark();
    await player.claimHead((await waitForHeads(raceSpots, 2))[0]);
    await player.waitForMessage(/You found a new head! \(2\/2\)/, {since: second});

    const won = await rival.waitForMessage(/player won the hunt Race/, {since: rivalChat});
    const messages = player.messages.slice(second);
    assert.ok(messages.findIndex(message => /\(2\/2\)/.test(message)) < messages.findIndex(message => /won the hunt Race/.test(message)),
        `the winning head message comes before the announce:\n${messages.join('\n')}\n(rival saw: ${won})`);

    await waitForHeads(raceSpots, 0);
    assert.match(await server.console('hb hunt info race'), /INACTIVE/i);
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
