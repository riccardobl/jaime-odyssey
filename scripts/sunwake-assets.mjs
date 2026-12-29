import assert from 'node:assert/strict';
import {readFile, readdir} from 'node:fs/promises';
import {NodeIO} from '@gltf-transform/core';
import validator from 'gltf-validator';
import jpeg from 'jpeg-js';
import {PNG} from 'pngjs';

const dir = new URL('../game-assets/src/main/assets/Models/Sunwake/', import.meta.url);
const io = new NodeIO();
const names = (await readdir(dir)).filter(name => name.endsWith('.glb')).sort();
assert.deepEqual(names, ['Bananas.glb', 'Boulder.glb', 'Cutter.glb', 'Fern.glb', 'Jaime.glb', 'Modules.glb', 'Racer.glb', 'Ray.glb', 'Roots.glb', 'Shoal.glb']);

for (const name of names) {
    const bytes = new Uint8Array(await readFile(new URL(name, dir)));
    const {issues} = await validator.validateBytes(bytes, {uri: name});
    assert.equal(issues.numErrors + issues.numWarnings, 0,
        name + ' ' + JSON.stringify(issues.messages.filter(item => item.severity <= 1)));
    const root = (await io.readBinary(bytes)).getRoot();
    const limit = name === 'Racer.glb' ? 1024 : name === 'Modules.glb' ? 256 : 512;
    let count = 0, error = 0;
    for (const mesh of root.listMeshes()) {
        for (const primitive of mesh.listPrimitives()) {
            const material = primitive.getMaterial();
            const textures = [material.getBaseColorTexture(), material.getNormalTexture(),
                material.getMetallicRoughnessTexture()];
            for (const texture of textures) {
                assert.ok(texture && texture.getSize().every(size => size <= limit), name);
            }
            assert.equal(material.getOcclusionTexture(), textures[2], name);
            const normals = primitive.getAttribute('NORMAL');
            const tangents = primitive.getAttribute('TANGENT');
            const vertices = primitive.getAttribute('POSITION').getCount();
            assert.equal(normals.getCount(), vertices, name);
            assert.equal(tangents.getCount(), vertices, name);
            for (let i = 0; i < vertices; ++i) {
                const [x, y, z] = normals.getElement(i, []);
                const [u, v, w, sign] = tangents.getElement(i, []);
                assert.equal(Math.abs(sign), 1, name);
                error = Math.max(error, Math.abs(x * u + y * v + z * w),
                    Math.abs(Math.hypot(x, y, z) - 1), Math.abs(Math.hypot(u, v, w) - 1));
            }
            count += vertices;
        }
    }
    assert.ok(count > 0 && error < 1e-5, name);
    if (name === 'Modules.glb') {
        assert.equal(root.listTextures().length, 3, 'One shared set of PBR maps');
        const parts = new Set(root.listMaterials().map(m => m.getName()));
        assert.equal(parts.size, root.listMaterials().length);
        const groups = {
            Fruit: ['Lily', 'Star', 'Carnevale', 'Hazel', 'Split', 'Bass', 'Salvage', 'Luna', 'Comet'],
            Rival: ['Jaguar', 'Caiman', 'Shark', 'Gondolier', 'Ibex', 'Polar', 'Lynx', 'Boar', 'Hare', 'Martian']
        };
        assert.ok(parts.has('RivalBeacon'));
        for (const [prefix, names] of Object.entries(groups)) {
            const shapes = new Set();
            for (const suffix of names) {
                const label = prefix + suffix;
                const mesh = root.listMeshes().find(m => m.getName() === label);
                assert.equal(mesh?.listPrimitives().length, 1, label);
                const [body] = mesh.listPrimitives();
                assert.equal(body.getMaterial().getName(), label);
                const positions = body.getAttribute('POSITION');
                const [x, h, z] = positions.getMax([]).map((v, i) => v - positions.getMin([])[i]);
                if (prefix === 'Fruit') {
                    assert.ok(x > 1 && x < 2 && h > 1 && h < 1.8 && z > .3, label);
                } else {
                    assert.ok(x > 1.4 && h > 2.4 && z > 3.8 && z < 5.2, label);
                }
                shapes.add(positions);
            }
            assert.equal(shapes.size, names.length);
        }
    }
    if (name === 'Jaime.glb') {
        const clips = root.listAnimations();
        assert.deepEqual(clips.map(clip => clip.getName()).sort(),
            ['BandanaBoost', 'BandanaCruise', 'BandanaIdle', 'Look', 'Somersault', 'Steer']);
        const joints = new Set(root.listSkins().flatMap(skin => skin.listJoints()));
        for (const clip of clips) {
            assert.ok(clip.listChannels().length > 0);
            for (const channel of clip.listChannels()) {
                assert.ok(joints.has(channel.getTargetNode()), clip.getName());
            }
        }
    }
    console.log(name, count, 'vertices, max tangent frame error', error.toExponential(2));
}

const tiles = new URL('../game-assets/src/main/assets/Textures/Sunwake/', import.meta.url);
// The palm uses the left half, broad leaves the lower right, firs the upper right.
const sprays = PNG.sync.read(await readFile(new URL('Sprays.png', tiles)));
assert.deepEqual([sprays.width, sprays.height], [512, 512]);
for (const [x, y, height] of [[0, 0, 512], [256, 256, 256], [256, 0, 256]]) {
    let opaque = 0, edge = 0, empty = 0;
    for (let j = y; j < y + height; j++) {
        for (let i = x; i < x + 256; i++) {
            const a = sprays.data[(j * 512 + i) * 4 + 3];
            if (a < 23) empty++;
            else if (a > 233) opaque++;
            else edge++;
        }
    }
    assert.ok(opaque > 10000 && edge > 500 && empty > 10000, 'Foliage alpha at ' + [x, y]);
}
for (const name of ['Gravel', 'Limestone', 'Plaster', 'Metal', 'Water', 'Casement', 'Coppi', 'Leaf', 'Sprays']) {
    const size = ['Casement', 'Coppi'].includes(name) ? 256 : 512;
    const layers = name === 'Water' || name === 'Sprays' ? ['Normal', 'ORM'] : ['', 'Normal', 'ORM'];
    if (name === 'Casement') layers.push('Glow');
    for (const layer of layers) {
        const file = name + layer + '.jpg';
        const {width, height, data} = jpeg.decode(await readFile(new URL(file, tiles)));
        assert.deepEqual([width, height], [size, size], file);
        if (layer === 'Normal') {
            let error = 0;
            for (let i = 0; i < data.length; i += 4) {
                const length = Math.hypot(data[i] - 128, data[i + 1] - 128, data[i + 2] - 128) / 127;
                error += Math.abs(length - 1);
            }
            assert.ok(error / (width * height) < 0.05, file + ' average normal length error');
        }
    }
    console.log(name, size, 'px, validated', layers.length, 'maps');
}
