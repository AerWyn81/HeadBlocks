import net from 'node:net';

const LOGIN = 3;
const COMMAND = 2;

export class Rcon {
    constructor(host, port, password) {
        this.host = host;
        this.port = port;
        this.password = password;
        this.nextId = 1;
        this.pending = new Map();
        this.buffer = Buffer.alloc(0);
    }

    async connect() {
        this.socket = net.connect(this.port, this.host);
        this.socket.on('data', data => this.#onData(data));
        this.socket.on('error', err => this.#failAll(err));
        this.socket.on('close', () => this.#failAll(new Error('RCON connection closed')));
        await new Promise((resolve, reject) => {
            this.socket.once('connect', resolve);
            this.socket.once('error', reject);
        });

        const id = await this.#send(LOGIN, this.password);
        if (id === -1) {
            throw new Error('RCON authentication failed');
        }
    }

    async command(command) {
        return (await this.#request(COMMAND, command)).body;
    }

    close() {
        this.socket?.destroy();
    }

    async #send(type, body) {
        return (await this.#request(type, body)).id;
    }

    #request(type, body) {
        const id = this.nextId++;
        const payload = Buffer.from(body, 'utf8');
        const packet = Buffer.alloc(14 + payload.length);
        packet.writeInt32LE(10 + payload.length, 0);
        packet.writeInt32LE(id, 4);
        packet.writeInt32LE(type, 8);
        payload.copy(packet, 12);

        return new Promise((resolve, reject) => {
            this.pending.set(id, {resolve, reject});
            this.socket.write(packet);
        });
    }

    #onData(data) {
        this.buffer = Buffer.concat([this.buffer, data]);
        while (this.buffer.length >= 4) {
            const length = this.buffer.readInt32LE(0);
            if (this.buffer.length < length + 4) {
                return;
            }

            const id = this.buffer.readInt32LE(4);
            const body = this.buffer.toString('utf8', 12, length + 2);
            this.buffer = this.buffer.subarray(length + 4);

            const key = id === -1 ? [...this.pending.keys()][0] : id;
            const request = this.pending.get(key);
            if (request) {
                this.pending.delete(key);
                request.resolve({id, body});
            }
        }
    }

    #failAll(err) {
        for (const request of this.pending.values()) {
            request.reject(err);
        }
        this.pending.clear();
    }
}
