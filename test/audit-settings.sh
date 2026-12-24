#!/usr/bin/env bash
cd "$(dirname "$0")/.."
F=app/src/main/java/com/gin/ginboard/SettingsActivity.kt
extract() {
  python3 - "$1" <<'PY'
import re, sys
s = sys.stdin.read() if sys.argv[1] == '-' else open(sys.argv[1], encoding='utf-8').read()
out = []
def args_of(s, start):
    depth, i, cur, out, q = 0, start, '', [], None
    while i < len(s):
        ch = s[i]
        if q:
            cur += ch
            if ch == '\\':
                cur += s[i + 1]; i += 1
            elif ch == q:
                q = None
        elif ch == '"':
            q = ch; cur += ch
        elif ch in '([{':
            depth += 1; cur += ch
        elif ch in ')]}':
            if depth == 0:
                out.append(cur.strip()); return out
            depth -= 1; cur += ch
        elif ch == ',' and depth == 0:
            out.append(cur.strip()); cur = ''
        else:
            cur += ch
        i += 1
    return out
KEYPOS = {'toggle': 3, 'choice': 4, 'slider': 4}
for m in re.finditer(r'\b(toggle|choice|slider|link|status)\(', s):
    kind = m.group(1)
    a = args_of(s, m.end())
    if len(a) < 2 or not a[1].startswith('tr("'):
        continue
    title = re.match(r'tr\("([^"]*)"', a[1]).group(1)
    key = default = ''
    if kind in KEYPOS and len(a) > KEYPOS[kind] + 1:
        key = a[KEYPOS[kind]].strip('"')
        default = re.sub(r'\s+', ' ', a[KEYPOS[kind] + 1])
    out.append(f'{kind}|{title}|{key}|{default}' if key else f'{kind}|{title}|')
print('\n'.join(sorted(out)))
PY
}
if [ "$1" = "--write-baseline" ]; then git show main:$F > /tmp/settings_main.kt && extract /tmp/settings_main.kt > test/settings-baseline.txt; echo "wrote baseline"; exit 0; fi
T=$(mktemp -d)
cp test/settings-baseline.txt $T/set_main.txt
extract $F > $T/set_now.txt
cp $T/set_now.txt /tmp/set_now.txt
bad=0
if ! diff $T/set_main.txt $T/set_now.txt > $T/set_diff.txt; then echo "AUDIT settings items differ from test/settings-baseline.txt:"; cat $T/set_diff.txt; bad=1; fi
n=$(wc -l < $T/set_now.txt)
grep -q 'P.put(this, "modern"' $F || { echo "AUDIT: modern callback missing"; bad=1; }
grep -q 'recreate()' $F || { echo "AUDIT: recreate() missing"; bad=1; }
U=app/src/main/java/com/gin/ginboard/Ui.kt
for k in clips recentEmoji shortcuts; do
  awk '/fun reset/,/^    }/' $U | grep -q "putString(\"$k\"" || { echo "AUDIT: P.reset no longer keeps $k"; bad=1; }
done
python3 - "$F" <<'PY' || bad=1
import re, sys
s = open(sys.argv[1], encoding='utf-8').read()
bad = 0
for m in re.finditer(r'private fun (show[A-Z]\w*)\([^)]*\)\s*\{', s):
    i = m.end(); d = 1
    while d and i < len(s):
        d += {'{': 1, '}': -1}.get(s[i], 0); i += 1
    if 'refreshers.clear()' not in s[m.end():i]:
        print('AUDIT:', m.group(1), 'does not clear refreshers'); bad = 1
sys.exit(bad)
PY
for f in app/src/main/java/com/gin/ginboard/SettingsActivity.kt app/src/main/java/com/gin/ginboard/ToolbarActivity.kt; do
  if grep -n '0xFF' "$f" | grep -vE 'val (green|red) ='; then echo "AUDIT: fixed colors left in $f (use Palette)"; bad=1; fi
done
[ $bad = 0 ] && echo "audit-settings: ALL OK ($n items)" || echo "audit-settings: FAIL"
exit $bad
