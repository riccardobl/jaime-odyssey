import assert from 'node:assert/strict';
import {mkdtemp, rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {chromium} from 'playwright-core';

const url = process.argv[2] || 'http://127.0.0.1:8080/';
const profile = await mkdtemp(join(tmpdir(), 'jaime-settings-'));
const errors = [];

async function session(restart) {
    const context = await chromium.launchPersistentContext(profile, {
        channel: 'chrome', headless: true, viewport: {width: 860, height: 550},
        args: ['--enable-webgl', '--enable-unsafe-swiftshader', '--no-proxy-server']
    });
    try {
        const page = await context.newPage();
        const events = [];
        page.on('pageerror', error => errors.push(error.message));
        page.on('console', message => {
            const text = message.text();
            if (text.startsWith('SUNWAKE_')) events.push(text);
            if (/Exception|SEVERE|Cannot (load|save) game settings|IndexedDB unavailable/.test(text)) {
                errors.push(text);
            }
        });
        async function play() {
            await page.getByRole('button', {name: 'Play', exact: true}).click({timeout: 40000});
            await page.locator('#jmeLoading').waitFor({state: 'hidden', timeout: 45000});
            await page.waitForTimeout(300);
            assert.deepEqual(errors, []);
            assert.ok(events.some(text => text.startsWith('SUNWAKE_READY')));
        }
        async function restartDisplay(x, y) {
            events.length = 0;
            await Promise.all([
                page.waitForEvent('framenavigated', {
                    predicate: frame => frame === page.mainFrame(), timeout: 15000
                }),
                page.mouse.click(x, y)
            ]);
            await play();
        }
        async function click(x, y, expected) {
            const event = page.waitForEvent('console', {
                predicate: message => message.text() === expected, timeout: 8000
            });
            await page.mouse.click(x, y);
            await event;
            await page.waitForTimeout(300);
        }
        await page.goto(url);
        await play();
        if (!restart) {
            assert.ok(events.includes('SUNWAKE_VSYNC true'));
            assert.ok(events.includes('SUNWAKE_FULLSCREEN false'));
            assert.ok(events.includes('SUNWAKE_PAINT 0'));
            assert.ok(events.includes('SUNWAKE_MSAA 1'));
            await click(600, 84, 'SUNWAKE_MSAA 2');
            await click(600, 84, 'SUNWAKE_MSAA 4');
            await click(679, 35, 'SUNWAKE_PAINT 2');
            await click(195, 82, 'SUNWAKE_EFFECT 1 false');
            await click(315, 35, 'SUNWAKE_STATS true');
            await restartDisplay(434, 35);
        }
        assert.ok(events.includes('SUNWAKE_VSYNC false'));
        assert.ok(events.includes('SUNWAKE_MSAA 4'));
        assert.ok(events.includes('SUNWAKE_PAINT 2'));
        assert.ok(events.includes('SUNWAKE_EFFECT 1 false'));
        if (restart) {
            await click(315, 35, 'SUNWAKE_STATS false');
            await restartDisplay(434, 35);
            assert.ok(events.includes('SUNWAKE_VSYNC true'));
            for (const enabled of [true, false]) {
                await restartDisplay(751, 85);
                assert.ok(events.includes('SUNWAKE_FULLSCREEN ' + enabled));
                // The official launcher waits for a new gesture on the canvas after reload.
                await page.mouse.click(430, 300);
                await page.waitForFunction(on => !!document.fullscreenElement === on, enabled, {timeout: 5000});
            }
            await page.keyboard.press('Enter');
            await page.waitForTimeout(900);
            assert.ok(events.includes('SUNWAKE_GO'));
        }
        assert.deepEqual(errors, []);
        console.log(restart ? 'Browser restart passed' : 'Page reload passed');
    } finally {
        await context.close();
    }
}

try {
    await session(false);
    await session(true);
} finally {
    await rm(profile, {recursive: true, force: true});
}
