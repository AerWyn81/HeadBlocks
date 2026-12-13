import {test} from 'node:test';
import assert from 'node:assert/strict';
import {scenario} from '../lib/scenario.mjs';

const {server, admin, player} = scenario('hunt-effects', {players: ['player']});

let fx;
let spinning;
let still;

async function visibleAfterAWhile(ground, expected) {
    for (let i = 0; i < 30; i++) {
        if (Boolean(player.entityAt(ground, 'item_display')) === expected) {
            return expected;
        }
        await player.bot.waitForTicks(5);
    }
    return Boolean(player.entityAt(ground, 'item_display'));
}

async function stand(ground, distance) {
    await player.moveTo(ground.x, ground.y + 1, ground.z + distance);
}

function rotationAt(ground) {
    return player.bot.blockAt(ground.offset(0, 1, 0))?.getProperties().rotation;
}

test('hunts with their own effects', async () => {
    for (const name of ['fx', 'spinning', 'still']) {
        assert.match(await server.console(`hb hunt create ${name}`), /has been created/);
    }
    server.editYaml('hunts/fx.yml', yaml => {
        yaml.setIn(['config', 'rendering', 'mode'], 'DISPLAY');
        yaml.setIn(['config', 'rendering', 'revealDistance'], 3);
        yaml.setIn(['config', 'hints', 'enabled'], true);
        yaml.setIn(['config', 'hints', 'mode'], 'SOUND');
        yaml.setIn(['config', 'hints', 'distance'], 10);
        yaml.setIn(['config', 'hints', 'frequency'], 1);
        yaml.setIn(['config', 'headClick', 'melody'], ['BLOCK_NOTE_BLOCK_BELL:0.6:0', 'BLOCK_NOTE_BLOCK_BELL:1.8:10']);
        yaml.setIn(['config', 'headClick', 'melodySpeed'], 0.5);
    });
    server.editYaml('hunts/spinning.yml', yaml => yaml.setIn(['config', 'spin', 'enabled'], true));
    server.editYaml('hunts/still.yml', yaml => yaml.setIn(['config', 'spin', 'enabled'], false));
    await admin.command('hb reload', /successfully reloaded/);

    [fx, spinning, still] = admin.groundSpots(3);
    await admin.command('hb hunt select fx', /Active hunt set to fx/);
    await admin.placeHeads([fx]);
    await admin.command('hb hunt select spinning', /Active hunt set to spinning/);
    await admin.placeHeads([spinning]);
    await admin.command('hb hunt select still', /Active hunt set to still/);
    await admin.placeHeads([still]);
});

test('a head with a reveal distance stays hidden until the player comes close', async () => {
    await stand(fx, 8);
    assert.equal(await visibleAfterAWhile(fx, true), false, 'hidden 8 blocks away');

    await stand(fx, 2);
    assert.equal(await visibleAfterAWhile(fx, true), true, 'shown 2 blocks away');

    await stand(fx, 8);
    assert.equal(await visibleAfterAWhile(fx, false), false, 'hidden again once the player walks away');
});

test('the hints of the hunt are sounds, not action bars', async () => {
    await stand(fx, 30);
    await player.bot.waitForTicks(20);
    let since = player.sounds.length;
    await player.bot.waitForTicks(60);
    assert.equal(player.sounds.length - since, 0, 'no hint far away');

    const chat = player.mark();
    await stand(fx, 6);
    since = player.sounds.length;
    await player.bot.waitForTicks(60);
    assert.ok(player.sounds.length - since > 0, 'a hint sound close to the head');
    await assert.rejects(player.waitForMessage(/is close/, {since: chat, timeout: 1_000}));
});

test('the melody follows the speed of the hunt', async () => {
    await stand(fx, 2);
    assert.equal(await visibleAfterAWhile(fx, true), true);
    const since = player.sounds.length;
    const chat = player.mark();

    await player.claimEntityHead(fx);
    await player.waitForMessage(/found a new head/i, {since: chat});
    await player.bot.waitForTicks(50);

    const heard = player.sounds.slice(since);
    const first = heard.find(sound => sound.pitch.toFixed(2) === '0.60');
    const second = heard.find(sound => sound.pitch.toFixed(2) === '1.80');
    assert.ok(first && second, `both notes heard: ${heard.map(sound => sound.pitch.toFixed(2))}`);
    assert.ok(second.at - first.at >= 800, `the notes are slowed down: ${second.at - first.at} ms apart`);
});

test('only the hunt with spin turns its heads', async () => {
    await stand(spinning, 3);
    await player.bot.waitForTicks(20);
    const spinningBefore = rotationAt(spinning);
    const stillBefore = rotationAt(still);

    await player.bot.waitForTicks(80);

    assert.notEqual(rotationAt(spinning), spinningBefore, 'the spinning head turned');
    assert.equal(rotationAt(still), stillBefore, 'the other head did not');
});

test('without holograms nor particles, a head with a reveal distance still shows up', async () => {
    server.editYaml('config.yml', yaml => {
        yaml.setIn(['holograms', 'found', 'enabled'], false);
        yaml.setIn(['holograms', 'notFound', 'enabled'], false);
        yaml.setIn(['floatingParticles', 'found', 'enabled'], false);
        yaml.setIn(['floatingParticles', 'notFound', 'enabled'], false);
    });
    await admin.command('hb reload', /successfully reloaded/);

    await stand(fx, 8);
    assert.equal(await visibleAfterAWhile(fx, false), false, 'hidden 8 blocks away');
    await stand(fx, 2);
    assert.equal(await visibleAfterAWhile(fx, true), true, 'shown 2 blocks away');
});

test('no HeadBlocks error in the console', () => {
    const errors = server.errors().filter(line => /HeadBlocks/i.test(line));
    assert.deepEqual(errors, []);
});
