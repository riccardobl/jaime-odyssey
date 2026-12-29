import assert from 'node:assert/strict';
import {chromium} from 'playwright-core';

const url = process.argv[2] || 'http://127.0.0.1:8080/';
const browser = await chromium.launch({channel: 'chrome', headless: true,
    args: ['--enable-webgl', '--no-proxy-server']});

async function check(rejectMsaa) {
    const page = await browser.newPage({viewport: {width: 1280, height: 720}});
    const errors = [];
    const events = [];
    page.on('pageerror', e => errors.push(e.message));
    page.on('console', message => {
        const text = message.text();
        if (text.startsWith('SUNWAKE_')) events.push(text);
        if (/Exception|SEVERE|GL_INVALID|INVALID_|Error compiling|incomplete framebuffer/i.test(text)) {
            errors.push(text);
        }
    });
    await page.addInitScript(reject => {
        const gl = WebGL2RenderingContext.prototype;
        const query = gl.getInternalformatParameter;
        const storage = gl.renderbufferStorageMultisample;
        const checkStatus = gl.checkFramebufferStatus;
        const blit = gl.blitFramebuffer;
        const stats = window.msaa = {queries: 0, rejected: 0, allocations: [], resolves: 0,
            covered: 0, uncovered: 0, coverage: false, leaks: 0};
        for (const op of ['enable', 'disable']) {
            const fn = gl[op];
            gl[op] = function(cap) {
                if (cap === this.SAMPLE_ALPHA_TO_COVERAGE) stats.coverage = op === 'enable';
                return fn.call(this, cap);
            };
        }
        const draw = gl.drawElementsInstanced;
        gl.drawElementsInstanced = function(...args) {
            if (stats.coverage) stats.covered++;
            else stats.uncovered++;
            return draw.apply(this, args);
        };
        gl.getInternalformatParameter = function(target, format, pname) {
            if (target === this.RENDERBUFFER && pname === this.SAMPLES) stats.queries++;
            return query.call(this, target, format, pname);
        };
        // Simulate a device that rejects the scene's attachment combination at allocation time.
        gl.checkFramebufferStatus = function(target) {
            const status = checkStatus.call(this, target);
            if (reject && status === this.FRAMEBUFFER_COMPLETE && this.getParameter(this.SAMPLES) > 1) {
                stats.rejected++;
                return this.FRAMEBUFFER_INCOMPLETE_MULTISAMPLE;
            }
            return status;
        };
        gl.renderbufferStorageMultisample = function(target, samples, format, w, h) {
            storage.call(this, target, samples, format, w, h);
            const actual = this.getRenderbufferParameter(target, this.RENDERBUFFER_SAMPLES);
            stats.allocations.push({format, samples, actual, w, h});
            stats.limit = this.getParameter(this.MAX_SAMPLES);
            stats.canvasAA = this.getContextAttributes().antialias;
        };
        gl.blitFramebuffer = function(...args) {
            if (stats.coverage) stats.leaks++;
            if (args[8] === (this.COLOR_BUFFER_BIT | this.DEPTH_BUFFER_BIT)) stats.resolves++;
            return blit.apply(this, args);
        };
    }, rejectMsaa);
    await page.goto(url);
    await page.getByRole('button', {name: 'Play', exact: true}).click({timeout: 40000});
    await page.locator('#jmeLoading').waitFor({state: 'hidden', timeout: 30000});
    await page.waitForTimeout(500);
    const read = () => page.evaluate(() => window.msaa);
    const initial = await read();
    console.log(JSON.stringify(initial));
    assert.deepEqual(errors, []);
    assert.equal(initial.queries, 0);
    assert.ok(events.includes('SUNWAKE_MSAA 1'));
    assert.equal(initial.rejected, 0);
    assert.equal(initial.allocations.length, 0);
    assert.equal(initial.resolves, 0);
    assert.equal(initial.covered, 0);
    assert.ok(initial.uncovered > 0);
    assert.equal(initial.leaks, 0);
    if (rejectMsaa) {
        for (let attempt = 1; attempt <= 2; attempt++) {
            events.length = 0;
            await page.mouse.click(1020, 84);
            await page.waitForTimeout(500);
            const retry = await read();
            assert.equal(retry.rejected, attempt);
            assert.ok(events.includes('SUNWAKE_MSAA 1'));
            assert.equal(retry.queries, 0);
            assert.equal(retry.resolves, 0);
            assert.equal(retry.covered, 0);
            assert.ok(retry.uncovered > initial.uncovered);
        }
        assert.deepEqual(errors, []);
        await page.close();
        return;
    }
    const checkStorage = (state, preset, w, h, start = 0) => {
        assert.equal(state.canvasAA, false);
        const expected = Math.min(preset, state.limit);
        const buffers = state.allocations.slice(start).filter(a => a.w === w && a.h === h);
        assert.equal(new Set(buffers.map(a => a.format)).size, 2);
        for (const buffer of buffers) {
            assert.equal(buffer.samples, expected);
            assert.ok(buffer.actual >= expected && buffer.actual <= state.limit);
        }
        console.log('Preset', preset, 'actual samples', buffers[0].actual);
    };
    const cycle = async n => {
        const start = (await read()).allocations.length;
        const change = page.waitForEvent('console', {
            predicate: m => m.text() === 'SUNWAKE_MSAA ' + n, timeout: 5000
        });
        await page.mouse.click(1020, 84);
        await change;
        await page.waitForTimeout(250);
        const before = await read();
        await page.waitForTimeout(250);
        const after = await read();
        assert.equal(after.resolves > before.resolves, n > 1);
        assert.equal(after.covered > before.covered, n > 1);
        assert.ok(after.uncovered > before.uncovered);
        assert.equal(after.leaks, 0);
        assert.equal(after.coverage, false);
        assert.equal(after.queries, 0);
        if (n > 1) checkStorage(after, n, 1280, 720, start);
        assert.deepEqual(errors, []);
    };
    for (const n of [2, 4, 8, 1]) await cycle(n);
    await page.keyboard.press('Enter');
    await page.waitForTimeout(500);
    await page.keyboard.press('Escape');
    await page.waitForTimeout(300);
    assert.ok(events.includes('SUNWAKE_PAUSE true'));
    for (const n of [2, 4, 8]) await cycle(n);
    await page.setViewportSize({width: 960, height: 600});
    await page.waitForTimeout(500);
    checkStorage(await read(), 8, 960, 600);
    await page.keyboard.press('Escape');
    await page.waitForTimeout(500);
    assert.ok(events.includes('SUNWAKE_PAUSE false'));
    assert.equal(events.filter(line => line.startsWith('SUNWAKE_READY')).length, 1);
    assert.deepEqual(errors, []);
    console.log('Verified dock, pause, resize and resume');
    await page.close();
}

try {
    await check(false);
    await check(true);
} finally {
    await browser.close();
}
