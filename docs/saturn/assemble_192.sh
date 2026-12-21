#!/bin/bash
# Assemble the Saturn orbit shot: frames 1-192 at 24 fps, with the audio bed.
# Usage: bash assemble_192.sh /downloads/frames192 /downloads/saturn_192f_24fps
# Needs: f_0001.png .. f_0192.png in the frames dir, saturn_bed.wav in /downloads.
set -e
DIR="${1:-/downloads/frames192}"
OUT="${2:-/downloads/saturn_192f_24fps}"
BED="/downloads/saturn_bed.wav"

echo "frames in $DIR: $(ls "$DIR"/f_*.png 2>/dev/null | wc -l)"
missing=""
for i in $(seq -f "%04g" 1 192); do
  [ -f "$DIR/f_$i.png" ] || missing="$missing f_$i"
done
if [ -n "$missing" ]; then echo "MISSING:$missing"; exit 1; fi

# f_0107 on Drive is truncated; the shipped master substitutes f_0106 in its place.
if ! python3 -c "from PIL import Image; Image.open('$DIR/f_0107.png').load()" 2>/dev/null; then
  echo "f_0107 will not decode - substituting a copy of f_0106 (same as the 175-frame master)"
  cp "$DIR/f_0106.png" "$DIR/f_0107.png"
fi

# Guard against a half-written PNG anywhere in the range.
bad=0
for f in "$DIR"/f_*.png; do
  python3 -c "from PIL import Image; Image.open('$f').load()" 2>/dev/null || { echo "BAD $f"; bad=1; }
done
[ "$bad" = "0" ] || { echo "fix the bad frames first"; exit 1; }

ffmpeg -y -framerate 24 -i "$DIR/f_%04d.png" \
  -c:v libx264 -preset slow -crf 18 -pix_fmt yuv420p -movflags +faststart \
  "${OUT}.mp4"

if [ -f "$BED" ]; then
  ffmpeg -y -i "${OUT}.mp4" -i "$BED" -c:v copy -c:a aac -b:a 192k -shortest \
    "${OUT}_sound.mp4"
  echo "with sound: ${OUT}_sound.mp4"
fi

ffprobe -v error -show_entries format=duration,size -show_entries stream=codec_name,width,height,r_frame_rate \
  -of default=noprint_wrappers=1 "${OUT}.mp4"
