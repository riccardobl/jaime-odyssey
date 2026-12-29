import {chromium} from 'playwright-core';
import assert from 'node:assert/strict';

const url = process.argv[2] || 'http://127.0.0.1:8080/';
const relay = process.argv[3] || 'ws://127.0.0.1:5111/';
const browser = await chromium.launch({channel: 'chrome', headless: true, args: [
    '--enable-webgl', '--enable-unsafe-swiftshader', '--disable-backgrounding-occluded-windows',
    '--disable-renderer-backgrounding'
]});
const errors = [];

async function player(paint) {
    const page = await browser.newPage({viewport: {width: 860, height: 550}});
    const events = [];
    const sockets = [];
    if (relay !== 'wss://odyssey.jmonkeyengine.org/') {
        await page.addInitScript(target => {
            window.WebSocket = class extends WebSocket {
                constructor(address, protocols) {
                    super(address === 'wss://odyssey.jmonkeyengine.org/' ? target : address, protocols);
                }
            };
        }, relay);
    }
    page.on('console', message => {
        const line = message.text();
        if (line.startsWith('SUNWAKE_')) events.push(line);
        if (/Exception|Terminating connection/.test(line)) errors.push(line);
    });
    page.on('pageerror', error => errors.push(error.message));
    page.on('websocket', socket => sockets.push(socket.url()));
    async function waitFor(text) {
        for (let attempt = 0; attempt < 400; attempt++) {
            if (events.some(line => line.includes(text))) return;
            assert.deepEqual(errors, []);
            await page.waitForTimeout(100);
        }
        throw new Error('Missing ' + text + ' in ' + events.slice(-10));
    }
    await page.goto(url);
    await page.getByRole('button', {name: 'Play', exact: true}).click({timeout: 80000});
    await waitFor('SUNWAKE_READY');
    await page.locator('#jmeLoading').waitFor({state: 'hidden', timeout: 30000});
    await page.mouse.click(589 + paint * 45, 35);
    await waitFor('SUNWAKE_PAINT ' + paint);
    return {page, sockets, waitFor};
}

try {
    const [first, second] = await Promise.all([player(2), player(4)]);
    await first.page.mouse.click(698, 477);
    await first.waitFor('SUNWAKE_GO');
    await first.page.keyboard.down('d');
    await first.page.waitForTimeout(850);
    await first.page.keyboard.up('d');
    await second.page.mouse.click(698, 477);
    await second.waitFor('SUNWAKE_GO');
    await Promise.all([first.waitFor('SUNWAKE_GHOST paint=4'), second.waitFor('SUNWAKE_GHOST paint=2')]);
    assert.deepEqual(first.sockets, [relay]);
    assert.deepEqual(second.sockets, [relay]);
    assert.deepEqual(errors, []);
    console.log('Both players saw the other boat with the expected paint.');
} finally {
    await browser.close();
}
