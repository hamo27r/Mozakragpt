# Exhale Android integration assessment

## Source snapshot

- Upstream: https://github.com/ozyern/exhale
- Pinned commit: `bfdfbde11bc79460a463ce59e2c8cf151359db07`
- Import mechanism: Git submodule at `vendor/exhale`
- Upstream license: GPL-3.0; retain upstream `LICENSE`, `NOTICE`, file headers, and third-party notices.
- The upstream `core/hig` module includes separately attributed Apache-2.0 material; retain its module license and per-file notices.

## Host application constraints

Mozakragpt must keep:
- Android application ID / namespace: `com.mozakra.app`
- Existing app module and its university features
- Existing Firebase and Supabase configuration
- Current signing and release identity rules

The Exhale Android application is a separate app:
- Namespace / application ID: `com.ozyern.exhale`
- Minimum SDK 26, compile SDK 37, target SDK 36
- Its root settings include many app and feature modules.

## Build-system incompatibilities found

| Setting | Mozakragpt | Exhale |
| --- | --- | --- |
| Android Gradle Plugin | 8.9.2 | 9.3.1 |
| Kotlin | 2.1.20 | 2.4.20 |
| Compile SDK | 35 | 37 |
| Java target / toolchain | 17 | 21 |

Do not include Exhale's root project directly in Mozakragpt's existing Gradle settings or include its `:app` module in the host app build. The two applications have separate plugin versions, app IDs, module graphs, resources, manifests, and dependency catalogs.

## Integration sequence

1. Keep the complete upstream project isolated as the pinned submodule.
2. Initialize the submodule in a full checkout and verify all upstream files, including nested assets and native sources, are present.
3. Build Exhale independently from `vendor/exhale` using its own Gradle wrapper and documented prerequisites. This validates the imported source without changing Mozakragpt.
4. Inventory the existing Mozakragpt UI and the upstream Exhale design-system / HIG / backdrop / glass dependencies.
5. Prepare a minimal adapter or selected library-module integration. Resolve plugin and dependency compatibility deliberately; do not upgrade the host AGP/Kotlin toolchain blindly.
6. Integrate visual components into the existing Mozakragpt screens while retaining `com.mozakra.app`.
7. Run host unit, instrumentation, and UI regression tests; then verify rendering and performance on the OPPO Reno 14.
8. Only after all requested university features and tests pass, prepare a release build. Do not merge this branch or publish a release as part of source import.

## Current state

The Exhale upstream repository is referenced at the exact commit above. Its source is not copied into the host Git tree; a checkout must initialize the submodule:

```sh
git submodule update --init --recursive
```

No host Gradle files, app IDs, application code, Firebase/Supabase settings, signing files, or release configuration have been changed by the import.
