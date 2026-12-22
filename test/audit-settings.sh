#!/usr/bin/env bash
cd "$(dirname "$0")/.."
F=app/src/main/java/com/gin/ginboard/SettingsActivity.kt
extract() {
  python3 - "$1" <<'PY'
import re, sys
s = sys.stdin.read() if sys.argv[1] == '-' else open(sys.argv[1], encoding='utf-8').read()
out = []
for m in re.finditer(r'\b(toggle|choice|slider|link|status)\(\s*[a-zA-Z]+,\s*tr\("([^"]*)"', s):
    kind, title = m.group(1), m.group(2)
    rest = s[m.end():m.end() + 900]
    key = ''
    if kind in ('toggle', 'choice', 'slider'):
        km = re.search(r'"([a-zA-Z]+)",\s*(true|false|"[^"]*"|\d+|P\.)', rest)
        key = km.group(1) if km else '?'
    out.append(f'{kind}|{title}|{key}')
print('\n'.join(sorted(out)))
PY
}
if [ "$1" = "--write-baseline" ]; then git show main:$F > /tmp/settings_main.kt && extract /tmp/settings_main.kt > test/settings-baseline.txt; echo "wrote baseline"; exit 0; fi
cp test/settings-baseline.txt /tmp/set_main.txt
extract $F > /tmp/set_now.txt
bad=0
if ! diff /tmp/set_main.txt /tmp/set_now.txt > /tmp/set_diff.txt; then echo "AUDIT settings items differ from test/settings-baseline.txt:"; cat /tmp/set_diff.txt; bad=1; fi
n=$(wc -l < /tmp/set_now.txt)
grep -q 'P.put(this, "modern"' $F || { echo "AUDIT: modern callback missing"; bad=1; }
grep -q 'recreate()' $F || { echo "AUDIT: recreate() missing"; bad=1; }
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
