#version 330
#extension GL_ARB_separate_shader_objects : require

// Specter Skybox: a 360 degree equirectangular picture looked up by view direction. ModelOffset.x turns it (radians),
// ModelOffset.y is time in seconds, ModelOffset.z the animation strength, ColorModulator.rgb the brightness. Drawn on
// the far plane, so only sky pixels get it.
//
// Sampler1 is the sky's animation mask (same layout; 1x1 transparent = still):
//   R  clouds / mist / aurora drift with the wind (value = speed)
//   G  stars, sparkles, city windows twinkle
//   B  water ripples / heat shimmer, with glints
//   A  lights and glows pulse softly (moon halo, neon, fireflies)

#include <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec4 nearPoint;
layout(location = 1) in vec4 farPoint;

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

vec3 sky(vec2 uv) {
    // one level, no mipmaps: the picture is never shrunk on screen, and a mip pick would show a seam where u wraps
    return textureLod(Sampler0, uv, 0.0).rgb;
}

void main() {
    vec3 d = normalize(farPoint.xyz / farPoint.w - nearPoint.xyz / nearPoint.w);
    // north (-z) is the middle of the picture; turning right (east) moves right across it
    float phi = atan(d.x, -d.z) + ModelOffset.x;
    float u = fract(phi * 0.15915494 + 0.5);
    float v = 0.5 - asin(clamp(d.y, -1.0, 1.0)) * 0.31830989;
    vec2 uv = vec2(u, v);

    float t = ModelOffset.y;
    float amount = ModelOffset.z;
    vec4 m = amount > 0.0 ? min(textureLod(Sampler1, uv, 0.0) * amount, vec4(2.0)) : vec4(0.0);
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 px = uv * size;

    // B: shimmer - a gentle wobble of the picture (ripples on water, heat over sand)
    vec2 wob = vec2(0.0);
    if (m.b > 0.002) {
        float a = sin(px.y * 0.21 + t * 1.6 + sin(px.x * 0.013 + t * 0.5) * 2.5);
        float b = sin(px.x * 0.045 - t * 2.1 + px.y * 0.07);
        wob = m.b * vec2(b * 1.1, a * 0.8) / size;
    }

    // R: drift - two phases of a flow map cross-faded, so clouds slide a few pixels and loop without a jump
    vec3 c;
    if (m.r > 0.002) {
        const float PERIOD = 30.0;
        float p0 = fract(t / PERIOD);
        float p1 = fract(t / PERIOD + 0.5);
        vec2 flow = vec2(m.r * 14.0, 0.0) / size; // pixels per period at full strength
        vec3 c0 = sky(uv + wob - flow * (p0 - 0.5));
        vec3 c1 = sky(uv + wob - flow * (p1 - 0.5));
        c = mix(c0, c1, abs(2.0 * p0 - 1.0));
    } else {
        c = sky(uv + wob);
    }

    // B: glints - small bright flecks that flash on and off
    if (m.b > 0.002) {
        vec2 cell = floor(px / 5.0);
        float h = hash(cell);
        float flash = pow(max(0.0, sin(t * (1.3 + h * 2.0) + h * 40.0)), 24.0);
        c += c * m.b * 0.35 * flash * step(0.82, h);
    }

    // G: twinkle - every few-pixel cell its own speed and phase
    if (m.g > 0.002) {
        vec2 cell = floor(px / 6.0);
        float h = hash(cell);
        float tw = 0.5 + 0.5 * sin(t * (1.2 + h * 3.5) + h * 6.2831);
        tw *= 0.6 + 0.4 * sin(t * (0.37 + h) + h * 17.0);
        c *= 1.0 + m.g * (tw - 0.35) * 0.9;
    }

    // A: glow pulse - slow breathing, neighbouring lights out of step
    if (m.a > 0.002) {
        float ph = vnoise(px / 180.0) * 6.2831;
        float pulse = 0.5 + 0.5 * sin(t * 1.1 + ph);
        c *= 1.0 + m.a * (pulse - 0.4) * 0.3;
    }

    fragColor = vec4(c * ColorModulator.rgb, 1.0);
}
