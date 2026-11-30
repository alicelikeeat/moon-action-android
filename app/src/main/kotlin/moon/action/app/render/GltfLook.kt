package moon.action.app.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import com.google.android.filament.gltfio.FilamentAsset
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Imported models are drawn with the game's own cel-shading material instead of gltfio's ubershaders (lighter, works on
 * every GPU, and matches the toon look). Reads each glTF material's base colour factor / texture directly.
 */
class GltfLook(private val engine: Engine, private val mats: Materials, private val white: Texture) {
    class Info(val color: FloatArray, val image: ByteArray?)

    private val textures = ArrayList<Texture>()
    val instances = ArrayList<MaterialInstance>()
    private val sampler = TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.REPEAT)

    /** Parse materials from GLB bytes (or .gltf JSON with external files next to [path]). */
    fun parse(bytes: ByteArray, path: String): List<Pair<String, Info>> {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val json: JSONObject
        var bin: ByteArray? = null
        if (bytes.size > 20 && bb.getInt(0) == 0x46546C67) {
            val jl = bb.getInt(12)
            json = JSONObject(String(bytes, 20, jl, Charsets.UTF_8))
            val off = 20 + jl
            if (bytes.size > off + 8) {
                val bl = bb.getInt(off)
                bin = bytes.copyOfRange(off + 8, minOf(bytes.size, off + 8 + bl))
            }
        } else json = JSONObject(String(bytes, Charsets.UTF_8))
        val dir = File(path).parentFile
        fun bufferBytes(i: Int): ByteArray? {
            val b = json.optJSONArray("buffers")?.optJSONObject(i) ?: return null
            val uri = b.optString("uri", "")
            if (uri.isEmpty()) return bin
            if (uri.startsWith("data:")) return android.util.Base64.decode(uri.substringAfter(","), android.util.Base64.DEFAULT)
            return File(dir, uri).takeIf { it.exists() }?.readBytes()
        }
        fun imageBytes(imgIndex: Int): ByteArray? {
            val img = json.optJSONArray("images")?.optJSONObject(imgIndex) ?: return null
            val uri = img.optString("uri", "")
            if (uri.isNotEmpty()) {
                if (uri.startsWith("data:")) return android.util.Base64.decode(uri.substringAfter(","), android.util.Base64.DEFAULT)
                return File(dir, java.net.URLDecoder.decode(uri, "UTF-8")).takeIf { it.exists() }?.readBytes()
            }
            val v = json.optJSONArray("bufferViews")?.optJSONObject(img.optInt("bufferView", -1)) ?: return null
            val data = bufferBytes(v.optInt("buffer", 0)) ?: return null
            val o = v.optInt("byteOffset", 0)
            return data.copyOfRange(o, minOf(data.size, o + v.optInt("byteLength", 0)))
        }
        val out = ArrayList<Pair<String, Info>>()
        val list = json.optJSONArray("materials") ?: return out
        for (i in 0 until list.length()) {
            val m = list.optJSONObject(i) ?: continue
            val pbr = m.optJSONObject("pbrMetallicRoughness")
            val f = pbr?.optJSONArray("baseColorFactor")
            val color = FloatArray(4) { k -> f?.optDouble(k, 1.0)?.toFloat() ?: 1f }
            val texIndex = pbr?.optJSONObject("baseColorTexture")?.optInt("index", -1) ?: -1
            val src = if (texIndex >= 0) json.optJSONArray("textures")?.optJSONObject(texIndex)?.optInt("source", -1) ?: -1 else -1
            out += m.optString("name", "") to Info(color, if (src >= 0) imageBytes(src) else null)
        }
        return out
    }

    private fun upload(image: ByteArray): Texture? {
        val bmp = BitmapFactory.decodeByteArray(image, 0, image.size, BitmapFactory.Options().apply { inPremultiplied = false }) ?: return null
        var b = bmp
        // Cap at 2048 to keep memory sane on phones.
        val maxSide = maxOf(b.width, b.height)
        if (maxSide > 2048) b = Bitmap.createScaledBitmap(b, b.width * 2048 / maxSide, b.height * 2048 / maxSide, true)
        if (b.config != Bitmap.Config.ARGB_8888) b = b.copy(Bitmap.Config.ARGB_8888, false)
        val buf = ByteBuffer.allocateDirect(b.byteCount).order(ByteOrder.nativeOrder())
        b.copyPixelsToBuffer(buf)
        buf.flip()
        val levels = (31 - Integer.numberOfLeadingZeros(maxOf(b.width, b.height))) + 1
        val tex = Texture.Builder().width(b.width).height(b.height).levels(levels).sampler(Texture.Sampler.SAMPLER_2D)
            .format(Texture.InternalFormat.SRGB8_A8).build(engine)
        tex.setImage(engine, 0, Texture.PixelBufferDescriptor(buf, Texture.Format.RGBA, Texture.Type.UBYTE))
        tex.generateMipmaps(engine)
        textures += tex
        return tex
    }

    /** Replace every primitive's material with a toon instance carrying the glTF base colour / texture. */
    fun apply(asset: FilamentAsset, infos: List<Pair<String, Info>>) {
        val byName = HashMap<String, Info>()
        for ((n, i) in infos) if (n.isNotEmpty()) byName.putIfAbsent(n, i)
        val cache = HashMap<Info, MaterialInstance>()
        val rm = engine.renderableManager
        var fallback = 0
        for (e in asset.renderableEntities) {
            val ri = rm.getInstance(e)
            if (ri == 0) continue
            for (p in 0 until rm.getPrimitiveCount(ri)) {
                val old = rm.getMaterialInstanceAt(ri, p)
                val name = try { old.name ?: "" } catch (_: Throwable) { "" }
                val info = byName[name] ?: infos.getOrNull(fallback++ % maxOf(1, infos.size))?.second ?: Info(floatArrayOf(0.8f, 0.8f, 0.8f, 1f), null)
                val mi = cache.getOrPut(info) {
                    val m = mats.get("toon").createInstance()
                    m.setParameter("baseColor", info.color[0], info.color[1], info.color[2])
                    m.setParameter("emission", 0f, 0f, 0f)
                    m.setParameter("rim", 1f)
                    m.setParameter("opacity", 1f)
                    m.setParameter("uvScale", 1f)
                    val tex = info.image?.let { upload(it) } ?: white
                    m.setParameter("tex", tex, sampler)
                    instances += m
                    m
                }
                rm.setMaterialInstanceAt(ri, p, mi)
            }
        }
    }

    fun destroy() {
        for (m in instances) engine.destroyMaterialInstance(m)
        for (t in textures) engine.destroyTexture(t)
        instances.clear(); textures.clear()
    }
}
