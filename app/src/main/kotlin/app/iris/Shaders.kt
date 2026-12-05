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
in vec2 vP;
out vec4 o;
vec3 cam(vec2 p) { return texture(uCam, (uTex * uFrame * vec4(p, 0.0, 1.0)).xy).rgb; }
void main() {
    // Box-filter each low-res pixel from four sub-samples so decimating the camera image does not alias.
    vec2 q = 0.25 / uLowSize;
    o = vec4((cam(vP + q) + cam(vP - q) + cam(vP + vec2(q.x, -q.y)) + cam(vP + vec2(-q.x, q.y))) * 0.25, 1.0);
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
uniform vec2 uWeave;
uniform float uLutSize;
uniform float uTime;
uniform float uGrainSize;
uniform float uGrainStrength;
uniform float uVig;
uniform float uFlicker;
uniform float uHal;
uniform vec4 uLeak;
uniform float uDust;
uniform float uDustSeed;
in vec2 vP;
out vec4 o;
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}
// Upsample the low-res film image with a small tent so its pixels do not show as blocks.
vec3 film(vec2 p) {
    vec2 t = 0.5 / uLowSize;
    return (textureLod(uLow, p + t, 0.0).rgb + textureLod(uLow, p - t, 0.0).rgb
        + textureLod(uLow, p + vec2(t.x, -t.y), 0.0).rgb + textureLod(uLow, p + vec2(-t.x, t.y), 0.0).rgb) * 0.25;
}
// Highlight glow from a blurry mip of the low-res image: luminance threshold with a soft knee.
float glowAt(vec2 p) {
    return smoothstep(0.55, 0.95, dot(textureLod(uLow, p, 2.0).rgb, vec3(0.299, 0.587, 0.114)));
}
void main() {
    vec2 p = vP + uWeave;
    vec3 c = film(p);
    float glow = (glowAt(p + vec2(0.05, 0.04)) + glowAt(p + vec2(-0.05, 0.04))
        + glowAt(p + vec2(0.05, -0.04)) + glowAt(p + vec2(-0.05, -0.04))) * 0.25;
    c = texture(uLut, clamp(c, 0.0, 1.0) * ((uLutSize - 1.0) / uLutSize) + 0.5 / uLutSize).rgb;
    c += glow * 0.6 * uHal * vec3(1.0, 0.32, 0.08);
    vec2 d = vP - 0.5;
    c *= (1.0 - uVig * smoothstep(0.35, 0.8, length(d))) * uFlicker;
    float lg = smoothstep(0.0, 0.8, dot(d, uLeak.xy) + 0.1);
    c += mix(vec3(1.0, 0.45, 0.1), vec3(1.0, 0.12, 0.06), uLeak.w) * lg * lg * uLeak.z;
    vec2 cell = floor(vP * vec2(24.0, 18.0));
    vec2 cp = fract(vP * vec2(24.0, 18.0));
    float dh = hash(cell + uDustSeed);
    vec2 spot = 0.25 + 0.5 * vec2(hash(cell + uDustSeed + 7.0), hash(cell + uDustSeed + 13.0));
    float speck = step(dh, 0.012 * uDust) * (1.0 - smoothstep(0.04, 0.1, length((cp - spot) * vec2(1.0, 1.33))));
    c = mix(c, vec3(step(0.5, hash(cell + uDustSeed + 19.0))), speck * 0.7);
    for (int k = 0; k < 2; k++) {
        float sx = hash(vec2(float(k), uDustSeed));
        float sy = hash(vec2(float(k) + 5.0, uDustSeed));
        float on = step(hash(vec2(float(k) + 9.0, uDustSeed)), 0.25 * uDust) * step(vP.y, sy + 0.5) * step(sy - 0.3, vP.y);
        c += on * 0.35 * (1.0 - smoothstep(0.0005, 0.0015, abs(vP.x - sx)));
    }
    float g = hash(gl_FragCoord.xy / uGrainSize + uTime * 61.0) - 0.5;
    c += g * uGrainStrength * (1.0 - abs(dot(c, vec3(0.333)) - 0.5));
    o = vec4(c, 1.0);
}"""
