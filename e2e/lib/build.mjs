import {buildPlugin} from './server.mjs';

if (!process.env.E2E_SKIP_BUILD) {
    buildPlugin();
}
