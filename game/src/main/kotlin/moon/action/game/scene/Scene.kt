package moon.action.game.scene

import moon.action.game.math.Color4
import moon.action.game.math.Mat4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.math.rotationQuat
import moon.action.game.mesh.MeshData
import kotlin.math.atan2

/** Procedural textures shared by materials (rasterised by [Textures]). */
enum class Tex { NONE, GLOW, SPARK, STARBURST, RING, FLAME, SMOKE, STREAK, CRESCENT, SHADOW, GROUND, SKY }

enum class MatKind {
    /** cel-shaded lit surface (fighters, scenery) */
    TOON,
    /** inverted-hull outline */
    OUTLINE,
    /** unlit additive energy (glows, beams, sparks) */
    ADD,
    /** unlit alpha-blended (smoke, dust, shadows) */
    ALPHA,
    /** unlit opaque (sky, moon) */
    UNLIT,
    /** additive with fresnel falloff (beam core: bright facing the camera) */
    BEAM,
    /** additive with inverse fresnel (rim shell: bright at the silhouette) */
    RIM,
}

/** Material description; the renderer mirrors changes (it checks [version]). */
class Material(val kind: MatKind, color: Color4 = Color4.WHITE, emission: Color4 = Color4.BLACK, val tex: Tex = Tex.NONE,
               val doubleSided: Boolean = kind == MatKind.ADD || kind == MatKind.ALPHA, val rim: Boolean = true, val uvScale: Double = 1.0) {
    var version = 0; private set
    var color: Color4 = color
        set(v) { if (field != v) { field = v; version++ } }
    var emission: Color4 = emission
        set(v) { if (field != v) { field = v; version++ } }

    fun copy() = Material(kind, color, emission, tex, doubleSided, rim, uvScale)

    companion object {
        fun toon(c: Color4, rim: Boolean = true, emission: Color4 = Color4.BLACK) = Material(MatKind.TOON, c, emission, rim = rim)
        fun energy(c: Color4, alpha: Double = 1.0) = Material(MatKind.ADD, c.alpha(alpha))
        fun sprite(tex: Tex, c: Color4, additive: Boolean = true) = Material(if (additive) MatKind.ADD else MatKind.ALPHA, c, tex = tex)
        val outline = Material(MatKind.OUTLINE, Color4.white(0.04))
    }
}

/** Linear-blend skin: bones (nodes) and their inverse bind matrices in the mesh node's space. */
class Skin(val bones: List<Node>, val inverseBind: List<Mat4>)

sealed class Renderable {
    /** Triangle mesh, one primitive per slot of [mesh] (materials keyed by slot). */
    class Mesh(val mesh: MeshData, val materials: Map<Int, Material>, val skin: Skin? = null,
               /** Outline hull of this body mesh (same vertices pushed out by [outlineOffset]); posed from the body's skinning. */
               val outlineOf: Mesh? = null, val outlineOffset: Float = 0f) : Renderable()

    /** Imported glTF model file (the renderer loads it; skeleton joints are driven through [ModelBinding]). */
    class Model(val path: String, val binding: ModelBinding) : Renderable()

    /** CPU particle system (rendered as camera-facing quads in world space). */
    class Particles(val system: ParticleSystem) : Renderable()
}

/** How a node is oriented toward the camera each frame. */
enum class Billboard { NONE, FULL, Y_AXIS }

/** Scene graph node (SceneKit-style): local TRS, children, opacity, optional renderable, timed actions. */
open class Node(var name: String = "") {
    var position: Vec3 = Vec3.ZERO
        set(v) { if (v != field) { field = v; localVersion++ } }
    var orientation: Quat = Quat.IDENTITY
        set(v) { if (v != field) { field = v; localVersion++ } }
    var scale: Vec3 = Vec3.ONE
        set(v) { if (v != field) { field = v; localVersion++ } }

    // World-matrix cache: valid while our local TRS is unchanged and the parent's cached matrix is the same one we used.
    private var localVersion = 0
    private var cachedWorld: Mat4? = null
    private var cachedLocalVersion = -1
    private var cachedParent: Node? = null
    private var cachedParentStamp = -1L
    private var worldStamp = 0L
    var opacity = 1.0
    var hidden = false
    var billboard = Billboard.NONE
    var renderable: Renderable? = null
    /** Bumped when the renderable changes so the renderer rebuilds it. */
    var renderVersion = 0

    var parent: Node? = null; private set
    val children = ArrayList<Node>()
    internal val actions = ArrayList<Action>()

    fun setEuler(e: Vec3) { orientation = Quat.euler(e) }

    fun add(n: Node): Node {
        n.parent?.children?.remove(n)
        n.parent = this
        children += n
        return n
    }

    fun removeFromParent() {
        parent?.children?.remove(this)
        parent = null
    }

    val localMatrix: Mat4 get() = Mat4.trs(position, orientation, scale)

    /** Cached world transform (recomputed only when this node or an ancestor moved). Treat as read-only. */
    val worldMatrix: Mat4
        get() {
            val p = parent
            val pw = p?.worldMatrix
            val pStamp = p?.worldStamp ?: 0L
            val c = cachedWorld
            if (c != null && cachedLocalVersion == localVersion && cachedParent === p && cachedParentStamp == pStamp) return c
            val w = if (pw != null) pw * localMatrix else localMatrix
            cachedWorld = w; cachedLocalVersion = localVersion; cachedParent = p; cachedParentStamp = pStamp
            worldStamp = ++stampCounter
            return w
        }
    val worldPosition: Vec3 get() = worldMatrix.translation
    val worldOrientation: Quat get() = parent?.let { it.worldOrientation * orientation } ?: orientation
    /** Local +Z expressed in world space (SceneKit's simdWorldFront is −Z; fighters face +Z so this is "forward"). */
    val worldForward: Vec3 get() = worldOrientation.act(Vec3(0.0, 0.0, 1.0))

    /** Effective opacity including ancestors. */
    val worldOpacity: Double get() = opacity * (parent?.worldOpacity ?: 1.0)
    val worldHidden: Boolean get() = hidden || (parent?.worldHidden ?: false)

    fun convertToWorld(p: Vec3) = worldMatrix.transformPoint(p)

    fun visit(f: (Node) -> Unit) {
        f(this)
        // Index walk (no per-node list copy); tolerates the callback removing the current child.
        var i = 0
        while (i < children.size) {
            val c = children[i]
            c.visit(f)
            if (i < children.size && children[i] === c) i++
        }
    }

    // MARK: Actions

    fun run(a: Action, key: String? = null): Node {
        if (key != null) removeAction(key)
        a.key = key
        actions += a
        return this
    }

    fun removeAction(key: String) { actions.removeAll { it.key == key } }
    fun removeAllActions() { actions.clear() }
    val hasActions: Boolean get() = actions.isNotEmpty()

    internal fun stepActions(dt: Double) {
        if (actions.isNotEmpty()) {
            val it = if (actions.size == 1) listOf(actions[0]) else actions.toList()
            for (a in it) if (a.step(this, dt)) actions.remove(a)
        }
        var i = 0
        while (i < children.size) {
            val c = children[i]
            c.stepActions(dt)
            if (i < children.size && children[i] === c) i++
        }
    }

    companion object {
        private var stampCounter = 0L
    }

    /**
     * Deep copy of the node tree (meshes shared, materials cloned so opacity can differ, skins remapped onto the copied
     * bones, imported models and particles dropped). Used for afterimages.
     */
    fun cloneTree(): Node {
        val map = HashMap<Node, Node>()
        fun copy(o: Node): Node {
            val n = Node(o.name)
            n.position = o.position; n.orientation = o.orientation; n.scale = o.scale; n.opacity = o.opacity; n.hidden = o.hidden
            n.billboard = o.billboard
            map[o] = n
            for (c in o.children) n.add(copy(c))
            return n
        }
        val root = copy(this)
        val copies = HashMap<Renderable.Mesh, Renderable.Mesh>()
        // Bodies first, then outline hulls (which point at their copied body).
        for (pass in 0..1) for ((o, n) in map) {
            val r = o.renderable as? Renderable.Mesh ?: continue
            if ((r.outlineOf != null) != (pass == 1)) continue
            val skin = r.skin?.let { sk -> Skin(sk.bones.map { map[it] ?: it }, sk.inverseBind) }
            val c = Renderable.Mesh(r.mesh, r.materials.mapValues { it.value.copy() }, skin, r.outlineOf?.let { copies[it] }, r.outlineOffset)
            copies[r] = c
            n.renderable = c
        }
        return root
    }
}

/** SceneKit-style timed action on a node. Returns true from [step] when finished. */
abstract class Action {
    var key: String? = null
    abstract fun step(n: Node, dt: Double): Boolean
}

object Actions {
    /** Custom action: f(node, elapsedFraction 0…1). */
    fun custom(duration: Double, f: (Node, Double) -> Unit): Action = object : Action() {
        var t = 0.0
        override fun step(n: Node, dt: Double): Boolean {
            t += dt
            f(n, if (duration <= 0) 1.0 else minOf(1.0, t / duration))
            return t >= duration
        }
    }

    fun wait(duration: Double): Action = custom(duration) { _, _ -> }

    fun run(f: (Node) -> Unit): Action = object : Action() {
        override fun step(n: Node, dt: Double): Boolean { f(n); return true }
    }

    fun remove(): Action = run { it.removeFromParent() }

    fun sequence(vararg a: Action): Action = object : Action() {
        var i = 0
        override fun step(n: Node, dt: Double): Boolean {
            var left = dt
            while (i < a.size) {
                if (!a[i].step(n, left)) return false
                i++
                left = 0.0
            }
            return true
        }
    }

    fun group(vararg a: Action): Action = object : Action() {
        val done = BooleanArray(a.size)
        override fun step(n: Node, dt: Double): Boolean {
            for (k in a.indices) if (!done[k]) done[k] = a[k].step(n, dt)
            return done.all { it }
        }
    }

    fun repeat(count: Int, factory: () -> Action): Action = object : Action() {
        var i = 0
        var cur = factory()
        override fun step(n: Node, dt: Double): Boolean {
            if (cur.step(n, dt)) {
                i++
                if (i >= count) return true
                cur = factory()
            }
            return false
        }
    }

    fun forever(factory: () -> Action): Action = repeat(Int.MAX_VALUE, factory)

    fun fadeTo(target: Double, duration: Double): Action {
        var from = Double.NaN
        return custom(duration) { n, t -> if (from.isNaN()) from = n.opacity; n.opacity = from + (target - from) * t }
    }

    fun fadeOut(duration: Double) = fadeTo(0.0, duration)
    fun fadeIn(duration: Double) = fadeTo(1.0, duration)

    fun scaleTo(target: Double, duration: Double, ease: (Double) -> Double = { it }): Action {
        var from: Vec3? = null
        return custom(duration) { n, t ->
            val f = from ?: n.scale.also { from = it }
            n.scale = Vec3.mix(f, Vec3.repeating(target), ease(t))
        }
    }

    fun scaleBy(k: Double, duration: Double): Action {
        var from: Vec3? = null
        return custom(duration) { n, t ->
            val f = from ?: n.scale.also { from = it }
            n.scale = Vec3.mix(f, f * k, t)
        }
    }

    fun scaleXTo(x: Double, duration: Double): Action = custom(duration) { n, t -> n.scale = n.scale.copy(x = 1 + (x - 1) * t) }

    fun moveTo(target: Vec3, duration: Double): Action {
        var from: Vec3? = null
        return custom(duration) { n, t ->
            val f = from ?: n.position.also { from = it }
            n.position = Vec3.mix(f, target, t)
        }
    }

    fun rotateBy(axis: Vec3, angle: Double, duration: Double): Action {
        var from: Quat? = null
        return custom(duration) { n, t ->
            val f = from ?: n.orientation.also { from = it }
            n.orientation = f * Quat.axisAngle(axis, angle * t)
        }
    }

    val easeInOut: (Double) -> Double = { t -> t * t * (3 - 2 * t) }
}

/** Perspective camera (vertical FOV in degrees). */
class Camera {
    var position = Vec3(0.0, 2.2, -6.0)
    var target = Vec3(0.0, 1.4, 0.0)
    var fov = 48.0
    var near = 0.1
    var far = 400.0

    fun lookAt(eye: Vec3, at: Vec3) { position = eye; target = at }

    val worldMatrix: Mat4 get() = Mat4.lookAtWorld(position, target)

    /** Screen projection: returns (x 0…1 from left, y 0…1 from top, depth > 0 when in front) for a viewport aspect (w / h). */
    fun project(p: Vec3, aspect: Double): Triple<Double, Double, Double> {
        val view = worldMatrix.inverse()
        val c = view.transformPoint(p)
        val depth = -c.z
        if (depth <= 1e-4) return Triple(0.5, 0.5, -1.0)
        val f = 1 / kotlin.math.tan(Math.toRadians(fov) / 2)
        val x = (c.x * f / aspect) / depth
        val y = (c.y * f) / depth
        return Triple(0.5 + x / 2, 0.5 - y / 2, depth)
    }
}

/** Root of a 3D scene: world graph, lights description, camera, background. */
class Scene {
    val root = Node("root")
    val camera = Camera()
    var background = Color4.hex(0x0A0F2E)
    var sunDirection = Vec3(-0.4, -0.75, 0.55).normalized()
    var sunColor = Color4.hex(0xDCE3FF)
    var sunIntensity = 1.0
    var ambient = Color4.hex(0x58608F)
    var ambientIntensity = 1.0
    var bloom = 0.25
    var fogColor = Color4.hex(0x4D3F84)

    /** Advance node actions and particle systems, then orient billboards toward the camera. */
    fun update(dt: Double) {
        root.stepActions(dt)
        root.visit { n ->
            (n.renderable as? Renderable.Particles)?.system?.step(dt, n)
        }
    }

    fun orientBillboards() {
        val cam = camera.position
        root.visit { n ->
            if (n.billboard == Billboard.NONE) return@visit
            val wp = n.worldPosition
            val parentRot = n.parent?.worldOrientation ?: Quat.IDENTITY
            val toCam = cam - wp
            val worldRot = when (n.billboard) {
                Billboard.Y_AXIS -> Quat.axisAngle(Vec3.UP, atan2(toCam.x, toCam.z))
                else -> {
                    val f = toCam.normalized()
                    val m = Mat4.lookAtWorld(wp, wp - f)
                    // lookAtWorld makes −Z point at the target; we want +Z (plane front) toward the camera.
                    m.rotationQuat()
                }
            }
            n.orientation = parentRot.conjugate * worldRot
        }
    }
}

/** Bridges imported model skeletons: the renderer fills joint names / rest transforms, the game writes poses. */
class ModelBinding {
    /** Joint names reported by the renderer after loading (index = joint id). */
    var jointNames: List<String> = emptyList()
    var jointParents: IntArray = IntArray(0)
    /** Rest local transforms (TRS) of each joint. */
    var restTranslation: List<Vec3> = emptyList()
    var restRotation: List<Quat> = emptyList()
    var restScale: List<Vec3> = emptyList()
    /** Bounds of the model in its own space (filled by the renderer). */
    var boundsMin = Vec3.ZERO
    var boundsMax = Vec3.ONE
    @Volatile var loaded = false
    var failed = false
    /** Local rotations written by the retargeter each frame (null = keep rest). */
    var poseRotation: Array<Quat?> = emptyArray()
    var poseTranslation: Array<Vec3?> = emptyArray()
    var onLoaded: (() -> Unit)? = null
}
