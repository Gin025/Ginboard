#!/usr/bin/env bash
set -e
cd "$(dirname "$0")/.."
OUT=build/jvmtest
rm -rf "$OUT" && mkdir -p "$OUT"
javac -encoding UTF-8 -d "$OUT" app/src/main/java/com/gin/ginboard/*.java test/*.java
J="java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp $OUT"
$J T
$J Sim app/src/main/assets/vi.txt test/known-failures.txt
$J Sim app/src/main/assets/vi.txt test/known-failures.txt strict
$J OrderTest app/src/main/assets/vi.txt test/known-failures.txt
$J EnTest app/src/main/assets/en.txt
$J DelTest app/src/main/assets/vi.txt
$J CursorTrackTest
$J SearchTest
$J BgImageTest
$J ShortcutsTest
$J EmojiSearchTest
$J KaomojiTest
$J TelexPlusTest
$J UserDictTest
$J AutoFixTest
bash test/audit-prefs.sh
bash test/audit-settings.sh
