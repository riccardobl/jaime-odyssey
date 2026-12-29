import assert from 'node:assert/strict';
import {chromium} from 'playwright-core';

const browser = await chromium.launch({channel: 'chrome', headless: true,
    args: ['--enable-webgl', '--enable-unsafe-swiftshader']});
const url = process.argv[2] || 'http://127.0.0.1:8080/';

async function race(touch) {
    const page = await browser.newPage({isMobile: touch, hasTouch: touch,
        viewport: touch ? {width: 390, height: 844} : {width: 1280, height: 720}});
    const errors = [];
    page.on('pageerror', e => errors.push(e.message));
    page.on('console', message => {
        if (/Exception|SEVERE|GL_INVALID|Error compiling/.test(message.text())) errors.push(message.text());
    });
    // Supply standard Gamepad API snapshots. The engine still polls and dispatches every event.
    await page.addInitScript(() => {
        window.pads = [];
        Object.defineProperty(navigator, 'getGamepads', {value: () => window.pads});
    });
    const setPad = (buttons = [], axis = 0) => page.evaluate(({buttons, axis}) => {
        window.pads = buttons === null ? [] : [{
            index: 0, id: 'Test controller', mapping: 'standard', connected: true,
            timestamp: performance.now(), axes: [axis, 0, 0, 0],
            buttons: Array.from({length: 17}, (_, i) => ({
                pressed: buttons.includes(i), value: Number(buttons.includes(i))
            }))
        }];
    }, {buttons, axis});
    const expect = async (marker, action) => {
        const event = page.waitForEvent('console', {
            predicate: msg => msg.text().startsWith('SUNWAKE_' + marker), timeout: 30000
        });
        await action();
        const text = (await event).text();
        console.log(touch ? 'mobile' : 'desktop', text);
        return text;
    };
    await page.goto(url);
    await page.getByRole('button', {name: 'Play', exact: true}).click({timeout: 60000});
    await page.locator('#jmeLoading').waitFor({state: 'hidden'});
    await expect('GO', () => setPad([0]));
    await setPad();
    await page.waitForTimeout(300);
    await expect('PAUSE true', () => setPad([9]));
    await setPad();
    await page.waitForTimeout(300);
    await expect('PAUSE false', () => setPad([9]));
    await setPad();
    const gate = await expect('GATE 1 ', () => setPad([7], .8));
    assert.ok(parseFloat(gate.split('x=')[1]) > 2, 'The stick must steer to the right');
    await expect('BRAKE true', () => setPad([6]));
    await expect('BRAKE false', () => setPad(null));
    if (touch) {
        // Unplugging while braking should immediately restore the virtual B button.
        const cdp = await page.context().newCDPSession(page);
        await expect('BRAKE true', () => cdp.send('Input.dispatchTouchEvent', {
            type: 'touchStart', touchPoints: [{x: 360, y: 523, id: 1}]
        }));
        await expect('BRAKE false', () => cdp.send('Input.dispatchTouchEvent', {
            type: 'touchEnd', touchPoints: []
        }));
    } else {
        await expect('BRAKE true', () => page.keyboard.down('s'));
        await expect('BRAKE false', () => page.keyboard.up('s'));
        await expect('PAUSE true', () => page.keyboard.press('Escape'));
    }
    assert.deepEqual(errors, []);
    await page.close();
}

try {
    await race(false);
    await race(true);
} finally {
    await browser.close();
}
