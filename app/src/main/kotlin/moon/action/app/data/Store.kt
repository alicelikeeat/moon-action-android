package moon.action.app.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.serialization.builtins.ListSerializer
import moon.action.core.CustomFighterSpec
import moon.action.core.Difficulty
import moon.action.core.FighterLoadout
import moon.action.core.FighterRoster
import moon.action.core.UserSaveData
import moon.action.game.CoreVisuals
import moon.action.game.Lang
import moon.action.game.anim.FightStyle
import moon.action.game.anim.MoveSets
import moon.action.game.anim.Signatures
import moon.action.game.battle.CameraSettings
import moon.action.game.battle.ModelSource
import moon.action.game.scene.ParticleSettings
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

/** App-wide persistent state: progression save, settings, player-created fighters, imported models. */
object Store {
    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences
    lateinit var save: UserSaveData; private set

    /** Bumped on every change (Compose reads it to recompose). */
    val version = mutableIntStateOf(0)
    fun touch() { version.intValue++ }

    var customSpecs: List<CustomFighterSpec> = emptyList(); private set
    /** Character-creator looks of custom fighters (absent = use the look template). */
    var customLooks: Map<String, moon.action.game.LookSpec> = emptyMap(); private set

    var soundOn: Boolean
        get() = prefs.getBoolean("sound", true)
        set(v) { prefs.edit().putBoolean("sound", v).apply(); touch() }
    var hapticsOn: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(v) { prefs.edit().putBoolean("haptics", v).apply(); touch() }
    var particlesOn: Boolean
        get() = prefs.getBoolean("particles", true)
        set(v) { prefs.edit().putBoolean("particles", v).apply(); ParticleSettings.enabled = v; touch() }

    val difficulty: Difficulty get() = Difficulty.of(save.difficulty)

    private val saveFile get() = File(appContext.filesDir, "UserSaveData.json")
    private val customFile get() = File(appContext.filesDir, "CustomFighters.json")
    private val looksFile get() = File(appContext.filesDir, "CustomLooks.json")
    private val looksSerializer = kotlinx.serialization.builtins.MapSerializer(kotlinx.serialization.serializer<String>(),
        moon.action.game.LookSpec.serializer())

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("moonaction", Context.MODE_PRIVATE)
        Lang.systemZH = Locale.getDefault().language.startsWith("zh")
        Lang.setting = prefs.getString("lang", "auto") ?: "auto"
        ParticleSettings.enabled = particlesOn
        CameraSettings.distance = prefs.getFloat("cam.distance", 1f).toDouble()
        CameraSettings.height = prefs.getFloat("cam.height", 1f).toDouble()
        CameraSettings.side = prefs.getFloat("cam.side", 0f).toDouble()
        CameraSettings.fov = prefs.getFloat("cam.fov", 48f).toDouble()
        CameraSettings.shake = prefs.getBoolean("cam.shake", true)
        CameraSettings.onChange = { saveCamera() }
        customSpecs = try {
            if (customFile.exists()) UserSaveData.json.decodeFromString(ListSerializer(CustomFighterSpec.serializer()), customFile.readText()) else emptyList()
        } catch (_: Exception) { emptyList() }
        customLooks = try { if (looksFile.exists()) UserSaveData.json.decodeFromString(looksSerializer, looksFile.readText()) else emptyMap() }
        catch (_: Exception) { emptyMap() }
        applyCustom()
        save = try { if (saveFile.exists()) UserSaveData.decode(saveFile.readText()) else UserSaveData.newGame(System.nanoTime()) }
        catch (_: Exception) { UserSaveData.newGame(System.nanoTime()) }
        for (f in FighterRoster.everyone) if (save.fighters[f.id] == null) save.fighters[f.id] = UserSaveData.FighterProgress()
        persist()
        ModelSource.resolve = Models::resolve
        ModelSource.settings = Models::settings
    }

    fun saveCamera() {
        prefs.edit().putFloat("cam.distance", CameraSettings.distance.toFloat()).putFloat("cam.height", CameraSettings.height.toFloat())
            .putFloat("cam.side", CameraSettings.side.toFloat()).putFloat("cam.fov", CameraSettings.fov.toFloat())
            .putBoolean("cam.shake", CameraSettings.shake).apply()
    }

    fun toggleLanguage() {
        Lang.toggle()
        prefs.edit().putString("lang", Lang.setting).apply()
        touch()
    }

    /** Mutate the save and persist. */
    fun edit(f: UserSaveData.() -> Unit) {
        save.f()
        persist()
    }

    fun persist() {
        try { saveFile.writeText(save.encoded()) } catch (_: Exception) {}
        touch()
    }

    fun enemyLoadouts(): List<FighterLoadout> = UserSaveData.stageEnemies(save.stage)

    // MARK: Custom fighters

    fun spec(id: String) = customSpecs.firstOrNull { it.id == id }

    fun saveSpec(s: CustomFighterSpec, look: moon.action.game.LookSpec?) {
        customLooks = if (look == null) customLooks - s.id else customLooks + (s.id to look)
        try { looksFile.writeText(UserSaveData.json.encodeToString(looksSerializer, customLooks)) } catch (_: Exception) {}
        saveSpec(s)
    }

    fun saveSpec(s: CustomFighterSpec) {
        val list = customSpecs.toMutableList()
        val i = list.indexOfFirst { it.id == s.id }
        if (i >= 0) list[i] = s else list += s
        customSpecs = list
        persistCustom()
        applyCustom()
        if (save.fighters[s.id] == null) save.fighters[s.id] = UserSaveData.FighterProgress()
        persist()
    }

    fun deleteSpec(id: String) {
        customSpecs = customSpecs.filter { it.id != id }
        Models.remove(id)
        persistCustom()
        applyCustom()
        save.team.removeAll { it == id }
        save.fighters.remove(id)
        persist()
    }

    private fun persistCustom() {
        try { customFile.writeText(UserSaveData.json.encodeToString(ListSerializer(CustomFighterSpec.serializer()), customSpecs)) } catch (_: Exception) {}
    }

    private fun applyCustom() {
        FighterRoster.registerCustom(customSpecs)
        CoreVisuals.aliases = customSpecs.associate { it.id to it.lookTemplate }
        CoreVisuals.lookOverrides = customLooks.filterKeys { k -> customSpecs.any { it.id == k } }.mapValues { it.value.toLook() }
        MoveSets.customStyles = customSpecs.mapNotNull { s -> FightStyle.byKey(s.moveStyle)?.let { s.id to it } }.toMap()
        MoveSets.customVictories = customSpecs.mapNotNull { s -> s.victory?.let { s.id to it } }.toMap()
        Signatures.clear()
        touch()
    }

    // MARK: Imported models

    /** Finds and imports 3D character models (.glb / .gltf / .fbx, or a .zip with the model and its textures). */
    object Models {
        val extensions = listOf("glb", "gltf", "fbx")
        private val bundled = setOf("aria", "luna")

        val dir: File get() = File(appContext.filesDir, "models").also { it.mkdirs() }

        private var disabled: Set<String>
            get() = prefs.getStringSet("bundledOff", emptySet()) ?: emptySet()
            set(v) { prefs.edit().putStringSet("bundledOff", v).apply() }

        private fun lookup(id: String): String? {
            for (ext in extensions) File(dir, "$id.$ext").takeIf { it.exists() }?.let { return it.path }
            modelInFolder(File(dir, id))?.let { return it.path }
            if (id in disabled) return null
            if (id in bundled) return "asset:models/$id.glb"
            return null
        }

        /** Model for a fighter / visual id: its own import, else (custom fighters) the look template's model. */
        fun resolve(id: String): String? {
            // A fully customised look draws the procedural fighter unless it has its own model.
            if (CoreVisuals.lookOverrides.containsKey(id)) return lookup(id)
            val alias = CoreVisuals.aliases[id]
            return lookup(id) ?: alias?.let { lookup(it) }
        }

        fun ownPath(id: String): String? = lookup(id)
        fun hasModel(id: String) = resolve(id) != null
        fun hasBundled(id: String) = id in bundled
        fun isUserImported(id: String) = lookup(id)?.startsWith(dir.path) == true

        fun setBundled(id: String, enabled: Boolean) {
            disabled = if (enabled) disabled - id else disabled + id
            touch()
        }

        /** Remove whatever model this fighter shows now: the player's import, or (if none) the shipped one. */
        fun removeAny(id: String) {
            if (isUserImported(id)) remove(id) else if (hasBundled(id)) setBundled(id, false)
        }

        fun remove(id: String) {
            for (ext in extensions) File(dir, "$id.$ext").delete()
            File(dir, id).deleteRecursively()
            touch()
        }

        fun settings(id: String): Map<String, Double> {
            val f = File(dir, "$id.json")
            if (!f.exists()) return emptyMap()
            return try {
                val o = JSONObject(f.readText())
                o.keys().asSequence().associateWith { o.getDouble(it) }
            } catch (_: Exception) { emptyMap() }
        }

        /** Preferred model file inside an unpacked folder (searched recursively). */
        fun modelInFolder(d: File): File? {
            if (!d.exists()) return null
            val files = d.walkTopDown().filter { it.isFile && !it.path.contains("__MACOSX") }.toList()
            for (ext in listOf("glb", "gltf", "fbx")) files.firstOrNull { it.extension.lowercase() == ext }?.let { return it }
            return null
        }

        private fun displayName(context: Context, uri: Uri): String {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: "model"
            }
            return uri.lastPathSegment ?: "model"
        }

        /** Import a picked file for fighter `id`. Throws with a readable message on failure. */
        fun import(context: Context, uri: Uri, id: String) {
            val name = displayName(context, uri)
            val ext = name.substringAfterLast('.', "").lowercase()
            val input = context.contentResolver.openInputStream(uri) ?: error(Lang.t("无法读取文件", "Cannot read the file"))
            if (ext == "zip") {
                // Tripo & co. ship FBX / glTF as a zip (model + textures): unpack into models/<id>/ so textures resolve.
                val tmp = File(context.cacheDir, "zip-${System.nanoTime()}")
                tmp.mkdirs()
                ZipInputStream(input.buffered()).use { z ->
                    while (true) {
                        val e = z.nextEntry ?: break
                        val out = File(tmp, e.name)
                        if (!out.canonicalPath.startsWith(tmp.canonicalPath)) continue
                        if (e.isDirectory) out.mkdirs() else {
                            out.parentFile?.mkdirs()
                            out.outputStream().use { z.copyTo(it) }
                        }
                    }
                }
                if (modelInFolder(tmp) == null) {
                    tmp.deleteRecursively()
                    error(Lang.t("zip 里没有找到模型文件（.fbx / .glb / .gltf）", "No model file (.fbx / .glb / .gltf) in the zip"))
                }
                remove(id)
                val dst = File(dir, id)
                if (!tmp.renameTo(dst)) { tmp.copyRecursively(dst, true); tmp.deleteRecursively() }
                touch()
                return
            }
            if (ext !in extensions) error(Lang.t("不支持的文件类型 .$ext", "Unsupported file type .$ext"))
            remove(id)
            input.use { i -> File(dir, "$id.$ext").outputStream().use { i.copyTo(it) } }
            touch()
        }
    }
}
