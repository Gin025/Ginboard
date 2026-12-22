#!/usr/bin/env bash
cd "$(dirname "$0")/.."
SRC=app/src/main/java/com/gin/ginboard
readP=$(grep -ohE 'P\.[sbi]\((c|this|context|ctx)[^,]*, "[a-zA-Z]+"' $SRC/*.kt | grep -oE '"[a-zA-Z]+"' | sort -u)
readP+=$'\n'$(grep -ohE '= (b|s|i)\(c, "[a-zA-Z]+"' $SRC/Ui.kt | grep -oE '"[a-zA-Z]+"' | sort -u)
direct=$(grep -hE 'getSharedPreferences\("ginboard"' -A3 $SRC/*.kt | grep -v '\.clear()' | grep -ohE '\.put(String|Boolean|Int|Long)\("[a-zA-Z]+"' | grep -oE '"[a-zA-Z]+"' | sort -u)
direct+=$'\n'$(grep -hE '(clipPrefs|prefs|pr|sp)\.edit\(\)' $SRC/*.kt | grep -v '\.clear()' | grep -ohE '\.put(String|Boolean|Int|Long)\("[a-zA-Z]+"' | grep -oE '"[a-zA-Z]+"' | sort -u)
bad=0
for f in $SRC/*.kt; do
  if grep -q '\.edit()\.clear()' "$f" && ! grep -A1 '\.edit()\.clear()' "$f" | grep -q 'P\.invalidate()'; then echo "AUDIT: $f clears prefs without P.invalidate()"; bad=1; fi
done
for k in $(echo "$direct" | sort -u); do
  if echo "$readP" | grep -qx "$k"; then echo "AUDIT: $k written outside P but read through P"; bad=1; fi
done
[ $bad = 0 ] && echo "audit-prefs: ALL OK" || echo "audit-prefs: FAIL"
exit $bad
