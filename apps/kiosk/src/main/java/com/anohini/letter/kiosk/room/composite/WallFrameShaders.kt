package com.anohini.letter.kiosk.room.composite

/**
 * Draws the hung frame (with the photo in its picture) over a clip without the frame,
 * only where the video still shows the bare wall.
 *
 * Inside uBox (clip pixels), the layer is the frame image (premultiplied, as Android
 * uploads bitmaps) over the photo (mapped onto uPhotoQuad, centre-cropped by uPhotoCrop,
 * within the quad grown by uGrowPx). The frame image is transparent by the grey share of
 * its picture (apps/kiosk/scripts/build-wall-frame-overlay.py), un-mixed like the clips'
 * composite ([PHOTO_COMPOSITE_FRAGMENT_SHADER]), so the photo continues exactly where the
 * hang clip's composite left it and never covers the mat. At night the frame image and
 * the wall plate are the night variants and the photo is tinted by uPhotoTint (the night
 * wall's colour ratio), so it is lit like the room.
 *
 * The wall matte m is the share of bare wall in each video pixel, against the clean wall
 * plate: 1 where they match (distance up to uMatch.x), 0 where something is in front
 * (from uMatch.y), smooth between. Ano's anti-aliased edges are mixes of her colour and
 * the wall: the most foreground-like of 8 neighbours (2 texels away) stands for her
 * colour, and a pixel on the line between wall and that colour (small perpendicular
 * residual) has wall share 1 - a, its position on the line. A pixel off that line (skin
 * next to hair) stays foreground. The output replaces only the wall's share:
 * video + m * (layer over wall - wall), so her edges keep her colour with the frame
 * behind them, without a pink fringe. Inside uCover (the static nail, sub-pixel apart
 * between plate and video) the output is the layer over the wall outright.
 */
internal const val WALL_FRAME_FRAGMENT_SHADER = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform sampler2D uTexSampler;
uniform sampler2D uFrameSampler;
uniform sampler2D uWallSampler;
uniform sampler2D uPhotoSampler;
uniform vec2 uVideoSize;
uniform vec4 uBox;
uniform float uGrowPx;
uniform vec4 uPhotoQuad;
uniform vec4 uCover;
uniform vec4 uPhotoCrop;
uniform vec3 uPhotoTint;
uniform vec2 uMatch;
uniform vec2 uTexelSize;
uniform float uOn;
uniform float uHasPhoto;
varying vec2 vTexSamplingCoord;

float inside(vec2 p, vec4 r) {
  return step(r.x, p.x) * step(p.x, r.z) * step(r.y, p.y) * step(p.y, r.w);
}

/** Keeps in fg the neighbour at [offset] texels if it is further from the wall. */
vec4 farther(vec4 fg, vec2 offset, vec3 wall) {
  vec3 c = texture2D(uTexSampler, vTexSamplingCoord + offset * uTexelSize).rgb;
  float d = distance(c, wall);
  return d > fg.a ? vec4(c, d) : fg;
}

/** The wall share of [video] (see the shader doc). */
float wallShare(vec3 video, vec3 wall) {
  float dist = distance(video, wall);
  float share = 1.0 - smoothstep(uMatch.x, uMatch.y, dist);
  vec4 fg = vec4(video, dist);
  fg = farther(fg, vec2(-2.0, 0.0), wall);
  fg = farther(fg, vec2(2.0, 0.0), wall);
  fg = farther(fg, vec2(0.0, -2.0), wall);
  fg = farther(fg, vec2(0.0, 2.0), wall);
  fg = farther(fg, vec2(-2.0, -2.0), wall);
  fg = farther(fg, vec2(2.0, -2.0), wall);
  fg = farther(fg, vec2(-2.0, 2.0), wall);
  fg = farther(fg, vec2(2.0, 2.0), wall);
  if (fg.a > uMatch.y && dist > uMatch.x) {
    vec3 dv = video - wall;
    vec3 df = fg.rgb - wall;
    float a = clamp(dot(dv, df) / max(dot(df, df), 1e-6), 0.0, 1.0);
    float perp = length(dv - a * df);
    float mixed = 1.0 - a;
    share = max(share, mixed * smoothstep(0.05, 0.15, mixed) * (1.0 - smoothstep(uMatch.x, uMatch.y, perp)));
  }
  return share;
}

void main() {
  vec4 video = texture2D(uTexSampler, vTexSamplingCoord);
  vec2 px = vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y) * uVideoSize;
  if (uOn <= 0.0 || inside(px, uBox) <= 0.0) {
    gl_FragColor = video;
    return;
  }
  vec2 boxUv = (px - uBox.xy) / (uBox.zw - uBox.xy);
  vec4 frame = texture2D(uFrameSampler, boxUv);
  vec3 wall = texture2D(uWallSampler, boxUv).rgb;
  vec2 quadSize = uPhotoQuad.zw - uPhotoQuad.xy;
  vec2 uv = (px - uPhotoQuad.xy) / quadSize;
  vec2 edgePx = min(uv, 1.0 - uv) * quadSize;
  float photoA = smoothstep(-0.75, 0.75, min(edgePx.x, edgePx.y) + uGrowPx) * uHasPhoto;
  vec3 photo = texture2D(uPhotoSampler, uPhotoCrop.xy + clamp(uv, 0.0, 1.0) * uPhotoCrop.zw).rgb * uPhotoTint;
  vec3 layer = frame.rgb + photo * photoA * (1.0 - frame.a);
  float layerA = frame.a + photoA * (1.0 - frame.a);
  vec3 overWall = layer + wall * (1.0 - layerA);
  vec3 unmixed = video.rgb + wallShare(video.rgb, wall) * (overWall - wall);
  vec3 result = mix(unmixed, overWall, inside(px, uCover));
  gl_FragColor = vec4(clamp(mix(video.rgb, result, uOn), 0.0, 1.0), video.a);
}
"""
