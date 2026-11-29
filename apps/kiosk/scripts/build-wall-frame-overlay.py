#!/usr/bin/env python3
"""Builds the static wall-frame overlay from the motion-2 keyframes.

The kiosk draws the hung frame over the everyday motion-2 clips (which show the bare
wall with its nail) at exactly the r19 position. This script cuts the frame out of
r19-desk-with-frame.png by comparing it with D-desk.png (the same plate without the
frame; every other pixel is identical) and writes one RGBA image at plate resolution:

- frame body (wood, mat, the picture's darker rim; everything inside SOLID): opaque,
  the r19 colours;
- the soft shadow on the wall: one shadow colour with a smoothed alpha, fitted so that
  drawn over the D wall it gives r19 (the room video is a SurfaceView, so the overlay
  can only alpha-blend over it, not multiply; the smoothing keeps the plate's wall
  texture out of the shadow);
- the grey picture area: transparent by its grey share, so the app's photo, drawn
  under the overlay, replaces exactly the grey: pure grey is fully transparent, and a
  pixel at the picture's edge that blends grey with the mat keeps only its mat part
  (un-mixed, as the clips' photo composite does), so the photo never covers the mat
  and no grey fringe is left;
- everything else: transparent.

It also writes the clean wall plate for the same area (D-desk.png cropped to BOX: the
bare wall with its nail). The app draws the overlay only where the video still matches
that wall, so Ano passes in front of the frame (WallFrameEffect).

Night variants (for the night clip D-night-to-r17b): the wall plate is
r17b-night-empty-day-chair.png cropped to BOX (the darkened nail included; within BOX it
is pixel for pixel r17-night-empty.png, the plate of the retired r15-to-r17, and the
clip's wall matches it, the lamp on or off), and the overlay is the day overlay times the
night/day colour ratio of the wall (r17b / D, smoothed over NIGHT_RATIO_BLUR px), alpha
unchanged.

Both images cover BOX (plate pixels). The app maps plate pixels to clip pixels by the
plain resize 941x1672 -> 724x1284 and the 48 px top crop (WallFrameGeometry.kt; BOX
and HOLE must match Motion2WallFrame there).

Requires Python 3 with Pillow (no numpy).

Usage:
  apps/kiosk/scripts/build-wall-frame-overlay.py [path/to/anohini-docs] [output-dir]
Defaults: the sibling checkout ../anohini-docs and apps/kiosk/src/main/res/drawable-nodpi;
writes ano_wall_frame.png, ano_wall_frame_wall.png and their _night variants there.
"""

import os
import sys

from PIL import Image, ImageFilter

# Plate pixels, right and bottom exclusive. BOX holds every pixel r19 changes around the
# frame (wood, mat, grey and shadow); HOLE is the grey picture with its blended rim
# (grey pixels are searched for within HOLE grown by HOLE_MARGIN).
BOX = (87, 299, 881, 935)
HOLE = (137, 378, 804, 854)
# The frame's outer rectangle (94,334)-(846,898) inset by 4 px to keep its rounded
# corners: always frame body (the wood shades the mat; that is not wall shadow).
SOLID = (98, 338, 842, 894)
# Differences up to this (per channel) are wall noise or the faint shadow tail.
CHANGE_THRESHOLD = 6
# A pixel darker than the wall by nearly the same factor on every channel is shadow.
SHADOW_RATIO_SPREAD = 0.12
# The shadow is smoothed over this radius (plate pixels), so the plate's wall texture
# and noise do not show as speckles over the video's wall.
SHADOW_BLUR_RADIUS = 2.0
# Shadow alpha below this (out of 255) is dropped.
SHADOW_MIN_ALPHA = 1
# The picture's grey (#808080 on the plates) and the key range of the app's composite
# (PhotoCompositeEffect KEY_RANGE): RGB distance in 0..1.
PICTURE_GREY = (128, 128, 128)
KEY_LOW, KEY_HIGH = 0.10, 0.24
HOLE_MARGIN = 3
# The night/day ratio of the wall is smoothed over this radius (plate pixels).
NIGHT_RATIO_BLUR = 6.0
# Edge blends count only from this share of grey up (smoothly): below, it is mat shading.
MIX_DEAD_LOW, MIX_DEAD_HIGH = 0.05, 0.15
NEIGHBOUR_OFFSETS = ((-2, 0), (2, 0), (0, -2), (0, 2), (-2, -2), (2, -2), (-2, 2), (2, 2))


def smoothstep(low, high, x):
    t = max(0.0, min(1.0, (x - low) / (high - low)))
    return t * t * (3 - 2 * t)


def colour_distance(a, b):
    return sum((x / 255 - y / 255) ** 2 for x, y in zip(a, b)) ** 0.5


def grey_share(px, x, y):
    """How much of the plate pixel at (x, y) is the picture's grey: 1 for pure grey, 0 for
    mat or wood; for an edge pixel, its position on the line from grey to the least grey
    neighbour (the same estimate as the app's shaders)."""
    pixel = px[x, y]
    dist = colour_distance(pixel, PICTURE_GREY)
    share = 1.0 - smoothstep(KEY_LOW, KEY_HIGH, dist)
    fg, fg_dist = pixel, dist
    for ox, oy in NEIGHBOUR_OFFSETS:
        candidate = px[x + ox, y + oy]
        d = colour_distance(candidate, PICTURE_GREY)
        if d > fg_dist:
            fg, fg_dist = candidate, d
    if fg_dist > KEY_HIGH and dist > KEY_LOW:
        dv = [(p - g) / 255 for p, g in zip(pixel, PICTURE_GREY)]
        df = [(f - g) / 255 for f, g in zip(fg, PICTURE_GREY)]
        a = max(0.0, min(1.0, sum(v * f for v, f in zip(dv, df)) / max(1e-6, sum(f * f for f in df))))
        perp = sum((v - a * f) ** 2 for v, f in zip(dv, df)) ** 0.5
        mixed = 1.0 - a
        # A dead zone: a mat pixel a shade off its neighbour is not an edge blend.
        share = max(share, mixed * smoothstep(MIX_DEAD_LOW, MIX_DEAD_HIGH, mixed) * (1.0 - smoothstep(KEY_LOW, KEY_HIGH, perp)))
    return share


def picture_pixel(px, x, y):
    """The overlay RGBA for a pixel of the picture area: its non-grey part, with alpha 1 - grey share."""
    share = grey_share(px, x, y)
    alpha = 1.0 - share
    if alpha <= 1 / 255:
        return (0, 0, 0, 0)
    colour = tuple(
        max(0, min(255, round((p - share * g) / alpha))) for p, g in zip(px[x, y], PICTURE_GREY)
    )
    return (*colour, round(alpha * 255))


def is_body(frame_rgb, wall_rgb):
    """True for frame pixels (wood and its edge) outside SOLID; false for wall and shadow."""
    diff = max(abs(f - w) for f, w in zip(frame_rgb, wall_rgb))
    if diff <= CHANGE_THRESHOLD:
        return False
    ratios = [f / w if w > 0 else 1.0 for f, w in zip(frame_rgb, wall_rgb)]
    darker = all(r <= 1.0 for r in ratios)
    return not (darker and max(ratios) - min(ratios) <= SHADOW_RATIO_SPREAD)


def region(x, y, rect):
    return rect[0] <= x < rect[2] and rect[1] <= y < rect[3]


def shadow_alpha(r19, desk, body):
    """Smoothed shadow strength (0..1) per BOX pixel: the strongest channel darkening
    (1 - r19/D; the warm shadow darkens blue most), blurred over wall pixels only."""
    left, top, right, bottom = BOX
    size = (right - left, bottom - top)
    strength = Image.new("L", size, 0)
    weight = Image.new("L", size, 0)
    frame_px, wall_px = r19.load(), desk.load()
    strength_px, weight_px = strength.load(), weight.load()
    for y in range(top, bottom):
        for x in range(left, right):
            if (x, y) in body or region(x, y, SOLID):
                continue
            ratio = min(f / max(1, w) for f, w in zip(frame_px[x, y], wall_px[x, y]))
            strength_px[x - left, y - top] = round(max(0.0, min(1.0, 1.0 - ratio)) * 255)
            weight_px[x - left, y - top] = 255
    blurred_strength = strength.filter(ImageFilter.GaussianBlur(SHADOW_BLUR_RADIUS))
    blurred_weight = weight.filter(ImageFilter.GaussianBlur(SHADOW_BLUR_RADIUS))
    sp, wp = blurred_strength.load(), blurred_weight.load()
    return {
        (x, y): (sp[x - left, y - top] / wp[x - left, y - top] if wp[x - left, y - top] else 0.0)
        for y in range(top, bottom) for x in range(left, right)
        if (x, y) not in body and not region(x, y, SOLID)
    }


def shadow_tint(r19, desk, alphas):
    """The one shadow colour c that best gives c*a + D*(1-a) == r19 over the shadow (least squares)."""
    frame_px, wall_px = r19.load(), desk.load()
    sums, norm = [0.0, 0.0, 0.0], 0.0
    for (x, y), a in alphas.items():
        if a < 0.05:
            continue
        for c in range(3):
            sums[c] += a * (frame_px[x, y][c] - wall_px[x, y][c] * (1.0 - a))
        norm += a * a
    return tuple(max(0, min(255, round(v / norm))) for v in sums)


def build(r19, desk):
    left, top, right, bottom = BOX
    frame_px, wall_px = r19.load(), desk.load()
    body = {
        (x, y)
        for y in range(top, bottom) for x in range(left, right)
        if not region(x, y, SOLID) and is_body(frame_px[x, y], wall_px[x, y])
    }
    alphas = shadow_alpha(r19, desk, body)
    tint = shadow_tint(r19, desk, alphas)
    out = Image.new("RGBA", (right - left, bottom - top), (0, 0, 0, 0))
    out_px = out.load()
    picture = (HOLE[0] - HOLE_MARGIN, HOLE[1] - HOLE_MARGIN, HOLE[2] + HOLE_MARGIN, HOLE[3] + HOLE_MARGIN)
    for y in range(top, bottom):
        for x in range(left, right):
            if region(x, y, picture):
                out_px[x - left, y - top] = picture_pixel(frame_px, x, y)
                continue
            if region(x, y, SOLID) or (x, y) in body:
                out_px[x - left, y - top] = (*frame_px[x, y], 255)
                continue
            alpha = round(alphas[(x, y)] * 255)
            if alpha >= SHADOW_MIN_ALPHA:
                out_px[x - left, y - top] = (*tint, alpha)
    return out, tint


def night_variant(overlay, desk, night):
    """The overlay at night: every colour times the smoothed night/day ratio of the wall."""
    day_wall = desk.crop(BOX).filter(ImageFilter.GaussianBlur(NIGHT_RATIO_BLUR))
    night_wall = night.crop(BOX).filter(ImageFilter.GaussianBlur(NIGHT_RATIO_BLUR))
    day_px, night_px = day_wall.load(), night_wall.load()
    out = overlay.copy()
    out_px = out.load()
    width, height = out.size
    for y in range(height):
        for x in range(width):
            r, g, b, a = out_px[x, y]
            if a == 0:
                continue
            ratio = [n / max(1, d) for n, d in zip(night_px[x, y], day_px[x, y])]
            out_px[x, y] = (
                min(255, round(r * ratio[0])),
                min(255, round(g * ratio[1])),
                min(255, round(b * ratio[2])),
                a,
            )
    return out


def check_box(r19, desk):
    """Every pixel r19 changes (beyond noise) must lie inside BOX."""
    left, top, right, bottom = BOX
    frame_px = r19.load()
    wall_px = desk.load()
    width, height = r19.size
    outside = 0
    for y in range(height):
        for x in range(width):
            if left <= x < right and top <= y < bottom:
                continue
            if max(abs(f - w) for f, w in zip(frame_px[x, y], wall_px[x, y])) > CHANGE_THRESHOLD:
                outside += 1
    return outside


def main(argv):
    script_dir = os.path.dirname(os.path.abspath(__file__))
    repo_root = os.path.abspath(os.path.join(script_dir, "..", "..", ".."))
    docs = argv[1] if len(argv) > 1 else os.path.join(repo_root, "..", "anohini-docs")
    output_dir = argv[2] if len(argv) > 2 else os.path.join(script_dir, "..", "src", "main", "res", "drawable-nodpi")
    output = os.path.join(output_dir, "ano_wall_frame.png")
    wall_output = os.path.join(output_dir, "ano_wall_frame_wall.png")
    plates = os.path.join(docs, "images", "ano", "motion-2")
    r19 = Image.open(os.path.join(plates, "r19-desk-with-frame.png")).convert("RGB")
    desk = Image.open(os.path.join(plates, "D-desk.png")).convert("RGB")
    if r19.size != desk.size:
        print("r19 and D plates differ in size", file=sys.stderr)
        return 1
    outside = check_box(r19, desk)
    if outside:
        print(f"{outside} changed pixels lie outside BOX {BOX}", file=sys.stderr)
        return 1
    overlay, tint = build(r19, desk)
    os.makedirs(output_dir, exist_ok=True)
    overlay.save(output, optimize=True)
    desk.crop(BOX).save(wall_output, optimize=True)
    print(f"Wrote {wall_output}: the clean wall for BOX")
    night = Image.open(os.path.join(plates, "r17b-night-empty-day-chair.png")).convert("RGB")
    night_variant(overlay, desk, night).save(os.path.join(output_dir, "ano_wall_frame_night.png"), optimize=True)
    night.crop(BOX).save(os.path.join(output_dir, "ano_wall_frame_wall_night.png"), optimize=True)
    print("Wrote the night overlay and wall (r17b-night-empty-day-chair)")
    alphas = overlay.getchannel("A").histogram()
    print(f"Wrote {output}: {overlay.size[0]}x{overlay.size[1]}, opaque {alphas[255]}, "
          f"partial {sum(alphas[1:255])}, transparent {alphas[0]}, shadow tint {tint}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
