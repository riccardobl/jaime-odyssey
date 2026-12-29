import assert from 'node:assert/strict';
import {chromium} from 'playwright-core';
import {NodeIO} from '@gltf-transform/core';
import {fileURLToPath} from 'node:url';

const url = process.argv[2] || 'http://127.0.0.1:8080/';
// Compare indexed draws after Play with the complete meshes in the tested build.
// Reading the counts from the GLB keeps the check independent of tessellation.
const models = new URL('../game-assets/src/main/assets/Models/Sunwake/', import.meta.url);
const kit = await new NodeIO().read(fileURLToPath(new URL('Modules.glb', models)));
const expected = kit.getRoot().listMeshes().filter(mesh => /^(Rival|Fruit)/.test(mesh.getName()));

const browser = await chromium.launch({channel: 'chrome', headless: true,
    args: ['--enable-webgl', '--no-proxy-server']});

try {
    const page = await browser.newPage({viewport: {width: 1080, height: 640}});
    const errors = [];
    let preloaded = false, built = false;
    const crews = new Set();
    const gates = [];
    const laps = [];
    const locked = new Set(), cycles = new Map();
    let stops = 0, splits = 0;
    page.on('pageerror', e => errors.push(e.message));
    page.on('console', message => {
        const text = message.text();
        if (/SEVERE|GL_INVALID|INVALID_OPERATION|Exception|Failed to compile|SUNWAKE_FINISH/.test(text)) {
            errors.push(text);
        }
        const raid = text.match(/^SUNWAKE_RAID .* rider=(Rival\w+)$/);
        if (raid) crews.add(raid[1]);
        const gate = text.match(/^SUNWAKE_GATE (\d+)/);
        if (gate) gates.push(Number(gate[1]));
        const lap = text.match(/^SUNWAKE_LAP metres=(\d+)/);
        if (lap) {
            laps.push(Number(lap[1]));
            if (locked.size) errors.push('Still attached at the jungle: ' + [...locked]);
        }
        const module = text.match(/^SUNWAKE_(LOCK|RELEASE) (.+)$/);
        if (module) {
            const [, action, name] = module;
            if (action === 'LOCK') {
                if (locked.has(name)) errors.push('Duplicate attachment ' + name);
                locked.add(name);
            } else {
                if (!locked.delete(name)) errors.push('Unexpected release ' + name);
                cycles.set(name, (cycles.get(name) || 0) + 1);
            }
        }
        if (text === 'SUNWAKE_SECTIONS 320') built = true;
        if (text.startsWith('SUNWAKE_PRELOADED scenery=')) preloaded = true;
        if (text === 'SUNWAKE_PILE speed=0') stops++;
        if (text === 'SUNWAKE_SPLIT pieces=12') splits++;
    });
    // Accelerate the clock only after startup. The engine still integrates fixed physics steps.
    await page.addInitScript(() => {
        const now = performance.now.bind(performance);
        window.accelerate = () => {
            window.started = true;
            const start = now();
            performance.now = () => start + (now() - start) * 5;
        };
        window.instances = 0;
        window.uploads = {meshes: 0, textures: 0, programs: 0};
        const gl = WebGL2RenderingContext.prototype;
        // Lemur creates tiny quads as labels change. Watch static scenery and
        // model uploads, not UI quads or streaming instance/particle buffers.
        const upload = gl.bufferData, image = gl.texImage2D, program = gl.createProgram;
        gl.bufferData = function(target, data, usage, ...args) {
            if (window.started && usage === this.STATIC_DRAW && (data.byteLength ?? data) > 64) {
                window.uploads.meshes++;
            }
            return upload.call(this, target, data, usage, ...args);
        };
        gl.texImage2D = function(...args) {
            if (window.started) window.uploads.textures++;
            return image.apply(this, args);
        };
        gl.createProgram = function() {
            if (window.started) window.uploads.programs++;
            return program.call(this);
        };
        window.drawCounts = new Set();
        const indexed = gl.drawElements;
        gl.drawElements = function(mode, count, type, offset) {
            if (window.started && mode === this.TRIANGLES) window.drawCounts.add(count);
            return indexed.call(this, mode, count, type, offset);
        };
        const draw = gl.drawElementsInstanced;
        gl.drawElementsInstanced = function(...args) {
            window.instances++;
            return draw.apply(this, args);
        };
    });
    const waitFor = (prefix, timeout = 10000) => page.waitForEvent('console', {
        predicate: message => message.text().startsWith(prefix), timeout
    });
    await page.goto(url);
    await page.getByRole('button', {name: 'Play', exact: true}).click({timeout: 40000});
    await page.locator('#jmeLoading').waitFor({state: 'hidden', timeout: 30000});
    await page.evaluate(() => window.accelerate());
    // An unattended boat must recover from both types of collision and keep going.
    await Promise.all([waitFor('SUNWAKE_GATE 162 ', 240000), page.keyboard.press('Enter')]);
    await Promise.all([waitFor('SUNWAKE_PAUSE true'), page.keyboard.press('Escape')]);
    await Promise.all([waitFor('SUNWAKE_GATE 163 '), page.keyboard.press('Enter')]);
    const instances = await page.evaluate(() => window.instances);
    const uploads = await page.evaluate(() => window.uploads);
    const draws = new Set(await page.evaluate(() => [...window.drawCounts]));
    console.log({gates: gates.length, laps, stops, splits, instances, uploads, errors, cycles, crews});
    assert.equal(crews.size, 10);
    for (const mesh of expected) {
        const name = mesh.getName();
        if (name.startsWith('Rival') && name !== 'RivalBeacon') assert.ok(crews.has(name), name);
        const count = mesh.listPrimitives()[0].getIndices().getCount();
        assert.ok(draws.has(count), 'Missing race draw for ' + name);
    }
    assert.equal(cycles.size, 18);
    for (const [part, count] of cycles) assert.equal(count, 2, part);
    assert.ok(built);
    assert.deepEqual(uploads, {meshes: 0, textures: 0, programs: 0});
    assert.deepEqual(errors, []);
    assert.deepEqual(gates, Array.from({length: gates.length}, (_, i) => i + 1));
    assert.deepEqual(laps, [4880, 9760]);
    assert.ok(preloaded && stops > 0 && splits > 0 && instances > 0);
} finally {
    await browser.close();
}
