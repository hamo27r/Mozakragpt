# Third-party notices

## Exhale / Convx

The following Mozakra source files contain adaptations from Exhale, a fork of Convx:

- `app/src/main/java/com/mozakra/app/ui/glass/SpecularRim.kt`
- `app/src/main/java/com/mozakra/app/ui/glass/material/ExhaleGlassTokens.kt`
- `app/src/main/java/com/mozakra/app/ui/glass/material/GlassMaterial.kt`
- `app/src/main/java/com/mozakra/app/ui/motion/ExhaleMotion.kt`
- `app/src/main/java/com/mozakra/app/ui/motion/ExhaleMotionTokens.kt`

- Source: https://github.com/ozyern/exhale
- Copyright: Convx contributors and Exhale contributors, 2026
- License: GNU General Public License v3.0 (GPL-3.0); see `LICENSE` and `app/src/main/assets/licenses/GPL-3.0.txt`.
- Modifications: These components have been adapted for the Mozakra Android application. Each adapted source file carries an attribution header identifying Exhale, the GPL-3.0 license, copyright attribution, and the modification date.

The custom `LiquidGlassSurface.kt` integration and Mozakra-specific UI wiring use the separately attributed Kyant0/backdrop rendering implementation listed below; they are not identified here as copied Exhale source.

## Kyant0/backdrop

Backdrop rendering source is vendored from Kyant0/backdrop v2.0.0 and relocated into the Mozakra package namespace.

- Source: https://github.com/Kyant0/backdrop
- Copyright: Kyant0, 2025
- License: Apache License 2.0; see `app/src/main/assets/licenses/Apache-2.0.txt`.
