package moon.action.game

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Small shared worker pool for data-parallel per-frame work (CPU skinning of big meshes). */
object Workers {
    /** Helper threads (the calling thread also takes a share). */
    val helpers: Int = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(0, 3)
    private val pool = if (helpers > 0) Executors.newFixedThreadPool(helpers) { r ->
        Thread(r, "frame-worker").apply { isDaemon = true; priority = Thread.NORM_PRIORITY + 1 }
    } else null

    /**
     * Run f(from, to) over 0 until n split into chunks; returns when all are done. Falls back to a single call for small
     * ranges or single-core devices.
     */
    fun forRange(n: Int, minChunk: Int = 4096, f: (Int, Int) -> Unit) {
        val p = pool
        val parts = if (p == null) 1 else minOf(helpers + 1, maxOf(1, n / minChunk))
        if (parts <= 1) { f(0, n); return }
        val latch = CountDownLatch(parts - 1)
        val step = (n + parts - 1) / parts
        var err: Throwable? = null
        for (k in 1 until parts) {
            val from = k * step; val to = minOf(n, from + step)
            p!!.execute {
                try { if (from < to) f(from, to) } catch (t: Throwable) { err = t } finally { latch.countDown() }
            }
        }
        f(0, minOf(n, step))
        if (!latch.await(2, TimeUnit.SECONDS)) error("worker timeout")
        err?.let { throw it }
    }
}
