# Moon Action Android 1.0.1

- 修复：部分 GPU 上导入 / 内置 3D 模型（塞拉、岚）启动即崩溃。导入模型改用游戏自己的卡通材质，更轻、风格统一。
- Fix: crash on launch on some GPUs with the bundled / imported 3D models (Sera, Lan). Imported models now use the game's own cel material — lighter and consistent with the toon look.
- 战斗中返回键改为暂停。 / The back button pauses a battle.

## 1.0.0

**中文**
- 安卓版首发：全部用 Kotlin 重写（规则引擎 + 3D 表现 + 界面）。
- 规则引擎与 iOS 完全一致：卡牌、6–8 连击拳卡与 0.5 秒追击窗口、瞬移闪避与读招、炸裂冲击、升龙冲击、独特槽、主能力、援护换人、连击伤害修正。
- 3D：Filament 渲染，程序化动漫角色（卡通着色 + 描边）、全部 iOS 动作（打击 / 灵舞 / 射击 / 必杀 / 受击 / 待机 / 胜利）、DBL 风格镜头、特效与粒子（可关闭）。
- 养成：等级 / 星级 / 装备与重铸、编队与队长技、关卡进度、自建角色。
- 模型：导入 .glb / .gltf / .zip，可移除任何角色的模型；模型鉴赏可播放全部动作。
- 音效（程序合成）与震动，中英双语。

**English**
- First Android release: a full Kotlin rewrite (rules engine, 3D presentation and UI).
- Same rules as iOS: cards, 6–8 hit strike rushes with the 0.5 s chase window, vanish and post-vanish reads, clash, Rising Rush, unique gauges, main abilities, cover changes, combo damage scaling.
- 3D via Filament: procedural anime fighters (cel shading + outlines), every iOS move set (strikes, dancer, blasts, specials, reactions, idles, victories), DBL-style camera, effects and particles (toggle).
- Progression: levels, stars, equipment and reforging, team and leader skills, stages, player-created fighters.
- Models: import .glb / .gltf / .zip, remove any fighter's model; the gallery plays every move.
- Synthesized sound and haptics, Chinese / English.
