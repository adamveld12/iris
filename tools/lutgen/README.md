# lutgen

Generates the Iris stock LUTs (33³ `.cube`, Adobe/Resolve format) from parameter files. Python 3, stdlib only.

```
python3 tools/lutgen/lutgen.py assets/luts/params/*.json --out assets/luts/
python3 tools/lutgen/lutgen.py assets/luts/params/*.json --check   # neutral ramp error vs each stock's reference look
```

Each `assets/luts/params/<id>.json` produces `assets/luts/<id>.cube`. Ids are versioned (e.g. `vision3_500t@4`).

**Input domain:** log exposure, not display gamma. Per channel `x = (log2(c / 0.18) + 8) / 14`, i.e. -8..+6 stops around grey, 0.18 at 8/14. `GREY`, `STOPS_BELOW`, `STOPS_RANGE` mirror `LOG_EXP_*` in `app/.../Transfer.kt`; change both together. The output is the display image (gamma 2.2).

**Model per voxel** (`kind` `negative` or `reversal`; `monochrome` first mixes the channels with `weights`):
1. `wb` (stops per channel) and `mixer` (3x3, linear exposure) on the scene exposure.
2. `neg`: density curve per layer vs log10 exposure: softplus toe (`toe` sharpness, `x0` knee position), slope `gamma`, shoulder (`shoulder` sharpness) saturating at `dmax`, base `dmin`. A reversal layer gets less dense with more exposure.
3. `dye` (3x3): inter-layer crosstalk in density, `D' = M·D`.
4. Negative: `print` curve (same shape parameters) of `light - D'`; reversal: `D' - light`. `light` (printer lights / projector) is solved per stock so that mid-grey shows as `grey` (display RGB).
5. Display `10^(-P/2.2)`, then `saturation` about luma.

Every parameter of `neg` and `print` is one number or `[r, g, b]`. `reference` is the previous look's neutral ramp (display RGB at -6..+2 stops); `--check` prints the max abs display error over -4..+2 stops. The curve parameters were fitted offline to that ramp (and to chroma patches for `saturation`), they are not measured from film.

## Stocks from a Kodak datasheet

`neg` can be `{"table": "data/<stock>/sensitometry.csv"}` instead of the parametric curve: per-layer density vs camera stops (0 = mid-grey), linearly interpolated, flat past the ends. The rest of the model (`mixer`, `dye`, `print`, `saturation`) is unchanged. Only `vision3_500t@4` does this so far.

**Digitising** (`datasheet.py`, needs `pip install pymupdf`): Kodak's older datasheets (e.g. July 2015 H-1-5219t) draw their charts as vector paths, so curves are read exactly from the PDF, not traced from pixels (the 2022 and 2026 editions embed the charts as bitmaps). `data/<stock>/spec.json` names the source, each chart's page, the drawing index of each curve and two ticks per axis; run

```
python3 tools/lutgen/datasheet.py tools/lutgen/data/vision3_500t/spec.json <datasheet.pdf> --out tools/lutgen/data/vision3_500t
```

The CSVs (data points only; the PDF is never committed) are the source of truth. Accuracy: axis calibration is from tick marks, so about +-0.01 density, +-0.1 stop, a few percent on the log granularity and MTF axes. Camera stop 0 is assumed to be 18% grey. For another stock: find drawing indices with `page.get_drawings()`, copy the spec, fill in the ticks.

**500T numbers** (density at stop 0, gamma between -2 and +2 stops, D-min; R/G/B): D 0.90/1.42/1.64, gamma 0.47/0.56/0.54, D-min 0.19/0.59/0.84 (including the mask). Old parametric curve: all layers gamma 0.667, D-min 0.05. Because the real layer gammas differ, the blue print curve now copies green's so the neutral ramp stays neutral, and `wb` was dropped (the real layer speeds are in the curves).

**Grain** (`grainStops` in `Stock.kt`): rms granularity is 1000 x sigma D (density standard deviation, 48 um aperture). At mid-grey density the datasheet gives sigma D 0.0063 R, 0.0079 G, 0.0199 B. Divided by each layer's slope there (0.143/0.167/0.161 density per stop) that is 0.044/0.047/0.124 stops at 48 um, mean 0.072. The shader's grain is Gaussian-filtered noise with sigma = `grainUm` (one texel); averaged over a 48 um circular aperture its std falls by `grainUm / 12`, so the per-texel sigma is 0.072 x 12 / `grainUm` = 0.086 stops at `grainUm` 10. The datasheet gives no grain size, so `grainUm` stays 10 (an estimate; only the product matters for the measured aperture noise).

**Halation / sharpness**: not derived. The MTF charts (R/G/B 50% response at 60/53/35 cycles/mm, i.e. emulsion scatter sigma 3.1/3.6/5.4 um, red sharpest) start at 3 cycles/mm and show no low-frequency drop, so they say nothing about halation (a broad, faint spread); the datasheet has no halation figure, and the 2026 edition replaced the rem-jet layer by an anti-halation undercoat. `halation` and `halationMm` stay estimates. The MTF data is kept in `mtf.csv` for a future sharpness parameter.
