# graingen

Generates the film grain texture `assets/grain/grain.rgb`: 256x256 texels, 3 bytes (R, G, B) per texel, row-major, tileable. Python 3, stdlib only.

```
python3 tools/graingen/graingen.py --out assets/grain/grain.rgb
```

Per layer: seeded unit Gaussian white noise, filtered periodically with a Gaussian (sigma in texels R 1.0, G 1.0, B 1.4), normalised to zero mean and unit std. The layers are then correlated with the Cholesky factor of the matrix [[1, .6, .4], [.6, 1, .5], [.4, .5, 1]] and renormalised. Bytes are `round(128 + 40 * v)`; the shader decodes `(t * 255.0 - 128.0) / 40.0`.

Note: the filter sizes and layer correlations are estimates, not measured from film (after Montmea 2023; Eckel et al. 2020).
