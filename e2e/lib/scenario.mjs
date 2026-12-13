import {after, before} from 'node:test';
import {TestServer} from './server.mjs';
import {TestBot} from './bot.mjs';

export function scenario(name, {players = [], platform, plugin} = {}) {
    const server = new TestServer(name, {platform, plugin});
    const admin = new TestBot(server, 'HBAdmin');
    const bots = Object.fromEntries(players.map(player => [player, new TestBot(server, player)]));

    before(async () => {
        await server.prepare();
        await server.start();
        await admin.join();
        await admin.becomeAdmin();
        for (const bot of Object.values(bots)) {
            await bot.join();
            await bot.teleportTo(admin);
        }
    });

    after(async () => {
        for (const bot of [admin, ...Object.values(bots)]) {
            bot.quit();
        }
        await server.stop();
    });

    async function restart({plugin, whileStopped} = {}) {
        const online = [admin, ...Object.values(bots)];
        for (const bot of online) {
            bot.quit();
            await bot.disconnected();
        }
        await server.stop();
        await whileStopped?.();
        if (plugin) {
            server.installPlugin(plugin);
        }
        await server.start();
        for (const bot of online) {
            await bot.join();
            if (bot !== admin) {
                await bot.teleportTo(admin);
            }
        }
    }

    return {server, admin, ...bots, restart};
}
