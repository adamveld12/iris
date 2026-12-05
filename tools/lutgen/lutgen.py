#!/usr/bin/env python3
"""Generate 33^3 .cube LUTs from stock parameter files (stdlib only)."""
import argparse
import json
import math
import os

SIZE = 33
IDENTITY = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]


def clamp01(x):
    return min(1.0, max(0.0, x))


def smoothstep_points(x, points):
    """Piecewise smoothstep interpolation through sorted [x, y] control points."""
    if x <= points[0][0]:
        return points[0][1]
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        if x <= x1:
            t = (x - x0) / (x1 - x0)
            return y0 + (y1 - y0) * t * t * (3 - 2 * t)
    return points[-1][1]


def filmic(x, contrast, toe, shoulder):
    """Normalized sigmoid S-curve; toe deepens (+) or lifts (-) shadows, shoulder softens highlights."""
    s = lambda v: 1 / (1 + math.exp(-contrast * (v - 0.5)))
    y = (s(x) - s(0)) / (s(1) - s(0))
    y = y ** (1 + toe * (1 - y))
    return 1 - (1 - y) ** (1 / (1 + shoulder * y))


def apply_curve(x, curve):
    x = clamp01(x)
    if "points" in curve:
        return smoothstep_points(x, curve["points"])
    return filmic(x, curve.get("contrast", 4.0), curve.get("toe", 0.0), curve.get("shoulder", 0.0))


def rolloff(x, start, strength):
    """Compress values above `start` toward 1 with a smooth knee."""
    if x <= start or strength <= 0:
        return x
    t = (x - start) / (1 - start)
    return start + (1 - start) * (t - strength * t * t * (1 - t))


def grade(rgb, p):
    r, g, b = rgb
    if p.get("monochrome"):
        w = p.get("weights", [0.3, 0.59, 0.11])
        r = g = b = r * w[0] + g * w[1] + b * w[2]
    else:
        gains = p.get("wb", [1, 1, 1])
        r, g, b = r * gains[0], g * gains[1], b * gains[2]
        m = p.get("mixer", IDENTITY)
        r, g, b = (sum(m[i][j] * v for j, v in enumerate((r, g, b))) for i in range(3))
        luma = 0.2126 * r + 0.7152 * g + 0.0722 * b
        sat = p.get("saturation", 1.0)
        r, g, b = (luma + (v - luma) * sat for v in (r, g, b))
    curves = p["curves"] if "curves" in p else {"r": p["curve"], "g": p["curve"], "b": p["curve"]}
    ro = p.get("highlight_rolloff", {"start": 0.8, "strength": 0.0})
    lift = p.get("black_lift", 0.0)
    lifts = lift if isinstance(lift, list) else [lift] * 3
    out = []
    for v, ch, l in zip((r, g, b), "rgb", lifts):
        v = rolloff(apply_curve(v, curves[ch]), ro["start"], ro["strength"])
        out.append(clamp01(l + v * (1 - l)))
    return out


def render_cube(p):
    lines = [f'TITLE "{p.get("title", p["id"])}"', f"LUT_3D_SIZE {SIZE}",
             "DOMAIN_MIN 0.0 0.0 0.0", "DOMAIN_MAX 1.0 1.0 1.0"]
    n = SIZE - 1
    for b in range(SIZE):
        for g in range(SIZE):
            for r in range(SIZE):  # red index fastest
                lines.append(" ".join(f"{v:.6f}" for v in grade((r / n, g / n, b / n), p)))
    return "\n".join(lines) + "\n"


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("params", nargs="+", help="stock parameter JSON files")
    ap.add_argument("--out", required=True, help="output directory for .cube files")
    args = ap.parse_args()
    os.makedirs(args.out, exist_ok=True)
    for path in args.params:
        with open(path) as f:
            p = json.load(f)
        dest = os.path.join(args.out, p["id"] + ".cube")
        with open(dest, "w") as f:
            f.write(render_cube(p))
        print("wrote", dest)


if __name__ == "__main__":
    main()
