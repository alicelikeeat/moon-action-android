package moon.action.app.render

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.android.filament.Engine
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Texture
import com.google.android.filament.TextureSampler
import moon.action.game.mesh.GltfModel
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Imported models are drawn with the game's own cel-shading material (lighter than PBR ubershaders, works on every GPU,
 * and matches the toon look), carrying each glTF material's base colour factor / texture.
 */
class GltfLook(private val engine: Engine, private val mats: Materials, private val white: Texture) {
    private val textures = ArrayList<Texture>()
    private val instances = ArrayList<MaterialInstance>()
    private val cache = HashMap<GltfModel.MaterialInfo?, MaterialInstance>()
    private val sampler = TextureSampler(TextureSampler.MinFilter.LINEAR_MIPMAP_LINEAR, TextureSampler.MagFilter.LINEAR, TextureSampler.WrapMode.REPEAT)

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

    /** Toon instance for a glTF material (null = neutral grey). Shared between primitives using the same material. */
    fun instanceFor(info: GltfModel.MaterialInfo?): MaterialInstance = cache.getOrPut(info) {
        val c = info?.color ?: floatArrayOf(0.8f, 0.8f, 0.8f, 1f)
        val m = mats.get("toon").createInstance()
        m.setParameter("baseColor", c[0], c[1], c[2])
        m.setParameter("emission", 0f, 0f, 0f)
        m.setParameter("rim", 1f)
        m.setParameter("opacity", 1f)
        m.setParameter("uvScale", 1f)
        val tex = info?.image?.let { runCatching { upload(it) }.getOrNull() } ?: white
        m.setParameter("tex", tex, sampler)
        instances += m
        m
    }

    fun destroy() {
        for (m in instances) engine.destroyMaterialInstance(m)
        for (t in textures) engine.destroyTexture(t)
        instances.clear(); textures.clear(); cache.clear()
    }
}
