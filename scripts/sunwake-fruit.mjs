// Pickups in metres, seen from +Z. Each recipe produces one complete mesh.
import * as T from 'three';

const {sin, cos, PI, pow} = Math;
const tau = PI * 2;
const sides = [-1, 1];
const lemon = 0xffe128, amber = 0xff9206, silk = 0xfff5a1, cocoa = 0x4b1f19;
const mint = 0x37edbd, ice = 0x53efff, violet = 0x7821d9, pink = 0xff2378, ink = 0x19152b;
const sample = (n, fn) => Array.from({length: n + 1}, (_, i) => fn(i / n));
const taper = t => pow(Math.max(0, sin(PI * t)), .55);

export function sculptFruit(y, {TRIM, HIDE, STEEL, GLASS, WOOD, RUBBER}) {
    const oval = (p, r, color, finish = TRIM, tilt = 0) =>
        y.part(new T.SphereGeometry(1, 16, 10).scale(...r), color, finish, p, [0, 0, tilt]);

    // Sweep a fluted cross section normal to a curved spine. Use the same
    // surface for the peel, seams and the edge of a dipped coating.
    function skin(spine, width, depth = 1, ribs = 5) {
        return (t, a, offset = 0) => {
            const [x, h, z] = spine(t);
            const [u, v] = spine(Math.max(0, t - .001));
            const [w, k] = spine(Math.min(1, t + .001));
            const r = width(t) * (1 + .044 * cos(a * ribs + t)) + offset;
            const d = r * cos(a) / Math.hypot(w - u, k - v);
            return [x - d * (k - v), h + d * (w - u), z + r * depth * sin(a)];
        };
    }

    function peel(surface, top = lemon, bottom = amber, finish = TRIM, steps = 32) {
        y.panel(steps, 20, (t, u) => surface(t, tau * u), top, finish, true);
        const part = y.groups.get(y.label).at(-1);
        const dark = new T.Color(bottom);
        part.dye = i => dark.clone().lerp(part.tint, .53 + .46 * cos(tau * (i % 21) / 20));
        // Close both ends with flat cuts perpendicular to the spine.
        for (const t of [0, 1]) {
            const cap = new T.CircleGeometry(1, 20);
            const center = new T.Vector3();
            for (let i = 0; i <= 20; i++) {
                const p = surface(t, (t ? 1 : -1) * tau * i / 20);
                cap.attributes.position.setXYZ(i + 1, ...p);
                if (i < 20) center.add(new T.Vector3(...p));
            }
            cap.attributes.position.setXYZ(0, ...center.multiplyScalar(1 / 20).toArray());
            cap.computeVertexNormals();
            y.part(cap, bottom, finish);
        }
    }

    // Delta. A floating water lily opens in two tiers of curved banana petals.
    y.label = 'FruitLily';
    for (let i = 0; i < 7; i++) {
        const a = (i - 3) * .44;
        const petal = skin(t => [sin(a) * (.18 * t + .66 * sin(1.63 * t)),
            .11 + (.21 + 1.01 * cos(a)) * t * t, .19 * (i % 2) - .12 * t],
        t => .006 + (.24 - .08 * t) * taper(t), .9);
        peel(petal, i % 2 ? silk : lemon, i % 2 ? amber : 0xe94c0d, TRIM, 18);
    }
    for (const s of sides) {
        peel(skin(t => [s * .76 * t, .13 + .29 * t ** 3, .24], t => .005 + .14 * taper(t), .65),
            mint, 0x147457, TRIM, 18);
    }
    oval([0, .18, .32], [.13, .14, .09], 0xf45c49);

    // Adriatic. The five tapered arms curl in the same current.
    y.label = 'FruitStar';
    for (let i = 0; i < 5; i++) {
        const a = tau * i / 5;
        const arm = skin(t => {
            const r = .016 + .805 * t, b = a + .66 * t * t;
            return [r * sin(b), .76 + r * cos(b), -.13 * t * t];
        }, t => .008 + .229 * pow(1 - t, .62), .84);
        peel(arm, 0xffb40c, lemon, TRIM, 20);
        for (const t of [.38, .56, .73, .86]) {
            const r = .06 * (1.22 - t);
            oval(arm(t, PI / 2), [r, r, r], 0xff5023);
        }
    }
    oval([0, .76, .12], [.241, .241, .15], 0xff7621);
    oval([0, .76, .245], [.147, .147, .085], mint, GLASS);

    // Venice. The two swept peel halves form a domino mask with open eyelets.
    y.label = 'FruitCarnevale';
    for (const s of sides) {
        const brow = skin(t => [s * (.008 + .881 * t), .77 - .11 * sin(PI * t) + .58 * t ** 4,
            .08 - .3 * t * t], t => .006 + .1 * (1 - t) + .11 * taper(t));
        const cheek = skin(t => [s * (.009 + .80 * t), .56 - .32 * sin(PI * t) + .37 * t * t,
            .09 - .24 * t * t], t => .01 + .123 * taper(t));
        peel(brow);
        peel(cheek, lemon, 0xce6500);
        const eye = t => [s * (.366 + .24 * cos(t)), .535 + .12 * sin(t) + .071 * cos(t),
            .122 - .085 * cos(t)];
        y.tube(sample(24, t => eye(tau * t)), .059, violet, TRIM);
        y.tube(sample(24, t => {
            const p = eye(tau * t);
            p[2] += .057;
            return p;
        }), .014, silk);
        for (const t of [.2, .38, .56, .74]) oval(brow(t, PI / 2), [.032, .032, .031], pink, GLASS);
        peel(skin(t => [s * (.025 + .48 * t * t), .75 + .61 * t, -.12 * t],
            t => .005 + .095 * taper(t), .62), violet, pink, TRIM, 16);
    }
    oval([0, .59, .15], [.115, .245, .12], 0xf09c14, STEEL);
    oval([0, .76, .23], [.098, .138, .084], 0xe41c57, GLASS);

    // Alpine river. A bent, deeply lobed nut growing out of a woody cup.
    y.label = 'FruitHazel';
    const nut = skin(t => [-.52 + 1.18 * t - .25 * sin(PI * t), 1.24 - .99 * sin(t * 2.37), 0],
        t => .008 + .416 * taper(t) * (1.21 - .68 * t), .94, 10);
    peel(nut, lemon, 0xdf6109, TRIM, 44);
    for (let i = 0; i < 10; i++) {
        y.tube(sample(14, t => nut(.19 + .764 * t, (i * tau - t) / 10)), .011,
            i % 2 ? silk : 0xc47620, WOOD, 6);
    }
    y.panel(16, 48, (t, u) => nut(.002 + t * (.235 + .018 * sin(8 * tau * u)), tau * u,
        .018 + .048 * sin(t * PI) + .009 * sin(16 * tau * u)), 0x884022, WOOD, true);
    for (const s of sides) {
        peel(skin(t => [-.51 + (.3 + s * .55) * t, 1.22 + (.22 + .1 * s) * sin(t * 2.45),
            .09 * s * t], t => .004 + .122 * taper(t), .48), 0x9fe831, 0x257032, HIDE, 16);
    }
    y.tube([[-.48, 1.17, 0], [-.55, 1.33, 0], [-.52, 1.46, 0]], .048, cocoa, WOOD);

    // Frostfall. A banana split with a scalloped chocolate shell and piped cream.
    y.label = 'FruitSplit';
    const dish = skin(t => [1.71 * (t - .5), .245 + 2.46 * (t - .5) ** 2, 0],
        t => .025 + .218 * taper(t), 1.24);
    peel(dish);
    const dip = (t, u) => dish(t, u * (1.4 + .21 * cos(t * 31) + .15 * sin(t * 53)), .014);
    y.panel(64, 20, (t, u) => dip(t, 2 * u - 1), cocoa, TRIM, true);
    for (const s of sides) {
        y.tube(sample(42, t => dip(t, s)), .016, cocoa, TRIM, 6);
        oval(dish(s > 0 ? 1 : 0, 0), [.05, .055, .056], cocoa);
    }
    const swirl = t => {
        const a = tau * 3.28 * t, r = .307 * (1 - t);
        return [r * cos(a), .528 + .54 * t, r * sin(a)];
    };
    y.tube(sample(53, swirl), .113, 0xffefd7, TRIM);
    oval([0, 1.18, 0], [.151, .146, .15], 0xe01231, GLASS);
    y.tube([[0, 1.27, 0], [.057, 1.4, 0], [.165, 1.47, 0]], .016, 0x568b16, WOOD);

    // Metropolis. The peel is the headband, split into two bass drivers.
    y.label = 'FruitBass';
    const band = skin(t => [-.677 * cos(PI * t), .379 + .866 * sin(t * PI), 0],
        t => .047 + .125 * taper(t), 1.24);
    peel(band, amber, lemon);
    y.tube(sample(26, t => band(t, 1.24, .005)), .026, pink, TRIM);
    for (const s of sides) {
        const x = s * .583;
        oval([x, .356, 0], [.293, .354, .257], ink, RUBBER, -.24 * s);
        oval([x, .356, .09], [.271, .313, .217], lemon, TRIM, -.24 * s);
        y.disc([x, .356, .24], .209, .159, violet, TRIM);
        y.ring([x, .356, .318], .188, .019, ice);
        for (let i = -1; i <= 1; i++) {
            y.box([x + i * .067, .356, .33], [.038, i ? .126 : .24, .025], ice);
        }
    }

    // Ashes. Independently bevel each plate on a curved mechanical backbone.
    y.label = 'FruitSalvage';
    const chassis = skin(t => [-.74 + 1.56 * t, 1.21 - .92 * sin(2.42 * t), 0],
        t => .069 + .209 * taper(t), .9, 6);
    peel(chassis, ink, 0x604032, RUBBER);
    for (let i = 0; i < 7; i++) {
        const plate = (t, a) => chassis((i + .04 + .92 * t) / 7, a,
            .071 * Math.min(1, t * 7, (1 - t) * 7));
        const clamp = i === 0 || i === 6;
        y.panel(14, 24, (t, u) => plate(t, tau * u), clamp ? 0x939ba8 : i % 2 ? lemon : amber,
            clamp ? STEEL : TRIM, true);
        const p = plate(.5, PI / 2);
        y.part(new T.CylinderGeometry(.067, .074, .076, 6), ink, RUBBER, p, [PI / 2, 0, 0]);
        y.part(new T.CylinderGeometry(.043, .048, .09, 6), 0xb9c7d2, STEEL, p, [PI / 2, 0, 0]);
    }

    // Moon. Craters are displacements of the crescent itself, including their rims.
    y.label = 'FruitLuna';
    const craters = [[.2, 1.8, .085], [.37, 1.13, .121], [.45, 2.26, .077],
        [.56, 1.68, .148], [.7, 1.13, .086], [.79, 2.15, .076], [.87, 1.57, .05]];
    const crescent = skin(t => [.22 - .65 * sin(PI * t) + .21 * t,
        .8 + .724 * cos(PI * t) - .07 * t, 0], t => .008 + .326 * taper(t), .93, 4);
    y.panel(84, 48, (t, u) => {
        let d = 0;
        for (const [v, a, r] of craters) {
            const l = Math.hypot((t - v) * 2.1, (u * tau - a) * .28) / r;
            d += r * (.19 * Math.exp(-34 * (l - 1) ** 2) - .49 * Math.exp(-2.8 * l * l));
        }
        return crescent(t, u * tau, d);
    }, lemon, TRIM, true);
    for (const [x, h, r] of [[.28, .85, .219], [.555, .596, .087]]) {
        const star = new T.OctahedronGeometry(r).scale(.76, 1.36, .72);
        y.part(star, ice, GLASS, [x, h, 0], [0, .39, -.22]);
    }

    // Star Current. Twin upswept banana wings fold back into rocket nozzles.
    y.label = 'FruitComet';
    for (const s of sides) {
        const wing = skin(t => [s * (.074 + .775 * t), .913 - .66 * sin(PI * .79 * t),
            -.43 * t], t => .009 + .193 * taper(t) * (1.33 - .69 * t));
        peel(wing);
        y.tube(sample(18, t => wing(.08 + t * .84, 1.31)), .024, violet, TRIM);
        y.disc([s * .44, .236, -.045], .157, .141, violet, TRIM);
        y.disc([s * .44, .236, .036], .122, .036, ice, GLASS);
        y.ring([s * .44, .236, .052], .13, .022);
        y.part(new T.ConeGeometry(.144, .59, 20), pink, TRIM, [s * .498, .506, -.179],
            [0, 0, -s * .536]);
    }
    oval([0, .756, 0], [.231, .646, .226], 0xe9edff);
    oval([0, .814, .113], [.207, .361, .175], 0x252076, GLASS);
    oval([0, .857, .151], [.162, .267, .157], ice, GLASS);
    y.disc([0, .25, 0], .165, .114, violet, TRIM, 0);
    y.disc([0, .169, 0], .134, .059, ice, GLASS, 0);
}
