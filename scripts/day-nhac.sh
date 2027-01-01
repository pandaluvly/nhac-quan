#!/usr/bin/env bash
# Chép một đợt nhạc lên máy Android và phát lại từ đầu: scripts/day-nhac.sh <serial adb> <thư mục nhạc>
set -euo pipefail
s="$1"; dir="$2"
D=/sdcard/Android/data/io.pandify.nhacquan/files/nhac
adb -s "$s" shell "mkdir -p $D && rm -f $D/*"
for f in "$dir"/*; do b=$(basename "$f"); adb -s "$s" push "$f" "$D/$b.part" | tail -1; adb -s "$s" shell "mv '$D/$b.part' '$D/$b'"; done
adb -s "$s" shell "am start -n io.pandify.nhacquan/.StartActivity" >/dev/null
adb -s "$s" shell ls -la "$D"
