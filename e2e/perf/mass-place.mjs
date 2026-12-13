import fs from 'node:fs';
import path from 'node:path';
import {spawnSync} from 'node:child_process';
import {TestServer} from '../lib/server.mjs';
import {TestBot} from '../lib/bot.mjs';

const count = Number(process.argv[2] ?? 10_000);
const variant = process.argv[4] ?? 'current';
const limitMinutes = Number(process.argv[3] ?? 30);
const side = Math.ceil(Math.sqrt(count * 3));
const report = {count, variant, side, samples: []};

const keepAlive = setInterval(() => {
}, 1_000);

function within(promise, ms = 20_000) {
    return Promise.race([promise, new Promise(resolve => setTimeout(() => resolve(''), ms))]);
}

function heapUsedMb(pid) {
    const out = spawnSync('jcmd', [String(pid), 'GC.heap_info'], {encoding: 'utf8'}).stdout ?? '';
    const used = out.match(/used (\d+)K/);
    return used ? Math.round(Number(used[1]) / 1024) : null;
}

async function tps(server) {
    const raw = await within(server.console('tps'));
    report.tpsRaw ??= raw;
    const out = raw.replace(/§./g, '');
    const values = out.split(':').pop().trim().split(/,\s+/);
    const first = Number((values[0] ?? '').replace('*', '').replace(',', '.'));
    return Number.isFinite(first) ? first : null;
}

async function mspt(server) {
    const raw = await within(server.console('mspt'));
    report.msptRaw ??= raw;
    const values = raw.replace(/§./g, '').match(/(\d+[.,]\d+)\/(\d+[.,]\d+)\/(\d+[.,]\d+)/);
    return values ? {avg: Number(values[1].replace(',', '.')), max: Number(values[3].replace(',', '.'))} : null;
}

const hotspots = new Map();

function sampleMainThread(pid) {
    const out = spawnSync('jcmd', [String(pid), 'Thread.print'], {
        encoding: 'utf8',
        maxBuffer: 64 * 1024 * 1024
    }).stdout ?? '';
    const block = out.split(/\r?\n\r?\n/).find(part => part.startsWith('"Server thread"'));
    if (!block) {
        return;
    }
    const frame = block.split(/\r?\n/).map(line => line.trim()).filter(line => line.startsWith('at '))
        .find(line => line.includes('headblocks') || line.includes('sqlite') || line.includes('yaml') || line.includes('Chunk'));
    const key = frame ?? 'idle or server code';
    hotspots.set(key, (hotspots.get(key) ?? 0) + 1);
}

async function headCount(server) {
    const out = (await within(server.console('hb hunt info mass'))).replace(/§./g, '');
    const heads = out.match(/Heads: (\d+)/);
    return heads ? Number(heads[1]) : null;
}

function sizeMb(file) {
    return fs.existsSync(file) ? Math.round(fs.statSync(file).size / 1024 / 10.24) / 100 : null;
}

function dbFile(server) {
    return fs.readdirSync(server.pluginDir).filter(name => name.endsWith('.db')).map(name => path.join(server.pluginDir, name))[0];
}

async function sample(server, label, startedAt) {
    const entry = {
        label,
        seconds: Math.round((Date.now() - startedAt) / 1000),
        heads: await headCount(server),
        tps: await tps(server),
        mspt: await mspt(server),
        heapMb: heapUsedMb(server.process.pid),
    };
    report.samples.push(entry);
    console.log(JSON.stringify(entry));
    return entry;
}

const server = new TestServer(`perf-${count}`);
const admin = new TestBot(server, 'HBAdmin');

try {
    await server.prepare();
    await server.start();
    await admin.join();
    await admin.becomeAdmin();

    const origin = admin.bot.entity.position.floored();
    server.editYaml('config.yml', yaml => yaml.setIn(['placement', 'maxPerCommand'], count));
    await server.console('hb hunt create mass');
    server.editYaml('hunts/mass.yml', yaml => {
        yaml.setIn(['requirements'], yaml.createNode({
            mode: 'ALL',
            list: {
                0: {
                    type: 'area', blockExit: false, resetOnLeave: false, messageMode: 'CHAT',
                    area: {
                        type: 'cuboid', world: 'world',
                        min: {x: origin.x - side / 2, y: origin.y - 3, z: origin.z - side / 2},
                        max: {x: origin.x + side / 2, y: origin.y + 3, z: origin.z + side / 2}
                    }
                }
            },
        }));
    });
    await admin.command('hb reload', /successfully reloaded/, {timeout: 60_000});
    await sample(server, 'before', Date.now());

    await admin.holdHead();
    const startedAt = Date.now();
    const done = admin.command(`hb hunt place mass ${count}`, /head\(s\) placed in the area/, {timeout: limitMinutes * 60_000})
        .then(() => true, () => false);
    let finished = false;
    done.then(value => {
        finished = value;
    });

    let next = Date.now() + 15_000;
    while (!finished && Date.now() - startedAt < limitMinutes * 60_000) {
        sampleMainThread(server.process.pid);
        await new Promise(resolve => setTimeout(resolve, 2_000));
        if (Date.now() > next) {
            next = Date.now() + 15_000;
            await sample(server, 'placing', startedAt).catch(() => {
            });
            if (report.samples.at(-1)?.heads >= count) {
                finished = true;
            }
        }
    }
    report.hotspots = Object.fromEntries([...hotspots.entries()].sort((a, b) => b[1] - a[1]).slice(0, 12));
    report.placementSeconds = Math.round((Date.now() - startedAt) / 1000);
    report.finished = finished;
    await sample(server, 'placed', startedAt);

    await new Promise(resolve => setTimeout(resolve, 30_000));
    await sample(server, 'idle with a player', startedAt);

    await server.flushHuntFiles();
    report.huntFileMb = sizeMb(path.join(server.pluginDir, 'hunts', 'mass.yml'));
    report.databaseMb = sizeMb(dbFile(server));

    let reloadStarted = Date.now();
    await server.console('hb reload');
    report.reloadSeconds = Math.round((Date.now() - reloadStarted) / 100) / 10;

    admin.quit();
    await server.stop();
    reloadStarted = Date.now();
    await server.start();
    report.restartSeconds = Math.round((Date.now() - reloadStarted) / 100) / 10;
    await admin.join().catch(() => {
    });
    await new Promise(resolve => setTimeout(resolve, 30_000));
    await sample(server, 'after restart', startedAt);
    report.errors = server.errors().filter(line => /HeadBlocks/i.test(line)).slice(0, 10);
    report.lagWarnings = server.logs.filter(line => /Can't keep up|has not responded|Server thread dump/.test(line)).slice(0, 20);
} catch (error) {
    report.failure = String(error?.stack ?? error);
} finally {
    report.lagWarnings ??= server.logs.filter(line => /Can't keep up|has not responded/.test(line)).slice(0, 20);
    try {
        admin.quit();
    } catch {
    }
    await server.stop();
    clearInterval(keepAlive);
    fs.writeFileSync(path.join(server.dir, '..', `perf-${count}-${variant}.json`), JSON.stringify(report, null, 2));
    console.log(JSON.stringify({...report, samples: undefined}, null, 2));
}
