package moon.action.game.anim

import moon.action.game.SpeedClass
import moon.action.game.VisualDef

/** Synthesized sound effects (see audio/Synth.kt). */
enum class SFX { HIT, HEAVY, BLAST, BEAM, DODGE, CARD, KO, CHARGE, UI, EXPLODE, ULTIMATE, WHOOSH, CRACK, THUD, SLAP, ZAP, BOOM }

/** Move library shared by every fighter (procedural and imported models). */
object Moves {
    val M = MoveData

    /** Combo string used by strike cards; the last hit is a finisher/launcher. */
    val string: List<Clip> get() = listOf(M.jab, M.cross, M.hook, M.knee, M.roundhouse, M.cross, M.hook, M.spinKick)
    val finishers: List<Clip> get() = listOf(M.uppercut, M.smash, M.flyingKick)
    val basicString: List<Clip> get() = listOf(M.jab, M.cross)

    fun hold(pose: Pose, duration: Double) = Clip("pose", listOf(Key(maxOf(0.01, duration), pose, ease = Ease.inOut)), hold = true)

    val victoryFist: Clip get() = M.victory

    data class Victory(val id: String, val zh: String, val en: String, val clip: Clip)

    val victories: List<Victory> by lazy {
        listOf(
            Victory("fist", "举拳", "Fist raise", victoryFist), Victory("burst", "气爆", "Ki burst", M.victoryBurst),
            Victory("crossArms", "抱臂", "Arms crossed", M.victoryCrossArms), Victory("point", "指向镜头", "Point", M.victoryPoint),
            Victory("turnAway", "转身回眸", "Turn away", M.victoryTurnAway), Victory("salute", "抱拳行礼", "Salute", M.victorySalute),
            Victory("skyPunch", "升空上勾拳", "Sky punch", M.victorySkyPunch), Victory("meditate", "悬浮冥想", "Meditate", M.victoryMeditate),
            Victory("hairFlip", "撩发叉腰", "Hair flip", M.victoryHairFlip), Victory("twirl", "旋转摆姿势", "Twirl", M.victoryTwirl),
            Victory("kick", "高踢收势", "Kick finish", M.victoryKick),
        )
    }
}

/** How a hit lands on the defender (chosen from the attacking move). */
enum class HitReact {
    HEAD, GUT, SPIN, TRIP, SLAM, LAUNCH, BLAST;

    /** Knockdowns need longer stun so the defender is not free while still on the ground. */
    val minStun: Double get() = if (this == TRIP || this == SLAM) 0.95 else 0.0

    companion object {
        fun of(clip: Clip): HitReact = when (clip.name) {
            "bodyBlow", "knee", "jumpKnee", "backKick" -> GUT
            "hook", "roundhouse", "sideKick", "spinKick", "backfist", "spinElbow", "crescentKick", "spinHookKick", "lowKick" -> SPIN
            "lowSweep" -> TRIP
            "smash", "axeKick", "hammerFist", "heelDrop" -> SLAM
            "uppercut", "flyingKick", "tornadoKick", "doublePalm", "tackle", "flyingPunch", "flipKick" -> LAUNCH
            else -> HEAD
        }
    }
}

/**
 * Each fighter fights in one style; every card of that fighter picks its own combo string, finisher, shot and sound set
 * from the style (deterministically, so a card always looks and sounds the same).
 */
enum class FightStyle(val nameZH: String, val nameEN: String) {
    BOXER("拳击流", "Boxer"), KICKER("腿技流", "Kicker"), BRAWLER("蛮力流", "Brawler"), ARTIST("武术流", "Artist"), DANCER("灵舞系", "Dancer");

    val key: String get() = name.lowercase()

    val strikes: List<Clip>
        get() = with(MoveData) {
            when (this@FightStyle) {
                // 8+ distinct blows per style: a 6–8 hit strike card never repeats a move (the last hit is the finisher).
                BOXER -> listOf(jab, cross, hook, bodyBlow, elbow, backfist, hammerFist, spinElbow)
                KICKER -> listOf(jab, roundhouse, sideKick, knee, spinKick, lowSweep, backKick, lowKick, jumpKnee)
                BRAWLER -> listOf(hook, bodyBlow, elbow, knee, cross, backfist, hammerFist, jumpKnee, spinElbow)
                ARTIST -> listOf(palm, backfist, roundhouse, spinKick, lowSweep, sideKick, backKick, spinElbow)
                DANCER -> listOf(dancerPalm, crescentKick, spinHookKick, knee, scissorKick, backfist, roundhouse, lowSweep, backKick, lowKick)
            }
        }

    val finishers: List<Clip>
        get() = with(MoveData) {
            when (this@FightStyle) {
                BOXER -> listOf(uppercut, flyingPunch)
                KICKER -> listOf(flyingKick, axeKick, tornadoKick)
                BRAWLER -> listOf(smash, tackle, uppercut)
                ARTIST -> listOf(doublePalm, tornadoKick, axeKick)
                DANCER -> listOf(flipKick, heelDrop, tornadoKick)
            }
        }

    val shots: List<Clip>
        get() = with(MoveData) {
            when (this@FightStyle) {
                BOXER -> listOf(shotR, shotThrow)
                KICKER -> listOf(shotR, shotDisc)
                BRAWLER -> listOf(shotThrow, shotBig)
                ARTIST -> listOf(shotPalm, shotDisc)
                DANCER -> listOf(shotFlick, shotTwirl)
            }
        }

    val impacts: List<SFX>
        get() = when (this) {
            BOXER -> listOf(SFX.CRACK, SFX.HIT)
            KICKER -> listOf(SFX.SLAP, SFX.CRACK)
            BRAWLER -> listOf(SFX.THUD, SFX.HIT)
            ARTIST -> listOf(SFX.SLAP, SFX.HIT)
            DANCER -> listOf(SFX.SLAP, SFX.CRACK)
        }

    val fires: List<SFX>
        get() = when (this) {
            BOXER -> listOf(SFX.BLAST, SFX.ZAP)
            KICKER -> listOf(SFX.ZAP, SFX.BLAST)
            BRAWLER -> listOf(SFX.BOOM, SFX.BLAST)
            ARTIST -> listOf(SFX.ZAP, SFX.BLAST)
            DANCER -> listOf(SFX.ZAP, SFX.ZAP)
        }

    companion object {
        fun of(d: VisualDef): FightStyle {
            MoveSets.style(d.id)?.let { return it }
            if (d.look.bulk >= 1.12 || d.speed == SpeedClass.SLOW) return BRAWLER
            val h = Signatures.hash(d.id)
            if (d.speed == SpeedClass.FAST) return if (h % 2uL == 0uL) KICKER else ARTIST
            return listOf(BOXER, KICKER, ARTIST, BOXER)[(h % 4uL).toInt()]
        }

        fun byKey(k: String): FightStyle? = entries.firstOrNull { it.key == k }
    }
}

/** The moves and sounds a single card uses. */
data class CardSig(val strikes: List<Clip>, val finisher: Clip, val shot: Clip, val impact: SFX, val heavyImpact: SFX, val fire: SFX,
                   val pitch: Double)

object Signatures {
    private val cache = mutableMapOf<String, CardSig>()

    /** Stable FNV-1a hash. */
    fun hash(s: String): ULong {
        var h = 1469598103934665603uL
        s.codePoints().forEach { h = (h xor it.toULong()) * 1099511628211uL }
        return h
    }

    private class RNG(var state: ULong) {
        fun next(): ULong {
            state += 0x9E3779B97F4A7C15uL
            var z = state
            z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9uL
            z = (z xor (z shr 27)) * 0x94D049BB133111EBuL
            return z xor (z shr 31)
        }
        fun int(n: Int): Int = (next() % maxOf(1, n).toULong()).toInt()
    }

    /** Signature for a card identified by id (BattleCore arts cards). */
    fun of(cardID: String, def: VisualDef): CardSig = make(def.id + "|" + cardID, def)

    /** Basic (gesture) attacks: the style's first two strikes. */
    fun basic(def: VisualDef): CardSig = make(def.id + "|basic", def)

    @Synchronized
    private fun make(key: String, def: VisualDef): CardSig {
        cache[key]?.let { return it }
        val style = FightStyle.of(def)
        val r = RNG(hash(key))
        val pool = style.strikes.toMutableList()
        for (i in pool.size - 1 downTo 1) {
            val j = r.int(i + 1)
            val t = pool[i]; pool[i] = pool[j]; pool[j] = t
        }
        val sig = CardSig(
            strikes = if (key.endsWith("|basic")) style.strikes.take(2) else pool,
            finisher = style.finishers[r.int(style.finishers.size)],
            shot = style.shots[r.int(style.shots.size)],
            impact = style.impacts[r.int(style.impacts.size)],
            heavyImpact = if (r.int(2) == 0) SFX.HEAVY else SFX.THUD,
            fire = style.fires[r.int(style.fires.size)],
            pitch = 0.85 + r.int(31) / 100.0,
        )
        cache[key] = sig
        return sig
    }

    fun clear() = synchronized(this) { cache.clear() }
}

/** Dedicated move configuration: style per fighter, guard stance, idle flourishes, victory animations. */
object MoveSets {
    val assignments: Map<String, FightStyle> = mapOf("aria" to FightStyle.DANCER, "luna" to FightStyle.DANCER, "mira" to FightStyle.DANCER)

    /** Move sets chosen for player-created fighters (set by the custom fighter store). */
    var customStyles: Map<String, FightStyle> = emptyMap()

    fun style(modelID: String): FightStyle? = customStyles[modelID] ?: assignments[modelID]

    val victoryAssignments = mapOf("drake" to "burst", "mira" to "meditate", "kai" to "skyPunch", "nova" to "point", "luna" to "twirl",
        "aria" to "hairFlip")

    /** Victory choices of player-created fighters. */
    var customVictories: Map<String, String> = emptyMap()

    fun victory(modelID: String): Clip {
        val all = Moves.victories
        val key = customVictories[modelID] ?: victoryAssignments[modelID]
        if (key != null) all.firstOrNull { it.id == key }?.let { return it.clip }
        return all[(Signatures.hash(modelID) % all.size.toULong()).toInt()].clip
    }

    /** Adult female fighters that also get the confident / glamorous idle set (Lan's chibi model keeps the cool set). */
    val glamorousIdles = setOf("aria", "mira")

    fun idles(modelID: String): List<Clip> = with(MoveData) {
        val cool = listOf(idleNeckRoll, idleFistPound, idleShadowBox, idleBeckon, idlePowerFlex)
        if (modelID !in glamorousIdles) cool
        else listOf(idleHairFlip, idleHandOnHip, idleStretch, idleTwirlPose, idleCrossArms, idleBeckon, idleShadowBox)
    }

    fun stance(style: FightStyle): Pose = if (style == FightStyle.DANCER) Poses.dancerStance else Poses.stance
}

/** Every move the model viewer can play, grouped by category. */
object ViewerMoves {
    data class Move(val id: String, val zh: String, val en: String)
    data class Category(val id: String, val zh: String, val en: String, val icon: String, val moves: List<Move>)

    private fun m(id: String, zh: String, en: String) = Move(id, zh, en)

    val categories: List<Category> by lazy {
        listOf(
            Category("basic", "基础", "Basics", "stand", listOf(m("stance", "站姿", "Stance"), m("combo", "连招", "Combo"), m("charge", "聚气", "Charge"),
                m("beam", "光束", "Beam"), m("victory", "胜利", "Victory"), m("ko", "倒地", "KO"))),
            Category("strike", "打击", "Strikes", "boxing", listOf(
                m("clip:jab", "刺拳", "Jab"), m("clip:cross", "直拳", "Cross"), m("clip:hook", "勾拳", "Hook"), m("clip:uppercut", "上勾拳", "Uppercut"),
                m("clip:elbow", "肘击", "Elbow"), m("clip:backfist", "转身反手", "Backfist"), m("clip:palm", "掌击", "Palm"),
                m("clip:bodyBlow", "腹击", "Body blow"), m("clip:knee", "膝撞", "Knee"), m("clip:roundhouse", "回旋踢", "Roundhouse"),
                m("clip:sideKick", "侧踢", "Side kick"), m("clip:spinKick", "旋转踢", "Spin kick"), m("clip:lowSweep", "扫腿", "Sweep"),
                m("clip:axeKick", "下劈", "Axe kick"), m("clip:smash", "双拳砸击", "Smash"), m("clip:flyingKick", "飞踢", "Flying kick"),
                m("clip:tackle", "冲撞", "Tackle"), m("clip:doublePalm", "双掌", "Double palm"), m("clip:flyingPunch", "飞拳", "Flying punch"),
                m("clip:tornadoKick", "旋风踢", "Tornado kick"), m("clip:hammerFist", "铁锤拳", "Hammer fist"), m("clip:spinElbow", "转身肘", "Spin elbow"),
                m("clip:jumpKnee", "飞膝", "Jump knee"), m("clip:backKick", "后踢", "Back kick"), m("clip:lowKick", "低扫踢", "Low kick"))),
            Category("dancer", "灵舞", "Dancer", "dance", listOf(
                m("clip:dancerPalm", "掌击轻弹", "Palm flick"), m("clip:crescentKick", "新月踢", "Crescent kick"),
                m("clip:spinHookKick", "转身勾踢", "Spin hook kick"), m("clip:scissorKick", "剪刀腿", "Scissor kick"),
                m("clip:flipKick", "空翻踢", "Flip kick"), m("clip:heelDrop", "旋转下劈", "Heel drop"),
                m("shot:shotFlick", "单手轻弹", "Flick shot"), m("shot:shotTwirl", "旋身甩出", "Twirl shot"),
                m("clip:slideDash", "滑步冲刺", "Slide dash"), m("flip", "侧空翻", "Side flip"))),
            Category("blast", "射击", "Blasts", "sparkles", listOf(
                m("shot:shotR", "右手气弹", "Right shot"), m("shot:shotL", "左手气弹", "Left shot"), m("shot:shotBig", "双手重炮", "Heavy shot"),
                m("shot:shotThrow", "投掷气弹", "Throw"), m("shot:shotDisc", "气盘", "Disc"), m("shot:shotPalm", "掌心炮", "Palm shot"))),
            Category("special", "必杀", "Specials", "bolt", listOf(
                m("special", "蓄力 + 光束", "Charge + beam"), m("clip:specialCharge", "两段蓄力", "Charge-up"),
                m("clip:powerUp", "增益爆发", "Power-up"), m("clip:clashBrace", "拼招顶拳", "Clash brace"))),
            Category("move", "移动", "Movement", "run", listOf(
                m("clip:forwardDash", "前冲", "Forward dash"), m("clip:backDash", "后撤", "Back dash"), m("clip:stepBack", "后跳", "Step back"),
                m("side", "侧移", "Side-step"), m("clip:backflip", "后空翻", "Backflip"), m("clip:airRecover", "空中受身", "Air recovery"),
                m("clip:coverGuard", "援护格挡", "Cover guard"), m("clip:tagDrop", "换人登场", "Tag in"))),
            Category("hurt", "受击", "Reactions", "burst", listOf(
                m("clip:hitHead", "头部受击", "Head hit"), m("clip:hitGut", "腹部受击", "Gut hit"), m("spinHit", "旋转受击", "Spin hit"),
                m("clip:hitBlast", "气弹受击", "Blast hit"), m("clip:launched", "击飞", "Launched"), m("clip:trip", "被扫倒", "Tripped"),
                m("clip:slam", "被砸地", "Slammed"), m("ko", "倒地", "KO"))),
            Category("victory", "胜利", "Victory", "trophy",
                listOf(Move("victory", "本角色胜利", "This fighter's")) + Moves.victories.map { Move("victory:${it.id}", it.zh, it.en) }),
            Category("idle", "待机", "Idles", "cooldown", listOf(
                m("idle", "随机待机", "Random"), m("clip:idleNeckRoll", "扭脖子", "Neck roll"), m("clip:idleFistPound", "拳掌对撞", "Fist pound"),
                m("clip:idleShadowBox", "空挥连拳", "Shadow box"), m("clip:idleBeckon", "勾手挑衅", "Beckon"), m("clip:idlePowerFlex", "蓄力握拳", "Power flex"),
                m("clip:idleHairFlip", "撩发", "Hair flip"), m("clip:idleHandOnHip", "叉腰", "Hand on hip"), m("clip:idleStretch", "伸懒腰", "Stretch"),
                m("clip:idleTwirlPose", "转身摆姿势", "Twirl pose"), m("clip:idleCrossArms", "抱臂", "Arms crossed"))),
        )
    }

    /** Named clips the viewer can play directly. */
    val clips: Map<String, Clip> by lazy {
        with(MoveData) {
            listOf(jab, cross, hook, uppercut, elbow, backfist, palm, bodyBlow, knee, roundhouse, sideKick, spinKick, lowSweep, axeKick, smash,
                flyingKick, tackle, doublePalm, flyingPunch, tornadoKick, hammerFist, spinElbow, jumpKnee, backKick, lowKick,
                dancerPalm, crescentKick, spinHookKick, scissorKick, flipKick, heelDrop, shotFlick, shotTwirl, slideDash,
                shotR, shotL, shotBig, shotThrow, shotDisc, shotPalm, specialCharge, powerUp, clashBrace,
                forwardDash, backDash, stepBack, backflip, airRecover, coverGuard, tagDrop,
                hitHead, hitGut, hitBlast, launched, trip, slam,
                idleNeckRoll, idleFistPound, idleShadowBox, idleBeckon, idlePowerFlex,
                idleHairFlip, idleHandOnHip, idleStretch, idleTwirlPose, idleCrossArms).associateBy { it.name }
        }
    }

    val moveCount: Int get() = categories.sumOf { it.moves.size }
}

