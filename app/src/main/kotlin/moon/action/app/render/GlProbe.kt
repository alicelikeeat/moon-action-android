package moon.action.app.render

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES30

/**
 * One-off GLES capability check (throwaway 1×1 pbuffer context). Filament's post-processing renders into half / float
 * colour targets; on GPUs without them (e.g. SwiftShader in emulators) the frame comes out blank, so we turn it off.
 */
object GlProbe {
    class Caps(val renderer: String, val floatTargets: Boolean)

    val caps: Caps by lazy { probe() }

    private fun probe(): Caps = try {
        val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val ver = IntArray(2)
        EGL14.eglInitialize(dpy, ver, 0, ver, 1)
        val cfgs = arrayOfNulls<EGLConfig>(1)
        val num = IntArray(1)
        val attrs = intArrayOf(EGL14.EGL_RENDERABLE_TYPE, 0x40 /* EGL_OPENGL_ES3_BIT */, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_NONE)
        EGL14.eglChooseConfig(dpy, attrs, 0, cfgs, 0, 1, num, 0)
        val cfg = cfgs[0] ?: error("no config")
        val ctx = EGL14.eglCreateContext(dpy, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        val surf = EGL14.eglCreatePbufferSurface(dpy, cfg, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        EGL14.eglMakeCurrent(dpy, surf, surf, ctx)
        val renderer = GLES30.glGetString(GLES30.GL_RENDERER) ?: ""
        val ext = GLES30.glGetString(GLES30.GL_EXTENSIONS) ?: ""
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(dpy, surf)
        EGL14.eglDestroyContext(dpy, ctx)
        val float = ("GL_EXT_color_buffer_float" in ext || "GL_EXT_color_buffer_half_float" in ext) && !renderer.contains("SwiftShader", true)
        android.util.Log.i("MoonAction", "GL renderer=$renderer floatTargets=$float")
        Caps(renderer, float)
    } catch (t: Throwable) {
        android.util.Log.w("MoonAction", "GL probe failed", t)
        Caps("?", true)
    }
}
