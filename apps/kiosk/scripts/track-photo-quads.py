#!/usr/bin/env python3
"""Tracks the flat grey picture area of a print (or frame) through Ano's clips.

For every frame of each clip, finds the near-grey picture area, fits a quadrilateral to
it and writes one CSV row per frame: the 4 corners (video pixels, origin top-left,
pixel centres, order TL, TR, BR, BL), a confidence, and the key colour (median of the
grey pixels). Frames without a usable grey area get empty corner fields.

The clips are read as imported into the app (already cropped and re-encoded by
import-ano-clips.sh), so the quads match exactly what the device decodes.

Method, per frame:
  1. Key: pixels within GREY_TOLERANCE of the target grey on every channel and with a
     channel spread (max - min) of at most SPREAD_TOLERANCE, below the search top
     (--search-top, a fraction of the height: 0.5, the lower half, for prints held at
     the desk; 0, the whole frame, for the frame on the wall).
  2. The largest 4-connected component of keyed pixels.
  3. Its convex hull, the minimum-area enclosing rotated rectangle, then each side is
     refitted to the component's boundary pixels near it (so perspective is followed)
     and adjacent sides are intersected into 4 corners.
  4. Too little grey (MIN_AREA) or a poor fill of the quad (MIN_FILL): no quad.
  5. Grey touching an edge of the video (the print slides out of view, or a frame is
     carried in from the side): the corners on that side are placed along the other
     sides at the width-to-height ratio of the nearest uncut frame, so the picture
     slides out (or in) instead of being squashed. Such frames get edge = 1.
Then, per clip: corner order is kept continuous from frame to frame (starting from the
most confident frame); gaps of up to MAX_GAP frames are interpolated and runs shorter
than MIN_RUN dropped; corners are smoothed with a small centred filter inside each run
of visible frames, but never more than SMOOTH_MAX_SHIFT px away from the frame's own fit
(it removes jitter, never the motion). Finally, the clips cross-dissolve the print in and
out (its picture is not grey yet, so it cannot be keyed): up to DISSOLVE_FRAMES frames
before a run that starts mid-clip, and after one that ends mid-clip, unless the run
starts (ends) at the edge of the video, get keyed = 0 and a quad from a looser key near the run's first / last
quad (or that quad itself when the looser key finds nothing clean). The app draws those
frames by the quad alone (no key) while it fades the photo in or out.

Wall-frame mode (--wall-frame, for the clips that carry, hang and take down the wall
frame): the whole frame is searched (as --search-top 0); the frame's picture never
dissolves, so no frame is unkeyed (a quad drawn without the key would cover Ano where she
is in front of it); and Ano often splits the grey into pieces as she carries the frame
past her head and body (and her hands cut the strip of the picture as she turns it away),
so the other pieces of the same grey near the largest one, or near the pieces joined to
it, join it (step 2) and a lower fill is accepted (WALL_FRAME_MIN_FILL): the app keys the
photo onto the grey only, so she stays in front of it. The table holds every grey the
tracker follows, the frame's back board too: the app keeps only the runs of quads that
show the picture's grey (Motion2WallFrame.pictureQuads).

Requires Python 3 with Pillow (no numpy) and ffmpeg on PATH.

Usage:
  apps/kiosk/scripts/track-photo-quads.py [--search-top FRACTION | --wall-frame] OUTPUT.csv CLIP.mp4 [CLIP.mp4 ...]
The clip name in the CSV is the file name without extension (the raw resource name).
"""

import math
import os
import subprocess
import sys
import tempfile
from collections import deque

from PIL import Image, ImageChops

GREY = 127
# Wide in brightness: the clips cross-dissolve the print in and out (grey about 157) and
# the picture darkens to about 90 as she tilts it away. Saturation stays low throughout.
GREY_TOLERANCE = 46
SPREAD_TOLERANCE = 16
MIN_AREA = 600
MIN_FILL = 0.6
SIDE_BAND_PX = 6.0
SIDE_REFIT_PX = 2.0
SMOOTH_WEIGHTS = (1, 2, 3, 2, 1)
# Smoothing may move a corner by at most this much (px) from the per-frame fit: it only
# removes sub-pixel jitter. Kling's frames often move in 2-frame steps (12 fps motion in
# 24 fps video); a full average would turn the steps into a ramp that leads and lags the
# picture by half a step (up to 12 px when she lifts the frame fast).
SMOOTH_MAX_SHIFT = 0.75
MAX_GAP = 3
MIN_RUN = 4
DISSOLVE_FRAMES = 6
UNKEYED_CONFIDENCE = 0.3
# Dissolving print: a looser key (the picture is a blend of grey and what was there),
# searched only near the run's first (last) quad, and kept only if it is clean.
DISSOLVE_GREY_TOLERANCE = 80
DISSOLVE_SPREAD_TOLERANCE = 26
DISSOLVE_SEARCH_MARGIN = 60
DISSOLVE_MIN_FILL = 0.85
DISSOLVE_MIN_AREA_RATIO = 0.4
# Default search region: the lower half (prints are held at the desk).
DEFAULT_SEARCH_TOP = 0.5
# Wall-frame mode: a piece of grey joins the largest one if it has at least JOIN_MIN_PART
# pixels, its key is within JOIN_KEY_TOLERANCE of the largest one's on every channel, and
# its bounds are no further than JOIN_MARGIN_RATIO of the joined bounds' larger side from
# the bounds of the pieces joined so far (her head is narrower than the picture; her hands
# cut the strip of a frame turned nearly edge on into pieces one above the other). The fill
# counts every joined pixel.
JOIN_MIN_PART = 150
JOIN_KEY_TOLERANCE = 8
JOIN_MARGIN_RATIO = 0.5
WALL_FRAME_MIN_FILL = 0.45


def extract_frames(clip, directory):
    pattern = os.path.join(directory, "f%04d.png")
    subprocess.run(
        ["ffmpeg", "-nostdin", "-loglevel", "error", "-y", "-i", clip, "-vsync", "0", pattern],
        check=True,
    )
    return sorted(os.path.join(directory, name) for name in os.listdir(directory) if name.endswith(".png"))


def grey_mask(image, tolerance=GREY_TOLERANCE, spread_tolerance=SPREAD_TOLERANCE, search_top=DEFAULT_SEARCH_TOP):
    """L-mode mask (255 = near grey) of [image] below [search_top] (a fraction of the height); returns (mask, top offset)."""
    width, height = image.size
    top = int(height * search_top)
    lower = image.crop((0, top, width, height)).convert("RGB")
    r, g, b = lower.split()
    grey = Image.new("L", lower.size, GREY)
    far = ImageChops.lighter(
        ImageChops.lighter(ImageChops.difference(r, grey), ImageChops.difference(g, grey)),
        ImageChops.difference(b, grey),
    )
    spread = ImageChops.difference(ImageChops.lighter(ImageChops.lighter(r, g), b), ImageChops.darker(ImageChops.darker(r, g), b))
    near = far.point(lambda v: 255 if v <= tolerance else 0)
    flat = spread.point(lambda v: 255 if v <= spread_tolerance else 0)
    return ImageChops.multiply(near, flat), top


def components(mask, min_size=1):
    """The 4-connected components of [mask] (pixel indices) with at least [min_size] pixels, largest first."""
    width, height = mask.size
    data = bytearray(mask.tobytes())
    found = []
    for start in range(len(data)):
        if data[start] != 255:
            continue
        data[start] = 1
        component = []
        queue = deque([start])
        while queue:
            index = queue.popleft()
            component.append(index)
            x = index % width
            for neighbour, ok in (
                (index - 1, x > 0),
                (index + 1, x < width - 1),
                (index - width, index >= width),
                (index + width, index + width < len(data)),
            ):
                if ok and data[neighbour] == 255:
                    data[neighbour] = 1
                    queue.append(neighbour)
        if len(component) >= min_size:
            found.append(component)
    return sorted(found, key=len, reverse=True)


def median_key(pixels, component, width, top):
    """The median colour of [component] (sampled)."""
    sample = component[:: max(1, len(component) // 2000)]
    colours = [pixels[i % width, i // width + top] for i in sample]
    return tuple(median([c[k] for c in colours]) for k in range(3))


def bounds(component, width):
    xs = [i % width for i in component]
    ys = [i // width for i in component]
    return min(xs), min(ys), max(xs), max(ys)


def joined_pieces(parts, pixels, width, top):
    """The largest piece of grey with the other pieces of the same grey near it (wall-frame mode).

    Pieces join one at a time, each measured against the bounds of all joined so far (see
    JOIN_MARGIN_RATIO), so a narrow strip of picture cut in three by her hands joins whole."""
    largest = parts[0]
    key = median_key(pixels, largest, width, top)
    same_grey = [
        (part, bounds(part, width))
        for part in parts[1:]
        if len(part) >= JOIN_MIN_PART
        and all(abs(a - b) <= JOIN_KEY_TOLERANCE for a, b in zip(median_key(pixels, part, width, top), key))
    ]
    joined = list(largest)
    joined_bounds = bounds(largest, width)
    while True:
        near = next((item for item in same_grey if within_margin(item[1], joined_bounds)), None)
        if near is None:
            return joined
        same_grey.remove(near)
        joined.extend(near[0])
        joined_bounds = union_bounds(joined_bounds, near[1])


def within_margin(piece, joined):
    """True when the bounds [piece] are at most JOIN_MARGIN_RATIO of [joined]'s larger side away from [joined]."""
    left, upper, right, lower = joined
    p_left, p_upper, p_right, p_lower = piece
    margin = JOIN_MARGIN_RATIO * max(right - left, lower - upper)
    gap_x = max(0, p_left - right, left - p_right)
    gap_y = max(0, p_upper - lower, upper - p_lower)
    return gap_x <= margin and gap_y <= margin


def union_bounds(a, b):
    return min(a[0], b[0]), min(a[1], b[1]), max(a[2], b[2]), max(a[3], b[3])


def boundary_points(component, width):
    members = set(component)
    points = []
    for index in component:
        x = index % width
        neighbours = (index - 1 if x > 0 else -1, index + 1 if x < width - 1 else -1, index - width, index + width)
        if any(n not in members for n in neighbours):
            points.append((x, index // width))
    return points


def convex_hull(points):
    pts = sorted(set(points))
    if len(pts) < 3:
        return pts

    def cross(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])

    lower, upper = [], []
    for p in pts:
        while len(lower) >= 2 and cross(lower[-2], lower[-1], p) <= 0:
            lower.pop()
        lower.append(p)
    for p in reversed(pts):
        while len(upper) >= 2 and cross(upper[-2], upper[-1], p) <= 0:
            upper.pop()
        upper.append(p)
    return lower[:-1] + upper[:-1]


def min_area_rect(hull):
    """Corners of the minimum-area rectangle enclosing [hull] (rotating calipers over hull edges)."""
    best = None
    for i in range(len(hull)):
        x0, y0 = hull[i]
        x1, y1 = hull[(i + 1) % len(hull)]
        length = math.hypot(x1 - x0, y1 - y0)
        if length == 0:
            continue
        ux, uy = (x1 - x0) / length, (y1 - y0) / length
        us = [p[0] * ux + p[1] * uy for p in hull]
        vs = [-p[0] * uy + p[1] * ux for p in hull]
        area = (max(us) - min(us)) * (max(vs) - min(vs))
        if best is None or area < best[0]:
            best = (area, ux, uy, min(us), max(us), min(vs), max(vs))
    _, ux, uy, u0, u1, v0, v1 = best

    def point(u, v):
        return (u * ux - v * uy, u * uy + v * ux)

    return [point(u0, v0), point(u1, v0), point(u1, v1), point(u0, v1)]


def fit_line(points):
    """Total least squares line through [points]: (point on line, unit direction)."""
    n = len(points)
    mx = sum(p[0] for p in points) / n
    my = sum(p[1] for p in points) / n
    sxx = sum((p[0] - mx) ** 2 for p in points)
    syy = sum((p[1] - my) ** 2 for p in points)
    sxy = sum((p[0] - mx) * (p[1] - my) for p in points)
    angle = 0.5 * math.atan2(2 * sxy, sxx - syy)
    return (mx, my), (math.cos(angle), math.sin(angle))


def distance_to_line(p, line):
    (px, py), (dx, dy) = line
    return abs((p[0] - px) * dy - (p[1] - py) * dx)


def intersect(a, b):
    (ax, ay), (adx, ady) = a
    (bx, by), (bdx, bdy) = b
    det = adx * bdy - ady * bdx
    if abs(det) < 1e-9:
        return None
    t = ((bx - ax) * bdy - (by - ay) * bdx) / det
    return (ax + t * adx, ay + t * ady)


def refine_quad(rect, boundary):
    """Refits each rectangle side to the boundary pixels near it; falls back to the rectangle side."""
    lines = []
    for i in range(4):
        a, b = rect[i], rect[(i + 1) % 4]
        length = math.hypot(b[0] - a[0], b[1] - a[1]) or 1.0
        side = (a, ((b[0] - a[0]) / length, (b[1] - a[1]) / length))
        near = [p for p in boundary if distance_to_line(p, side) <= SIDE_BAND_PX]
        line = side
        if len(near) >= 8:
            line = fit_line(near)
            close = [p for p in near if distance_to_line(p, line) <= SIDE_REFIT_PX]
            if len(close) >= 8:
                line = fit_line(close)
        lines.append(line)
    corners = [intersect(lines[(i + 3) % 4], lines[i]) for i in range(4)]
    if any(c is None for c in corners):
        return rect
    # A refit that moved a corner far from the rectangle is not trusted.
    if any(math.hypot(c[0] - r[0], c[1] - r[1]) > 3 * SIDE_BAND_PX for c, r in zip(corners, rect)):
        return rect
    return corners


def polygon_area(quad):
    return abs(sum(quad[i][0] * quad[(i + 1) % 4][1] - quad[(i + 1) % 4][0] * quad[i][1] for i in range(4))) / 2


def order_top_left_first(quad):
    """Clockwise in image space (y down), starting from the corner nearest the top-left."""
    cx = sum(p[0] for p in quad) / 4
    cy = sum(p[1] for p in quad) / 4
    clockwise = sorted(quad, key=lambda p: math.atan2(p[1] - cy, p[0] - cx))
    start = min(range(4), key=lambda i: clockwise[i][0] + clockwise[i][1])
    return clockwise[start:] + clockwise[:start]


def median(values):
    ordered = sorted(values)
    return ordered[len(ordered) // 2]


def track_frame(path, tolerance=GREY_TOLERANCE, spread_tolerance=SPREAD_TOLERANCE, region=None,
                search_top=DEFAULT_SEARCH_TOP, wall_frame=False):
    """The picture quad in one frame, or None. [region] (left, top, right, bottom) limits the search;
    [wall_frame]: pieces of the same grey join and a lower fill is accepted (see the module doc)."""
    image = Image.open(path).convert("RGB")
    mask, top = grey_mask(image, tolerance, spread_tolerance, search_top)
    width = mask.size[0]
    if region is not None:
        keep = Image.new("L", mask.size, 0)
        left, upper, right, lower = (int(v) for v in region)
        keep.paste(255, (max(0, left), max(0, upper - top), min(width, right), max(0, min(mask.size[1], lower - top))))
        mask = ImageChops.multiply(mask, keep)
    parts = components(mask, JOIN_MIN_PART if wall_frame else MIN_AREA)
    if not parts or len(parts[0]) < MIN_AREA:
        return None
    pixels = image.load()
    component = joined_pieces(parts, pixels, width, top) if wall_frame else parts[0]
    boundary = [(x, y + top) for x, y in boundary_points(component, width)]
    rect = min_area_rect(convex_hull(boundary))
    quad = order_top_left_first(refine_quad(rect, boundary))
    area = polygon_area(quad)
    fill = len(component) / area if area > 0 else 0.0
    if fill < (WALL_FRAME_MIN_FILL if wall_frame else MIN_FILL):
        return None
    key = median_key(pixels, component, width, top)
    edges = cut_edges(component, width, top, image.size[1])
    return {"quad": quad, "confidence": min(1.0, fill), "key": key, "clipped": bool(edges), "edges": edges}


def cut_edges(component, width, top, height):
    """The video edges ("left", "right", "top", "bottom") the grey touches, so is cut by."""
    edges = set()
    for index in component:
        x = index % width
        y = index // width + top
        if x == 0:
            edges.add("left")
        if x == width - 1:
            edges.add("right")
        if y == 0:
            edges.add("top")
        if y == height - 1:
            edges.add("bottom")
    return frozenset(edges)


def rotation_cost(a, b):
    return sum(math.hypot(p[0] - q[0], p[1] - q[1]) for p, q in zip(a, b))


def keep_order_continuous(results):
    """Rotates each quad's corner order to stay closest to its neighbour's, from the most confident frame out."""
    visible = [i for i, r in enumerate(results) if r]
    if not visible:
        return results
    anchor = max(visible, key=lambda i: results[i]["confidence"])
    for step in (1, -1):
        previous = results[anchor]["quad"]
        i = anchor + step
        while 0 <= i < len(results):
            if results[i]:
                quad = results[i]["quad"]
                rotations = [quad[k:] + quad[:k] for k in range(4)]
                best = min(rotations, key=lambda q: rotation_cost(q, previous))
                results[i] = dict(results[i], quad=best)
                previous = best
            i += step
    return results


def distance(a, b):
    return math.hypot(b[0] - a[0], b[1] - a[1])


def aspect(quad):
    """Mean width (top, bottom edges) over mean height (left, right edges)."""
    tl, tr, br, bl = quad
    height = (distance(tl, bl) + distance(tr, br)) / 2 or 1.0
    return (distance(tl, tr) + distance(bl, br)) / 2 / height


def along(start, end, length):
    """The point [length] from [start] in the direction of [end]."""
    span = distance(start, end) or 1.0
    scale = length / span
    return (start[0] + (end[0] - start[0]) * scale, start[1] + (end[1] - start[1]) * scale)


def extend_cut(quad, edges, ratio):
    """Rebuilds the corners on the cut [edges] from the uncut sides and the width-to-height [ratio]."""
    tl, tr, br, bl = quad
    if "bottom" in edges and "top" not in edges:
        width = distance(tl, tr)
        br, bl = along(tr, br, width / ratio), along(tl, bl, width / ratio)
    elif "top" in edges and "bottom" not in edges:
        width = distance(bl, br)
        tr, tl = along(br, tr, width / ratio), along(bl, tl, width / ratio)
    if "right" in edges and "left" not in edges:
        height = distance(tl, bl)
        tr, br = along(tl, tr, height * ratio), along(bl, br, height * ratio)
    elif "left" in edges and "right" not in edges:
        height = distance(tr, br)
        tl, bl = along(tr, tl, height * ratio), along(br, bl, height * ratio)
    return [tl, tr, br, bl]


def extend_clipped(results):
    """Rebuilds the cut side of quads that touch a video edge, from the nearest uncut frame's shape."""
    unclipped = [i for i, r in enumerate(results) if r and not r["clipped"]]
    if not unclipped:
        return results
    extended = list(results)
    for i, result in enumerate(results):
        if not result or not result["clipped"]:
            continue
        nearest = min(unclipped, key=lambda j: abs(j - i))
        ratio = aspect(results[nearest]["quad"])
        extended[i] = dict(result, quad=extend_cut(result["quad"], result["edges"], ratio))
    return extended


def smooth(results):
    """Centred weighted average of each corner over SMOOTH_WEIGHTS, inside runs of visible frames."""
    half = len(SMOOTH_WEIGHTS) // 2
    smoothed = []
    for i, result in enumerate(results):
        if not result:
            smoothed.append(None)
            continue
        total = 0.0
        sums = [[0.0, 0.0] for _ in range(4)]
        for offset in range(-half, half + 1):
            j = i + offset
            if not (0 <= j < len(results)) or not results[j]:
                continue
            # Stay inside this run: stop at a gap between i and j.
            span = range(min(i, j), max(i, j) + 1)
            if any(not results[k] for k in span):
                continue
            weight = SMOOTH_WEIGHTS[offset + half]
            total += weight
            for corner in range(4):
                sums[corner][0] += weight * results[j]["quad"][corner][0]
                sums[corner][1] += weight * results[j]["quad"][corner][1]
        averaged = [(s[0] / total, s[1] / total) for s in sums]
        quad = [
            (clamp_shift(own[0], avg[0]), clamp_shift(own[1], avg[1]))
            for own, avg in zip(result["quad"], averaged)
        ]
        smoothed.append(dict(result, quad=quad))
    return smoothed


def clamp_shift(own, averaged):
    """The averaged coordinate, at most SMOOTH_MAX_SHIFT away from the frame's own."""
    return own + max(-SMOOTH_MAX_SHIFT, min(SMOOTH_MAX_SHIFT, averaged - own))


def runs(results):
    """(start, end) inclusive index pairs of consecutive visible frames."""
    spans, start = [], None
    for i, result in enumerate(results + [None]):
        if result and start is None:
            start = i
        elif not result and start is not None:
            spans.append((start, i - 1))
            start = None
    return spans


def fill_gaps(results):
    """Linearly interpolates quads across gaps of at most MAX_GAP frames."""
    filled = list(results)
    spans = runs(results)
    for (_, end), (start, _) in zip(spans, spans[1:]):
        gap = start - end - 1
        if gap > MAX_GAP:
            continue
        a, b = results[end], results[start]
        for k in range(1, gap + 1):
            t = k / (gap + 1)
            quad = [(p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t) for p, q in zip(a["quad"], b["quad"])]
            filled[end + k] = dict(a, quad=quad, confidence=min(a["confidence"], b["confidence"]))
    return filled


def drop_short_runs(results):
    dropped = list(results)
    for start, end in runs(results):
        if end - start + 1 < MIN_RUN:
            for i in range(start, end + 1):
                dropped[i] = None
    return dropped


def dissolve_frame(path, anchor, search_top):
    """The dissolving print near [anchor] (a tracked result) with the looser key, or a copy of [anchor]."""
    xs = [p[0] for p in anchor["quad"]]
    ys = [p[1] for p in anchor["quad"]]
    region = (min(xs) - DISSOLVE_SEARCH_MARGIN, min(ys) - DISSOLVE_SEARCH_MARGIN,
              max(xs) + DISSOLVE_SEARCH_MARGIN, max(ys) + DISSOLVE_SEARCH_MARGIN)
    found = track_frame(path, DISSOLVE_GREY_TOLERANCE, DISSOLVE_SPREAD_TOLERANCE, region, search_top)
    clean = (
        found is not None
        and found["confidence"] >= DISSOLVE_MIN_FILL
        and polygon_area(found["quad"]) >= DISSOLVE_MIN_AREA_RATIO * polygon_area(anchor["quad"])
    )
    chosen = dict(found, quad=nearest_rotation(found["quad"], anchor["quad"])) if clean else anchor
    return dict(chosen, keyed=False, confidence=UNKEYED_CONFIDENCE)


def nearest_rotation(quad, reference):
    rotations = [quad[k:] + quad[:k] for k in range(4)]
    return min(rotations, key=lambda q: rotation_cost(q, reference))


def add_dissolves(results, frames, search_top):
    """Unkeyed frames around runs that start or end mid-clip, not at a video edge (see the module doc)."""
    marked = [dict(r, keyed=True) if r else None for r in results]
    for start, end in runs(results):
        if not results[start]["clipped"]:
            for i in range(max(0, start - DISSOLVE_FRAMES), start):
                if marked[i] is None:
                    marked[i] = dissolve_frame(frames[i], results[start], search_top)
        if results[end]["clipped"]:
            continue
        for i in range(end + 1, min(len(results), end + 1 + DISSOLVE_FRAMES)):
            if marked[i] is None:
                marked[i] = dissolve_frame(frames[i], results[end], search_top)
    return marked


def track_clip(clip, search_top=DEFAULT_SEARCH_TOP, wall_frame=False):
    with tempfile.TemporaryDirectory() as directory:
        frames = extract_frames(clip, directory)
        results = [track_frame(path, search_top=search_top, wall_frame=wall_frame) for path in frames]
        tracked = smooth(drop_short_runs(fill_gaps(extend_clipped(keep_order_continuous(results)))))
        if wall_frame:
            # The frame's picture never dissolves: every quad is keyed.
            return [dict(r, keyed=True) if r else None for r in tracked]
        return add_dissolves(tracked, frames, search_top)


def write_csv(output, tracks):
    with open(output, "w", encoding="utf-8") as out:
        out.write("# Grey picture quads per frame, written by apps/kiosk/scripts/track-photo-quads.py. Do not edit.\n")
        out.write("# Video pixels (origin top-left, y down); corners TL, TR, BR, BL; empty corners: no quad.\n")
        out.write("# keyed = 0: the print is dissolving in or out; draw by the quad alone, without the grey key.\n")
        out.write("# edge = 1: the picture is cut by the edge of the video (its cut side is extrapolated).\n")
        out.write("clip,frame,confidence,x0,y0,x1,y1,x2,y2,x3,y3,keyR,keyG,keyB,keyed,edge\n")
        for name, results in tracks:
            for index, result in enumerate(results):
                if not result:
                    out.write(f"{name},{index},0" + "," * 13 + "\n")
                    continue
                corners = ",".join(f"{x:.2f},{y:.2f}" for x, y in result["quad"])
                key = ",".join(str(int(v)) for v in result["key"])
                keyed = 1 if result["keyed"] else 0
                edge = 1 if result["clipped"] else 0
                out.write(f"{name},{index},{result['confidence']:.3f},{corners},{key},{keyed},{edge}\n")


def main(argv):
    args = argv[1:]
    search_top = DEFAULT_SEARCH_TOP
    wall_frame = False
    if args[:1] == ["--wall-frame"]:
        wall_frame = True
        search_top = 0.0
        args = args[1:]
    elif args[:1] == ["--search-top"]:
        if len(args) < 2:
            return usage()
        search_top = float(args[1])
        args = args[2:]
        if not 0.0 <= search_top < 1.0:
            print("--search-top must be in [0, 1)", file=sys.stderr)
            return 2
    if len(args) < 2:
        return usage()
    output, clips = args[0], args[1:]
    tracks = []
    for clip in clips:
        name = os.path.splitext(os.path.basename(clip))[0]
        results = track_clip(clip, search_top, wall_frame)
        visible = sum(1 for r in results if r)
        print(f"{name}: {visible}/{len(results)} frames with a quad", file=sys.stderr)
        tracks.append((name, results))
    write_csv(output, tracks)
    return 0


def usage():
    print("usage: track-photo-quads.py [--search-top FRACTION | --wall-frame] OUTPUT.csv CLIP.mp4 [CLIP.mp4 ...]", file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv))
