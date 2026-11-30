package moon.action.app.render

import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndexBuffer
import com.google.android.filament.MaterialInstance
import com.google.android.filament.RenderableManager
import com.google.android.filament.Scene as FScene
import com.google.android.filament.VertexBuffer
import moon.action.game.math.Mat4
import moon.action.game.mesh.CpuSkin
import moon.action.game.scene.MeshSkinner
import moon.action.game.mesh.GltfModel
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.math.rotationQuat
import moon.action.game.scene.MatKind
import moon.action.game.scene.Material
import moon.action.game.scene.ModelBinding
import moon.action.game.scene.Node
import moon.action.game.scene.ParticleSystem
import moon.action.game.scene.Renderable
import moon.action.game.scene.Scene
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mirrors a game [Scene] onto Filament every frame: one renderable per mesh node (primitive per material slot, skinned
 * posed on the CPU when the mesh has bones), dynamic particle buffers, and imported glTF models (also CPU-skinned).
 */
class SceneSync(private val engine: Engine, private val fscene: FScene, private val mats: Materials, private val textures: TextureCache,
                private val meshes: MeshCache,
                private val readModel: (String) -> ByteArray?) {

    private abstract inner class Binding {
        val entity: Int = EntityManager.get().create()
        var seen = 0L
        abstract fun destroy()
    }

    private inner class MeshBinding(node: Node, val r: Renderable.Mesh) : Binding() {
        val gpu = meshes.get(r.mesh)
        val slots = gpu.ranges.keys.toList()
        val materials = slots.map { r.materials[it] ?: r.materials.values.firstOrNull() ?: Material.toon(moon.action.game.math.Color4.WHITE) }
        val instances: List<MaterialInstance> = materials.map { instanceFor(it, false) }
        val fadeInstances = arrayOfNulls<MaterialInstance>(slots.size)
        val versions = IntArray(slots.size) { -1 }
        var lastOpacity = -1.0
        var fading = false
        var visible = true
        val boneCount = r.skin?.bones?.size ?: 0
        // Skinned meshes are posed on the CPU into a per-instance buffer (no GPU skinning variant: Filament's 256-bone
        // skinning shaders fail to link on some GLES implementations).
        val dyn: DynamicMesh? = if (boneCount > 0 && r.mesh.joints != null && r.mesh.weights != null)
            DynamicMesh(engine, r.mesh.vertexCount, r.mesh.uvs, slots.map { r.mesh.slots[it]!! }) else null
        val skinner: MeshSkinner? = dyn?.let { skinnerFor(r) }
        var lastWorld: Mat4? = null

        init {
            val b = RenderableManager.Builder(slots.size)
                .boundingBox(Box(0f, 1f, 0f, 50f, 50f, 50f))
                .culling(false).castShadows(false).receiveShadows(false)
            slots.forEachIndexed { i, s ->
                if (dyn != null) {
                    val (off, count) = dyn.ranges[i]
                    b.geometry(i, RenderableManager.PrimitiveType.TRIANGLES, dyn.vb, dyn.ib, off, count)
                } else {
                    val (off, count) = gpu.ranges[s]!!
                    b.geometry(i, RenderableManager.PrimitiveType.TRIANGLES, gpu.vb, gpu.ib, off, count)
                }
                b.material(i, instances[i])
            }
            if (materials.any { it.kind == MatKind.ADD || it.kind == MatKind.ALPHA || it.kind == MatKind.BEAM || it.kind == MatKind.RIM }) b.priority(5)
            b.build(engine, entity)
            engine.transformManager.create(entity)
            fscene.addEntity(entity)
            update(node)
        }

        fun update(node: Node) {
            meshes.get(r.mesh)
            val rm = engine.renderableManager
            val inst = rm.getInstance(entity)
            val hidden = node.worldHidden || node.worldOpacity <= 0.01
            val op = node.worldOpacity
            // Outlines vanish on translucent copies (afterimages).
            val outlineOnly = materials.all { it.kind == MatKind.OUTLINE }
            val show = !hidden && !(outlineOnly && op < 0.99)
            if (show != visible) {
                rm.setLayerMask(inst, 0xFF, if (show) 0xFF else 0)
                visible = show
            }
            if (!show) return
            val tm = engine.transformManager
            val wm = node.worldMatrix
            // World matrices are cached per node: the same object means nothing moved.
            if (wm !== lastWorld) {
                lastWorld = wm
                tm.setTransform(tm.getInstance(entity), wm.toFloatArray(xform))
            }
            val wantFade = op < 0.99
            for (i in slots.indices) {
                val m = materials[i]
                val fadeSwitch = m.kind == MatKind.TOON && wantFade != fading
                if (m.version != versions[i] || op != lastOpacity || fadeSwitch) {
                    versions[i] = m.version
                    val mi = if (m.kind == MatKind.TOON && wantFade) {
                        fadeInstances[i] ?: instanceFor(m, true).also { fadeInstances[i] = it }
                    } else instances[i]
                    apply(mi, m, op)
                    if (fadeSwitch) rm.setMaterialInstanceAt(inst, i, mi)
                }
            }
            if (materials.any { it.kind == MatKind.TOON }) fading = wantFade
            lastOpacity = op
            val sk = skinner
            if (sk != null && dyn != null) {
                sk.node = node
                val src = r.outlineOf?.let { skinnerFor(it) }
                if (src != null) {
                    // Outline hull: derived from the body's skinning; unlit, so only positions are uploaded.
                    if (sk.outlineFrom(src, r.outlineOffset, frame)) dyn.uploadPositions(sk.pos)
                } else if (sk.pose(frame)) dyn.upload(sk.pos, sk.nrm)
            }
        }

        override fun destroy() {
            fscene.removeEntity(entity)
            engine.destroyEntity(entity)
            for (mi in instances) engine.destroyMaterialInstance(mi)
            for (mi in fadeInstances) if (mi != null) engine.destroyMaterialInstance(mi)
            dyn?.destroy()
            skinners.remove(r)
            EntityManager.get().destroy(entity)
        }
    }

    private inner class ParticleBinding(node: Node, val ps: ParticleSystem) : Binding() {
        val cap = ps.maxParticles
        val vb: VertexBuffer = VertexBuffer.Builder().vertexCount(cap * 4).bufferCount(3)
            .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 12)
            .attribute(VertexBuffer.VertexAttribute.UV0, 1, VertexBuffer.AttributeType.FLOAT2, 0, 8)
            .attribute(VertexBuffer.VertexAttribute.COLOR, 2, VertexBuffer.AttributeType.FLOAT4, 0, 16)
            .build(engine)
        val ib: IndexBuffer = IndexBuffer.Builder().indexCount(cap * 6).bufferType(IndexBuffer.Builder.IndexType.UINT).build(engine)
        // Ring of upload buffers: Filament reads them asynchronously on its render thread.
        val posRing = Array(3) { direct(cap * 4 * 12) }
        val colRing = Array(3) { direct(cap * 4 * 16) }
        var ring = 0
        val posF = FloatArray(cap * 4 * 3)
        val colF = FloatArray(cap * 4 * 4)
        val qb = ParticleSystem.QuadBuffer()
        val mi: MaterialInstance = mats.get(if (ps.additive) "particle_add" else "particle_alpha").createInstance()
        var visible = true

        init {
            val idx = direct(cap * 6 * 4)
            for (q in 0 until cap) {
                val b = q * 4
                idx.putInt(b); idx.putInt(b + 1); idx.putInt(b + 2); idx.putInt(b); idx.putInt(b + 2); idx.putInt(b + 3)
            }
            idx.flip()
            ib.setBuffer(engine, idx)
            val uv = direct(cap * 4 * 8)
            repeat(cap) { uv.putFloat(0f); uv.putFloat(1f); uv.putFloat(1f); uv.putFloat(1f); uv.putFloat(1f); uv.putFloat(0f); uv.putFloat(0f); uv.putFloat(0f) }
            uv.flip()
            vb.setBufferAt(engine, 1, uv)
            // Start with degenerate (zero-area, transparent) quads so the buffers are always initialised.
            val pos = posRing[0]; val col = colRing[0]
            pos.asFloatBuffer().put(posF); col.asFloatBuffer().put(colF)
            vb.setBufferAt(engine, 0, pos)
            vb.setBufferAt(engine, 2, col)
            ring = 1
            mi.setParameter("tex", textures.get(ps.tex), textures.clampSampler)
            RenderableManager.Builder(1).boundingBox(Box(0f, 0f, 0f, 500f, 500f, 500f)).culling(false).castShadows(false).receiveShadows(false)
                .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, vb, ib, 0, 6).material(0, mi).priority(6).build(engine, entity)
            fscene.addEntity(entity)
            update(node)
        }

        fun update(node: Node) {
            ps.quadsInto(qb, cap)
            val n = qb.count
            val rm = engine.renderableManager
            val inst = rm.getInstance(entity)
            if (n == 0 || node.worldHidden) {
                if (visible) { rm.setLayerMask(inst, 0xFF, 0); visible = false }
                return
            }
            if (!visible) { rm.setLayerMask(inst, 0xFF, 0xFF); visible = true }
            val op = node.worldOpacity
            val rx = camRight.x; val ry = camRight.y; val rz = camRight.z
            val ux = camUp.x; val uy = camUp.y; val uz = camUp.z
            val fx = camForward.x; val fy = camForward.y; val fz = camForward.z
            var pi = 0; var ci = 0
            for (i in 0 until n) {
                val half = qb.size[i] / 2
                var axx: Double; var axy: Double; var axz: Double
                var ayx: Double; var ayy: Double; var ayz: Double
                val sl = qb.slen[i]
                if (sl > 1e-4) {
                    // Stretch along the screen-projected velocity.
                    val sx = qb.sx[i]; val sy = qb.sy[i]; val sz = qb.sz[i]
                    val k = sx * fx + sy * fy + sz * fz
                    var dx = sx - fx * k; var dy = sy - fy * k; var dz = sz - fz * k
                    var dl = sqrt(dx * dx + dy * dy + dz * dz)
                    if (dl < 1e-4) { dx = rx; dy = ry; dz = rz; dl = sqrt(dx * dx + dy * dy + dz * dz) }
                    dx /= dl; dy /= dl; dz /= dl
                    val la = half + sl / 2
                    axx = dx * la; axy = dy * la; axz = dz * la
                    // ay = normalize(f × d) * half/2
                    var cx = fy * dz - fz * dy; var cy = fz * dx - fx * dz; var cz = fx * dy - fy * dx
                    val cl = sqrt(cx * cx + cy * cy + cz * cz).coerceAtLeast(1e-9)
                    val lb = half * 0.5 / cl
                    cx *= lb; cy *= lb; cz *= lb
                    ayx = cx; ayy = cy; ayz = cz
                } else {
                    val c = cos(qb.angle[i]); val sn = sin(qb.angle[i])
                    axx = (rx * c + ux * sn) * half; axy = (ry * c + uy * sn) * half; axz = (rz * c + uz * sn) * half
                    ayx = (ux * c - rx * sn) * half; ayy = (uy * c - ry * sn) * half; ayz = (uz * c - rz * sn) * half
                }
                val px = qb.cx[i]; val py = qb.cy[i]; val pz = qb.cz[i]
                posF[pi++] = (px - axx - ayx).toFloat(); posF[pi++] = (py - axy - ayy).toFloat(); posF[pi++] = (pz - axz - ayz).toFloat()
                posF[pi++] = (px + axx - ayx).toFloat(); posF[pi++] = (py + axy - ayy).toFloat(); posF[pi++] = (pz + axz - ayz).toFloat()
                posF[pi++] = (px + axx + ayx).toFloat(); posF[pi++] = (py + axy + ayy).toFloat(); posF[pi++] = (pz + axz + ayz).toFloat()
                posF[pi++] = (px - axx + ayx).toFloat(); posF[pi++] = (py - axy + ayy).toFloat(); posF[pi++] = (pz - axz + ayz).toFloat()
                val r = linF(qb.r[i]); val g = linF(qb.g[i]); val b = linF(qb.b[i]); val a = (qb.a[i] * op).toFloat()
                repeat(4) { colF[ci++] = r; colF[ci++] = g; colF[ci++] = b; colF[ci++] = a }
            }
            val pos = posRing[ring]; val col = colRing[ring]
            ring = (ring + 1) % posRing.size
            pos.clear(); col.clear()
            pos.asFloatBuffer().put(posF, 0, n * 12)
            col.asFloatBuffer().put(colF, 0, n * 16)
            vb.setBufferAt(engine, 0, pos, 0, n * 4 * 12)
            vb.setBufferAt(engine, 2, col, 0, n * 4 * 16)
            rm.setGeometryAt(inst, 0, RenderableManager.PrimitiveType.TRIANGLES, vb, ib, 0, n * 6)
        }

        override fun destroy() {
            fscene.removeEntity(entity)
            engine.destroyEntity(entity)
            engine.destroyMaterialInstance(mi)
            engine.destroyVertexBuffer(vb)
            engine.destroyIndexBuffer(ib)
            EntityManager.get().destroy(entity)
        }
    }

    /** Imported glTF model: parsed in Kotlin, drawn with the cel material, skinned on the CPU every frame. */
    private inner class ModelBindingImpl(node: Node, val r: Renderable.Model) : Binding() {
        var model: GltfModel? = null
        var look: GltfLook? = null
        val meshesOut = ArrayList<DynamicMesh>()
        val partEntities = ArrayList<Int>()
        var outPos: Array<FloatArray> = emptyArray()
        var outNrm: Array<FloatArray> = emptyArray()
        var jointMats: Array<FloatArray> = emptyArray()
        var visible = true
        var posedOnce = false

        /** Parsing happens on a worker thread (large models take a while); GPU objects are created on the main thread. */
        val pending: java.util.concurrent.Future<GltfModel?> = loader.submit<GltfModel?> { parseCached(r.path) }

        init {
            update(node)
        }

        private fun finishLoad(b: ModelBinding) {
            try {
                val m = pending.get() ?: run { b.failed = true; return }
                if (m.parts.isEmpty()) { b.failed = true; return }
                val lk = GltfLook(engine, mats, textures.get(moon.action.game.scene.Tex.NONE))
                look = lk
                for (p in m.parts) {
                    // glTF puts the UV origin at the image's top-left; Filament samples uploaded images bottom-up (gltfio
                    // flips too). Verified against the emulator: without the flip the texture comes out as a mosaic.
                    val uv = p.uvs?.let { u -> FloatArray(u.size) { k -> if (k % 2 == 1) 1f - u[k] else u[k] } }
                    val dm = DynamicMesh(engine, p.vertexCount, uv, listOf(p.indices))
                    meshesOut += dm
                    val e = EntityManager.get().create()
                    val (off, count) = dm.ranges[0]
                    RenderableManager.Builder(1).boundingBox(Box(0f, 1f, 0f, 50f, 50f, 50f))
                        .culling(false).castShadows(false).receiveShadows(false)
                        .geometry(0, RenderableManager.PrimitiveType.TRIANGLES, dm.vb, dm.ib, off, count)
                        .material(0, lk.instanceFor(m.materials.getOrNull(p.material)))
                        .build(engine, e)
                    engine.transformManager.create(e)
                    fscene.addEntity(e)
                    partEntities += e
                }
                outPos = Array(m.parts.size) { FloatArray(m.parts[it].positions.size) }
                outNrm = Array(m.parts.size) { FloatArray(m.parts[it].normals.size) }
                jointMats = Array(m.parts.size) { FloatArray(maxOf(1, m.parts[it].jointNodes?.size ?: 1) * 16) }
                model = m
                b.jointNames = m.nodeNames
                b.jointParents = m.parents
                b.restTranslation = m.restT; b.restRotation = m.restR; b.restScale = m.restS
                val (mn, mx) = boundsOf(r.path, m)
                b.boundsMin = mn; b.boundsMax = mx
                b.loaded = true
            } catch (t: Throwable) {
                android.util.Log.e("MoonAction", "model load failed: ${r.path}", t)
                b.failed = true
            }
        }

        fun update(node: Node) {
            if (model == null && !r.binding.failed && pending.isDone) finishLoad(r.binding)
            val m = model ?: return
            val hidden = node.worldHidden || node.worldOpacity <= 0.01
            val rm = engine.renderableManager
            if (hidden == visible) {
                for (e in partEntities) rm.setLayerMask(rm.getInstance(e), 0xFF, if (hidden) 0 else 0xFF)
                visible = !hidden
            }
            if (hidden) return
            val tm = engine.transformManager
            val wm = node.worldMatrix.toFloatArray()
            for (e in partEntities) tm.setTransform(tm.getInstance(e), wm)
            val b = r.binding
            val animated = b.poseRotation.isNotEmpty()
            if (!animated && posedOnce) return
            val world = m.worldMatrices(if (animated) b.poseTranslation else null, if (animated) b.poseRotation else null)
            m.parts.forEachIndexed { i, p ->
                if (p.skinned) {
                    CpuSkin.jointMatrices(p, world, jointMats[i])
                    CpuSkin.skin(p.positions, p.normals, p.joints!!, p.weights!!, jointMats[i], outPos[i], outNrm[i])
                } else CpuSkin.pose(m, p, world, outPos[i], outNrm[i])
                meshesOut[i].upload(outPos[i], outNrm[i])
            }
            posedOnce = true
        }

        override fun destroy() {
            pending.cancel(false)
            for (e in partEntities) {
                fscene.removeEntity(e)
                engine.destroyEntity(e)
                EntityManager.get().destroy(e)
            }
            for (d in meshesOut) d.destroy()
            look?.destroy()
            EntityManager.get().destroy(entity)
        }
    }

    private val loader = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "model-loader").apply { isDaemon = true } }
    private val parsed = object : LinkedHashMap<String, Pair<GltfModel, Pair<Vec3, Vec3>>>(8, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Pair<GltfModel, Pair<Vec3, Vec3>>>?) = size > 4
    }

    /** Parse (and cache) a model file; runs on [loader]. */
    private fun cacheKey(path: String) = File(path).let { f -> if (f.exists()) "$path@${f.lastModified()}:${f.length()}" else path }

    private fun parseCached(path: String): GltfModel? {
        val key = cacheKey(path)
        synchronized(parsed) { parsed[key]?.let { return it.first } }
        val bytes = readModel(path) ?: return null
        val dir = File(path).parent ?: ""
        val m = GltfModel.parse(bytes) { uri ->
            val f = File(dir, uri)
            if (f.exists()) f.readBytes() else readModel(File(dir, uri).path)
        }
        val bounds = m.bounds()
        synchronized(parsed) { parsed[key] = m to bounds }
        return m
    }

    private fun boundsOf(path: String, m: GltfModel): Pair<Vec3, Vec3> = synchronized(parsed) { parsed.values.firstOrNull { it.first === m }?.second } ?: m.bounds()

    /** sRGB → linear via a 1024-entry table (particles convert colours every frame). */
    private val linTable = FloatArray(1025) { lin(it / 1024.0) }
    private fun linF(c: Float): Float = linTable[(c.coerceIn(0f, 1f) * 1024f).toInt()]

    /** CPU skinning state per skinned mesh (a hull looks up its body's skinner here). */
    private val skinners = HashMap<Renderable.Mesh, MeshSkinner>()
    private fun skinnerFor(r: Renderable.Mesh) = skinners.getOrPut(r) { MeshSkinner(r) }
    private val xform = FloatArray(16)

    private val bindings = HashMap<Node, Binding>()
    private var frame = 0L
    private var camRight = Vec3(1.0, 0.0, 0.0)
    private var camUp = Vec3.UP
    private var camForward = Vec3(0.0, 0.0, -1.0)
    private var current: Scene? = null

    private fun instanceFor(m: Material, fade: Boolean): MaterialInstance {
        val name = when (m.kind) {
            MatKind.TOON -> if (fade) "toon_fade" else "toon"
            MatKind.OUTLINE -> "outline"
            MatKind.ADD -> "fx_add"
            MatKind.ALPHA -> "fx_alpha"
            MatKind.UNLIT -> "unlit"
            MatKind.BEAM, MatKind.RIM -> "beam"
        }
        val mi = mats.get(name).createInstance()
        when (m.kind) {
            MatKind.TOON, MatKind.ADD, MatKind.ALPHA, MatKind.UNLIT -> mi.setParameter("tex", textures.get(m.tex), textures.samplerFor(m.tex))
            else -> {}
        }
        if (m.kind == MatKind.BEAM || m.kind == MatKind.RIM) {
            mi.setParameter("power", if (m.kind == MatKind.RIM) 2.2f else 1.4f)
            mi.setParameter("invert", if (m.kind == MatKind.RIM) 1f else 0f)
        }
        if (m.kind == MatKind.TOON) mi.setParameter("uvScale", m.uvScale.toFloat())
        return mi
    }

    private fun apply(mi: MaterialInstance, m: Material, opacity: Double) {
        val c = m.color
        when (m.kind) {
            MatKind.TOON -> {
                mi.setParameter("baseColor", c.linR(), c.linG(), c.linB())
                mi.setParameter("emission", m.emission.linR(), m.emission.linG(), m.emission.linB())
                mi.setParameter("rim", if (m.rim) 1f else 0f)
                mi.setParameter("opacity", opacity.toFloat().coerceIn(0f, 1f))
            }
            MatKind.OUTLINE -> mi.setParameter("color", c.linR(), c.linG(), c.linB())
            MatKind.ADD, MatKind.ALPHA -> {
                mi.setParameter("color", c.linR(), c.linG(), c.linB(), c.a.toFloat())
                mi.setParameter("opacity", opacity.toFloat())
            }
            MatKind.UNLIT -> mi.setParameter("color", c.linR(), c.linG(), c.linB())
            MatKind.BEAM, MatKind.RIM -> {
                mi.setParameter("color", c.linR() * 2f, c.linG() * 2f, c.linB() * 2f)
                mi.setParameter("opacity", (opacity * c.a).toFloat())
            }
        }
    }

    /** Sync the scene (call once per frame before rendering). */
    fun sync(scene: Scene) {
        if (current !== scene) {
            clear()
            current = scene
        }
        frame++
        meshes.frame = frame
        val cw = scene.camera.worldMatrix
        camRight = cw.transformDir(Vec3(1.0, 0.0, 0.0)).normalized()
        camUp = cw.transformDir(Vec3(0.0, 1.0, 0.0)).normalized()
        camForward = cw.transformDir(Vec3(0.0, 0.0, -1.0)).normalized()
        scene.root.visit { n ->
            val r = n.renderable ?: return@visit
            var b = bindings[n]
            if (b != null && !matches(b, r)) { b.destroy(); bindings.remove(n); b = null }
            if (b == null) {
                b = when (r) {
                    is Renderable.Mesh -> MeshBinding(n, r)
                    is Renderable.Particles -> ParticleBinding(n, r.system)
                    is Renderable.Model -> ModelBindingImpl(n, r)
                }
                bindings[n] = b
            } else when (b) {
                is MeshBinding -> b.update(n)
                is ParticleBinding -> b.update(n)
                is ModelBindingImpl -> b.update(n)
            }
            b.seen = frame
        }
        val it = bindings.values.iterator()
        while (it.hasNext()) { val b = it.next(); if (b.seen != frame) { b.destroy(); it.remove() } }
        if (frame % 300 == 0L) meshes.collect()
    }

    private fun matches(b: Binding, r: Renderable) = when (b) {
        is MeshBinding -> b.r === r
        is ParticleBinding -> r is Renderable.Particles && r.system === b.ps
        is ModelBindingImpl -> b.r === r
        else -> false
    }

    fun clear() {
        for (b in bindings.values) b.destroy()
        bindings.clear()
    }

    @Suppress("unused")
    private fun len(x: Float, y: Float) = sqrt(x * x + y * y) + abs(0f)

    @Suppress("unused")
    private fun keep(b: ByteBuffer) = b
}
