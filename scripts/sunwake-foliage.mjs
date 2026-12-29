// Bake leaf sprays in three padded regions. Coordinates run from the stem
// (bottom) to the tip (top), as sampled by Jungle after TextureKey's Y flip.
import {PNG} from 'pngjs';
import {writeFile} from 'node:fs/promises';
import jpeg from 'jpeg-js';
import {pixels} from './sunwake-surfaces.mjs';

const size = 512;
const folder = new URL('../game-assets/src/main/assets/Textures/Sunwake/', import.meta.url);
const {abs, sin, cos, PI, floor, hypot} = Math;
const clamp = x => Math.min(1, Math.max(0, x));
const alpha = new Float32Array(size * size);
const tint = new Float32Array(size * size);
const relief = new Float32Array(size * size);
let seed = 1167;
const random = () => (seed = Math.imul(1664525, seed) + 1013904223 >>> 0) / 4294967296;

// Rasterise curved, tapered blades with soft coverage at the contour. A
// shallow central crease and lateral veins also feed the tangent normal map.
function blade(x, y, dx, dy, width, bend, gain, rib = false) {
    const length = hypot(dx, dy), r = width + abs(bend) + 2;
    const left = Math.max(0, floor(x + Math.min(dx, 0) - r));
    const right = Math.min(size, x + Math.max(dx, 0) + r);
    const bottom = Math.max(0, floor(y + Math.min(dy, 0) - r));
    const top = Math.min(size, y + Math.max(dy, 0) + r);
    for (let j = bottom; j < top; j++) {
        for (let i = left; i < right; i++) {
            const t = ((i - x) * dx + (j - y) * dy) / (length * length);
            if (t <= 0 || t >= 1) continue;
            const cross = ((i - x) * dy - (j - y) * dx) / length - bend * sin(t * PI);
            const w = width * (rib ? 1 - .78 * t : sin(PI * t) ** .68 * (1.14 - .33 * t));
            const a = clamp(w - abs(cross) + .58);
            if (!a) continue;
            const p = i + (size - 1 - j) * size;
            if (a < alpha[p]) continue;
            const fold = abs(cross) / (w + .1);
            const vein = .5 + .5 * cos((t - fold * .092) * PI * 19);
            const center = Math.exp(-cross * cross * 1.86);
            alpha[p] = a;
            tint[p] = gain * (.78 + .25 * t + .12 * center + .06 * vein + .036 * random());
            relief[p] = .21 * (1 - fold) + .088 * center + .026 * vein;
        }
    }
}

// Palm. The two sides of the arch carry staggered, trailing pinnae.
blade(128, 9, 0, 489, 5, 0, 1.16, true);
for (const s of [-1, 1]) {
    for (let i = 0; i < 29; i++) {
        const t = (i + random() * .38) / 29;
        const span = (27 + 78 * sin(.31 + 2.71 * t) ** .72) * (.89 + .18 * random());
        blade(128, 32 + 419 * t, s * span, 42 + (1 - t) * (31 + random() * 27),
            6 + random() * 4, s * (8 + 4 * random()), .91 + .23 * random());
    }
}

// Rain tree. A terminal leaflet and four asymmetric pairs per twig.
blade(384, 6, 0, 198, 4, 0, 1.17, true);
for (const s of [-1, 1]) {
    for (let i = 0; i < 4; i++) {
        const y = 31 + i * 41 + 12 * random();
        blade(384, y, s * (109 - i * 10), 30 + 40 * random(), 19 + 10 * random(),
            s * 10, .97 + random() * .18);
    }
}
blade(384, 161, 9, 88, 24, 4, 1.18);

// Fir. Needles follow a woody axis on each side branch.
blade(384, 264, 0, 236, 5, 0, 1, true);
for (const s of [-1, 1]) {
    for (let i = 0; i < 7; i++) {
        const y = 279 + 27 * i;
        const span = s * (90 - 8 * i + random() * 11);
        const rise = 55 - 3 * i;
        blade(384, y, span, rise, 6, 0, 1.06, true);
        for (let j = 0; j < 17; j++) {
            const t = j / 17;
            const x = 384 + span * t, h = y + rise * t;
            const length = 19 + random() * 15 - 9 * t;
            blade(x, h, s * length, -7 + random() * 13, 3.9, s * 2, .84 + random() * .28);
            blade(x, h, s * length * .35, length, 4.6, -s * 2, .97 + random() * .23);
        }
    }
}
blade(384, 434, 2, 69, 12, 0, 1.21);

function spray(u, v) {
    const p = floor(v * size) * size + floor(u * size);
    const tone = 186 * (tint[p] || .96);
    return [tone * .97, tone * 1.05, tone * .88, relief[p] * alpha[p],
        238 + 14 * alpha[p], 200 - 19 * relief[p], 0];
}

const [base, normal, orm] = pixels(spray, size);
for (let i = 0; i < alpha.length; i++) {
    // Preserve RGB through canvas premultiplication even in transparent texels.
    // These samples lie below both thresholds in FoliageMaterial.
    base.data[i * 4 + 3] = 4 + Math.round(251 * alpha[i]);
}
await writeFile(new URL('Sprays.png', folder), PNG.sync.write(base));
await writeFile(new URL('SpraysNormal.jpg', folder), jpeg.encode(normal, 94).data);
await writeFile(new URL('SpraysORM.jpg', folder), jpeg.encode(orm, 91).data);

// A full tile for the continuous banana leaves. Their silhouette is geometry.
// Leave much of the hue to vertex tint and keep the midrib out of the highlights.
function lamina(u, v) {
    const d = abs(2 * u - 1);
    const rib = Math.exp(-d * d * 3100);
    const arc = v - d * (.214 - .048 * d) + .008 * sin(v * 24 + d * 6);
    const vein = .5 + .5 * cos(arc * PI * 43);
    const secondary = vein ** 7;
    const fold = .5 + .5 * cos(arc * 864 + .4 * sin(u * 73));
    const cells = .5 + .25 * sin(v * 55 + 9 * cos(u * 12)) + .25 * cos(17 * u + 11 * sin(v * 16));
    const pigment = 146 + 21 * cells + 15 * secondary + 35 * rib + 6 * fold + 7 * random();
    return [pigment * (.75 + .23 * rib), pigment * 1.08, pigment * .653,
        .21 * rib + .11 * secondary + .036 * vein + .016 * fold + .012 * random(),
        237 + 13 * cells, 180 + 17 * cells - 20 * rib, 0];
}

for (const [i, layer] of pixels(lamina, size).entries()) {
    const file = 'Leaf' + ['', 'Normal', 'ORM'][i] + '.jpg';
    await writeFile(new URL(file, folder), jpeg.encode(layer, i === 1 ? 94 : 92).data);
}
