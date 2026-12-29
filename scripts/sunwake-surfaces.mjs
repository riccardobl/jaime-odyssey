// Bake matching albedo, tangent normals and occlusion/roughness/metallic maps in model UV space.
import {PNG} from 'pngjs';

const {sin, cos, abs, floor, PI} = Math;
const TAU = 2 * PI;
const clamp = x => Math.max(0, Math.min(1, x));
const mix = (a, b, t) => a + (b - a) * t;
const fade = t => t * t * (3 - 2 * t);
const byte = value => Math.round(clamp(value / 255) * 255);

function hash(x, y, z) {
    let n = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(z, 1274126177);
    n = Math.imul(n ^ (n >>> 13), 1274126177);
    return ((n ^ (n >>> 16)) >>> 0) / 4294967296;
}

function noise(x, y, z) {
    const i = floor(x), j = floor(y), k = floor(z);
    const fx = fade(x - i), fy = fade(y - j), fz = fade(z - k);
    const plane = h => mix(mix(hash(i, j, h), hash(i + 1, j, h), fx),
        mix(hash(i, j + 1, h), hash(i + 1, j + 1, h), fx), fy);
    return mix(plane(k), plane(k + 1), fz);
}

// Sample the same surface as the rock geometry, including the hidden side of the UV seam.
export function stone(u, v) {
    const round = x => Math.sign(x) * abs(x) ** .68;
    const a = TAU * u, e = (v - .5) * 3.139;
    const x = round(cos(a) * cos(e)), z = round(sin(a) * cos(e)), h = round(sin(e));
    const layers = 11 * h + 3 * z - 2 * x + .32 * sin(7 * x + 3 * z);
    const fissure = Math.exp(-24 * abs(sin(layers * .46 + .15 * cos(5 * h))));
    return {x, h, z, layers, fissure};
}

function granite(u, v) {
    const {x, h, z, layers, fissure} = stone(u, v);
    const grain = scale => noise(x * scale, h * scale * .74, z * scale * 1.24);
    const large = grain(3) * .54 + grain(7) * .27 + grain(16) * .19;
    const grit = grain(57) * .52 + grain(115) * .33 + grain(246) * .15;
    const feldspar = abs(sin(1.7 * layers + large * 17 + grit * .47));
    const vein = clamp(1 - feldspar * 6);
    const pits = clamp((.34 - grit) * 6);
    const flecks = clamp((grit - .67) * 8);
    const lichen = clamp((h * .33 + grain(6) * .55 + grain(33) * .31 + grit * .34 - .73) * 7);
    const shade = 55 + 119 * large + 83 * (grit - .5) + vein * 47 + 57 * flecks - fissure * 59 - pits * 39;
    const wet = clamp(.64 - h * 2 + large * .39);
    const r = mix(shade * 1.09, 71 + grit * 44, lichen);
    const g = mix(shade, 91 + grit * 62, lichen);
    const b = mix(shade * .93, 37 + grit * 56, lichen);
    const relief = large * .78 + grit * .36 - fissure * .32 - .19 * pits + .041 * vein;
    return [r, g, b, relief, 247 - 98 * fissure - 54 * pits, 226 - 71 * wet + 20 * (grit - .5), 0];
}

function bark(u, v) {
    const x = cos(TAU * v), y = sin(TAU * v);
    const grain = noise(26 * x, 26 * y, u * 32);
    const fibers = noise(57 * x, 57 * y, u * 11);
    const warp = noise(4 * x, 4 * y, u * 3);
    const groove = abs(sin(v * TAU * 13 + warp * 7 + fibers * .88));
    const ridge = groove ** .39;
    const shade = 66 + 91 * ridge + 44 * grain + fibers * 44;
    return [shade, shade * .91, shade * .81, .47 * ridge + grain * .22 + fibers * .33, 161 + 87 * ridge, 221 - 32 * warp, 0];
}

function leaf(u, v) {
    const center = abs(v - .5);
    const rib = Math.exp(-88 * center);
    const veins = Math.exp(-11 * abs(sin((u - .28 * center) * PI * 19)));
    const fleck = noise(u * 98, v * 33, 0);
    const tone = 177 + 44 * rib + 28 * veins + 33 * fleck;
    return [tone, tone + 6, tone * .88, .22 * rib + .08 * veins + .025 * fleck, 244, 154 + 24 * fleck, 0];
}

function peel(u, v) {
    const ridge = sin(TAU * v * 5 + u);
    const spot = clamp((noise(74 * u, 35 * cos(v * TAU), 35 * sin(v * TAU)) - .84) * 16);
    const ends = clamp((abs(u - .5) - .42) * 12);
    return [254 - 98 * spot - ends * 59, 240 + 12 * ridge - 122 * spot, 190, .25 * ridge + .047 * spot, 249, 137 + 19 * ridge, 0];
}

function scales(u, v) {
    const row = floor(v * 18);
    const scale = abs(sin(PI * (u * 28 + row * .5))) * sin(PI * (v * 18 - row));
    return [183 + scale * 58, 206 + 44 * scale, 231 + 23 * scale, scale * .19, 215 + 40 * scale, 91 + 36 * scale, 0];
}

const samplers = {Boulder: granite, Roots: bark, Fern: leaf, Bananas: peel, Ray: scales, Shoal: scales};
export const patterned = name => Object.hasOwn(samplers, name);

export function pixels(sampler, size) {
    const images = ['Color', 'Normal', 'ORM'].map(() => new PNG({width: size, height: size}));
    const heights = new Float32Array(size * size);
    for (let j = 0; j < size; j++) {
        for (let i = 0; i < size; i++) {
            const index = j * size + i;
            const [r, g, b, h, ao, roughness, metal] = sampler((i + .5) / size, (j + .5) / size);
            heights[index] = h;
            images[0].data.set([byte(r), byte(g), byte(b), 255], index * 4);
            images[2].data.set([byte(ao), byte(roughness), metal, 255], index * 4);
        }
    }
    const height = (x, y) => heights[(y + size) % size * size + (x + size) % size];
    for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
            const dx = (height(x - 1, y) - height(x + 1, y)) * 1.65;
            const dy = (height(x, y - 1) - height(x, y + 1)) * 1.65;
            const f = 127 / Math.hypot(dx, dy, 1);
            images[1].data.set([byte(128 + dx * f), byte(128 + dy * f), byte(128 + f), 255], (x + y * size) * 4);
        }
    }
    return images;
}

export function bake(doc, name, size) {
    const images = pixels(samplers[name], size);
    return images.map(image => doc.createTexture().setImage(PNG.sync.write(image, {colorType: 2})).setMimeType('image/png'));
}
