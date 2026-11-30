package moon.action.app.render

/** Native helpers (ufbx-based FBX → GLB conversion). */
object Native {
    private val loaded = try { System.loadLibrary("moonaction"); true } catch (_: Throwable) { false }

    @JvmStatic private external fun fbxToGlb(path: String): ByteArray?

    /** GLB bytes for an FBX file, or null if it cannot be read. */
    fun convertFbx(path: String): ByteArray? = if (loaded) try { fbxToGlb(path) } catch (_: Throwable) { null } else null
}
