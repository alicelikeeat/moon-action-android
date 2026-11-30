package moon.action.game.battle

import moon.action.core.Action
import moon.action.core.AIController
import moon.action.core.BattleEngine
import moon.action.core.BattleEvent
import moon.action.core.CardKind
import moon.action.core.CombatMath
import moon.action.core.ComboRoute
import moon.action.core.Difficulty
import moon.action.core.Element
import moon.action.core.FighterLoadout
import moon.action.core.FighterPhase
import moon.action.core.FighterRoster
import moon.action.core.HitInfo
import moon.action.core.HitKind
import moon.action.core.Hitstun
import moon.action.core.Input
import moon.action.core.Rarity
import moon.action.core.SupportEffect
import moon.action.core.Tune
import moon.action.core.UniqueGaugeType
import moon.action.core.Zone
import moon.action.game.CoreVisuals
import moon.action.game.Lang
import moon.action.game.VisualDef
import moon.action.game.anim.CardSig
import moon.action.game.anim.Clip
import moon.action.game.anim.HitReact
import moon.action.game.anim.MoveData
import moon.action.game.anim.Moves
import moon.action.game.anim.SFX
import moon.action.game.anim.Signatures
import moon.action.game.audio.Feedback
import moon.action.game.audio.Feedback.Haptic
import moon.action.game.math.Color4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.mesh.Primitives
import moon.action.game.scene.Actions
import moon.action.game.scene.Material
import moon.action.game.scene.Node
import moon.action.game.scene.Renderable
import java.text.NumberFormat
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Battle driven by the pure rules engine. This class only presents (3D models, keyframe moves, effects, camera), plays
 * sound / haptics, maps gestures to engine inputs and produces HUD / overlay state. All rules live in `core`.
 * Port of the iOS CoreBattleScreen.
 */
class BattleDirector(
    playerLoadouts: List<FighterLoadout>,
    enemyLoadouts: List<FighterLoadout>,
    val difficulty: Difficulty,
    seed: Long,
    val progression: Boolean,
    private val fb: Feedback = Feedback.NONE,
    autoPlay: Boolean = false,
    /** Skip the UL entrance (tests / screenshots). */
    skipIntro: Boolean = false,
) {
    val engine = BattleEngine.fromLoadouts(playerLoadouts.ifEmpty { listOf(FighterLoadout(FighterRoster.sera)) },
        enemyLoadouts.ifEmpty { listOf(FighterLoadout(FighterRoster.nova)) }, Zone.MID, seed)
    private val ai = AIController(1, difficulty)
    private val autoAI = AIController(0, Difficulty.STANDARD)

    val arena = Arena(0)
    val scene get() = arena.scene
    private val fx = Node("fx")
    val models: List<MutableList<FighterView>> = listOf(mutableListOf(), mutableListOf())
    private val visuals: List<MutableList<VisualDef>> = listOf(mutableListOf(), mutableListOf())
    private val shown = intArrayOf(0, 0)
    private val lateral = doubleArrayOf(0.0, 0.0)
    private val wasCharging = booleanArrayOf(false, false)
    private val seenAction = doubleArrayOf(-1.0, -1.0)
    private val hitClips = listOf(HashMap<Int, Clip>(), HashMap())
    private val currentSig = arrayOfNulls<CardSig>(2)

    private class Pending(val at: Double, val side: Int, val start: Double?, val fn: () -> Unit)
    private val pending = ArrayList<Pending>()
    private class Timer(val at: Double, val fn: () -> Unit)
    private val timers = ArrayList<Timer>()

    var realTime = 0.0; private set
    /** Wall clock (advances while paused too, for UI timers). */
    var wallTime = 0.0; private set
    private var hitStop = 0.0
    private var slowUntil = 0.0
    val cam = BattleCameraController()
    private var comboW = 0.0
    private var guardW = 0.0
    var finished = false; private set
    private val paralysisUntil = doubleArrayOf(0.0, 0.0)
    private val rushUntil = doubleArrayOf(0.0, 0.0)
    private val push = doubleArrayOf(0.0, 0.0)
    private val shotCount = intArrayOf(0, 0)
    val gesture = ArenaGesture()
    private val liveTouches = HashMap<Long, Pair<Double, Double>>()
    private var warnUntil = 0.0
    private var legendary = false
    private var introLeft = 0.0
    private val rnd = Random(seed)

    // UI state
    val overlay = Overlay()
    var hud = HudState(); private set
    var warning = Warning(false); private set
    var combo = ComboLabel(0, 100, true, 0.0, false); private set
    private var shownCombo = 0
    private var shownScale = 100
    var paused = false; private set
    var auto = autoPlay
    /** Viewport aspect (width / height), set by the UI. */
    var aspect = 9.0 / 19.5
    /** Called once when the battle is over (won, legendary finish, damage dealt). */
    var onFinish: ((Boolean, Boolean, Int) -> Unit)? = null
    /** Leave without result (quit from pause). */
    var onQuit: (() -> Unit)? = null

    companion object {
        /** Per-model battle scale (visual only): the imported chibi model is drawn smaller. */
        val battleScale = mapOf("luna" to 0.72)
        /** Melee fighters' specials are rush attacks instead of beams. */
        val rushSpecialists = setOf("kross", "kai", "lan")
        private val grouped: NumberFormat = NumberFormat.getIntegerInstance()
    }

    init {
        arena.world.add(fx)
        scene.bloom = 0.25
        scene.camera.fov = BattleCameraController.FOV.neutral
        for (s in 0..1) {
            for (f in engine.sides[s].team) {
                val v = CoreVisuals.visual(f.def)
                visuals[s] += v
                val fm = FighterView(v, CoreVisuals.modelKey(f.def))
                battleScale[fm.modelKey]?.let { fm.root.scale = fm.root.scale * it }
                models[s] += fm
            }
            arena.world.add(models[s][0].root)
        }
        placeModels(1.0)
        snapCamera()
        hud = HudState.of(engine)
        if (!skipIntro) startIntroIfUL()
        if (introLeft <= 0) banner(Lang.t("中距离开局", "MID RANGE"), 16.0)
    }

    private fun model(s: Int) = models[s][shown[s]]
    private fun visual(s: Int) = visuals[s][engine.sides[s].active]
    private fun realDelay(sec: Double, fn: () -> Unit) { timers += Timer(wallTime + sec, fn) }

    // MARK: Loop

    fun update(dt: Double) {
        wallTime += dt
        runTimers()
        overlay.prune(wallTime)
        if (paused) {
            updateCamera(dt)
            tickScene(dt)
            return
        }
        realTime += dt
        if (introLeft > 0) {
            introLeft -= dt
            updateIntro(dt)
            tickScene(dt)
            return
        }
        if (hitStop > 0) {
            hitStop -= dt
            setRates(0.0)
            updateCamera(dt)
            tickScene(dt)
            return
        }
        val scale = if (realTime < slowUntil) 0.35 else 1.0
        setRates(scale)
        val ev = engine.advance(dt * scale)
        applyCheats(ev)
        if (!Cheats.freezeAI) ai.update(engine, ev)
        if (auto) autoAI.update(engine, ev)
        if (!auto) gesture.tick(realTime) { liveTouches[it] }?.let { perform(it) }
        handle(ev)
        scheduleNewActions()
        runPending()
        tickRushFlurry()
        overlay.letterbox = engine.clash != null || engine.rush != null || realTime < rushCamUntil
        syncCharging()
        placeModels(dt)
        updateCamera(dt)
        updateWarning()
        updateCombo()
        hud = HudState.of(engine)
        tickScene(dt)
    }

    private fun applyCheats(ev: MutableList<BattleEvent>) {
        if (!Cheats.anyOn || engine.over) return
        val me = engine.sides[0].current
        if (Cheats.energy) engine.sides[0].ki = Tune.kiMax
        if (Cheats.dodge) me.vanish = Tune.vanishMax
        if (Cheats.god && !me.isKO) me.hp = me.maxHP
        val foe = engine.sides[1].current
        if (Cheats.oneHit && !foe.isKO && foe.hp < foe.maxHP) ev += engine.damage(foe.hp + 1, 1)
    }

    private fun tickScene(dt: Double) {
        for (side in models) for (m in side) m.tick(dt)
        scene.update(dt)
        scene.orientBillboards()
    }

    private fun runTimers() {
        if (timers.isEmpty()) return
        val due = timers.filter { it.at <= wallTime }
        timers.removeAll(due.toSet())
        for (t in due) t.fn()
    }

    private fun setRates(r: Double) { for (side in models) for (m in side) m.animRate = r }

    fun setPaused(p: Boolean) {
        if (paused == p || finished) return
        paused = p
        if (p) fb.chargeHaptic(false)
        gesture.reset()
        setRates(if (p) 0.0 else 1.0)
    }

    fun quit() { onQuit?.invoke() }

    fun input(i: Input) {
        if (paused || finished) return
        val ev = mutableListOf<BattleEvent>()
        if (engine.apply(i, 0, ev) && i is Input.Play) fb.haptic(Haptic.LIGHT)
        handle(ev)
        scheduleNewActions()
        hud = HudState.of(engine)
    }

    /** Card button: during a Rising Rush the hand doubles as the 4-way pick / guess. */
    fun playSlot(slot: Int) {
        val r = engine.rush
        if (r != null) {
            if (r.attacker == 0 && !r.landed) input(Input.RushPick(slot)) else if (r.attacker == 1 && r.landed) input(Input.RushGuess(slot))
            return
        }
        input(Input.Play(slot))
    }

    // MARK: Combo counter / callouts

    private fun updateCombo() {
        val mine = engine.sides[0].comboHits; val theirs = engine.sides[1].comboHits
        val n = max(mine, theirs)
        val attacker = if (mine >= theirs) 0 else 1
        val cards = max(1, engine.sides[attacker].comboCards)
        val total = CombatMath.comboTotal(cards, max(1, engine.sides[attacker].comboHits))
        val scale = max(1, (total * 100).roundToInt())
        if (n == shownCombo && scale == shownScale) return
        shownScale = scale
        val grew = n > shownCombo
        shownCombo = n
        combo = if (n < 2) combo.copy(visible = false) else ComboLabel(n, scale, mine >= theirs, if (grew) wallTime else combo.grewAt, true)
    }

    private fun callout(text: String, color: Color4, icon: String? = null) {
        overlay.callouts += Overlay.Callout(overlay.id(), text, color, icon, wallTime)
    }

    private fun popup(text: String, over: Int, color: Color4, size: Double, rise: Double = 0.9) =
        popup(text, model(over).chestWorld + Vec3(0.0, rise, 0.0), color, size)

    private fun popup(text: String, at: Vec3, color: Color4, size: Double) {
        val (x, y, d) = scene.camera.project(at, aspect)
        if (d <= 0) return
        overlay.popups += Overlay.Popup(overlay.id(), text, x, y, color, size, wallTime)
    }

    private fun banner(text: String, size: Double, color: Color4 = Color4.WHITE) {
        overlay.banners += Overlay.Banner(overlay.id(), text, size, color, wallTime)
    }

    private fun whiteFlash(strength: Double = 0.85) { overlay.flash = max(overlay.flash, strength) }
    private fun speedLines(duration: Double) { overlay.speedLinesUntil = max(overlay.speedLinesUntil, wallTime + duration) }

    // MARK: Scheduling animations from engine actions

    private fun scheduleNewActions() {
        for (s in 0..1) {
            val act = engine.sides[s].current.action ?: continue
            if (act.start == seenAction[s]) continue
            seenAction[s] = act.start
            val m = model(s)
            val def = visual(s)
            val sig = act.card?.let { Signatures.of(it.id, def) } ?: Signatures.basic(def)
            currentSig[s] = sig
            hitClips[s].clear()
            when (act.kind) {
                HitKind.SPECIAL, HitKind.ULTIMATE -> {
                    val ult = act.kind == HitKind.ULTIMATE
                    val first = act.times.firstOrNull() ?: engine.time
                    if (engine.sides[s].current.def.id in rushSpecialists) {
                        scheduleRushSpecial(s, act, sig, ult)
                        continue
                    }
                    // Beam special: staged charge (sink → coil, aura swell, ground shock rings) → thrust + recoil → beam.
                    m.play(MoveData.specialCharge)
                    m.setAura(3)
                    val orb = VFX.chargeIn(def.look.aura, if (ult) 1.8 else 1.3)
                    m.fistR.add(orb)
                    orb.run(Actions.scaleTo(if (ult) 1.8 else 1.4, max(0.1, first - engine.time)))
                    val duration = (act.times.lastOrNull() ?: first) - first + 0.3
                    val mid = engine.time + max(0.0, first - engine.time) * 0.45
                    pending += Pending(engine.time + 0.02, s, act.start) { groundShock(s, false) }
                    pending += Pending(mid, s, act.start) {
                        groundShock(s, true)
                        cam.shake = max(cam.shake, 0.04)
                        fb.sound(SFX.CHARGE, 1.25)
                    }
                    pending += Pending(first - 0.06, s, act.start) {
                        orb.removeFromParent()
                        fireBeam(s, duration, ult)
                    }
                    pending += Pending(first + duration + 0.2, s, null) { orb.removeFromParent() }
                }
                else -> if (act.isProjectile) {
                    val n = act.times.size
                    act.times.forEachIndexed { i, t ->
                        // Blast cards: alternate right / left hand volleys, a two-handed heavy shot to finish.
                        val clip = if (act.kind == HitKind.BLAST && n > 1) (if (i == n - 1) MoveData.shotBig else if (i % 2 == 0) MoveData.shotR else MoveData.shotL)
                        else sig.shot
                        val gapToPrev = if (i > 0) t - act.times[i - 1] else 1.0
                        val speed = max(1.0, clip.impact / max(0.06, gapToPrev * 0.85))
                        pending += Pending(t - clip.impact / speed, s, act.start) { m.shoot(clip, speed) }
                    }
                } else {
                    val n = act.times.size
                    act.times.forEachIndexed { i, t ->
                        val clip = if (i == n - 1 && n > 2 && act.kind == HitKind.STRIKE) sig.finisher else sig.strikes[i % sig.strikes.size]
                        hitClips[s][i] = clip
                        val last = i == n - 1
                        // Rush hits come every ~0.1 s: speed each clip up so its wind-up fits between hits.
                        val gapToPrev = if (i > 0) t - act.times[i - 1] else 1.0
                        val speed = max(1.0, clip.impact / max(0.06, gapToPrev * 0.85))
                        val strike = act.kind == HitKind.STRIKE
                        pending += Pending(t - clip.impact / speed, s, act.start) {
                            // Mid-rush relocation: vanish to the other side before hit 4.
                            if (strike && i == 3 && n >= 6) {
                                m.afterimage(fx)
                                ghostTrail(m)
                                lateral[s] = (if (lateral[s] >= 0) -1.0 else 1.0) * 0.9
                                fb.sound(SFX.DODGE, 1.4)
                            }
                            m.play(clip, speed)
                            fb.sound(SFX.WHOOSH, sig.pitch * if (last) 0.85 else 1.1)
                        }
                        if (strike) {
                            // Impact frame: swing smear + both fighters drift with the blow (momentum).
                            pending += Pending(t, s, act.start) {
                                val fw = m.root.worldForward
                                val roll = if (i % 2 == 0) 0.5 else -2.3
                                val build = i.toDouble() / max(1, n - 1)
                                VFX.swingArc(m.chestWorld + fw * 0.55, fw, def.look.aura, if (last) 2.3 else 1.15 + 0.5 * build, if (last) 1.4 else roll, fx)
                                push[1 - s] += if (last) 0.45 else 0.08 + 0.06 * build
                                push[s] += if (last) 0.15 else 0.08
                                cam.shake = max(cam.shake, if (last) 0.1 else 0.02 + 0.03 * build)
                                if (i == n - 2) hitStop = max(hitStop, 0.05)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun runPending() {
        if (pending.isEmpty()) return
        val now = engine.time
        val keep = ArrayList<Pending>()
        for (p in pending.toList()) {
            if (p.at > now) { keep += p; continue }
            if (p.start != null && engine.sides[p.side].current.action?.start != p.start) continue   // interrupted
            p.fn()
        }
        pending.clear()
        pending += keep
    }

    private fun fireBeam(s: Int, duration: Double, ultimate: Boolean = false) {
        val m = model(s)
        val t = model(1 - s)
        m.play(MoveData.specialFire)
        val start = m.handWorld
        val target = t.chestWorld
        val dir = (target - start).normalized()
        val len = (target - start).length + 2
        val radius = if (ultimate) 0.62 else 0.44
        val beam = VFX.beam(visual(s).look.aura, radius, len)
        beam.position = start
        beam.orientation = Quat.between(Vec3.UP, dir)
        beam.scale = Vec3(0.2, 0.01, 0.2)
        fx.add(beam)
        // Shoots out fast, overshoots in width, then pulses while it holds.
        beam.run(Actions.sequence(
            Actions.custom(0.12) { n, x -> n.scale = Vec3(0.2 + 1.15 * x, x, 0.2 + 1.15 * x) },
            Actions.custom(0.1) { n, e -> val w = 1.35 - 0.35 * e; n.scale = Vec3(w, 1.0, w) },
            Actions.repeat(max(1, (duration / 0.1).toInt())) { Actions.sequence(Actions.scaleTo(1.08, 0.05), Actions.scaleTo(0.96, 0.05)) },
            Actions.group(Actions.fadeOut(0.22), Actions.scaleTo(0.1, 0.22)),
            Actions.remove(),
        ))
        VFX.impact(start, visual(s).look.aura, true, fx, dir, 1.2)
        VFX.dust(m.root.worldPosition + Vec3(0.0, 0.1, 0.0), 1.0, fx)
        realDelay(duration) {
            VFX.explosion(model(1 - s).chestWorld, visual(s).look.aura, fx)
            cam.shake = max(cam.shake, if (ultimate) 0.12 else 0.08)
            fb.sound(SFX.EXPLODE)
        }
        fb.sound(SFX.BEAM)
        cam.shake = max(cam.shake, if (ultimate) 0.1 else 0.07)
        fb.haptic(Haptic.HEAVY)
    }

    // MARK: Strike clash show

    private var clashOrb: Node? = null

    private fun startClashShow() {
        banner(Lang.t("炸裂冲击！", "CLASH!"), 32.0, Theme.accent)
        for (s in 0..1) {
            model(s).play(MoveData.clashBrace)
            model(s).setAura(3)
        }
        val center = (model(0).chestWorld + model(1).chestWorld) / 2.0
        val orb = VFX.meshNode(Primitives.sphere(0.35, 16, 24), VFX.beamMaterial(Color4.hex(0xFFE08A), 2.6))
        orb.position = center
        orb.scale = Vec3.repeating(0.2)
        fx.add(orb)
        orb.run(Actions.scaleTo(1.0, 0.3))
        orb.run(Actions.forever { Actions.sequence(Actions.scaleBy(1.12, 0.07), Actions.scaleBy(1 / 1.12, 0.07)) }, "pulse")
        orb.run(Actions.forever {
            Actions.sequence(Actions.wait(0.28), Actions.run { n ->
                VFX.ring(n.position, 0.5, 0.03, Color4.hex(0xFFF2C0), 0.9, 3.0, 0.3, fx, Quat.axisAngle(Vec3(0.0, 0.0, 1.0), PI / 2))
                cam.shake = max(cam.shake, 0.03)
            })
        }, "rings")
        clashOrb = orb
        speedLines(3.0)
        whiteFlash(0.5)
        cam.shake = max(cam.shake, 0.12)
        fb.sound(SFX.HEAVY, 0.8)
        fb.haptic(Haptic.HEAVY)
    }

    private fun endClashShow(winner: Int?) {
        clashOrb?.let { orb ->
            VFX.explosion(orb.position, Color4.hex(0xFFE08A), fx)
            orb.removeAllActions()
            orb.run(Actions.sequence(Actions.group(Actions.scaleTo(2.4, 0.15), Actions.fadeOut(0.15)), Actions.remove()))
        }
        clashOrb = null
        whiteFlash()
        for (s in 0..1) model(s).setAura(0)
        hitStop = max(hitStop, 0.14)
        cam.shake = max(cam.shake, 0.16)
        fb.sound(SFX.EXPLODE)
        if (winner != null) {
            model(winner).play(MoveData.uppercut)
            model(1 - winner).react(HitReact.LAUNCH, true)
        } else for (s in 0..1) model(s).play(MoveData.backflip)
    }

    // MARK: Rising Rush show

    private var rushFlurryUntil = -1.0
    private var rushFlurrySide = 0
    private var rushNextHit = 0.0
    private var rushHitN = 0
    private var rushCamUntil = 0.0

    private fun startRushFlurry(a: Int, until: Double) {
        rushFlurrySide = a
        rushFlurryUntil = until
        rushNextHit = engine.time
        rushHitN = 0
        rushUntil[a] = until + 0.2
        cam.shake = max(cam.shake, 0.08)
        if (a == 1) banner(Lang.t("猜中对手的卡就能弹反！", "Guess the card to parry!"), 16.0, Theme.accent)
    }

    private fun stopRushFlurry() { rushFlurryUntil = -1.0 }

    private fun tickRushFlurry() {
        if (engine.time >= rushFlurryUntil || engine.time < rushNextHit) return
        val a = rushFlurrySide; val d = 1 - a
        val m = model(a)
        val pool = Moves.string + Moves.finishers
        val clip = pool[rushHitN % pool.size]
        rushHitN++
        rushNextHit = engine.time + 0.16
        m.play(clip, max(1.0, clip.impact / 0.12))
        realDelay(0.12) {
            val dm = model(d)
            dm.react(if (rushHitN % 3 == 0) HitReact.SPIN else HitReact.HEAD, false)
            val fw = m.root.worldForward
            VFX.swingArc(m.chestWorld + fw * 0.55, fw, visual(a).look.aura, 1.5, if (rushHitN % 2 == 0) 0.5 else -2.3, fx)
            VFX.impact(dm.chestWorld, visual(a).look.aura, rushHitN % 4 == 0, fx, scale = 0.8)
            fb.sound(SFX.HIT, 0.9 + (rushHitN % 3) * 0.1)
            cam.shake = max(cam.shake, 0.03)
        }
    }

    /** Finale: the attacker's two teammates appear beside them and all three fire together. */
    private fun rushFinale(s: Int) {
        val d = 1 - s
        rushCamUntil = realTime + 2.2
        slowUntil = realTime + 1.6
        banner(Lang.t("升龙冲击 · 合体终结", "RISING RUSH · TEAM FINISH"), 24.0, Theme.accent)
        val lead = model(s)
        lead.setAura(3)
        val shooters = mutableListOf(lead)
        val mates = models[s].indices.filter { it != shown[s] }
        mates.forEachIndexed { k, i ->
            if (engine.sides[s].team[i].isKO) return@forEachIndexed
            val mm = models[s][i]
            mm.revive()
            mm.root.opacity = 0.0
            arena.world.add(mm.root)
            val side = if (k == 0) -1.3 else 1.3
            mm.root.position = lead.root.worldPosition + Vec3(side, 0.0, -0.6)
            mm.root.orientation = lead.root.worldOrientation
            mm.root.run(Actions.fadeIn(0.15))
            mm.afterimage(fx)
            mm.play(MoveData.specialCharge)
            mm.setAura(3)
            shooters += mm
        }
        lead.play(MoveData.specialCharge)
        speedLines(1.4)
        fb.sound(SFX.CHARGE, 1.1)
        realDelay(0.55) {
            val target = model(d).chestWorld
            shooters.forEachIndexed { k, m ->
                m.play(MoveData.specialFire)
                val start = m.handWorld
                val dir = (target - start).normalized()
                val beam = VFX.beam(if (k == 0) visual(s).look.aura else m.def.look.aura, 0.38, (target - start).length + 1)
                beam.position = start
                beam.orientation = Quat.between(Vec3.UP, dir)
                fx.add(beam)
                beam.run(Actions.sequence(Actions.wait(0.7), Actions.fadeOut(0.2), Actions.remove()))
            }
            fb.sound(SFX.BEAM)
            cam.shake = max(cam.shake, 0.12)
        }
        realDelay(1.25) {
            VFX.explosion(model(d).chestWorld, visual(s).look.aura, fx)
            whiteFlash()
            model(d).react(HitReact.LAUNCH, true)
            hitStop = max(hitStop, 0.22)
            cam.shake = max(cam.shake, 0.25)
            fb.sound(SFX.EXPLODE)
            fb.haptic(Haptic.HEAVY)
            for (m in shooters.drop(1)) {
                m.setAura(0)
                m.root.run(Actions.sequence(Actions.wait(0.3), Actions.fadeOut(0.25), Actions.remove(), Actions.run { it.opacity = 1.0 }))
            }
            lead.setAura(0)
        }
    }

    /** Two expanding shock rings on the ground under a charging fighter. */
    private fun groundShock(s: Int, big: Boolean) {
        val m = model(s)
        VFX.ring(m.root.worldPosition + Vec3(0.0, 0.05, 0.0), if (big) 0.9 else 0.6, 0.03, visual(s).look.aura.lighter(0.4), 0.9, if (big) 3.2 else 2.4, 0.35, fx)
        VFX.dust(m.root.worldPosition + Vec3(0.0, 0.1, 0.0), if (big) 1.1 else 0.7, fx)
    }

    /** Rush special: power-up, vanish-dash into the opponent, a blurred flurry and a launching finisher with an explosion. */
    private fun scheduleRushSpecial(s: Int, act: Action, sig: CardSig, ultimate: Boolean) {
        val m = model(s)
        val def = visual(s)
        m.play(MoveData.specialCharge)
        m.setAura(3)
        groundShock(s, ultimate)
        val first = act.times.firstOrNull() ?: engine.time
        pending += Pending(first - 0.14, s, act.start) {
            m.afterimage(fx)
            ghostTrail(m)
            rushUntil[s] = engine.time + (act.times.lastOrNull() ?: first) - first + 0.45
            VFX.dashBurst(m.root.worldPosition, m.root.worldForward, def.look.aura, fx)
            fb.sound(SFX.DODGE, 0.9)
        }
        val n = act.times.size
        val pool = sig.strikes + Moves.string
        act.times.forEachIndexed { i, t ->
            val last = i == n - 1
            val clip = if (last) (if (ultimate) MoveData.smash else MoveData.uppercut) else pool[i % pool.size]
            hitClips[s][i] = clip
            val gap = if (i > 0) t - act.times[i - 1] else 0.15
            val speed = max(1.0, clip.impact / max(0.05, gap * 0.85))
            pending += Pending(t - clip.impact / speed, s, act.start) {
                m.play(clip, speed)
                if (i % 2 == 1) m.afterimage(fx)
                fb.sound(SFX.WHOOSH, if (last) 0.8 else 1.25)
            }
        }
        pending += Pending((act.times.lastOrNull() ?: first) + 0.02, s, act.start) {
            VFX.explosion(model(1 - s).chestWorld, def.look.aura, fx)
            cam.shake = max(cam.shake, if (ultimate) 0.12 else 0.09)
            hitStop = max(hitStop, 0.1)
            fb.sound(SFX.EXPLODE)
        }
    }

    // MARK: Engine events → presentation

    private fun handle(events: List<BattleEvent>) { for (e in events) handle(e) }

    private val foe: String get() = Lang.t("对手 · ", "Foe · ")

    private fun handle(e: BattleEvent) {
        when (e) {
            is BattleEvent.CardPlayed -> if (e.side == 0) fb.sound(SFX.CARD) else callout(foe + Lang.card(e.card), CoreVisuals.kindColor(e.card.kind), e.card.kind.name)
            is BattleEvent.Dash -> {
                val m = model(e.side)
                m.dash()
                m.afterimage(fx)
                VFX.dust(m.root.worldPosition + Vec3(0.0, 0.1, 0.0), 0.7, fx)
                fb.sound(SFX.DODGE)
            }
            is BattleEvent.ShotFired -> shot(e.side, e.travel, e.big)
            is BattleEvent.Hit -> hit(e.info)
            is BattleEvent.Warning -> if (e.side == 0) {
                warnUntil = engine.time + e.lead + 0.1
                fb.sound(SFX.UI, 1.8)
                fb.haptic(Haptic.LIGHT)
            }
            is BattleEvent.Vanished -> {
                val s = e.side
                val m = model(s)
                m.afterimage(fx)
                ghostTrail(m)
                VFX.ring(m.root.worldPosition + Vec3(0.0, 1.1, 0.0), 0.7, 0.035, Color4.hex(0x7FE8FF), 0.85, 2.0, 0.28, fx, Quat.euler(Vec3(0.35, 0.0, 0.0)), 3.0)
                lateral[s] = (if (lateral[s] >= 0) -1.0 else 1.0) * 1.5
                m.setVisible(false)
                realDelay(0.16) { m.setVisible(true) }
                popup(Lang.t("瞬身！", "VANISH!"), s, Theme.energy, 20.0)
                fb.sound(SFX.DODGE)
                if (s == 0) fb.haptic(Haptic.HEAVY, 0.6)
            }
            is BattleEvent.Whiff -> {
                model(e.side).play(MoveData.stepBack)
                popup(Lang.t("落空", "MISS"), e.side, Theme.text2, 15.0)
            }
            is BattleEvent.Sidestepped -> {
                lateral[e.side] += e.dir * 0.9
                model(e.side).sidestep(e.dir.toDouble())
                fb.sound(SFX.DODGE, 1.3)
            }
            is BattleEvent.Support -> {
                val s = e.side
                val m = model(s)
                m.play(MoveData.powerUp)
                m.setAura(3)
                realDelay(0.9) { m.setAura(0) }
                realDelay(0.12) {
                    VFX.pillar(m.root.worldPosition, visual(s).look.aura, fx)
                    groundShock(s, true)
                    m.impactStretch()
                    cam.shake = max(cam.shake, 0.04)
                }
                callout((if (s == 0) "" else foe) + supportText(e.effect), Theme.effect, "up")
                fb.sound(SFX.CHARGE)
            }
            is BattleEvent.ArmorBreak -> {
                callout(Lang.t("霸体 · 无视气弹", "SUPER ARMOR"), Theme.accent, "shield")
                fb.sound(SFX.CRACK, 0.7)
            }
            is BattleEvent.Countered -> {
                popup(Lang.t("防反！", "COUNTER!"), e.side, Theme.special, 22.0)
                callout(Lang.t("防反成功 · 对手冻结", "COUNTER · FROZEN"), Theme.special, "snow")
                model(1 - e.side).react(HitReact.HEAD, false)
                fb.sound(SFX.HEAVY, 1.2)
                hitStop = 0.12
            }
            is BattleEvent.ShieldBlocked -> callout(if (e.side == 0) "BLOCK" else Lang.t("对手护盾 BLOCK", "Foe BLOCK"), Color4.hex(0x6FC3FF), "shield")
            is BattleEvent.Cinematic -> {
                banner(Lang.card(e.card), 22.0, CoreVisuals.kindColor(e.card.kind))
                fb.sound(SFX.CHARGE)
                if (e.side == 0) fb.haptic(Haptic.RIGID)
            }
            is BattleEvent.Ko -> {
                model(e.side).ko()
                fb.sound(SFX.KO)
                hitStop = 0.2
                slowUntil = realTime + 0.9
                banner(Lang.t("击倒！", "K.O."), 34.0, Theme.hpEnemy)
            }
            is BattleEvent.Tenacity -> popup(Lang.t("坚韧！", "TENACITY!"), e.side, Theme.accent, 20.0)
            is BattleEvent.Switched -> realDelay(1.0) { showMember(e.side, e.to) }
            is BattleEvent.Tagged -> {
                showMember(e.side, e.to, e.cover)
                if (e.cover) {
                    callout(if (e.special) Lang.t("特殊援护！对手被击退 · SPECIAL COVER", "SPECIAL COVER!") else Lang.t("援护换人 · COVER CHANGE", "COVER CHANGE"),
                        if (e.special) Theme.accent else Theme.energy, "team")
                    if (e.side == 0) fb.haptic(Haptic.MEDIUM)
                    if (e.special) cam.shake = max(cam.shake, 0.12)
                }
            }
            is BattleEvent.BattleOver -> finish(e.winner)
            is BattleEvent.ComboEnded -> if (e.side == 0 && e.hits >= 4) popup(Lang.f("core.comboTotal", e.hits), 1, Theme.accent, 18.0, 1.6)
            is BattleEvent.Stepped -> {
                val m = model(e.side)
                if (e.forward) {
                    m.play(m.forwardDashClip)
                    VFX.dashBurst(m.root.worldPosition, m.root.worldForward, visual(e.side).look.aura, fx)
                    if (e.side == 0) {
                        cam.dashPulse(engine.time, e.duration)
                        speedLines(e.duration + 0.1)
                    }
                } else {
                    m.play(MoveData.backDash)
                    VFX.dust(m.root.worldPosition + Vec3(0.0, 0.1, 0.0), 0.5, fx)
                }
                fb.sound(SFX.DODGE, if (e.forward) 1.1 else 0.9)
            }
            is BattleEvent.Recovered -> {
                model(e.side).play(MoveData.airRecover)
                fb.sound(SFX.DODGE, 1.4)
            }
            is BattleEvent.StunApplied -> {
                stunStars(e.side, e.duration)
                popup(Lang.t("眩晕", "STUN"), e.side, Theme.accent, 18.0)
            }
            is BattleEvent.Paralyzed -> {
                paralysisUntil[e.side] = engine.time + e.duration
                popup(Lang.t("麻痹", "PARALYZED"), e.side, Color4.hex(0xF2E15C), 18.0)
            }
            is BattleEvent.ParalysisJolt -> {
                val m = model(e.side)
                m.react(HitReact.HEAD, false)
                VFX.impact(m.chestWorld, Color4.hex(0xF2E15C), false, fx, Vec3.UP, 0.6)
                fb.sound(SFX.CRACK, 1.6)
            }
            is BattleEvent.GaugeTriggered -> {
                val s = e.side
                val m = model(s)
                val f = if (s == 0) "" else foe
                when (e.type) {
                    UniqueGaugeType.ATTACK -> {
                        callout(f + Lang.t("攻击爆发 · +40 气 · 援护无效", "ATTACK BURST · +40 KI"), Color4.hex(0xFF7340), "flame")
                        m.setAura(3)
                        realDelay(1.0) { m.setAura(0) }
                    }
                    UniqueGaugeType.COUNTER -> {
                        callout(f + Lang.t("受击反制！", "COUNTER GAUGE!"), Color4.hex(0xC49BFF), "shield")
                        model(1 - s).react(HitReact.LAUNCH, true)
                        hitStop = max(hitStop, 0.12)
                        cam.shake = max(cam.shake, 0.1)
                    }
                    UniqueGaugeType.RELEASE -> {
                        callout(f + Lang.t("超载形态 · 伤害+30%", "OVERLOAD FORM · +30% DMG"), Color4.hex(0x66C0FF), "bolt")
                        m.setPowered(true)
                    }
                    UniqueGaugeType.AUTO_EVADE -> {}
                }
                fb.sound(SFX.CHARGE)
            }
            is BattleEvent.AutoEvaded -> {
                val m = model(e.side)
                m.afterimage(fx)
                ghostTrail(m)
                lateral[e.side] = (if (lateral[e.side] >= 0) -1.0 else 1.0) * 1.3
                popup(Lang.t("自动闪避", "AUTO EVADE"), e.side, Color4.hex(0xDDE6FF), 18.0)
                fb.sound(SFX.DODGE)
            }
            is BattleEvent.ClashStarted -> startClashShow()
            is BattleEvent.ClashLocked -> {
                popup("${e.score}", e.side, if (e.side == 0) Theme.accent else Theme.hpEnemy, 22.0)
                fb.sound(SFX.UI, 1.2)
                model(e.side).impactStretch()
            }
            is BattleEvent.ClashResolved -> {
                endClashShow(e.winner)
                val w = e.winner
                if (w != null) banner((if (w == 0) Lang.t("拼招胜利 ", "CLASH WON ") else Lang.t("拼招落败 ", "CLASH LOST ")) + "${e.scores[0]} : ${e.scores[1]}",
                    22.0, if (w == 0) Theme.accent else Theme.hpEnemy)
                else banner(Lang.t("拼招平手", "CLASH DRAW"), 22.0)
            }
            is BattleEvent.RushStarted -> {
                banner(Lang.t("升龙冲击！", "RISING RUSH!"), 30.0, Theme.accent)
                val s = e.side
                val m = model(s)
                m.setAura(3)
                m.play(MoveData.powerUp)
                VFX.pillar(m.root.worldPosition, visual(s).look.aura, fx)
                groundShock(s, true)
                realDelay(0.35) {
                    m.afterimage(fx)
                    ghostTrail(m)
                    rushUntil[s] = engine.time + 0.5
                    m.play(MoveData.flyingKick)
                    fb.sound(SFX.DODGE, 0.8)
                }
                fb.sound(SFX.CHARGE)
            }
            is BattleEvent.RushMissed -> {
                model(e.side).setAura(0)
                popup(Lang.t("落空", "MISS"), e.side, Theme.text2, 16.0)
            }
            is BattleEvent.RushGuessing -> startRushFlurry(1 - e.defender, e.until)
            is BattleEvent.RushParried -> {
                stopRushFlurry()
                val s = e.side; val a = 1 - s
                model(a).setAura(0)
                model(s).play(MoveData.coverGuard)
                realDelay(0.12) {
                    model(s).play(MoveData.doublePalm)
                    model(a).react(HitReact.LAUNCH, true)
                    VFX.impact(model(a).chestWorld, Theme.energy, true, fx)
                    cam.shake = max(cam.shake, 0.12)
                    fb.sound(SFX.HEAVY)
                }
                banner(Lang.t("看破！升龙被弹反", "READ! RUSH PARRIED"), 24.0, Theme.energy)
            }
            is BattleEvent.RushFinish -> {
                stopRushFlurry()
                rushFinale(e.side)
            }
            is BattleEvent.Interrupted -> {
                val what = when (e.by) {
                    HitKind.BASIC -> Lang.t("点拳打断！", "TAP INTERRUPT!")
                    HitKind.STRIKE -> Lang.t("拳卡打断！", "STRIKE INTERRUPT!")
                    HitKind.BLAST -> Lang.t("射击打断！", "BLAST INTERRUPT!")
                    else -> Lang.t("打断！", "INTERRUPT!")
                }
                popup(what, e.side, Theme.accent, 20.0)
                callout(if (e.side == 0) Lang.t("你被打断", "You were interrupted") else Lang.t("打断对手出招", "Interrupted the foe"),
                    if (e.side == 0) Theme.hpEnemy else Theme.accent, "hand")
                hitStop = max(hitStop, 0.08)
                fb.sound(SFX.CRACK, 1.3)
            }
            is BattleEvent.MainAbilityUsed -> {
                val m = model(e.side)
                m.setAura(3)
                m.play(MoveData.charge)
                realDelay(1.0) { m.setAura(0) }
                callout((if (e.side == 0) "" else foe) + Lang.t("主能力发动！", "MAIN ABILITY!"), Theme.accent, "star")
                fb.sound(SFX.CHARGE)
                if (e.side == 0) fb.haptic(Haptic.MEDIUM)
            }
            is BattleEvent.LegendaryFinish -> legendaryFinish(e.side)
            is BattleEvent.ComboRouteDone -> if (e.side == 0) {
                when (e.route) {
                    ComboRoute.SIDE_STEP -> callout(Lang.t("侧滑连 · +8 气 · 闪避+10%", "SIDE-STEP COMBO · +8 KI"), Theme.energy, "sides")
                    ComboRoute.CHARGE_STEP -> callout(Lang.t("聚气连 · +15 气", "CHARGE-STEP COMBO · +15 KI"), Theme.accent, "bolt")
                }
                fb.sound(SFX.UI, 1.5)
                fb.haptic(Haptic.LIGHT)
            }
            is BattleEvent.ComboDropped -> popup(Lang.t("连击中断", "COMBO DROPPED"), 1 - e.side, Theme.text2, 16.0)
            is BattleEvent.InputBuffered -> fb.haptic(Haptic.LIGHT, 0.4)
            is BattleEvent.ZoneChanged, is BattleEvent.HandChanged, is BattleEvent.Swing -> {}
        }
    }

    /** UL entrance: 2.5 s orbit around the lead with an aura burst before the fight starts. */
    private fun startIntroIfUL() {
        if (engine.sides[0].current.def.rarity != Rarity.UL) return
        introLeft = 2.5
        val m = model(0)
        m.setAura(3)
        m.play(MoveData.charge)
        banner("ULTRA · " + Lang.name(engine.sides[0].current.def), 24.0, Color4.hex(0xF27BFF))
        fb.sound(SFX.CHARGE)
        fb.haptic(Haptic.HEAVY)
        realDelay(1.4) {
            VFX.explosion(m.chestWorld, Color4.hex(0xF27BFF), fx)
            cam.shake = max(cam.shake, 0.12)
        }
        realDelay(2.5) { m.setAura(0); m.stance() }
    }

    private fun updateIntro(dt: Double) {
        val t = (2.5 - introLeft) / 2.5
        val p = worldPos(0)
        val a = PI * (0.15 + 0.85 * t)
        val r = 3.8 - 0.8 * t
        scene.camera.lookAt(p + Vec3(-sin(a) * r, 1.3 + 0.4 * t, cos(a) * r), model(0).chestWorld)
        scene.camera.fov = 44.0
        placeModels(dt)
        if (introLeft <= 0) {
            snapCamera()
            banner(Lang.t("中距离开局", "MID RANGE"), 16.0)
        }
    }

    private fun legendaryFinish(s: Int) {
        if (s == 0) legendary = true
        slowUntil = realTime + 2.2
        hitStop = max(hitStop, 0.35)
        cam.shake = max(cam.shake, 0.3)
        VFX.explosion(model(1 - s).chestWorld, Theme.accent, fx)
        realDelay(0.5) { banner("LEGENDARY FINISH", 34.0, Theme.accent) }
        fb.haptic(Haptic.HEAVY)
    }

    // MARK: Juice

    /** Three fading translucent copies left behind on a vanish. */
    private fun ghostTrail(m: FighterView) {
        if (m.isImported) return
        val back = -m.root.worldForward
        // One CPU-skinned snapshot shared by all three ghosts (no per-frame skinning, one GPU upload).
        val (body, hull) = m.snapshot() ?: return
        for (i in 0 until 3) {
            val g = Node("ghost")
            g.add(Node("hull").also { it.renderable = hull })
            // Each ghost fades on its own, so it needs its own material copies.
            g.add(Node("mesh").also { it.renderable = Renderable.Mesh(body.mesh, body.materials.mapValues { e -> e.value.copy() }) })
            g.position = m.root.worldPosition + back * (i * 0.18)
            g.orientation = m.root.worldOrientation
            g.scale = m.root.scale
            g.opacity = 0.5 - i * 0.14
            fx.add(g)
            g.run(Actions.sequence(Actions.wait(i * 0.04), Actions.fadeOut(0.3), Actions.remove()))
        }
    }

    private fun armorRipple(m: FighterView) =
        VFX.ring(m.chestWorld, 0.6, 0.02, Color4.WHITE, 0.9, 1.8, 0.2, fx, m.root.worldOrientation * Quat.axisAngle(Vec3(1.0, 0.0, 0.0), PI / 2))

    /** Spinning star ring above the head while stunned. */
    private fun stunStars(s: Int, duration: Double) {
        val m = model(s)
        val holder = Node("stars")
        holder.position = Vec3(0.0, 2.25 * m.def.look.height, 0.0)
        for (i in 0 until 5) {
            val star = VFX.meshNode(Primitives.sphere(0.05, 6, 8), Material.energy(Color4.hex(0xFFE27A)))
            val a = i / 5.0 * 2 * PI
            star.position = Vec3(cos(a) * 0.3, 0.0, sin(a) * 0.3)
            holder.add(star)
        }
        holder.run(Actions.forever { Actions.rotateBy(Vec3.UP, 2 * PI, 0.8) })
        holder.run(Actions.sequence(Actions.wait(duration), Actions.fadeOut(0.2), Actions.remove()))
        m.root.add(holder)
    }

    private fun supportText(e: SupportEffect): String = when (e) {
        is SupportEffect.KiCharge -> Lang.t("火焰充能", "KI CHARGE")
        is SupportEffect.Shield -> Lang.t("护盾", "SHIELD")
        is SupportEffect.VanishRefill -> Lang.t("闪避回复", "VANISH UP")
        is SupportEffect.TeamHeal -> Lang.t("全队回复", "TEAM HEAL")
        is SupportEffect.FreezeCounter -> Lang.t("防反架势", "COUNTER STANCE")
        is SupportEffect.KiBurst -> Lang.t("气功爆发", "KI BURST")
        is SupportEffect.KiCoverNull -> Lang.t("协防封锁", "COVER NULL")
        is SupportEffect.GravityBind -> Lang.t("重力束缚", "GRAVITY BIND")
    }

    private fun hit(h: HitInfo) {
        val a = h.attacker; val d = 1 - a
        val dm = model(d)
        val react = when (h.kind) {
            HitKind.STRIKE, HitKind.BASIC -> hitClips[a][h.hitIndex]?.let { HitReact.of(it) } ?: HitReact.HEAD
            HitKind.BLAST -> HitReact.BLAST
            HitKind.SPECIAL, HitKind.ULTIMATE -> HitReact.LAUNCH
        }
        when (h.stun) {
            Hitstun.NONE -> { dm.flash(); armorRipple(dm) }
            Hitstun.LIGHT -> dm.react(HitReact.HEAD, false)
            Hitstun.COMBO -> dm.react(if (react == HitReact.HEAD || react == HitReact.GUT) HitReact.SPIN else react, false)
            Hitstun.HEAVY, Hitstun.STUN, Hitstun.JOLT -> dm.react(react, h.heavy)
        }
        val p = dm.chestWorld + Vec3(0.0, 0.1, 0.0)
        val am = model(a)
        var dir = (p - am.chestWorld).copy(y = 0.0)
        dir = if (dir.length > 1e-3) dir.normalized() + Vec3(0.0, 0.15, 0.0) else Vec3(0.0, 0.15, 1.0)
        VFX.impact(p, visual(a).look.aura, h.heavy || h.crit, fx, dir, camScale(p))
        val sig = currentSig[a]
        when (h.kind) {
            HitKind.STRIKE, HitKind.BASIC -> fb.sound(if (h.heavy) sig?.heavyImpact ?: SFX.HEAVY else sig?.impact ?: SFX.HIT, sig?.pitch ?: 1.0)
            else -> fb.sound(if (h.heavy) SFX.HEAVY else SFX.HIT)
        }
        // Damage number: ADV (orange-gold, large) / RES (grey-blue, small) / CRIT!
        var text = grouped.format(h.damage.toLong())
        var color = Color4.WHITE
        var size = if (h.heavy) 20.0 else 16.0
        when (h.matchup) {
            Element.Matchup.ADVANTAGE -> { color = Color4.hex(0xFFB347); size += 4; if (h.heavy) text += " ADV" }
            Element.Matchup.DISADVANTAGE -> { color = Color4.hex(0x9FB4D0); size -= 2; if (h.heavy) text += " RES" }
            Element.Matchup.NEUTRAL -> {}
        }
        if (h.crit) { text += " CRIT!"; color = Theme.accent }
        popup(text, p + Vec3(rnd.nextDouble() * 0.6 - 0.3, 0.5, 0.0), color, size)
        hitStop = max(hitStop, min(0.14, (if (h.heavy) 0.1 else if (h.kind == HitKind.BASIC) 0.04 else 0.06) + if (h.crit) 0.03 else 0.0))
        cam.shake = max(cam.shake, if (h.heavy) 0.09 else 0.025)
        if (h.heavy) cam.kick = cam.kick + Vec3(dir.x, -0.1, dir.z) * 0.15
        fb.haptic(if (h.heavy || h.crit) Haptic.HEAVY else Haptic.LIGHT, if (h.crit) 1.0 else 0.8)
    }

    private fun shot(s: Int, travel: Double, big: Boolean) {
        val m = model(s)
        val t = model(1 - s)
        val start = m.handWorld
        val n = VFX.projectile(visual(s).look.aura, if (big) 0.32 else 0.2)
        n.position = start
        n.scale = Vec3.repeating(0.3)
        fx.add(n)
        VFX.muzzle(start, visual(s).look.aura, 0.8 * camScale(start), fx)
        val end = t.chestWorld + Vec3(0.0, 0.1, 0.0)
        // Homing ki blast: curves out to alternating sides and homes in (bezier), heavy shots fly straight.
        shotCount[s]++
        val sideSign = if (shotCount[s] % 2 == 0) 1.0 else -1.0
        val fw = (end - start).copy(y = 0.0)
        val sideVec = if (fw.length > 1e-3) Vec3(fw.z, 0.0, -fw.x).normalized() else Vec3(1.0, 0.0, 0.0)
        val ctrl = (start + end) / 2.0 + sideVec * (if (big) 0.0 else sideSign * 1.1) + Vec3(0.0, if (big) 0.2 else 0.6, 0.0)
        val dur = max(0.05, travel)
        n.run(Actions.scaleTo(1.0, 0.12))
        n.run(Actions.custom(dur) { node, u -> node.position = start * ((1 - u) * (1 - u)) + ctrl * (2 * (1 - u) * u) + end * (u * u) })
        n.run(Actions.sequence(Actions.wait(dur + 0.02), Actions.remove()))
        val sig = currentSig[s]
        if (sig != null) fb.sound(sig.fire, sig.pitch) else fb.sound(SFX.BLAST)
    }

    private fun showMember(s: Int, i: Int, cover: Boolean = false) {
        if (i == shown[s] || i >= models[s].size) return
        val old = models[s][shown[s]]
        if (!engine.sides[s].team[shown[s]].isKO) old.play(if (cover) MoveData.backflip else MoveData.stepBack)
        old.root.run(Actions.sequence(Actions.wait(0.12), Actions.fadeOut(0.22), Actions.remove(), Actions.run { it.opacity = 1.0 }))
        shown[s] = i
        val n = models[s][i]
        n.revive()
        arena.world.add(n.root)
        seenAction[s] = -1.0
        wasCharging[s] = false
        placeModels(1.0)
        if (cover) {
            n.play(MoveData.coverGuard)
            n.afterimage(fx)
            fb.sound(SFX.SLAP, 0.8)
        } else {
            n.play(MoveData.tagDrop)
            realDelay(0.2) {
                VFX.dust(n.root.worldPosition + Vec3(0.0, 0.1, 0.0), 0.8, fx)
                fb.sound(SFX.THUD, 1.1)
            }
        }
        banner(Lang.name(engine.sides[s].current.def), 18.0)
    }

    private fun finish(winner: Int?) {
        if (finished) return
        finished = true
        val won = winner == 0
        banner(if (won) Lang.t("胜利", "VICTORY") else if (winner == null) Lang.t("平局", "DRAW") else Lang.t("战败", "DEFEAT"), 40.0,
            if (won) Theme.accent else Theme.hpEnemy)
        if (won) model(0).victory()
        val lf = legendary
        val dmg = engine.sides[0].damageDealt.toInt()
        realDelay(if (lf) 3.4 else 2.6) { onFinish?.invoke(won, lf, dmg) }
        fb.chargeHaptic(false)
    }

    // MARK: Placement / charging / camera

    private fun syncCharging() {
        for (s in 0..1) {
            val charging = engine.sides[s].current.phase == FighterPhase.CHARGING
            if (charging == wasCharging[s]) continue
            wasCharging[s] = charging
            val m = model(s)
            if (charging) { m.charge(); m.setAura(2) } else { m.stance(); m.setAura(0) }
            if (s == 0) fb.chargeHaptic(charging)
        }
    }

    /** On-screen distance is compressed (both fighters stay large); rules use the real gap. */
    private val visualGap: Double get() = 1.6 + max(0.0, engine.gap - 1.6) * 0.5

    private fun worldPos(s: Int): Vec3 {
        val half = visualGap / 2
        var z = if (s == 0) -half else half
        val back = if (s == 0) -1.0 else 1.0
        z += back * push[s] * if (engine.sides[s].current.action?.kind == HitKind.STRIKE) -1.0 else 1.0
        if (engine.time < rushUntil[s]) {
            val reach = max(0.0, visualGap - 1.4)
            z += (if (s == 0) 1.0 else -1.0) * reach
        }
        return Vec3(lateral[s], 0.0, z)
    }

    private fun placeModels(dt: Double) {
        for (s in 0..1) {
            lateral[s] *= max(0.0, 1 - dt * 3)
            push[s] *= max(0.0, 1 - dt * 5)
            val m = model(s)
            val p = worldPos(s)
            val o = worldPos(1 - s)
            val bob = if (engine.sides[s].current.isKO) 0.0 else 0.08 * sin(realTime * 1.8 + s * 1.3)
            m.root.position = p + Vec3(0.0, bob, 0.0)
            m.root.setEuler(Vec3(0.0, atan2(o.x - p.x, o.z - p.z), 0.0))
        }
    }

    private fun camScale(p: Vec3) = max(0.35, min(1.0, (p - cam.pos).length / 9))

    private fun cameraContext(): BattleCameraController.Context {
        var closeUp: Int? = null
        var chest = Vec3.ZERO
        if (engine.inCinematic) for (s in 0..1) {
            val k = engine.sides[s].current.action?.kind
            if (k == HitKind.SPECIAL || k == HitKind.ULTIMATE) { closeUp = s; chest = model(s).chestWorld }
        }
        return BattleCameraController.Context(worldPos(0), worldPos(1), visualGap, comboW, guardW, closeUp, chest, engine.time,
            model(0).def.look.height, if (engine.clash != null) (model(0).chestWorld + model(1).chestWorld) / 2.0 else null,
            engine.rush?.landed == true || realTime < rushCamUntil)
    }

    private fun snapCamera() {
        cam.snap(cameraContext())
        cam.update(cameraContext(), 0.0, scene.camera)
    }

    private fun updateCamera(dt: Double) {
        val comboing = engine.sides[0].comboHits >= 2
        val comboed = engine.sides[1].comboHits >= 2
        comboW += ((if (comboing) 1.0 else 0.0) - comboW) * min(1.0, dt * 5)
        guardW += ((if (comboed) 1.0 else 0.0) - guardW) * min(1.0, dt * 5)
        cam.update(cameraContext(), dt, scene.camera)
        overlay.flash = max(0.0, overlay.flash - dt / 0.4)
    }

    private fun updateWarning() {
        if (engine.time >= warnUntil) {
            if (warning.visible) warning = Warning(false)
            return
        }
        val head = model(0).root.worldPosition + Vec3(0.0, 2.7, 0.0)
        val (x, y, _) = scene.camera.project(head, aspect)
        val canVanish = engine.sides[0].current.vanish >= Tune.vanishCost
        warning = Warning(true, x, y, if (canVanish) Lang.t("← 左右滑动 瞬移闪避 →", "← SWIPE to VANISH →")
        else Lang.t("闪避槽不足 · 点头像援护", "No vanish · tap a teammate to cover"))
    }

    // MARK: Gestures (swipe ↑ forward, ↓ back, ←/→ sidestep / vanish, tap attack, hold charge)

    private val acceptsGestures: Boolean get() = !paused && !auto && !finished

    fun touchBegan(id: Long, x: Double, y: Double) {
        if (engine.clash != null && !auto) { input(Input.ClashTap); return }
        if (!acceptsGestures) return
        liveTouches[id] = x to y
        gesture.began(id, x, y, realTime)
    }

    fun touchMoved(id: Long, x: Double, y: Double) {
        if (!acceptsGestures) return
        liveTouches[id] = x to y
        gesture.moved(id, x, y)?.let { perform(it) }
    }

    fun touchEnded(id: Long, x: Double, y: Double) {
        liveTouches.remove(id)
        if (acceptsGestures) gesture.ended(id, x, y)?.let { perform(it) }
    }

    fun touchCancelled(id: Long) {
        liveTouches.remove(id)
        gesture.cancelled(id)?.let { perform(it) }
    }

    private fun perform(a: ArenaGesture.Action) {
        when (a) {
            is ArenaGesture.Action.Evade -> input(Input.Sidestep(if (a.lateral > 0) 1 else -1))
            ArenaGesture.Action.Dash -> input(Input.MoveForward)
            ArenaGesture.Action.StepBack -> input(Input.MoveBack)
            ArenaGesture.Action.Basic -> input(Input.Tap)
            ArenaGesture.Action.ChargeStart -> input(Input.ChargeBegin)
            ArenaGesture.Action.ChargeEnd -> input(Input.ChargeEnd)
        }
    }

    /** Toggle the player-side AI (AUTO button). */
    fun toggleAuto() {
        auto = !auto
        gesture.reset()
    }
}
