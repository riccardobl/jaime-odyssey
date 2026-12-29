// Named rigid parts, authored in boat space or relative to Jaime's Head joint.
// The entire kit shares one set of surface maps.
import * as T from 'three';

const {cos, sin, PI} = Math;
const sides = [-1, 1];
const black = 0x121624, gold = 0xf3b754, silver = 0xd3e2ef, cream = 0xfff0cc;
const red = 0xb31632, orange = 0xfa5026, blue = 0x216d98, aqua = 0x42ebff;
const path = (n, fn) => Array.from({length: n + 1}, (_, i) => fn(i / n));
const suffix = side => side < 0 ? 'Port' : 'Starboard';

export function buildKit(y, {STEEL, WOOD, HIDE, CANVAS, RUBBER, TRIM, GLASS}) {
    // A cork lifering with four lashings and an outer grab line.
    y.label = 'Rescue';
    const center = [0, .635, 1.68];
    y.part(new T.TorusGeometry(.309, .087, 16, 56), orange, RUBBER, center, [PI / 2, 0, 0]);
    y.ring(center, .423, .012, cream, PI / 2);
    for (let i = 0; i < 4; i++) {
        const a = i * PI / 2 + PI / 4;
        const tape = new T.TorusGeometry(.309, .091, 16, 9, .38).rotateZ(a - .19);
        y.part(tape, cream, CANVAS, center, [PI / 2, 0, 0]);
        y.tube([.37, .426].map(r => [cos(a) * r, .637, 1.68 + sin(a) * r]), .019, cream, CANVAS);
    }

    // Lacquered gondola sides, brass rubbing strakes and red velvet bolsters.
    for (const side of sides) {
        y.label = 'Gunwale' + suffix(side);
        const rail = t => side * (.072 + 1.077 * (1 - (1 - t) ** 3.2) - .167 * t ** 4);
        const line = (t, h) => [rail(t), .55 + .22 * (1 - t) ** 3 + h, -2.72 + 4.84 * t];
        y.panel(50, 14, (t, v) => {
            const p = line(t, .11 - .61 * v);
            p[0] += side * (.02 - .079 * v * v);
            return p;
        }, black, WOOD, side > 0);
        for (const h of [.11, .047, -.32]) {
            y.tube(path(24, t => line(t, h)), h === .11 ? .033 : .016, gold);
        }
        y.tube(path(18, t => line(.45 + .51 * t, .135)), .049, red, HIDE);
        for (let i = 0; i < 10; i++) {
            const a = line(.17 + i * .085, -.05);
            y.part(new T.SphereGeometry(.027, 9, 6), gold, STEEL, a);
        }
    }
    // A swept stern with a raised, gilded curl. Keep the driver's silhouette clear.
    y.label = 'Coda';
    const tail = (t, side, v) => {
        const width = .983 * (1 - t) ** 1.42 + .026;
        const top = .65 - .28 * sin(t * PI) + .53 * t ** 4;
        return [side * width * (1 - .34 * v), top - v * (.69 - .52 * t), 2.08 + 1.49 * t + .17 * v * (1 - t)];
    };
    for (const side of sides) {
        y.panel(42, 12, (u, v) => tail(u, side, v), black, WOOD, side < 0);
        y.panel(42, 8, (u, v) => {
            const p = tail(u, side, 0);
            p[0] *= v;
            p[1] += .059 * (1 - v * v);
            return p;
        }, 0x401c23, WOOD, side < 0);
        for (const v of [0, .18, .83]) y.tube(path(21, t => tail(t, side, v)), .019, gold);
        y.tube(path(12, t => {
            const p = tail(.62 * t, side, 0);
            return [.66 * p[0], p[1] + .043 + .049 * sin(t * PI), p[2]];
        }), .024, gold);
    }
    y.tube([[0, .57, 2.09], [0, .67, 2.35], [0, .48, 2.86], [0, .59, 3.2],
        [0, 1.08, 3.54], [0, 1.25, 3.55], [0, 1.3, 3.45], [0, 1.22, 3.41]], .043, gold);
    y.box([0, .655, 1.947], [1.32, .19, .29], red, HIDE, .09);
    y.label = 'Ferro';
    y.tube([[0, .45, -2.6], [0, .55, -2.92], [0, 1.19, -3.02], [0, 1.55, -3.21]], .054, silver);
    for (let i = 0; i < 6; i++) {
        y.box([0, .59 + .088 * i, -3.04 - .014 * i], [.072, .051, .32], silver, STEEL, .017);
    }
    y.panel(24, 6, (t, v) => [0, 1.26 + .41 * sin(t * PI * .62) - .22 * v * t,
        -3.02 - .41 * t + v * .33 * t], silver, STEEL);
    y.label = 'Oar';
    y.tube([[1.03, .61, 1.18], [1.17, 1, 1.29], [1.33, 1.04, 1.34]], .045, gold);
    y.tube([[.97, 1.19, .83], [1.34, .94, 1.38], [2.4, .11, 3.22]], .038, 0xc37934, WOOD);
    y.box([2.4, .135, 3.19], [.249, .054, .82], 0xc37934, WOOD, .024, [.37, .53, -.13]);
    y.label = 'Boater';
    y.disc([0, .505, 0], .371, .022, 0xe7bd6e, CANVAS, 0);
    y.disc([0, .561, 0], .226, .12, 0xeac57a, CANVAS, 0);
    y.disc([0, .544, 0], .231, .057, red, HIDE, 0);
    y.ring([0, .51, 0], .367, .009, 0xb07d39, PI / 2);
    for (const side of sides) y.box([side * .055, .524, .3], [.059, .012, .251], red, HIDE, 0, [.13, side * .28, 0]);

    // Ice runners, illuminated city rails and salvaged steel armour.
    for (const side of sides) {
        const tag = suffix(side);
        y.label = 'Ski' + tag;
        for (const z of [-.57, 1.32]) {
            y.tube([[.91 * side, .39, z], [1.32 * side, .5, z], [1.53 * side, .17, z]], .062, silver);
            y.box([1.52 * side, .2, z], [.28, .13, .45], black, RUBBER, .047);
        }
        y.panel(50, 16, (u, v) => [side * (1.51 + .19 * cos(2 * PI * v)),
            .088 + .081 * sin(2 * PI * v) + .68 * (1 - u) ** 9 + .13 * u ** 7, -2.11 + 4.5 * u], red, TRIM);
        y.tube(path(24, u => [side * 1.702, .088 + .68 * (1 - u) ** 9 + .13 * u ** 7, -2.11 + 4.5 * u]), .019, cream);
        for (const [height, z] of [[.768, -2.11], [.218, 2.39]]) {
            y.part(new T.SphereGeometry(1, 24, 12).scale(.191, .082, .049),
                red, TRIM, [side * 1.51, height, z]);
        }
        y.label = 'City' + tag;
        for (const z of [1.13, 1.72]) {
            y.tube([[side * .95, .51, z], [side * 1.21, .71, z], [side * 1.19, .91, z]], .04, silver);
        }
        y.box([side * 1.19, .88, 1.3], [.24, .24, 1.51], black, STEEL, .095);
        y.label = 'Neon' + tag;
        for (const h of [.837, .929]) y.tube([[side * 1.313, h, .74], [side * 1.313, h, 1.94],
            [side * 1.25, h, 2.058], [side * 1.082, h, 2.058]], .024, aqua, TRIM);
        y.label = 'Salvage' + tag;
        for (let i = 0; i < 5; i++) {
            const z = i * .55 - .83;
            y.box([side * 1.067, .41, z], [.17, .53, .532], i % 2 ? 0x5f432c : 0x574642, STEEL, .045);
            y.box([side * 1.158, .53, z], [.017, .071, .51], 0xe89428, TRIM);
            for (const t of [-1, 1]) y.disc([side * 1.1, .294, z + t * .252], .041, .16, gold);
        }
        y.box([side * .67, .448, 2.18], [.911, .44, .12], 0x3c3932, STEEL, .04);
        for (let i = 0; i < 4; i++) {
            y.box([side * (.35 + .207 * i), .449, 2.248], [.108, .38, .025], 0xfeae25, TRIM, 0, [0, 0, -.38]);
        }
    }

    // Swept delta wings with tapered engine nacelles, turbine vanes and ion cores.
    for (const side of sides) {
        const tag = suffix(side);
        y.label = 'Drive' + tag;
        const x = 1.48 * side;
        const section = (u, a) => {
            const r = .385 * (.06 + .94 * Math.sqrt(1 - (1 - u) ** 6)) * (1 - .16 * u ** 5);
            return [x + cos(a) * r, .619 + sin(a) * r, -1.62 + 3.78 * u];
        };
        y.panel(48, 36, (u, v) => section(u, 2 * PI * v), cream, TRIM, true);
        for (const a of [-.3, .65, 1.57, 2.49, 3.44]) {
            y.tube(path(18, t => section(.04 + .89 * t, a)), .016, blue);
        }
        for (const z of [-.67, .72, 1.54, 1.86]) {
            y.ring([x, .619, z], z < 1 ? .377 : .348, .035, z < 1 ? blue : black);
        }
        y.box([side * 1.04, .52, .43], [.58, .194, 2.71], 0x25445d, STEEL, .081);
        y.disc([x, .619, 2.098], .369, .392, black);
        for (let k = 0; k < 18; k++) {
            const a = 2 * PI * k / 18;
            y.box([x + .357 * cos(a), .619 + .357 * sin(a), 2.184], [.066, .108, .32],
                silver, STEEL, 0, [0, 0, a]);
        }
        y.ring([x, .619, 2.32], .309, .034, blue);
        y.disc([x, .619, 2.32], .29, .064, black);
        for (let k = 0; k < 4; k++) {
            y.box([x, .999, .8 + .137 * k], [.267, .036, .081], black, RUBBER, .015, [.2, 0, 0]);
        }
        y.label = 'Wing' + tag;
        const wing = (u, v) => [side * (1.69 + 1.28 * u),
            .54 + .156 * u + .56 * u ** 9, -.41 + 2.13 * u + v * (2.31 - 1.86 * u)];
        y.panel(36, 16, (u, v) => {
            const p = wing(u, v);
            p[1] += .092 * sin(PI * v);
            return p;
        }, cream, TRIM, side > 0);
        for (const t of [0, 1]) y.tube(path(18, u => wing(u, t)), .052, blue);
        y.panel(8, 8, (s, v) => {
            const p = wing(.59 + .106 * s, v);
            p[1] += .094 * sin(PI * v) + .008;
            return p;
        }, orange, TRIM, side > 0);
        y.tube([wing(1, 0), wing(1, 1)], .073, black);
        y.label = 'Ion' + tag;
        y.disc([x, .619, 2.369], .139, .029, aqua, TRIM);
        for (const r of [.194, .258]) y.ring([x, .619, 2.37], r, .019, aqua);
        y.tube([[x, 1.01, -.28], [x, 1.01, .53]], .029, aqua, TRIM);
    }
    // A pressure helmet in Head-joint units. The visor has a separate transparent pass.
    y.label = 'Helmet';
    const centerY = .282;
    const bubble = (r, a, b) => [r * cos(a) * sin(b), centerY + r * sin(a) * sin(b), r * cos(b)];
    y.panel(48, 26, (u, v) => bubble(.339, u * 2 * PI, .002 + v * 1.53), cream, TRIM, true);
    y.ring([0, centerY, .013], .34, .018, gold);
    y.ring([0, centerY, .043], .34, .012, black);
    for (const side of sides) {
        for (const [r, d, offset, c] of [[.132, .064, .33, blue], [.103, .077, .343, cream], [.056, .04, .38, gold]]) {
            y.part(new T.CylinderGeometry(r, r, d, 24), c, STEEL, [side * offset, centerY, .038], [0, 0, PI / 2]);
        }
        y.tube(path(12, t => bubble(.342, PI / 2 + side * .24, t * 1.54)), .012, orange);
    }
    y.box([0, centerY, .339], [.226, .11, .047], blue, TRIM, .018);
    for (const side of sides) y.box([side * .055, centerY, .367], [.07, .032, .014], aqua, TRIM, .006);
    y.label = 'Visor';
    y.panel(48, 24, (u, v) => bubble(.336, u * PI * 2, 1.53 + v * (PI - 1.532)), 0x6bbfee, GLASS, true);
    return y;
}
