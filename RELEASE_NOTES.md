# Moon Action Android 1.0.3

性能优化（卡顿） / Performance (stutter fixes)
- 战斗界面不再每帧重组整个 HUD：HUD 只在数值变化时刷新，只有特效层（伤害数字、横幅、连击数）逐帧更新。 / The battle HUD no longer recomposes every frame: it refreshes only when its values change; only the effects layer (damage numbers, banners, combo counter) animates per frame.
- 每帧内存分配减少约 95%（约 880 KB → 37 KB），大幅减少 GC 停顿：节点世界矩阵缓存、粒子无对象分配、遍历不再复制列表。 / ~95% fewer allocations per frame (≈880 KB → 37 KB), far fewer GC pauses: cached node world matrices, allocation-free particles, no list copies when walking the scene.
- 描边外壳复用角色本体的蒙皮结果，CPU 蒙皮工作量减半；姿势未变时跳过蒙皮与上传。 / Outline hulls reuse the body's skinning (half the CPU skinning); unchanged poses skip skinning and upload.
- 残影拖尾改为一次性快照，三个残影共享一份网格（之前每个残影都完整克隆并逐帧蒙皮）。 / Ghost trails use one shared snapshot instead of three fully skinned clones.
- 角色网格缓存并在后台预构建：进入战斗不再卡顿。 / Fighter meshes are cached and prebuilt in the background, so entering a battle no longer freezes.
- 大模型（导入角色）的蒙皮与切线计算分摊到多核并行。 / Skinning and tangent work for big (imported) models runs in parallel on several cores.
- 自适应画质：GPU 跟不上时自动降低渲染分辨率（最低 60%）；帧率持续偏低时自动减少粒子数量，恢复后回升。 / Adaptive quality: render resolution drops automatically (down to 60 %) when the GPU falls behind; particle density drops while the frame rate stays low and comes back when it recovers.
- 内置 ART 基线配置文件：游戏代码提前编译，首几局不再因 JIT 预热而卡顿。 / Bundled ART baseline profile: game code is compiled ahead of time, so the first battles don't stutter while the JIT warms up.
- 修复粒子上传缓冲区与渲染线程的竞争（偶发闪烁）。 / Fixed a race between particle upload buffers and the render thread (occasional flicker).

## 1.0.2

- 修复：启动即崩溃（部分 GLES 驱动 / 模拟器无法编译 Filament 的 GPU 蒙皮着色器）。角色骨骼动画改为 CPU 蒙皮，所有设备通用。
- Fix: crash on launch (some GLES drivers / emulators cannot link Filament's GPU skinning shaders). Character skinning now runs on the CPU and works on every device.
- 修复：不支持浮点渲染目标的 GPU（如模拟器）上 3D 画面全白 / 全黑——自动关闭后期处理。 / Fix: blank white / black 3D view on GPUs without float render targets (e.g. emulators) — post-processing turns off automatically.
- 导入模型改用自研 glTF 读取器（不再依赖 gltfio），安装包更小。 / Imported models load through a built-in glTF reader (gltfio removed), so the APK is smaller.

## 1.0.1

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
