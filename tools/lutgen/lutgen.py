#!/usr/bin/env python3
"""Generate 33^3 .cube LUTs (input: log exposure) from stock parameter files (stdlib only)."""
import argparse
import bisect
import csv
import json
import math
import os

SIZE = 33
IDENTITY = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
GREY, STOPS_BELOW, STOPS_RANGE = 0.18, 8, 14  # LUT input = log exposure; mirrors LOG_EXP_* in Transfer.kt
LOG2 = math.log10(2)
GAMMA = 2.2  # display encoding, as in the app


def clamp01(x):
    return min(1.0, max(0.0, x))


def ch(v, i):
    """A per-channel parameter: one number for all channels, or [r, g, b]."""
    return v[i] if isinstance(v, list) else v


def table_dens(h, t, i, shape=None):
    """Density of layer i at log10 exposure h from a datasheet table (stops from grey, one column per layer; `columns` in `dens` lets a layer use another's column), linearly interpolated, flat past the ends.
    With `shape` (a column index) layer i keeps its own density at grey but follows that column's curve around it, which keeps the neutral ramp neutral."""
    xs = t["stops"]

    def col(j, s):
        k = min(max(bisect.bisect_right(xs, s), 1), len(xs) - 1)
        ys = t["density"][j]
        return ys[k - 1] + (ys[k] - ys[k - 1]) * (s - xs[k - 1]) / (xs[k] - xs[k - 1])

    s = min(max(h / LOG2, xs[0]), xs[-1])
    return col(i, s) if shape is None else col(i, 0) + col(shape, s) - col(shape, 0)


def load_table(path):
    """A datasheet CSV (`#` comment lines, header `stops,R,G,B` or `log_exposure,R,G,B` (log10 E, converted to stops), or `stops,D` for a monochrome stock) as a table for `table_dens`."""
    with open(os.path.join(os.path.dirname(__file__), path)) as f:
        head, *rows = csv.reader(line for line in f if not line.startswith("#"))
    cols = list(zip(*[[float(v) for v in r] for r in rows]))
    return {"stops": [v / LOG2 for v in cols[0]] if head[0] == "log_exposure" else cols[0], "density": cols[1:4] if len(cols) > 2 else cols[1:] * 3}


def dens(h, c, i):
    """Density at log10 exposure h: from the stock's datasheet `table` if it has one, else a softplus toe (sharpness `toe`), slope `gamma`, then a shoulder (sharpness `shoulder`) saturating at `dmax`."""
    if "table" in c:
        return table_dens(h, c["table"], ch(c.get("columns", [0, 1, 2]), i), c.get("shape"))
    k = ch(c["toe"], i)
    z = k * (h - ch(c.get("x0", 0.0), i))
    y = ch(c["gamma"], i) * (max(z, 0.0) + math.log10(1 + 10 ** -abs(z))) / k
    dmin, rng, sh = ch(c["dmin"], i), ch(c["dmax"], i) - ch(c["dmin"], i), ch(c["shoulder"], i)
    return dmin + y / (1 + (y / rng) ** sh) ** (1 / sh)


def matvec(m, v):
    return [sum(m[i][j] * x for j, x in enumerate(v)) for i in range(3)]


def densities(lin, p):
    """Scene exposure (linear, grey = 0.18) to dye densities: camera mixer, per-layer curve, dye crosstalk."""
    lin = matvec(p.get("mixer", IDENTITY), lin)
    sign = -1 if p["kind"] == "reversal" and "table" not in p["neg"] else 1  # a parametric reversal layer gets less dense with more exposure; a datasheet table already falls
    d = [dens(sign * math.log10(max(v, 2 ** -16) / GREY), p["neg"], i) for i, v in enumerate(lin)]
    return matvec(p.get("dye", IDENTITY), d)


def exposure(x, p):
    """Linear scene exposure of a LUT input channel triple (log exposure 0..1); a monochrome stock mixes the channels first."""
    lin = [GREY * 2 ** (v * STOPS_RANGE - STOPS_BELOW) for v in x]
    if p.get("monochrome"):
        w = p.get("weights", [0.3, 0.59, 0.11])
        return [sum(a * b for a, b in zip(lin, w))] * 3
    return [v * 2 ** w for v, w in zip(lin, p.get("wb", [0, 0, 0]))]


def lights(p):
    """Printer lights (negative: print exposure offset; reversal: projector light) that put mid-grey at `grey` on screen."""
    d = densities(exposure([STOPS_BELOW / STOPS_RANGE] * 3, p), p)
    out = []
    for i, g in enumerate(p.get("grey", [GREY ** (1 / GAMMA)] * 3)):
        target = -GAMMA * math.log10(g)  # print density that shows g
        if p["kind"] == "reversal":
            out.append(d[i] - target)
            continue
        lo, hi = -10.0, 10.0
        for _ in range(60):
            mid = (lo + hi) / 2
            lo, hi = (mid, hi) if dens(mid, p["print"], i) < target else (lo, mid)
        out.append((lo + hi) / 2 + d[i])
    return out


def grade(x, p, lt):
    d = densities(exposure(x, p), p)
    if p["kind"] == "negative":
        d = [dens(lt[i] - v, p["print"], i) for i, v in enumerate(d)]  # the print is exposed through the negative
    else:
        d = [v - lt[i] for i, v in enumerate(d)]
    r, g, b = (10 ** (-v / GAMMA) for v in d)  # transmittance, display encoded
    luma = 0.2126 * r + 0.7152 * g + 0.0722 * b
    sat = p.get("saturation", 1.0)
    return [clamp01(luma + (v - luma) * sat) for v in (r, g, b)]


def render_cube(p):
    lines = [f'TITLE "{p.get("title", p["id"])}"', f"LUT_3D_SIZE {SIZE}",
             "DOMAIN_MIN 0.0 0.0 0.0", "DOMAIN_MAX 1.0 1.0 1.0"]
    n, lt = SIZE - 1, lights(p)
    for b in range(SIZE):
        for g in range(SIZE):
            for r in range(SIZE):  # red index fastest
                lines.append(" ".join(f"{v:.6f}" for v in grade((r / n, g / n, b / n), p, lt)))
    return "\n".join(lines) + "\n"


def ramp_error(p):
    """Max abs display error of the neutral ramp against `reference` (the previous look at -6..+2 stops, RGB each), over -4..+2 stops."""
    lt, err = lights(p), 0.0
    for stop, ref in zip(range(-6, 3), p["reference"]):
        if stop >= -4:
            x = (stop + STOPS_BELOW) / STOPS_RANGE
            err = max(err, *(abs(a - b) for a, b in zip(grade((x,) * 3, p, lt), ref)))
    return err


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("params", nargs="+", help="stock parameter JSON files")
    ap.add_argument("--out", help="output directory for .cube files")
    ap.add_argument("--check", action="store_true", help="print the neutral ramp error against each stock's reference look instead of writing LUTs")
    args = ap.parse_args()
    for path in args.params:
        with open(path) as f:
            p = json.load(f)
        for stage in ("neg", "print"):
            if "table" in p.get(stage, {}):
                p[stage]["table"] = load_table(p[stage]["table"])
        if args.check:
            print(f"{p['id']}: max ramp error {ramp_error(p):.4f}")
            continue
        os.makedirs(args.out, exist_ok=True)
        dest = os.path.join(args.out, p["id"] + ".cube")
        with open(dest, "w") as f:
            f.write(render_cube(p))
        print("wrote", dest)


if __name__ == "__main__":
    main()
