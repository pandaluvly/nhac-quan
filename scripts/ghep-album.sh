#!/usr/bin/env bash
# Ghép một album thành MỘT file MP3 320 CBR liền mạch, mỗi bài cân về cùng độ to.
#   ghep-album.sh <thư mục album> <file ra .mp3> [LUFS đích, mặc định -18]
# - Giữ đúng thứ tự bài (sắp theo tên file).
# - ffmpeg bỏ phần đệm im lặng của LAME ở từng bài nguồn ⇒ các bài nối không hở.
# - Chỉ nhân một hệ số âm lượng cho cả bài (không nén, không limiter, không đổi tần số mẫu);
#   hệ số bị chặn để đỉnh thật (true peak) không vượt -1 dBTP ⇒ không vỡ tiếng.
# - Mã hoá MP3 đúng một lần, ở 320 kbps CBR (tua chính xác cho lịch phát chung nhiều máy).
set -euo pipefail
src="$1"; out="$2"; T="${3:--18}"; CEIL=-1.0

files=()
# BO = mẫu tên bài cần bỏ (grep -E), vd bài toàn lời nói không hợp nhạc nền quán.
while IFS= read -r f; do files+=("$f"); done < <(find "$src" -type f -name '*.mp3' | sort | { if [ -n "${BO:-}" ]; then grep -vE "$BO"; else cat; fi; })
[ ${#files[@]} -gt 0 ] || { echo "không có mp3 trong $src"; exit 1; }

tmp="$(mktemp -d "${TMPDIR:-/tmp}/ghep.XXXX")"; trap 'rm -rf "$tmp"' EXIT
# Đo song song (8 bài một lúc).
for i in "${!files[@]}"; do
  ffmpeg -nostdin -hide_banner -nostats -i "${files[$i]}" -map 0:a:0 -af ebur128=peak=true -f null - 2>&1 | sed -n '/Summary:/,$p' > "$tmp/$i" &
  [ $(( (i+1) % 8 )) = 0 ] && wait
done; wait
args=(); fc=""; cat=""
for i in "${!files[@]}"; do
  f="${files[$i]}"
  m=$(cat "$tmp/$i")
  I=$(echo "$m" | awk '/^ *I:/{print $2; exit}')
  P=$(echo "$m" | awk '/^ *Peak:/{print $2; exit}')
  G=$(awk -v t="$T" -v i="$I" -v p="$P" -v c="$CEIL" 'BEGIN{g=t-i; if (p+g>c) g=c-p; printf "%.2f", g}')
  printf '%7s LUFS  đỉnh %6s  chỉnh %+6s dB  ⇒ %7s LUFS  %s\n' "$I" "$P" "$G" "$(awk -v i="$I" -v g="$G" 'BEGIN{printf "%.1f", i+g}')" "$(basename "$f")"
  args+=(-i "$f")
  fc+="[$i:a:0]volume=${G}dB:precision=double,aformat=sample_fmts=fltp:sample_rates=44100:channel_layouts=stereo[a$i];"
  cat+="[a$i]"
done
fc+="${cat}concat=n=${#files[@]}:v=0:a=1[out]"
ffmpeg -nostdin -hide_banner -loglevel error -y "${args[@]}" -filter_complex "$fc" -map '[out]' -map_metadata -1 \
  -c:a libmp3lame -b:a 320k -compression_level 0 -metadata title="$(basename "$out" .mp3 | sed 's/^[0-9]* //')" \
  -f mp3 "$out.part"
mv "$out.part" "$out"
echo "XONG $(basename "$out") — $(ffprobe -v error -show_entries format=duration -of csv=p=0 "$out" | cut -d. -f1) giây"
