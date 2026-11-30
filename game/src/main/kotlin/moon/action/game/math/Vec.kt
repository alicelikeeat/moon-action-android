package moon.action.game.math

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** 3-vector (doubles; converted to floats only at the GPU boundary). */
data class Vec3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Double) = Vec3(x * k, y * k, z * k)
    operator fun times(o: Vec3) = Vec3(x * o.x, y * o.y, z * o.z)
    operator fun div(k: Double) = Vec3(x / k, y / k, z / k)
    operator fun div(o: Vec3) = Vec3(x / o.x, y / o.y, z / o.z)
    operator fun unaryMinus() = Vec3(-x, -y, -z)
    operator fun get(i: Int) = when (i) { 0 -> x; 1 -> y; else -> z }

    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Double get() = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val l = length
        return if (l < 1e-12) Vec3(0.0, 0.0, 0.0) else this / l
    }
    fun with(i: Int, v: Double) = when (i) { 0 -> copy(x = v); 1 -> copy(y = v); else -> copy(z = v) }
    fun map(f: (Double) -> Double) = Vec3(f(x), f(y), f(z))

    companion object {
        val ZERO = Vec3(0.0, 0.0, 0.0)
        val ONE = Vec3(1.0, 1.0, 1.0)
        val UP = Vec3(0.0, 1.0, 0.0)
        fun of(x: Number, y: Number, z: Number) = Vec3(x.toDouble(), y.toDouble(), z.toDouble())
        fun repeating(v: Double) = Vec3(v, v, v)
        fun mix(a: Vec3, b: Vec3, t: Double) = a + (b - a) * t
        fun min(a: Vec3, b: Vec3) = Vec3(kotlin.math.min(a.x, b.x), kotlin.math.min(a.y, b.y), kotlin.math.min(a.z, b.z))
        fun max(a: Vec3, b: Vec3) = Vec3(kotlin.math.max(a.x, b.x), kotlin.math.max(a.y, b.y), kotlin.math.max(a.z, b.z))
    }
}

operator fun Double.times(v: Vec3) = v * this

fun clamp(x: Double, lo: Double, hi: Double) = max(lo, min(hi, x))
fun smoothstep(e0: Double, e1: Double, x: Double): Double {
    val t = clamp((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)
}

/** Unit quaternion (x, y, z, w). */
data class Quat(val x: Double, val y: Double, val z: Double, val w: Double) {
    operator fun times(q: Quat) = Quat(
        w * q.x + x * q.w + y * q.z - z * q.y,
        w * q.y - x * q.z + y * q.w + z * q.x,
        w * q.z + x * q.y - y * q.x + z * q.w,
        w * q.w - x * q.x - y * q.y - z * q.z,
    )

    fun act(v: Vec3): Vec3 {
        val u = Vec3(x, y, z)
        val t = u.cross(v) * 2.0
        return v + t * w + u.cross(t)
    }

    val conjugate: Quat get() = Quat(-x, -y, -z, w)
    fun normalized(): Quat {
        val l = sqrt(x * x + y * y + z * z + w * w)
        return if (l < 1e-12) IDENTITY else Quat(x / l, y / l, z / l, w / l)
    }

    companion object {
        val IDENTITY = Quat(0.0, 0.0, 0.0, 1.0)
        fun axisAngle(axis: Vec3, angle: Double): Quat {
            val a = axis.normalized()
            val s = sin(angle / 2)
            return Quat(a.x * s, a.y * s, a.z * s, cos(angle / 2))
        }

        /** SceneKit euler convention: M = Rx(pitch) · Ry(yaw) · Rz(roll). */
        fun euler(e: Vec3): Quat =
            axisAngle(Vec3(1.0, 0.0, 0.0), e.x) * axisAngle(Vec3(0.0, 1.0, 0.0), e.y) * axisAngle(Vec3(0.0, 0.0, 1.0), e.z)

        /** Shortest rotation taking unit vector a onto unit vector b. */
        fun between(a: Vec3, b: Vec3): Quat {
            val u = a.normalized()
            val v = b.normalized()
            val d = u.dot(v)
            if (d > 0.999999) return IDENTITY
            if (d < -0.999999) {
                var axis = Vec3(1.0, 0.0, 0.0).cross(u)
                if (axis.length < 1e-6) axis = Vec3(0.0, 1.0, 0.0).cross(u)
                return axisAngle(axis, Math.PI)
            }
            val c = u.cross(v)
            return Quat(c.x, c.y, c.z, 1 + d).normalized()
        }

        fun slerp(a: Quat, b0: Quat, t: Double): Quat {
            var b = b0
            var d = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w
            if (d < 0) { b = Quat(-b.x, -b.y, -b.z, -b.w); d = -d }
            if (d > 0.9995) return Quat(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t, a.w + (b.w - a.w) * t).normalized()
            val th = acos(d.coerceIn(-1.0, 1.0))
            val s = sin(th)
            val wa = sin((1 - t) * th) / s
            val wb = sin(t * th) / s
            return Quat(a.x * wa + b.x * wb, a.y * wa + b.y * wb, a.z * wa + b.z * wb, a.w * wa + b.w * wb)
        }
    }
}

/** 4×4 matrix, column-major (m[col*4 + row]) like OpenGL / Filament. */
class Mat4(val m: DoubleArray = DoubleArray(16).also { it[0] = 1.0; it[5] = 1.0; it[10] = 1.0; it[15] = 1.0 }) {
    operator fun get(row: Int, col: Int) = m[col * 4 + row]

    operator fun times(o: Mat4): Mat4 {
        val r = DoubleArray(16)
        for (c in 0..3) for (rw in 0..3) {
            var s = 0.0
            for (k in 0..3) s += this[rw, k] * o[k, c]
            r[c * 4 + rw] = s
        }
        return Mat4(r)
    }

    fun transformPoint(p: Vec3) = Vec3(
        this[0, 0] * p.x + this[0, 1] * p.y + this[0, 2] * p.z + this[0, 3],
        this[1, 0] * p.x + this[1, 1] * p.y + this[1, 2] * p.z + this[1, 3],
        this[2, 0] * p.x + this[2, 1] * p.y + this[2, 2] * p.z + this[2, 3],
    )

    fun transformDir(p: Vec3) = Vec3(
        this[0, 0] * p.x + this[0, 1] * p.y + this[0, 2] * p.z,
        this[1, 0] * p.x + this[1, 1] * p.y + this[1, 2] * p.z,
        this[2, 0] * p.x + this[2, 1] * p.y + this[2, 2] * p.z,
    )

    val translation: Vec3 get() = Vec3(m[12], m[13], m[14])

    /** General 4×4 inverse. */
    fun inverse(): Mat4 {
        val a = m
        val inv = DoubleArray(16)
        inv[0] = a[5] * a[10] * a[15] - a[5] * a[11] * a[14] - a[9] * a[6] * a[15] + a[9] * a[7] * a[14] + a[13] * a[6] * a[11] - a[13] * a[7] * a[10]
        inv[4] = -a[4] * a[10] * a[15] + a[4] * a[11] * a[14] + a[8] * a[6] * a[15] - a[8] * a[7] * a[14] - a[12] * a[6] * a[11] + a[12] * a[7] * a[10]
        inv[8] = a[4] * a[9] * a[15] - a[4] * a[11] * a[13] - a[8] * a[5] * a[15] + a[8] * a[7] * a[13] + a[12] * a[5] * a[11] - a[12] * a[7] * a[9]
        inv[12] = -a[4] * a[9] * a[14] + a[4] * a[10] * a[13] + a[8] * a[5] * a[14] - a[8] * a[6] * a[13] - a[12] * a[5] * a[10] + a[12] * a[6] * a[9]
        inv[1] = -a[1] * a[10] * a[15] + a[1] * a[11] * a[14] + a[9] * a[2] * a[15] - a[9] * a[3] * a[14] - a[13] * a[2] * a[11] + a[13] * a[3] * a[10]
        inv[5] = a[0] * a[10] * a[15] - a[0] * a[11] * a[14] - a[8] * a[2] * a[15] + a[8] * a[3] * a[14] + a[12] * a[2] * a[11] - a[12] * a[3] * a[10]
        inv[9] = -a[0] * a[9] * a[15] + a[0] * a[11] * a[13] + a[8] * a[1] * a[15] - a[8] * a[3] * a[13] - a[12] * a[1] * a[11] + a[12] * a[3] * a[9]
        inv[13] = a[0] * a[9] * a[14] - a[0] * a[10] * a[13] - a[8] * a[1] * a[14] + a[8] * a[2] * a[13] + a[12] * a[1] * a[10] - a[12] * a[2] * a[9]
        inv[2] = a[1] * a[6] * a[15] - a[1] * a[7] * a[14] - a[5] * a[2] * a[15] + a[5] * a[3] * a[14] + a[13] * a[2] * a[7] - a[13] * a[3] * a[6]
        inv[6] = -a[0] * a[6] * a[15] + a[0] * a[7] * a[14] + a[4] * a[2] * a[15] - a[4] * a[3] * a[14] - a[12] * a[2] * a[7] + a[12] * a[3] * a[6]
        inv[10] = a[0] * a[5] * a[15] - a[0] * a[7] * a[13] - a[4] * a[1] * a[15] + a[4] * a[3] * a[13] + a[12] * a[1] * a[7] - a[12] * a[3] * a[5]
        inv[14] = -a[0] * a[5] * a[14] + a[0] * a[6] * a[13] + a[4] * a[1] * a[14] - a[4] * a[2] * a[13] - a[12] * a[1] * a[6] + a[12] * a[2] * a[5]
        inv[3] = -a[1] * a[6] * a[11] + a[1] * a[7] * a[10] + a[5] * a[2] * a[11] - a[5] * a[3] * a[10] - a[9] * a[2] * a[7] + a[9] * a[3] * a[6]
        inv[7] = a[0] * a[6] * a[11] - a[0] * a[7] * a[10] - a[4] * a[2] * a[11] + a[4] * a[3] * a[10] + a[8] * a[2] * a[7] - a[8] * a[3] * a[6]
        inv[11] = -a[0] * a[5] * a[11] + a[0] * a[7] * a[9] + a[4] * a[1] * a[11] - a[4] * a[3] * a[9] - a[8] * a[1] * a[7] + a[8] * a[3] * a[5]
        inv[15] = a[0] * a[5] * a[10] - a[0] * a[6] * a[9] - a[4] * a[1] * a[10] + a[4] * a[2] * a[9] + a[8] * a[1] * a[6] - a[8] * a[2] * a[5]
        var det = a[0] * inv[0] + a[1] * inv[4] + a[2] * inv[8] + a[3] * inv[12]
        if (abs(det) < 1e-18) return Mat4()
        det = 1.0 / det
        for (i in 0..15) inv[i] *= det
        return Mat4(inv)
    }

    fun toFloatArray(): FloatArray = FloatArray(16) { m[it].toFloat() }
    fun toFloatArray(out: FloatArray): FloatArray { for (i in 0 until 16) out[i] = m[i].toFloat(); return out }

    companion object {
        val IDENTITY get() = Mat4()

        fun trs(t: Vec3, r: Quat, s: Vec3): Mat4 {
            val (x, y, z, w) = r
            val xx = x * x; val yy = y * y; val zz = z * z
            val xy = x * y; val xz = x * z; val yz = y * z
            val wx = w * x; val wy = w * y; val wz = w * z
            val a = DoubleArray(16)
            a[0] = (1 - 2 * (yy + zz)) * s.x; a[1] = (2 * (xy + wz)) * s.x; a[2] = (2 * (xz - wy)) * s.x
            a[4] = (2 * (xy - wz)) * s.y; a[5] = (1 - 2 * (xx + zz)) * s.y; a[6] = (2 * (yz + wx)) * s.y
            a[8] = (2 * (xz + wy)) * s.z; a[9] = (2 * (yz - wx)) * s.z; a[10] = (1 - 2 * (xx + yy)) * s.z
            a[12] = t.x; a[13] = t.y; a[14] = t.z; a[15] = 1.0
            return Mat4(a)
        }

        /** Camera-style look-at (camera looks down its local −Z). Returns the camera's world transform. */
        fun lookAtWorld(eye: Vec3, target: Vec3, up: Vec3 = Vec3.UP): Mat4 {
            val f = (target - eye).normalized()
            var r = f.cross(up).normalized()
            if (r.length < 1e-6) r = Vec3(1.0, 0.0, 0.0)
            val u = r.cross(f)
            val a = DoubleArray(16)
            a[0] = r.x; a[1] = r.y; a[2] = r.z
            a[4] = u.x; a[5] = u.y; a[6] = u.z
            a[8] = -f.x; a[9] = -f.y; a[10] = -f.z
            a[12] = eye.x; a[13] = eye.y; a[14] = eye.z; a[15] = 1.0
            return Mat4(a)
        }
    }
}

/** Decompose a rotation matrix (upper 3×3, unit scale) to a quaternion. */
fun Mat4.rotationQuat(): Quat {
    val sx = Vec3(this[0, 0], this[1, 0], this[2, 0]).length
    val sy = Vec3(this[0, 1], this[1, 1], this[2, 1]).length
    val sz = Vec3(this[0, 2], this[1, 2], this[2, 2]).length
    val m00 = this[0, 0] / sx; val m01 = this[0, 1] / sy; val m02 = this[0, 2] / sz
    val m10 = this[1, 0] / sx; val m11 = this[1, 1] / sy; val m12 = this[1, 2] / sz
    val m20 = this[2, 0] / sx; val m21 = this[2, 1] / sy; val m22 = this[2, 2] / sz
    val tr = m00 + m11 + m22
    return if (tr > 0) {
        val s = sqrt(tr + 1.0) * 2
        Quat((m21 - m12) / s, (m02 - m20) / s, (m10 - m01) / s, 0.25 * s)
    } else if (m00 > m11 && m00 > m22) {
        val s = sqrt(1.0 + m00 - m11 - m22) * 2
        Quat(0.25 * s, (m01 + m10) / s, (m02 + m20) / s, (m21 - m12) / s)
    } else if (m11 > m22) {
        val s = sqrt(1.0 + m11 - m00 - m22) * 2
        Quat((m01 + m10) / s, 0.25 * s, (m12 + m21) / s, (m02 - m20) / s)
    } else {
        val s = sqrt(1.0 + m22 - m00 - m11) * 2
        Quat((m02 + m20) / s, (m12 + m21) / s, 0.25 * s, (m10 - m01) / s)
    }.normalized()
}

/** sRGB color with alpha (0…1 components). */
data class Color4(val r: Double, val g: Double, val b: Double, val a: Double = 1.0) {
    fun darker(k: Double) = Color4(r * (1 - k), g * (1 - k), b * (1 - k), a)
    fun lighter(k: Double) = Color4(r + (1 - r) * k, g + (1 - g) * k, b + (1 - b) * k, a)
    fun alpha(x: Double) = copy(a = x)
    fun mix(o: Color4, t: Double) = Color4(r + (o.r - r) * t, g + (o.g - g) * t, b + (o.b - b) * t, a + (o.a - a) * t)
    val argb: Int get() = ((a * 255).toInt().coerceIn(0, 255) shl 24) or ((r * 255).toInt().coerceIn(0, 255) shl 16) or
        ((g * 255).toInt().coerceIn(0, 255) shl 8) or (b * 255).toInt().coerceIn(0, 255)

    companion object {
        fun hex(h: Int, a: Double = 1.0) = Color4(((h shr 16) and 0xFF) / 255.0, ((h shr 8) and 0xFF) / 255.0, (h and 0xFF) / 255.0, a)
        val WHITE = Color4(1.0, 1.0, 1.0)
        val BLACK = Color4(0.0, 0.0, 0.0)
        fun white(w: Double, a: Double = 1.0) = Color4(w, w, w, a)
    }
}
