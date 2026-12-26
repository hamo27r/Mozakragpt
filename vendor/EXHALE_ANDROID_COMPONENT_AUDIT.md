# Exhale Android component audit

## Snapshot and host comparison

- Exhale source: `ozyern/exhale`
- Pinned revision: `bfdfbde11bc79460a463ce59e2c8cf151359db07`
- Mozakragpt comparison base: `feature/community-content-sharing` at `88be57dd76c9eb9d64de01cda89860ef1995553c`

The host already contains a substantial adapted Android glass implementation: 39 entries under `app/src/main/java/com/mozakra/app/ui/glass/`. It includes:

- Shared surface renderer: `LiquidGlassSurface.kt`
- Edge and touch effects: `SpecularRim.kt`, `TouchGlow.kt`
- Backdrop capture/rendering, shader cache, blur, color controls, lens, highlight, and shadow implementation
- Material system: `material/GlassMaterial.kt`, `material/ExhaleGlassTokens.kt`

The host surface already includes device-tilt lighting, battery-saver / low-RAM checks, backdrop nesting limits, and Full / Blur / Flat rendering tiers. These functions should be reviewed and compared before copying parallel upstream implementations.

## Additional upstream Android components to assess

The pinned Exhale Android source includes additional components not present as same-named host files:

- `glass/GlassLight.kt`: shared ambient light direction and lifecycle-aware sensor handling. The host has related logic inside `LiquidGlassSurface.kt`; compare behavior before replacing it.
- `glass/GlassPlates.kt`: records non-glass player content and draws glass plates above it, avoiding glass-on-glass backdrop capture. This is a meaningful architectural feature, but needs integration with Mozakragpt's screen composition and backdrop ownership.
- `glass/LiquidDroplet.kt`: dedicated AGSL shader for connected liquid panes/droplets. This requires its shader/runtime support and a concrete UI use case.
- Backdrop support files such as `GlassPool.kt`, `ShaderCompile.kt`, and additional backdrop types (freeze/static-region/canvas/combined/empty/navigation-transition) need dependency and API review before importing.
- Catalog controls (liquid tabs, buttons, sliders, toggles, interactive highlights) are reusable UI components but should be mapped to actual Mozakragpt screens rather than copied as unused demo code.

## Not Android-host targets

The upstream tree also contains desktop UI and iOS-specific compatibility/foundation implementations. Those are not direct Android source imports. Shared design-system tokens and common material behavior should be considered separately from platform-specific rendering.

## Integration rule

Do not overwrite the existing host glass pipeline or copy every upstream file into the app package blindly. For each additional component:

1. Compare upstream behavior and dependencies with the existing host implementation.
2. Import only the required source and its complete dependency closure.
3. Preserve upstream license headers and third-party notices.
4. Keep host package/application ID, build plugins, and university app behavior stable.
5. Add focused tests and validate on the OPPO Reno 14.

This audit is a source-level inventory, not proof that the additional components have been integrated or tested.
