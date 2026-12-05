# lutgen

Generates the Iris stock LUTs (33³ `.cube`, Adobe/Resolve format) from parameter files. Python 3, stdlib only.

```
python3 tools/lutgen/lutgen.py assets/luts/params/*.json --out assets/luts/
```

Each `assets/luts/params/<id>.json` produces `assets/luts/<id>.cube`. Ids are versioned (e.g. `vision3_500t@1`); a re-tuned stock is a new file with `@2`, and old versions are kept. Pipeline per color: white balance gains, 3x3 channel mixer, saturation, per-channel tone curve (filmic `contrast`/`toe`/`shoulder`, or `points` with smoothstep interpolation), highlight rolloff, black lift (`black_lift` is one number, or `[r, g, b]` to tint the shadows). With `"monochrome": true`, channels are first combined using `weights`.

Note: these are first-pass looks, tuned by eye. They are not measured from film.
