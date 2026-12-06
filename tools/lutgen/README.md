# lutgen

Generates the Iris stock LUTs (33³ `.cube`, Adobe/Resolve format) from parameter files. Python 3, stdlib only.

```
python3 tools/lutgen/lutgen.py assets/luts/params/*.json --out assets/luts/
python3 tools/lutgen/lutgen.py assets/luts/params/*.json --check   # neutral ramp error vs each stock's reference look
```

Each `assets/luts/params/<id>.json` produces `assets/luts/<id>.cube`. Ids are versioned (e.g. `vision3_500t@5`).

**Input domain:** log exposure, not display gamma. Per channel `x = (log2(c / 0.18) + 8) / 14`, i.e. -8..+6 stops around grey, 0.18 at 8/14. `GREY`, `STOPS_BELOW`, `STOPS_RANGE` mirror `LOG_EXP_*` in `app/.../Transfer.kt`; change both together. The output is the display image (gamma 2.2).

**Model per voxel** (`kind` `negative` or `reversal`; `monochrome` first mixes the channels with `weights`):
1. `wb` (stops per channel) and `mixer` (3x3, linear exposure) on the scene exposure.
2. `neg`: density curve per layer vs log10 exposure: softplus toe (`toe` sharpness, `x0` knee position), slope `gamma`, shoulder (`shoulder` sharpness) saturating at `dmax`, base `dmin`. A reversal layer gets less dense with more exposure.
3. `dye` (3x3): inter-layer crosstalk in density, `D' = M·D`.
4. Negative: `print` curve (parametric, or a datasheet table, see below) of `light - D'`; reversal: `D' - light`. `light` (printer lights / projector) is solved per stock so that mid-grey shows as `grey` (display RGB).
5. Display `10^(-P/2.2)`, then `saturation` about luma.

Every parameter of `neg` and `print` is one number or `[r, g, b]`. `reference` is the previous look's neutral ramp (display RGB at -6..+2 stops); `--check` prints the max abs display error over -4..+2 stops. The parametric curve parameters were fitted offline to that ramp (and to chroma patches for `saturation`), they are not measured from film; stocks built from a datasheet (below) take their curves from Kodak's measurements and only `mixer`, `dye`, `saturation` and `light` are fitted.

## Stocks from a Kodak datasheet

All stocks except `kodachrome_inspired` (no current datasheet; it keeps a parametric curve) take their `neg` curve from a datasheet table, and the Vision3 negatives (50D, 200T, 250D, 500T) print through the measured Kodak Vision 2383 print table (`data/print_2383`). The rest of the model (`mixer`, `dye`, `saturation`) is unchanged.

**Tables.** `neg` or `print` can be `{"table": "data/<stock>/sensitometry.csv"}` instead of the parametric curve, linearly interpolated and flat past the ends. Optional keys on the same object:
- `columns`: which table column each layer uses, e.g. `[0, 1, 1]` for the 2383 print (blue uses green's curve so the neutral ramp stays neutral). Default `[0, 1, 2]`.
- `shape`: a column index; each layer keeps its own density at grey but follows that column's curve around it (Ektachrome uses green's shape, `"shape": 1`).

Table formats (`#` lines are comments):
- header `stops,R,G,B`: density per layer vs camera stops (0 = mid-grey);
- header `log_exposure,R,G,B`: density vs log10 exposure (lux-seconds), converted to stops; used for the print table and the Ektachrome curves, whose datasheet has no camera-stops chart;
- header `stops,D` (single column): one curve for all three layers, used for Tri-X.

A table that already falls with exposure (a reversal stock) is not flipped like the parametric reversal curve.

**Digitising** (`datasheet.py`, needs `pip install pymupdf`): Kodak's older datasheets (e.g. July 2015 editions) draw their charts as vector paths, so curves are read exactly from the PDF, not traced from pixels (the 2022 and 2026 editions embed the charts as bitmaps). `data/<stock>/spec.json` names the source, each chart's page, the drawing index of each curve and two ticks per axis; run

```
python3 tools/lutgen/datasheet.py tools/lutgen/data/<stock>/spec.json tools/lutgen/data/<stock>/datasheet.pdf --out tools/lutgen/data/<stock>
```

Spec features beyond the basics:
- `drawing` may be a list of indices when the PDF splits one curve into several paths; `items` `[from, to]` picks part of a drawing's path (for charts that draw two curves in one path).
- `"clamp": true` (per chart) holds a curve's end values outside the drawn range, for flat toes and shoulders.
- `xname` `log_exposure` or `stops` sets the table's header; a chart with one series gives a single-column `stops,D` table.
- Axis calibrations accept `"scale": "log"` (granularity sigma, MTF).

The CSVs (data points only) are the source of truth; each stock's `datasheet.pdf` is committed next to them. The `source` field of `spec.json` is copied into the CSV comment header. Accuracy: axis calibration is from tick marks, so about +-0.01 density, +-0.1 stop, a few percent on the log granularity and MTF axes. Camera stop 0 is assumed to be 18% grey. For another stock: find drawing indices with `page.get_drawings()`, copy a spec, fill in the ticks.

## Stock data

Each stock's numbers, provenance and decisions (grain, halation, layer identification) are in its `NOTES.md`.

| Stock | Notes | Datasheet edition | Source |
|---|---|---|---|
| Vision3 50D | [`vision3_50d`](data/vision3_50d/NOTES.md) | H-1-5203t, July 2015 | kodak.com |
| Vision3 200T | [`vision3_200t`](data/vision3_200t/NOTES.md) | H-1-5213t, July 2015 | kodak.com |
| Vision3 250D | [`vision3_250d`](data/vision3_250d/NOTES.md) | H-1-5207t, April 2009 | mirror (juneleung.github.io/filmdoc) |
| Vision3 500T | [`vision3_500t`](data/vision3_500t/NOTES.md) | H-1-5219t, July 2015 | kodak.com |
| Ektachrome 100D | [`ektachrome_100d`](data/ektachrome_100d/NOTES.md) | H1-7294t, September 2018 | mirror (macodirect.de); stop axis from the 2024 kodak.com sell sheet |
| Tri-X (reversal 7266) | [`tri_x`](data/tri_x/NOTES.md) | H-1-7266t, July 2015 | kodak.com |
| Kodak Vision 2383 print | [`print_2383`](data/print_2383/NOTES.md) | H-1-2383t, July 2015 | mirror (juneleung.github.io/filmdoc) |
| Kodachrome-inspired | none (parametric) | n/a | n/a |
