package moon.action.game.battle

import moon.action.game.anim.Joint
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.scene.ModelBinding

/**
 * Maps an imported humanoid skeleton onto the game's joints and retargets the procedurally animated poses onto it every
 * frame (Mixamo, AccuRIG, VRM/Unity-style and Blender ".L/.R" naming, T-pose or A-pose). Works on the node list a
 * [ModelBinding] reports ("container space" = the model's root).
 */
class Retargeter(private val b: ModelBinding) {
    private class Link(val joint: Joint, val bone: Int, val bind: Quat, val correction: Quat)

    private val links = ArrayList<Link>()
    var handR: Int? = null; private set
    var handL: Int? = null; private set
    var head: Int? = null; private set
    val isValid: Boolean get() = links.size >= 6
    val mappedCount: Int get() = links.size

    companion object {
        val names: Map<String, List<String>> = mapOf(
            "spine" to listOf("spine1", "spine01", "spine2", "chest", "spine", "upperchest", "ccbasespine01"),
            "neck" to listOf("neck", "neck1", "ccbaseneck"),
            "head" to listOf("head", "ccbasehead"),
            "shoulderL" to listOf("leftarm", "leftupperarm", "upperarml", "upperarmleft", "luparm", "lupperarm", "ccbaselupperarm", "arml"),
            "elbowL" to listOf("leftforearm", "leftlowerarm", "forearml", "lowerarml", "lforearm", "ccbaselforearm"),
            "handL" to listOf("lefthand", "handl", "lhand", "ccbaselhand"),
            "shoulderR" to listOf("rightarm", "rightupperarm", "upperarmr", "upperarmright", "ruparm", "rupperarm", "ccbaserupperarm", "armr"),
            "elbowR" to listOf("rightforearm", "rightlowerarm", "forearmr", "lowerarmr", "rforearm", "ccbaserforearm"),
            "handR" to listOf("righthand", "handr", "rhand", "ccbaserhand"),
            "hipL" to listOf("leftupleg", "leftupperleg", "thighl", "upperlegl", "lthigh", "leftthigh", "ccbaselthigh"),
            "kneeL" to listOf("leftleg", "leftlowerleg", "calfl", "lowerlegl", "shinl", "lcalf", "leftshin", "ccbaselcalf"),
            "footL" to listOf("leftfoot", "footl", "lfoot", "ccbaselfoot"),
            "hipR" to listOf("rightupleg", "rightupperleg", "thighr", "upperlegr", "rthigh", "rightthigh", "ccbaserthigh"),
            "kneeR" to listOf("rightleg", "rightlowerleg", "calfr", "lowerlegr", "shinr", "rcalf", "rightshin", "ccbasercalf"),
            "footR" to listOf("rightfoot", "footr", "rfoot", "ccbaserfoot"),
        )

        fun normalize(s: String): String {
            var n = s
            n.lastIndexOf(':').let { if (it >= 0) n = n.substring(it + 1) }
            n.lastIndexOf('|').let { if (it >= 0) n = n.substring(it + 1) }
            n = n.lowercase().replace("mixamorig", "")
            return n.filter { it.isLetterOrDigit() }
        }
    }

    /** Container-space orientation of node i with the current pose. */
    fun orientation(i: Int): Quat {
        var q = Quat.IDENTITY
        var k = i
        while (k >= 0) {
            q = (b.poseRotation.getOrNull(k) ?: b.restRotation[k]) * q
            k = b.jointParents[k]
        }
        return q
    }

    /** Container-space position of node i with the current pose. */
    fun position(i: Int): Vec3 {
        val chain = ArrayList<Int>()
        var k = i
        while (k >= 0) { chain += k; k = b.jointParents[k] }
        var p = Vec3.ZERO
        var q = Quat.IDENTITY
        var s = Vec3.ONE
        for (j in chain.asReversed()) {
            val t = b.poseTranslation.getOrNull(j) ?: b.restTranslation[j]
            p = p + q.act(t * s)
            q = q * (b.poseRotation.getOrNull(j) ?: b.restRotation[j])
            s = s * b.restScale[j]
        }
        return p
    }

    private fun restOrientation(i: Int): Quat {
        var q = Quat.IDENTITY
        var k = i
        while (k >= 0) { q = b.restRotation[k] * q; k = b.jointParents[k] }
        return q
    }

    private fun restPosition(i: Int): Vec3 {
        val chain = ArrayList<Int>()
        var k = i
        while (k >= 0) { chain += k; k = b.jointParents[k] }
        var p = Vec3.ZERO
        var q = Quat.IDENTITY
        var s = Vec3.ONE
        for (j in chain.asReversed()) {
            p = p + q.act(b.restTranslation[j] * s)
            q = q * b.restRotation[j]
            s = s * b.restScale[j]
        }
        return p
    }

    init {
        val byName = HashMap<String, Int>()
        b.jointNames.forEachIndexed { i, n -> byName.putIfAbsent(normalize(n), i) }
        fun find(key: String): Int? = names[key]?.firstNotNullOfOrNull { byName[it] }
        val restDown = Vec3(0.0, -1.0, 0.0)
        val restUp = Vec3(0.0, 1.0, 0.0)
        val pairs = listOf(
            Triple(Joint.spine, "spine", "neck" to restUp), Triple(Joint.head, "head", null),
            Triple(Joint.shoulderL, "shoulderL", "elbowL" to restDown), Triple(Joint.elbowL, "elbowL", "handL" to restDown),
            Triple(Joint.shoulderR, "shoulderR", "elbowR" to restDown), Triple(Joint.elbowR, "elbowR", "handR" to restDown),
            Triple(Joint.hipL, "hipL", "kneeL" to restDown), Triple(Joint.kneeL, "kneeL", "footL" to restDown),
            Triple(Joint.hipR, "hipR", "kneeR" to restDown), Triple(Joint.kneeR, "kneeR", "footR" to restDown),
        )
        for ((joint, key, child) in pairs) {
            val bone = find(key) ?: continue
            val bind = restOrientation(bone)
            var corr = Quat.IDENTITY
            if (child != null) {
                val c = find(child.first) ?: if (key == "spine") find("head") else null
                if (c != null) {
                    val d = restPosition(c) - restPosition(bone)
                    if (d.length > 1e-4) corr = Quat.between(d.normalized(), child.second)
                }
            }
            links += Link(joint, bone, bind, corr)
        }
        handR = find("handR")
        handL = find("handL")
        head = find("head")
        b.poseRotation = arrayOfNulls(b.jointNames.size)
        b.poseTranslation = arrayOfNulls(b.jointNames.size)
    }

    /**
     * Copies the rig's current pose onto the imported bones. [jointRelative] gives each game joint's orientation
     * relative to the rig's hips (reference) node.
     */
    fun sync(jointRelative: (Joint) -> Quat) {
        for (l in links) {
            val parent = b.jointParents[l.bone]
            if (parent < 0) continue
            val desired = jointRelative(l.joint) * l.correction * l.bind
            val parentOri = orientation(parent)
            b.poseRotation[l.bone] = parentOri.conjugate * desired
        }
    }
}
