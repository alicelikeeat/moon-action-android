"""Convert Swift Clip / Pose literals (Moves*.swift) into Kotlin DSL for the Android port."""
import re, sys

def match_paren(s, i, o='(', c=')'):
    d = 0
    for k in range(i, len(s)):
        if s[k] == o: d += 1
        elif s[k] == c:
            d -= 1
            if d == 0: return k
    raise ValueError("unbalanced at %d" % i)

def split_top(s):
    out, d, cur = [], 0, ''
    for ch in s:
        if ch in '([': d += 1
        elif ch in ')]': d -= 1
        if ch == ',' and d == 0:
            out.append(cur); cur = ''
        else: cur += ch
    if cur.strip(): out.append(cur)
    return [x.strip() for x in out]

def expr(e):
    e = e.strip()
    e = re.sub(r'\bFloat\.pi\b', 'PI', e)
    e = re.sub(r'(?<![\w.])\.pi\b', 'PI', e)
    e = re.sub(r'SIMD3<Float>\(repeating:\s*0\)', 'Vec3.ZERO', e)
    e = re.sub(r'(?<![\w.])\.zero\b', 'Vec3.ZERO', e)
    e = e.replace('SIMD3<Float>(', 'v(').replace('SIMD3(', 'v(')
    e = e.replace('FighterModel.stancePose', 'Poses.stance').replace('FighterModel.dashPose', 'Poses.dash')
    e = e.replace('FighterModel.chargePose', 'Poses.charge').replace('FighterModel.beamChargePose', 'Poses.beamCharge')
    e = e.replace('FighterModel.beamFirePose', 'Poses.beamFire').replace('FighterModel.victoryPose', 'Poses.victory')
    e = e.replace('MoveSets.dancerStance', 'Poses.dancerStance')
    return e

def conv_pose_list(inner):
    # inner: "(.spine, 0.12, 0.18, 0), (.shoulderL, ...)"
    items = split_top(inner)
    out = []
    for it in items:
        it = it.strip()
        assert it.startswith('(') and it.endswith(')'), it
        a = split_top(it[1:-1])
        j = a[0].strip().lstrip('.')
        out.append('J.%s to v(%s, %s, %s)' % (j, expr(a[1]), expr(a[2]), expr(a[3])))
    return 'P(' + ', '.join(out) + ')'

def conv(s):
    # pose helper calls: X([ ... ])
    res = ''
    i = 0
    pat = re.compile(r'\b(P|Q|D|R|R2|H|I|V)\(\[')
    while True:
        m = pat.search(s, i)
        if not m:
            res += s[i:]; break
        res += s[i:m.start()]
        start = m.end() - 1  # at '['
        end = match_paren(s, start, '[', ']')
        res += conv_pose_list(s[start+1:end])
        i = end + 2  # skip '])'
    s = res
    s = s.replace('[:]', 'emptyMap()')
    s = re.sub(r'Clip\(name:\s*', 'Clip(', s)
    s = re.sub(r'keys:\s*\[', 'listOf(', s)
    s = s.replace('],', '),').replace(']\n', ')\n').replace('])', '))')
    s = re.sub(r'\b(body|rot|impact|hold|loop|blendOut):\s', r'\1 = ', s)
    s = re.sub(r'ease:\s*\.(\w+)', r'ease = Ease.\1', s)
    s = re.sub(r'Key\(([^,()]+), emptyMap\(\)\s*\)', r'Key(\1)', s)
    s = expr(s)
    s = re.sub(r'\b(\d+)\.(\d+)\b', r'\1.\2', s)
    return s

POSES = []
def extract(path):
    src = open(path).read()
    out = []
    for m in re.finditer(r'(?m)^(\s*)(///[^\n]*\n\s*)*static (let|var) (\w+)(: Pose)? = (Clip\(|\[)', src):
        name = m.group(4)
        k = m.end() - 1
        if src[k] == '(':
            e = match_paren(src, k)
            body = src[m.start(6):e+1]
            out.append('    val %s = %s\n' % (name, conv(body)))
        else:
            e = match_paren(src, k, '[', ']')
            lit = src[k+1:e]
            if not re.search(r'\.\w+:\s*SIMD3', lit):
                continue
            entries = []
            for ent in split_top(lit):
                jn, val = ent.split(':', 1)
                entries.append('J.%s to %s' % (jn.strip().lstrip('.'), expr(val)))
            pname = {'stancePose':'stance','dashPose':'dash','chargePose':'charge','beamChargePose':'beamCharge','beamFirePose':'beamFire','victoryPose':'victory'}.get(name, name)
            POSES.append('    val %s: Pose = mapOf(%s)\n' % (pname, ', '.join(entries)))
    for m in re.finditer(r'static func (\w+)\(_ (\w+): Float\) -> Clip \{\s*', src):
        k = src.index('Clip(', m.end())
        e = match_paren(src, k)
        out.append('    fun %s(%s: Double) = %s\n' % (m.group(1), m.group(2), conv(src[k:e+1])))
    return out

if __name__ == '__main__':
    pkg, obj = sys.argv[1], sys.argv[2]
    lines = []
    for p in sys.argv[3:]:
        lines += extract(p)
    print('// Generated from the iOS move data by tools/convert_clips.py — keyframes are identical to the iOS game.')
    print('@file:Suppress("MagicNumber", "LargeClass")\n')
    print('package %s\n' % pkg)
    print('import kotlin.math.PI\nimport moon.action.game.math.Vec3\n')
    print('object %s {' % obj)
    print('\n'.join(lines))
    print('}')
    print()
    print('/** Key poses shared by the move data (guard stances, dash, charge, beam, victory). */')
    print('object Poses {')
    print('\n'.join(POSES))
    print('}')
