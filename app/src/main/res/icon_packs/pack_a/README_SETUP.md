# Android Fitness App Icon Pack (GitHub-Inspired Black & White)

## Included Files & Directory Structure

- `res/drawable/ic_launcher_foreground.xml` — Clean 108×108dp Android `VectorDrawable` (scalable to any screen resolution with zero pixelation).
- `res/drawable/ic_launcher_monochrome.xml` — Android 13+ Material You monochrome themed icon drawable.
- `res/values/ic_launcher_background.xml` — Pure `#000000` background color resource.
- `res/mipmap-anydpi-v26/ic_launcher.xml` — Adaptive launcher icon configuration (API 26+).
- `res/mipmap-anydpi-v26/ic_launcher_round.xml` — Adaptive round launcher icon configuration (API 26+).
- `res/mipmap-mdpi/` through `res/mipmap-xxxhdpi/` — 4× supersampled, Lanczos-filtered PNG icons (`ic_launcher.png`, `ic_launcher_round.png`, and `ic_launcher_foreground.png`) for legacy Android devices (API < 26).
- `source_assets/ic_launcher_foreground.svg` — Pure vector SVG foreground (transparent background).
- `source_assets/fitness_icon_full_squircle.svg` — Pure vector SVG with rounded black squircle container.
- `source_assets/playstore_icon_512x512.png` — High-resolution 512×512 PNG ready for Google Play Console upload.
- `source_assets/fitness_icon_squircle_1024x1024.png` — 1024×1024 master squircle PNG.
- `source_assets/ic_launcher_foreground_1024.png` — 1024×1024 transparent foreground PNG.

## Step-by-Step Android Studio Integration

1. Copy all folders inside `res/` (`drawable`, `mipmap-anydpi-v26`, `mipmap-mdpi`, `mipmap-hdpi`, `mipmap-xhdpi`, `mipmap-xxhdpi`, `mipmap-xxxhdpi`, `values`) into your project's `app/src/main/res/` directory.
2. Delete any conflicting `ic_launcher.webp` or `ic_launcher_round.webp` files in `mipmap-*` folders if Android Studio generated default WebP icons earlier (having both `.png` and `.webp` with the same resource name causes a duplicate resource build error).
3. Verify `app/src/main/AndroidManifest.xml` includes:
   ```xml
   <application
       android:icon="@mipmap/ic_launcher"
       android:roundIcon="@mipmap/ic_launcher_round"
       ... >
   ```
4. Build & Run (`Shift + F10`) or open `res/mipmap-anydpi-v26/ic_launcher.xml` in Android Studio to preview all adaptive masks (Circle, Squircle, Rounded Square, Teardrop, and Android 13+ Monochrome).
