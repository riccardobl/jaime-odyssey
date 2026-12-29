// Rival boats and helmsmen. Bow and gaze face -Z. The light is a separate
// mesh so it can flash without altering the hull or the rider's material.
import * as T from 'three';

const {sin, cos, PI} = Math;
const sides = [-1, 1];
const ink = 0x14162a, white = 0xfff3d9, orange = 0xff5023, red = 0xd61531;
const gold = 0xffbe24, cyan = 0x1decfc, jade = 0x26be99, navy = 0x243b73, plum = 0x672292;
const path = (n, fn) => Array.from({length: n + 1}, (_, i) => fn(i / n));

export function buildRivals(y, {TRIM, STEEL, CANVAS, WOOD, HIDE, GLASS, RUBBER}) {
    const oval = (p, r, color, finish = TRIM, tilt = 0, n = 14) =>
        y.part(new T.SphereGeometry(1, n, Math.ceil(n * .65)).scale(...r), color, finish, p, [0, 0, tilt]);
    const cone = (p, r, h, color, tilt = 0) =>
        y.part(new T.ConeGeometry(r, h, 14), color, TRIM, p, [0, 0, tilt]);
    const rim = (p, r, size, tint, tilt = 0) =>
        y.part(new T.TorusGeometry(r, size, 6, 22), tint, TRIM, p, [tilt, 0, 0]);

    // Each hull has its own waterline, sheer and cross section. The rail,
    // bow stripes and deck follow the same stations as the hull beneath.
    function hull(paint, stripe, beam, bow, stern, flare, rise, finish = TRIM) {
        const width = t => .012 + beam * (1 - (1 - t) ** flare) * (1 - stern * t ** 5);
        const deck = t => .53 + rise * ((1 - t) ** 4 + .44 * t ** 6);
        const z = t => (bow + 1.91) * t - bow;
        // Rake the stem above the waterline and carry it into the keel.
        const shell = (s, t, v, d = 0) => {
            const rake = (1 - t) ** 5;
            return [s * (d + width(t) * cos(PI * v / 2)),
                deck(t) - v * (1.14 + (rise - .28) * rake),
                z(t) + v * (.91 * rake - .117 * t ** 5)];
        };
        y.panel(36, 10, (t, u) => [width(t) * (2 * u - 1), deck(t) + .046 * sin(PI * u), z(t)],
            finish === WOOD ? 0xb16532 : paint, finish);
        for (const s of sides) {
            y.panel(36, 12, (t, v) => shell(s, t, v), paint, finish, s < 0);
            y.panel(36, 3, (t, v) => shell(s, t, .082 + v * (.162 - .076 * t), .012), stripe, TRIM, s < 0);
            y.tube(path(23, t => shell(s, t, 0)), .036, stripe, TRIM, 8);
            y.tube(path(20, t => shell(s, t, .32)), .029, ink, RUBBER, 6);
            y.tube(path(14, t => {
                const f = t * .37;
                return [s * width(f) * .46, deck(f) + .036, z(f)];
            }), .032, stripe, TRIM, 6);
        }
        for (const t of [0, 1]) {
            y.panel(12, 2, (v, u) => shell(2 * u - 1, t, v), paint, finish, t === 0);
        }
        oval([0, .563, .29], [.646, .081, .893], ink, RUBBER);
        // Bucket seat, rolled coaming, instruments and steering column.
        y.part(new T.TorusGeometry(.61, .054, 7, 32).scale(1, 1.43, 1),
            paint, HIDE, [0, .613, .291], [PI / 2, 0, 0]);
        oval([0, .863, .701], [.438, .386, .152], ink, HIDE);
        oval([0, .893, .738], [.423, .351, .152], stripe, HIDE);
        y.tube([[0, .596, -.526], [0, .923, -.232]], .058, ink);
        y.tube([[-.296, .941, -.235], [0, .923, -.232], [.296, .941, -.235]], .025);
        oval([0, .686, -.584], [.508, .236, .269], ink, RUBBER);
        oval([0, .678, -.658], [.487, .179, .261], stripe);
        for (const s of sides) {
            oval([s * .235, .741, -.854], [.139, .069, .061], white, GLASS);
            for (let i = 0; i < 4; i++) {
                y.box([s * .282, deck(.861) + .048, 1.31 + .099 * i], [.312, .048, .052],
                    ink, RUBBER, 0, [-.23, s * .129, 0]);
            }
        }
        y.tube([[.54, .58, 1.11], [.65, 1.41, 1.17], [.65, 2.394, 1.28]], .039, ink, STEEL, 9);
        y.disc([.65, 2.391, 1.28], .154, .065, ink, RUBBER, 0);
    }

    function pods(x, radius, length, tint, inset) {
        for (const s of sides) {
            oval([s * x, .273, .33], [radius, radius, length], tint, TRIM, 0, 24);
            for (const z of [-.51, 1.14]) {
                y.tube([[s * .58, .48, z], [s * x, .444, z], [s * x, .223, z]], .072, ink, STEEL);
                rim([s * x, .273, z], .92 * radius, .036, inset);
            }
        }
    }

    function jets(x, color) {
        for (const s of sides) {
            const p = s * x;
            y.disc([p, .528, .61], .327, 1.97, ink, STEEL);
            for (const z of [-.425, .18, 1.28, 1.62]) rim([p, .528, z], .317, .037, color);
            y.disc([p, .528, -.412], .219, .103, color);
            y.disc([p, .528, -.473], .157, .044, ink);
            y.disc([p, .528, 1.59], .253, .147, color, GLASS);
        }
    }

    // Shoulders, elbows and hands meet the same wheel on all ten craft.
    function uniform(suit, trim) {
        oval([0, .927, .344], [.392, .482, .32], suit, CANVAS);
        rim([0, 1.264, .304], .305, .076, trim, PI / 2);
        rim([0, .923, -.232], .298, .036, ink, -.36);
        for (const s of sides) {
            y.tube([[s * .207, 1.138, .358], [s * .454, .954, .083], [s * .289, .97, -.206]],
                .123, suit, CANVAS);
            oval([s * .314, .968, -.152], [.14, .152, .116], trim);
            oval([s * .287, .975, -.253], [.119, .139, .13], ink, HIDE);
        }
    }

    function face(fur, pupils = ink) {
        oval([0, 1.625, .237], [.463, .428, .405], fur, HIDE, 0, 24);
        for (const s of sides) {
            oval([s * .187, 1.677, -.119], [.128, .15, .076], white, TRIM, s * .21);
            oval([s * .164, 1.658, -.18], [.067, .099, .038], pupils, GLASS);
            oval([s * .17 - .021, 1.694, -.214], [.02, .025, .014], white);
            oval([s * .199, 1.792, -.172], [.181, .042, .039], ink, HIDE, s * .324);
        }
    }

    function muzzle(color, nose = ink) {
        for (const s of sides) oval([s * .104, 1.47, -.153], [.157, .126, .144], color, HIDE);
        oval([0, 1.551, -.288], [.101, .064, .056], nose, RUBBER);
    }

    function ears(fur, inside) {
        for (const s of sides) {
            oval([s * .369, 1.909, .245], [.164, .184, .103], fur, HIDE, -s * .36);
            oval([s * .387, 1.912, .17], [.108, .131, .053], inside, HIDE, -s * .36);
        }
    }

    function goggles(tint, frame) {
        for (const s of sides) {
            oval([s * .185, 1.683, -.146], [.237, .177, .132], frame, RUBBER, s * .19);
            oval([s * .19, 1.686, -.189], [.196, .139, .115], tint, GLASS, s * .19);
            oval([s * .195, 1.736, -.295], [.087, .016, .014], white, TRIM, s * .21);
        }
        rim([0, 1.686, .246], .432, .059, frame, PI / 2);
    }

    y.label = 'RivalJaguar';
    hull(0x144336, orange, .98, 2.65, .25, 3.1, .253);
    uniform(jade, orange);
    face(0xff9f12);
    ears(ink, gold);
    muzzle(white);
    for (const s of sides) {
        for (let i = 0; i < 3; i++) {
            oval([s * (.356 + .038 * i), 1.533 + .076 * i, .005 + .049 * i],
                [.042, .044, .053], ink, HIDE);
        }
        y.tube([[s * .71, .546, -.732], [s * .791, .786, -.301], [s * .826, .766, .674],
            [s * .82, .548, .869]], .045, 0xd9d3be);
    }
    oval([0, 1.946, .205], [.576, .074, .584], 0xcc903d, CANVAS);
    oval([0, 1.989, .226], [.425, .255, .452], 0xe7be77, CANVAS);
    rim([0, 2.036, .224], .419, .039, 0x59311b, PI / 2);
    y.disc([0, 2.048, -.219], .084, .046, gold);

    y.label = 'RivalCaiman';
    hull(0xe76518, white, .831, 2.22, .116, 5.3, .11, RUBBER);
    pods(.907, .288, 1.86, 0x283847, gold);
    uniform(orange, gold);
    face(0x66af29, 0x203e14);
    oval([0, 1.36, -.23], [.328, .097, .365], 0xf6d16e);
    oval([0, 1.49, -.255], [.351, .141, .397], 0x83c943, HIDE);
    for (const s of sides) {
        oval([s * .168, 1.583, -.559], [.062, .046, .066], 0x21552d);
        for (let i = 0; i < 3; i++) cone([s * (.086 + i * .093), 1.385, -.593 + i * .051],
            .042, .125, white, PI);
    }
    for (let i = 0; i < 4; i++) cone([0, 2.048 - i * .045, .117 + i * .131], .105, .252, 0x227432);

    y.label = 'RivalShark';
    hull(navy, white, 1, 2.79, .29, 2.39, .382);
    uniform(navy, red);
    face(0x5486ac);
    oval([0, 1.426, -.068], [.337, .193, .235], white);
    oval([0, 1.465, -.246], [.279, .096, .074], ink);
    oval([0, 1.556, -.24], [.301, .106, .252], 0x6399b9);
    for (let i = -3; i <= 3; i++) cone([i * .066, 1.441, -.323 + i * i * .003], .041, .092, white, PI);
    for (const s of sides) {
        cone([s * .495, 1.58, .347], .143, .415, 0x5486ac, -s * 1.97);
        y.tube([[s * .555, .646, -1.7], [s * .861, .792, -.305], [s * .926, .558, .675]], .037);
    }
    y.disc([0, 1.978, .227], .489, .265, white, CANVAS, 0);
    y.disc([0, 1.899, .227], .483, .109, navy, TRIM, 0);
    oval([0, 1.877, -.183], [.409, .049, .28], ink);
    y.disc([0, 1.991, -.267], .093, .045, gold);

    y.label = 'RivalGondolier';
    hull(ink, gold, .788, 2.934, .944, 2.68, .69, WOOD);
    uniform(white, red);
    for (const h of [.789, .948, 1.091]) rim([0, h, .342], .358, .045, navy, PI / 2);
    face(0x9796a9);
    ears(ink, white);
    muzzle(white);
    for (const s of sides) {
        const eye = path(21, t => [s * (.201 + .171 * cos(t * PI * 2)),
            1.67 + .147 * sin(t * PI * 2) + .043 * cos(t * PI * 2), -.148 + .049 * cos(t * PI * 2)]);
        y.tube(eye, .046, ink, HIDE, 8);
        y.tube([[s * .608, .669, -.023], [s * .659, .852, .537], [s * .583, .869, 1.365]], .037, gold);
    }
    y.disc([0, 1.946, .219], .64, .066, 0xf6c161, CANVAS, 0);
    y.disc([0, 2.072, .219], .403, .216, 0xefbd6d, CANVAS, 0);
    y.disc([0, 2.021, .219], .411, .101, red, TRIM, 0);
    y.tube([[0, .8, -2.626], [0, 1.25, -2.963], [0, 1.485, -2.857], [0, 1.54, -2.672]],
        .051, 0xeaecef);
    for (let i = 0; i < 6; i++) y.box([0, .924 + .079 * i, -2.86 - .04 * i],
        [.057, .044, .36], 0xeaecef, STEEL);

    y.label = 'RivalIbex';
    hull(0x80310e, gold, .922, 2.45, .186, 3.55, .28, WOOD);
    uniform(0x33684c, gold);
    face(0xaa6634);
    muzzle(0xfcd792);
    cone([0, 1.28, -.141], .124, .26, 0x4e2e21, PI);
    for (const s of sides) {
        oval([s * .503, 1.695, .243], [.182, .085, .072], 0xc07746, HIDE, s * .37);
        // A ridged horn curves up and then backwards. Align each section
        // to the tangent to avoid flattening the horn near its root.
        y.panel(42, 12, (t, u) => {
            const a = 2.45 * t, b = 2 * PI * u;
            const r = (.135 - .126 * t) * (1 + .093 * sin(61 * t));
            const offset = r * sin(b);
            return [s * (.237 + .276 * t) + r * cos(b),
                1.878 + (.529 + offset) * sin(a), .554 - (.454 + offset) * cos(a)];
        }, 0xf4cc83, HIDE, true);
        y.disc([s * .867, .428, .679], .204, 2.286, 0x7d3612, WOOD);
        for (const z of [-.26, .78, 1.61]) rim([s * .867, .428, z], .209, .038, gold);
    }

    y.label = 'RivalPolar';
    hull(white, 0x37bcef, .825, 2.19, .231, 2.83, .274);
    uniform(0x317add, orange);
    face(white);
    ears(white, navy);
    muzzle(0xffe6c1);
    goggles(0x1e85d6, orange);
    oval([0, 1.961, .24], [.456, .283, .449], orange, CANVAS);
    rim([0, 1.917, .236], .442, .064, white, PI / 2);
    oval([0, 2.248, .242], [.126, .141, .137], white, CANVAS);
    for (const s of sides) {
        const rail = t => [s * (.899 + .104 * t), .025 + .571 * (1 - t) ** 7, t * 4.128 - 2.386];
        y.tube(path(16, rail), .125, orange, TRIM);
        for (const t of [0, 1]) oval(rail(t), [.125, .125, .125], orange);
        for (const t of [.29, .72]) y.tube([rail(t), [s * .704, .474, rail(t)[2]]], .076, navy);
    }

    y.label = 'RivalLynx';
    hull(plum, cyan, .806, 2.73, .054, 2.31, .178);
    jets(.904, cyan);
    uniform(ink, 0xff29a8);
    face(ink);
    muzzle(0x8c74ba, 0xff3d8b);
    goggles(cyan, plum);
    for (const s of sides) {
        cone([s * .354, 2.028, .224], .19, .55, ink, -s * .257);
        cone([s * .359, 2.009, .136], .126, .371, 0xff29a8, -s * .257);
        oval([s * .469, 1.667, .255], [.11, .219, .213], cyan, GLASS);
        y.tube([[s * .82, .697, .552], [s * .984, 1.101, 1.536], [s * .956, .665, 1.563]],
            .06, 0xff29a8, TRIM);
    }

    y.label = 'RivalBoar';
    hull(0x783a26, 0xff8923, .941, 2.22, .08, 4.15, .175);
    pods(.945, .287, 1.682, 0x3e3a35, 0xb66839);
    uniform(0x512d28, orange);
    face(0xba5444);
    ears(0x642e2d, 0xe28d62);
    oval([0, 1.485, -.207], [.213, .141, .135], 0xf49270, HIDE);
    for (const s of sides) {
        oval([s * .077, 1.483, -.326], [.041, .065, .026], ink);
        cone([s * .251, 1.486, -.205], .072, .297, white, -s * .33);
        for (let i = 0; i < 4; i++) {
            y.box([s * .911, .353, -.27 + i * .489], [.139, .53, .436], i % 2 ? orange : 0x4e433d,
                STEEL, 0, [.143, 0, 0]);
        }
        y.disc([s * .701, .897, 1.403], .112, 1.016, 0x626979, STEEL, 0);
        y.disc([s * .701, 1.419, 1.403], .145, .103, ink, STEEL, 0);
    }
    for (let i = 0; i < 5; i++) {
        cone([0, 2.056, -.018 + i * .14], .099, .369 - i * .032, orange);
        cone([.264 * (i - 2), .58, -1.32], .117, .299, 0x7d8798);
    }

    y.label = 'RivalHare';
    hull(white, orange, .874, 2.146, .239, 4.29, .201);
    pods(.903, .298, 1.591, white, orange);
    uniform(white, navy);
    face(0xcfd4de);
    muzzle(white, 0xf48185);
    for (const s of sides) {
        oval([s * .282, 2.118, .241], [.132, .445, .118], white, HIDE, -s * .34);
        oval([s * .288, 2.174, .149], [.073, .305, .057], 0xef8b83, HIDE, -s * .34);
        oval([s * .464, 1.66, .239], [.152, .237, .212], white);
        oval([s * .552, 1.65, .225], [.091, .164, .148], orange);
        for (const z of [-1.108, 1.04]) {
            y.tube([[s * .525, .579, z], [s * 1.037, .322, z], [s * 1.11, 0, z]], .05, gold);
            y.disc([s * 1.11, .048, z], .228, .101, navy, TRIM, 0);
        }
    }
    rim([0, 1.633, .065], .455, .063, white);
    rim([0, 1.633, .016], .458, .025, orange);

    y.label = 'RivalMartian';
    hull(0x36349b, 0xff3496, .889, 2.41, .61, 2.65, .129);
    jets(.864, 0xff3496);
    uniform(plum, cyan);
    oval([0, 1.697, .177], [.502, .492, .395], 0x86ef47, HIDE, 0, 24);
    for (const s of sides) {
        oval([s * .211, 1.659, -.135], [.145, .201, .09], ink, GLASS, -s * .53);
        oval([s * .187, 1.731, -.214], [.041, .055, .025], cyan);
        y.tube([[s * .235, 2, .218], [s * .382, 2.274, .276], [s * .57, 2.376, .208]], .034, jade, TRIM);
        oval([s * .57, 2.376, .208], [.098, .098, .098], 0xff3496);
        y.panel(12, 12, (u, v) => [s * (.571 + u * .992), .51 + u ** 3 * .474 + .079 * sin(v * PI),
            -1.52 + u * 2.637 + (1 - u) * v * 3.27], cyan, GLASS, s > 0);
    }
    y.tube([[-.119, 1.457, -.171], [0, 1.427, -.178], [.119, 1.471, -.166]], .018, ink, TRIM);

    y.label = 'RivalBeacon';
    y.disc([.65, 2.533, 1.28], .139, .221, red, GLASS, 0);
    oval([.65, 2.642, 1.28], [.139, .055, .139], red, GLASS);
}
