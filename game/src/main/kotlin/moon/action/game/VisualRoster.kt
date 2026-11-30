// Generated from the iOS roster by tools/convert_roster.py.
package moon.action.game

import moon.action.game.math.Color4

private fun hex(h: Int) = Color4.hex(h)

object VisualRoster {
    val kai = VisualDef("kai", "Kai Solaris", "凯·索拉里斯", "Dawn Brawler", "黎明斗士", 2, SpeedClass.MEDIUM,
        Look(primary = hex(0xF2F4F8), secondary = hex(0x1F8A8A), accent = hex(0x2B2D3A), hair = hex(0xC93A2C), skin = hex(0xF1C7A1), eyes = hex(0x1E6B8F), aura = hex(0xFFB347), hairStyle = 0, height = 1.0, bulk = 1.0, sleeves = 1, coat = false, scarf = true, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Daybreak Cannon", "破晓炮", SpecialStyle.BEAM, "Zenith Sunburst", "天顶日爆", UltimateStyle.BEAM)

    val luna = VisualDef("luna", "Luna Vey", "露娜·薇", "Moonblade Dancer", "月刃舞者", 2, SpeedClass.FAST,
        Look(primary = hex(0x3A2D7A), secondary = hex(0xB8C0D8), accent = hex(0xD9C27A), hair = hex(0xDAD4F5), skin = hex(0xF6D7C3), eyes = hex(0x7A4FD6), aura = hex(0xB18CFF), hairStyle = 1, height = 0.95, bulk = 0.9, sleeves = 2, coat = true, scarf = false, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Eclipse Waltz", "月蚀圆舞", SpecialStyle.RUSH, "Silver Tide", "银色潮汐", UltimateStyle.METEOR)

    val rook = VisualDef("rook", "Rook Thunderhart", "洛克·雷心", "Storm Knuckle", "风暴铁拳", 2, SpeedClass.SLOW,
        Look(primary = hex(0xE5B93C), secondary = hex(0x23252E), accent = hex(0x3A6FD8), hair = hex(0x24418F), skin = hex(0xC98E62), eyes = hex(0x2A9BD8), aura = hex(0x5CE1FF), hairStyle = 2, height = 1.1, bulk = 1.25, sleeves = 0, coat = false, scarf = false, shoulderPads = true, gloves = true, cape = false, headband = false),
        "Thunderclap Rush", "雷鸣连打", SpecialStyle.RUSH, "Skybreaker Bolt", "裂空雷霆", UltimateStyle.METEOR)

    val ivy = VisualDef("ivy", "Ivy Thorne", "艾薇·索恩", "Verdant Warden", "翠林守望者", 2, SpeedClass.MEDIUM,
        Look(primary = hex(0x2E7D4F), secondary = hex(0x6B4F2A), accent = hex(0xE0C36A), hair = hex(0x7FD35B), skin = hex(0xEBC2A0), eyes = hex(0x2F9E5A), aura = hex(0x9BFF6A), hairStyle = 3, height = 0.96, bulk = 0.92, sleeves = 1, coat = false, scarf = true, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Thorn Storm", "荆棘风暴", SpecialStyle.VOLLEY, "World Root Bloom", "世界树之花", UltimateStyle.METEOR)

    val nyx = VisualDef("nyx", "Nyx Obsidian", "尼克斯·黑曜", "Void Walker", "虚空行者", 3, SpeedClass.FAST,
        Look(primary = hex(0x1F1D2B), secondary = hex(0x8E1B3A), accent = hex(0xC7B3FF), hair = hex(0xF0F0F5), skin = hex(0xD9B8A5), eyes = hex(0xD04CFF), aura = hex(0xD04CFF), hairStyle = 4, height = 1.04, bulk = 0.95, sleeves = 2, coat = true, scarf = false, shoulderPads = false, gloves = true, cape = false, headband = false),
        "Abyss Lance", "深渊长枪", SpecialStyle.BEAM, "Event Horizon", "事件视界", UltimateStyle.BEAM)

    val blaze = VisualDef("blaze", "Blaze Ardent", "布雷兹·炽焰", "Ember Fist", "余烬之拳", 3, SpeedClass.MEDIUM,
        Look(primary = hex(0xB22222), secondary = hex(0x30302F), accent = hex(0xFFB000), hair = hex(0xFF8C1A), skin = hex(0xE3B08A), eyes = hex(0xE0531F), aura = hex(0xFF5A1F), hairStyle = 5, height = 1.05, bulk = 1.1, sleeves = 0, coat = false, scarf = false, shoulderPads = true, gloves = false, cape = false, headband = false),
        "Inferno Combo", "炼狱连打", SpecialStyle.RUSH, "Phoenix Meteor", "凤凰陨星", UltimateStyle.METEOR)

    val mira = VisualDef("mira", "Mira Frost", "米拉·霜语", "Glacier Sage", "冰川贤者", 2, SpeedClass.SLOW,
        Look(primary = hex(0xE8F4FF), secondary = hex(0x2C5F8A), accent = hex(0x8FD8FF), hair = hex(0x9ED8F0), skin = hex(0xF3D6C6), eyes = hex(0x3AA0E0), aura = hex(0x8FE3FF), hairStyle = 6, height = 0.97, bulk = 0.95, sleeves = 2, coat = true, scarf = false, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Glacial Ray", "冰河射线", SpecialStyle.BEAM, "Absolute Winter", "绝对寒冬", UltimateStyle.METEOR)

    val taro = VisualDef("taro", "Taro Ironwood", "太郎·铁木", "Mountain Monk", "山岳武僧", 2, SpeedClass.SLOW,
        Look(primary = hex(0xC46A2A), secondary = hex(0x5A3A22), accent = hex(0x2E2E2E), hair = hex(0x2A2522), skin = hex(0xD9A27A), eyes = hex(0x3A2A1A), aura = hex(0xFFC46B), hairStyle = 10, height = 1.08, bulk = 1.2, sleeves = 0, coat = false, scarf = false, shoulderPads = false, gloves = false, cape = false, headband = true),
        "Avalanche Rush", "雪崩连打", SpecialStyle.RUSH, "Heaven Peak Drop", "天峰坠", UltimateStyle.METEOR)

    val zephyr = VisualDef("zephyr", "Zephyr Gale", "泽菲尔·疾风", "Sky Courier", "天空信使", 2, SpeedClass.FAST,
        Look(primary = hex(0x7ED6A8), secondary = hex(0x2D4A5A), accent = hex(0xF2F2F2), hair = hex(0x2FA4A0), skin = hex(0xF0C8A8), eyes = hex(0x1D8F8A), aura = hex(0x7FFFD4), hairStyle = 9, height = 0.98, bulk = 0.92, sleeves = 1, coat = false, scarf = true, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Gale Barrage", "疾风乱射", SpecialStyle.VOLLEY, "Sky Sunder", "断空", UltimateStyle.BEAM)

    val sable = VisualDef("sable", "Sable Quinn", "赛博·奎因", "Shadow Fox", "影狐", 3, SpeedClass.FAST,
        Look(primary = hex(0x5A1A2A), secondary = hex(0x1A1A20), accent = hex(0xE04A5A), hair = hex(0x1E1A1E), skin = hex(0xF2D0BA), eyes = hex(0xE04A5A), aura = hex(0xFF4A6A), hairStyle = 7, height = 0.95, bulk = 0.9, sleeves = 2, coat = false, scarf = false, shoulderPads = false, gloves = true, cape = false, headband = false),
        "Nine Tails Dance", "九尾之舞", SpecialStyle.RUSH, "Shadow Eclipse", "影之月蚀", UltimateStyle.BEAM)

    val orion = VisualDef("orion", "Orion Vale", "奥利安·维尔", "Star Lancer", "星枪骑士", 3, SpeedClass.MEDIUM,
        Look(primary = hex(0x1E2C5A), secondary = hex(0xC9A227), accent = hex(0xE8E8F0), hair = hex(0x2C3E7A), skin = hex(0xF0C8A8), eyes = hex(0x4A7AE0), aura = hex(0x7FA8FF), hairStyle = 4, height = 1.06, bulk = 1.05, sleeves = 2, coat = true, scarf = false, shoulderPads = true, gloves = false, cape = false, headband = false),
        "Constellation Lance", "星座之枪", SpecialStyle.BEAM, "Supernova Fall", "超新星坠落", UltimateStyle.METEOR)

    val kira = VisualDef("kira", "Kira Bloom", "绮拉·花绽", "Petal Striker", "花瓣突击手", 2, SpeedClass.FAST,
        Look(primary = hex(0xF7F2F7), secondary = hex(0xE86A9A), accent = hex(0xF7C6D9), hair = hex(0xF28AB2), skin = hex(0xF6D7C3), eyes = hex(0xD8467A), aura = hex(0xFF8AC0), hairStyle = 7, height = 0.93, bulk = 0.88, sleeves = 1, coat = false, scarf = false, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Thousand Petals", "千瓣风暴", SpecialStyle.VOLLEY, "Eternal Bloom", "永恒绽放", UltimateStyle.METEOR)

    val drake = VisualDef("drake", "Drake Cinder", "德雷克·灰烬", "Dragon Scale", "龙鳞战士", 3, SpeedClass.SLOW,
        Look(primary = hex(0x2E5E3E), secondary = hex(0x1E1E1E), accent = hex(0xC9A227), hair = hex(0xD23A2A), skin = hex(0xD9A27A), eyes = hex(0xE0A020), aura = hex(0xFF7A3A), hairStyle = 8, height = 1.12, bulk = 1.25, sleeves = 0, coat = false, scarf = false, shoulderPads = true, gloves = true, cape = false, headband = false),
        "Wyrm Rampage", "巨龙狂暴", SpecialStyle.RUSH, "Dragonfire Nova", "龙炎新星", UltimateStyle.BEAM)

    val aria = VisualDef("aria", "Aria Lux", "艾莉亚·辉光", "Radiant Herald", "光辉先驱", 3, SpeedClass.MEDIUM,
        Look(primary = hex(0xF5F3EA), secondary = hex(0x8A7DD8), accent = hex(0xF2D27A), hair = hex(0xF6D2B0), skin = hex(0xF6D7C3), eyes = hex(0xC08A2A), aura = hex(0xFFF0A8), hairStyle = 1, height = 0.97, bulk = 0.9, sleeves = 2, coat = false, scarf = false, shoulderPads = false, gloves = false, cape = true, headband = false),
        "Radiant Spear", "辉光圣枪", SpecialStyle.BEAM, "Heaven's Verdict", "天之审判", UltimateStyle.BEAM)

    val bram = VisualDef("bram", "Bram Stonejaw", "布拉姆·石颚", "Granite Guard", "花岗守卫", 2, SpeedClass.SLOW,
        Look(primary = hex(0x6A6F78), secondary = hex(0x3A2E26), accent = hex(0xB08A5A), hair = hex(0x8A8F98), skin = hex(0xC98E62), eyes = hex(0x5A6A7A), aura = hex(0xC8B48A), hairStyle = 2, height = 1.12, bulk = 1.3, sleeves = 1, coat = false, scarf = false, shoulderPads = true, gloves = true, cape = false, headband = false),
        "Earthshaker", "撼地者", SpecialStyle.RUSH, "Titan's Fall", "泰坦陨落", UltimateStyle.METEOR)

    val vex = VisualDef("vex", "Vex Morrow", "维克斯·莫罗", "Hex Duelist", "咒术决斗者", 2, SpeedClass.MEDIUM,
        Look(primary = hex(0x2A1E3A), secondary = hex(0x4A2A6A), accent = hex(0xA86AE0), hair = hex(0x7A3AB0), skin = hex(0xE8C6B0), eyes = hex(0xB060FF), aura = hex(0xB060FF), hairStyle = 9, height = 1.0, bulk = 0.95, sleeves = 2, coat = true, scarf = false, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Rune Barrage", "符文乱射", SpecialStyle.VOLLEY, "Abyssal Seal", "深渊封印", UltimateStyle.BEAM)

    val rin = VisualDef("rin", "Rin Kazane", "凛·风音", "Wind Blade", "风之刃", 3, SpeedClass.FAST,
        Look(primary = hex(0xF4F4F0), secondary = hex(0x1E2440), accent = hex(0xC23A3A), hair = hex(0x1C2440), skin = hex(0xF2D0BA), eyes = hex(0x2A4A8A), aura = hex(0x9AD8FF), hairStyle = 3, height = 0.97, bulk = 0.9, sleeves = 2, coat = false, scarf = false, shoulderPads = false, gloves = false, cape = false, headband = false),
        "Thousand Cuts", "千刃", SpecialStyle.RUSH, "Heaven Splitter", "断天", UltimateStyle.BEAM)

    val juno = VisualDef("juno", "Juno Volt", "朱诺·伏特", "Spark Engineer", "电光工程师", 2, SpeedClass.MEDIUM,
        Look(primary = hex(0xF2A33A), secondary = hex(0x3A3A42), accent = hex(0x5CE1FF), hair = hex(0xF07A2A), skin = hex(0xF1C7A1), eyes = hex(0x2A8AD8), aura = hex(0xFFE45A), hairStyle = 6, height = 0.95, bulk = 0.95, sleeves = 1, coat = false, scarf = false, shoulderPads = false, gloves = true, cape = false, headband = true),
        "Drone Swarm", "无人机群", SpecialStyle.VOLLEY, "Megawatt Storm", "兆瓦风暴", UltimateStyle.METEOR)

    val kael = VisualDef("kael", "Kael Ashborn", "凯尔·灰生", "Phoenix Heir", "不死鸟继承者", 3, SpeedClass.MEDIUM,
        Look(primary = hex(0x1A1A1A), secondary = hex(0x8A1A1A), accent = hex(0xFF7A2A), hair = hex(0xA8282A), skin = hex(0xE3B08A), eyes = hex(0xFF8A2A), aura = hex(0xFF6A2A), hairStyle = 11, height = 1.06, bulk = 1.05, sleeves = 2, coat = true, scarf = false, shoulderPads = false, gloves = true, cape = false, headband = false),
        "Phoenix Lance", "凤凰之枪", SpecialStyle.BEAM, "Ashen Rebirth", "灰烬重生", UltimateStyle.METEOR)

    val nova = VisualDef("nova", "Nova Celeste", "诺娃·天穹", "Galaxy Empress", "银河女帝", 3, SpeedClass.SLOW,
        Look(primary = hex(0x1C1E4A), secondary = hex(0x6A4AD8), accent = hex(0xF2D27A), hair = hex(0x22264A), skin = hex(0xF6D7C3), eyes = hex(0x8A6AFF), aura = hex(0x8A9AFF), hairStyle = 1, height = 1.0, bulk = 0.95, sleeves = 2, coat = false, scarf = false, shoulderPads = false, gloves = false, cape = true, headband = false),
        "Cosmic Ray", "宇宙射线", SpecialStyle.BEAM, "Big Crunch", "宇宙坍缩", UltimateStyle.METEOR)

    val all: List<VisualDef> = listOf(kai, luna, rook, ivy, nyx, blaze, mira, taro, zephyr, sable, orion, kira, drake, aria, bram, vex, rin, juno, kael, nova)

    fun byID(id: String): VisualDef = all.firstOrNull { it.id == id } ?: kai
}
