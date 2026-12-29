import {chromium} from 'playwright-core';
import assert from 'node:assert/strict';
const url = process.argv[2] || 'http://127.0.0.1:8080/';
const browser = await chromium.launch({channel: 'chrome', headless: true, args: ['--enable-webgl', '--no-proxy-server']});
try {
    const page = await browser.newPage({viewport: {width: 1280, height: 720}});
    const errors = [];
    let samples;
    page.on('pageerror', e => errors.push(e.message));
    page.on('console', m => {
        if (m.text().startsWith('SUNWAKE_MSAA ')) samples = Number(m.text().split(' ')[1]);
        if (/Exception|SEVERE|GL_INVALID|Error compiling/.test(m.text())) errors.push(m.text());
    });
    console.log(await page.evaluate(() => {
        const gl = document.createElement('canvas').getContext('webgl2');
        return gl.getParameter(gl.getExtension('WEBGL_debug_renderer_info').UNMASKED_RENDERER_WEBGL);
    }));
    await page.addInitScript(() => {
        const gl = WebGL2RenderingContext.prototype;
        const schedule = window.requestAnimationFrame.bind(window);
        let draws = 0, triangles = 0, last = 0;
        const records = [];
        const counter = {};
        window.readCounts = () => ({records, counter});
        for (const name of ['drawElements', 'drawArrays', 'drawElementsInstanced', 'drawArraysInstanced']) {
            const draw = gl[name];
            gl[name] = function(...args) {
                draws++;
                if (args[0] === this.TRIANGLES) {
                    const count = args[name.startsWith('drawArrays') ? 2 : 1] / 3;
                    triangles += count * (name.endsWith('Instanced') ? args.at(-1) : 1);
                    if (window.collect && window.histogram) counter[count] = 1 + (counter[count] || 0);
                }
                return draw.apply(this, args);
            };
        }
        window.requestAnimationFrame = callback => schedule(time => {
            const start = performance.now();
            draws = triangles = 0;
            callback(time);
            const duration = performance.now() - start;
            if (window.collect && draws) {
                if (last) records.push({dt: time - last, duration, draws, triangles});
                last = time;
            }
        });
    });
    await page.goto(url);
    await page.getByRole('button', {name:'Play',exact:true}).click({timeout:40000});
    await page.locator('#jmeLoading').waitFor({state:'hidden',timeout:30000});
    await page.waitForTimeout(600);
    if (process.argv.includes('--off') || process.argv.includes('--on')) {
        const enable = process.argv.includes('--on');
        // Shadows and rays start off. SSAO and the environment probe start on.
        for (const i of enable ? [0, 2] : [1, 3]) {
            const event = page.waitForEvent('console', {
                predicate: m => m.text() === 'SUNWAKE_EFFECT ' + i + ' ' + enable, timeout: 5000
            });
            await page.mouse.click(78 + 140 * i, 84);
            await event;
            await page.waitForTimeout(120);
        }
    }
    assert.ok([1, 2, 4, 8].includes(samples));
    const requested = process.argv.find(arg => arg.startsWith('--msaa='));
    const target = requested ? Number(requested.split('=')[1]) : process.argv.includes('--off') ? 1 : samples;
    for (let i = 0; i < 3 && samples !== target; i++) {
        const change = page.waitForEvent('console', {
            predicate: m => m.text().startsWith('SUNWAKE_MSAA '), timeout: 5000
        });
        await page.mouse.click(1020, 84);
        await change;
        await page.waitForTimeout(120);
    }
    assert.equal(samples, target, 'Unsupported MSAA setting');
    console.log('Requested MSAA preset:', samples);
    await page.keyboard.press('Enter');
    await page.waitForTimeout(1700);

    await page.evaluate(h => {window.collect = true; window.histogram = h;}, process.argv.includes('--hist'));
    await page.waitForTimeout(10000);
    const {records, counter} = await page.evaluate(() => window.readCounts());
    assert(records.length > 10);
    console.log('frames:',records.length);
    for (const key of ['dt','duration','draws','triangles']) {
        const data = records.map(r => r[key]).sort((a,b) => a-b);
        const q = f => data[Math.floor(f*(data.length-1))];
        console.log(key, {avg: data.reduce((a,b)=>a+b)/data.length, p50:q(.5), p95:q(.95), p99:q(.99), max:q(1)});
    }
    console.log('over 25 ms', records.filter(f => f.dt > 25).length);
    if (process.argv.includes('--hist')) console.table(Object.entries(counter).map(([k,v])=>({tris:+k,times:v/records.length, cost:Math.round(k*v/records.length)})).sort((a,b)=>b.cost-a.cost).slice(0,18));

    assert.deepEqual(errors,[]);
} finally { await browser.close(); }
