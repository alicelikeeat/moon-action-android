# Moon Action — Android

Android version of **Moon Action**, an original portrait 3D card fighter. Everything is a full Kotlin rewrite of the iOS
game — rules, presentation and UI.

| Module | What | Tests |
| --- | --- | --- |
| `core/` | Rules engine (pure Kotlin): fixed-step battle, cards, 6–8 hit strike rushes and the 0.5 s chase window, vanish and post-vanish reads, clash, Rising Rush, unique gauges, main abilities, cover changes, combo damage scaling, AI, progression, equipment, save data, player-created fighters | `./gradlew :core:test` |
| `game/` | Presentation (pure Kotlin): keyframe animator + the full iOS move library, fight styles, procedural anime fighters (MeshKit), scene graph, particles, VFX, arena, DBL camera, gestures, synthesized SFX, model retargeting, battle director (HUD state) | `./gradlew :game:test` |
| `app/` | Android: Filament renderer (custom cel / outline / FX materials, gltfio for imported models), Jetpack Compose screens, FBX → GLB through ufbx (NDK) | CI |

Builds and releases run on GitHub Actions (`.github/workflows/build-apk.yml`): tests, material compile (matc), APK,
emulator screenshots, release with the APK attached.

Tools: `tools/convert_clips.py` (iOS move data → Kotlin), `tools/convert_roster.py` (iOS looks → Kotlin),
`tools/screenshots.sh` (CI screenshots).

---

Moon Action 安卓版：竖屏 3D 卡牌格斗，全部用 Kotlin 重写。`core/` 规则引擎、`game/` 表现层（动作 / 角色建模 / 特效 /
镜头）都能在电脑上单独测试，`app/` 是安卓应用（Filament 渲染 + Compose 界面）。
