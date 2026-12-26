# Exhale upstream source

This directory is reserved for the complete upstream Exhale repository, included as a Git submodule.

- Upstream: https://github.com/ozyern/exhale
- Pinned upstream commit: bfdfbde11bc79460a463ce59e2c8cf151359db07
- License: GPL-3.0 (see `vendor/exhale/LICENSE` and `vendor/exhale/NOTICE` after initializing submodules).

The submodule keeps the upstream project intact, including its Android app, modules, resources, build logic, documentation, and other repository content. It is intentionally isolated from Mozakragpt's app so that integration can happen in controlled steps without overwriting existing application code.

To populate the directory in a local checkout, run:

```sh
git submodule update --init --recursive
```

Do not copy files over Mozakragpt's existing app module as part of this source-import step. Review the upstream Gradle settings and module graph before wiring any modules into the host build.
