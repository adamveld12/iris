# lutgen

Generates the Iris stock LUTs (33³ `.cube`, Adobe/Resolve format) from parameter files. Python 3, stdlib only.

```
python3 tools/lutgen/lutgen.py assets/luts/params/*.json --out assets/luts/
python3 tools/lutgen/lutgen.py assets/luts/params/*.json --check   # neutral ramp error vs each stock's reference look
```

Each `assets/luts/params/<id>.json` produces `assets/luts/<id>.cube`. Ids are versioned (e.g. `vision3_500t@3`).

**Input domain:** log exposure, not display gamma. Per channel `x = (log2(c / 0.18) + 8) / 14`, i.e. -8..+6 stops around grey, 0.18 at 8/14. `GREY`, `STOPS_BELOW`, `STOPS_RANGE` mirror `LOG_EXP_*` in `app/.../Transfer.kt`; change both together. The output is the display image (gamma 2.2).

**Model per voxel** (`kind` `negative` or `reversal`; `monochrome` first mixes the channels with `weights`):
1. `wb` (stops per channel) and `mixer` (3x3, linear exposure) on the scene exposure.
2. `neg`: density curve per layer vs log10 exposure: softplus toe (`toe` sharpness, `x0` knee position), slope `gamma`, shoulder (`shoulder` sharpness) saturating at `dmax`, base `dmin`. A reversal layer gets less dense with more exposure.
3. `dye` (3x3): inter-layer crosstalk in density, `D' = M·D`.
4. Negative: `print` curve (same shape parameters) of `light - D'`; reversal: `D' - light`. `light` (printer lights / projector) is solved per stock so that mid-grey shows as `grey` (display RGB).
5. Display `10^(-P/2.2)`, then `saturation` about luma.

Every parameter of `neg` and `print` is one number or `[r, g, b]`. `reference` is the previous look's neutral ramp (display RGB at -6..+2 stops); `--check` prints the max abs display error over -4..+2 stops. The curve parameters were fitted offline to that ramp (and to chroma patches for `saturation`), they are not measured from film.
