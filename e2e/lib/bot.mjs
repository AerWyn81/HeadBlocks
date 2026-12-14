import mineflayer from 'mineflayer';
import vec3 from 'vec3';
import {BOT_VERSION, SERVER_PORT} from './server.mjs';

export const HEAD_TEXTURE ='eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOWQ5Y2M1OGFkMjVhMWFiMTZkMzZiYjVkNmQ0OTNjOGY1ODk4YzJiZjMwMmI2NGUzMjU5MjFjNDFjMzU4NjcifX19';
const HEAD_ITEM = 'minecraft:player_head['
    + 'minecraft:custom_data={PublicBukkitValues:{"headblocks:hb_head":""}},'
    + `minecraft:profile={properties:[{name:"textures",value:"${HEAD_TEXTURE}"}]}]`;

function plainText(node) {
    if (node === null || node === undefined) {
        return '';
    }
    if (typeof node === 'string' || typeof node === 'number') {
        return String(node);
    }
    if (Array.isArray(node)) {
        return node.map(plainText).join('');
    }
    if (node.translate !== undefined && node.text === undefined) {
        return '';
    }
    return (node.text ?? node[''] ?? '') + (node.extra ?? []).map(plainText).join('');
}

const PLACED = /HeadBlock placed/;

export class TestBot {
    constructor(server, username = 'HBTester') {
        this.server = server;
        this.username = username;
        this.messages = [];
        this.sounds = [];
        this.titles = [];
        this.spawned = [];
    }

    async join() {
        this.messages = [];
        this.sounds = [];
        this.titles = [];
        this.spawned = [];
        this.bot = mineflayer.createBot({
            host: '127.0.0.1',
            port: SERVER_PORT,
            username: this.username,
            version: BOT_VERSION,
            auth: 'offline',
            hideErrors: false,
        });
        this.bot.on('message', message => {
            const text = plainText(message.json) || message.toString();
            this.messages.push(text);
            this.bot.emit('hb:message', text);
            if (process.env.E2E_VERBOSE) {
                console.log(`[chat] ${text}`);
            }
            if (process.env.E2E_VERBOSE === 'raw') {
                console.log(`[raw] ${JSON.stringify(message.json)}`);
            }
        });

        this.bot.on('soundEffectHeard', (name, position, volume, pitch) => this.sounds.push({
            name,
            pitch,
            at: Date.now()
        }));
        this.bot.on('hardcodedSoundEffectHeard', (id, category, position, volume, pitch) =>
            this.sounds.push({name: this.bot.registry?.sounds?.[id]?.name ?? String(id), pitch, at: Date.now()}));
        this.bot.on('entitySpawn', entity => this.spawned.push(entity.name));
        this.bot._client.on('set_title_text', packet => this.titles.push({
            text: JSON.stringify(packet.text),
            type: 'title'
        }));
        this.bot._client.on('set_title_subtitle', packet => this.titles.push({
            text: JSON.stringify(packet.text),
            type: 'subtitle'
        }));

        await new Promise((resolve, reject) => {
            this.bot.once('spawn', resolve);
            this.bot.once('kicked', reason => reject(new Error(`Bot kicked: ${JSON.stringify(reason)}`)));
            this.bot.once('error', reject);
        });
        await this.bot.waitForTicks(20);
    }

    async becomeAdmin() {
        await this.server.console(`op ${this.username}`);
        await this.server.console(`gamemode creative ${this.username}`);
        await this.bot.waitForTicks(10);
    }

    quit() {
        this.bot?.quit();
    }

    async disconnected() {
        if (!this.bot) {
            return;
        }
        await new Promise(resolve => {
            if (!this.bot._client.socket || this.bot._client.socket.destroyed) {
                resolve();
                return;
            }
            this.bot.once('end', resolve);
        });
    }

    mark() {
        return this.messages.length;
    }

    async command(command, expected, {timeout = 10_000, settle = true} = {}) {
        const reload = /^hb reload\b/i.test(command);
        if (reload && settle) {
            await this.server.beforeReload();
        }
        const since = this.mark();
        this.bot.chat(`/${command}`);
        const reply = expected ? await this.waitForMessage(expected, {since, timeout}) : undefined;
        if (reload) {
            this.server.reloadedAt = Date.now();
        }
        return reply;
    }

    waitForMessage(pattern, {since = 0, timeout = 10_000} = {}) {
        const found = this.messages.slice(since).find(message => pattern.test(message));
        if (found) {
            return Promise.resolve(found);
        }

        return new Promise((resolve, reject) => {
            const onMessage = message => {
                if (pattern.test(message)) {
                    cleanup();
                    resolve(message);
                }
            };
            const timer = setTimeout(() => {
                cleanup();
                reject(new Error(`Timed out waiting for chat ${pattern}. Last messages:\n${this.messages.slice(since).join('\n')}`));
            }, timeout);
            const cleanup = () => {
                clearTimeout(timer);
                this.bot.off('hb:message', onMessage);
            };
            this.bot.on('hb:message', onMessage);
        });
    }

    groundSpots(count, row = 2) {
        const origin = this.bot.entity.position.floored();
        const spots = [];
        for (let i = 0; spots.length < count; i++) {
            const dx = (i % 7) - 3;
            const dz = row + Math.floor(i / 7);
            spots.push(origin.offset(dx, -1, dz));
        }
        return spots;
    }

    async teleportTo(other) {
        await this.server.console(`tp ${this.username} ${other.username}`);
        await this.bot.waitForTicks(10);
    }

    async claimHead(ground) {
        const head = this.bot.blockAt(ground.offset(0, 1, 0));
        await this.bot.lookAt(head.position.offset(0.5, 0.5, 0.5), true);
        await this.bot.activateBlock(head);
    }

    async breakHead(ground) {
        const head = this.bot.blockAt(ground.offset(0, 1, 0));
        await this.bot.lookAt(head.position.offset(0.5, 0.5, 0.5), true);
        this.bot.setControlState('sneak', true);
        await this.bot.waitForTicks(5);
        try {
            await this.bot.dig(head, true);
        } finally {
            this.bot.setControlState('sneak', false);
        }
    }

    entityAt(ground, name) {
        const spot = ground.offset(0.5, 1, 0.5);
        return Object.values(this.bot.entities).find(entity => entity.name === name
            && Math.abs(entity.position.x - spot.x) < 0.6 && Math.abs(entity.position.z - spot.z) < 0.6
            && Math.abs(entity.position.y - spot.y) < 1);
    }

    async claimEntityHead(ground) {
        const target = this.entityAt(ground, 'interaction');
        if (!target) {
            throw new Error(`No head entity at ${ground.offset(0, 1, 0)}`);
        }
        await this.bot.lookAt(target.position.offset(0, 0.5, 0), true);
        await this.bot.activateEntity(target);
    }

    blockAbove(ground) {
        return this.bot.blockAt(ground.offset(0, 1, 0));
    }

    async holdHead(count = 1) {
        await this.server.console(`give ${this.username} ${HEAD_ITEM} ${count}`);
        await this.bot.waitForTicks(10);

        const item = this.bot.inventory.items().find(stack => stack.name === 'player_head');
        if (!item) {
            throw new Error('The HeadBlocks head item was not given');
        }
        await this.bot.equip(item, 'hand');
    }

    async moveTo(x, y, z) {
        await this.server.console(`tp ${this.username} ${x + 0.5} ${y} ${z + 0.5}`);
        await this.bot.waitForTicks(20);
    }

    headsAround(ground) {
        const heads = [];
        for (let dx = -1; dx <= 1; dx++) {
            for (let dz = -1; dz <= 1; dz++) {
                const block = this.bot.blockAt(ground.offset(dx, 1, dz));
                if ((dx !== 0 || dz !== 0) && block?.name.includes('head')) {
                    heads.push(block.position.toString());
                }
            }
        }
        return heads;
    }

    async placeHeads(spots, {expect = PLACED} = {}) {
        await this.holdHead(spots.length);

        this.bot.setControlState('sneak', true);
        await this.bot.waitForTicks(5);
        try {
            for (const ground of spots) {
                const since = this.mark();
                const neighboursBefore = this.headsAround(ground);
                const reference = this.bot.blockAt(ground);
                await this.bot.lookAt(ground.offset(0.5, 1, 0.5), true);
                await this.bot.placeBlock(reference, vec3(0, 1, 0)).catch(() => {
                });
                await this.waitForMessage(expect, {since});
                if (expect === PLACED) {
                    await this.bot.waitForTicks(2);
                    const misplaced = this.headsAround(ground).filter(spot => !neighboursBefore.includes(spot));
                    if (!this.bot.blockAt(ground.offset(0, 1, 0))?.name.includes('head') && misplaced.length > 0) {
                        throw new Error(`The head meant for ${ground.offset(0, 1, 0)} was placed at ${misplaced.join(', ')}`);
                    }
                }
            }
        } finally {
            this.bot.setControlState('sneak', false);
        }
    }
}
