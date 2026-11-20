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
 * -> 0..1). Inside the quad (grown by uGrowPx, with a soft edge), the photo replaces
 * pixels close to the key colour; pixels far from it (fingers over the picture) stay
 * video, with a smoothstep feather between. On the outer rim (up to uRimPx inside the
 * edge) the key is ignored, so the soft, half-grey edge of the picture area leaves no
 * grey fringe. uKeyed = 0 (a print dissolving in or out) draws by the quad alone.
 * uAlpha fades the photo in and out.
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
uniform float uRimPx;
uniform float uKeyed;
uniform float uAlpha;
varying vec2 vTexSamplingCoord;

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
  float key = 1.0 - smoothstep(uKeyRange.x, uKeyRange.y, distance(video.rgb, uKey));
  float keyWeight = uKeyed * smoothstep(uRimPx, uRimPx + 1.5, edge);
  float mask = inside * mix(1.0, key, keyWeight) * uAlpha;
  vec2 photoUv = uPhotoCrop.xy + clamp(uv, 0.0, 1.0) * uPhotoCrop.zw;
  vec4 photo = texture2D(uPhotoSampler, photoUv);
  gl_FragColor = vec4(mix(video.rgb, photo.rgb, mask), video.a);
}
"""
