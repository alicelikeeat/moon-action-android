# Moon Action — Android

Android version of Moon Action, a portrait 3D card fighter. Everything is a full Kotlin rewrite of the iOS game.

- `core/` — the rules engine (pure Kotlin/JVM, no Android dependency): fixed-step battle simulation, cards, combos, vanish,
  clash, Rising Rush, unique gauges, AI, progression, equipment, save data, player-created fighters. `./gradlew :core:test`
- `app/` — the Android app (Jetpack Compose UI + Filament 3D renderer).

Builds and releases run on GitHub Actions (`.github/workflows/build-apk.yml`).

---

Moon Action 安卓版：竖屏 3D 卡牌格斗，全部用 Kotlin 重写。`core/` 是规则引擎（纯 Kotlin，可单独测试），`app/` 是安卓应用。
