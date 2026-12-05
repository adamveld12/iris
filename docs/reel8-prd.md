# Reel8 — Product Requirements Document

**Status:** Draft v1 · **Platform:** Android (Kotlin) · **Price:** Free (no ads, no IAP)
**Sibling app:** VintageCrop (stills); see `vintagecrop-prd.md`

## 1. Overview
Reel8 is an Android camera that records video with the look of Super 8 and 16mm film. In its default **Cartridge mode**, users shoot a limited "cartridge" that becomes one finished reel, like real home-movie film. Every Cartridge mode rule can be switched off in Settings for free-form recording.

## 2. Goals & Non-Goals
**Goals**
- A recognizable Super 8 / 16mm look: film color, moving grain, and the motion artifacts these formats are known for.
- The viewfinder matches the recorded output.
- A cartridge-based shooting experience by default, with each rule optional.

**Non-goals (v1)**
- Importing videos from the gallery
- Clip editing or reordering
- 35mm / 65mm formats
- 1080p / 4K recording
- Accounts or backend
- iOS, tablets
- Ads or in-app purchases

## 3. Core User Flow
1. **Load a cartridge:** pick a format (Super 8 / 16mm) and a stock, or a saved recipe.
2. **Record clips:** hold or tap the shutter; a footage counter shows the feet of film left, counting down as frames are exposed, with a warning near the end.
3. **Review:** watch the clips so far inside the app.
4. **Finish:** the cartridge fills, or the user taps "Finish early".
5. **Reel:** all clips are rendered into one MP4 and saved to the gallery.

With Cartridge mode rules switched off, this flow changes as described in §4.2.

## 4. Cartridge Mode

### 4.1 Rules (all on by default)
| Rule | Behavior when on |
|---|---|
| Cartridge length | Super 8 ≈ 3:20 at 18 fps (50 ft); 16mm ≈ 2:45 at 24 fps (100 ft) |
| Footage counter | Shows film left in feet, counting down as frames are exposed (Super 8: 50 ft at 72 frames/ft; 16mm: 100 ft at 40 frames/ft); an end-of-film warning appears at 5 ft left |
| Daily limit | 3 cartridges per day, resets at local midnight |
| Locked per cartridge | Format + stock (or recipe) fixed for the whole cartridge |
| Reel experience | Clips watchable only in the app; one combined reel saved to the gallery when the cartridge finishes; "Finish early" makes a shorter reel |

### 4.2 Settings: "Cartridge Mode" section
Four independent switches:

| Switch | When off |
|---|---|
| 1. Cartridge length | No length limit; the cartridge ends only when the user finishes it. The footage counter counts feet shot upward and there is no end-of-film warning |
| 2. Daily limit | Unlimited cartridges |
| 3. Locked per cartridge | Format, stock, and recipe can change between clips |
| 4. Reel experience | Each clip is saved to the gallery right after recording; no combined reel |

- If all four are off, Reel8 behaves like a normal film-look video camera.
- Changes take effect on the **next** cartridge; the current cartridge keeps the rules it started with.
- If Reel experience is off, Cartridge length still applies; when the length runs out, the cartridge ends and a new one starts (subject to the Daily limit).

## 5. Looks

### 5.1 Formats
The format controls texture and motion; the stock controls color.

| Parameter | Super 8 | 16mm |
|---|---|---|
| Frame rate | 18 fps | 24 fps |
| Grain | Coarse | Moderate |
| Softness | High | Medium |
| Gate weave | Noticeable | Subtle |
| Flicker | Noticeable | Subtle |
| Vignette / soft corners | Strong | Light |

### 5.2 Stocks (6)
Each stock is a `.cube` 3D LUT (33³) with default halation and grain-strength values.

| Stock | Character |
|---|---|
| Vision3 50D | Clean, fine, daylight-balanced |
| Vision3 200T | Everyday, tungsten-balanced |
| Vision3 500T | Low light, more grain, cinematic night look |
| Ektachrome 100D | Punchy reversal (slide) color |
| Tri-X | Black & white, contrasty |
| Kodachrome-inspired | Classic 60s–70s home-movie color |

### 5.3 Effects
Applied every frame, in this order:
`camera frame → stock LUT → halation → softness → vignette → flicker → gate weave → light leaks → dust & scratches → grain`

| Effect | Notes |
|---|---|
| Moving grain | New pattern each frame; size scaled by format |
| Gate weave | Small random frame offset each frame |
| Flicker | Brightness variation from frame to frame |
| Halation | Red/orange glow around highlights |
| Vignette + soft corners | Darker, blurrier edges |
| Light leaks | Occasional orange/red flashes; random timing |
| Dust & scratches | Overlay textures, randomly placed per frame |

### 5.4 Recipes
- Recipe = format + stock + effect settings (LUT intensity, grain, weave, flicker, halation, vignette, leaks, dust).
- Stored on the device; users can rename, duplicate, and delete them.
- Shared as a versioned text code (`R8-` prefix, compressed JSON, Base64URL) or a QR code. Imports show a preview before saving.

## 6. Camera Controls (v1)
| Control | Notes |
|---|---|
| Front/back camera | Toggle |
| Lens switching | Shown only for lenses the device exposes |
| EV compensation | Slider, using the device's supported range |
| Tap to focus/expose | On the viewfinder |
| Torch | Continuous light for video |
| Footage counter | Film left in feet, counting down per exposed frame; nothing is used while not recording. Warns at 5 ft left (flashing counter and a short haptic buzz), then the clip stops cleanly when the film runs out |
| Zoom | Pinch |
| Stabilization | Off (the jitter is part of the look) |

## 7. Technical Design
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
| Reel | Clips stored in app storage; reel created by concatenating clips with the same encoding (no re-encode where possible) |
| Storage | Reels and clips in MediaStore `Movies/Reel8/` |
| Persistence | Cartridge state (rules, clips, remaining footage) saved after every clip |
| Daily limit | Counted locally per calendar day |
| Min SDK | 29 (Android 10) |
| Analytics | PostHog Android SDK |

**Key rule:** the viewfinder and the encoder use the same rendered frame, so the recording matches what the user sees.

## 8. Edge Cases
| Case | Expected behavior |
|---|---|
| App killed / crash mid-cartridge | Finished clips kept; cartridge resumes on next launch |
| Call or app backgrounded while recording | Current clip stops cleanly and is saved |
| Low storage | Warn before loading a cartridge; stop the clip cleanly if storage runs out |
| Overheating | First reduce effect quality; if it keeps getting hotter, stop recording with a message |
| Camera permission denied | Explain why and offer "Open Settings" |
| Mic permission denied | Record without sound; show a small notice |
| Device can't keep up | Lower viewfinder quality; recorded frame rate stays steady |
| Phone clock changed to get more cartridges | Accepted risk (no server) |
| HDR / 10-bit camera | Force SDR |
| Old recipe codes | `version` field; older versions are migrated in code on import |
| Invalid / corrupt code or QR | Clear error message; nothing saved |
| Cartridge rule changed mid-cartridge | Applies from the next cartridge |

## 9. Analytics & Privacy
- **PostHog:** error tracking plus basic events (`cartridge_started`, `clip_recorded`, `cartridge_finished`, `reel_saved`, `stock_selected`, `recipe_created`, `recipe_shared`, `recipe_imported`, `cartridge_setting_changed`).
- No video, audio, image content, or location is ever sent.
- Users can opt out in Settings.
- The Play Data Safety form must declare app activity and crash data.

## 10. Legal
- Stock names (Vision3, Ektachrome, Tri-X, Kodachrome) are Kodak trademarks; they are used with a disclaimer, the same approach as VintageCrop. Risk: a complaint or takedown. Mitigation: be ready to rename them.
- LUTs and dust/leak textures must be created in-house or properly licensed.

## 11. Success Metrics
- Recorded video holds 18/24 fps with no dropped output frames on mid-range devices.
- A full cartridge renders into a reel in under 10 s on mid-range devices.
- Crash-free users ≥ 99.5%.
- Zero cartridges lost to crashes.

## 12. Open Questions & Risks
- Where the LUTs come from (making them yourself vs licensing).
- Creating dust, scratch, and light-leak textures that don't visibly repeat.
- Whether clips with matching settings can always be concatenated without re-encoding (they can't if the stock or format changed mid-cartridge with "Locked per cartridge" off).
- Heat during a full 3-minute cartridge with all effects on at 720p, on low-end devices.
