# Vision3 200T (5213 / 7213) from the Kodak datasheet

**Source:** KODAK VISION3 200T Color Negative Film 5213 / 7213, Technical Data H-1-5213t, July 2015 (https://www.kodak.com/content/products-brochures/Film/VISION3-200T-Color-Negative-Film-7213-TECHNICAL-DATA.pdf), committed as `datasheet.pdf` next to this file. Charts are vector paths, read exactly from the PDF with `tools/lutgen/datasheet.py` and `spec.json` (sensitometry, granularity and MTF on pages 3 and 4; drawing indices and ticks in the spec). Accuracy as for 500T: about +-0.01 density, +-0.1 stop, a few percent on the log granularity and MTF axes. Camera stop 0 is assumed to be 18% grey.

**Layer identification:** the curves are all black. R/G/B were told apart by position and the chart labels: on the sensitometric and granularity charts R is lowest, B highest; on the MTF chart the labels show R as the LOWEST response (20% at 75 cycles/mm) and B the highest, the opposite of what the README says for 500T. In the granularity chart the thick lines are sigma D and the thin lines density.

**200T numbers** (density at stop 0, gamma between -2 and +2 stops per log10 exposure, D-min; R/G/B): D 0.86/1.36/1.60, gamma 0.48/0.56/0.54, D-min 0.18/0.58/0.85 (including the mask). Old parametric curve: all layers gamma 0.693, D-min 0.3. `wb` was dropped (the real layer speeds are in the curves), like 500T.

**Print / neutral ramp:** the layer gammas are almost the same as 500T's, so the 200T print curve is 500T's (gamma 3.27/2.95/2.95, i.e. blue copies green, R-specific D-min and toe) instead of the old fitted one. `mixer`, `dye`, `saturation`, `grey` and `reference` are unchanged from `vision3_200t@2`. `--check` max ramp error against the previous look: 0.0920 (500T@4: 0.1467). The remaining difference is the datasheet's contrast (deeper shadows, a slightly cool highlight roll-off from the red curve flattening), kept on purpose as for 500T. No further neutral-ramp tuning was done.

**Grain** (`grainStops` in `Stock.kt`): rms granularity is 1000 x sigma D (48 um aperture). Mid-grey density (R 0.859, G 1.362, B 1.600) is reached on the granularity chart at log exposure 2.47/2.50/2.37, where the datasheet gives sigma D 0.0059 R, 0.0067 G, 0.0146 B. Divided by each layer's slope at stop 0 (0.143/0.166/0.160 density per stop) that is 0.041/0.040/0.091 stops at 48 um, mean 0.0575. Per-texel sigma = 0.0575 x 12 / `grainUm` = 0.086 stops at `grainUm` 8 (the existing value; the datasheet gives no grain size, so it stays an estimate). Was 0.08.

**Halation / sharpness:** not derived. The MTF chart (50% response at about R 40 / G 55 / B 70 cycles/mm in the digitised data, rising above 100% before the roll-off) starts at 3 cycles/mm and shows no low-frequency drop, so it says nothing about halation; the datasheet has no halation figure. `halation` and `halationMm` stay estimates. The MTF data is kept in `mtf.csv`.

## Halation (MTF fit)

Fitted `(G(s0) + k G(s)) / (1 + k)` (two Gaussians, normalised at 0 cycles/mm) to `mtf.csv` below 30 cycles/mm, per layer. No low-frequency drop: k fits 0 (adjacency lifts the curve above 100%%). Rem-jet backing; `halation` is a faint 0.02/0.006/0.001, an upper bound.
