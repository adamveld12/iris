# Vision3 50D (`vision3_50d@3`)

Source: KODAK VISION3 50D Color Negative Film 5203 / 7203, Technical Data H-1-5203t, July 2015 (vector charts), https://www.kodak.com/content/products-brochures/Film/VISION3-50D-Color-Negative-Film-7203-TECHNICAL-DATA.pdf (the 2022 and 2026 editions embed bitmaps). The PDF is committed as `datasheet.pdf` in this directory (by decision). The November 2011 edition gives identical curve data (checked: same CSVs). Digitised with `datasheet.py` and `spec.json`:

```
python3 tools/lutgen/datasheet.py tools/lutgen/data/vision3_50d/spec.json tools/lutgen/data/vision3_50d/datasheet.pdf --out tools/lutgen/data/vision3_50d
```

Curves are read exactly from the PDF's paths; accuracy is that of the tick calibration (about +-0.01 density, +-0.1 stop, a few percent on the log granularity and MTF axes). Camera stop 0 is assumed to be 18% grey. The sensitometry curve ends at +-7.5 stops; the table is flat past its ends.

**50D numbers** (density at stop 0, gamma between -2 and +2 stops, D-min; R/G/B): D 0.93/1.44/1.68, gamma 0.48/0.58/0.55, D-min 0.17/0.58/0.85 (including the mask). Old parametric curve: all layers gamma 0.646, D-min 0.05. The rest of the model (`dye`, `print`, `saturation`, `grey`, `reference`) is kept from `@2`, `wb` (all zero) is dropped. No neutral-ramp fix was needed: the red layer's lower gamma leaves the ramp slightly cyan in the highlights (R 0.60 vs G 0.64 at +1 stop) and warm in the shadows, within 0.06 of the old neutral ramp (`--check` 0.0618); copying green's print curve to red and blue was tried and made no difference, so the print stage is unchanged. The look follows the datasheet contrast (steeper toe, a longer straight line than the old curve).

**Grain** (`grainStops` in `Stock.kt`): rms granularity is 1000 x sigma D (48 um aperture). Reading the granularity chart at each layer's mid-grey density (0.93/1.44/1.68, reached at log exposure about 2.48/2.46/2.34), sigma D is 0.0046 R, 0.0044 G, 0.0092 B. Divided by each layer's slope at stop 0 (central difference over +-1 stop of the sensitometry: 0.147/0.174/0.167 density per stop) that is 0.031/0.026/0.055 stops at 48 um, mean 0.037. With the shader's 48 um aperture factor (std falls by `grainUm` / 12) the per-texel sigma is 0.037 x 12 / `grainUm` = 0.075 stops at `grainUm` 6 (0.045 at 10). The datasheet gives no grain size, so `grainUm` stays 6 (an estimate; only the product matters for the measured aperture noise). Previous estimate was 0.06.

**Halation / sharpness**: not derived. `halation` and `halationMm` stay estimates (the datasheet gives no halation figure; the MTF starts at 3.5 cycles/mm and shows no low-frequency drop). `mtf.csv` is kept for a future sharpness parameter: 50% response at about 36/44/37 cycles/mm R/G/B (emulsion scatter sigma 5.2/4.3/5.1 um). The curve-to-layer mapping is from the R/G/B labels at the curve ends (drawings 47/45/46), not drawing order; the 500T spec assigns by drawing order and should be re-checked the same way.

## Halation (MTF fit)

Fitted `(G(s0) + k G(s)) / (1 + k)` (two Gaussians, normalised at 0 cycles/mm) to `mtf.csv` below 30 cycles/mm, per layer. No low-frequency drop: k fits 0 (the curve sits at or above 100%% from adjacency). The base has rem-jet backing, so `halation` is a faint 0.02/0.006/0.001, an upper bound rather than a measurement.
