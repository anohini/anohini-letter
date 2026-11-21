package com.anohini.letter.kiosk.room.composite

/** Pass-through vertex shader over the full frame; texture coordinates have y up (GL). */
internal const val PHOTO_COMPOSITE_VERTEX_SHADER = """
attribute vec4 aFramePosition;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = aFramePosition;
  vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;
}
"""

/**
 * Replaces the print's grey picture area with the photo.
 *
 * Each pixel is mapped to the print's unit square with uHomography (video pixels, y down
 * -> 0..1). Inside the quad (grown by uGrowPx, with a soft edge), only the grey share of
 * each pixel is replaced: video + share * (photo - key). Pure grey becomes the photo;
 * anything else (her hair, hands, the mat, the wood) stays video, also on the picture's
 * outer rim, so the photo never draws outside the grey. A pixel blending grey with
 * something else (the picture's soft edge, motion blur, the edge of her hair) has
 * share = 1 - a, its position on the line from the key colour to its least grey
 * neighbour (2 texels away), so its grey part is swapped and no grey fringe is left; a
 * pixel off that line stays as it is. Small shares (a shade of mat) are ignored.
 * uKeyed = 0 (a print dissolving in or out) draws by the quad alone. uAlpha fades the
 * photo in and out.
 */
internal const val PHOTO_COMPOSITE_FRAGMENT_SHADER = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform sampler2D uTexSampler;
uniform sampler2D uPhotoSampler;
uniform mat3 uHomography;
uniform vec2 uVideoSize;
uniform vec4 uPhotoCrop;
uniform vec3 uKey;
uniform vec2 uKeyRange;
uniform vec2 uQuadSize;
uniform float uGrowPx;
uniform vec2 uTexelSize;
uniform float uKeyed;
uniform float uAlpha;
varying vec2 vTexSamplingCoord;

vec4 lessGrey(vec4 fg, vec2 offset, vec3 key) {
  vec3 c = texture2D(uTexSampler, vTexSamplingCoord + offset * uTexelSize).rgb;
  float d = distance(c, key);
  return d > fg.a ? vec4(c, d) : fg;
}

float greyShare(vec3 video, vec3 key) {
  float dist = distance(video, key);
  float share = 1.0 - smoothstep(uKeyRange.x, uKeyRange.y, dist);
  vec4 fg = vec4(video, dist);
  fg = lessGrey(fg, vec2(-2.0, 0.0), key);
  fg = lessGrey(fg, vec2(2.0, 0.0), key);
  fg = lessGrey(fg, vec2(0.0, -2.0), key);
  fg = lessGrey(fg, vec2(0.0, 2.0), key);
  fg = lessGrey(fg, vec2(-2.0, -2.0), key);
  fg = lessGrey(fg, vec2(2.0, -2.0), key);
  fg = lessGrey(fg, vec2(-2.0, 2.0), key);
  fg = lessGrey(fg, vec2(2.0, 2.0), key);
  if (fg.a > uKeyRange.y && dist > uKeyRange.x) {
    vec3 dv = video - key;
    vec3 df = fg.rgb - key;
    float a = clamp(dot(dv, df) / max(dot(df, df), 1e-6), 0.0, 1.0);
    float perp = length(dv - a * df);
    float mixed = 1.0 - a;
    share = max(share, mixed * smoothstep(0.05, 0.15, mixed) * (1.0 - smoothstep(uKeyRange.x, uKeyRange.y, perp)));
  }
  return share;
}

void main() {
  vec4 video = texture2D(uTexSampler, vTexSamplingCoord);
  if (uAlpha <= 0.0) {
    gl_FragColor = video;
    return;
  }
  vec2 px = vec2(vTexSamplingCoord.x, 1.0 - vTexSamplingCoord.y) * uVideoSize;
  vec3 mapped = uHomography * vec3(px, 1.0);
  if (mapped.z <= 0.0) {
    gl_FragColor = video;
    return;
  }
  vec2 uv = mapped.xy / mapped.z;
  vec2 edgePx = min(uv, 1.0 - uv) * uQuadSize;
  float edge = min(edgePx.x, edgePx.y);
  float inside = smoothstep(-0.75, 0.75, edge + uGrowPx);
  if (inside <= 0.0) {
    gl_FragColor = video;
    return;
  }
  vec2 photoUv = uPhotoCrop.xy + clamp(uv, 0.0, 1.0) * uPhotoCrop.zw;
  vec3 photo = texture2D(uPhotoSampler, photoUv).rgb;
  vec3 keyed = video.rgb + greyShare(video.rgb, uKey) * inside * uAlpha * (photo - uKey);
  vec3 drawn = mix(video.rgb, photo, inside * uAlpha);
  gl_FragColor = vec4(clamp(mix(drawn, keyed, uKeyed), 0.0, 1.0), video.a);
}
"""
