package moon.action.game.battle

import moon.action.game.math.Color4
import moon.action.game.math.Vec3
import moon.action.game.mesh.Primitives
import moon.action.game.scene.ArenaTheme
import moon.action.game.scene.EmitterShape
import moon.action.game.scene.MatKind
import moon.action.game.scene.Material
import moon.action.game.scene.Node
import moon.action.game.scene.ParticleSettings
import moon.action.game.scene.ParticleSystem
import moon.action.game.scene.Scene
import moon.action.game.scene.Tex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Procedural 3D battle stage: sky dome with stars, moon, ground, rocks, mesas, embers and lights. */
class Arena(themeIndex: Int = 0) {
    val theme: ArenaTheme = ArenaTheme.themes[Math.floorMod(themeIndex, ArenaTheme.themes.size)]
    val scene = Scene()
    val world = Node("world")
    private val rnd = Random(42 + themeIndex)

    init {
        scene.root.add(world)
        scene.background = theme.skyTop
        scene.sunColor = theme.key
        scene.sunIntensity = 1.0
        // Key light from SceneKit euler (-0.9, 0.6, 0): pointing down and toward +z / −x.
        scene.sunDirection = moon.action.game.math.Quat.euler(Vec3(-0.9, 0.6, 0.0)).act(Vec3(0.0, 0.0, -1.0)).normalized()
        scene.ambient = theme.ambient
        scene.fogColor = theme.horizon.darker(0.15)
        buildSky()
        buildGround()
        buildScenery()
        scene.camera.fov = 58.0
        scene.camera.position = Vec3(0.0, 2.2, -6.0)
    }

    private fun buildSky() {
        val sky = VFX.meshNode(Primitives.skyDome(300.0), Material(MatKind.UNLIT, Color4.WHITE, tex = Tex.SKY, doubleSided = true), "sky")
        world.add(sky)
        val moon = VFX.meshNode(Primitives.sphere(9.0, 16, 24), Material(MatKind.UNLIT, theme.moon), "moon")
        moon.position = Vec3(-50.0, 62.0, 95.0)
        world.add(moon)
        val halo = VFX.glowSprite(theme.moon, 70.0)
        halo.opacity = 0.5
        halo.position = moon.position
        world.add(halo)
    }

    private fun buildGround() {
        val g = VFX.meshNode(Primitives.disc(160.0, 40.0), Material(MatKind.TOON, Color4.WHITE, tex = Tex.GROUND, rim = false), "ground")
        world.add(g)
        val ring = VFX.meshNode(Primitives.torus(13.0, 0.05, 96, 6), Material.energy(theme.horizon.lighter(0.4), 0.25))
        ring.position = Vec3(0.0, 0.02, 0.0)
        world.add(ring)
    }

    private fun part(mesh: moon.action.game.mesh.MeshData, color: Color4, outline: Double): Node {
        val n = VFX.meshNode(mesh, Material.toon(color, rim = false))
        if (outline > 0) {
            val mn = mesh.boundsMin(); val mx = mesh.boundsMax()
            fun s(d: Double) = if (d > 1e-4) 1 + 2 * outline / d else 1.0
            val hull = VFX.meshNode(mesh, Material(MatKind.OUTLINE, Color4.white(0.04)))
            hull.scale = Vec3(s(mx.x - mn.x), s(mx.y - mn.y), s(mx.z - mn.z))
            n.add(hull)
        }
        return n
    }

    private fun buildScenery() {
        val rock = theme.rock
        repeat(70) {
            val a = rnd.nextDouble() * 2 * PI
            val r = 15 + rnd.nextDouble() * 45
            val s = 0.4 + rnd.nextDouble() * 1.8
            val mesh = if (rnd.nextBoolean()) Primitives.box(s, s * (0.5 + rnd.nextDouble() * 0.7), s)
            else Primitives.pyramid(s * 1.4, s * (0.8 + rnd.nextDouble()), s * 1.2)
            val n = part(mesh, rock.lighter(rnd.nextDouble() * 0.15), 0.03)
            n.position = Vec3(cos(a) * r, 0.0, sin(a) * r)
            n.setEuler(Vec3(rnd.nextDouble() * 0.4 - 0.2, rnd.nextDouble() * 6, rnd.nextDouble() * 0.4 - 0.2))
            world.add(n)
        }
        for (i in 0 until 26) {
            val a = i / 26.0 * 2 * PI + rnd.nextDouble() * 0.2 - 0.1
            val r = 70 + rnd.nextDouble() * 50
            val h = 8 + rnd.nextDouble() * 22
            val w = 6 + rnd.nextDouble() * 10
            val mesh = if (rnd.nextDouble() < 0.6) Primitives.cylinder(w, w, h, 20) else Primitives.cylinder(w, w * 0.35, h, 20)
            val n = part(mesh, theme.mesa, 0.2)
            n.position = Vec3(cos(a) * r, h / 2 - 0.5, sin(a) * r)
            world.add(n)
            if (rnd.nextBoolean()) {
                val cap = part(Primitives.cylinder(w * 1.08, w * 1.08, 1.2, 20), theme.mesa.lighter(0.12), 0.1)
                cap.position = Vec3(cos(a) * r, h - 0.6, sin(a) * r)
                world.add(cap)
            }
        }
        // Floating embers
        if (ParticleSettings.enabled) {
            val embers = ParticleSystem(Tex.GLOW, birthRate = 25.0, life = 6.0, velocity = 0.5, direction = Vec3.UP, spread = 40.0, size = 0.08,
                baseColor = theme.horizon.lighter(0.5), shape = EmitterShape.BOX_VOLUME, shapeRadius = 20.0, shapeHeight = 1.0, shapeDepth = 20.0)
            val n = VFX.particlesNode(embers)
            n.position = Vec3(0.0, 0.5, 0.0)
            world.add(n)
        }
    }
}
