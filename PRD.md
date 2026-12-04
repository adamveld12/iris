# VintageCrop — Product Requirements Document

**Status:** Draft v1 · **Platform:** Android (Kotlin) · **Price:** Free (no ads, no IAP)
**Reference app:** [FlareCam](https://play.google.com/store/apps/details?id=com.flare.filmcam)

## 1. Overview
VintageCrop is a minimalist Android camera that takes photos with an authentic analog film look, finished straight out of the camera. Users pick a film stock, shoot, and get a finished image with no editing step. Power users can build their own looks ("recipes") and share them by code or QR.

## 2. Goals & Non-Goals
**Goals**
- Film looks built on real color transforms (3D LUTs), not overlay filters.
- Live preview matches the saved photo.
- A simple point-and-shoot UI, with extra controls available when needed.
- Let users create and share custom recipes without needing accounts.

**Non-goals (v1)**
- Video
- User accounts, backend, or an online gallery
- Ads or in-app purchases
- iOS
- Tablet-optimized layouts
- RAW/DNG capture

## 3. Target Users
- Casual users who want a "disposable/film" look with no editing.
- Film photographers who want to recognize the look of a specific stock.
- Creators who tweak and share looks.

## 4. Core User Flows
1. **Shoot:** open the app → live preview with the selected film → tap shutter → photo is saved to the gallery.
2. **Pick a film:** swipe or open the film picker → preview updates live.
3. **Build a recipe:** pick a base film → adjust settings with live preview → save under a name.
4. **Share a recipe:** recipe → Share → copy code or show QR. **Import:** paste a code or scan a QR → preview → save.
5. **Gallery edit:** pick an existing photo → apply a film/recipe → save as a new image.

## 5. Features (v1)

### 5.1 Camera
| Feature | Notes |
|---|---|
| Live preview | Film look rendered in real time (target ≥30 fps) |
| Shutter | JPEG with the look applied, plus the unedited original |
| EV compensation | Slider, using the device's supported range |
| Lens switching | Ultra-wide / wide / tele where the device exposes them |
| Front camera | Toggle |
| Flash | Off / on / auto |
| Self-timer | Off / 3 s / 10 s |
| Aspect ratio | 3:2 (default), 4:3, 1:1 |
| Tap to focus/expose | Tap on the preview |
| Film frames | Optional border styles drawn onto the output |
| GPS in EXIF | Opt-in setting, off by default |

### 5.2 Film Presets (8)
Shipped as `.cube` 3D LUTs (33³), each with default grain/halation/vignette:

| Preset | Character |
|---|---|
| Portra 400 | Warm, soft skin tones, low contrast |
| Superia 400 | Green-leaning shadows, punchy everyday color |
| Velvia 50 | High saturation, deep contrast (landscapes) |
| Ektar 100 | Vivid, fine grain, saturated reds |
| Gold 200 | Warm golden consumer film |
| Cinestill 800T | Tungsten-balanced, strong red halation |
| Tri-X 400 | Black & white, gritty contrast |
| Disposable | Generic flash-heavy, faded, vignette |

### 5.3 Look Pipeline
`camera frame → base LUT (intensity) → adjustments → halation → grain → vignette → frame`

Adjustable settings: LUT intensity, temperature, tint, exposure, contrast, fade, saturation, grain (amount, size), halation (amount), vignette (amount).

### 5.4 Custom Recipes
- Recipe = base preset + adjustment values.
- Stored locally; users can rename, duplicate, and delete them.
- Live camera preview while editing, plus a fixed reference image to compare against.

### 5.5 Recipe Sharing
- **Format:** versioned JSON → compressed → Base64URL text code with a `VC1-` prefix.
- **QR:** the same code encoded as a QR code; import scans it with the camera.
- Imports show a preview before saving.

### 5.6 Gallery Edit
- Pick a photo with Android's Photo Picker.
- Preview runs on a downscaled copy; the full-resolution image is processed on save.
- Saves a new file and never overwrites the source.

## 6. Technical Design
| Area | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Camera | CameraX, with Camera2 interop for anything CameraX lacks |
| Rendering | OpenGL ES 3.0; **one shader pipeline** shared by preview, capture, and gallery edit |
| LUT | 3D texture, trilinear sampling |
| Min / target SDK | minSdk 29 (Android 10) / latest targetSdk |
| Storage | MediaStore `Pictures/VintageCrop/`; originals in `Pictures/VintageCrop/Originals/` |
| Recipes | Local storage (Jetpack DataStore holding recipe JSON), schema with a `version` field |
| QR | ML Kit Barcode Scanning (scan), ZXing core (generate) |
| Analytics | PostHog Android SDK |

**Key rule:** preview and capture must use the same shader code and parameters so output matches the preview.

## 7. Edge Cases
| Case | Expected behavior |
|---|---|
| Camera permission denied | Explain why it's needed and offer a "Open Settings" button |
| Low-end GPU | Lower the preview render resolution to hold ~30 fps; capture stays full quality |
| Lens not exposed by device | Hide that lens option |
| Preview ≠ saved photo | Prevented by the shared pipeline; QA across Pixel, Samsung, and a budget device |
| Thermal throttling | On thermal warning, reduce preview resolution/effects; restore when cool |
| Large/HDR gallery images | Downscaled preview; process at full resolution on save, falling back to tiling if memory is low |
| Old recipe codes | `version` field; older versions are migrated in code on import |
| Invalid/corrupt code or QR | Clear error message; nothing saved |

## 8. Analytics & Privacy
- **PostHog:** error/crash tracking + basic events (`photo_taken`, `preset_selected`, `recipe_created`, `recipe_shared`, `recipe_imported`, `gallery_edit_saved`).
- No photos, image content, or location are ever sent.
- Users can opt out in Settings.
- The Play Data Safety form must declare app activity and crash data.

## 9. Legal
- Preset names use real film stock names with a disclaimer (same approach as FlareCam). Risk: trademark complaints or takedown. Mitigation: be ready to rename the presets.
- LUTs must be created in-house or properly licensed.

## 10. Success Metrics
- Preview ≥30 fps on mid-range devices.
- Shutter-to-saved < 2 s.
- Crash-free users ≥ 99.5%.
- Visible preview/output mismatch reports: zero.

## 11. Open Questions & Risks
- Where the LUTs come from (making them yourself vs licensing).
- Whether to add RAW capture after v1 (would require Camera2 interop).
- Behavior of lens switching on devices that hide physical lenses behind a logical camera.
- PostHog's coverage of native crashes is unconfirmed; check before relying on it for crash-free metrics.
