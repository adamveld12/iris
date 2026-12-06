# Play Store listing

Copy for the Play Console main store listing. Character counts are measured with Python `len()`; re-check them in the Console, which enforces the limits.

## App name (max 30)

```
Iris: Super 8 & 16mm Camera
```

27 characters. The launcher label stays "Iris" (set by the manifest).

## Short description (max 80)

```
Shoot video with the look of Super 8 and 16mm film. Free, no ads, no tracking.
```

78 characters.

## Full description (max 4000)

1976 characters. Every claim below is in the code or [PRD](../iris-prd.md); keep it that way when features change.

```
Iris is a plain video camera with the look of Super 8 and 16mm film. Pick a format and a stock, record, and every clip is saved to your gallery right away.

What you see in the viewfinder is what gets recorded. The same film look is applied to both, live, frame by frame.

TWO FORMATS
- Super 8: 18 fps, a 1/40 s shutter, coarse grain, soft image, visible gate weave and flicker, a strong vignette and faded colour.
- 16mm: 24 fps, a 1/50 s shutter, finer grain and a subtler version of every effect.

SEVEN FILM STOCKS
- Vision3 50D: clean, fine, daylight-balanced.
- Vision3 200T: everyday, tungsten-balanced.
- Vision3 250D: daylight-balanced, fine grain, clean colour.
- Vision3 500T: low light, more grain, a cinematic night look.
- Ektachrome 100D: punchy slide-film colour.
- Tri-X: black and white, contrasty.
- Kodachrome-inspired: classic home-movie colour.

REAL FILM EFFECTS
Moving grain, halation around bright lights, gate weave, flicker, vignette, exposure drift, colour fringing, lens flare, light leaks, edge fog, hairs in the gate (switchable), dust and scratches, and a faded print tone. An optional film gate overlay adds the sprocket hole and the neighbouring frames.

CONTROLS LIKE A FILM CAMERA
- Automatic exposure on a fixed film shutter, with an f-stop needle.
- AE lock and a Backlight +1 button.
- 85 filter switch for daylight or tungsten light.
- Power zoom with W and T buttons.
- Manual focus with a split-image focusing aid.
- Fade in and fade out.

SOUND
Clips are recorded with sound from the microphone. If you do not allow the microphone, Iris records silent clips.

PRIVATE BY DESIGN
Iris has no internet permission, no accounts, no ads and no analytics. Your clips stay on your device, in Movies/Iris.

Iris is free, with no in-app purchases.

Vision3, Ektachrome, Tri-X and Kodachrome are trademarks of Eastman Kodak Company. Iris is not affiliated with or endorsed by Kodak; the names only describe the look each stock is modelled on.
```

## Category

- Application type: App
- Category: **Video Players & Editors** (alternative: **Photography**). Iris records video, which fits the first best; Photography is the better fit if you want to sit next to camera apps. Pick one in the Console.

## Tags

Play has no free-text keywords field. In the Console you choose up to 5 tags from a fixed list that matches your category. Suggested, if offered: Camera, Video recorder, Film effects, Filters, Retro. Search ranking comes from the name, short and full description, so those already carry the terms: Super 8, 16mm, film, camera, grain, vintage, retro, video.

## Contact details (Console, required)

- Email: `<DEVELOPER CONTACT EMAIL>` (shown publicly)
- Website: optional, `<WEBSITE URL OR REPO URL>`
- Privacy policy URL: a public URL hosting [privacy-policy.md](privacy-policy.md) (see the [release checklist](release-checklist.md))

## What's new template (max 500)

```
v<VERSION>
- <One line per user-visible change, from the GitHub Release changelog.>
- <Keep it to what the user can see or feel.>
```

Source the lines from the changelog on the matching GitHub Release (`v<version>`).

## Graphics

Sizes and rules are in the [release checklist](release-checklist.md#store-graphics).
