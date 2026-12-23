# Exhale Liquid Glass design-system source

Mozakragpt now vendors the upstream Exhale glass design-system source and its upstream tests in a separate package, preserving the original source headers and GPL-3.0 notices.

- Upstream project: https://github.com/ozyern/exhale
- Upstream source tree: https://github.com/ozyern/exhale/tree/master/core/design-system/src/commonMain/kotlin/com/ozyern/exhale/designsystem/glass
- Vendored files: `ExhaleGlassTokens.kt`, `GlassMaterial.kt`
- Upstream tests copied with their original assertions: `ExhaleGlassTokensTest.kt`, `GlassMaterialTest.kt`
- License: GPL-3.0; this repository's `LICENSE` file contains the full license text.
- These are vendored upstream reference/design-system sources. The app's Android renderer remains Mozakra's Compose/Backdrop integration in `ui/glass/LiquidGlassSurface.kt`; these copied files are not claimed to be the renderer itself or proof of pixel-perfect iOS/Exhale parity. Integration and Android CI/device validation remain required.

The files are intentionally kept in package `com.ozyern.exhale.designsystem.glass` to avoid name collisions with Mozakra's locally adapted `ui.glass.material` implementation while enabling incremental wiring and comparison.
