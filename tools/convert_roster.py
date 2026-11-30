"""Convert the iOS visual roster (Game/Models.swift) into Kotlin (looks, names, special styles)."""
import re, sys
src = open(sys.argv[1]).read()
out = []
for m in re.finditer(r'static let (\w+) = FighterDef\(\s*id: "(\w+)", name: Text\("([^"]*)", "([^"]*)"\), title: Text\("([^"]*)", "([^"]*)"\), rarity: (\d), speed: \.(\w+),\s*look: Look\((.*?)\),\s*hp:', src, re.S):
    var, fid, en, zh, ten, tzh, rar, speed, look = m.groups()
    look = re.sub(r'\s+', ' ', look)
    look = re.sub(r'c\(0x([0-9A-Fa-f]+)\)', r'hex(0x\1)', look)
    look = re.sub(r'(\w+): ', r'\1 = ', look)
    tail = src[m.end():m.end()+3000]
    sp = re.search(r'specialName: Text\("([^"]*)", "([^"]*)"\), specialStyle: \.(\w+)', tail)
    ul = re.search(r'ultimateName: Text\("([^"]*)", "([^"]*)"\), ultimateStyle: \.(\w+)', tail)
    out.append(f'''    val {var} = VisualDef("{fid}", "{en}", "{zh}", "{ten}", "{tzh}", {rar}, SpeedClass.{speed.upper()},
        Look({look}),
        "{sp.group(1)}", "{sp.group(2)}", SpecialStyle.{sp.group(3).upper()}, "{ul.group(1)}", "{ul.group(2)}", UltimateStyle.{ul.group(3).upper()})
''')
print("// Generated from the iOS roster by tools/convert_roster.py.\npackage moon.action.game\n\nimport moon.action.game.math.Color4\n\nprivate fun hex(h: Int) = Color4.hex(h)\n\nobject VisualRoster {")
print("\n".join(out))
ids = re.search(r'static let all: \[FighterDef\] = \[([^\]]*)\]', src).group(1)
print(f"    val all: List<VisualDef> = listOf({ids})\n\n    fun byID(id: String): VisualDef = all.firstOrNull {{ it.id == id }} ?: kai\n}}")
