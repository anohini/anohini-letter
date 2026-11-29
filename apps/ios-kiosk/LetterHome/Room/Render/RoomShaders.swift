/// The room's Metal shaders, compiled when the renderer starts (`makeLibrary(source:)`), so
/// the build needs no Metal toolchain. Ported from the Android kiosk's GL effects
/// (PhotoCompositeShaders.kt, WallFrameShaders.kt) with the same uniforms.
let roomShaderSource = #"""
#include <metal_stdlib>
using namespace metal;

// Ano's room on Metal: the two passes of the Android kiosk's GL effects
// (PhotoCompositeShaders.kt, WallFrameShaders.kt) with the same uniforms, and the room's
// wall, seam and dim around the video. Texture coordinates have y down (Metal), so a video
// pixel is uv * videoSize with no 1 - y flip. Everything is non-sRGB, as on Android.

struct RoomVertex {
    float2 position;
    float2 uv;
};

struct RoomVaryings {
    float4 position [[position]];
    float2 uv;
};

vertex RoomVaryings roomVertex(uint id [[vertex_id]], constant RoomVertex *vertices [[buffer(0)]]) {
    RoomVaryings out;
    out.position = float4(vertices[id].position, 0.0, 1.0);
    out.uv = vertices[id].uv;
    return out;
}

// MARK: - Pass 1: the photo composited into the print's grey picture area

struct CompositeUniforms {
    float3x3 homography;
    float4 photoCrop;
    float4 key;
    float2 videoSize;
    float2 keyRange;
    float2 quadSize;
    float2 texelSize;
    float growPx;
    float keyed;
    float alpha;
    float pad;
};

static float4 lessGrey(float4 fg, float2 offset, float3 key, texture2d<float> video, sampler s, float2 uv, float2 texel) {
    float3 c = video.sample(s, uv + offset * texel).rgb;
    float d = distance(c, key);
    return d > fg.a ? float4(c, d) : fg;
}

static float greyShare(float3 v, float3 key, texture2d<float> video, sampler s, float2 uv, constant CompositeUniforms &u) {
    float dist = distance(v, key);
    float share = 1.0 - smoothstep(u.keyRange.x, u.keyRange.y, dist);
    float4 fg = float4(v, dist);
    fg = lessGrey(fg, float2(-2.0, 0.0), key, video, s, uv, u.texelSize);
    fg = lessGrey(fg, float2(2.0, 0.0), key, video, s, uv, u.texelSize);
    fg = lessGrey(fg, float2(0.0, -2.0), key, video, s, uv, u.texelSize);
    fg = lessGrey(fg, float2(0.0, 2.0), key, video, s, uv, u.texelSize);
    fg = lessGrey(fg, float2(-2.0, -2.0), key, video, s, uv, u.texelSize);
    fg = lessGrey(fg, float2(2.0, -2.0), key, video, s, uv, u.texelSize);
    fg = lessGrey(fg, float2(-2.0, 2.0), key, video, s, uv, u.texelSize);
    fg = lessGrey(fg, float2(2.0, 2.0), key, video, s, uv, u.texelSize);
    if (fg.a > u.keyRange.y && dist > u.keyRange.x) {
        float3 dv = v - key;
        float3 df = fg.rgb - key;
        float a = clamp(dot(dv, df) / max(dot(df, df), 1e-6), 0.0, 1.0);
        float perp = length(dv - a * df);
        float mixed = 1.0 - a;
        share = max(share, mixed * smoothstep(0.05, 0.15, mixed) * (1.0 - smoothstep(u.keyRange.x, u.keyRange.y, perp)));
    }
    return share;
}

fragment float4 compositeFragment(
    RoomVaryings in [[stage_in]],
    texture2d<float> video [[texture(0)]],
    texture2d<float> photoTexture [[texture(1)]],
    sampler s [[sampler(0)]],
    constant CompositeUniforms &u [[buffer(0)]]
) {
    float4 v = video.sample(s, in.uv);
    if (u.alpha <= 0.0) {
        return v;
    }
    float2 px = in.uv * u.videoSize;
    float3 mapped = u.homography * float3(px, 1.0);
    if (mapped.z <= 0.0) {
        return v;
    }
    float2 uv = mapped.xy / mapped.z;
    float2 edgePx = min(uv, 1.0 - uv) * u.quadSize;
    float edge = min(edgePx.x, edgePx.y);
    float inside = smoothstep(-0.75, 0.75, edge + u.growPx);
    if (inside <= 0.0) {
        return v;
    }
    float2 photoUv = u.photoCrop.xy + clamp(uv, 0.0, 1.0) * u.photoCrop.zw;
    float3 photo = photoTexture.sample(s, photoUv).rgb;
    float3 keyed = v.rgb + greyShare(v.rgb, u.key.rgb, video, s, in.uv, u) * inside * u.alpha * (photo - u.key.rgb);
    float3 drawn = mix(v.rgb, photo, inside * u.alpha);
    return float4(clamp(mix(drawn, keyed, u.keyed), 0.0, 1.0), v.a);
}

// MARK: - Pass 2: the hung frame drawn over a clip without it, only where the bare wall shows

struct WallUniforms {
    float4 box;
    float4 photoQuad;
    float4 cover;
    float4 photoCrop;
    float4 photoTint;
    float2 videoSize;
    float2 match;
    float2 texelSize;
    float growPx;
    float on;
    float hasPhoto;
    float pad0;
    float pad1;
    float pad2;
};

static float insideRect(float2 p, float4 r) {
    return step(r.x, p.x) * step(p.x, r.z) * step(r.y, p.y) * step(p.y, r.w);
}

static float4 farther(float4 fg, float2 offset, float3 wall, texture2d<float> video, sampler s, float2 uv, float2 texel) {
    float3 c = video.sample(s, uv + offset * texel).rgb;
    float d = distance(c, wall);
    return d > fg.a ? float4(c, d) : fg;
}

static float wallShare(float3 v, float3 wall, texture2d<float> video, sampler s, float2 uv, constant WallUniforms &u) {
    float dist = distance(v, wall);
    float share = 1.0 - smoothstep(u.match.x, u.match.y, dist);
    float4 fg = float4(v, dist);
    fg = farther(fg, float2(-2.0, 0.0), wall, video, s, uv, u.texelSize);
    fg = farther(fg, float2(2.0, 0.0), wall, video, s, uv, u.texelSize);
    fg = farther(fg, float2(0.0, -2.0), wall, video, s, uv, u.texelSize);
    fg = farther(fg, float2(0.0, 2.0), wall, video, s, uv, u.texelSize);
    fg = farther(fg, float2(-2.0, -2.0), wall, video, s, uv, u.texelSize);
    fg = farther(fg, float2(2.0, -2.0), wall, video, s, uv, u.texelSize);
    fg = farther(fg, float2(-2.0, 2.0), wall, video, s, uv, u.texelSize);
    fg = farther(fg, float2(2.0, 2.0), wall, video, s, uv, u.texelSize);
    if (fg.a > u.match.y && dist > u.match.x) {
        float3 dv = v - wall;
        float3 df = fg.rgb - wall;
        float a = clamp(dot(dv, df) / max(dot(df, df), 1e-6), 0.0, 1.0);
        float perp = length(dv - a * df);
        float mixed = 1.0 - a;
        share = max(share, mixed * smoothstep(0.05, 0.15, mixed) * (1.0 - smoothstep(u.match.x, u.match.y, perp)));
    }
    return share;
}

fragment float4 wallFrameFragment(
    RoomVaryings in [[stage_in]],
    texture2d<float> video [[texture(0)]],
    texture2d<float> frameTexture [[texture(1)]],
    texture2d<float> wallTexture [[texture(2)]],
    texture2d<float> photoTexture [[texture(3)]],
    sampler s [[sampler(0)]],
    constant WallUniforms &u [[buffer(0)]]
) {
    float4 v = video.sample(s, in.uv);
    float2 px = in.uv * u.videoSize;
    if (u.on <= 0.0 || insideRect(px, u.box) <= 0.0) {
        return v;
    }
    float2 boxUv = (px - u.box.xy) / (u.box.zw - u.box.xy);
    float4 frame = frameTexture.sample(s, boxUv);
    float3 wall = wallTexture.sample(s, boxUv).rgb;
    float2 quadSize = u.photoQuad.zw - u.photoQuad.xy;
    float2 uv = (px - u.photoQuad.xy) / quadSize;
    float2 edgePx = min(uv, 1.0 - uv) * quadSize;
    float photoA = smoothstep(-0.75, 0.75, min(edgePx.x, edgePx.y) + u.growPx) * u.hasPhoto;
    float3 photo = photoTexture.sample(s, u.photoCrop.xy + clamp(uv, 0.0, 1.0) * u.photoCrop.zw).rgb * u.photoTint.rgb;
    float3 layer = frame.rgb + photo * photoA * (1.0 - frame.a);
    float layerA = frame.a + photoA * (1.0 - frame.a);
    float3 overWall = layer + wall * (1.0 - layerA);
    float3 unmixed = v.rgb + wallShare(v.rgb, wall, video, s, in.uv, u) * (overWall - wall);
    float3 result = mix(unmixed, overWall, insideRect(px, u.cover));
    return float4(clamp(mix(v.rgb, result, u.on), 0.0, 1.0), v.a);
}

// MARK: - The wall's seam over the top of the video, and the night dim (premultiplied colours)

struct ColorVertex {
    float2 position;
    float4 color;
};

struct ColorVaryings {
    float4 position [[position]];
    float4 color;
};

vertex ColorVaryings colorVertex(uint id [[vertex_id]], constant ColorVertex *vertices [[buffer(0)]]) {
    ColorVaryings out;
    out.position = float4(vertices[id].position, 0.0, 1.0);
    out.color = vertices[id].color;
    return out;
}

fragment float4 colorFragment(ColorVaryings in [[stage_in]]) {
    return in.color;
}
"""#
