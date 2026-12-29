#import "Common/ShaderLib/GLSLCompat.glsllib"
uniform samplerCube m_Texture;
uniform vec3 g_CameraPosition;
uniform vec4 m_Climate;
uniform vec2 m_Orbit;
varying vec3 direction;
varying vec3 ray;

float hash(vec2 p) {
    vec3 v = fract(vec3(p.xyx) * vec3(.1031,.11369,.13787));
    v += dot(v, v.yzx + 33.33);
    return fract((v.x + v.y) * v.z);
}

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(cell),hash(cell+vec2(1,0)),f.x),
               mix(hash(cell+vec2(0,1)),hash(cell+vec2(1,1)),f.x),f.y);
}

float dust(vec2 p) {
    return .54 * noise(p) + .27 * noise(2.07*p) + .13 * noise(4.1*p) + .06 * noise(9.2*p);
}

vec3 stars(vec2 p, float count) {
    vec2 grid = p * count;
    vec2 cell = floor(grid);
    float h = hash(cell);
    vec2 offset = vec2(hash(cell + 78.9),hash(cell + 3.17));
    float d = length(fract(grid) - .18 - .64 * offset);
    float shine = (1.0-smoothstep(.0,.121,d)) + .065 * (1.0-smoothstep(.0,.33,d));
    return step(.80,h) * shine * (h*h) * mix(vec3(.47,.73,1.0), vec3(1,.84,.69),offset.x);
}

// Ray-facing sphere, atmosphere and inclined rings. The far arc is occluded by the planet.
vec3 planet(vec3 bg, vec2 q, float gas) {
    vec2 p = mat2(.96,-.28,.28,.96) * q;
    float r = length(p);
    vec3 air = mix(vec3(.08,.51,1.0), vec3(.99,.44,.22), gas);
    bg += .27 * air * exp(-16.0 * abs(r-1.0));
    if (r < 1.0) {
        vec3 n = vec3(p, sqrt(1.0-r*r));
        float sun = max(dot(n,normalize(vec3(-.75,.41,.31))),0.0);
        float clouds = dust(9.0 * n.xy + 2.8 * n.z);
        vec3 ocean = mix(vec3(.011,.09,.43), vec3(.16,.42,.21), smoothstep(.49,.54,clouds));
        ocean = mix(ocean,vec3(1),smoothstep(.59,.72,dust(p*17.0 + n.z*5.0)));
        float band = .42 + .17*sin(p.y*26.0 + 2.2*clouds) + .11*cos(81.0*p.y + clouds*4.0) + .42*clouds;
        vec3 stripes = mix(vec3(.35,.063,.029),vec3(1,.81,.47),band);
        bg = mix(ocean,stripes,gas) * (.045 + sun) + air * pow(1.0-n.z, 3.0);
    }
    float d = length(vec2(p.x,p.y*5.2));
    if (gas > .5 && (r>1.0 || p.y<0.0) && d>1.26 && d<2.1) {
        float a = (.5 + .21*sin(d*67.0) + .08*sin(d*245.0)) * smoothstep(.01,.048,abs(d-1.74));
        bg = mix(bg,vec3(1.0,.73,.49),a);
    }
    return bg;
}

void main() {
    vec3 d = normalize(ray);
    vec3 sky = textureCube(m_Texture, normalize(direction)).rgb;
    float grey = dot(sky,vec3(.21,.72,.07));
    sky = mix(sky, vec3(.49,.68,.85) * (.56 + .48*grey), m_Climate.x);
    sky = mix(sky, vec3(.12,.19,.28) * (.54 + .64*grey), m_Climate.y);
    sky = mix(sky, vec3(.86,.274,.087) * (.24 + .49*grey), m_Climate.z);
    if (m_Orbit.x > 0.0) {
        vec2 p = d.xy / max(.45,-d.z);
        float cloud = dust(4.0*p + 1.6*dust(8.0*p));
        float nebula = exp(-4.3*abs(p.y - .38*p.x + cloud*.64 - .47));
        vec3 night = vec3(.002,.003,.022) + nebula * cloud * cloud *
            mix(vec3(.084,.50,.92),vec3(.74,.084,.87),smoothstep(.29,.64,cloud));
        night += stars(p,80.0) + stars(p,169.0) * .78 + stars(p,34.0);
        if (d.z < -.48) {
            night = planet(night,(p-vec2(-.26 + .13*m_Orbit.y,.144)) / (.147-.09*m_Orbit.y),0.0);
            night = planet(night,(p-vec2(.92 - .69*m_Orbit.y,.163)) / .148,1.0);
        }
        // Below the orbital course, trace a luminous band through the star field.
        if (d.y < -.013 && m_Orbit.y > .0) {
            vec3 q = g_CameraPosition - d * ((g_CameraPosition.y + 1.35) / d.y);
            float offset = q.x - 17.0 * cos(q.z * .02575076);
            float width = abs(offset) / 18.0;
            float strand = offset + 1.6 * sin(q.z * .1 + offset * .43);
            float filaments = pow(abs(sin(strand * 2.45 + .54 * cos(q.z * .37))), 16.0);
            float rim = exp(-12.0 * abs(width - .96));
            float glow = (.085 + .12 * filaments) * (1.0 - smoothstep(.83, 1.2, width));
            vec3 light = mix(vec3(.12,.77,1), vec3(.75,.066,1), .5 + .5 * sin(strand));
            night += (glow * light + vec3(.11,.7,1) * rim) * smoothstep(.015,.10,-d.y) * m_Orbit.y;
        }
        sky = mix(sky,night,m_Orbit.x);
    }
    gl_FragColor = vec4(sky,1.0);
}
