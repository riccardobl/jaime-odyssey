// Bake seamless, shared PBR tiles. No texture generation runs in the browser.
import {writeFile} from 'node:fs/promises';
import jpeg from 'jpeg-js';
import {pixels} from './sunwake-surfaces.mjs';

const folder = new URL('../game-assets/src/main/assets/Textures/Sunwake/', import.meta.url);
const {cos, sin, floor, PI} = Math;

const tau = PI * 2;
const mix = (a, b, t) => a + (b - a) * t;
const fade = x => x * x * (3 - 2 * x);
const fract = x => x - floor(x);

function hash(i, j) {
    let k = Math.imul(i + 31, 1664525) ^ Math.imul(j + 13, 374761393);
    k = Math.imul(k ^ (k >>> 16), 1274126177);
    return ((k ^ (k >>> 15)) >>> 0) / 4294967296;
}

function noise(u, v, cols, rows = cols) {
    const x = fract(u) * cols, y = fract(v) * rows;
    const i = floor(x), j = floor(y);
    const next = (i + 1) % cols, above = (j + 1) % rows;
    const t = fade(x - i);
    return mix(mix(hash(i, j), hash(next, j), t),
        mix(hash(i, above), hash(next, above), t), fade(y - j));
}

function plaster(u, v) {
    const lime = .6 * noise(u, v, 6) + .27 * noise(u, v, 17) + .13 * noise(u, v, 42);
    const grain = noise(u, v, 241);
    const small = noise(u, v, 512);
    const pit = Math.max(0, .32 - grain) * 2;
    const g = 194 + 29 * lime + 14 * small + 14 * grain - 31 * pit;
    return [g, g, g - 2, lime + .15 * grain + .07 * small - .24 * pit, 249 - 76 * pit, 184 + 32 * grain, 0];
}

function metal(u, v) {
    const polish = noise(u, v, 7, 498) + .36 * noise(u, v, 25, 117);
    const g = 211 + 17 * polish;
    return [g, g, g + 1, .076 * polish, 251, 80 + 27 * polish, 235];
}

function gravel(u, v) {
    // A jittered distribution of stones interleaved with coarse, damp sand.
    const n = 49;
    const x = n * u, y = n * v;
    let distance = 2, mineral = 0;
    for (let j = floor(y) - 1; j <= floor(y) + 1; ++j) {
        for (let i = floor(x) - 1; i <= floor(x) + 1; ++i) {
            const a = (i + n) % n, b = (j + n) % n;
            const r = hash(a + 29, b);
            const dx = x - i - (.18 + .64 * hash(a, b));
            const dy = y - j - (.18 + .64 * hash(b + 5, a));
            const d = (dx * dx + dy * dy * (1.14 + r)) / (.025 + .17 * r);
            if (d < distance) {
                distance = d;
                mineral = hash(a, b + 71);
            }
        }
    }
    const bank = noise(u, v, 5) * .63 + noise(u, v, 16) * .37;
    const grain = noise(u, v, 339) * .65 + noise(u, v, 114) * .35;
    const stone = Math.max(0, 1 - distance) ** .68;
    const g = 143 + 65 * bank + 49 * grain + stone * (81 * mineral - 36);
    return [g, g, g * .97, .43 * stone + .23 * grain + .79 * bank, 202 + 47 * stone, 216 - stone * 44, 0];
}

function ripples(u, v) {
    // Integer wave vectors tile exactly. The finest ripples affect normals only.
    const warp = noise(u, v, 5) - .5;
    const x = tau * (u + .016 * warp), y = tau * (v + .021 * noise(u, v, 7));
    let height = 0;
    for (let i = 1; i <= 56; i++) {
        const angle = 1.18 + .57 * sin(i * 5.79) + .4 * cos(i * 3.73);
        const freq = 7 + 108 * (i / 56) ** 2;
        const k = Math.round(freq * cos(angle)), l = Math.round(freq * sin(angle));
        height += cos(k * x + l * y + i * 1.76) / (freq ** 1.31);
    }
    const wind = noise(u, v, 8, 15);
    const r = 147 + wind * 46 + Math.min(42, Math.abs(height) * 116);
    return [255, 255, 255, height * (3.4 + wind * 2.6), 250, r, 221];
}

// Water-worn limestone laid in staggered courses. The joints appear in all three maps.
function limestone(u, v) {
    const row = floor(v * 8);
    const n = noise(u, v, 85);
    const x = fract(u * 5 + row * .5), y = fract(v * 8);
    const bevel = Math.min(x, 1 - x, .58 * y, .58 * (1 - y)) + .014 * (n - .5);
    const edge = fade(Math.min(1, Math.max(0, (bevel - .003) * 29)));
    const block = hash(floor(u * 5 + row * .5) % 5, row);
    const grain = .43 * noise(u, v, 211) + .36 * n + .21 * noise(u, v, 9);
    const stain = noise(u, v, 19, 3) * .55 + noise(u, v, 34, 7) * .45;
    const g = 64 + 88 * edge + 39 * block + grain * 58 + 28 * stain;
    return [g, g * (.94 + .06 * block), g * (.83 + .13 * stain),
        .39 * edge + grain * .26 + .11 * block, 130 + edge * 119, 170 + 53 * grain, 0];
}

// Curved rows of overlapping fired-clay tiles.
function terracotta(u, v) {
    const i = floor(12 * u), j = floor(6 * v);
    const cap = .5 + .5 * cos(tau * u * 12);
    const overlap = fract(v * 6);
    const grain = noise(u, v, 145);
    const ledge = Math.min(1, overlap * 14);
    const tint = hash(i, j);
    const g = (134 + 34 * cap + 61 * tint + grain * 25) * (.49 + .51 * ledge);
    return [g, g * (.67 + .14 * tint), g * .52, .78 * cap + .37 * ledge - .3 * overlap + .097 * grain,
        107 + 112 * ledge + 29 * cap, 186 + 30 * grain, 0];
}

// One framed window per opening. The panes reflect the probe and the painted frame stays matte.
function paneMask(u, v) {
    const border = Math.min(u, 1 - u, 1.8 * v, 1.8 * (1 - v));
    const x = fract(u * 4), y = fract(v * 6);
    const rail = Math.min(x, 1 - x, y, 1 - y);
    const edge = Math.min((border - .041) * 4, rail - .036);
    return fade(Math.min(1, Math.max(0, edge * 21)));
}

function casement(u, v) {
    const border = Math.min(u, 1 - u, 1.8 * v, 1.8 * (1 - v));
    const pane = paneMask(u, v);
    const wear = noise(u, v, 90, 12);
    const frame = (border < .036 ? 106 : 175) + 32 * wear;
    const curtain = Math.max(0, .23 - Math.min(u, 1 - u) - .08 * sin(PI * v));
    const reflection = 27 + 42 * v + 24 * hash(floor(u * 4), floor(v * 6)) + 11 * wear;
    const g = reflection + curtain * (305 + 67 * sin(143 * u));
    return [mix(frame, g * .69, pane), mix(frame * .89, g, pane), mix(frame * .73, g * 1.15, pane),
        .55 * (1 - pane) + .04 * wear, 241 - 68 * (1 - pane), 188 - 126 * pane, 78 * pane];
}

const shared = {Water: ripples, Gravel: gravel, Metal: metal, Plaster: plaster,
    Limestone: limestone, Coppi: terracotta, Casement: casement};
for (const [name, sample] of Object.entries(shared)) {
    const size = name === 'Coppi' || name === 'Casement' ? 256 : 512;
    const images = pixels(sample, size);
    for (const [index, suffix] of ['', 'Normal', 'ORM'].entries()) {
        if (name === 'Water' && index === 0) continue;
        const quality = index === 1 ? 94 : 90;
        const tile = jpeg.encode(images[index], quality);
        await writeFile(new URL(name + suffix + '.jpg', folder), tile.data);
    }
}

// The frames must stay dark when the room behind them is lit.
const [glow] = pixels((u, v) => {
    const blinds = .89 + .11 * cos(PI * v * 48);
    const curtain = fade(Math.min(1, Math.min(u, 1 - u) * 4.7));
    const light = 253 * paneMask(u, v) * (.66 + .34 * curtain) * blinds * (1 - .25 * v);
    return [light, light, light, 0, 0, 0, 0];
}, 256);
await writeFile(new URL('CasementGlow.jpg', folder), jpeg.encode(glow, 94).data);
