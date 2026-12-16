# GateLab app icons

Source artwork for the four launcher variants. The packaged resources are generated from
these files:

- `app/src/main/res/drawable-nodpi/ic_launcher_*_art.webp` — 512 px foreground art
- `app/src/main/res/drawable-nodpi/ic_launcher_*_preview.webp` — Settings previews
- `app/src/main/res/mipmap-*dpi/ic_launcher_*.png` — legacy launcher sizes
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher_*.xml` — adaptive icons

The variants are exposed as launcher activity aliases in `AndroidManifest.xml` and can be
changed in Settings → App icon.
