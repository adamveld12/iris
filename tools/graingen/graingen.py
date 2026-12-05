#!/usr/bin/env python3
"""Generate the tileable film grain texture: 256x256 RGB, layer-correlated, spatially filtered Gaussian noise (stdlib only)."""
import argparse
import math
import os
import random

SIZE = 256
SIGMAS = (1.0, 1.0, 1.4)  # Gaussian sigma in texels per layer (R, G, B); blue-layer grain is coarser
CORR = ((1.0, 0.6, 0.4), (0.6, 1.0, 0.5), (0.4, 0.5, 1.0))  # layer correlation (estimates)
SCALE = 40.0  # byte = 128 + SCALE * v; the shader decodes v = (byte - 128) / SCALE


def blur_periodic(img, sigma):
    """Separable Gaussian with a truncated kernel (4 sigma), wrapping at the edges so the result tiles."""
    r = math.ceil(4 * sigma)
    k = [math.exp(-0.5 * (i / sigma) ** 2) for i in range(-r, r + 1)]
    k = [v / sum(k) for v in k]
    rows = [[sum(k[j] * row[(x + j - r) % SIZE] for j in range(2 * r + 1)) for x in range(SIZE)] for row in img]
    return [[sum(k[j] * rows[(y + j - r) % SIZE][x] for j in range(2 * r + 1)) for x in range(SIZE)] for y in range(SIZE)]


def normalise(flat):
    mean = sum(flat) / len(flat)
    std = math.sqrt(sum((v - mean) ** 2 for v in flat) / len(flat))
    return [(v - mean) / std for v in flat]


def cholesky(m):
    n = len(m)
    l = [[0.0] * n for _ in range(n)]
    for i in range(n):
        for j in range(i + 1):
            s = m[i][j] - sum(l[i][k] * l[j][k] for k in range(j))
            l[i][j] = math.sqrt(s) if i == j else s / l[j][j]
    return l


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("--out", default="assets/grain/grain.rgb")
    ap.add_argument("--seed", type=int, default=1)
    args = ap.parse_args()
    rng = random.Random(args.seed)
    layers = []
    for sigma in SIGMAS:
        img = [[rng.gauss(0, 1) for _ in range(SIZE)] for _ in range(SIZE)]
        layers.append(normalise([v for row in blur_periodic(img, sigma) for v in row]))
    l = cholesky(CORR)
    mixed = [normalise([sum(l[i][j] * layers[j][n] for j in range(i + 1)) for n in range(SIZE * SIZE)]) for i in range(3)]
    data = bytearray()
    for n in range(SIZE * SIZE):
        data += bytes(min(255, max(0, round(128 + SCALE * mixed[c][n]))) for c in range(3))
    os.makedirs(os.path.dirname(args.out) or ".", exist_ok=True)
    with open(args.out, "wb") as f:
        f.write(data)


if __name__ == "__main__":
    main()
