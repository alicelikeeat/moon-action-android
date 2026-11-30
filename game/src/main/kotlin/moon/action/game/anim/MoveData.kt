// Generated from the iOS move data by tools/convert_clips.py — keyframes are identical to the iOS game.
@file:Suppress("MagicNumber", "LargeClass")

package moon.action.game.anim

import kotlin.math.PI
import moon.action.game.math.Vec3

object MoveData {
    val jab = Clip("jab", listOf(
        Key(0.05, P(J.spine to v(0.12, 0.18, 0), J.shoulderL to v(-0.85, 0, 0.35), J.elbowL to v(-1.95, 0, 0)), body = v(0, -0.02, -0.03)),
        Key(0.1, P(J.spine to v(0.2, -0.45, 0), J.shoulderL to v(-1.62, 0, 0.05), J.elbowL to v(-0.05, 0, 0), J.shoulderR to v(-0.9, 0, -0.3), J.hipL to v(-0.7, 0, 0.06), J.kneeL to v(0.6, 0, 0)), body = v(0, -0.03, 0.14), ease = Ease.snap),
        Key(0.17, P(J.spine to v(0.2, -0.45, 0), J.shoulderL to v(-1.6, 0, 0.05), J.elbowL to v(-0.1, 0, 0)), body = v(0, -0.03, 0.14)),
    ), impact = 0.1, blendOut = 0.14)

    val cross = Clip("cross", listOf(
        Key(0.06, P(J.spine to v(0.1, -0.3, 0), J.shoulderR to v(-0.6, 0, -0.4), J.elbowR to v(-2.0, 0, 0)), body = v(0, -0.03, -0.05)),
        Key(0.11, P(J.spine to v(0.25, 0.55, 0), J.shoulderR to v(-1.62, 0, -0.05), J.elbowR to v(-0.04, 0, 0), J.shoulderL to v(-1.0, 0, 0.45), J.elbowL to v(-1.9, 0, 0), J.hipR to v(0.45, 0, -0.06), J.kneeR to v(0.3, 0, 0)), body = v(0, -0.05, 0.2), ease = Ease.snap),
        Key(0.19, P(J.spine to v(0.25, 0.55, 0), J.shoulderR to v(-1.6, 0, -0.05), J.elbowR to v(-0.1, 0, 0)), body = v(0, -0.05, 0.2)),
    ), impact = 0.11, blendOut = 0.15)

    val hook = Clip("hook", listOf(
        Key(0.07, P(J.spine to v(0.1, 0.45, 0), J.shoulderL to v(-1.1, 0, 1.25), J.elbowL to v(-1.5, 0, 0)), body = v(0, -0.04, 0)),
        Key(0.13, P(J.spine to v(0.2, -0.75, 0.05), J.shoulderL to v(-1.5, 0, -0.15), J.elbowL to v(-1.45, 0, 0), J.head to v(0.1, -0.2, 0)),
            body = v(0, -0.06, 0.14), rot = v(0, -0.25, 0), ease = Ease.snap),
        Key(0.21, P(J.spine to v(0.2, -0.75, 0.05), J.shoulderL to v(-1.45, 0, -0.1), J.elbowL to v(-1.5, 0, 0)),
            body = v(0, -0.06, 0.14), rot = v(0, -0.25, 0)),
    ), impact = 0.13, blendOut = 0.17)

    val knee = Clip("knee", listOf(
        Key(0.06, P(J.spine to v(-0.1, 0, 0), J.hipR to v(0.4, 0, 0), J.kneeR to v(0.9, 0, 0), J.shoulderL to v(-1.4, 0, 0.3), J.shoulderR to v(-1.4, 0, -0.3), J.elbowL to v(-1.4, 0, 0), J.elbowR to v(-1.4, 0, 0)), body = v(0, 0.02, -0.04)),
        Key(0.12, P(J.spine to v(0.35, 0, 0), J.hipR to v(-1.75, 0, 0), J.kneeR to v(2.1, 0, 0), J.hipL to v(0.1, 0, 0.05), J.kneeL to v(0.2, 0, 0), J.shoulderL to v(-0.7, 0, 0.2), J.shoulderR to v(-0.7, 0, -0.2), J.elbowL to v(-1.0, 0, 0), J.elbowR to v(-1.0, 0, 0)),
            body = v(0, 0.1, 0.18), ease = Ease.snap),
        Key(0.2, P(J.spine to v(0.35, 0, 0), J.hipR to v(-1.7, 0, 0), J.kneeR to v(2.1, 0, 0)), body = v(0, 0.1, 0.18)),
    ), impact = 0.12, blendOut = 0.18)

    val roundhouse = Clip("roundhouse", listOf(
        Key(0.08, P(J.spine to v(0, 0.35, 0), J.hipR to v(-0.4, 0, -0.3), J.kneeR to v(1.5, 0, 0), J.shoulderL to v(-1.2, 0, 0.6)),
            rot = v(0, 0.35, 0)),
        Key(0.15, P(J.spine to v(-0.3, -0.6, -0.35), J.hipR to v(-1.45, 0, -1.05), J.kneeR to v(0.1, 0, 0), J.hipL to v(0, 0, 0.1), J.kneeL to v(0.25, 0, 0), J.shoulderL to v(-0.9, 0, 1.1), J.shoulderR to v(0.3, 0, -0.8), J.elbowR to v(-0.6, 0, 0)),
            body = v(0, 0.04, 0.12), rot = v(0, -0.7, 0), ease = Ease.snap),
        Key(0.24, P(J.spine to v(-0.3, -0.6, -0.35), J.hipR to v(-1.4, 0, -1.0), J.kneeR to v(0.2, 0, 0)),
            body = v(0, 0.04, 0.12), rot = v(0, -0.75, 0)),
    ), impact = 0.15, blendOut = 0.2)

    val spinKick = Clip("spinKick", listOf(
        Key(0.07, P(J.spine to v(0.15, 0, 0), J.kneeL to v(1.0, 0, 0), J.kneeR to v(1.0, 0, 0)), body = v(0, -0.06, 0), rot = v(0, 0.4, 0)),
        Key(0.14, P(J.spine to v(-0.1, 0, 0), J.hipR to v(-0.5, 0, -0.4), J.kneeR to v(1.3, 0, 0)), body = v(0, 0.12, 0.05), rot = v(0, 2.4, 0),
            ease = Ease.linear),
        Key(0.2, P(J.spine to v(-0.35, 0, 0.3), J.hipR to v(-1.5, 0, -0.6), J.kneeR to v(0.05, 0, 0), J.shoulderL to v(0.2, 0, 1.1), J.shoulderR to v(0.2, 0, -1.1), J.elbowL to v(-0.4, 0, 0), J.elbowR to v(-0.4, 0, 0)),
            body = v(0, 0.14, 0.16), rot = v(0, 3.6, 0), ease = Ease.snap),
        Key(0.3, P(J.hipR to v(-1.3, 0, -0.5), J.kneeR to v(0.3, 0, 0)), body = v(0, 0.04, 0.16), rot = v(0, 2 * PI, 0), ease = Ease.inOut),
    ), impact = 0.2, blendOut = 0.18)

    val uppercut = Clip("uppercut", listOf(
        Key(0.08, P(J.spine to v(0.45, 0.35, 0), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.4, 0, 0), J.hipL to v(-0.8, 0, 0.1), J.hipR to v(-0.4, 0, -0.1), J.shoulderR to v(0.1, 0, -0.35), J.elbowR to v(-1.9, 0, 0)), body = v(0, -0.2, -0.02)),
        Key(0.15, P(J.spine to v(-0.3, -0.35, 0), J.shoulderR to v(-2.95, 0, -0.15), J.elbowR to v(-0.5, 0, 0), J.shoulderL to v(0.3, 0, 0.5), J.elbowL to v(-0.8, 0, 0), J.kneeL to v(0.2, 0, 0), J.kneeR to v(0.5, 0, 0), J.hipL to v(-0.1, 0, 0.05), J.hipR to v(0.2, 0, -0.05), J.head to v(-0.3, 0, 0)),
            body = v(0, 0.3, 0.16), ease = Ease.snap),
        Key(0.27, P(J.shoulderR to v(-2.9, 0, -0.15), J.elbowR to v(-0.5, 0, 0)), body = v(0, 0.26, 0.16)),
    ), impact = 0.15, blendOut = 0.22)

    val smash = Clip("smash", listOf(
        Key(0.1, P(J.spine to v(-0.35, 0, 0), J.shoulderL to v(-3.0, 0, 0.1), J.shoulderR to v(-3.0, 0, -0.1), J.elbowL to v(-0.7, 0, 0), J.elbowR to v(-0.7, 0, 0), J.hipL to v(-0.9, 0, 0.1), J.kneeL to v(1.4, 0, 0), J.hipR to v(-0.3, 0, -0.1), J.kneeR to v(1.0, 0, 0), J.head to v(-0.3, 0, 0)),
            body = v(0, 0.32, 0.05)),
        Key(0.17, P(J.spine to v(0.75, 0, 0), J.shoulderL to v(-1.0, 0, -0.15), J.shoulderR to v(-1.0, 0, 0.15), J.elbowL to v(-0.15, 0, 0), J.elbowR to v(-0.15, 0, 0), J.hipL to v(-0.6, 0, 0.1), J.kneeL to v(1.1, 0, 0), J.hipR to v(0.2, 0, -0.1), J.kneeR to v(0.9, 0, 0), J.head to v(0.2, 0, 0)),
            body = v(0, 0.0, 0.2), ease = Ease.snap),
        Key(0.3, P(J.spine to v(0.7, 0, 0)), body = v(0, -0.04, 0.2)),
    ), impact = 0.17, blendOut = 0.24)

    val flyingKick = Clip("flyingKick", listOf(
        Key(0.08, P(J.spine to v(0.4, 0, 0), J.kneeL to v(1.2, 0, 0), J.kneeR to v(1.2, 0, 0), J.shoulderL to v(0.6, 0, 0.3), J.shoulderR to v(0.6, 0, -0.3)),
            body = v(0, -0.12, -0.05)),
        Key(0.16, P(J.spine to v(-0.45, 0, 0), J.hipR to v(-1.55, 0, 0), J.kneeR to v(0.05, 0, 0), J.hipL to v(0.4, 0, 0.1), J.kneeL to v(1.6, 0, 0), J.shoulderL to v(-0.2, 0, 1.3), J.shoulderR to v(-0.2, 0, -1.3), J.elbowL to v(-0.3, 0, 0), J.elbowR to v(-0.3, 0, 0)),
            body = v(0, 0.35, 0.3), rot = v(-0.35, 0, 0), ease = Ease.snap),
        Key(0.28, P(J.hipR to v(-1.5, 0, 0), J.kneeR to v(0.1, 0, 0)), body = v(0, 0.3, 0.3), rot = v(-0.3, 0, 0)),
    ), impact = 0.16, blendOut = 0.24)

    val shotR = Clip("shotR", listOf(
        Key(0.07, P(J.spine to v(0.05, -0.35, 0), J.shoulderR to v(-0.5, 0, -0.7), J.elbowR to v(-1.6, 0, 0), J.shoulderL to v(-0.9, 0, 0.4), J.elbowL to v(-1.7, 0, 0))),
        Key(0.11, P(J.spine to v(0.05, 0.55, 0), J.shoulderR to v(-1.57, 0, 0.05), J.elbowR to v(0, 0, 0), J.head to v(0, -0.3, 0)), body = v(0, 0, 0.06), ease = Ease.snap),
        Key(0.2, P(J.spine to v(-0.05, 0.5, 0), J.shoulderR to v(-1.75, 0, 0.05), J.elbowR to v(-0.1, 0, 0)), body = v(0, 0, -0.08)),
    ), impact = 0.11, blendOut = 0.16)

    val shotL = Clip("shotL", listOf(
        Key(0.07, P(J.spine to v(0.05, 0.35, 0), J.shoulderL to v(-0.5, 0, 0.7), J.elbowL to v(-1.6, 0, 0))),
        Key(0.11, P(J.spine to v(0.05, -0.5, 0), J.shoulderL to v(-1.57, 0, -0.05), J.elbowL to v(0, 0, 0), J.head to v(0, 0.3, 0)), body = v(0, 0, 0.06), ease = Ease.snap),
        Key(0.2, P(J.spine to v(-0.05, -0.45, 0), J.shoulderL to v(-1.75, 0, -0.05), J.elbowL to v(-0.1, 0, 0)), body = v(0, 0, -0.08)),
    ), impact = 0.11, blendOut = 0.16)

    val shotBig = Clip("shotBig", listOf(
        Key(0.14, Poses.beamCharge, body = v(0, -0.05, -0.05)),
        Key(0.2, Poses.beamFire, body = v(0, 0, 0.08), ease = Ease.snap),
        Key(0.34, Poses.beamFire, body = v(0, 0, -0.14)),
    ), impact = 0.2, blendOut = 0.2)

    val dash = Clip("dash", listOf(
        Key(0.08, Poses.dash, rot = v(0.35, 0, 0)),
    ), hold = true)

    val forwardDash = Clip("forwardDash", listOf(
        Key(0.06, P(J.spine to v(0.35, 0, 0), J.head to v(-0.25, 0, 0), J.shoulderL to v(0.9, 0, 0.45), J.shoulderR to v(0.9, 0, -0.45), J.elbowL to v(-0.3, 0, 0), J.elbowR to v(-0.3, 0, 0), J.hipL to v(-0.2, 0, 0), J.hipR to v(0.35, 0, 0), J.kneeL to v(0.5, 0, 0), J.kneeR to v(0.9, 0, 0)),
            body = v(0, -0.04, 0.1), rot = v(0.61, 0, 0), ease = Ease.snap),
        Key(0.24, P(J.spine to v(0.3, 0, 0), J.shoulderL to v(0.8, 0, 0.4), J.shoulderR to v(0.8, 0, -0.4), J.kneeL to v(0.4, 0, 0), J.kneeR to v(0.8, 0, 0)),
            body = v(0, -0.02, 0.06), rot = v(0.55, 0, 0)),
    ), blendOut = 0.12)

    val backDash = Clip("backDash", listOf(
        Key(0.06, P(J.spine to v(-0.35, 0, 0), J.head to v(0.15, 0, 0), J.shoulderL to v(-0.5, 0, 0.5), J.shoulderR to v(-0.5, 0, -0.5), J.hipL to v(-0.6, 0, 0.1), J.hipR to v(-0.3, 0, -0.1), J.kneeL to v(0.9, 0, 0), J.kneeR to v(0.6, 0, 0)),
            body = v(0, 0.06, -0.1), rot = v(-0.35, 0, 0), ease = Ease.snap),
        Key(0.3, P(J.spine to v(-0.25, 0, 0), J.kneeL to v(0.8, 0, 0), J.kneeR to v(0.6, 0, 0)), body = v(0, 0.02, -0.08), rot = v(-0.3, 0, 0)),
        Key(0.42, P(J.spine to v(0.2, 0, 0), J.kneeL to v(1.1, 0, 0), J.kneeR to v(1.1, 0, 0), J.hipL to v(-0.8, 0, 0.1), J.hipR to v(-0.8, 0, -0.1)),
            body = v(0, -0.1, 0), ease = Ease.out),
    ), blendOut = 0.15)

    val airRecover = Clip("airRecover", listOf(
        Key(0.05, P(J.spine to v(0.6, 0, 0), J.hipL to v(-1.6, 0, 0.1), J.hipR to v(-1.6, 0, -0.1), J.kneeL to v(2.0, 0, 0), J.kneeR to v(2.0, 0, 0), J.shoulderL to v(-0.8, 0, 0.3), J.shoulderR to v(-0.8, 0, -0.3)), body = v(0, 0.45, -0.1)),
        Key(0.26, P(J.spine to v(0.6, 0, 0), J.hipL to v(-1.6, 0, 0.1), J.hipR to v(-1.6, 0, -0.1), J.kneeL to v(2.0, 0, 0), J.kneeR to v(2.0, 0, 0)),
            body = v(0, 0.35, -0.15), rot = v(-0.9, 0, 0), ease = Ease.inOut),
        Key(0.38, P(J.spine to v(0.25, 0, 0), J.kneeL to v(1.0, 0, 0), J.kneeR to v(1.0, 0, 0), J.hipL to v(-0.7, 0, 0.1), J.hipR to v(-0.7, 0, -0.1)),
            body = v(0, -0.05, -0.1), rot = v(0, 0, 0), ease = Ease.out),
    ), blendOut = 0.18)

    val stepBack = Clip("stepBack", listOf(
        Key(0.07, P(J.spine to v(-0.3, 0, 0), J.kneeL to v(1.2, 0, 0), J.kneeR to v(1.2, 0, 0), J.hipL to v(-1.0, 0, 0.1), J.hipR to v(-0.8, 0, -0.1), J.shoulderL to v(-0.4, 0, 0.6), J.shoulderR to v(-0.4, 0, -0.6)), body = v(0, 0.2, 0), rot = v(-0.25, 0, 0)),
        Key(0.22, emptyMap(), body = v(0, 0.05, 0), rot = v(-0.1, 0, 0), ease = Ease.inOut),
    ), blendOut = 0.12)

    val charge = Clip("charge", listOf(
        Key(0.12, Poses.charge, body = v(0, -0.12, 0)),
        Key(0.17, P(J.spine to v(-0.1, 0, 0.015)), body = v(0.008, -0.12, 0), ease = Ease.linear),
        Key(0.22, P(J.spine to v(-0.13, 0, -0.015)), body = v(-0.008, -0.12, 0), ease = Ease.linear),
        Key(0.27, P(J.spine to v(-0.1, 0, 0.015)), body = v(0.008, -0.12, 0), ease = Ease.linear),
        Key(0.36, P(J.spine to v(-0.3, 0, 0), J.head to v(-0.2, 0, 0), J.shoulderL to v(0.45, 0, 0.5), J.shoulderR to v(0.45, 0, -0.5), J.elbowL to v(-1.15, 0, 0), J.elbowR to v(-1.15, 0, 0)), body = v(0, -0.08, 0), ease = Ease.out),
        Key(0.5, P(J.spine to v(-0.15, 0, 0), J.head to v(0.05, 0, 0), J.shoulderL to v(0.25, 0, 0.42), J.shoulderR to v(0.25, 0, -0.42), J.elbowL to v(-1.35, 0, 0), J.elbowR to v(-1.35, 0, 0)), body = v(0, -0.12, 0), ease = Ease.inOut),
        Key(0.6, P(J.spine to v(-0.12, 0, 0)), body = v(0, -0.12, 0), ease = Ease.linear),
    ), loop = true)

    val clashBrace = Clip("clashBrace", listOf(
        Key(0.08, P(J.spine to v(0.4, -0.3, 0), J.head to v(-0.1, 0, 0), J.shoulderR to v(-1.55, 0, -0.05), J.elbowR to v(-0.25, 0, 0), J.shoulderL to v(-1.1, 0, 0.4), J.elbowL to v(-1.6, 0, 0), J.hipL to v(-0.9, 0, 0.15), J.kneeL to v(0.9, 0, 0), J.hipR to v(0.6, 0, -0.15), J.kneeR to v(0.25, 0, 0)), body = v(0, -0.12, 0.12), ease = Ease.snap),
        Key(0.5, P(J.spine to v(0.45, -0.3, 0.05), J.shoulderR to v(-1.58, 0, -0.05)), body = v(0, -0.14, 0.15), ease = Ease.inOut),
    ), hold = true)

    val powerUp = Clip("powerUp", listOf(
        Key(0.08, P(J.spine to v(0.45, 0, 0), J.head to v(0.3, 0, 0), J.shoulderL to v(-0.4, 0, 0.3), J.elbowL to v(-2.2, 0, 0), J.shoulderR to v(-0.4, 0, -0.3), J.elbowR to v(-2.2, 0, 0), J.kneeL to v(1.1, 0, 0), J.kneeR to v(1.1, 0, 0), J.hipL to v(-0.8, 0, 0.15), J.hipR to v(-0.8, 0, -0.15)), body = v(0, -0.18, 0)),
        Key(0.16, P(J.spine to v(-0.3, 0, 0), J.head to v(-0.35, 0, 0), J.shoulderL to v(0.1, 0, 1.25), J.elbowL to v(-1.4, 0, 0), J.shoulderR to v(0.1, 0, -1.25), J.elbowR to v(-1.4, 0, 0), J.kneeL to v(0.3, 0, 0), J.kneeR to v(0.3, 0, 0), J.hipL to v(-0.2, 0, 0.25), J.hipR to v(-0.2, 0, -0.25)), body = v(0, 0.1, 0), ease = Ease.snap),
        Key(0.42, P(J.spine to v(-0.2, 0, 0), J.head to v(-0.2, 0, 0), J.shoulderL to v(0.05, 0, 1.15), J.shoulderR to v(0.05, 0, -1.15)),
            body = v(0, 0.06, 0)),
    ), impact = 0.16, blendOut = 0.22)

    val specialCharge = Clip("specialCharge", listOf(
        Key(0.12, P(J.spine to v(0.15, 0.9, 0), J.head to v(0, -0.75, 0), J.shoulderL to v(0.55, 0, 0.15), J.elbowL to v(-1.7, 0, 0), J.shoulderR to v(0.65, 0, -0.15), J.elbowR to v(-1.6, 0, 0), J.hipL to v(-0.8, 0, 0.2), J.kneeL to v(1.1, 0, 0), J.hipR to v(0.35, 0, -0.2), J.kneeR to v(0.9, 0, 0)), body = v(0, -0.16, -0.08), ease = Ease.snap),
        Key(0.42, P(J.spine to v(0.05, 1.05, 0.05), J.head to v(-0.1, -0.85, 0), J.shoulderL to v(0.75, 0, 0.1), J.elbowL to v(-1.85, 0, 0), J.shoulderR to v(0.85, 0, -0.1), J.elbowR to v(-1.8, 0, 0), J.hipL to v(-0.9, 0, 0.25), J.kneeL to v(1.25, 0, 0), J.hipR to v(0.4, 0, -0.25), J.kneeR to v(1.0, 0, 0)), body = v(0, -0.2, -0.12), ease = Ease.inOut),
    ), hold = true)

    val specialFire = Clip("specialFire", listOf(
        Key(0.05, P(J.spine to v(0.2, -0.15, 0), J.head to v(0.05, 0, 0), J.shoulderL to v(-1.65, 0, -0.22), J.elbowL to v(0, 0, 0), J.shoulderR to v(-1.65, 0, 0.22), J.elbowR to v(0, 0, 0), J.hipL to v(-0.75, 0, 0.15), J.kneeL to v(0.75, 0, 0), J.hipR to v(0.6, 0, -0.15), J.kneeR to v(0.3, 0, 0)), body = v(0, -0.06, 0.16), ease = Ease.snap),
        Key(0.22, P(J.spine to v(-0.12, 0, 0), J.shoulderL to v(-1.55, 0, -0.18), J.shoulderR to v(-1.55, 0, 0.18), J.kneeL to v(0.9, 0, 0), J.kneeR to v(0.6, 0, 0)),
            body = v(0, -0.1, -0.18), ease = Ease.out),
        Key(0.6, P(J.spine to v(-0.06, 0, 0)), body = v(0, -0.08, -0.22), ease = Ease.inOut),
    ), hold = true)

    val beamCharge = Clip("beamCharge", listOf(Key(0.15, Poses.beamCharge, body = v(0, -0.06, -0.04))), hold = true)

    val beamFire = Clip("beamFire", listOf(Key(0.06, Poses.beamFire, body = v(0, 0, 0.06), ease = Ease.snap)), hold = true)

    val hitHead = Clip("hitHead", listOf(
        Key(0.04, P(J.spine to v(-0.4, 0.25, 0.1), J.head to v(-0.6, 0.3, 0), J.shoulderL to v(-0.4, 0, 0.8), J.shoulderR to v(-0.4, 0, -0.8), J.elbowL to v(-1.0, 0, 0), J.elbowR to v(-1.0, 0, 0)), body = v(0, 0, -0.1), ease = Ease.snap),
        Key(0.18, P(J.spine to v(-0.25, 0.15, 0.05), J.head to v(-0.35, 0.1, 0)), body = v(0, 0, -0.12)),
    ), blendOut = 0.2)

    val hitGut = Clip("hitGut", listOf(
        Key(0.04, P(J.spine to v(0.75, 0, 0), J.head to v(0.35, 0, 0), J.shoulderL to v(-0.7, 0, 0.2), J.shoulderR to v(-0.7, 0, -0.2), J.elbowL to v(-1.7, 0, 0), J.elbowR to v(-1.7, 0, 0), J.kneeL to v(1.0, 0, 0), J.kneeR to v(1.0, 0, 0)),
            body = v(0, -0.08, -0.12), ease = Ease.snap),
        Key(0.2, P(J.spine to v(0.55, 0, 0), J.head to v(0.2, 0, 0)), body = v(0, -0.06, -0.14)),
    ), blendOut = 0.22)

    val launched = Clip("launched", listOf(
        Key(0.05, P(J.spine to v(-0.8, 0, 0), J.head to v(-0.7, 0, 0), J.shoulderL to v(0.4, 0, 1.3), J.shoulderR to v(0.4, 0, -1.3), J.elbowL to v(-0.3, 0, 0), J.elbowR to v(-0.3, 0, 0), J.hipL to v(-0.4, 0, 0.2), J.hipR to v(-0.1, 0, -0.2), J.kneeL to v(0.7, 0, 0), J.kneeR to v(0.4, 0, 0)),
            body = v(0, 0.15, -0.05), rot = v(-0.5, 0, 0), ease = Ease.snap),
        Key(0.32, P(J.spine to v(-0.6, 0, 0), J.head to v(-0.5, 0, 0)), body = v(0, 0.75, -0.1), rot = v(-1.1, 0, 0), ease = Ease.out),
        Key(0.5, P(J.spine to v(0.6, 0, 0), J.head to v(0.3, 0, 0), J.hipL to v(-1.6, 0, 0.1), J.hipR to v(-1.6, 0, -0.1), J.kneeL to v(2.0, 0, 0), J.kneeR to v(2.0, 0, 0), J.shoulderL to v(-1.2, 0, 0.3), J.shoulderR to v(-1.2, 0, -0.3), J.elbowL to v(-1.6, 0, 0), J.elbowR to v(-1.6, 0, 0)),
            body = v(0, 0.6, -0.05), rot = v(-2 * PI + 0.3, 0, 0), ease = Ease.inOut),
        Key(0.66, P(J.spine to v(0.45, 0, 0), J.hipL to v(-1.0, 0, 0.15), J.hipR to v(-0.6, 0, -0.15), J.kneeL to v(1.5, 0, 0), J.kneeR to v(1.4, 0, 0), J.shoulderL to v(-0.6, 0, 0.7), J.shoulderR to v(-0.6, 0, -0.7), J.elbowL to v(-1.0, 0, 0), J.elbowR to v(-1.0, 0, 0)),
            body = v(0, -0.18, 0), rot = v(-2 * PI, 0, 0), ease = Ease.inQuad),
    ), blendOut = 0.18)

    val knockedOut = Clip("ko", listOf(
        Key(0.12, P(J.spine to v(-0.6, 0, 0), J.head to v(-0.7, 0, 0), J.shoulderL to v(0.4, 0, 1.2), J.shoulderR to v(0.4, 0, -1.2), J.elbowL to v(-0.2, 0, 0), J.elbowR to v(-0.2, 0, 0), J.hipL to v(-0.3, 0, 0.1), J.kneeL to v(0.4, 0, 0), J.hipR to v(0.1, 0, -0.1), J.kneeR to v(0.2, 0, 0)),
            body = v(0, 0.25, -0.1), rot = v(-0.4, 0, 0), ease = Ease.snap),
        Key(0.55, P(J.spine to v(-0.2, 0, 0), J.head to v(-0.3, 0, 0)), body = v(0, -0.18, -0.4), rot = v(-1.5, 0, 0), ease = Ease.inQuad),
        Key(0.7, emptyMap(), body = v(0, -0.12, -0.45), rot = v(-1.42, 0, 0), ease = Ease.out),
        Key(0.8, emptyMap(), body = v(0, -0.17, -0.47), rot = v(-1.5, 0, 0), ease = Ease.inOut),
    ), hold = true)

    val victory = Clip("victory", listOf(
        Key(0.15, P(J.spine to v(0.3, 0, 0), J.kneeL to v(1.0, 0, 0), J.kneeR to v(1.0, 0, 0)), body = v(0, -0.1, 0)),
        Key(0.35, Poses.victory, body = v(0, 0.12, 0), ease = Ease.snap),
        Key(0.6, Poses.victory, body = v(0, 0.05, 0), ease = Ease.inOut),
    ), hold = true)

    val elbow = Clip("elbow", listOf(
        Key(0.06, P(J.spine to v(0.1, -0.4, 0), J.shoulderR to v(-1.3, 0, -1.1), J.elbowR to v(-2.3, 0, 0))),
        Key(0.11, P(J.spine to v(0.25, 0.7, 0), J.shoulderR to v(-1.45, 0, 0.35), J.elbowR to v(-2.4, 0, 0), J.shoulderL to v(-1.0, 0, 0.5)),
            body = v(0, -0.04, 0.16), rot = v(0, 0.25, 0), ease = Ease.snap),
        Key(0.19, P(J.spine to v(0.25, 0.7, 0)), body = v(0, -0.04, 0.16), rot = v(0, 0.25, 0)),
    ), impact = 0.11, blendOut = 0.16)

    val backfist = Clip("backfist", listOf(
        Key(0.07, P(J.spine to v(0, 0.6, 0), J.shoulderL to v(-1.4, 0, -0.5), J.elbowL to v(-2.2, 0, 0)), rot = v(0, 0.6, 0)),
        Key(0.13, P(J.spine to v(0.05, -0.5, 0), J.shoulderL to v(-1.5, 0, 1.2), J.elbowL to v(-0.2, 0, 0), J.head to v(0, -0.3, 0)),
            body = v(0, 0, 0.12), rot = v(0, -0.5, 0), ease = Ease.snap),
        Key(0.2, P(J.shoulderL to v(-1.45, 0, 1.15), J.elbowL to v(-0.3, 0, 0)), body = v(0, 0, 0.12), rot = v(0, -0.5, 0)),
    ), impact = 0.13, blendOut = 0.18)

    val palm = Clip("palm", listOf(
        Key(0.07, P(J.spine to v(0.05, -0.4, 0), J.shoulderR to v(0.1, 0, -0.4), J.elbowR to v(-2.0, 0, 0), J.kneeL to v(1.1, 0, 0), J.kneeR to v(1.1, 0, 0)),
            body = v(0, -0.1, -0.04)),
        Key(0.12, P(J.spine to v(0.3, 0.5, 0), J.shoulderR to v(-1.55, 0, 0), J.elbowR to v(0, 0, 0), J.hipL to v(-0.9, 0, 0.1), J.kneeL to v(1.0, 0, 0), J.hipR to v(0.5, 0, -0.1), J.kneeR to v(0.2, 0, 0)), body = v(0, -0.12, 0.22), ease = Ease.snap),
        Key(0.22, P(J.spine to v(0.3, 0.5, 0)), body = v(0, -0.12, 0.22)),
    ), impact = 0.12, blendOut = 0.18)

    val bodyBlow = Clip("bodyBlow", listOf(
        Key(0.06, P(J.spine to v(0.45, -0.3, 0), J.shoulderR to v(-0.2, 0, -0.3), J.elbowR to v(-1.9, 0, 0), J.kneeL to v(1.2, 0, 0), J.kneeR to v(1.2, 0, 0)),
            body = v(0, -0.16, 0)),
        Key(0.11, P(J.spine to v(0.55, 0.5, 0), J.shoulderR to v(-1.25, 0, 0), J.elbowR to v(-0.3, 0, 0)), body = v(0, -0.18, 0.18), ease = Ease.snap),
        Key(0.18, P(J.spine to v(0.5, 0.5, 0)), body = v(0, -0.18, 0.18)),
    ), impact = 0.11, blendOut = 0.16)

    val sideKick = Clip("sideKick", listOf(
        Key(0.08, P(J.spine to v(-0.1, 0.9, 0), J.hipL to v(-1.3, 0, 0.2), J.kneeL to v(2.0, 0, 0)), rot = v(0, -0.9, 0)),
        Key(0.15, P(J.spine to v(-0.35, 0.9, 0.45), J.hipL to v(-1.5, 0, 0.6), J.kneeL to v(0.05, 0, 0), J.shoulderL to v(-0.3, 0, 0.6), J.shoulderR to v(0.3, 0, -1.0)),
            body = v(0, 0.05, 0.16), rot = v(0, -1.2, 0), ease = Ease.snap),
        Key(0.25, P(J.hipL to v(-1.4, 0, 0.6), J.kneeL to v(0.2, 0, 0)), body = v(0, 0.05, 0.16), rot = v(0, -1.2, 0)),
    ), impact = 0.15, blendOut = 0.2)

    val lowSweep = Clip("lowSweep", listOf(
        Key(0.08, P(J.spine to v(0.5, 0, 0), J.hipL to v(-1.5, 0, 0.3), J.kneeL to v(2.2, 0, 0), J.hipR to v(-0.3, 0, -0.6), J.kneeR to v(0.2, 0, 0), J.shoulderL to v(-0.5, 0, 0.9), J.shoulderR to v(-0.5, 0, -0.9)), body = v(0, -0.42, 0), rot = v(0, 0.6, 0)),
        Key(0.16, P(J.hipR to v(-1.2, 0, -1.3), J.kneeR to v(0.05, 0, 0)), body = v(0, -0.45, 0.08), rot = v(0, 2.6, 0), ease = Ease.snap),
        Key(0.3, emptyMap(), body = v(0, -0.4, 0.08), rot = v(0, 2 * PI, 0), ease = Ease.inOut),
    ), impact = 0.16, blendOut = 0.2)

    val axeKick = Clip("axeKick", listOf(
        Key(0.1, P(J.spine to v(-0.35, 0, 0), J.hipR to v(-2.6, 0, -0.2), J.kneeR to v(0.1, 0, 0), J.shoulderL to v(-0.4, 0, 0.8), J.shoulderR to v(-0.4, 0, -0.8)),
            body = v(0, 0.08, -0.04)),
        Key(0.17, P(J.spine to v(0.45, 0, 0), J.hipR to v(-0.9, 0, 0), J.kneeR to v(0.1, 0, 0)), body = v(0, -0.04, 0.2), ease = Ease.snap),
        Key(0.28, P(J.spine to v(0.4, 0, 0), J.hipR to v(-0.7, 0, 0), J.kneeR to v(0.4, 0, 0)), body = v(0, -0.06, 0.2)),
    ), impact = 0.17, blendOut = 0.22)

    val tackle = Clip("tackle", listOf(
        Key(0.1, P(J.spine to v(0.2, -0.9, 0), J.shoulderR to v(-0.3, 0, -0.2), J.elbowR to v(-2.2, 0, 0), J.kneeL to v(1.2, 0, 0), J.kneeR to v(1.2, 0, 0)),
            body = v(0, -0.14, -0.08), rot = v(0, 0.6, 0)),
        Key(0.17, P(J.spine to v(0.55, -0.9, 0), J.hipL to v(-1.0, 0, 0.1), J.kneeL to v(0.8, 0, 0), J.hipR to v(0.6, 0, -0.1), J.kneeR to v(0.2, 0, 0)),
            body = v(0, -0.06, 0.45), rot = v(0, 0.9, 0), ease = Ease.snap),
        Key(0.3, emptyMap(), body = v(0, -0.06, 0.45), rot = v(0, 0.9, 0)),
    ), impact = 0.17, blendOut = 0.24)

    val doublePalm = Clip("doublePalm", listOf(
        Key(0.12, P(J.spine to v(-0.1, 0, 0), J.shoulderL to v(0.2, 0, 0.3), J.shoulderR to v(0.2, 0, -0.3), J.elbowL to v(-2.0, 0, 0), J.elbowR to v(-2.0, 0, 0), J.kneeL to v(1.0, 0, 0), J.kneeR to v(1.0, 0, 0)), body = v(0, -0.1, -0.06)),
        Key(0.18, P(J.spine to v(0.35, 0, 0), J.shoulderL to v(-1.55, 0, -0.15), J.shoulderR to v(-1.55, 0, 0.15), J.elbowL to v(0, 0, 0), J.elbowR to v(0, 0, 0), J.hipL to v(-1.0, 0, 0.1), J.kneeL to v(0.9, 0, 0), J.hipR to v(0.5, 0, -0.1), J.kneeR to v(0.2, 0, 0)),
            body = v(0, -0.1, 0.3), ease = Ease.snap),
        Key(0.32, P(J.spine to v(0.3, 0, 0)), body = v(0, -0.1, 0.3)),
    ), impact = 0.18, blendOut = 0.24)

    val flyingPunch = Clip("flyingPunch", listOf(
        Key(0.09, P(J.spine to v(0.3, -0.4, 0), J.shoulderR to v(0.5, 0, -0.3), J.elbowR to v(-1.6, 0, 0), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.3, 0, 0)),
            body = v(0, -0.15, -0.06)),
        Key(0.17, P(J.spine to v(0.5, 0.6, 0), J.shoulderR to v(-1.7, 0, 0), J.elbowR to v(0, 0, 0), J.shoulderL to v(0.6, 0, 0.4), J.hipR to v(0.9, 0, 0), J.kneeR to v(1.2, 0, 0), J.hipL to v(-0.6, 0, 0.1), J.kneeL to v(0.6, 0, 0)),
            body = v(0, 0.35, 0.42), rot = v(0.4, 0, 0), ease = Ease.snap),
        Key(0.3, emptyMap(), body = v(0, 0.2, 0.42), rot = v(0.3, 0, 0)),
    ), impact = 0.17, blendOut = 0.24)

    val tornadoKick = Clip("tornadoKick", listOf(
        Key(0.08, P(J.spine to v(0.2, 0, 0), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.3, 0, 0)), body = v(0, -0.14, 0), rot = v(0, 0.5, 0)),
        Key(0.17, P(J.hipL to v(-1.2, 0, 0.3), J.kneeL to v(1.6, 0, 0), J.shoulderL to v(0, 0, 1.3), J.shoulderR to v(0, 0, -1.3)),
            body = v(0, 0.45, 0.1), rot = v(0, 3.0, 0), ease = Ease.linear),
        Key(0.23, P(J.spine to v(-0.35, 0, 0.3), J.hipR to v(-1.55, 0, -0.7), J.kneeR to v(0.05, 0, 0)),
            body = v(0, 0.5, 0.25), rot = v(0, 4.6, 0), ease = Ease.snap),
        Key(0.36, P(J.hipR to v(-1.0, 0, -0.3), J.kneeR to v(0.6, 0, 0)), body = v(0, 0.05, 0.25), rot = v(0, 2 * PI, 0), ease = Ease.inQuad),
    ), impact = 0.23, blendOut = 0.2)

    val shotThrow = Clip("shotThrow", listOf(
        Key(0.1, P(J.spine to v(-0.3, -0.4, 0), J.shoulderR to v(-2.9, 0, -0.3), J.elbowR to v(-1.4, 0, 0), J.shoulderL to v(-1.2, 0, 0.5)), body = v(0, 0.04, -0.06)),
        Key(0.16, P(J.spine to v(0.45, 0.4, 0), J.shoulderR to v(-1.3, 0, 0), J.elbowR to v(-0.1, 0, 0)), body = v(0, 0, 0.12), ease = Ease.snap),
        Key(0.26, P(J.spine to v(0.4, 0.4, 0), J.shoulderR to v(-1.1, 0, 0)), body = v(0, 0, 0.1)),
    ), impact = 0.16, blendOut = 0.18)

    val shotDisc = Clip("shotDisc", listOf(
        Key(0.1, P(J.spine to v(0, 0.8, 0), J.shoulderR to v(-1.3, 0, -1.4), J.elbowR to v(-0.6, 0, 0)), rot = v(0, 0.6, 0)),
        Key(0.16, P(J.spine to v(0.1, -0.6, 0), J.shoulderR to v(-1.5, 0, 0.6), J.elbowR to v(-0.05, 0, 0)), body = v(0, 0, 0.1), rot = v(0, -0.5, 0), ease = Ease.snap),
        Key(0.26, P(J.shoulderR to v(-1.45, 0, 0.7)), body = v(0, 0, 0.08), rot = v(0, -0.5, 0)),
    ), impact = 0.16, blendOut = 0.18)

    val shotPalm = Clip("shotPalm", listOf(
        Key(0.09, P(J.spine to v(-0.1, 0, 0), J.shoulderL to v(-0.6, 0, 0.2), J.shoulderR to v(-0.6, 0, -0.2), J.elbowL to v(-2.0, 0, 0), J.elbowR to v(-2.0, 0, 0)),
            body = v(0, -0.04, -0.04)),
        Key(0.14, P(J.spine to v(0.2, 0, 0), J.shoulderL to v(-1.55, 0, -0.12), J.shoulderR to v(-1.55, 0, 0.12), J.elbowL to v(0, 0, 0), J.elbowR to v(0, 0, 0)),
            body = v(0, -0.04, 0.12), ease = Ease.snap),
        Key(0.24, P(J.spine to v(0.1, 0, 0)), body = v(0, -0.02, -0.06)),
    ), impact = 0.14, blendOut = 0.18)

    val coverGuard = Clip("coverGuard", listOf(
        Key(0.06, P(J.spine to v(0.2, 0, 0), J.head to v(0.15, 0, 0), J.shoulderL to v(-1.75, 0, -0.3), J.elbowL to v(-2.15, 0, 0), J.shoulderR to v(-1.75, 0, 0.3), J.elbowR to v(-2.15, 0, 0), J.hipL to v(-0.8, 0, 0.15), J.kneeL to v(1.2, 0, 0), J.hipR to v(0.1, 0, -0.15), J.kneeR to v(0.9, 0, 0)), body = v(0, -0.12, 0.08), ease = Ease.snap),
        Key(0.24, P(J.spine to v(0.25, 0, 0)), body = v(0, -0.14, 0.02)),
    ), blendOut = 0.1)

    val backflip = Clip("backflip", listOf(
        Key(0.07, P(J.spine to v(0.3, 0, 0), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.3, 0, 0), J.hipL to v(-0.8, 0, 0.1), J.hipR to v(-0.8, 0, -0.1)),
            body = v(0, -0.14, 0)),
        Key(0.25, P(J.spine to v(0.5, 0, 0), J.hipL to v(-1.6, 0, 0.1), J.hipR to v(-1.6, 0, -0.1), J.kneeL to v(2.0, 0, 0), J.kneeR to v(2.0, 0, 0), J.shoulderL to v(-1.2, 0, 0.3), J.shoulderR to v(-1.2, 0, -0.3)), body = v(0, 0.7, -0.2), rot = v(-PI, 0, 0), ease = Ease.linear),
        Key(0.42, P(J.spine to v(0.3, 0, 0), J.kneeL to v(1.1, 0, 0), J.kneeR to v(1.1, 0, 0), J.hipL to v(-0.7, 0, 0.1), J.hipR to v(-0.7, 0, -0.1)),
            body = v(0, -0.1, -0.3), rot = v(-2 * PI, 0, 0), ease = Ease.out),
    ), hold = true)

    val tagDrop = Clip("tagDrop", listOf(
        Key(0.001, P(J.spine to v(0.3, 0, 0), J.hipL to v(-1.2, 0, 0.1), J.hipR to v(-0.6, 0, -0.1), J.kneeL to v(1.6, 0, 0), J.kneeR to v(1.2, 0, 0), J.shoulderL to v(-0.4, 0, 0.9), J.shoulderR to v(-0.4, 0, -0.9)), body = v(0, 1.8, -0.2), ease = Ease.linear),
        Key(0.18, P(J.spine to v(0.55, 0, 0), J.head to v(-0.3, 0, 0), J.hipL to v(-1.3, 0, 0.2), J.hipR to v(-0.5, 0, -0.2), J.kneeL to v(1.8, 0, 0), J.kneeR to v(1.6, 0, 0), J.shoulderL to v(0.3, 0, 0.6), J.shoulderR to v(0.5, 0, -0.5), J.elbowR to v(-0.3, 0, 0)),
            body = v(0, -0.32, 0), ease = Ease.inQuad),
        Key(0.34, P(J.spine to v(0.5, 0, 0)), body = v(0, -0.3, 0)),
    ), blendOut = 0.22)

    val hitBlast = Clip("hitBlast", listOf(
        Key(0.05, P(J.spine to v(-0.35, 0, 0), J.head to v(0.2, 0, 0), J.shoulderL to v(-1.6, 0, -0.2), J.elbowL to v(-2.0, 0, 0), J.shoulderR to v(-1.6, 0, 0.2), J.elbowR to v(-2.0, 0, 0), J.kneeL to v(0.9, 0, 0), J.kneeR to v(0.9, 0, 0)),
            body = v(0, -0.05, -0.18), ease = Ease.snap),
        Key(0.24, P(J.spine to v(-0.15, 0, 0)), body = v(0, -0.06, -0.24)),
    ), blendOut = 0.2)

    val trip = Clip("trip", listOf(
        Key(0.06, P(J.spine to v(-0.4, 0, 0), J.head to v(-0.3, 0, 0), J.hipL to v(-1.3, 0, 0.1), J.hipR to v(-1.1, 0, -0.1), J.kneeL to v(0.3, 0, 0), J.kneeR to v(0.4, 0, 0), J.shoulderL to v(-0.6, 0, 1.2), J.shoulderR to v(-0.6, 0, -1.2)), body = v(0, 0.3, 0), rot = v(-0.9, 0, 0), ease = Ease.snap),
        Key(0.28, P(J.spine to v(0.1, 0, 0), J.head to v(0.2, 0, 0), J.hipL to v(-0.6, 0, 0.1), J.hipR to v(-0.4, 0, -0.1)),
            body = v(0, -0.12, -0.15), rot = v(-1.5, 0, 0), ease = Ease.inQuad),
        Key(0.36, emptyMap(), body = v(0, -0.06, -0.15), rot = v(-1.45, 0, 0), ease = Ease.out),
        Key(0.6, emptyMap(), body = v(0, -0.14, -0.15), rot = v(-1.5, 0, 0), ease = Ease.inOut),
        Key(0.74, P(J.spine to v(0.9, 0, 0), J.hipL to v(-1.9, 0, 0.1), J.hipR to v(-1.9, 0, -0.1), J.kneeL to v(2.2, 0, 0), J.kneeR to v(2.2, 0, 0), J.shoulderL to v(-2.6, 0, 0.3), J.shoulderR to v(-2.6, 0, -0.3)), body = v(0, 0.05, -0.1), rot = v(-1.9, 0, 0), ease = Ease.inOut),
        Key(0.88, P(J.spine to v(0.45, 0, 0), J.hipL to v(-1.0, 0, 0.2), J.hipR to v(-0.6, 0, -0.2), J.kneeL to v(1.5, 0, 0), J.kneeR to v(1.3, 0, 0), J.shoulderL to v(-0.6, 0, 0.7), J.shoulderR to v(-0.6, 0, -0.7)), body = v(0, -0.2, 0), rot = Vec3.ZERO, ease = Ease.snap),
    ), blendOut = 0.16)

    val slam = Clip("slam", listOf(
        Key(0.05, P(J.spine to v(0.9, 0, 0), J.head to v(0.5, 0, 0), J.shoulderL to v(0.4, 0, 1.0), J.shoulderR to v(0.4, 0, -1.0), J.kneeL to v(0.6, 0, 0), J.kneeR to v(0.6, 0, 0)),
            body = v(0, -0.1, -0.05), rot = v(0.7, 0, 0), ease = Ease.snap),
        Key(0.14, P(J.spine to v(0.3, 0, 0)), body = v(0, -0.2, -0.1), rot = v(1.45, 0, 0), ease = Ease.inQuad),
        Key(0.38, P(J.spine to v(-0.5, 0, 0), J.head to v(-0.5, 0, 0), J.shoulderL to v(0.6, 0, 1.3), J.shoulderR to v(0.6, 0, -1.3), J.hipL to v(-0.3, 0, 0.2), J.hipR to v(-0.3, 0, -0.2)),
            body = v(0, 0.55, -0.35), rot = v(2.8, 0, 0), ease = Ease.out),
        Key(0.56, P(J.spine to v(-0.2, 0, 0), J.head to v(-0.2, 0, 0)), body = v(0, -0.15, -0.5), rot = v(4.75, 0, 0), ease = Ease.inQuad),
        Key(0.74, emptyMap(), body = v(0, -0.15, -0.5), rot = v(4.75, 0, 0)),
        Key(0.9, P(J.spine to v(0.45, 0, 0), J.hipL to v(-1.0, 0, 0.2), J.hipR to v(-0.6, 0, -0.2), J.kneeL to v(1.5, 0, 0), J.kneeR to v(1.3, 0, 0), J.shoulderL to v(-0.6, 0, 0.7), J.shoulderR to v(-0.6, 0, -0.7)), body = v(0, -0.2, -0.4), rot = v(2 * PI, 0, 0), ease = Ease.inOut),
    ), blendOut = 0.18)

    fun sidestep(dir: Double) = Clip("sidestep", listOf(
            Key(0.06, P(J.spine to v(0.35, 0, dir * 0.35), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.3, 0, 0), J.hipL to v(-0.9, 0, 0.3), J.hipR to v(-0.9, 0, -0.3)),
                body = v(0, -0.15, 0), rot = v(0, 0, dir * 0.3)),
            Key(0.16, emptyMap(), body = v(0, -0.08, 0), rot = v(0, 0, dir * 0.15)),
        ), blendOut = 0.12)

    fun hitSpin(dir: Double) = Clip("hitSpin", listOf(
            Key(0.04, P(J.spine to v(-0.15, dir * 0.8, dir * 0.25), J.head to v(-0.2, dir * 0.7, 0), J.shoulderL to v(-0.3, 0, 0.9), J.shoulderR to v(-0.3, 0, -0.9), J.elbowL to v(-0.8, 0, 0), J.elbowR to v(-0.8, 0, 0)), body = v(dir * 0.08, -0.03, -0.06), rot = v(0, dir * 0.55, 0), ease = Ease.snap),
            Key(0.22, P(J.spine to v(-0.05, dir * 0.4, 0.1)), body = v(dir * 0.06, -0.04, -0.1), rot = v(0, dir * 0.3, 0)),
        ), blendOut = 0.22)

    val dancerPalm = Clip("dancerPalm", listOf(
        Key(0.05, P(J.spine to v(0.05, 0.8, 0), J.shoulderL to v(-0.9, 0, 0.4), J.elbowL to v(-1.9, 0, 0)), body = v(0, -0.02, -0.03)),
        Key(0.1, P(J.spine to v(0.15, 0.35, 0), J.shoulderL to v(-1.6, 0, 0.05), J.elbowL to v(-0.05, 0, 0), J.hipL to v(-0.6, 0, 0.06), J.kneeL to v(0.5, 0, 0)),
            body = v(0, -0.03, 0.16), ease = Ease.snap),
        Key(0.18, P(J.shoulderL to v(-1.55, 0, 0.05), J.elbowL to v(-0.15, 0, 0)), body = v(0, -0.03, 0.16)),
    ), impact = 0.1, blendOut = 0.16)

    val crescentKick = Clip("crescentKick", listOf(
        Key(0.07, P(J.spine to v(-0.05, 0.2, 0), J.hipR to v(-0.6, 0, -0.5), J.kneeR to v(1.4, 0, 0), J.shoulderL to v(-0.6, 0, 0.9), J.shoulderR to v(-0.4, 0, -0.9)),
            body = v(0, 0.02, -0.03), rot = v(0, 0.4, 0)),
        Key(0.13, P(J.spine to v(-0.25, -0.3, -0.2), J.hipR to v(-1.9, 0, 0.3), J.kneeR to v(0.1, 0, 0), J.hipL to v(0, 0, 0.1), J.kneeL to v(0.3, 0, 0), J.shoulderL to v(-0.3, 0, 1.2), J.shoulderR to v(-0.2, 0, -1.2)),
            body = v(0, 0.05, 0.12), rot = v(0, -0.5, 0), ease = Ease.snap),
        Key(0.22, P(J.spine to v(-0.2, -0.35, -0.15), J.hipR to v(-1.4, 0, 0.6), J.kneeR to v(0.3, 0, 0)), body = v(0, 0.03, 0.12), rot = v(0, -0.6, 0)),
    ), impact = 0.13, blendOut = 0.2)

    val spinHookKick = Clip("spinHookKick", listOf(
        Key(0.06, P(J.spine to v(0.15, 0, 0), J.kneeL to v(0.8, 0, 0), J.kneeR to v(0.8, 0, 0)), body = v(0, -0.06, 0), rot = v(0, 0.5, 0)),
        Key(0.12, P(J.spine to v(-0.2, 0, 0.3), J.hipL to v(-1.4, 0, 0.9), J.kneeL to v(1.2, 0, 0), J.shoulderL to v(0.2, 0, 1.0), J.shoulderR to v(0.2, 0, -1.0)),
            body = v(0, 0.06, 0.08), rot = v(0, 2.6, 0), ease = Ease.linear),
        Key(0.17, P(J.spine to v(-0.35, 0, 0.4), J.hipL to v(-1.6, 0, 1.1), J.kneeL to v(0.15, 0, 0)), body = v(0, 0.08, 0.14), rot = v(0, 3.9, 0), ease = Ease.snap),
        Key(0.28, P(J.hipL to v(-0.8, 0, 0.4), J.kneeL to v(0.6, 0, 0)), body = v(0, 0, 0.12), rot = v(0, 2 * PI, 0), ease = Ease.inOut),
    ), impact = 0.17, blendOut = 0.2)

    val scissorKick = Clip("scissorKick", listOf(
        Key(0.07, P(J.spine to v(0.3, 0, 0), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.3, 0, 0), J.hipL to v(-0.7, 0, 0.1), J.hipR to v(-0.7, 0, -0.1)),
            body = v(0, -0.15, 0)),
        Key(0.14, P(J.spine to v(-0.25, 0, 0), J.hipL to v(-1.7, 0, 0.15), J.kneeL to v(0.05, 0, 0), J.hipR to v(0.8, 0, -0.15), J.kneeR to v(0.2, 0, 0), J.shoulderL to v(-0.2, 0, 1.1), J.shoulderR to v(-0.2, 0, -1.1)),
            body = v(0, 0.32, 0.18), rot = v(-0.2, 0, 0), ease = Ease.snap),
        Key(0.26, P(J.hipL to v(-1.0, 0, 0.1), J.kneeL to v(0.6, 0, 0), J.hipR to v(0.2, 0, -0.1), J.kneeR to v(0.6, 0, 0)), body = v(0, 0.05, 0.18)),
    ), impact = 0.14, blendOut = 0.2)

    val flipKick = Clip("flipKick", listOf(
        Key(0.08, P(J.spine to v(0.35, 0, 0), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.3, 0, 0), J.hipL to v(-0.8, 0, 0.1), J.hipR to v(-0.8, 0, -0.1), J.shoulderL to v(0.4, 0, 0.4), J.shoulderR to v(0.4, 0, -0.4)), body = v(0, -0.18, 0)),
        Key(0.16, P(J.spine to v(-0.4, 0, 0), J.hipR to v(-2.4, 0, -0.1), J.kneeR to v(0.05, 0, 0), J.hipL to v(-0.3, 0, 0.1), J.kneeL to v(1.4, 0, 0), J.shoulderL to v(-0.3, 0, 1.1), J.shoulderR to v(-0.3, 0, -1.1)),
            body = v(0, 0.55, 0.1), rot = v(-1.4, 0, 0), ease = Ease.snap),
        Key(0.32, P(J.kneeL to v(1.2, 0, 0), J.kneeR to v(1.2, 0, 0), J.hipL to v(-1.0, 0, 0.1), J.hipR to v(-1.0, 0, -0.1)),
            body = v(0, 0.35, -0.1), rot = v(-2 * PI + 0.2, 0, 0), ease = Ease.out),
        Key(0.44, P(J.kneeL to v(0.9, 0, 0), J.kneeR to v(0.9, 0, 0), J.hipL to v(-0.7, 0, 0.1), J.hipR to v(-0.5, 0, -0.1)),
            body = v(0, -0.1, -0.12), rot = v(-2 * PI, 0, 0), ease = Ease.inOut),
    ), impact = 0.16, blendOut = 0.2)

    val heelDrop = Clip("heelDrop", listOf(
        Key(0.08, P(J.spine to v(-0.3, 0, 0), J.hipR to v(-2.7, 0, -0.15), J.kneeR to v(0.1, 0, 0), J.shoulderL to v(-0.5, 0, 0.9), J.shoulderR to v(-0.5, 0, -0.9)),
            body = v(0, 0.15, -0.02), rot = v(0, 1.4, 0)),
        Key(0.16, P(J.spine to v(0.5, 0, 0), J.hipR to v(-0.9, 0, 0), J.kneeR to v(0.1, 0, 0), J.kneeL to v(0.6, 0, 0)),
            body = v(0, -0.05, 0.2), rot = v(0, 2 * PI, 0), ease = Ease.snap),
        Key(0.28, P(J.spine to v(0.45, 0, 0), J.hipR to v(-0.7, 0, 0), J.kneeR to v(0.5, 0, 0)), body = v(0, -0.08, 0.2), rot = v(0, 2 * PI, 0)),
    ), impact = 0.16, blendOut = 0.22)

    val shotFlick = Clip("shotFlick", listOf(
        Key(0.05, P(J.spine to v(0, 0.8, 0), J.shoulderL to v(-0.8, 0, 0.6), J.elbowL to v(-1.6, 0, 0))),
        Key(0.09, P(J.spine to v(0, 0.2, 0), J.shoulderL to v(-1.6, 0, 0.1), J.elbowL to v(0, 0, 0), J.head to v(0, 0.2, 0)), body = v(0, 0, 0.05), ease = Ease.snap),
        Key(0.18, P(J.shoulderL to v(-1.7, 0, 0.15), J.elbowL to v(-0.2, 0, 0)), body = v(0, 0, -0.05)),
    ), impact = 0.09, blendOut = 0.14)

    val shotTwirl = Clip("shotTwirl", listOf(
        Key(0.08, P(J.spine to v(0.1, 0, 0), J.shoulderR to v(-0.4, 0, -1.2), J.elbowR to v(-0.4, 0, 0), J.kneeL to v(0.6, 0, 0), J.kneeR to v(0.6, 0, 0)),
            body = v(0, -0.05, 0), rot = v(0, PI, 0), ease = Ease.linear),
        Key(0.14, P(J.shoulderR to v(-1.6, 0, -0.1), J.elbowR to v(0, 0, 0), J.spine to v(0, 0.5, 0)), body = v(0, 0, 0.08), rot = v(0, 2 * PI, 0), ease = Ease.snap),
        Key(0.24, P(J.shoulderR to v(-1.65, 0, -0.1)), body = v(0, 0, 0.02), rot = v(0, 2 * PI, 0)),
    ), impact = 0.14, blendOut = 0.18)

    val slideDash = Clip("slideDash", listOf(
        Key(0.06, P(J.spine to v(0.3, 0.5, 0), J.hipL to v(-0.9, 0, 0.2), J.kneeL to v(1.3, 0, 0), J.hipR to v(0.5, 0, -0.2), J.kneeR to v(0.1, 0, 0), J.shoulderL to v(-1.0, 0, 0.5), J.elbowL to v(-0.8, 0, 0), J.shoulderR to v(0.6, 0, -0.6)),
            body = v(0, -0.25, 0.1), rot = v(0.2, 0, 0), ease = Ease.snap),
        Key(0.24, P(J.spine to v(0.25, 0.5, 0), J.kneeL to v(1.1, 0, 0), J.kneeR to v(0.2, 0, 0)), body = v(0, -0.2, 0.06), rot = v(0.15, 0, 0)),
    ), blendOut = 0.12)

    fun sideFlip(dir: Double) = Clip("sideFlip", listOf(
            Key(0.06, P(J.kneeL to v(0.8, 0, 0), J.kneeR to v(0.8, 0, 0)), body = v(0, -0.1, 0)),
            Key(0.18, P(J.shoulderL to v(0, 0, 2.6), J.shoulderR to v(0, 0, -2.6), J.hipL to v(0, 0, 0.8), J.hipR to v(0, 0, -0.8), J.kneeL to v(0.1, 0, 0), J.kneeR to v(0.1, 0, 0)),
                body = v(dir * 0.2, 0.45, 0), rot = v(0, 0, -dir * PI), ease = Ease.linear),
            Key(0.32, P(J.kneeL to v(0.7, 0, 0), J.kneeR to v(0.7, 0, 0)), body = v(dir * 0.3, -0.05, 0), rot = v(0, 0, -dir * 2 * PI), ease = Ease.out),
        ), blendOut = 0.14)

    val idleNeckRoll = Clip("idleNeckRoll", listOf(
        Key(0.3, P(J.head to v(0.15, 0, 0.45), J.spine to v(0.05, 0.2, 0.05)), body = v(0, 0.02, 0), ease = Ease.inOut),
        Key(0.65, P(J.head to v(0.15, 0, -0.45), J.spine to v(0.05, 0.2, -0.05)), body = v(0, 0.02, 0), ease = Ease.inOut),
        Key(0.95, P(J.head to v(-0.25, 0, 0)), ease = Ease.inOut),
        Key(1.2, P(J.head to v(-0.1, -0.2, 0)), ease = Ease.inOut),
    ), blendOut = 0.35)

    val idleFistPound = Clip("idleFistPound", listOf(
        Key(0.22, P(J.shoulderR to v(-1.2, 0, 0.15), J.elbowR to v(-1.7, 0, 0), J.shoulderL to v(-1.15, 0, -0.1), J.elbowL to v(-1.5, 0, 0), J.spine to v(0.12, 0, 0), J.head to v(0.1, 0, 0)), ease = Ease.inOut),
        Key(0.34, P(J.shoulderR to v(-1.35, 0, 0.1), J.elbowR to v(-1.45, 0, 0), J.spine to v(0.2, 0, 0), J.head to v(0.25, 0, 0)),
            body = v(0, -0.03, 0), ease = Ease.snap),
        Key(0.5, P(J.shoulderR to v(-1.15, 0, 0.2), J.elbowR to v(-1.8, 0, 0), J.head to v(0.05, 0, 0)), ease = Ease.out),
        Key(0.62, P(J.shoulderR to v(-1.35, 0, 0.1), J.elbowR to v(-1.45, 0, 0), J.head to v(0.25, 0, 0)), body = v(0, -0.03, 0), ease = Ease.snap),
        Key(1.05, P(J.spine to v(0.05, 0, 0), J.head to v(-0.1, 0, 0)), ease = Ease.inOut),
    ), blendOut = 0.3)

    val idleShadowBox = Clip("idleShadowBox", listOf(
        Key(0.1, P(J.spine to v(0.15, -0.35, 0), J.shoulderL to v(-1.55, 0, 0.05), J.elbowL to v(-0.1, 0, 0)), body = v(0, -0.02, 0.06), ease = Ease.snap),
        Key(0.22, P(J.spine to v(0.2, 0.5, 0), J.shoulderL to v(-1.0, 0, 0.4), J.elbowL to v(-1.9, 0, 0), J.shoulderR to v(-1.55, 0, -0.05), J.elbowR to v(-0.1, 0, 0)),
            body = v(0, -0.03, 0.08), ease = Ease.snap),
        Key(0.36, P(J.spine to v(0.15, -0.6, 0), J.shoulderR to v(-0.9, 0, -0.4), J.elbowR to v(-1.9, 0, 0), J.shoulderL to v(-1.5, 0, -0.2), J.elbowL to v(-1.4, 0, 0)),
            body = v(0, -0.04, 0.05), ease = Ease.snap),
        Key(0.55, P(J.kneeL to v(1.0, 0, 0), J.kneeR to v(0.95, 0, 0)), body = v(0, -0.06, 0), ease = Ease.inOut),
        Key(0.72, P(J.kneeL to v(0.7, 0, 0), J.kneeR to v(0.65, 0, 0)), body = v(0, 0.04, 0), ease = Ease.inOut),
    ), blendOut = 0.3)

    val idleBeckon = Clip("idleBeckon", listOf(
        Key(0.3, P(J.shoulderL to v(-1.45, 0, 0.1), J.elbowL to v(-0.3, 0, 0), J.head to v(-0.1, 0, 0.15), J.spine to v(-0.05, 0, 0)), ease = Ease.inOut),
        Key(0.5, P(J.elbowL to v(-1.3, 0, 0)), ease = Ease.inOut),
        Key(0.7, P(J.elbowL to v(-0.3, 0, 0)), ease = Ease.inOut),
        Key(0.9, P(J.elbowL to v(-1.3, 0, 0)), ease = Ease.inOut),
        Key(1.3, P(J.elbowL to v(-0.5, 0, 0), J.head to v(-0.15, 0, 0.2)), ease = Ease.inOut),
    ), blendOut = 0.35)

    val idlePowerFlex = Clip("idlePowerFlex", listOf(
        Key(0.25, P(J.spine to v(0.2, 0, 0), J.shoulderL to v(0.25, 0, 0.35), J.elbowL to v(-1.8, 0, 0), J.shoulderR to v(0.25, 0, -0.35), J.elbowR to v(-1.8, 0, 0), J.kneeL to v(1.0, 0, 0), J.kneeR to v(1.0, 0, 0), J.hipL to v(-0.6, 0, 0.2), J.hipR to v(-0.6, 0, -0.2), J.head to v(0.2, 0, 0)),
            body = v(0, -0.12, 0), ease = Ease.inOut),
        Key(0.33, P(J.spine to v(0.24, 0, 0.03)), body = v(0.01, -0.13, 0)),
        Key(0.41, P(J.spine to v(0.24, 0, -0.03)), body = v(-0.01, -0.13, 0)),
        Key(0.49, P(J.spine to v(0.24, 0, 0.03)), body = v(0.01, -0.13, 0)),
        Key(0.75, P(J.spine to v(-0.15, 0, 0), J.head to v(-0.25, 0, 0), J.kneeL to v(0.6, 0, 0), J.kneeR to v(0.6, 0, 0)), body = v(0, 0.02, 0), ease = Ease.snap),
        Key(1.1, P(J.spine to v(-0.05, 0, 0)), ease = Ease.inOut),
    ), blendOut = 0.35)

    val idleHairFlip = Clip("idleHairFlip", listOf(
        Key(0.28, P(J.shoulderR to v(-2.4, 0, -0.6), J.elbowR to v(-1.9, 0, 0), J.head to v(0.2, 0.3, 0.2), J.spine to v(0.05, 0.25, 0)), ease = Ease.inOut),
        Key(0.6, P(J.shoulderR to v(-2.75, 0, -0.95), J.elbowR to v(-1.1, 0, 0), J.head to v(-0.35, -0.3, -0.15), J.spine to v(-0.15, 0.2, 0)),
            rot = v(0, 0.2, 0), ease = Ease.out),
        Key(1.0, P(J.shoulderR to v(-2.6, 0, -0.9), J.head to v(-0.25, -0.25, -0.1)), rot = v(0, 0.2, 0), ease = Ease.inOut),
    ), blendOut = 0.45)

    val idleHandOnHip = Clip("idleHandOnHip", listOf(
        Key(0.3, P(J.shoulderL to v(0.2, 0, 0.6), J.elbowL to v(-1.6, 0, 0), J.spine to v(0, -0.2, 0.12), J.head to v(0, 0.25, -0.1), J.hipL to v(-0.15, 0, 0.12), J.kneeL to v(0.2, 0, 0), J.hipR to v(0.05, 0, -0.05), J.kneeR to v(0.45, 0, 0)),
            body = v(0.05, 0, 0), rot = v(0, 0, -0.08), ease = Ease.inOut),
        Key(0.75, P(J.spine to v(0, -0.2, 0.06)), body = v(-0.03, 0, 0), rot = v(0, 0, 0.06), ease = Ease.inOut),
        Key(1.2, P(J.spine to v(0, -0.2, 0.12)), body = v(0.05, 0, 0), rot = v(0, 0, -0.08), ease = Ease.inOut),
        Key(1.7, P(J.spine to v(0, -0.2, 0.1)), body = v(0.04, 0, 0), rot = v(0, 0, -0.06), ease = Ease.inOut),
    ), blendOut = 0.45)

    val idleStretch = Clip("idleStretch", listOf(
        Key(0.45, P(J.shoulderL to v(-2.9, 0, 0.2), J.elbowL to v(-0.4, 0, 0), J.shoulderR to v(-2.9, 0, -0.2), J.elbowR to v(-0.4, 0, 0), J.spine to v(-0.25, 0, 0), J.head to v(-0.3, 0, 0), J.kneeL to v(0.1, 0, 0), J.kneeR to v(0.1, 0, 0)),
            body = v(0, 0.06, 0), ease = Ease.inOut),
        Key(0.95, P(J.spine to v(-0.2, 0, 0.18), J.head to v(-0.2, 0, 0.15)), body = v(0, 0.06, 0), ease = Ease.inOut),
        Key(1.35, P(J.spine to v(-0.2, 0, -0.1)), body = v(0, 0.05, 0), ease = Ease.inOut),
    ), blendOut = 0.5)

    val idleTwirlPose = Clip("idleTwirlPose", listOf(
        Key(0.15, P(J.kneeL to v(0.6, 0, 0), J.kneeR to v(0.6, 0, 0)), body = v(0, -0.04, 0), ease = Ease.inOut),
        Key(0.55, P(J.shoulderL to v(-0.4, 0, 1.3), J.elbowL to v(-0.3, 0, 0), J.shoulderR to v(-0.4, 0, -1.3), J.elbowR to v(-0.3, 0, 0), J.kneeL to v(0.2, 0, 0), J.kneeR to v(0.4, 0, 0)), body = v(0, 0.05, 0), rot = v(0, 2 * PI, 0), ease = Ease.inOut),
        Key(0.8, P(J.shoulderL to v(0.2, 0, 0.6), J.elbowL to v(-1.6, 0, 0), J.shoulderR to v(-2.3, 0, -0.5), J.elbowR to v(-0.6, 0, 0), J.head to v(0.1, 0.2, 0.15), J.spine to v(0, -0.15, 0.1)), body = v(0.04, 0, 0), rot = v(0, 2 * PI, -0.06), ease = Ease.snap),
        Key(1.5, P(J.shoulderR to v(-2.25, 0, -0.5)), body = v(0.04, 0, 0), rot = v(0, 2 * PI, -0.06), ease = Ease.inOut),
    ), blendOut = 0.45)

    val idleCrossArms = Clip("idleCrossArms", listOf(
        Key(0.3, P(J.shoulderL to v(-1.3, 0, -0.5), J.elbowL to v(-2.0, 0, 0), J.shoulderR to v(-1.2, 0, 0.5), J.elbowR to v(-2.0, 0, 0), J.spine to v(-0.1, 0, 0), J.head to v(-0.1, 0.35, 0)), ease = Ease.inOut),
        Key(1.1, P(J.head to v(-0.15, -0.1, 0.05)), ease = Ease.inOut),
        Key(1.7, P(J.head to v(-0.1, 0, 0)), ease = Ease.inOut),
    ), blendOut = 0.45)

    val victoryBurst = Clip("victoryBurst", listOf(
        Key(0.25, P(J.spine to v(0.35, 0, 0), J.shoulderL to v(0.2, 0, 0.3), J.elbowL to v(-2.0, 0, 0), J.shoulderR to v(0.2, 0, -0.3), J.elbowR to v(-2.0, 0, 0), J.kneeL to v(1.2, 0, 0), J.kneeR to v(1.2, 0, 0), J.hipL to v(-0.7, 0, 0.2), J.hipR to v(-0.7, 0, -0.2), J.head to v(0.3, 0, 0)),
            body = v(0, -0.2, 0), ease = Ease.inOut),
        Key(0.45, P(J.spine to v(-0.3, 0, 0), J.head to v(-0.4, 0, 0), J.shoulderL to v(-0.6, 0, 1.5), J.elbowL to v(-0.3, 0, 0), J.shoulderR to v(-0.6, 0, -1.5), J.elbowR to v(-0.3, 0, 0), J.kneeL to v(0.2, 0, 0), J.kneeR to v(0.2, 0, 0), J.hipL to v(-0.1, 0, 0.3), J.hipR to v(-0.1, 0, -0.3)), body = v(0, 0.12, 0), ease = Ease.snap),
        Key(0.9, P(J.spine to v(-0.25, 0, 0), J.head to v(-0.3, 0, 0)), body = v(0, 0.08, 0), ease = Ease.inOut),
    ), hold = true)

    val victoryCrossArms = Clip("victoryCrossArms", listOf(
        Key(0.3, P(J.shoulderL to v(-1.3, 0, -0.5), J.elbowL to v(-2.0, 0, 0), J.shoulderR to v(-1.2, 0, 0.5), J.elbowR to v(-2.0, 0, 0), J.spine to v(-0.12, 0.2, 0), J.head to v(-0.15, -0.3, 0.1), J.hipL to v(-0.1, 0, 0.15), J.hipR to v(0.05, 0, -0.15)), ease = Ease.inOut),
        Key(0.9, P(J.head to v(-0.2, 0.15, 0.05), J.spine to v(-0.12, 0, 0)), ease = Ease.inOut),
    ), hold = true)

    val victoryPoint = Clip("victoryPoint", listOf(
        Key(0.15, P(J.spine to v(0.1, -0.3, 0), J.shoulderR to v(-0.6, 0, -0.5), J.elbowR to v(-1.8, 0, 0)), ease = Ease.inOut),
        Key(0.32, P(J.spine to v(-0.05, 0.25, 0), J.shoulderR to v(-1.6, 0, -0.1), J.elbowR to v(-0.05, 0, 0), J.shoulderL to v(0.2, 0, 0.6), J.elbowL to v(-1.6, 0, 0), J.head to v(-0.1, -0.15, 0), J.hipL to v(-0.2, 0, 0.12), J.kneeL to v(0.3, 0, 0)),
            body = v(0, 0, 0.06), ease = Ease.snap),
        Key(0.8, P(J.shoulderR to v(-1.58, 0, -0.1)), body = v(0, 0, 0.05), ease = Ease.inOut),
    ), hold = true)

    val victoryTurnAway = Clip("victoryTurnAway", listOf(
        Key(0.35, P(J.shoulderL to v(-0.3, 0, 1.0), J.shoulderR to v(-0.3, 0, -1.0), J.kneeL to v(0.4, 0, 0), J.kneeR to v(0.4, 0, 0)),
            body = v(0, 0.04, 0), rot = v(0, PI * 0.9, 0), ease = Ease.inOut),
        Key(0.6, P(J.spine to v(-0.05, -0.7, 0), J.head to v(-0.05, -0.9, 0), J.shoulderL to v(0.1, 0, 0.2), J.elbowL to v(-0.4, 0, 0), J.shoulderR to v(0.1, 0, -0.15), J.elbowR to v(-0.3, 0, 0)), rot = v(0, PI, 0), ease = Ease.out),
        Key(1.0, P(J.head to v(-0.1, -0.95, 0)), rot = v(0, PI, 0), ease = Ease.inOut),
    ), hold = true)

    val victorySalute = Clip("victorySalute", listOf(
        Key(0.3, P(J.shoulderR to v(-1.2, 0, 0.2), J.elbowR to v(-1.6, 0, 0), J.shoulderL to v(-1.15, 0, -0.15), J.elbowL to v(-1.5, 0, 0), J.hipL to v(0, 0, 0.05), J.hipR to v(0, 0, -0.05), J.kneeL to v(0.05, 0, 0), J.kneeR to v(0.05, 0, 0), J.spine to v(0, 0, 0)), ease = Ease.inOut),
        Key(0.65, P(J.spine to v(0.35, 0, 0), J.head to v(0.25, 0, 0)), ease = Ease.inOut),
        Key(1.05, P(J.spine to v(0.02, 0, 0), J.head to v(-0.05, 0, 0)), ease = Ease.inOut),
    ), hold = true)

    val victorySkyPunch = Clip("victorySkyPunch", listOf(
        Key(0.18, P(J.spine to v(0.4, 0, 0), J.kneeL to v(1.3, 0, 0), J.kneeR to v(1.3, 0, 0), J.hipL to v(-0.8, 0, 0.1), J.hipR to v(-0.8, 0, -0.1), J.shoulderR to v(0.2, 0, -0.3), J.elbowR to v(-1.9, 0, 0)), body = v(0, -0.2, 0), ease = Ease.inOut),
        Key(0.4, P(J.spine to v(-0.25, 0, 0), J.shoulderR to v(-3.0, 0, -0.1), J.elbowR to v(-0.1, 0, 0), J.shoulderL to v(0.2, 0, 0.5), J.elbowL to v(-1.4, 0, 0), J.kneeL to v(1.2, 0, 0), J.kneeR to v(0.2, 0, 0), J.hipL to v(-0.9, 0, 0.1), J.hipR to v(0.1, 0, -0.1), J.head to v(-0.4, 0, 0)),
            body = v(0, 0.6, 0), ease = Ease.snap),
        Key(0.7, P(J.kneeL to v(0.9, 0, 0), J.kneeR to v(0.9, 0, 0), J.hipL to v(-0.5, 0, 0.1), J.hipR to v(-0.5, 0, -0.1)), body = v(0, -0.12, 0), ease = Ease.inQuad),
        Key(1.0, P(J.kneeL to v(0.4, 0, 0), J.kneeR to v(0.3, 0, 0), J.hipL to v(-0.2, 0, 0.1), J.hipR to v(0, 0, -0.1), J.spine to v(-0.15, 0, 0)),
            body = v(0, 0, 0), ease = Ease.out),
    ), hold = true)

    val victoryMeditate = Clip("victoryMeditate", listOf(
        Key(0.5, P(J.hipL to v(-1.5, 0.4, 0.5), J.kneeL to v(2.4, 0, 0), J.hipR to v(-1.5, -0.4, -0.5), J.kneeR to v(2.4, 0, 0), J.shoulderL to v(-0.9, 0, -0.35), J.elbowL to v(-1.6, 0, 0), J.shoulderR to v(-0.9, 0, 0.35), J.elbowR to v(-1.6, 0, 0), J.spine to v(0, 0, 0), J.head to v(0.1, 0, 0)), body = v(0, 0.35, 0), ease = Ease.inOut),
        Key(1.3, P(J.head to v(0.15, 0, 0)), body = v(0, 0.42, 0), ease = Ease.inOut),
    ), hold = true)

    val victoryHairFlip = Clip("victoryHairFlip", listOf(
        Key(0.3, P(J.shoulderR to v(-2.4, 0, -0.6), J.elbowR to v(-1.9, 0, 0), J.head to v(0.2, 0.3, 0.2), J.spine to v(0.05, 0.25, 0)), ease = Ease.inOut),
        Key(0.6, P(J.shoulderR to v(-2.75, 0, -0.95), J.elbowR to v(-1.1, 0, 0), J.head to v(-0.3, -0.3, -0.15), J.spine to v(-0.15, 0.2, 0)), ease = Ease.out),
        Key(1.0, P(J.shoulderR to v(0.2, 0, -0.6), J.elbowR to v(-1.6, 0, 0), J.shoulderL to v(-0.4, 0, 0.3), J.elbowL to v(-0.6, 0, 0), J.head to v(-0.1, -0.2, -0.12), J.spine to v(0, 0.15, -0.1), J.hipR to v(-0.15, 0, -0.12), J.kneeR to v(0.2, 0, 0)),
            body = v(-0.04, 0, 0), rot = v(0, 0, 0.06), ease = Ease.inOut),
    ), hold = true)

    val victoryTwirl = Clip("victoryTwirl", listOf(
        Key(0.15, P(J.kneeL to v(0.6, 0, 0), J.kneeR to v(0.6, 0, 0)), body = v(0, -0.04, 0), ease = Ease.inOut),
        Key(0.6, P(J.shoulderL to v(-0.4, 0, 1.3), J.elbowL to v(-0.3, 0, 0), J.shoulderR to v(-0.4, 0, -1.3), J.elbowR to v(-0.3, 0, 0)),
            body = v(0, 0.06, 0), rot = v(0, 2 * PI, 0), ease = Ease.inOut),
        Key(0.85, P(J.shoulderL to v(0.2, 0, 0.6), J.elbowL to v(-1.6, 0, 0), J.shoulderR to v(-2.6, 0, -0.4), J.elbowR to v(-0.3, 0, 0), J.head to v(-0.1, 0.2, 0.15), J.spine to v(-0.05, -0.15, 0.1), J.hipL to v(-0.3, 0, 0.1), J.kneeL to v(0.5, 0, 0)),
            body = v(0.04, 0, 0), rot = v(0, 2 * PI, -0.05), ease = Ease.snap),
        Key(1.3, P(J.shoulderR to v(-2.55, 0, -0.4)), body = v(0.04, 0, 0), rot = v(0, 2 * PI, -0.05), ease = Ease.inOut),
    ), hold = true)

    val victoryKick = Clip("victoryKick", listOf(
        Key(0.25, P(J.spine to v(-0.3, 0.6, 0.3), J.hipR to v(-2.2, 0, -0.5), J.kneeR to v(0.1, 0, 0), J.shoulderL to v(-0.4, 0, 0.9), J.shoulderR to v(-0.3, 0, -1.0)), body = v(0, 0.06, 0), rot = v(0, -0.6, 0), ease = Ease.snap),
        Key(0.7, P(J.spine to v(-0.3, 0.6, 0.3), J.hipR to v(-2.15, 0, -0.5)), body = v(0, 0.06, 0), rot = v(0, -0.6, 0)),
        Key(1.1, P(J.spine to v(0.05, 0.5, 0), J.hipR to v(0.25, 0, -0.1), J.kneeR to v(0.6, 0, 0), J.hipL to v(-0.35, 0, 0.05), J.kneeL to v(0.45, 0, 0), J.shoulderL to v(-1.5, 0, 0.1), J.elbowL to v(-0.2, 0, 0), J.shoulderR to v(-0.6, 0, -0.3), J.elbowR to v(-1.9, 0, 0)),
            body = v(0, -0.04, 0), rot = v(0, 0, 0), ease = Ease.inOut),
    ), hold = true)

    val hammerFist = Clip("hammerFist", listOf(
        Key(0.07, P(J.spine to v(-0.2, 0.3, 0), J.shoulderR to v(-2.8, 0, -0.3), J.elbowR to v(-1.2, 0, 0), J.shoulderL to v(-1.0, 0, 0.4), J.elbowL to v(-1.8, 0, 0)),
            body = v(0, 0.04, -0.02)),
        Key(0.12, P(J.spine to v(0.45, -0.2, 0), J.shoulderR to v(-1.2, 0, -0.1), J.elbowR to v(-0.3, 0, 0), J.kneeL to v(0.9, 0, 0), J.kneeR to v(0.9, 0, 0), J.head to v(0.2, 0, 0)), body = v(0, -0.12, 0.14), ease = Ease.snap),
        Key(0.2, P(J.spine to v(0.42, -0.2, 0), J.shoulderR to v(-1.15, 0, -0.1)), body = v(0, -0.12, 0.14)),
    ), impact = 0.12, blendOut = 0.18)

    val spinElbow = Clip("spinElbow", listOf(
        Key(0.06, P(J.spine to v(0.1, 0.5, 0), J.shoulderL to v(-1.2, 0, 1.0), J.elbowL to v(-2.3, 0, 0)), rot = v(0, 0.6, 0)),
        Key(0.1, P(J.spine to v(0.15, 0, 0), J.shoulderL to v(-1.3, 0, 0.6)), body = v(0, -0.02, 0.06), rot = v(0, 2.4, 0), ease = Ease.linear),
        Key(0.14, P(J.spine to v(0.2, -0.6, 0), J.shoulderL to v(-1.45, 0, -0.3), J.elbowL to v(-2.4, 0, 0), J.head to v(0, 0.3, 0)),
            body = v(0, -0.04, 0.14), rot = v(0, 2 * PI - 0.25, 0), ease = Ease.snap),
        Key(0.22, P(J.spine to v(0.2, -0.55, 0)), body = v(0, -0.04, 0.14), rot = v(0, 2 * PI - 0.25, 0)),
    ), impact = 0.14, blendOut = 0.18)

    val jumpKnee = Clip("jumpKnee", listOf(
        Key(0.06, P(J.spine to v(0.2, 0, 0), J.kneeL to v(1.1, 0, 0), J.kneeR to v(1.1, 0, 0), J.hipL to v(-0.6, 0, 0.1), J.hipR to v(-0.6, 0, -0.1)),
            body = v(0, -0.12, 0)),
        Key(0.13, P(J.spine to v(0.35, 0, 0), J.hipR to v(-1.9, 0, 0), J.kneeR to v(2.2, 0, 0), J.hipL to v(0.2, 0, 0.05), J.kneeL to v(0.3, 0, 0), J.shoulderL to v(-1.6, 0, 0.3), J.elbowL to v(-1.4, 0, 0), J.shoulderR to v(-1.6, 0, -0.3), J.elbowR to v(-1.4, 0, 0)),
            body = v(0, 0.35, 0.18), ease = Ease.snap),
        Key(0.24, P(J.hipR to v(-1.2, 0, 0), J.kneeR to v(1.4, 0, 0)), body = v(0, 0.05, 0.18), ease = Ease.inQuad),
    ), impact = 0.13, blendOut = 0.2)

    val backKick = Clip("backKick", listOf(
        Key(0.07, P(J.spine to v(0.1, 0, 0), J.kneeR to v(1.2, 0, 0), J.hipR to v(-0.4, 0, 0), J.head to v(0, -0.9, 0)), rot = v(0, 1.6, 0)),
        Key(0.14, P(J.spine to v(0.45, 0, 0), J.hipR to v(1.25, 0, 0), J.kneeR to v(0.05, 0, 0), J.hipL to v(-0.2, 0, 0.05), J.kneeL to v(0.4, 0, 0), J.head to v(0.1, -1.0, 0), J.shoulderL to v(-0.6, 0, 0.6), J.shoulderR to v(-0.6, 0, -0.6)),
            body = v(0, 0.02, 0.1), rot = v(0, PI, 0), ease = Ease.snap),
        Key(0.24, P(J.hipR to v(1.1, 0, 0), J.kneeR to v(0.2, 0, 0)), body = v(0, 0.02, 0.1), rot = v(0, PI, 0)),
    ), impact = 0.14, blendOut = 0.22)

    val lowKick = Clip("lowKick", listOf(
        Key(0.06, P(J.spine to v(0, -0.3, 0), J.hipL to v(-0.4, 0, 0.4), J.kneeL to v(1.2, 0, 0))),
        Key(0.12, P(J.spine to v(-0.1, 0.4, 0.1), J.hipL to v(-0.9, 0, -0.6), J.kneeL to v(0.15, 0, 0), J.shoulderL to v(-0.5, 0, 0.8), J.shoulderR to v(-1.1, 0, -0.3)),
            body = v(0, -0.03, 0.1), rot = v(0, 0.4, 0), ease = Ease.snap),
        Key(0.2, P(J.hipL to v(-0.7, 0, -0.5), J.kneeL to v(0.3, 0, 0)), body = v(0, -0.03, 0.1), rot = v(0, 0.4, 0)),
    ), impact = 0.12, blendOut = 0.18)

}

/** Key poses shared by the move data (guard stances, dash, charge, beam, victory). */
object Poses {
    val dancerStance: Pose = mapOf(J.spine to v(0.05, 0.6, -0.05), J.head to v(0.05, -0.5, 0), J.shoulderL to v(-1.25, 0, 0.15), J.elbowL to v(-0.9, 0, 0), J.shoulderR to v(-0.55, 0, -0.25), J.elbowR to v(-2.0, 0, 0), J.hipL to v(-0.35, 0, 0.05), J.kneeL to v(0.4, 0, 0), J.hipR to v(0.25, 0, -0.1), J.kneeR to v(0.75, 0, 0))

    val stance: Pose = mapOf(J.spine to v(0.1, 0.25, 0), J.head to v(0, -0.2, 0), J.shoulderL to v(-1.0, 0, 0.3), J.elbowL to v(-1.75, 0, 0), J.shoulderR to v(-0.75, 0, -0.35), J.elbowR to v(-1.95, 0, 0), J.hipL to v(-0.5, 0, 0.06), J.kneeL to v(0.85, 0, 0), J.hipR to v(0.2, 0, -0.06), J.kneeR to v(0.7, 0, 0))

    val dash: Pose = mapOf(J.spine to v(0.6, 0, 0), J.head to v(-0.4, 0, 0), J.shoulderL to v(0.9, 0, 0.25), J.elbowL to v(-0.3, 0, 0), J.shoulderR to v(0.9, 0, -0.25), J.elbowR to v(-0.3, 0, 0), J.hipL to v(0.5, 0, 0.05), J.kneeL to v(1.0, 0, 0), J.hipR to v(0.8, 0, -0.05), J.kneeR to v(1.2, 0, 0))

    val charge: Pose = mapOf(J.spine to v(-0.12, 0, 0), J.head to v(0.05, 0, 0), J.shoulderL to v(0.25, 0, 0.42), J.elbowL to v(-1.35, 0, 0), J.shoulderR to v(0.25, 0, -0.42), J.elbowR to v(-1.35, 0, 0), J.hipL to v(-0.35, 0, 0.42), J.kneeL to v(0.75, 0, 0), J.hipR to v(-0.35, 0, -0.42), J.kneeR to v(0.75, 0, 0))

    val beamCharge: Pose = mapOf(J.spine to v(0.05, 0.75, 0), J.head to v(0, -0.6, 0), J.shoulderL to v(0.35, 0, 0.1), J.elbowL to v(-1.5, 0, 0), J.shoulderR to v(0.45, 0, -0.1), J.elbowR to v(-1.4, 0, 0), J.hipL to v(-0.6, 0, 0.15), J.kneeL to v(0.7, 0, 0), J.hipR to v(0.3, 0, -0.15), J.kneeR to v(0.5, 0, 0))

    val beamFire: Pose = mapOf(J.spine to v(-0.05, 0, 0), J.head to v(0, 0, 0), J.shoulderL to v(-1.55, 0, -0.18), J.elbowL to v(-0.05, 0, 0), J.shoulderR to v(-1.55, 0, 0.18), J.elbowR to v(-0.05, 0, 0), J.hipL to v(-0.6, 0, 0.15), J.kneeL to v(0.5, 0, 0), J.hipR to v(0.45, 0, -0.15), J.kneeR to v(0.4, 0, 0))

    val victory: Pose = mapOf(J.spine to v(-0.1, 0.1, 0), J.head to v(-0.15, 0, 0), J.shoulderL to v(0.2, 0, 0.35), J.elbowL to v(-1.9, 0, 0), J.shoulderR to v(-2.95, 0, -0.2), J.elbowR to v(-0.25, 0, 0), J.hipL to v(-0.25, 0, 0.1), J.kneeL to v(0.4, 0, 0), J.hipR to v(0.1, 0, -0.1), J.kneeR to v(0.3, 0, 0))

}
