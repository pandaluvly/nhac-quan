#!/usr/bin/env bash
# Đổi bộ nhạc trên một máy Android gần như không ngắt nhạc:
#   1. chép từng file dưới tên ẩn ".tmp-<tên>" (app bỏ qua file bắt đầu bằng ".") — nhạc cũ vẫn phát;
#   2. đủ hết + khớp dung lượng ⇒ một lệnh: xoá nhạc cũ, đổi tên file mới, mở lại Nhạc quán.
#   doi-nhac.sh <ip:5555> <thư mục nhạc>
set -uo pipefail
d="$1"; dir="$2"
D=/sdcard/Android/data/io.pandify.nhacquan/files/nhac
re() { adb disconnect "$d" >/dev/null 2>&1; timeout 20 adb connect "$d" >/dev/null 2>&1; }
cd "$dir"
for f in *.mp3; do
  L=$(stat -f %z "$f"); ok=0
  for try in 1 2 3 4 5 6 7 8; do
    R=$(adb -s "$d" shell "stat -c %s '$D/.tmp-$f' 2>/dev/null" | tr -d '\r')
    [ "$R" = "$L" ] && { echo "$(date +%H:%M) OK $f"; ok=1; break; }
    adb -s "$d" push "$f" "$D/.tmp-$f" 2>&1 | tail -1 || { echo "lỗi $f lần $try ⇒ nối lại"; sleep 20; re; }
  done
  [ $ok = 1 ] || { echo "THẤT BẠI $f — nhạc cũ vẫn giữ nguyên"; exit 1; }
done
# Đổi trong một lệnh shell trên máy.
cmd="cd $D && for f in *; do case \"\$f\" in .tmp-*) ;; *) rm -f \"\$f\";; esac; done"
for f in *.mp3; do cmd+=" && mv '.tmp-$f' '$f'"; done
cmd+=" && am start -n io.pandify.nhacquan/.StartActivity >/dev/null"
adb -s "$d" shell "$cmd" || { echo "LỖI lúc đổi tên"; exit 1; }
sleep 8
adb -s "$d" shell "ls -la $D; dumpsys notification --noredact | grep -A30 'pkg=io.pandify.nhacquan' | grep -m2 -E 'android.title=|android.text='; dumpsys audio | grep -m1 'u/pid:.*state:'"
echo "$(date +%H:%M) XONG $d"
