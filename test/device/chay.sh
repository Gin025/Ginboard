#!/usr/bin/env bash
PKG=com.gin.ginboard
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="${OUT:-/tmp/kq}"
mkdir -p "$OUT"
adb wait-for-device
adb root >/dev/null 2>&1
sleep 4
adb wait-for-device
for f in "$@"; do adb install -r -g "$f" || exit 1; done
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell svc power stayon true
adb shell wm dismiss-keyguard
adb logcat -G 16M
adb logcat -c

ime() {
  adb shell ime enable $PKG/.GinIME >/dev/null
  adb shell ime set $PKG/.GinIME >/dev/null
}

prefs() {
  { echo "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>"; echo "<map>"; echo "$1"; echo "</map>"; } > "$OUT/p.xml"
  adb push "$OUT/p.xml" /data/local/tmp/p.xml >/dev/null
  adb shell "D=/data/data/$PKG; mkdir -p \$D/shared_prefs; for p in \$(pidof $PKG); do kill -9 \$p; done; cp /data/local/tmp/p.xml \$D/shared_prefs/ginboard.xml; [ -n '$2' ] && cp /data/local/tmp/$2.xml \$D/shared_prefs/$2.xml; U=\$(stat -c %u \$D); chown -R \$U:\$U \$D/shared_prefs; chmod 771 \$D/shared_prefs; chmod 660 \$D/shared_prefs/*.xml; restorecon -R \$D/shared_prefs"
  sleep 2
  ime
  sleep 1
}

run() {
  local p="$1"
  shift
  for t in "$@"; do
    echo "--- $p $t"
    timeout 500 adb shell am instrument -w -e profile "$p" -e class com.gin.harness.TypingTest#$t com.gin.harness.test/androidx.test.runner.AndroidJUnitRunner | grep -vE '^$|INSTRUMENTATION_CODE|^OK|^Time|TypingTest:\.?$'
  done
}

mem() {
  echo "bo nho $1: $(adb shell dumpsys meminfo $PKG | grep -E 'Views:|Activities:|TOTAL PSS|TOTAL ' | tr -s ' ' | tr '\n' ';' | cut -c1-260)"
}

ime
VI='<string name="uiLang">vi</string>'
if [ "${NHOM:-tatca}" = tatca ]; then
  prefs "$VI"
  run macdinh a1Typing a2Delete a3Fields a4Number a5Web a6Flow d1Speed d4Popup d3HardKey
  echo "do muot: $(adb shell dumpsys gfxinfo $PKG | grep -E 'Total frames|Janky frames|percentile' | head -6 | tr -s ' ' | tr '\n' ';')"
  mem truoc
  run macdinh b2Switch
  mem sau
  run macdinh b1Rotate c1Panels c2Settings
  prefs "$VI<boolean name=\"underline\" value=\"true\" />"
  run gachchan a1Typing a2Delete a3Fields a5Web a6Flow
  prefs "$VI<boolean name=\"autoFix\" value=\"true\" /><boolean name=\"learnWords\" value=\"true\" /><boolean name=\"nextWord\" value=\"true\" /><boolean name=\"emojiSuggest\" value=\"true\" /><boolean name=\"shortcut\" value=\"true\" /><boolean name=\"telexPlus\" value=\"true\" /><boolean name=\"emojiSearch\" value=\"true\" /><boolean name=\"kaomoji\" value=\"true\" /><boolean name=\"delSwipe\" value=\"true\" />"
  run bathet a1Typing a2Delete a6Flow
  prefs "$VI<string name=\"colorMode\">system</string>"
  run theomay c3Theme
  python3 "$HERE/clips.py" > "$OUT/ginboard_clips.xml"
  adb push "$OUT/ginboard_clips.xml" /data/local/tmp/ginboard_clips.xml >/dev/null
  prefs "$VI" ginboard_clips
  run nhieumuc d2Clips
  prefs "$VI<string name=\"style\">floris</string><string name=\"colorMode\">light</string>"
  run pc2sang c1Panels
fi
echo "=== KET QUA"
adb logcat -d -s KQ:I | grep -E ' KQ *:' | sed 's/^.* KQ *: //' | tee "$OUT/kq.txt"
echo "=== TONG: dung $(grep -c '^DUNG' "$OUT/kq.txt") sai $(grep -c '^SAI' "$OUT/kq.txt")"
echo "=== CRASH"
adb logcat -d -b crash | tail -80
adb logcat -d | grep -E "ANR in|FATAL EXCEPTION|StrictMode|WindowLeaked|has leaked" | head -20
rm -rf "$OUT/files"
adb pull /sdcard/Android/data/com.gin.harness/files "$OUT/" >/dev/null 2>&1
echo "=== ANH $(ls "$OUT/files" 2>/dev/null | wc -l)"
for f in "$OUT"/files/*.jpg; do [ -f "$f" ] && echo "IMG $(basename "$f") $(base64 -w0 "$f")"; done
exit 0
