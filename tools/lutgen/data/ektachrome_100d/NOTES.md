# Ektachrome 100D (`ektachrome_100d@3`) from the Kodak datasheet

Replaces `ektachrome_100d@2` (parametric curve fitted to a reference look). Reversal film, E-6, viewed directly: there is no print stage, the model is `D' - light` with `light` (projector) solved so mid-grey shows as `grey`.

## Source and extraction

- `datasheet.pdf` (committed): KODAK EKTACHROME 100D Color Reversal Film / 7294 (same emulsion as 5294), Technical Data H1-7294t, September 2018. Copy from https://www.macodirect.de/media/pdf/ca/5b/4b/KEC1011_Datenblatt_e.pdf (a reseller mirror; I did not find the file on kodak.com). Its charts are vector paths (page 3), read exactly with `datasheet.py` and `spec.json`.
- This edition has no camera-stops sensitometric chart. The density curves come from its granularity chart (density vs log relative exposure, three layers), `sensitometry.csv`.
- **Stop axis:** the 2024 Kodak sell sheet (https://www.kodak.com/content/products-brochures/Film/EKTACHROME-100D-sell-sheet-EN.pdf, bitmap charts, not committed) has the same curves against camera stops (0 = 18% grey) and log lux-seconds (stop 0 at log -1.0). I traced its three curves from a 400 dpi crop and fitted them to the vector curves: shape matches with a shift of +0.18/+0.20/+0.21 log (G/B/R; rms 0.02/0.01/0.05 density), so stop = (log relative exposure + 1.2) / 0.30103. Uncertainty about +-0.1 stop (stop-axis label positions are not exactly spaced).
- **Blue toe:** the 2018 chart draws the blue density curve only from log -2.12 (D 2.9, about -3 stops). Rows -6 to -3.5 stops of `sensitometry.csv` take blue from the sell sheet trace (agrees with the vector curve within 0.05 at -3 stops, 0.01 from -2.5), and red and green from their vector plateaus. Those rows are the only data not read from vector paths.
- The sell sheet red curve is lower in Dmax (3.2) and higher in D-min (0.24) than the 2018 chart (3.35, 0.17); green and blue agree within 0.03. The 2018 vector values are used.
- Accuracy: about +-0.04 density (the density ticks are not evenly spaced), +-0.1 stop, a few percent on the log sigma axis (its lower ticks are not exactly logarithmic).

## Numbers

Density at stop 0 (R/G/B): 1.13/1.11/0.95. Gamma between -2 and +2 stops: 0.445/0.477/0.437 (old parametric curve: 0.65 per stop, much steeper; the datasheet contrast is kept, as for 500T). D-min (at +4 stops, the curves' end): 0.17/0.14/0.12. D-max: 3.35/3.60/3.81.

**Neutral ramp fix:** the raw layer curves differ in toe and shoulder (red and blue flatten sooner than green), which with no print stage to absorb it turned shadows brown and +3 stop highlights yellow-green (display R/G/B 0.92/0.95/0.86). So `neg.shape` = 1 (new lutgen option): every layer keeps its own density at grey but follows green's curve around it, i.e. layer gammas become 0.477 and the layer D-min/D-max differences are dropped (the per-layer densities at grey stay). `wb` was dropped (the layer speeds are in the curves); `mixer`, `dye`, `saturation`, `grey` and `reference` are carried over from `@2`. `grey` keeps the slight blue of the old look, so the ramp is a touch cool (B +0.02 at grey).

`--check` (max abs display error of the neutral ramp over -4..+2 stops against the old `@2` look): 0.1292. It is large on purpose, the new contrast is the datasheet's, not the old fitted one (mid-tones +1/+2 stops are 0.08/0.10 darker, shadows deeper).

## Grain

rms granularity is 1000 x sigma D (48 um aperture). At stop 0 (log relative exposure -1.2) the datasheet gives sigma D 0.0213 R, 0.0159 G, 0.0279 B. Divided by each layer's slope there (density change between -0.5 and +0.5 stops: 0.419/0.455/0.410 per stop) that is 0.051/0.035/0.068 stops at 48 um, mean 0.051. Per-texel sigma = 0.051 x 12 / `grainUm` = 0.088 stops at `grainUm` 7 (the datasheet gives no grain size, so `grainUm` stays the old estimate 7). `grainStops` 0.07 -> 0.088.

## Halation / sharpness

Not derived: the datasheet gives no halation figure, so `halation` and `halationMm` stay the default estimates. The MTF chart (`mtf.csv`, from 2.5 cycles/mm, no low-frequency drop) gives 50% response at 27/36/42 cycles/mm R/G/B (emulsion scatter sigma 7.0/5.3/4.4 um via sigma = 0.589 / (pi f); the "sharpest reversal" is the blue here, unlike 500T). Kept for a future sharpness parameter.

## Halation (MTF fit)

Fitted `(G(s0) + k G(s)) / (1 + k)` (two Gaussians, normalised at 0 cycles/mm) to `mtf.csv` below 30 cycles/mm, per layer. R 21%% at sigma 62 um, G 12%% at 80 um, B 10%% at 145 um (rms error about 1.4%%). The datasheet names no rem-jet or undercoat. Part of this may be emulsion scatter rather than base reflection; both read as glow. `halation` is 0.21/0.12/0.10, `halationMm` 0.045 (red 63 um via the 1.4x factor). This supersedes the "not derived" note above.
