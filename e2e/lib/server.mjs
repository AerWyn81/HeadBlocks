import {spawn, spawnSync} from 'node:child_process';
import {EventEmitter} from 'node:events';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import {fileURLToPath} from 'node:url';
import YAML from 'yaml';
import {Rcon} from './rcon.mjs';

const E2E_DIR = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const ROOT_DIR = path.resolve(E2E_DIR, '..');
const CACHE_DIR = path.join(E2E_DIR, '.cache');

export const MC_VERSION = process.env.MC_VERSION ?? '26.1.2';
export const BOT_VERSION = process.env.BOT_VERSION ?? '26.1';
const RELOAD_SETTLE_MS = 2000;
export const SERVER_PORT = Number(process.env.SERVER_PORT ?? 25599);
const RCON_PORT = Number(process.env.RCON_PORT ?? 25598);
const RCON_PASSWORD = 'headblocks-e2e';

export function buildPlugin() {
    const windows = process.platform === 'win32';
    const gradlew = path.join(ROOT_DIR, windows ? 'gradlew.bat' : 'gradlew');
    const result = windows
        ? spawnSync('cmd.exe', ['/d', '/c', gradlew, 'paperJar', '-q'], {cwd: ROOT_DIR, stdio: 'inherit'})
        : spawnSync(gradlew, ['paperJar', '-q'], {cwd: ROOT_DIR, stdio: 'inherit'});
    if (result.status !== 0) {
        throw new Error('gradlew paperJar failed');
    }
}

export function pluginJar() {
    const dir = path.join(ROOT_DIR, 'build');
    const jars = fs.readdirSync(dir)
        .filter(name => /^HeadBlocks-.*\.jar$/.test(name) && !name.includes('-spigot'))
        .map(name => path.join(dir, name))
        .sort((a, b) => fs.statSync(b).mtimeMs - fs.statSync(a).mtimeMs);
    if (jars.length === 0) {
        throw new Error('No HeadBlocks jar in build/, run gradlew paperJar');
    }
    return jars[0];
}

async function serverJar(platform) {
    if (platform === 'paper' && process.env.PAPER_JAR) {
        return process.env.PAPER_JAR;
    }
    if (platform === 'folia' && process.env.FOLIA_JAR) {
        return process.env.FOLIA_JAR;
    }

    const runPaperCache = path.join(os.homedir(), '.gradle', 'caches', 'run-task-jars', platform, 'jars', MC_VERSION);
    if (fs.existsSync(runPaperCache)) {
        const builds = fs.readdirSync(runPaperCache)
            .filter(name => /^\d+\.jar$/.test(name))
            .sort((a, b) => parseInt(b) - parseInt(a));
        if (builds.length > 0) {
            return path.join(runPaperCache, builds[0]);
        }
    }

    fs.mkdirSync(CACHE_DIR, {recursive: true});
    const headers = {'User-Agent': 'headblocks-e2e'};
    const response = await fetch(`https://fill.papermc.io/v3/projects/${platform}/versions/${MC_VERSION}/builds/latest`, {headers});
    if (!response.ok) {
        throw new Error(`No ${platform} build for ${MC_VERSION}: HTTP ${response.status}`);
    }

    const build = await response.json();
    const download = build.downloads['server:default'];
    const target = path.join(CACHE_DIR, download.name);
    if (!fs.existsSync(target)) {
        const jar = await fetch(download.url, {headers});
        fs.writeFileSync(target, Buffer.from(await jar.arrayBuffer()));
    }
    return target;
}

export async function releasedPluginJar(version) {
    fs.mkdirSync(CACHE_DIR, {recursive: true});
    const target = path.join(CACHE_DIR, `HeadBlocks-${version}.jar`);
    if (!fs.existsSync(target)) {
        const url = `https://github.com/AerWyn81/HeadBlocks/releases/download/${version}/HeadBlocks-${version}.jar`;
        const response = await fetch(url, {headers: {'User-Agent': 'headblocks-e2e'}});
        if (!response.ok) {
            throw new Error(`No HeadBlocks ${version} release jar: HTTP ${response.status}`);
        }
        fs.writeFileSync(target, Buffer.from(await response.arrayBuffer()));
    }
    return target;
}

export class TestServer extends EventEmitter {
    constructor(name = MC_VERSION, {platform = 'paper', plugin} = {}) {
        super();
        this.dir = path.join(E2E_DIR, '.work', name);
        this.platform = platform;
        this.plugin = plugin;
        this.logs = [];
    }

    get pluginDir() {
        return path.join(this.dir, 'plugins', 'HeadBlocks');
    }

    async prepare() {
        fs.rmSync(this.dir, {recursive: true, force: true});
        fs.mkdirSync(path.join(this.dir, 'plugins'), {recursive: true});

        this.jar = await serverJar(this.platform);
        this.installPlugin(this.plugin ? await this.plugin() : pluginJar());
        fs.writeFileSync(path.join(this.dir, 'eula.txt'), 'eula=true\n');
        fs.writeFileSync(path.join(this.dir, 'server.properties'), [
            `server-port=${SERVER_PORT}`,
            'online-mode=false',
            'enable-rcon=true',
            `rcon.port=${RCON_PORT}`,
            `rcon.password=${RCON_PASSWORD}`,
            'level-type=minecraft\\:flat',
            'generate-structures=false',
            'spawn-monsters=false',
            'spawn-animals=false',
            'spawn-protection=0',
            'view-distance=4',
            'simulation-distance=4',
            'difficulty=peaceful',
            'allow-flight=true',
            'max-players=4',
            'level-seed=headblocks',
        ].join('\n') + '\n');
    }

    installPlugin(jar = pluginJar()) {
        fs.copyFileSync(jar, path.join(this.dir, 'plugins', 'HeadBlocks.jar'));
    }

    async start() {
        const since = this.mark();
        this.process = spawn('java', ['-Xmx2G', '-Dcom.mojang.eula.agree=true', '-jar', this.jar, '--nogui'], {cwd: this.dir});

        let partial = '';
        const onData = data => {
            const lines = (partial + data.toString()).split(/\r?\n/);
            partial = lines.pop();
            for (const line of lines) {
                this.logs.push(line);
                this.emit('line', line);
                if (process.env.E2E_VERBOSE) {
                    console.log(`[server] ${line}`);
                }
            }
        };
        this.process.stdout.on('data', onData);
        this.process.stderr.on('data', onData);
        this.exited = new Promise(resolve => this.process.once('exit', resolve));

        await this.waitForLog(/Done \([\d.,]+s\)!/, {since, timeout: 240_000});

        this.rcon = new Rcon('127.0.0.1', RCON_PORT, RCON_PASSWORD);
        await this.rcon.connect();
    }

    async stop() {
        if (!this.process || this.process.exitCode !== null) {
            return;
        }

        try {
            await this.rcon.command('stop');
        } catch {
            this.process.kill();
        }
        this.rcon?.close();

        const timeout = setTimeout(() => this.process.kill('SIGKILL'), 60_000);
        await this.exited;
        clearTimeout(timeout);
    }

    async restart() {
        await this.stop();
        await this.start();
    }

    async console(command) {
        return (await this.rcon.command(command)).replace(/§[0-9a-fk-orx]/gi, '');
    }

    mark() {
        return this.logs.length;
    }

    waitForLog(pattern, {since = 0, timeout = 30_000} = {}) {
        const found = this.logs.slice(since).find(line => pattern.test(line));
        if (found) {
            return Promise.resolve(found);
        }

        return new Promise((resolve, reject) => {
            const onLine = line => {
                if (pattern.test(line)) {
                    cleanup();
                    resolve(line);
                }
            };
            const onExit = () => {
                cleanup();
                reject(new Error(`Server exited while waiting for ${pattern}`));
            };
            const timer = setTimeout(() => {
                cleanup();
                reject(new Error(`Timed out waiting for server log ${pattern}`));
            }, timeout);
            const cleanup = () => {
                clearTimeout(timer);
                this.off('line', onLine);
                this.process.off('exit', onExit);
            };
            this.on('line', onLine);
            this.process.once('exit', onExit);
        });
    }

    readYaml(relativePath) {
        const file = path.join(this.pluginDir, relativePath);
        return fs.existsSync(file) ? YAML.parse(fs.readFileSync(file, 'utf8')) : null;
    }

    async flushHuntFiles() {
        await this.beforeReload();
        const reply = await this.console('hb reload');
        this.reloadedAt = Date.now();
        if (!/successfully reloaded/.test(reply)) {
            throw new Error(`hb reload did not complete: ${reply}`);
        }
    }

    async beforeReload() {
        const wait = (this.reloadedAt ?? 0) + RELOAD_SETTLE_MS - Date.now();
        if (wait > 0) {
            await new Promise(resolve => setTimeout(resolve, wait));
        }
    }

    editYaml(relativePath, edit) {
        const file = path.join(this.pluginDir, relativePath);
        const document = YAML.parseDocument(fs.readFileSync(file, 'utf8'));
        edit(document);
        fs.writeFileSync(file, document.toString());
    }

    errors(since = 0) {
        return this.logs.slice(since)
            .filter(line => /\b(ERROR|SEVERE)\b|Exception/.test(line))
            .filter(line => !/StacklessClosedChannelException/.test(line))
            .filter(line => !(process.platform === 'win32' && /Cannot save hunt file \S+: \S+\.tmp -> /.test(line)));
    }
}
