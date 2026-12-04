import {spawn} from 'node:child_process';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import {fileURLToPath} from 'node:url';

const E2E_DIR = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const TESTS_DIR = path.join(E2E_DIR, 'tests');
const PAGE = fs.readFileSync(path.join(E2E_DIR, 'lib', 'dashboard.html'), 'utf8');
const PORT = Number(process.env.E2E_DASHBOARD_PORT ?? 4370);

const state = {startedAt: Date.now(), finishedAt: null, files: []};
const clients = new Set();

function namePattern(name) {
    if (!name.includes('${')) {
        return undefined;
    }
    const parts = name.split(/\$\{[^}]*\}/).map(part => part.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));
    return new RegExp(`^${parts.join('.+')}$`);
}

for (const name of fs.readdirSync(TESTS_DIR).filter(name => name.endsWith('.test.mjs')).sort()) {
    const source = fs.readFileSync(path.join(TESTS_DIR, name), 'utf8');
    const tests = [...source.matchAll(/^test\((['"`])(.+?)\1/gm)]
        .map(match => ({name: match[2], pattern: namePattern(match[2]), status: 'waiting', startedAt: null, duration: null, error: null}));
    state.files.push({id: path.join(TESTS_DIR, name), name: name.replace('.test.mjs', ''), status: 'waiting', startedAt: null, duration: null, tests});
}

function fileOf(absolutePath) {
    let file = state.files.find(entry => entry.id === absolutePath);
    if (!file) {
        file = {id: absolutePath, name: path.basename(absolutePath).replace('.test.mjs', ''), status: 'waiting', startedAt: null, duration: null, tests: []};
        state.files.push(file);
    }
    return file;
}

function testOf(file, name) {
    let test = file.tests.find(entry => entry.name === name)
        ?? file.tests.find(entry => entry.pattern?.test(name));
    if (test) {
        test.name = name;
        test.pattern = undefined;
    } else {
        test = {name, status: 'waiting', startedAt: null, duration: null, error: null};
        file.tests.push(test);
    }
    return test;
}

function errorOf(details) {
    const error = details?.error;
    if (!error) {
        return null;
    }
    return String(error.cause?.message ?? error.message ?? error).trim();
}

function apply(event) {
    const data = event.data ?? {};
    if (!data.file || data.nesting !== 0) {
        return false;
    }

    const file = fileOf(path.resolve(data.file));
    const isFile = path.resolve(process.cwd(), data.name ?? '') === path.resolve(data.file);

    if (isFile) {
        if (event.type === 'test:dequeue') {
            file.status = 'running';
            file.startedAt = Date.now();
        } else if (event.type === 'test:complete') {
            file.duration = data.details?.duration_ms ?? null;
            const failed = file.tests.some(test => test.status === 'failed') || Boolean(data.details?.error);
            file.status = failed ? 'failed' : 'passed';
            for (const test of file.tests.filter(test => test.status === 'waiting' || test.status === 'running')) {
                test.status = 'failed';
                test.error ??= errorOf(data.details) ?? 'did not run';
            }
        } else {
            return false;
        }
        return true;
    }

    const test = testOf(file, data.name);
    if (event.type === 'test:enqueue') {
        return true;
    }
    if (event.type === 'test:dequeue') {
        test.status = 'running';
        test.startedAt = Date.now();
        return true;
    }
    if (event.type === 'test:complete') {
        test.duration = data.details?.duration_ms ?? null;
        test.error = errorOf(data.details);
        test.status = test.error ? 'failed' : 'passed';
        return true;
    }
    return false;
}

function broadcast() {
    const payload = `data: ${JSON.stringify(state)}\n\n`;
    for (const client of clients) {
        client.write(payload);
    }
}

function startServer() {
    const server = http.createServer((request, response) => {
        if (request.url === '/events') {
            response.writeHead(200, {'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache', Connection: 'keep-alive'});
            response.write(`data: ${JSON.stringify(state)}\n\n`);
            clients.add(response);
            request.on('close', () => clients.delete(response));
            return;
        }
        if (request.url === '/state') {
            response.writeHead(200, {'Content-Type': 'application/json'});
            response.end(JSON.stringify(state));
            return;
        }
        response.writeHead(200, {'Content-Type': 'text/html; charset=utf-8'});
        response.end(PAGE);
    });
    const url = `http://localhost:${PORT}`;
    server.on('error', error => {
        process.stderr.write(`\nE2E dashboard unavailable (${error.code ?? error.message}), is another run still serving ${url}? The tests go on without it.\n\n`);
    });
    server.listen(PORT, '127.0.0.1', () => {
        process.stderr.write(`\nE2E dashboard: ${url}\n\n`);
        openBrowser(url);
    });
    return server;
}

function openBrowser(url) {
    if (process.env.CI || process.env.E2E_DASHBOARD_OPEN === '0') {
        return;
    }

    const [command, args] = process.platform === 'win32'
        ? ['cmd.exe', ['/d', '/c', 'start', '""', url]]
        : [process.platform === 'darwin' ? 'open' : 'xdg-open', [url]];
    try {
        spawn(command, args, {detached: true, stdio: 'ignore', windowsVerbatimArguments: process.platform === 'win32'}).unref();
    } catch {
        process.stderr.write(`Open ${url} in your browser.\n`);
    }
}

export function dashboard({keepServing}) {
    return async function* (source) {
        if (process.env.CI || process.env.E2E_DASHBOARD === '0') {
            for await (const event of source) {
                void event;
            }
            return;
        }

        const server = startServer();

        for await (const event of source) {
            if (apply(event)) {
                broadcast();
            }
        }

        state.finishedAt = Date.now();
        for (const file of state.files.filter(file => file.status === 'waiting' || file.status === 'running')) {
            file.status = 'failed';
        }
        broadcast();

        if (!server.listening) {
            return;
        }

        if (!keepServing) {
            for (const client of clients) {
                client.end();
            }
            server.close();
            return;
        }

        const failed = state.files.some(file => file.status === 'failed');
        yield `\nE2E dashboard: run ${failed ? 'FAILED' : 'passed'}, still served at http://localhost:${PORT} (Ctrl+C to quit)\n`;
        await new Promise(() => {
        });
    };
}

export default dashboard({keepServing: false});
