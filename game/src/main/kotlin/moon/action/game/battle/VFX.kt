package moon.action.game.battle

import moon.action.game.math.Color4
import moon.action.game.math.Quat
import moon.action.game.math.Vec3
import moon.action.game.mesh.Primitives
import moon.action.game.scene.Actions
import moon.action.game.scene.Billboard
import moon.action.game.scene.EmitterShape
import moon.action.game.scene.MatKind
import moon.action.game.scene.Material
import moon.action.game.scene.Node
import moon.action.game.scene.ParticleSettings
import moon.action.game.scene.ParticleSystem
import moon.action.game.scene.Ramp
import moon.action.game.scene.Renderable
import moon.action.game.scene.Tex
import kotlin.math.PI
import kotlin.math.sin

/** Anime-style visual effects built from procedural textures + particles (port of the iOS VFX). */
object VFX {
    val particlesEnabled: Boolean get() = ParticleSettings.enabled

    fun meshNode(mesh: moon.action.game.mesh.MeshData, mat: Material, name: String = ""): Node =
        Node(name).also { it.renderable = Renderable.Mesh(mesh, mapOf(0 to mat)) }

    /** Camera-facing textured quad. `intensity` brightens additive sprites (bloom). */
    fun billboard(tex: Tex, color: Color4, size: Double, additive: Boolean = true, intensity: Double = 2.0): Node {
        val k = if (additive) minOf(2.5, intensity) / 1.5 else 1.0
        val c = Color4(color.r * k, color.g * k, color.b * k, color.a)
        val n = meshNode(Primitives.plane(size, size), Material(if (additive) MatKind.ADD else MatKind.ALPHA, c, tex = tex))
        n.billboard = Billboard.FULL
        return n
    }

    fun glowSprite(color: Color4, size: Double) = billboard(Tex.GLOW, color, size, intensity = 1.5)

    private fun spawn(n: Node, at: Vec3, parent: Node, life: Double) {
        n.position = at
        parent.add(n)
        n.run(Actions.sequence(Actions.wait(life), Actions.remove()))
    }

    fun particlesNode(ps: ParticleSystem): Node = Node("ps").also { it.renderable = Renderable.Particles(ps) }

    fun emitter(ps: ParticleSystem, at: Vec3, parent: Node, life: Double = 1.5) {
        if (!particlesEnabled) return
        spawn(particlesNode(ps), at, parent, life)
    }

    // MARK: Particle systems

    fun sparks(color: Color4, count: Double, speed: Double, size: Double = 0.1, life: Double = 0.3, dir: Vec3 = Vec3.UP, spread: Double = 180.0) =
        ParticleSystem(Tex.SPARK, birthRate = count / 0.04, emissionDuration = 0.04, life = life, lifeVariation = life * 0.4, velocity = speed,
            velocityVariation = speed * 0.6, direction = dir, spread = spread, size = size, sizeVariation = size * 0.5, stretch = 0.035, damping = 2.5,
            colorRamp = Ramp.colors(Color4.WHITE, color.lighter(0.3), color, times = listOf(0.0, 0.35, 1.0)),
            opacityRamp = Ramp.numbers(1.0, 1.0, 0.0, times = listOf(0.0, 0.6, 1.0)))

    /** Power-up aura: thin bright streaks rising fast along the body. */
    fun auraSystem(color: Color4) = ParticleSystem(Tex.SPARK, birthRate = 0.0, life = 0.32, lifeVariation = 0.1, velocity = 3.4, velocityVariation = 1.2,
        direction = Vec3.UP, spread = 5.0, size = 0.06, sizeVariation = 0.02, stretch = 0.1, acceleration = Vec3(0.0, 4.0, 0.0),
        shape = EmitterShape.CYLINDER_SURFACE, shapeRadius = 0.4, shapeHeight = 1.4,
        colorRamp = Ramp.colors(Color4.WHITE, color.lighter(0.3), color, times = listOf(0.0, 0.3, 1.0)),
        opacityRamp = Ramp.numbers(0.0, 0.85, 0.0, times = listOf(0.0, 0.25, 1.0)), sizeRamp = Ramp.numbers(1.0, 0.5), local = true)

    fun chargeSparks(color: Color4) = ParticleSystem(Tex.SPARK, birthRate = 0.0, life = 0.35, velocity = -3.2, shape = EmitterShape.SPHERE_SURFACE,
        shapeRadius = 1.3, alongNormal = true, size = 0.08, stretch = 0.05, colorRamp = Ramp.colors(color, Color4.WHITE),
        opacityRamp = Ramp.numbers(0.0, 1.0, 0.8, times = listOf(0.0, 0.3, 1.0)), local = true)

    // MARK: Effects

    /** Hit spark: small white core and short sparks along the hit; heavy adds a ring. */
    fun impact(at: Vec3, color: Color4, heavy: Boolean, parent: Node, dir: Vec3? = null, scale: Double = 1.0) {
        if (dir != null) directional(at, dir, color, heavy, parent, scale)
        val core = billboard(Tex.GLOW, Color4.WHITE, (if (heavy) 0.55 else 0.35) * scale, intensity = 1.2)
        core.run(Actions.group(Actions.scaleTo(1.3, 0.07), Actions.fadeOut(0.07)))
        spawn(core, at, parent, 0.12)
        if (heavy) {
            val ring = billboard(Tex.RING, color.lighter(0.3), 0.5 * scale, intensity = 1.2)
            ring.scale = Vec3.repeating(0.4)
            ring.run(Actions.group(Actions.scaleTo(1.6, 0.14), Actions.fadeOut(0.14)))
            spawn(ring, at, parent, 0.2)
        }
        if (dir == null) emitter(sparks(color, if (heavy) 18.0 else 8.0, if (heavy) 9.0 else 6.0, (if (heavy) 0.07 else 0.05) * scale, 0.14), at, parent, 0.4)
    }

    fun directional(at: Vec3, dir: Vec3, color: Color4, heavy: Boolean, parent: Node, scale: Double = 1.0) {
        val s = ParticleSystem(Tex.SPARK, birthRate = if (heavy) 500.0 else 220.0, emissionDuration = 0.03, life = if (heavy) 0.14 else 0.1,
            lifeVariation = 0.06, velocity = if (heavy) 18.0 else 12.0, velocityVariation = 6.0, direction = dir.normalized(),
            spread = if (heavy) 32.0 else 24.0, size = (if (heavy) 0.09 else 0.06) * scale, stretch = 0.07,
            colorRamp = Ramp.colors(Color4.WHITE, color.lighter(0.4), color, times = listOf(0.0, 0.35, 1.0)), opacityRamp = Ramp.numbers(1.0, 0.0))
        emitter(s, at, parent, 0.5)
    }

    fun muzzle(at: Vec3, color: Color4, size: Double, parent: Node) {
        val core = billboard(Tex.GLOW, color.lighter(0.5), size * 0.6, intensity = 1.1)
        core.run(Actions.group(Actions.scaleTo(1.3, 0.07), Actions.fadeOut(0.07)))
        spawn(core, at, parent, 0.12)
    }

    /** Energy ball for blasts: white core, coloured corona and a glowing trail. */
    fun projectile(color: Color4, radius: Double): Node {
        val n = Node("shot")
        n.add(meshNode(Primitives.sphere(radius * 0.5, 10, 14), Material(MatKind.UNLIT, Color4.WHITE)))
        n.add(billboard(Tex.GLOW, color, radius * 2.2, intensity = 1.0))
        if (particlesEnabled) {
            n.add(particlesNode(ParticleSystem(Tex.GLOW, birthRate = 70.0, life = 0.22, velocity = 0.0, size = radius * 2.2,
                shape = EmitterShape.SPHERE_VOLUME, shapeRadius = radius * 0.3,
                colorRamp = Ramp.colors(Color4.WHITE, color, color.darker(0.3), times = listOf(0.0, 0.3, 1.0)),
                sizeRamp = Ramp.numbers(1.0, 0.1), opacityRamp = Ramp.numbers(0.9, 0.0))))
        }
        return n
    }

    fun beamMaterial(color: Color4, intensity: Double): Material {
        val k = intensity / 2
        return Material(MatKind.BEAM, Color4(color.r * k, color.g * k, color.b * k))
    }

    /** Layered energy beam pointing along +Y of the returned holder (length `length`). */
    fun beam(color: Color4, radius: Double, length: Double): Node {
        val holder = Node("beam")
        fun layer(r: Double, c: Color4, i: Double): Node {
            val n = meshNode(Primitives.cylinder(r, r, 1.0, 24, caps = false), beamMaterial(c, i))
            n.scale = Vec3(1.0, length, 1.0)
            n.position = Vec3(0.0, length / 2, 0.0)
            holder.add(n)
            return n
        }
        val outer = layer(radius * 1.25, color, 2.0)
        layer(radius * 0.75, color.lighter(0.5), 2.5)
        layer(radius * 0.32, Color4.WHITE, 4.0)
        outer.run(Actions.forever {
            Actions.sequence(Actions.custom(0.04) { n, t -> n.scale = Vec3(1 + 0.1 * t, length, 1 + 0.1 * t) },
                Actions.custom(0.04) { n, t -> n.scale = Vec3(1.1 - 0.16 * t, length, 1.1 - 0.16 * t) })
        })
        if (particlesEnabled) {
            val swirl = particlesNode(ParticleSystem(Tex.SPARK, birthRate = 260.0, life = 0.3, velocity = 14.0, direction = Vec3.UP, spread = 8.0,
                size = radius * 0.35, stretch = 0.08, shape = EmitterShape.CYLINDER_SURFACE, shapeRadius = radius * 1.3, shapeHeight = length * 0.4,
                colorRamp = Ramp.colors(Color4.WHITE, color), opacityRamp = Ramp.numbers(1.0, 0.0)))
            swirl.position = Vec3(0.0, length * 0.2, 0.0)
            holder.add(swirl)
        }
        val flare = billboard(Tex.STARBURST, color.lighter(0.4), radius * 6, intensity = 3.0)
        flare.run(Actions.forever { Actions.sequence(Actions.scaleTo(1.15, 0.05), Actions.scaleTo(0.9, 0.05)) })
        holder.add(flare)
        return holder
    }

    /** Particles converging into the hand while charging a beam. */
    fun chargeIn(color: Color4, radius: Double): Node {
        val n = Node("chargeIn")
        if (particlesEnabled) {
            n.add(particlesNode(ParticleSystem(Tex.SPARK, birthRate = 140.0, life = 0.3, velocity = -radius * 3.2, shape = EmitterShape.SPHERE_SURFACE,
                shapeRadius = radius, alongNormal = true, size = 0.09, stretch = 0.06, colorRamp = Ramp.colors(color, Color4.WHITE),
                opacityRamp = Ramp.numbers(0.0, 1.0, times = listOf(0.0, 0.4)), local = true)))
        }
        n.add(billboard(Tex.GLOW, color.lighter(0.3), 0.5, intensity = 3.0).also { it.name = "orb" })
        return n
    }

    /** Big explosion: flash, fireball, smoke, ground shockwave, sparks and dust. */
    fun explosion(at: Vec3, color: Color4, parent: Node) {
        val flash = billboard(Tex.GLOW, Color4.WHITE, 1.6, intensity = 1.2)
        flash.run(Actions.group(Actions.scaleTo(1.4, 0.1), Actions.fadeOut(0.1)))
        spawn(flash, at, parent, 0.16)
        emitter(ParticleSystem(Tex.SMOKE, birthRate = 600.0, emissionDuration = 0.08, life = 0.8, lifeVariation = 0.3, velocity = 5.0,
            velocityVariation = 3.0, spread = 180.0, size = 0.7, sizeVariation = 0.3, angleVariation = 180.0, angularVelocityVariation = 90.0, damping = 3.0,
            colorRamp = Ramp.colors(Color4.hex(0xFFE7A0), color, color.darker(0.6), times = listOf(0.0, 0.35, 1.0)),
            sizeRamp = Ramp.numbers(0.4, 1.3, 1.6, times = listOf(0.0, 0.5, 1.0)), opacityRamp = Ramp.numbers(0.75, 0.5, 0.0, times = listOf(0.0, 0.4, 1.0))),
            at, parent, 1.5)
        emitter(ParticleSystem(Tex.SMOKE, birthRate = 300.0, emissionDuration = 0.12, life = 1.6, velocity = 2.5, velocityVariation = 1.5, spread = 90.0,
            direction = Vec3.UP, size = 1.4, sizeVariation = 0.6, angleVariation = 180.0, damping = 1.5, additive = false, baseColor = Color4.white(0.15),
            opacityRamp = Ramp.numbers(0.0, 0.55, 0.0, times = listOf(0.0, 0.2, 1.0)), sizeRamp = Ramp.numbers(0.6, 2.2)), at, parent, 2.2)
        val shock = meshNode(Primitives.plane(2.0, 2.0), Material(MatKind.ADD, color.lighter(0.3), tex = Tex.RING))
        shock.setEuler(Vec3(-PI / 2, 0.0, 0.0))
        shock.run(Actions.group(Actions.scaleTo(5.0, 0.4), Actions.fadeOut(0.4)))
        spawn(shock, Vec3(at.x, 0.06, at.z), parent, 0.6)
        emitter(sparks(color, 30.0, 12.0, 0.09, 0.3), at, parent)
        dust(Vec3(at.x, 0.1, at.z), 2.2, parent)
    }

    /** Swing smear: a crescent arc flashed in front of the striker on the impact frame. */
    fun swingArc(at: Vec3, forward: Vec3, color: Color4, size: Double, roll: Double, parent: Node) {
        val n = meshNode(Primitives.plane(size, size), Material(MatKind.ADD, color.lighter(0.5), tex = Tex.CRESCENT))
        var f = forward.copy(y = 0.0)
        f = if (f.length > 1e-3) f.normalized() else Vec3(0.0, 0.0, 1.0)
        n.orientation = Quat.between(Vec3(0.0, 0.0, 1.0), Vec3(f.z, 0.0, -f.x).normalized()) * Quat.axisAngle(Vec3(0.0, 0.0, 1.0), roll)
        n.run(Actions.group(Actions.scaleTo(1.25, 0.14), Actions.fadeOut(0.14)))
        spawn(n, at, parent, 0.16)
    }

    /** Power-up: vertical light pillar + rising sparks. */
    fun pillar(base: Vec3, color: Color4, parent: Node) {
        val cyl = meshNode(Primitives.cylinder(0.55, 0.55, 3.2, 24, caps = false), Material(MatKind.RIM, color.lighter(0.3)))
        cyl.scale = Vec3(0.4, 0.05, 0.4)
        cyl.run(Actions.sequence(Actions.custom(0.18) { n, x -> n.scale = Vec3(0.4 + 0.7 * x, maxOf(0.05, x), 0.4 + 0.7 * x) }, Actions.wait(0.25),
            Actions.group(Actions.fadeOut(0.3), Actions.scaleTo(1.4, 0.3))))
        spawn(cyl, base + Vec3(0.0, 1.6, 0.0), parent, 0.8)
        emitter(sparks(color.lighter(0.4), 40.0, 6.0, 0.08, 0.5, dir = Vec3.UP, spread = 25.0), base + Vec3(0.0, 0.2, 0.0), parent)
    }

    /** Forward dash: white cone shock wave behind the feet plus a short trail. */
    fun dashBurst(base: Vec3, forward: Vec3, color: Color4, parent: Node) {
        var back = (-forward).copy(y = 0.0)
        back = if (back.length > 1e-3) back.normalized() else Vec3(0.0, 0.0, -1.0)
        val cone = meshNode(Primitives.cylinder(0.45, 0.05, 0.9, 20, caps = false), Material.energy(Color4.WHITE, 0.55))
        cone.orientation = Quat.between(Vec3.UP, back)
        cone.position = base + Vec3(0.0, 0.35, 0.0) + back * 0.5
        parent.add(cone)
        cone.run(Actions.sequence(Actions.group(Actions.scaleTo(1.6, 0.25), Actions.fadeOut(0.25)), Actions.remove()))
        emitter(sparks(color.lighter(0.5), 18.0, 5.0, 0.06, 0.3, dir = Vec3(back.x, 0.15, back.z), spread = 20.0), base + Vec3(0.0, 0.5, 0.0), parent)
        dust(base + Vec3(0.0, 0.1, 0.0), 0.6, parent)
    }

    /** Ground dust puff (dashes, knockdowns, landings). */
    fun dust(at: Vec3, scale: Double = 1.0, parent: Node) {
        emitter(ParticleSystem(Tex.SMOKE, birthRate = 260 * scale, emissionDuration = 0.06, life = 0.7, velocity = 2.2 * scale, velocityVariation = 1.0,
            direction = Vec3.UP, spread = 85.0, size = 0.45 * scale, angleVariation = 180.0, damping = 3.0, additive = false, baseColor = Color4.white(0.85),
            opacityRamp = Ramp.numbers(0.5, 0.0), sizeRamp = Ramp.numbers(0.6, 1.6)), at, parent)
    }

    /** Teleport: vertical light streak + sparks. */
    fun vanish(base: Vec3, height: Double, color: Color4, parent: Node) {
        val s = meshNode(Primitives.plane(0.5, height * 1.4), Material(MatKind.ADD, color.lighter(0.4), tex = Tex.STREAK))
        s.billboard = Billboard.Y_AXIS
        s.run(Actions.group(Actions.scaleXTo(0.05, 0.22), Actions.fadeOut(0.22)))
        spawn(s, base + Vec3(0.0, height * 0.55, 0.0), parent, 0.3)
        emitter(sparks(color, 14.0, 4.0, 0.07, 0.25), base + Vec3(0.0, height * 0.5, 0.0), parent)
    }

    /** Torus ring that grows and fades (ground shocks, vanish vortex, clash rings). */
    fun ring(at: Vec3, radius: Double, pipe: Double, color: Color4, alpha: Double, to: Double, duration: Double, parent: Node,
             orientation: Quat = Quat.IDENTITY, spin: Double = 0.0) {
        val ring = meshNode(Primitives.torus(radius, pipe, 40, 8), Material.energy(color, alpha))
        ring.position = at
        ring.orientation = orientation
        parent.add(ring)
        val acts = mutableListOf(Actions.scaleTo(to, duration), Actions.fadeOut(duration))
        if (spin != 0.0) acts += Actions.rotateBy(Vec3.UP, spin, duration)
        ring.run(Actions.sequence(Actions.group(*acts.toTypedArray()), Actions.remove()))
    }

    @Suppress("unused")
    private fun s(x: Double) = sin(x)
}
