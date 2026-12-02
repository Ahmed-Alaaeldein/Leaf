# Android Fitness App Icon Pack (v2 — Sculpted Two-Tone Edition)

## Included Files & Directory Structure

- `res/drawable/ic_launcher_foreground.xml` — Two-tone (`#FFFFFF` + `#C9D1D9`) 108×108dp Android `VectorDrawable` sized inside Android's 66dp safe zone.
- `res/drawable/ic_launcher_monochrome.xml` — Single-tone Android 13+ Material You themed icon `VectorDrawable`.
- `res/values/ic_launcher_background.xml` — GitHub dark background color (`#0D1117`).
- `res/mipmap-anydpi-v26/ic_launcher.xml` & `ic_launcher_round.xml` — Adaptive launcher icon descriptors (API 26+).
- `res/mipmap-mdpi/` through `res/mipmap-xxxhdpi/` — 4× supersampled, Lanczos-filtered PNG icons (`ic_launcher.png`, `ic_launcher_round.png`, `ic_launcher_foreground.png`) for legacy devices (API < 26).
- `source_assets/ic_launcher_foreground.svg` — Two-tone pure vector SVG foreground (transparent background).
- `source_assets/fitness_icon_full_squircle.svg` — Full GitHub-style rounded squircle vector SVG.
- `source_assets/playstore_icon_512x512.png` — Google Play Console 512×512 full-bleed PNG (compliant with dynamic masking guidelines).
- `source_assets/fitness_icon_squircle_1024x1024.png` — 1024×1024 master squircle PNG.
- `source_assets/ic_launcher_foreground_1024.png` — 1024×1024 transparent foreground PNG.

## Step-by-Step Android Studio Integration

1. Extract this ZIP and copy all folders inside `res/` (`drawable`, `mipmap-anydpi-v26`, `mipmap-mdpi`, `mipmap-hdpi`, `mipmap-xhdpi`, `mipmap-xxhdpi`, `mipmap-xxxhdpi`, `values`) into `app/src/main/res/`.
2. In Android Studio's **Project** view, inspect `app/src/main/res/mipmap-*` and delete any default `ic_launcher.webp` or `ic_launcher_round.webp` files so they do not conflict with your `.png` files.
3. Confirm `app/src/main/AndroidManifest.xml` includes:
   ```xml
   <application
       android:icon="@mipmap/ic_launcher"
       android:roundIcon="@mipmap/ic_launcher_round"
       ... >
   ```
4. Open `res/mipmap-anydpi-v26/ic_launcher.xml` to preview all adaptive masks (Circle, Squircle, Rounded Square, Teardrop, and Android 13+ System Theme), then rebuild (`Shift + F10`).
