import assert from 'node:assert/strict';
import {chromium} from 'playwright-core';

const browser = await chromium.launch({channel: 'chrome', headless: true,
    args: ['--enable-webgl', '--no-proxy-server']});
const page = await browser.newPage({viewport: {width: 390, height: 844},
    isMobile: true, hasTouch: true, deviceScaleFactor: 2});
const errors = [];
const events = [];
page.on('pageerror', e => errors.push(e.message));
page.on('console', message => {
    const text = message.text();
    if (text.startsWith('SUNWAKE_')) {
        events.push(text);
        console.log(text);
    }
    if (/Exception|SEVERE|GL_INVALID|Error compiling/.test(text)) errors.push(text);
});
const wait = async marker => {
    for (let i = 0; i < 500; i++) {
        const match = events.find(line => line.includes('SUNWAKE_' + marker));
        if (match) return match;
        await page.waitForTimeout(50);
    }
    throw new Error('Missing ' + marker);
};
const cdp = await page.context().newCDPSession(page);
const fingers = (type, ...touchPoints) => cdp.send('Input.dispatchTouchEvent', {type, touchPoints});
async function checkResolution() {
    const size = await page.locator('#jme').evaluate(canvas => {
        const gl = canvas.getContext('webgl2');
        return [gl.drawingBufferWidth, gl.drawingBufferHeight];
    });
    const {width, height} = page.viewportSize();
    assert.deepEqual(size, [width * 2, height * 2]);
}
async function play() {
    await page.getByRole('button', {name: 'Play', exact: true}).tap({timeout: 40000});
    await wait('READY');
    await page.locator('#jmeLoading').waitFor({state: 'hidden', timeout: 30000});
    await page.waitForTimeout(450);
}
try {
    await page.goto(process.argv[2] || 'http://127.0.0.1:8080/');
    await play();
    await checkResolution();
    await page.screenshot({path: 'build/touch-dock.png'});
    for (const enabled of [true, false]) {
        events.length = 0;
        await Promise.all([
            page.waitForEvent('framenavigated', {
                predicate: frame => frame === page.mainFrame(), timeout: 15000
            }),
            page.touchscreen.tap(317, 125)
        ]);
        await play();
        await wait('FULLSCREEN ' + enabled);
        await page.touchscreen.tap(195, 300);
        await page.waitForFunction(on => !!document.fullscreenElement === on, enabled, {timeout: 5000});
        await page.waitForTimeout(300);
    }
    await wait('MSAA 1');
    // Cycle all fixed presets and return to the initial one before racing.
    for (const preset of [2, 4, 8, 1]) {
        events.length = 0;
        await page.touchscreen.tap(317, 173);
        await wait('MSAA ' + preset);
        await page.waitForTimeout(180);
    }
    await page.touchscreen.tap(157, 173);
    await wait('PAINT 3');
    await page.touchscreen.tap(195, 798);
    await wait('GO');
    await wait('GATE 1 clear=true');
    await page.waitForTimeout(400);
    await page.touchscreen.tap(256, 523);
    await wait('TRICK_BOOST');
    await page.touchscreen.tap(344, 39);
    await wait('PAUSE true');
    await page.waitForTimeout(180);
    await page.touchscreen.tap(316, 35);
    await wait('STATS true');
    await page.setViewportSize({width: 844, height: 390});
    await page.waitForTimeout(650);
    await checkResolution();
    await page.screenshot({path: 'build/touch-landscape.png'});
    await page.touchscreen.tap(278, 27);
    await wait('STATS false');
    await page.waitForTimeout(130);
    events.length = 0;
    await page.touchscreen.tap(718, 334);
    await wait('GO');
    const left = {x: 102, y: 242, id: 1};
    const brake = {x: 719, y: 242, id: 2};
    const boost = {x: 667, y: 294, id: 3};
    await fingers('touchStart', {x: 152, y: 242, id: 1});
    await fingers('touchMove', left);
    await page.waitForTimeout(180);
    await fingers('touchStart', left, brake);
    await wait('BRAKE true');
    await page.waitForTimeout(350);
    await page.screenshot({path: 'build/touch-brake.png'});
    await fingers('touchEnd');
    await wait('BRAKE false');
    await fingers('touchStart', boost);
    await page.waitForTimeout(250);
    await fingers('touchEnd');
    const gate = await wait('GATE 2');
    assert.ok(parseFloat(gate.split('x=')[1]) < -2, 'The first finger must keep steering during braking');
    await fingers('touchStart', boost);
    await page.waitForTimeout(1600);
    await page.screenshot({path: 'build/touch-boost.png'});
    await fingers('touchCancel');
    await page.waitForTimeout(200);
    assert.deepEqual(errors, []);
} finally {
    await browser.close();
}
