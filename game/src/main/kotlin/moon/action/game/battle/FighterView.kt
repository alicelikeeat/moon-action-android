package moon.action.game.battle

import moon.action.game.VisualDef
import moon.action.game.anim.Animator
import moon.action.game.anim.Clip
import moon.action.game.anim.FightStyle
import moon.action.game.anim.HitReact
import moon.action.game.anim.Joint
import moon.action.game.anim.Key
import moon.action.game.anim.MoveData
import moon.action.game.anim.MoveSets
import moon.action.game.anim.Moves
import moon.action.game.anim.Ease
import moon.action.game.anim.Pose
import moon.action.game.math.Color4
import moon.action.game.math.Mat4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.mesh.FighterMesh
import moon.action.game.mesh.FighterSkeleton
import moon.action.game.mesh.Primitives
import moon.action.game.scene.Actions
import moon.action.game.scene.MatKind
import moon.action.game.scene.Material
import moon.action.game.scene.MeshSkinner
import moon.action.game.scene.ModelBinding
import moon.action.game.scene.Node
import moon.action.game.scene.ParticleSettings
import moon.action.game.scene.ParticleSystem
import moon.action.game.scene.Renderable
import moon.action.game.scene.Skin
import moon.action.game.scene.Tex
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Where imported model files live (set by the app): fighter id → model file path, plus per-model settings. */
object ModelSource {
    /** Returns the model file for a fighter id (imported or shipped), or null for the procedural fighter. */
    var resolve: (String) -> String? = { null }
    /** Optional per-model settings ("yaw" degrees, "height" metres). */
    var settings: (String) -> Map<String, Double> = { emptyMap() }
}

/**
 * One fighter on screen (port of the iOS FighterModel): procedural skinned body or imported model, skeleton joints driven
 * by the keyframe [Animator], aura particles, hit flash, squash & stretch, barrier / power-up markers. Faces +Z.
 */
class FighterView(val def: VisualDef, val modelKey: String = def.id) {
    /** world placement + yaw */
    val root = Node("fighter:${def.id}")
    /** hover / bob / tilt */
    val body = Node("body")
    val joints = HashMap<Joint, Node>()
    val hips = Node("hips")
    val fistL = Node("fistL")
    val fistR = Node("fistR")
    val headTop = Node("headTop")
    private val auraNode = Node("aura")
    private val aura: ParticleSystem = VFX.auraSystem(def.look.aura)
    private val sparks: ParticleSystem = VFX.chargeSparks(def.look.aura)
    private var barrier: Node? = null
    private var powerGlow: Node? = null
    private val materials = ArrayList<Material>()
    private val baseEmission = HashMap<Material, Color4>()
    private var currentAura = -1
    private val auraGround: Node by lazy {
        val n = VFX.glowSprite(def.look.aura, 2.0)
        n.billboard = moon.action.game.scene.Billboard.NONE
        n.setEuler(Vec3(-PI / 2, 0.0, 0.0))
        n.position = Vec3(0.0, 0.03, 0.0)
        n.opacity = 0.0
        root.add(n)
        n
    }
    val animator: Animator
    private var importedHolder: Node? = null
    private var importedBinding: ModelBinding? = null
    private var retarget: Retargeter? = null
    /** Number of game joints mapped onto an imported skeleton (null = procedural model). */
    var importedBones: Int? = null; private set
    val isImported: Boolean get() = importedHolder != null
    private val boneNodes = ArrayList<Node>()
    private var flashLeft = 0.0
    private var stretchT = -1.0
    private val rng = Random(def.id.hashCode())

    init {
        buildSkeleton()
        val path = ModelSource.resolve(modelKey)
        if (path != null) setupImported(path) else buildMesh()
        root.scale = Vec3.repeating(def.look.height)
        animator = Animator(MoveSets.stance(FightStyle.of(def)))
        animator.base = MoveSets.stance(FightStyle.of(def))
        animator.set(animator.base)
        animator.onImpact = { impactStretch() }
        write()
    }

    // MARK: Skeleton

    private fun buildSkeleton() {
        val b = def.look.bulk
        val off = FighterSkeleton.localOffsets(b)
        root.add(body)
        body.position = Vec3(0.0, FighterSkeleton.HOVER, 0.0)
        fun j(joint: Joint?, n: Node, parent: Node, p: Vec3): Node {
            n.position = p
            parent.add(n)
            if (joint != null) joints[joint] = n
            return n
        }
        val B = FighterSkeleton
        j(null, hips, body, off[B.HIPS])
        val spine = j(Joint.spine, Node("spine"), hips, off[B.SPINE])
        val head = j(Joint.head, Node("head"), spine, off[B.HEAD])
        val shL = j(Joint.shoulderL, Node("shoulderL"), spine, off[B.SH_L])
        val elL = j(Joint.elbowL, Node("elbowL"), shL, off[B.EL_L])
        j(null, fistL, elL, off[B.FS_L])
        val shR = j(Joint.shoulderR, Node("shoulderR"), spine, off[B.SH_R])
        val elR = j(Joint.elbowR, Node("elbowR"), shR, off[B.EL_R])
        j(null, fistR, elR, off[B.FS_R])
        val hpL = j(Joint.hipL, Node("hipL"), hips, off[B.HP_L])
        val knL = j(Joint.kneeL, Node("kneeL"), hpL, off[B.KN_L])
        val hpR = j(Joint.hipR, Node("hipR"), hips, off[B.HP_R])
        val knR = j(Joint.kneeR, Node("kneeR"), hpR, off[B.KN_R])
        boneNodes += listOf(hips, spine, head, shL, elL, fistL, shR, elR, fistR, hpL, knL, hpR, knR)
        headTop.position = Vec3(0.0, 0.3, 0.0)
        head.add(headTop)
        auraNode.position = Vec3(0.0, 0.95, 0.0)
        auraNode.add(VFX.particlesNode(aura))
        auraNode.add(VFX.particlesNode(sparks))
        body.add(auraNode)
        // Ground shadow
        val shadow = VFX.meshNode(Primitives.plane(0.95, 0.95), Material(MatKind.ALPHA, Color4.BLACK.alpha(0.5), tex = Tex.SHADOW))
        shadow.setEuler(Vec3(-PI / 2, 0.0, 0.0))
        shadow.position = Vec3(0.0, 0.01, 0.0)
        root.add(shadow)
    }

    private fun buildMesh() {
        val r = FighterMesh.of(def)
        val mats = r.materials.mapValues { (_, m) -> Material(MatKind.TOON, m.color, m.emission, rim = m.rim) }
        materials += mats.values
        for (m in mats.values) baseEmission[m] = m.emission
        // Inverse bind: bones sit at their bind positions (identity rotations) in root space.
        val inv = r.bindPositions.map { p -> Mat4.trs(-p, Quat.IDENTITY, Vec3.ONE) }
        val skin = Skin(boneNodes, inv)
        val body = Renderable.Mesh(r.mesh, mats, skin)
        val hullR = Renderable.Mesh(r.hull, mapOf(0 to Material.outline), skin, body, FighterMesh.OUTLINE.toFloat())
        val hull = Node("hull").also { it.renderable = hullR }
        val mesh = Node("mesh").also { it.renderable = body }
        bodyMesh = body; hullMesh = hullR; meshNode = mesh
        root.add(hull)
        root.add(mesh)
    }

    private fun setupImported(path: String) {
        val opts = ModelSource.settings(modelKey)
        val binding = ModelBinding()
        val holder = Node("imported")
        holder.setEuler(Vec3(0.0, (opts["yaw"] ?: 0.0) * PI / 180, 0.0))
        val container = Node("container").also { it.renderable = Renderable.Model(path, binding) }
        holder.add(container)
        body.add(holder)
        importedHolder = holder
        importedBinding = binding
        binding.onLoaded = {
            val lo = binding.boundsMin; val hi = binding.boundsMax
            val height = max(0.001, hi.y - lo.y)
            val target = opts["height"] ?: 2.15
            holder.scale = Vec3.repeating(target / height)
            val center = (lo + hi) / 2.0
            container.position = Vec3(-center.x, -lo.y, -center.z)
            if (binding.jointNames.isNotEmpty()) {
                val r = Retargeter(binding)
                importedBones = r.mappedCount
                if (r.isValid) retarget = r
            } else importedBones = 0
        }
    }

    /** Orientation of a game joint relative to the hips (reference) node. */
    private fun relative(j: Joint): Quat {
        var q = Quat.IDENTITY
        var n: Node? = joints[j]
        while (n != null && n !== hips) { q = n.orientation * q; n = n.parent }
        return q
    }

    // MARK: Animation

    /** Animation playback rate set by the battle (0 during hit stop / pause, < 1 in slow motion). */
    var animRate = 1.0
    var idleFlourishes = true
    private var idleClock = 0.0
    private var nextFlourish = 2.5 + rng.nextDouble() * 2.5
    val animatorClipName: String? get() = animator.playing
    private var comboStep = 0
    private var shotSide = 0
    private var hitSide = 0

    private fun write() {
        for ((j, n) in joints) animator.cur[j]?.let { n.setEuler(it) }
        body.position = Vec3(0.0, FighterSkeleton.HOVER, 0.0) + animator.curBody
        body.setEuler(animator.curRot)
    }

    /** Advance animation, effects and the imported skeleton (call once per frame with real dt). */
    fun tick(dt: Double) {
        val adt = dt * animRate
        animator.tick(adt)
        if (idleFlourishes && animRate > 0) {
            if (animator.idling) {
                idleClock += adt
                if (idleClock >= nextFlourish) {
                    idleClock = 0.0
                    nextFlourish = 3.5 + rng.nextDouble() * 3.5
                    MoveSets.idles(modelKey).randomOrNull(rng)?.let { animator.play(it) }
                }
            } else if (!(animator.playing ?: "").startsWith("idle")) idleClock = 0.0
        }
        write()
        // Squash & stretch on the impact frame.
        if (stretchT >= 0) {
            stretchT += dt
            val d = 0.12
            if (stretchT >= d) { body.scale = Vec3.ONE; stretchT = -1.0 } else {
                val x = stretchT / d
                val k = sin(x * PI) * (1 - x * 0.3)
                body.scale = Vec3(1 - 0.05 * k, 1 - 0.04 * k, 1 + 0.12 * k)
            }
        }
        if (flashLeft > 0) {
            flashLeft -= dt
            if (flashLeft <= 0) for (m in materials) m.emission = baseEmission[m] ?: Color4.BLACK
        }
        val b = importedBinding
        if (b != null && b.loaded && retarget == null && importedBones == null) b.onLoaded?.invoke()
        if (b != null && b.failed) {
            // Unreadable model: fall back to the procedural fighter.
            importedHolder?.removeFromParent()
            importedHolder = null
            importedBinding = null
            buildMesh()
        }
        retarget?.sync(::relative)
    }

    fun play(c: Clip, speed: Double = 1.0) = animator.play(c, speed)

    fun playIdleFlourish(): String? {
        val c = MoveSets.idles(modelKey).randomOrNull() ?: return null
        animator.play(c)
        idleClock = 0.0
        return c.name
    }

    fun apply(pose: Pose, duration: Double) { if (duration <= 0) animator.set(pose) else animator.play(Moves.hold(pose, duration)) }

    fun stance() {
        idleFlourishes = true
        if (animator.isHolding) animator.play(Clip("stance", listOf(Key(0.14, animator.base, body = Vec3.ZERO, rot = Vec3.ZERO, ease = Ease.inOut))))
    }

    fun attack(i: Int, speed: Double = 1.0): Clip = Moves.string[i % Moves.string.size].also { animator.play(it, speed) }

    fun finisher(variant: Int? = null, speed: Double = 1.0): Clip {
        comboStep++
        return Moves.finishers[(variant ?: comboStep) % Moves.finishers.size].also { animator.play(it, speed) }
    }

    fun dash() = animator.play(MoveData.dash)

    fun blast(big: Boolean = false): Clip {
        shotSide++
        val c = if (big) MoveData.shotBig else if (shotSide % 2 == 1) MoveData.shotR else MoveData.shotL
        animator.play(c)
        return c
    }

    /** Play a shot clip; the basic one-hand shot alternates hands on repeats. */
    fun shoot(clip: Clip, speed: Double = 1.0): Clip {
        if (clip.name == "shotR" || clip.name == "shotL") {
            shotSide++
            val c = if (shotSide % 2 == 1) MoveData.shotR else MoveData.shotL
            animator.play(c, speed)
            return c
        }
        animator.play(clip, speed)
        return clip
    }

    fun stepBack() = animator.play(MoveData.stepBack)
    fun sidestep(dir: Double) = animator.play(if (FightStyle.of(def) == FightStyle.DANCER) MoveData.sideFlip(dir) else MoveData.sidestep(dir))
    val forwardDashClip: Clip get() = if (FightStyle.of(def) == FightStyle.DANCER) MoveData.slideDash else MoveData.forwardDash
    fun charge() = animator.play(MoveData.charge)

    /** Move-specific hit reaction. Heavy (launching) hits always use a knockdown or a launch. */
    fun react(r: HitReact, heavy: Boolean) {
        hitSide++
        val side = if (hitSide % 2 == 0) 1.0 else -1.0
        val clip = when {
            r == HitReact.SLAM && heavy -> MoveData.slam
            r == HitReact.TRIP -> MoveData.trip
            heavy -> MoveData.launched
            r == HitReact.GUT -> MoveData.hitGut
            r == HitReact.SPIN || r == HitReact.SLAM || r == HitReact.LAUNCH -> MoveData.hitSpin(side)
            r == HitReact.BLAST -> MoveData.hitBlast
            else -> MoveData.hitHead
        }
        animator.play(clip)
        flash()
    }

    fun hurt(heavy: Boolean) {
        if (heavy) animator.play(MoveData.launched) else {
            hitSide++
            animator.play(if (hitSide % 2 == 0) MoveData.hitGut else MoveData.hitHead)
        }
        flash()
    }

    fun ko() {
        idleFlourishes = false
        setAura(0)
        animator.play(MoveData.knockedOut)
    }

    fun revive() {
        idleFlourishes = true
        animator.set(animator.base)
        write()
    }

    fun victory() {
        setAura(1)
        idleFlourishes = false
        animator.play(MoveSets.victory(modelKey))
    }

    // MARK: FX helpers

    /** 0 off, 1 idle glow, 2 charging, 3 burst */
    fun setAura(level: Int) {
        if (level == currentAura) return
        currentAura = level
        val l = level.coerceIn(0, 3)
        val on = if (ParticleSettings.enabled) 1.0 else 0.0
        aura.birthRate = listOf(0.0, 0.0, 150.0, 230.0)[l] * on
        sparks.birthRate = listOf(0.0, 0.0, 14.0, 24.0)[l] * on
        val g = auraGround
        g.removeAllActions()
        if (l >= 2) {
            g.run(Actions.fadeTo(0.55, 0.15))
            g.run(Actions.forever { Actions.sequence(Actions.scaleTo(1.15, 0.3, Actions.easeInOut), Actions.scaleTo(0.9, 0.3, Actions.easeInOut)) }, "pulse")
        } else g.run(Actions.fadeTo(0.0, 0.25))
    }

    /** Re-apply aura emission after the particle setting changes. */
    fun refreshAura() {
        val l = currentAura
        currentAura = -1
        setAura(l)
    }

    /** Squash & stretch on the impact frame: a quick stretch along the strike, then settle. */
    fun impactStretch() { stretchT = 0.0 }

    fun flash() {
        for (m in materials) m.emission = Color4.white(0.45)
        flashLeft = 0.07
    }

    private var bodyMesh: Renderable.Mesh? = null
    private var hullMesh: Renderable.Mesh? = null
    private var meshNode: Node? = null
    private var snapSkin: MeshSkinner? = null
    private var snapFrame = 0L

    /**
     * Static copy of the current pose (body + outline, root-local space) for ghost trails: skinned once on the CPU, and
     * the returned meshes can be shared by several ghost nodes (the renderer uploads a shared mesh once).
     */
    fun snapshot(): Pair<Renderable.Mesh, Renderable.Mesh>? {
        val body = bodyMesh ?: return null
        val hull = hullMesh ?: return null
        val sk = snapSkin ?: MeshSkinner(body).also { snapSkin = it }
        sk.node = meshNode
        sk.pose(--snapFrame)
        val src = body.mesh
        val pos = sk.pos.copyOf()
        val nrm = sk.nrm.copyOf()
        val bodyData = moon.action.game.mesh.MeshData(pos, nrm, src.uvs, null, null, src.slots)
        val hp = FloatArray(pos.size)
        val off = FighterMesh.OUTLINE.toFloat()
        for (i in 0 until pos.size / 3) {
            val nx = nrm[i * 3]; val ny = nrm[i * 3 + 1]; val nz = nrm[i * 3 + 2]
            val l = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            val k = if (l > 1e-8f) off / l else 0f
            hp[i * 3] = pos[i * 3] + nx * k; hp[i * 3 + 1] = pos[i * 3 + 1] + ny * k; hp[i * 3 + 2] = pos[i * 3 + 2] + nz * k
        }
        val hullData = moon.action.game.mesh.MeshData(hp, nrm, null, null, null, hull.mesh.slots)
        return Renderable.Mesh(bodyData, body.materials, null) to Renderable.Mesh(hullData, hull.materials, null)
    }

    fun afterimage(parent: Node) = VFX.vanish(root.worldPosition, 2.1 * def.look.height, def.look.aura, parent)

    fun setVisible(v: Boolean) { root.opacity = if (v) 1.0 else 0.15 }

    fun setBarrier(on: Boolean) {
        if (on && barrier == null) {
            val s = VFX.meshNode(Primitives.sphere(1.05, 16, 24), Material(MatKind.RIM, Color4.hex(0x6FD0FF)))
            s.position = Vec3(0.0, 1.0, 0.0)
            s.run(Actions.forever { Actions.sequence(Actions.scaleTo(1.05, 0.4), Actions.scaleTo(0.97, 0.4)) })
            body.add(s)
            barrier = s
        } else if (!on) {
            barrier?.let { it.run(Actions.sequence(Actions.fadeOut(0.2), Actions.remove())) }
            barrier = null
        }
    }

    fun setPowered(on: Boolean) {
        if (on && powerGlow == null) {
            val g = VFX.meshNode(Primitives.torus(0.55, 0.015, 40, 6), Material.energy(Color4.hex(0xFF6A5A), 0.8))
            g.position = Vec3(0.0, 0.03, 0.0)
            g.run(Actions.forever { Actions.sequence(Actions.scaleTo(1.15, 0.5), Actions.scaleTo(0.95, 0.5)) })
            root.add(g)
            powerGlow = g
        } else if (!on) {
            powerGlow?.removeFromParent()
            powerGlow = null
        }
    }

    /** Right hand in world space (imported models use their hand bone). */
    val handWorld: Vec3
        get() {
            val b = importedBinding
            val r = retarget
            val h = r?.handR
            val holder = importedHolder
            if (b != null && r != null && h != null && holder != null) {
                val container = holder.children.firstOrNull() ?: return fistR.worldPosition
                return container.convertToWorld(r.position(h))
            }
            return fistR.worldPosition
        }

    val chestWorld: Vec3 get() = root.worldPosition + Vec3(0.0, 1.35 * def.look.height, 0.0)
}
