#!/usr/bin/env bash
# Cài Nhạc quán + chép đủ một đợt nhạc lên một máy Android, tự thử lại khi rớt mạng.
#   scripts/cai-may.sh <ip:5555> <thư mục nhạc> [số lần chờ máy online, mỗi lần 2 phút]
set -uo pipefail
d="$1"; dir="$2"; waits="${3:-1}"
D=/sdcard/Android/data/io.pandify.nhacquan/files/nhac
APK="$(cd "$(dirname "$0")/.." && pwd)/app/build/outputs/apk/release/app-release.apk"
online() { adb disconnect "$d" >/dev/null 2>&1; timeout 20 adb connect "$d" 2>&1 | grep -q "connected to" && [ "$(adb -s "$d" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; }
for i in $(seq 1 "$waits"); do online && break; [ "$i" = "$waits" ] && { echo "máy $d không online"; exit 1; }; sleep 120; done
echo "$(date +%H:%M) $d online"
adb -s "$d" install -r "$APK" | tail -1
# App canh: tự mở lại Nhạc quán nếu bị tắt hẳn (kiểm 15 phút/lần + sau khi bật máy). Chạy một lần để lên lịch.
adb -s "$d" install -r "$(dirname "$APK")/../../../../../canh/build/outputs/apk/release/canh-release.apk" | tail -1
adb -s "$d" shell "dumpsys deviceidle whitelist +io.pandify.nhaccanh >/dev/null; am start -n io.pandify.nhaccanh/.ArmActivity >/dev/null"
# Thư mục nhạc PHẢI do app tạo (adb tạo ⇒ chủ là shell ⇒ app không đọc được): mở app trước, chờ thư mục xuất hiện.
adb -s "$d" shell "pm grant io.pandify.nhacquan android.permission.POST_NOTIFICATIONS; dumpsys deviceidle whitelist +io.pandify.nhacquan >/dev/null; appops set io.pandify.nhacquan RUN_ANY_IN_BACKGROUND allow; am start -n io.pandify.nhacquan/.StartActivity >/dev/null"
for i in 1 2 3 4 5 6 7 8 9 10; do adb -s "$d" shell "[ -d $D ]" && break; sleep 2; done
owner=$(adb -s "$d" shell "stat -c %U $D" | tr -d '\r'); [ "$owner" = shell ] && { echo "LỖI: $D do shell tạo — xoá Android/data/io.pandify.nhacquan rồi chạy lại"; exit 1; }
adb -s "$d" shell "rm -f $D/.tmp-*"
cd "$dir"
for f in *; do
  L=$(stat -f %z "$f")
  for try in 1 2 3 4 5 6 7 8; do
    R=$(adb -s "$d" shell "stat -c %s '$D/$f' 2>/dev/null" | tr -d '\r')
    [ "$R" = "$L" ] && { echo "OK $f"; break; }
    adb -s "$d" push "$f" "$D/.tmp-$f" 2>&1 | tail -1 && adb -s "$d" shell "mv '$D/.tmp-$f' '$D/$f'" \
      || { echo "lỗi $f lần $try ⇒ nối lại"; sleep 20; online; }
  done
done
adb -s "$d" shell "am start -n io.pandify.nhacquan/.StartActivity" >/dev/null; sleep 6
adb -s "$d" shell "ls -la $D; dumpsys notification --noredact | grep -A30 'pkg=io.pandify.nhacquan' | grep -m2 -E 'android.title=|android.text='"
echo "$(date +%H:%M) xong $d"
