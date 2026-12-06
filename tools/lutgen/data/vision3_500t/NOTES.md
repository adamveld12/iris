# Vision3 500T (5219 / 7219, `vision3_500t@5`) from the Kodak datasheet

**Source:** KODAK VISION3 500T Color Negative Film 5219 / 7219 / SO-219, Technical Data H-1-5219t, **July 2015**, https://www.kodak.com/content/products-brochures/Film/VISION3-500T-Color-Negative-Film-7219-TECHNICAL-DATA.pdf. Supplied by the maintainer (a copy of the Kodak edition) and committed as `datasheet.pdf` in this folder, named in the `source` field of `spec.json`. Its charts are vector paths, read exactly with `tools/lutgen/datasheet.py` and `spec.json` (sensitometry, granularity and MTF on pages 3 and 4):

```
python3 tools/lutgen/datasheet.py tools/lutgen/data/vision3_500t/spec.json tools/lutgen/data/vision3_500t/datasheet.pdf --out tools/lutgen/data/vision3_500t
```

Accuracy: about +-0.01 density, +-0.1 stop, a few percent on the log granularity and MTF axes. Camera stop 0 is assumed to be 18% grey.

**500T numbers** (density at stop 0, gamma between -2 and +2 stops, D-min; R/G/B): D 0.90/1.42/1.64, gamma 0.47/0.56/0.54, D-min 0.19/0.59/0.84 (including the mask). Old parametric curve: all layers gamma 0.667, D-min 0.05. `wb` was dropped (the real layer speeds are in the curves). Since `vision3_500t@5` the negative prints through the measured 2383 table (`data/print_2383`) with `columns` `[0, 1, 1]`, so blue uses green's print curve and the neutral ramp stays neutral (earlier versions used a fitted print curve that copied green's).

**Grain** (`grainStops` in `Stock.kt`): rms granularity is 1000 x sigma D (density standard deviation, 48 um aperture). At mid-grey density the datasheet gives sigma D 0.0063 R, 0.0079 G, 0.0199 B. Divided by each layer's slope there (0.143/0.167/0.161 density per stop) that is 0.044/0.047/0.124 stops at 48 um, mean 0.072. The shader's grain is Gaussian-filtered noise with sigma = `grainUm` (one texel); averaged over a 48 um circular aperture its std falls by `grainUm / 12`, so the per-texel sigma is 0.072 x 12 / `grainUm` = 0.086 stops at `grainUm` 10. The datasheet gives no grain size, so `grainUm` stays 10 (an estimate; only the product matters for the measured aperture noise).

**Halation / sharpness**: not derived. The MTF charts (R/G/B 50% response at 60/53/35 cycles/mm, i.e. emulsion scatter sigma 3.1/3.6/5.4 um, red sharpest) start at 3 cycles/mm and show no low-frequency drop, so they say nothing about halation (a broad, faint spread); the datasheet has no halation figure, and the 2026 edition replaced the rem-jet layer by an anti-halation undercoat. `halation` and `halationMm` stay estimates. The MTF data is kept in `mtf.csv` for a future sharpness parameter.

## Halation (MTF fit)

Fitted `(G(s0) + k G(s)) / (1 + k)` (two Gaussians, normalised at 0 cycles/mm) to `mtf.csv` below 30 cycles/mm, per layer. No low-frequency drop: k fits 0 (adjacency lifts the curve above 100%%). Rem-jet backing; `halation` is a faint 0.02/0.006/0.001, an upper bound.
