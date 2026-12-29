// Offline modeller. Coordinates are metres, Y up, bow along -Z.
import {bake, patterned, stone} from './sunwake-surfaces.mjs';
import * as T from 'three';
import {buildKit} from './sunwake-modules.mjs';
import {sculptFruit} from './sunwake-fruit.mjs';
import {buildRivals} from './sunwake-rivals.mjs';
import {RoundedBoxGeometry} from 'three/addons/geometries/RoundedBoxGeometry.js';
import {Document, NodeIO} from '@gltf-transform/core';
import {PNG} from 'pngjs';
import {fileURLToPath} from 'node:url';

const {sin, cos, abs, PI} = Math;
const V = (x, y, z) => new T.Vector3(x, y, z);
const paint = 0xff6e1d, ivory = 0xfff0cc, chrome = 0xe7f4ff, ink = 0x0d1824;
const teak = 0xb86c3b, brass = 0xf1b558, green = 0x193940, scarlet = 0xe53627;
const sides = [-1, 1];
const ENAMEL = 0, STEEL = 1, WOOD = 2, HIDE = 3, RUBBER = 4, CANVAS = 5, GLASS = 6, TRIM = 7;

// Each horizontal band stores a different finish. Vertex colour supplies the tint.
function surfaces(doc, size) {
    const maps = ['Albedo', 'Normal', 'ORM'].map(() => new PNG({width: size, height: size}));
    let seed = 329;
    const random = () => (seed = Math.imul(1664525, seed) + 1013904223 >>> 0) / 4294967296;
    for (let y = 0; y < size; ++y) {
        const finish = Math.floor(y * 8 / size);
        const roughness = [54, 46, 79, 139, 165, 181, 29, 82][finish];
        const metal = [35, 241, 0, 0, 0, 0, 78, 20][finish];
        for (let x = 0; x < size; ++x) {
            let a = 0, b = 0, grain = 1;
            const n = random() - .5;
            if (finish === WOOD) {
                a = sin(y * 1.9 + sin(x * .019 + y * .21) * 2 + sin(x * .08) * .21);
                b = n * .5;
                grain = 26 + a * 16 + n * 16;
            } else if (finish === CANVAS) {
                a = sin(x * 1.5);
                b = sin(y * 1.5);
                grain = 7 + 4 * (a + b);
            } else if (finish === HIDE || finish === RUBBER) {
                a = n * 2;
                b = random() * 2 - 1;
                grain = 10 + a * 9;
            } else {
                a = .12 * sin(y * 2.4);
                b = n * .18;
            }
            const i = (x + size * y) * 4;
            const g = 255 - Math.max(0, grain);
            maps[0].data.set([g, g, g, 255], i);
            maps[1].data.set([128 + b * 14, 128 + a * 14, 254, 255], i);
            maps[2].data.set([252, roughness + a * 9, metal, 255], i);
        }
    }
    return maps.map(map => doc.createTexture().setImage(PNG.sync.write(map, {colorType: 2})).setMimeType('image/png'));
}

class Yard {
    groups = new Map();

    part(shape, color, finish, offset, rotation) {
        if (rotation) shape.applyMatrix4(new T.Matrix4().makeRotationFromEuler(new T.Euler(...rotation)));
        if (offset) shape.translate(...offset);
        const group = this.label ?? (finish === ENAMEL ? 'Enamel' : finish === GLASS ? 'Windscreen' : 'Fittings');
        if (!this.groups.has(group)) this.groups.set(group, []);
        this.groups.get(group).push({shape, joint: this.joint, tint: new T.Color(color), finish});
    }

    panel(n, m, fn, color, finish, reverse = false) {
        const p = [], tex = [], indices = [];
        for (let i = 0; i <= n; ++i) {
            for (let j = 0; j <= m; ++j) {
                p.push(...fn(i / n, j / m));
                tex.push(i / n, j / m);
                if (i && j) {
                    const d = i * (m + 1) + j, a = d - m - 2, b = d - 1, c = a + 1;
                    indices.push(...(reverse ? [a, c, b, b, c, d] : [a, b, c, b, d, c]));
                }
            }
        }
        const shape = new T.BufferGeometry();
        shape.setAttribute('position', new T.Float32BufferAttribute(p, 3));
        shape.setAttribute('uv', new T.Float32BufferAttribute(tex, 2));
        shape.setIndex(indices);
        shape.computeVertexNormals();
        this.part(shape, color, finish);
    }

    box(center, size, tint, finish = TRIM, bevel = 0, angle) {
        const shape = bevel ? new RoundedBoxGeometry(...size, 1, bevel) : new T.BoxGeometry(...size);
        this.part(shape, tint, finish, center, angle);
    }

    tube(points, radius, tint = chrome, finish = STEEL, segments = 12) {
        const path = new T.CatmullRomCurve3(points.map(p => V(...p)));
        const steps = points.length === 2 ? 1 : points.length * 2;
        this.part(new T.TubeGeometry(path, steps, radius, segments, false), tint, finish);
    }

    disc(position, radius, depth, color, finish = STEEL, tilt = PI / 2) {
        this.part(new T.CylinderGeometry(radius, radius, depth, 32), color, finish, position, [tilt, 0, 0]);
    }

    ring(position, radius, thickness, color = chrome, tilt = 0) {
        this.part(new T.TorusGeometry(radius, thickness, 8, 36), color, STEEL, position, [tilt, 0, 0]);
    }

    async save(name, size) {
        const folder = '../game-assets/src/main/assets/Models/Sunwake/';
        const path = fileURLToPath(new URL(folder + name + '.glb', import.meta.url));
        const rigged = name === 'Jaime';
        const doc = rigged ? await new NodeIO().read(path) : new Document();
        const scene = rigged ? doc.getRoot().listScenes()[0] : doc.createScene(name);
        const buffer = rigged ? doc.getRoot().listBuffers()[0] : doc.createBuffer();
        if (rigged) {
            for (const p of doc.getRoot().listMeshes()[0].listPrimitives()) {
                const m = p.getMaterial();
                if (m.getName() !== 'Race kit') continue;
                for (const tex of [m.getBaseColorTexture(), m.getNormalTexture(), m.getMetallicRoughnessTexture()]) tex.dispose();
                for (const a of p.listAttributes()) a.dispose();
                p.getIndices().dispose();
                m.dispose();
                p.dispose();
            }
        }
        const [base, normal, orm] = patterned(name) ? bake(doc, name, size) : surfaces(doc, size);
        const attribute = (type, data) => doc.createAccessor().setBuffer(buffer).setType(type).setArray(data);
        for (const [label, parts] of this.groups) {
            const material = doc.createMaterial(label).setBaseColorTexture(base).setNormalTexture(normal)
                .setMetallicRoughnessTexture(orm).setOcclusionTexture(orm).setDoubleSided(true);
            if (label === 'Windscreen') material.setAlphaMode('BLEND').setBaseColorFactor([1, 1, 1, .53]);
            if (label.startsWith('Fruit')) material.setEmissiveFactor([.105, .042, .004]);
            if (label === 'Visor') material.setAlphaMode('BLEND').setBaseColorFactor([1, 1, 1, .32]);
            if (label.startsWith('Ion') || label.startsWith('Neon')) material.setEmissiveFactor([.06, .82, 1]);
            const ids = [], weights = [];
            const pos = [], normals = [], tangents = [], uv = [], rgb = [], indices = [];
            for (const {shape, tint, finish, dye, joint} of parts) {
                const {position, normal, uv: coords} = shape.attributes;
                const start = pos.length / 3;
                if (!shape.index) shape.setIndex(Array.from({length: position.count}, (_, i) => i));
                shape.computeTangents();
                const tangent = shape.attributes.tangent;
                const n = V(), t = V();
                for (let i = 0; i < position.count; ++i) {
                    n.fromBufferAttribute(normal, i).normalize();
                    if (n.lengthSq() < .5) n.set(0, 1, 0);
                    t.fromBufferAttribute(tangent, i);
                    t.addScaledVector(n, -n.dot(t));
                    if (!(t.lengthSq() > 1e-8)) t.crossVectors(abs(n.y) < .99 ? V(0, 1, 0) : V(1, 0, 0), n);
                    normals.push(...n.toArray());
                    tangents.push(...t.normalize().toArray(), tangent.getW(i) < 0 ? -1 : 1);
                    if (patterned(name)) uv.push(coords.getX(i), coords.getY(i));
                    else uv.push(.02 + .96 * coords.getX(i), (finish + .07 + .86 * coords.getY(i)) / 8);
                    if (rigged) {
                        ids.push(joint, 0, 0, 0);
                        weights.push(1, 0, 0, 0);
                    }
                    rgb.push(...(dye ? dye(i) : tint).toArray());
                }
                for (const value of position.array) pos.push(value);
                for (const index of shape.index.array) indices.push(index + start);
            }
            const Index = pos.length / 3 < 65536 ? Uint16Array : Uint32Array;
            const primitive = doc.createPrimitive().setMaterial(material)
                .setAttribute('POSITION', attribute('VEC3', new Float32Array(pos)))
                .setAttribute('TEXCOORD_0', attribute('VEC2', new Float32Array(uv)))
                .setAttribute('COLOR_0', attribute('VEC3', new Float32Array(rgb)))
                .setAttribute('NORMAL', attribute('VEC3', new Float32Array(normals)))
                .setAttribute('TANGENT', attribute('VEC4', new Float32Array(tangents)))
                .setIndices(attribute('SCALAR', new Index(indices)));
            if (rigged) {
                material.setName('Race kit');
                primitive.setAttribute('JOINTS_0', attribute('VEC4', new Uint8Array(ids)));
                primitive.setAttribute('WEIGHTS_0', attribute('VEC4', new Float32Array(weights)));
                doc.getRoot().listMeshes()[0].addPrimitive(primitive);
            } else {
                scene.addChild(doc.createNode(label).setMesh(doc.createMesh(label).addPrimitive(primitive)));
            }
            console.log(name, label, indices.length / 3, 'triangles');
        }
        await new NodeIO().write(path, doc);
    }
}

const sample = (n, fn) => Array.from({length: n + 1}, (_, i) => fn(i / n));

function racer() {
    const y = new Yard();
    const length = 4.8, bow = -2.72, stern = 2.08;
    const zAt = t => bow + length * t;
    const beam = t => .015 + 1.06 * (1 - (1 - t) ** 3.2) - .167 * t ** 4;
    const deck = t => .51 + .19 * (1 - t) ** 3 + .036 * sin(t * PI);
    const gunwale = (t, side, h = 0) => [side * beam(t), deck(t) + h, zAt(t)];
    const shell = (t, v, side) => {
        const d = .19 + .92 * (1 - (1 - t) ** 4);
        return [side * beam(t) * (.02 + .98 * cos(v * 1.55)), deck(t) - d * v, zAt(t)];
    };
    for (const side of sides) {
        y.panel(112, 42, (t, v) => shell(t, v, side), paint, ENAMEL, side < 0);
        for (const [low, high, color] of [[.135, .215, ivory], [.238, .254, ink], [.44, .53, ink]]) {
            y.panel(84, 3, (t, v) => {
                const p = shell(t, low + (high - low) * v, side);
                p[0] += side * .005;
                return p;
            }, color, TRIM, side < 0);
        }
        y.tube(sample(32, t => gunwale(t, side)), .028);
        y.tube(sample(24, t => shell(t, .35, side)), .014, chrome);
        y.panel(80, 8, (t, v) => [side * beam(t) * (.81 + .19 * v), deck(t) + .022 * sin(v * PI), zAt(t)],
            paint, ENAMEL, side < 0);
        y.tube(sample(25, t => [side * beam(t) * .81, deck(t), zAt(t)]), .015, ivory, TRIM);
        // Long, inlaid teak planks either side of the open cockpit.
        for (let i = 0; i < 10; ++i) {
            const plank = (t, v) => [beam(t) * side * .081 * (i + v), deck(t), zAt(t)];
            const sections = i < 8 ? [[0, .52], [.81, 1]] : [[0, 1]];
            for (const [start, end] of sections) {
                y.panel(18, 2, (t, v) => plank(start + (end - start) * t, i === 9 ? v : .94 * v),
                    [0xc7834f, 0x9e582e, 0xcd8246, teak][i % 4], WOOD, side < 0);
                if (i !== 9) y.panel(18, 1, (t, v) => plank(start + (end - start) * t, .94 + .06 * v),
                    ivory, TRIM, side < 0);
            }
        }
        // Cockpit coaming, armrest and inset engine cooling grilles.
        y.box([side * .68, .385, .47], [.16, .43, 1.45], ink, HIDE, .06);
        y.box([side * .66, .55, .47], [.097, .08, 1.42], ivory, HIDE, .032);
        y.box([side * .44, .548, 1.61], [.365, .052, .61], chrome, STEEL, .022);
        y.box([side * .44, .577, 1.61], [.32, .025, .57], ink, RUBBER, .011);
        for (let k = -4; k <= 4; ++k) {
            y.box([side * .44, .61, 1.61 + k * .056], [.297, .019, .042], chrome, STEEL, .008, [-.37, 0, 0]);
        }
        for (const [t, r] of [[.32, .78], [.91, .88]]) {
            const x = beam(t) * side * r;
            for (const d of sides) y.disc([x, deck(t) + .045, zAt(t) + d * .043], .022, .09, chrome, STEEL, 0);
            y.box([x, deck(t) + .095, zAt(t)], [.046, .038, .202], chrome, STEEL, .018);
        }
        // Bow rails and a hand-stitched bolster around the rear cockpit.
        for (const t of [.18, .293, .407, .52]) {
            const x = beam(t) * .91 * side;
            y.disc([x, deck(t) + .033, zAt(t)], .042, .022, chrome, STEEL, 0);
            y.disc([x, deck(t) + .082, zAt(t)], .018, .112, chrome, STEEL, 0);
        }
        y.tube(sample(26, f => {
            const t = .18 + .34 * f;
            return [beam(t) * .91 * side, deck(t) + .138, zAt(t)];
        }), .024, chrome, STEEL, 16);
        const grip = sample(23, f => [side * (.746 + .012 * sin(f * PI)), .571 + .088 * sin(f * PI), 1.23 + f * .631]);
        y.tube(grip, .027, chrome, STEEL, 18);
        for (let i = 0; i < 13; ++i) {
            const t = .228 + .54 * i / 12;
            y.ring([side * .758, .571 + .088 * sin(t * PI), 1.23 + .631 * t], .028, .005, brass, 0);
        }
        for (let i = 0; i < 5; ++i) {
            y.disc([side * (.349 + .047 * i), .399, 2.152], .015, .009, ivory, TRIM);
        }
        // Pair of recessed exhausts and stern lights.
        const x = .49 * side;
        y.disc([x, .204, 2.137], .14, .179, chrome);
        y.disc([x, .204, 2.23], .108, .012, ink, RUBBER);
        y.ring([x, .204, 2.237], .114, .012);
        y.box([side * .58, .396, 2.103], [.41, .079, .044], chrome, STEEL, .02);
        y.box([side * .58, .396, 2.134], [.357, .041, .023], scarlet, TRIM, .01);
        y.box([side * .28, .408, .75], [.153, .21, .53], ivory, HIDE, .075);
    }
    y.panel(32, 32, (u, v) => {
        const p = shell(1, v, 1);
        return [p[0] * (2 * u - 1), p[1], stern];
    }, paint, ENAMEL, true);
    y.tube([[-.91, .51, stern], [.91, .51, stern]], .026);
    y.box([0, .145, .49], [1.32, .14, 1.53], ink, RUBBER, .03);
    y.box([0, .267, .73], [.71, .15, .55], ivory, HIDE, .067);
    y.box([0, .444, 1.08], [.81, .59, .166], ink, HIDE, .08, [.17, 0, 0]);
    for (let i = -4; i <= 4; ++i) {
        y.box([.081 * i, .496, 1.004], [.079, .453, .096], ivory, HIDE, .038, [.17, 0, 0]);
    }
    y.box([0, .452, -.246], [1.32, .645, .18], teak, WOOD, .076, [.13, 0, 0]);
    y.tube([[0, .545, -.204], [0, .85, .021]], .044);
    for (let i = -2; i <= 2; ++i) {
        const x = i * .235, r = i ? .064 : .091;
        y.disc([x, .672, -.11], r, .086, ink, RUBBER);
        y.ring([x, .672, -.065], r, .009, brass);
        y.tube([[x, .672, -.056], [x + .026, .702, -.056]], .005, ivory, TRIM);
    }
    // A raked wraparound windshield. The centre stays low enough for the driver.
    const screen = (u, v) => {
        const a = (2 * u - 1) * 1.84;
        return [(.745 - .04 * v) * sin(a), .557 + v * (.19 + .272 * cos(a)),
            .054 - .657 * cos(a) + v * .192];
    };
    y.panel(72, 10, screen, 0x75b3bd, GLASS);
    for (const edge of [0, 1]) y.tube(sample(36, u => screen(u, edge)), .019);
    for (const edge of [0, .278, .722, 1]) y.tube(sample(3, v => screen(edge, v)), .016);
    for (const z of [-2.26, 1.72]) {
        y.disc([0, z < 0 ? .635 : .535, z], .088, .048, chrome, STEEL, 0);
        y.disc([0, z < 0 ? .664 : .563, z], .066, .018, brass, STEEL, 0);
    }
    y.tube([[-.87, .091, 2.079], [-.81, .063, 2.231], [-.51, .04, 2.272],
        [0, .042, 2.309], [.51, .04, 2.272], [.81, .063, 2.231], [.87, .091, 2.079]], .027);
    y.box([0, .29, 2.12], [.44, .143, .075], ink, TRIM, .028);
    for (const s of sides) y.box([s * .084, .31, 2.163], [.189, .036, .01], brass, STEEL, 0, [0, 0, .37 * s]);
    return y;
}

function cutter() {
    const y = new Yard();
    const beam = t => 1.72 * sin(.02 + PI * t * .826) ** .68;
    const deck = t => .934 + .35 * (1 - t) ** 2 + .26 * t ** 5;
    const z = t => t * 11 - 5.65;
    for (const side of sides) {
        const hull = (t, v) => [side * beam(t) * (1 - .95 * v * v), deck(t) - 2.35 * v, z(t)];
        y.panel(64, 18, hull, ivory, TRIM, side < 0);
        y.panel(64, 3, (t, v) => {
            const p = hull(t, .08 + .064 * v);
            p[0] += .01 * side;
            return p;
        }, 0x142849, TRIM, side < 0);
        y.panel(56, 6, (t, v) => [beam(t) * side * v, deck(t), z(t)], teak, WOOD, side < 0);
        y.tube(sample(22, t => hull(t, 0)), .062, chrome);
        y.tube(sample(22, t => [side * beam(t), deck(t) + .52, z(t)]), .027);
        for (let i = 1; i < 10; ++i) {
            const t = i / 10;
            y.tube([hull(t, 0), [side * beam(t), deck(t) + .52, z(t)]], .026);
        }
        for (const end of [-2, 1.9]) y.tube([[side * 1.48, 1.07, end], [0, 12.5, -.8]], .026);
        y.box([side * .829, 1.659, .35], [.079, .44, 3.63], ink, TRIM, .035);
        for (let i = -2; i <= 2; ++i) y.box([.862 * side, 1.65, .34 + .72 * i], [.069, .55, .074], ivory);
    }
    y.box([0, .55, 5.34], [2.14, 1.26, .084], ivory, TRIM, .034);
    y.box([0, 1.35, .35], [1.69, 1.09, 4.04], ivory, TRIM, .36);
    y.box([0, 1.96, .35], [1.89, .157, 4.28], ivory, TRIM, .076);
    y.box([0, 1.623, 2.31], [1.39, .413, .157], green, TRIM, .063);
    y.tube([[0, 1, -.8], [0, 14.6, -.8]], .094);
    y.tube([[0, 2.5, -.8], [1.04, 2.6, 4.72]], .082);
    y.tube([[-1.42, 8, -.8], [1.42, 8, -.8]], .043);
    for (const side of sides) {
        const cloth = (u, v) => {
            const span = (1 - v) * .992 + .008;
            const billow = sin(PI * u) * span ** .7;
            const jib = side === -1;
            return [span * u * (jib ? -1.32 : 1.01) + 1.37 * billow,
                (jib ? 2 : 2.73) + 11.46 * v + .31 * u * span + .14 * billow,
                -.8 + side * (.094 + (jib ? 4.41 : 5.3) * u * span)];
        };
        for (let j = 0; j < 12; ++j) {
            const color = j === 1 || j === 9 ? scarlet : j === 2 ? 0x183f63 : j % 2 ? ivory : 0xfffffc;
            y.panel(24, 4, (u, v) => cloth(u, (v + j) / 12), color, CANVAS);
            y.tube(sample(10, u => cloth(u, j / 12)), .011, 0xcbbfab, CANVAS, 5);
        }
        y.tube(sample(14, t => cloth(1, t)), .026, 0xddbe99, CANVAS);
    }
    return y;
}

await racer().save('Racer', 1024);
await cutter().save('Cutter', 512);

// The uneven planes, fracture lines and mineral bands are continuous across the longitude seam.
function boulder() {
    const y = new Yard();
    y.panel(112, 78, (u, v) => {
        const {x, h, z, layers, fissure} = stone(u, v);
        const cut = Math.max(0, .94 * x + .64 * h - .72) + Math.max(0, -.76 * z + h - 1.18);
        const r = 1 - .31 * cut - .072 * fissure + .022 * sin(layers) + .036 * sin(4 * z - 6 * x)
            + .033 * cos(22 * x + 7 * h) * sin(14 * z + 4 * x) + .021 * sin(39 * z - 36 * h + 5 * x);
        return [.71 * x * r, .395 + h * r * .537 + z * .091, .958 * z * r];
    }, 0xffffff, TRIM, true);
    return y;
}

function roots() {
    const y = new Yard();
    // Tapered, twisting buttress roots with lateral forks.
    function root(a, length, base, height, offset, phase) {
        const point = t => {
            const r = length * t, drift = .28 * sin(t * 6 + phase) * t;
            return [offset[0] + r * cos(a) - drift * sin(a),
                offset[1] + height * (1 - t) ** 2 + .12 * sin(t * 10 + phase) - .16 * t,
                offset[2] + r * sin(a) + drift * cos(a)];
        };
        y.panel(25, 12, (t, u) => {
            const p = point(t), angle = u * 2 * PI + t;
            const r = base * (.08 + .92 * (1 - t) ** 1.4) * (1 + .14 * sin(5 * angle + 2 * t));
            return [p[0] - sin(a) * cos(angle) * r, p[1] + 1.35 * r * sin(angle), p[2] + cos(a) * cos(angle) * r];
        }, 0x805133, WOOD);
        return point;
    }
    for (let i = 0; i < 10; ++i) {
        const a = i * 2.39996;
        const main = root(a, 1.74 + .36 * cos(i * 5), .32, .94 + .151 * sin(i), [0, 0, 0], i);
        for (const side of sides) root(a + side * .7, .95, .144, .03, main(.39), i + side);
    }
    return y;
}

function fern() {
    const y = new Yard();
    for (let i = 0; i < 12; ++i) {
        const a = 2.39996 * i, r = .487 - .019 * i, h = .46 + .047 * i;
        const spine = t => [cos(a) * r * t, t * (h - .431 * t), sin(a) * r * t];
        y.tube(sample(9, spine), .0038, 0x819334, TRIM, 6);
        for (let j = 0; j < 15; ++j) {
            const t = .12 + .0565 * j;
            for (const side of sides) {
                const p = spine(t), axis = a + side * (1.13 - .43 * t);
                y.panel(6, 2, (u, v) => {
                    const d = u * .126 * (1 - .64 * t);
                    const w = (.0003 + .024 * sin(PI * u) ** .74) * (v - .5);
                    return [p[0] + cos(axis) * d - sin(axis) * w, p[1] + .039 * u - d * u * .5 - abs(w) * .51,
                        p[2] + sin(axis) * d + cos(axis) * w];
                }, (i + j) % 3 === 0 ? 0x84b547 : 0x528934, TRIM, true);
            }
        }
    }
    return y;
}

function spine(a, t) {
    return [.115 * t * sin(a), .132 - .127 * t - .047 * sin(PI * t), .163 * t * cos(a) - .018];
}

function peel(i, t, u) {
    const a = i * .42;
    const p = spine(a, t), angle = PI * 2 * u;
    const r = (.006 + .018 * sin(PI * t) ** .52) * (1 + .041 * cos(5 * angle + t));
    const slope = (.127 + .147 * cos(t * PI)) / .163;
    const up = r * cos(angle) / Math.hypot(1, slope);
    return [p[0] + r * sin(angle) * cos(a) + up * slope * sin(a), p[1] + up,
        p[2] - r * sin(angle) * sin(a) + up * slope * cos(a)];
}

function bananas() {
    const y = new Yard();
    for (let i = -2; i <= 2; ++i) {
        const a = i * .42;
        y.panel(54, 28, (t, u) => peel(i, t, u), i % 2 ? 0xffc709 : 0xffdb26, TRIM);
        y.tube([spine(a, .99), spine(a, 1.043)], .006, 0x5c300e, WOOD);
    }
    y.tube([[0, .11, -.004], [0, .138, -.019], [.016, .163, -.014]], .012, 0x908611, TRIM);
    return y;
}

await boulder().save('Boulder', 512);
await roots().save('Roots', 512);
await fern().save('Fern', 512);
await bananas().save('Bananas', 512);

// Both swimmers face forward (-Z). Fins and the ray's wingtips curve out of the body.
function swimmer(ray) {
    const y = new Yard();
    const length = ray ? 1.13 : 1.63;
    const point = (t, u) => {
        const a = u * PI * 2, w = sin(.016 + 3.11 * t) ** .68 * (1.33 - t);
        return [(ray ? .53 : .211) * w * cos(a), (ray ? .16 : .34) * w * sin(a), t * length - .77];
    };
    y.panel(28, 20, point, 0xffffef, TRIM, true);
    y.groups.get('Fittings')[0].dye = i => {
        const t = Math.floor(i / 21) / 28, h = sin((i % 21) / 20 * PI * 2);
        const dark = ray ? sin(85 * t + cos(h * 30)) > .85 : sin(30 * t + h) > .53;
        return new T.Color(h < -.18 ? 0xf6fff9 : dark ? 0x3e6581 : 0xbde9ed);
    };
    const fin = 0xffb03a;
    for (const s of sides) {
        const eye = new T.SphereGeometry(.042, 10, 7);
        y.part(eye, ink, TRIM, [s * (ray ? .27 : .168), ray ? .121 : .071, -.459]);
        if (ray) {
            y.panel(14, 12, (u, t) => [s * (.1 + u * 1.46), .142 * sin(u * PI * 2 + t) - u * .082,
                -.61 + u * .995 + (1 - u * .96) * t * 1.09], 0x84f5fe, TRIM, s < 0);
        } else {
            y.panel(8, 6, (u, t) => [s * (.109 + u * .411), .064 * sin(u * PI),
                -.33 + u * .497 + .254 * t * (1 - u * .94)], fin, TRIM, s < 0);
            y.panel(9, 6, (u, t) => [.045 * sin(PI * u), s * (.40 * u + .164 * (1 - u) * t),
                .739 + .5 * u + .223 * (1 - .9 * u) * t], fin, TRIM, s > 0);
        }
    }
    if (ray) y.tube([[0, 0, .185], [0, -.076, .71], [.16, .04, 1.87]], .037, ivory, TRIM);
    else y.panel(8, 6, (u, t) => [.035 * sin(u * PI), .231 + .257 * u, -.344 + u * .423 + .71 * t * (1 - .98 * u)], fin, TRIM);
    return y;
}

await swimmer(false).save('Shoal', 256);
await swimmer(true).save('Ray', 256);

// Tailor accessories to the seated Jaime rig and bind each part to its existing joint.
function outfit() {
    const y = new Yard();
    const navy = 0x143457, gold = 0xffc347;
    y.joint = 0;
    const seam = (a, v, pad = 0) => {
        const radius = .167 + v * .022 - .019 * sin(PI * v) + pad;
        return [radius * cos(a), .584 + .312 * v, (.123 + pad) * sin(a) + .008];
    };
    y.panel(72, 12, (u, v) => seam(u * 2 * PI, v), navy, CANVAS, true);
    for (const edge of [0, 1]) y.tube(sample(36, u => seam(u * 2 * PI, edge)), .009, ivory, HIDE, 7);
    for (const side of sides) {
        y.box([side * .081, .767, -.093], [.139, .329, .083], gold, CANVAS, .038, [0, side * -.21, 0]);
        y.tube([[side * .111, .792, -.116], [side * .131, .912, -.057], [side * .105, .943, .015],
            [side * .103, .918, .077], [side * .104, .843, .101]], .036, gold, HIDE);
        y.box([side * .072, .756, .111], [.144, .289, .062], 0xf18129, HIDE, .029, [0, side * .175, 0]);
        for (const h of [.685, .81]) {
            y.box([side * .068, h, .149], [.151, .023, .008], ivory, TRIM, 0, [0, side * .12, side * .24]);
        }
        y.box([side * .075, .865, .143], [.073, .037, .008], 0xffdf89);
    }
    y.box([0, .66, -.141], [.269, .04, .02], navy, CANVAS, .008);
    y.box([0, .66, -.155], [.046, .036, .01], chrome, STEEL, .004);
    y.joint = 1;
    // Knotted ribbons, swept crown and short cheek tufts.
    for (let i = -4; i <= 4; i++) {
        const base = [.028 * i, 1.387 - .005 * abs(i), .065];
        y.panel(14, 11, (u, v) => {
            const a = u * 2 * PI, r = .057 * (1 - .975 * v);
            return [base[0] + r * cos(a) + i * .013 * v,
                base[1] + r * sin(a) + (.119 - .01 * abs(i)) * sin(v * 2.3), base[2] + .143 * v];
        }, i % 2 ? 0x613318 : 0x794329, HIDE);
    }
    for (const side of sides) {
        for (let i = 0; i < 5; i++) {
            const p = new T.SphereGeometry(.032, 12, 8).scale(.76, 1.9, .92);
            y.part(p, i % 2 ? 0x815139 : 0x67391c, HIDE, [side * (.156 + .009 * i), 1.097 + i * .026, .059 + i * .016],
                [-.56, 0, side * .37]);
        }
        // Brass-framed driving goggles pushed up above the eyes.
        const yaw = -side * .43;
        const x = side * .086;
        for (const [radius, tube, z, tint, finish] of [[.073, .019, -.186, ink, HIDE], [.066, .009, -.211, brass, STEEL]]) {
            const rim = new T.TorusGeometry(radius, tube, 9, 36).scale(1, .77, 1);
            y.part(rim, tint, finish, [x, 1.321, z], [0, yaw, 0]);
        }
        const lens = new T.SphereGeometry(.064, 28, 16).scale(1, .76, .23);
        y.part(lens, 0x3394ad, STEEL, [x, 1.321, -.213], [0, yaw, 0]);
        y.part(new T.SphereGeometry(.009, 10, 6), ivory, TRIM, [x + side * .014, 1.345, -.22]);
        y.tube([[side * .15, 1.321, -.165], [side * .195, 1.32, -.098], [side * .212, 1.304, -.018]],
            .018, 0x442d1e, HIDE);
        y.box([side * .199, 1.323, -.096], [.025, .049, .045], brass, STEEL, .006, [0, yaw, 0]);
    }
    y.tube([[-.025, 1.328, -.244], [0, 1.341, -.248], [.025, 1.328, -.244]], .009, brass);
    return y;
}

await outfit().save('Jaime', 256);

const finishes = {STEEL, WOOD, HIDE, CANVAS, RUBBER, TRIM, GLASS};
const kit = buildKit(new Yard(), finishes);
sculptFruit(kit, finishes);
buildRivals(kit, finishes);
await kit.save('Modules', 256);
