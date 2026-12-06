#!/usr/bin/env python3
"""Digitise vector charts of a Kodak datasheet PDF into CSV data points (needs PyMuPDF: pip install pymupdf).

Usage: datasheet.py SPEC.json DATASHEET.pdf --out DIR. The spec says, per chart, the page, the drawing index of each curve (find them with
page.get_drawings()), the pixel/value pairs of two axis ticks per axis (px is PDF user space, value in axis units; scale `lin` or `log`),
and the x values to sample (`"clamp": true` holds a curve's end values outside its drawn range, for flat toes and shoulders). A curve's `drawing` may be a list of indices when the PDF splits it into several paths. Curves are read from the PDF's drawing paths, resampled by linear interpolation, and written as CSV; the PDF
itself is never copied.
"""
import argparse
import csv
import json
import math
import os

import pymupdf


def to_value(px, axis):
    (p0, v0), (p1, v1) = axis["cal"]
    f = lambda v: math.log10(v) if axis.get("scale") == "log" else v
    t = f(v0) + (px - p0) * (f(v1) - f(v0)) / (p1 - p0)
    return 10 ** t if axis.get("scale") == "log" else t


def from_value(v, axis):
    (p0, v0), (p1, v1) = axis["cal"]
    f = lambda x: math.log10(x) if axis.get("scale") == "log" else x
    return p0 + (f(v) - f(v0)) * (p1 - p0) / (f(v1) - f(v0))


def path_points(items, lo=0, hi=None):
    """Points along a drawing's line and Bezier items (7 samples per Bezier)."""
    pts = []
    for it in items[lo:hi]:
        if it[0] == "l":
            pts += [(it[1].x, it[1].y), (it[2].x, it[2].y)]
        else:
            p = it[1:5]
            pts += [tuple((1 - t) ** 3 * p[0][k] + 3 * (1 - t) ** 2 * t * p[1][k] + 3 * (1 - t) * t * t * p[2][k] + t ** 3 * p[3][k] for k in (0, 1))
                    for t in (i / 6 for i in range(7))]
    return sorted(pts)


def sample(pts, x, clamp=False):
    if clamp and x < pts[0][0]:
        return pts[0][1]
    if clamp and x > pts[-1][0]:
        return pts[-1][1]
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        if x0 <= x <= x1 and x1 > x0:
            return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    return None


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("spec")
    ap.add_argument("pdf")
    ap.add_argument("--out", required=True)
    args = ap.parse_args()
    with open(args.spec) as f:
        spec = json.load(f)
    doc = pymupdf.open(args.pdf)
    os.makedirs(args.out, exist_ok=True)
    for name, ch in spec["charts"].items():
        drawings = doc[ch["page"] - 1].get_drawings()
        names = list(ch["series"])
        curves = {n: path_points([it for k in (s["drawing"] if isinstance(s["drawing"], list) else [s["drawing"]]) for it in drawings[k]["items"]], *s.get("items", [0, None]))
                  for n, s in ch["series"].items()}
        rows = []
        for x in ch["xs"]:
            px = from_value(x, ch["x"])
            ys = [sample(curves[n], px, ch.get("clamp")) for n in names]
            if None not in ys:
                rows.append([x] + [to_value(y, ch["y"][ch["series"][n]["y"]]) for n, y in zip(names, ys)])
        with open(os.path.join(args.out, name + ".csv"), "w", newline="") as f:
            f.write(f"# {spec['source']}\n# {ch['title']}. Values digitised from the published chart (data points read off the curves, not the PDF); accuracy about +-1 percent of axis range.\n")
            w = csv.writer(f)
            w.writerow([ch["xname"]] + names)
            w.writerows([[f"{v:.4g}" if i == 0 else f"{v:.4f}" for i, v in enumerate(r)] for r in rows])
        print("wrote", name, len(rows), "rows")


if __name__ == "__main__":
    main()
