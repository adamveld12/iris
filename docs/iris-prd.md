# Iris — Product Requirements Document

**Status:** Draft v1 · **Platform:** Android (Kotlin) · **Price:** Free (no ads, no IAP)
**Sibling app:** VintageCrop (stills); see `vintagecrop-prd.md`

## 1. Overview
Iris is a plain video camera for Android with the look of Super 8 and 16mm film. Pick a format and a stock, record, and each clip is saved to the gallery right away.

## 2. Goals & Non-Goals
**Goals**
- A recognizable Super 8 / 16mm look: film color, moving grain, and the motion artifacts these formats are known for.
- The viewfinder matches the recorded output.
- Simple, free-form shooting: format, stock, and recipe can change anytime between clips.

**Non-goals (v1)**
- Importing videos from the gallery
- In-app review of clips (the gallery is the place to review)
- Clip editing or reordering
- 35mm / 65mm formats
- 1080p / 4K recording
- Accounts or backend
- iOS, tablets
- Ads or in-app purchases

## 3. Core User Flow
1. **Pick a look:** choose a format (Super 8 / 16mm) and a stock, or a saved recipe.
2. **Record:** hold or tap the shutter.
3. **Save:** the clip is saved to the gallery right after recording.

Format, stock, and recipe can be changed anytime between clips.

## 4. Looks

### 4.1 Formats
The format controls texture and motion; the stock controls color.

| Parameter | Super 8 | 16mm |
|---|---|---|
| Frame rate | 18 fps | 24 fps |
| Grain | Coarse | Moderate |
| Softness | High | Medium |
| Gate weave | Noticeable | Subtle |
| Flicker | Noticeable | Subtle |
| Vignette / soft corners | Strong | Light |

### 4.2 Stocks (6)
Each stock is a `.cube` 3D LUT (33³) with default halation and grain-strength values. The LUTs are authored in-house (see §10).

| Stock | Character |
|---|---|
| Vision3 50D | Clean, fine, daylight-balanced |
| Vision3 200T | Everyday, tungsten-balanced |
| Vision3 500T | Low light, more grain, cinematic night look |
| Ektachrome 100D | Punchy reversal (slide) color |
| Tri-X | Black & white, contrasty |
| Kodachrome-inspired | Classic 60s–70s home-movie color |

### 4.3 Effects
Applied every frame, in this order:
`camera frame → stock LUT → halation → softness → vignette → flicker → gate weave → light leaks → dust & scratches → grain`

| Effect | Notes |
|---|---|
| Moving grain | New pattern each frame; size scaled by format |
| Gate weave | Small random frame offset each frame |
| Flicker | Brightness variation from frame to frame |
| Halation | Red/orange glow around highlights |
| Vignette + soft corners | Darker, blurrier edges |
| Light leaks | Occasional orange/red flashes; random timing; generated procedurally in the shader |
| Dust & scratches | Generated procedurally in the shader (noise seeded per frame), so they never visibly repeat; no texture assets |

### 4.4 Recipes
- Recipe = format + stock + effect settings (LUT intensity, grain, weave, flicker, halation, vignette, leaks, dust).
- Stored on the device; users can rename, duplicate, and delete them.
- Shared as a versioned text code (`IR-` prefix, compressed JSON, Base64URL) or a QR code. Imports show a preview before saving.

## 5. Camera Controls (v1)
| Control | Notes |
|---|---|
| Front/back camera | Toggle |
| Lens switching | Shown only for lenses the device exposes |
| EV compensation | Slider, using the device's supported range |
| Tap to focus/expose | On the viewfinder |
| Torch | Continuous light for video |
| Zoom | Pinch |
| Stabilization | Off (the jitter is part of the look) |

## 6. Technical Design
| Area | Choice |
|---|---|
| Language / UI | Kotlin, Jetpack Compose + Material 3 |
| Camera | CameraX (preview stream into a GPU texture) |
| Rendering | OpenGL ES 3.0; one shader pipeline drives both the viewfinder and the encoder |
| Encoding | MediaCodec H.264 into an encoder surface; MediaMuxer → MP4 |
| Frame rate | Camera runs at 24/30 fps; frames are dropped to the target rate (18 or 24) before encoding |
| Resolution / aspect | 720p, 4:3 |
| Color | SDR only; HDR/10-bit capture disabled so colors match the LUTs |
| Audio | Mic → AAC, muxed with the video; mute toggle |
| Storage | Each clip saved to MediaStore `Movies/Iris/` right after recording |
| Persistence | Settings and recipes only |
| Min SDK | 29 (Android 10) |
| Analytics | PostHog Android SDK |

**Key rule:** the viewfinder and the encoder use the same rendered frame, so the recording matches what the user sees.

## 7. Edge Cases
| Case | Expected behavior |
|---|---|
| App killed / crash mid-clip | The clip recorded so far is finalized and kept if possible |
| Call or app backgrounded while recording | Current clip stops cleanly and is saved |
| Low storage | Warn before recording; stop the clip cleanly if storage runs out |
| Overheating | First reduce effect quality; if it keeps getting hotter, stop recording with a message |
| Camera permission denied | Explain why and offer "Open Settings" |
| Mic permission denied | Record without sound; show a small notice |
| Device can't keep up | Lower viewfinder quality; recorded frame rate stays steady |
| HDR / 10-bit camera | Force SDR |
| Old recipe codes | `version` field; older versions are migrated in code on import |
| Invalid / corrupt code or QR | Clear error message; nothing saved |

## 8. Analytics & Privacy
- **PostHog:** error tracking plus basic events (`clip_recorded`, `clip_saved`, `format_selected`, `stock_selected`, `recipe_created`, `recipe_shared`, `recipe_imported`).
- No video, audio, image content, or location is ever sent.
- Users can opt out in Settings.
- The Play Data Safety form must declare app activity and crash data.

## 9. Success Metrics
- Recorded video holds 18/24 fps with no dropped output frames on mid-range devices.
- Crash-free users ≥ 99.5%.
- Zero clips lost to crashes/backgrounding.

## 10. Legal
- Stock names (Vision3, Ektachrome, Tri-X, Kodachrome) are Kodak trademarks; they are used with a disclaimer, the same approach as VintageCrop. Risk: a complaint or takedown. Mitigation: be ready to rename them.
- All LUTs are made in-house (see §11); no licensed LUTs. Dust, scratches, and light leaks are procedural, so there are no texture assets to license.

## 11. Decisions
| Topic | Decision |
|---|---|
| LUTs | **Made in-house.** The 6 stocks' 33³ `.cube` LUTs are authored in-house, built from published film characteristic/spectral data where available and graded against reference footage. No licensed LUTs. |
| Textures | **Procedural in shader.** Dust, scratches, and light leaks are generated procedurally in the fragment shader (noise seeded per frame), so they never visibly repeat. No texture assets to make or license. |

## 12. Open Questions & Risks
- **Heat (deferred to testing):** heat during long recordings with all effects on at 720p on low-end devices. To be measured on real devices with a prototype before setting limits or a quality-step policy.
