package app.iris

/** Pass 1: camera frame (rotated and cropped to the 4:3 output frame) into the low-resolution film image. */
internal const val VERTEX_LOW = """#version 300 es
out vec2 vP;
const vec2 P[4] = vec2[](vec2(-1,-1), vec2(1,-1), vec2(-1,1), vec2(1,1));
void main() {
    vec2 p = P[gl_VertexID];
    vP = p * 0.5 + 0.5;
    gl_Position = vec4(p, 0, 1);
}"""

internal const val FRAGMENT_LOW = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
uniform samplerExternalOES uCam;
uniform mat4 uTex;
uniform mat4 uFrame;
uniform vec2 uLowSize;
uniform float uLogInput;
in vec2 vP;
out vec4 o;
uniform float uLinear;
"""+LOG_DECODE+"""// Camera output to scene-linear: log curve inverse, or the sRGB-ish gamma 2.2.
vec3 cam(vec2 p) {
    vec3 v = texture(uCam, (uTex * uFrame * vec4(p, 0.0, 1.0)).xy).rgb;
    return uLogInput > 0.5 ? logDecode(v) : pow(v, vec3(2.2));
}
void main() {
    // Box-filter each low-res pixel from four sub-samples so decimating the camera image does not alias.
    vec2 q = 0.25 / uLowSize;
    vec3 lin = (cam(vP + q) + cam(vP - q) + cam(vP + vec2(q.x, -q.y)) + cam(vP + vec2(-q.x, q.y))) * 0.25;
    // lowTex holds scene-linear light (the 8-bit fallback holds display values instead) and, in alpha, log2 luminance over [-12, 2] scaled to 0..1.
    float y = dot(lin, vec3(0.2126, 0.7152, 0.0722));
    o = vec4(uLinear > 0.5 ? lin : pow(max(lin, 0.0), vec3(1.0 / 2.2)), (log2(max(y, exp2(-12.0))) + 12.0) / 14.0);
}"""

/** Metering pass: mean luminance of each cell of a 4x3 grid, from a blurry mip of the low-res camera image. */
internal const val FRAGMENT_METER = """#version 300 es
precision highp float;
uniform sampler2D uLow;
in vec2 vP;
out vec4 o;
"""+ENCODE+"""void main() {
    // Display-encoded luma of the blurry mip, so the exposure target (encoded 18% grey) is the same for either lowTex format.
    o = vec4(vec3(enc(dot(textureLod(uLow, vP, 5.0).rgb, vec3(0.299, 0.587, 0.114)))), 1.0);
}"""

internal const val VERTEX = """#version 300 es
out vec2 vP;
const vec2 P[4] = vec2[](vec2(-1,-1), vec2(1,-1), vec2(-1,1), vec2(1,1));
void main() {
    vec2 p = P[gl_VertexID];
    vP = p * 0.5 + 0.5;
    gl_Position = vec4(p, 0, 1);
}"""

internal const val FRAGMENT = """#version 300 es
precision highp float;
uniform sampler2D uLow;
uniform highp sampler3D uLut;
uniform vec2 uLowSize;
"""+ENCODE+LOG_EXPOSURE+"""uniform vec2 uWeave;
uniform float uLutSize;
uniform sampler2D uGrain;
uniform vec3 uGrainK;
uniform vec4 uGrainFx;
uniform float uVig;
uniform float uFlicker;
uniform float uFade;
uniform float uGate;
uniform float uGain;
uniform float uSplit;
uniform float uFringe;
uniform vec4 uDrift;
uniform vec4 uLeak;
uniform float uDust;
uniform float uDustSeed;
uniform float uTilt;
uniform float uNegative;
uniform vec3 uHalK;
uniform vec3 uHalSigma;
uniform vec2 uAdj;
uniform vec4 uFlare;
uniform vec3 uFog;
uniform vec4 uHair[2];
uniform float uHairOn;
uniform sampler2D uMark;
uniform vec3 uMarkK;
uniform vec4 uHole;
uniform vec3 uRim;
in vec2 vP;
out vec4 o;
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}
// Signed distance to a rounded box of half-size b and corner radius r.
float sdBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}
// Faded print: soft highlight rolloff, slight desaturation, warm cast and milky lifted blacks, all scaled by f.
vec3 fade(vec3 c, float f) {
    vec3 hi = max(c - 0.6, 0.0);
    c = c - hi + mix(hi, 0.4 * tanh(hi / 0.4), f * 0.8);
    c = mix(vec3(dot(c, vec3(0.299, 0.587, 0.114))), c, 1.0 - 0.18 * f);
    c *= mix(vec3(1.0), vec3(1.06, 1.0, 0.88), f);
    vec3 lift = f * vec3(0.075, 0.065, 0.055);
    c = lift + c * (1.0 - lift);
    // Split tone in the shadows only: a slight push toward blue/purple.
    return c + (1.0 - smoothstep(0.0, 0.4, dot(c, vec3(0.299, 0.587, 0.114)))) * f * vec3(0.012, 0.0, 0.04);
}
// Film gate, attached to the (weaving) image at [gv]: slightly tilted, crisp frame window with a slightly bulging edge,
// small dark burrs in the corners, thin frame lines with slivers of the adjacent
// frames above and below (the film stage has already processed them: [c] there is the neighbouring frame), and a left sprocket hole (sized and
// placed per format) with an uneven two-tone rim of light in the stock's colour [uRim]; [px] is the output pixel height.
vec2 gatePos(vec2 gv) {
    vec2 p = (gv - 0.5) * vec2(1.3333, 1.0);
    return vec2(cos(uTilt) * p.x - sin(uTilt) * p.y, sin(uTilt) * p.x + cos(uTilt) * p.y);
}
// 1 where the picture of the adjacent frame above or below shows past the dark frame line, at gate position [p].
float sliverBand(vec2 p) {
    float sy = abs(p.y) + (vnoise(vec2(p.x * 25.0, 3.0)) - 0.5) * 0.006;
    return smoothstep(0.446, 0.452, sy) * step(abs(p.x), 0.585);
}
// Domain-warped fBm of the flame tongues at [fa].
float flameField(vec2 fa) {
    fa.x += (vnoise(fa * 0.5 + vec2(3.0, 0.0)) - 0.5) * 3.0;
    return 0.5 * vnoise(fa) + 0.3 * vnoise(fa * 2.0) + 0.2 * vnoise(fa * 4.0);
}
vec3 gate(vec3 c, vec2 gv, float px) {
    vec2 p = gatePos(gv);
    float rough = (vnoise(p * 18.0) - 0.5) * 0.004;
    float bulge = smoothstep(0.0, 0.4, p.x) * 0.014 * (1.0 - 4.0 * p.y * p.y);
    float sdw = sdBox(p - vec2(bulge, 0.0), vec2(0.585, 0.42), 0.012) + rough;
    float window = 1.0 - smoothstep(-0.75 * px, 0.75 * px, sdw);
    // Small crisp dark burr at each window corner: a thresholded noise blob, different per corner, static.
    vec2 cs = sign(p);
    vec2 cp = (p - cs * vec2(0.585, 0.42)) / 0.022;
    float burr = 0.65 * vnoise(cp * 2.5 + cs * 7.0) + 0.5 * (1.0 - length(cp)) - 0.45;
    window *= 1.0 - smoothstep(-0.75 * px, 0.75 * px, burr * 0.022);
    vec3 border = vec3(0.025, 0.018, 0.012);
    border = mix(border, c, sliverBand(p));
    float sg = sign(p.y);
    float hy = sg * uHole.y;
    vec2 q = p - vec2(uHole.x, 0.0) - vec2(0.0, hy);
    // Slightly wobbly outline and a different corner radius per corner.
    float sh = sdBox(q, uHole.zw, uHole.w * (0.14 + 0.12 * hash(step(0.0, q) + vec2(hy * 17.0, 0.0)))) + (vnoise(q * 45.0 + vec2(hy * 340.0, 3.1)) - 0.5) * 1.6 * px;
    c = mix(border, c, window);
    // Light spilling round the hole (distances in 1803-px frame-height units): a hairline hot core, hottest on the picture side and its top
    // corner, plus ragged flame tongues licking outward (domain-warped fBm along the perimeter angle) that jump each frame with [uDustSeed] (80% seeded, 20% static, to calm the motion).
    // Exposure e runs through a ramp from dark red fringe via orange to a warm white core; bottom edge redder; mono stays neutral.
    vec2 n = q / uHole.zw;
    float chroma = (max(uRim.r, max(uRim.g, uRim.b)) - min(uRim.r, min(uRim.g, uRim.b))) / max(uRim.r, max(uRim.g, uRim.b));
    float hot = smoothstep(0.0, 0.9, n.x);
    float spot = smoothstep(0.5, 0.95, n.x) * smoothstep(0.5, 0.95, n.y);
    float d = max(sh, 0.0) * 1803.0;
    float ang = atan(n.y, n.x);
    vec2 off = vec2(hash(vec2(uDustSeed, 61.0)), hash(vec2(uDustSeed, 62.0))) * 100.0;
    vec2 fa = vec2(ang * 30.0 + hy * 500.0, d * 0.08);
    float fl = mix(flameField(fa + off), flameField(fa), 0.2);
    float reach = (6.0 + 13.0 * hot + 8.0 * spot) * mix(0.3, 1.3, smoothstep(0.35, 0.75, mix(vnoise(vec2(ang * 5.0, hy * 300.0) + off), vnoise(vec2(ang * 5.0, hy * 300.0)), 0.2)));
    float tongue = clamp(1.0 - d / (reach * (0.3 + 1.4 * fl * fl)), 0.0, 1.0);
    float e = ((1.5 + 5.0 * hot + 2.5 * spot) * exp(-d / mix(1.0, 2.0, hot)) + (1.4 + 1.2 * hot + 0.8 * spot) * tongue * tongue)
        * mix(0.4, 1.0, smoothstep(0.3, 0.65, vnoise(q * 9.0 + vec2(hy * 290.0, 9.0)))) * max(uRim.r, max(uRim.g, uRim.b)) / 0.9;
    vec3 yellow = mix(uRim, min(uRim * vec3(1.0, 1.6, 2.2), 1.0), chroma);
    vec3 rim = mix(mix(uRim * 0.55, yellow, smoothstep(0.15, 0.7, e)), mix(vec3(1.0), vec3(1.0, 0.95, 0.75), min(chroma / 0.8, 1.0)), smoothstep(1.2, 2.6, e));
    rim *= mix(vec3(1.0), mix(vec3(1.0, 0.7, 0.35), vec3(1.0, 0.9, 0.7), n.y * 0.5 + 0.5), chroma * (1.0 - hot));
    rim = mix(mix(uRim * 0.3, vec3(0.33, 0.08, 0.0), chroma), rim, smoothstep(0.3, 1.2, d));
    c = mix(c, vec3(0.0, 0.004, 0.04), 1.0 - smoothstep(-0.5 * px, 0.5 * px, sh));
    return c + rim * smoothstep(0.02, 0.35, e) * smoothstep(-0.5 * px, 0.5 * px, sh);
}
vec4 lowAt(vec2 p, float lod) {
    vec4 v = textureLod(uLow, p, lod);
    return vec4(uLinear > 0.5 ? v.rgb : pow(v.rgb, vec3(2.2)), v.a);
}
// Upsample the low-res film image (scene-linear rgb, log luminance in alpha) with a small tent so its pixels do not show as blocks.
vec4 film(vec2 p) {
    vec2 t = 0.5 / uLowSize;
    return (lowAt(p + t, 0.0) + lowAt(p - t, 0.0) + lowAt(p + vec2(t.x, -t.y), 0.0) + lowAt(p + vec2(-t.x, t.y), 0.0)) * 0.25;
}
// Gaussian of the low-res film image (rgb and alpha), sigma in low-res texels: four diagonal taps 0.6 sigma out per axis, each from the mip
// whose blur (about 0.6 * 2^lod texels) supplies the remaining 0.8 sigma.
vec4 gauss(vec2 p, float sigma) {
    float lod = log2(max(0.8 * sigma, 0.6) / 0.6);
    vec2 r = 0.6 * sigma / uLowSize;
    vec4 h = vec4(0.0);
    for (int k = 0; k < 4; k++) h += lowAt(p + vec2(k < 2 ? -1.0 : 1.0, k % 2 == 0 ? -1.0 : 1.0) * r, lod);
    return h * 0.25;
}
// Per-channel Gaussian of scene-linear light, sigma uHalSigma (low-res texels).
vec3 halo(vec2 p) {
    return vec3(gauss(p, uHalSigma.r).r, gauss(p, uHalSigma.g).g, gauss(p, uHalSigma.b).b);
}
// A soft disc with a slightly brighter rim, radius r (in height units) at ctr.
float disc(vec2 ctr, float r) {
    float d = length((vP - ctr) * vec2(1.3333, 1.0));
    return smoothstep(r, r * 0.6, d) * 0.5 + (1.0 - smoothstep(0.0, r * 0.12, abs(d - r * 0.8))) * 0.5;
}
// Lens flare: purple and green ghosts of the brightest region, mirrored through the frame centre.
vec3 ghosts() {
    vec2 b = uFlare.xy;
    return (disc(vec2(1.0) - b, 0.1) * vec3(0.6, 0.25, 0.9) + disc(0.5 - (b - 0.5) * 0.45, 0.06) * vec3(0.2, 0.9, 0.4)) * (uFlare.z * uFlare.w * 0.1);
}
float lum(vec2 p) { return enc(dot(textureLod(uLow, p, 0.0).rgb, vec3(0.299, 0.587, 0.114))); }
// Split-image offset from the centre's sharpness: local contrast at the low-res pixel scale at four points near the centre.
// Sharp centre -> large contrast -> offset 0 (the halves line up).
float splitOffset() {
    vec2 t = 1.0 / uLowSize;
    float g = 0.0;
    for (int k = 0; k < 4; k++) {
        vec2 q = vec2(0.5) + 0.03 * vec2(k < 2 ? -1.0 : 1.0, k % 2 == 0 ? -1.0 : 1.0);
        g += abs(lum(q + vec2(t.x, 0.0)) - lum(q)) + abs(lum(q + vec2(0.0, t.y)) - lum(q));
    }
    return 0.04 * (1.0 - smoothstep(0.0, 0.2, g));
}
// Soft hair profile: coverage at distance [d] from the hair's centreline at [s] (0..1 along it), about 4-5 px wide with a stronger core,
// slightly varying thickness and tapered ends.
float hairLine(float d, float s, float px) {
    float sigma = px * (1.0 + 0.2 * sin(s * 23.0 + uHair[1].y));
    return exp(-0.5 * d * d / (sigma * sigma)) * smoothstep(0.0, 0.1, s) * smoothstep(1.0, 0.9, s);
}
// Hair in the gate at film position [fp]: one lazy trochoid loop with a slow S bend, as a polyline of 32 segments; 0 far from it.
float gateHair(vec2 fp, float px) {
    vec2 hq = (fp - uHair[0].xy) * vec2(1.3333, 1.0);
    float len = uHair[0].w;
    float r = uHair[1].z;
    if (length(hq) > len + 2.0 * r + 0.06) return 0.0;
    vec2 hd = vec2(cos(uHair[0].z), sin(uHair[0].z));
    vec2 q = vec2(dot(hq, hd), dot(hq, vec2(-hd.y, hd.x)));
    float th = uHair[1].w * 6.2832;
    float v = len / th;
    float ph = uHair[1].y;
    float dist = 1e3;
    float at = 0.0;
    vec2 prev = vec2(0.0);
    for (int i = 1; i <= 32; i++) { // loops form when the radius exceeds the advance per radian
        float u = float(i) / 32.0;
        float t = u * th;
        vec2 cur = vec2(v * t - r * (sin(t + ph) - sin(ph)), r * (cos(ph) - cos(t + ph)) + 0.05 * (sin(2.5 * u + ph) - sin(ph)));
        vec2 e = cur - prev;
        float h = clamp(dot(q - prev, e) / dot(e, e), 0.0, 1.0);
        float d = length(q - prev - e * h);
        if (d < dist) { dist = d; at = u - (1.0 - h) / 32.0; }
        prev = cur;
    }
    return hairLine(dist, at, px);
}
void main() {
    vec2 p = vP + uWeave;
    float px = max(fwidth(vP.y), 1e-4);
    // Past the frame line the gate shows the next frame: shade those pixels from the picture one frame pitch away, so it gets the full film look.
    if (uGate > 0.5) {
        vec2 gp = gatePos(p);
        if (sliverBand(gp) > 0.0) p.y -= sign(gp.y) * 0.88;
    }
    // Split-image focusing aid (viewfinder only): a centre circle whose halves shift sideways by the focus error.
    vec2 sp = (vP - 0.5) * vec2(1.3333, 1.0);
    float sr = length(sp);
    vec2 so = vec2(0.0);
    if (uSplit > 0.5 && sr < 0.09) so.x = splitOffset() * (sp.y > 0.0 ? 1.0 : -1.0);
    // Lateral colour fringing: R and B shift in opposite directions, growing towards the frame edges (fringe in 960x720 pixels).
    vec2 fo = uFringe * (vP - 0.5) * 2.0 / vec2(960.0, 720.0);
    vec4 f = film(p + so);
    vec3 c = vec3(film(p + fo + so).r, f.g, film(p - fo + so).b);
    // In-camera light exposes the film, so it goes in before halation and grain. The factors and terms are tuned as display values; pow 2.2 maps them to linear light.
    vec2 d = vP - 0.5;
    // Vignette follows the 4:3 frame: rounded-rect falloff, centred slightly off so the corners are uneven.
    float vig = smoothstep(-0.35, 0.12, sdBox((d - vec2(0.03, -0.02)) * vec2(1.3333, 1.0), vec2(0.6667, 0.5), 0.12));
    // Uneven exposure: a brightness gradient across the frame plus an overall level, both wandering over seconds; uGain is the fade in/out (shutter closing).
    c *= pow(max((1.0 - uVig * 0.75 * vig) * uFlicker * (1.0 + uDrift.z * dot(d, uDrift.xy) * 2.0 + uDrift.w) * uGain, 0.0), 2.2);
    vec3 light = vec3(0.0); // flare ghosts, light leak and edge fog; each is skipped while its strength is 0
    if (uFlare.z * uFlare.w > 0.0) light += ghosts();
    if (uLeak.z > 0.0) {
        float lg = smoothstep(0.0, 0.8, dot(d, uLeak.xy) + 0.1);
        light += mix(vec3(1.0, 0.45, 0.1), vec3(1.0, 0.12, 0.06), uLeak.w) * lg * lg * uLeak.z;
    }
    if (uFog.z > 0.0) {
        float fg = smoothstep(0.2, 0.5, dot(d, uFog.xy));
        light += vec3(1.0, 0.32, 0.08) * fg * fg * uFog.z * 0.2;
    }
    if (uMarkK.z > 0.0) { // date-stamp watermark: orange LCD light from the mask uMark, anchored bottom-left inside the gate window (or frame) and moving with the weave
        vec2 mp = uGate > 0.5 ? gatePos(p) + vec2(0.585, 0.42) : (p - 0.5) * vec2(1.3333, 1.0) + vec2(0.6667, 0.5);
        vec2 mq = (mp - 0.03) / (uMarkK.xy * 0.0048); // 0.03 margin, 0.0048 frame heights per LCD cell
        if (all(greaterThanEqual(mq, vec2(0.0))) && all(lessThanEqual(mq, vec2(1.0))))
            light += vec3(1.0, 0.35, 0.08) * 0.9 * texture(uMark, vec2(mq.x, 1.0 - mq.y)).r;
    }
    c += pow(max(light, 0.0), vec3(2.2));
    // Adjacency (chemical sharpening) in log luminance: shift the exposure by D times the log difference from the local Gaussian, same on all channels.
    c *= exp2(clamp(uAdj.y * (f.a - gauss(p + so, uAdj.x).a) * 14.0, -0.5, 0.5));
    // Halation: each channel's blurred light added back in linear light, normalised so grey stays grey.
    c = (c + uHalK * halo(p + so)) / (1.0 + uHalK);
    // Hairs in the way of the light are exposure changes of about 6 stops after halation and before grain and the stock curve: negatives gain
    // light and print white, reversal stocks lose it and print the stock's black. Signed strength is light (+) or dark (-).
    float hairStops = 0.0;
    if (uHair[1].x != 0.0) hairStops += uHair[1].x * gateHair(vP + uWeave, px);
    if (uHairOn > 0.0 && hash(vec2(150.0, uDustSeed)) < 0.028 + 0.07 * uDust) { // an occasional short curved hair
        vec2 hq = (vP - vec2(hash(vec2(151.0, uDustSeed)), hash(vec2(152.0, uDustSeed)))) * vec2(1.3333, 1.0);
        float ha = hash(vec2(153.0, uDustSeed)) * 6.28;
        vec2 hd = vec2(cos(ha), sin(ha));
        float len = mix(0.04, 0.10, hash(vec2(154.0, uDustSeed)));
        float u = dot(hq, hd);
        float v = dot(hq, vec2(-hd.y, hd.x)) - (hash(vec2(155.0, uDustSeed)) - 0.5) * 6.0 * u * u;
        hairStops += (uNegative - 0.5) * 1.5 * hairLine(abs(v), u / len, px * 1.3) * step(0.0, u) * step(u, len);
    }
    c *= exp2(6.0 * hairStops);
    // Grain: filtered, layer-correlated Gaussian noise (decoded from the texture bytes) added in log exposure, fading out in the top stops.
    float gs = log2(max(dot(c, vec3(0.299, 0.587, 0.114)), exp2(-12.0)) / 0.18);
    vec2 gq = vP * vec2(960.0, 720.0) / uGrainK.x;
    vec3 g = (texture(uGrain, mat2(uGrainFx.z, uGrainFx.w, -uGrainFx.w, uGrainFx.z) * gq + uGrainFx.xy).rgb * 255.0 - 128.0) / 40.0;
    c *= exp2(uGrainK.y * (1.0 - smoothstep(1.5, 3.0, gs)) * (uGrainK.z > 0.5 ? g.ggg : g));
    c = texture(uLut, logExposure(c) * ((uLutSize - 1.0) / uLutSize) + 0.5 / uLutSize).rgb;
    c = fade(c, uFade);
    if (uDust > 0.0) for (int k = 0; k < 8; k++) { // dust: per-frame irregular specks, mostly dark
        float fk = float(k);
        vec2 pos = vec2(hash(vec2(fk, uDustSeed)), hash(vec2(fk + 20.0, uDustSeed)));
        float on = step(hash(vec2(fk + 40.0, uDustSeed)), min(0.5 * uDust, 0.083)); // capped so Super 8 has specks in about half of frames
        float rr = hash(vec2(fk + 60.0, uDustSeed));
        float r = mix(0.0015, 0.007, rr * rr);
        vec2 q = (vP - pos) * vec2(1.3333, 1.0);
        float ph = hash(vec2(fk + 80.0, uDustSeed)) * 6.28;
        float a = atan(q.y, q.x);
        float re = r * (1.0 + 0.35 * sin(a * 3.0 + ph) + 0.2 * sin(a * 5.0 + ph * 2.0));
        float light = step(mix(0.88, 0.12, uNegative), hash(vec2(fk + 100.0, uDustSeed)));
        c = mix(c, vec3(light), on * (1.0 - smoothstep(re * 0.7, re, length(q))) * mix(0.85, 0.5, light * (1.0 - uNegative)));
    }
    if (uGate > 0.5) c = gate(c, vP + uWeave, px);
    if (uSplit > 0.5) {
        float ring = 1.0 - smoothstep(0.0, px * 1.5, abs(sr - 0.09));
        float bar = (1.0 - smoothstep(0.0, px * 1.5, abs(sp.y))) * step(sr, 0.09);
        c = mix(c, vec3(1.0), max(ring, bar) * 0.8);
    }
    o = vec4(c, 1.0);
}"""
