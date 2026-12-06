# KODAK VISION Color Print Film 2383 (digitised, applied to the Vision3 negatives)

## Provenance
- Datasheet: KODAK VISION Color Print Film / 2383, Technical Data **H-1-2383t, July 2015** (7 pages, Acrobat Distiller 9.5.2; the curves are on page 5). Committed as `datasheet.pdf`.
- Fetched from the public mirror https://juneleung.github.io/filmdoc/Kodak/Print/2383_ti2397.pdf (kodak.com blocks automated fetches, so it was not tried). Not compared byte-for-byte with Kodak's original. A March 2005 edition (`lab_h12383t.pdf` on the same mirror, covers 2383 and 3383) also exists; the 2015 one was chosen to match the 500T edition year.
- Process: ECP-2D, Status A densitometry. Sensitometry exposure: 1/500 s tungsten plus heat-absorbing glass No. 2043 (plus Series 1700 filter), i.e. a sensitometer exposure, not a projector or printer exposure.
- Extraction: the charts are **vector paths** (not traced). `spec.json` + `tools/lutgen/datasheet.py` produce `sensitometry.csv`, `granularity.csv` and `mtf.csv`. Axis calibration comes from the PDF's own tick lines, so accuracy is about +-1 percent of axis range (about +-0.04 density, +-0.03 log E). The granularity sigma axis ticks are not perfectly log-spaced (the .1 to .001 ticks were used), so sigma values carry maybe +-10 percent.
- `datasheet.py` got one generic option, `"clamp": true` per chart: hold a curve's end values outside the drawn range. It is needed because the three layer curves are drawn from different toe starts (B at log E -1.0, R at -0.4) and stop at different shoulder points. Off by default; the vision3_500t CSVs regenerate with no diff.
- Plot of the three charts (checked against the PDF): `/tmp/claude-0/s/409544790481/scratchpad/2383/curves.png` (scratchpad only, not committed).

## Numbers (R/G/B)
Read off `sensitometry.csv` (density vs log10 exposure, lux-seconds).

| | R | G | B |
|---|---|---|---|
| D-min (start of drawn toe, flat) | 0.043 | 0.047 | 0.102 |
| D-max (flat shoulder) | 4.12 | 4.10 | 4.11 |
| gamma, chord D 1.0 to 3.0, per log10 E | 4.29 | 3.78 | 4.16 |
| gamma, least-squares fit D 1.0 to 3.0 | 4.52 | 3.93 | 4.37 |
| peak local slope (at log E) | 4.55 (1.30) | 4.15 (1.00) | 4.60 (0.60) |
| log E at D = 1.0 / 2.0 | 1.01 / 1.25 | 0.66 / 0.94 | 0.36 / 0.62 |

Quote gamma as about 4.3 / 3.8 / 4.2 per log10 E (chord). The layers are offset in speed by about 0.65 log E (R slowest, B fastest), which the printer lights absorb. The datasheet's LAD at the 1.0 neutral density patch is Status A 1.09 / 1.06 / 1.03.

Granularity (`granularity.csv`, sigma D at the density where the curve is read): at D ~ 1.0 about 4.7 / 4.1 / 24 (x 1e-3, R/G/B), at the high-density end about 16 / 15 / 58. Blue is 5 to 6 times grainier than red or green. Note the granularity chart's own density curves differ somewhat from the sensitometry (the datasheet says they come from different equipment).

MTF (`mtf.csv`, 35 percent target): at 10 / 30 / 60 cycles/mm R 86 / 72 / 61, G 88 / 81 / 79, B 83 / 52 / 35 percent. Not used yet.

## Versus the current hand-fitted `print` (vision3_500t@4)
Current `print`: gamma 3.27 / 2.95 / 2.95, dmin 0.095 / 0 / 0, dmax 4.5, softplus toe 3.11 / 2.73 / 2.73, shoulder 8.

- Units: lutgen's `print.gamma` is density per **log10 E** (see `dens()`: the print curve is evaluated at `h = light - D'` where `h` is log10 exposure and `D'` is the negative's density, and `table_dens` is the only place that divides by log10(2)). So the measured 4.3 / 3.8 / 4.2 is directly comparable: the datasheet print is 30 to 40 percent steeper than the hand fit, with a harder D-max (4.1 against 4.5, real film saturates earlier) and a D-min of 0.04 / 0.05 / 0.10 against 0.095 / 0 / 0. The hand fit was tuned to the earlier look's neutral ramp, not to film, and also absorbs the display model.
- The shape differs too: the real curves have a long gentle toe (D < 0.3 over about 1 log E) and a rounder shoulder than a softplus plus power shoulder with dmax 4.5.

## How the measurement maps onto lutgen's print model
Option A, table (like `neg`): `"print": {"table": "data/print_2383/sensitometry.csv"}`. Absolute log E does not matter, `lights()` solves the offset per channel so mid-grey lands on `grey`. Needs one small generic lutgen change: `table_dens` takes stops, this CSV has log10 E, so `load_table` must accept a `log_exposure` first column and divide by `LOG2` (about 3 lines). Per-layer speed offsets and the real toe and shoulder come for free. `lights()` bisects on `dens(mid, print)` over -10..10, which stays valid since the table is flat past its ends and monotonic.

Option B, fitted parameters: fit gamma/toe/dmin/dmax/shoulder per channel to the digitised curves. No lutgen change, but the softplus toe and single-parameter shoulder cannot follow the real S-shape well (about 0.1 to 0.2 density error is likely) and the speed offsets would need `x0` per channel.

**Recommendation: Option A (table).** It keeps the datasheet contrast and look, is how `neg` already works, and is the less code. A dry run (not committed) with the 2383 table as `print` on top of 500T@4's neg table gives a plausible, nearly neutral ramp (display RGB at stop 0: 0.412 / 0.422 / 0.452, at -2: 0.125 / 0.123 / 0.143, at +2: 0.728 / 0.754 / 0.738). The blue channel is a little high in the shadows, which is the same neutrality problem 500T had and probably needs the same sort of fix (copy one print channel). Because the print is about 35 percent steeper, overall contrast rises, and `--check` against the old `reference` will get worse (0.19 against 0.15 in that dry run); the `reference` ramp would need to be re-taken or the check dropped for table-print stocks. `saturation` and `mixer` were fitted with the old print and should be re-tuned after switching.

## Caveats
- The curves are a sensitometric exposure; a real print is exposed through a negative on a printer with a different light source and flare, so absolute log E is meaningless here and only the shape and relative layer offsets are used.
- The chart does not show a measured base+fog below the drawn toe: the D-min column is the first drawn point (log E -1.0 for B, -0.4 for R and G, held flat).
- Print stage on screen is also shaped by projector flare and viewing, none of which is in the datasheet.

## Applied (phase 2)
Every negative stock (`vision3_50d@4`, `vision3_200t@4`, `vision3_250d@2`, `vision3_500t@5`) now has `"print": {"table": "data/print_2383/sensitometry.csv", "columns": [0, 1, 1]}`: Option A above. Reversal stocks (Ektachrome, Tri-X, Kodachrome-inspired) have no print stage and regenerate byte-identical.

lutgen changes: `load_table` accepts a `log_exposure` first column (converted to stops by dividing by log10 2), the `print` table is loaded like `neg`, and a table stage may set `columns` (per-layer index of the CSV column to use, default `[0, 1, 2]`).

Neutral-ramp fix (the minimum): `columns [0, 1, 1]`, i.e. the blue print layer uses green's curve, the same fix 500T had with its hand-fitted gamma. With the raw R/G/B curves the speed and gamma differences of the real 2383 layers tint the highlights yellow (stop +2 about 0.94 / 0.94 / 0.90) and the shadows; with blue copying green the highlights are neutral. Trying the other variants on all four stocks (raw, B=G, R=G=...) B=G gave the lowest chroma spread on the neutral ramp and the lowest `--check` error on 3 of 4. The printer lights still solve per channel so mid-grey lands on each stock's existing `grey`, so each stock keeps its warm or cool mid-grey cast. `grey`, `mixer`, `dye` and `saturation` are unchanged. The `reference` ramps are also unchanged (they are the previous look), so `--check` now reports the distance from the old look.

`--check` (max abs display error over -4..+2 stops against the old look), old to new: the old files were fitted to their reference so were near zero; new: 50D 0.133, 200T 0.125, 250D 0.128, 500T 0.185. The larger number is the intended contrast change (print gamma about 4.2 against 3.0).

What stayed an estimate: `saturation` and `mixer` (fitted against the old print, not re-tuned), `grey` per stock, the B=G substitution, halation. The real 2383 highlights top out at display about 0.88 (D-min 0.04 to 0.10 plus the toe), so the brightest patch is a little greyer than before; that is the measured film, not a clipping bug.
