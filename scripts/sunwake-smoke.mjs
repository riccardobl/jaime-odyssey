import {chromium} from 'playwright-core';
import assert from 'node:assert/strict';
const url = process.argv[2] || 'http://127.0.0.1:8080/';
const browser = await chromium.launch({channel: 'chrome', headless: true,
    args: ['--enable-webgl', '--enable-unsafe-swiftshader',  '--no-proxy-server']});
const page = await browser.newPage({viewport: {width: 860, height: 550}});
const events = [];
const errors = [];
page.on('pageerror', e => errors.push(e.message));
page.on('console', m => {
    const message = m.text();
    if (message.includes('SUNWAKE_')) {
        events.push(message);
        console.log(message);
    }
    if (/Exception|SEVERE|GL_INVALID|Error compiling/.test(message)) errors.push(message);
});
await page.addInitScript(() => {
    window.meters = [];
    window.slaps = [];
    const play = AudioBufferSourceNode.prototype.start;
    AudioBufferSourceNode.prototype.start = function(...args) {
        // The hull landing sample is 790 ms long before pitch adjustment.
        if (this.buffer && Math.abs(this.buffer.duration - .79) < .001) {
            window.slaps.push(this.playbackRate.value);
        }
        return play.apply(this, args);
    };
    const connect = AudioNode.prototype.connect;
    AudioNode.prototype.connect = function(node, ...rest) {
        if (node instanceof AudioDestinationNode) {
            const meter = this.context.createAnalyser();
            meter.fftSize = 4096;
            connect.call(this, meter);
            window.meters.push(meter);
        }
        return connect.call(this, node, ...rest);
    };
});
async function active() {
    await page.waitForTimeout(1100);
    const peaks = await page.evaluate(() => window.meters.map(meter => {
        const sample = new Float32Array(meter.fftSize);
        meter.getFloatTimeDomainData(sample);
        return meter.context.state === 'running' ? Math.max(...sample) : 0;
    }));
    console.log('Peaks', peaks);
    return peaks.filter(n => n > .0001).length;
}
async function waitFor(text, timeout = 30000) {
    for (let i = 0; i < timeout / 100; i++) {
        if (events.some(line => line.includes(text))) return;
        if (errors.length) break;
        await page.waitForTimeout(100);
    }
    throw new Error('Missing ' + text + ' ' + errors.join(' '));
}
try {
    await page.goto(url);
    await page.getByRole('button', {name: 'Play', exact: true}).click({timeout: 40000});
    await waitFor('SUNWAKE_READY');
    await page.locator('#jmeLoading').waitFor({state: 'hidden', timeout: 30000});
    const both = await active();
    await page.mouse.click(75, 35);
    const effects = await active();
    await page.mouse.click(177, 35);
    const muted = await active();
    await page.mouse.click(75, 35);
    const music = await active();
    await page.mouse.click(177, 35);
    console.log('Channels', {both, effects, muted, music});
    assert.deepEqual(await page.evaluate(() => window.slaps), []);
    const defaults = [false, true, false, true];
    const toggleGraphics = async expected => {
        for (let i = 0; i < 4; i++) {
            await page.mouse.click(75 + i * 120, 82);
            await waitFor('SUNWAKE_EFFECT ' + i + ' ' + expected[i], 4000);
            await page.waitForTimeout(120);
        }
    };
    await toggleGraphics(defaults.map(value => !value));
    for (const index of [1, 2, 3, 4, 5, 0]) {
        events.length = 0;
        await page.mouse.click(589 + index * 45, 35);
        await waitFor('SUNWAKE_PAINT ' + index);
        await page.waitForTimeout(120);
    }
    await page.mouse.click(698, 477);
    await waitFor('SUNWAKE_GO', 3000);
    await waitFor('SUNWAKE_FRUIT 3');
    await waitFor('SUNWAKE_GATE 1 clear=true');
    await page.waitForTimeout(400);
    await page.keyboard.press('Space');
    await waitFor('SUNWAKE_FLIP');
    await waitFor('SUNWAKE_TRICK_BOOST');
    assert(!events.some(line => line.includes('TRICK_MISS')));
    await waitFor('SUNWAKE_LANDING ', 8000);
    const impacts = await page.evaluate(() => window.slaps);
    assert.ok(impacts.length > 0 && impacts.every(pitch => pitch >= .83 && pitch <= 1.14));
    await page.keyboard.press('Escape');
    await waitFor('SUNWAKE_PAUSE true', 4000);
    await page.waitForTimeout(120);
    await page.mouse.click(315, 35);
    await waitFor('SUNWAKE_STATS true');
    await page.waitForTimeout(1100);
    await page.screenshot({path: 'build/sunwake-stats.png'});
    await page.mouse.click(315, 35);
    await waitFor('SUNWAKE_STATS false');
    await toggleGraphics(defaults);
    assert.deepEqual(await page.evaluate(() => window.slaps), impacts);
    events.length = 0;
    await page.mouse.click(698, 477);
    await waitFor('SUNWAKE_GO', 3000);
    await page.keyboard.press('p');
    await waitFor('SUNWAKE_PAUSE true', 4000);
    await page.keyboard.press('p');
    await waitFor('SUNWAKE_PAUSE false', 4000);
    await page.keyboard.press('r');
    await page.waitForTimeout(550);
    events.length = 0;

    // Launch from the same straight but accelerate away from the driver.
    await page.keyboard.press('Enter');
    await waitFor('SUNWAKE_GATE 1 clear=true');
    await page.waitForTimeout(400);
    await page.keyboard.press('Space');
    await page.keyboard.down('w');
    // The opening straight only gives three bananas. The penalty cannot overdraw the inventory.
    await waitFor('SUNWAKE_TRICK_MISS ');
    const miss = events.findIndex(line => line.includes('SUNWAKE_TRICK_MISS '));
    const collected = events.slice(0, miss).filter(line => line.startsWith('SUNWAKE_FRUIT ')).length;
    assert.equal(collected, 3);
    assert.equal(events[miss], 'SUNWAKE_TRICK_MISS lost=' + collected + ' bananas=0');
    assert(!events.some(line => line.includes('TRICK_BOOST')));
    // Test braking on an unobstructed stretch. A collision now stops the hull.
    await page.keyboard.up('w');
    await page.keyboard.press('r');
    await page.waitForTimeout(300);
    events.length = 0;
    await page.keyboard.down('w');
    await waitFor('SUNWAKE_GATE 1 clear=true');
    await page.keyboard.down('s');
    await waitFor('SUNWAKE_BRAKE true');
    await page.waitForTimeout(900);
    await page.keyboard.up('s');
    await waitFor('SUNWAKE_BRAKE false');
    const speeds = events.filter(line => line.includes('SUNWAKE_BRAKE'))
            .map(line => Number(line.split('speed=')[1]));
    assert(speeds[1] > 0 && speeds[1] < speeds[0], 'Brake has priority and takes time to stop');
    await page.keyboard.up('w');
    await waitFor('SUNWAKE_PILE speed=0', 8000);
    await waitFor('SUNWAKE_GATE 2', 5000);
    await page.keyboard.press('r');
    assert.deepEqual(errors, []);
    assert.deepEqual([both, effects, muted, music], [2, 1, 0, 1]);
} finally {
    await browser.close();
}
