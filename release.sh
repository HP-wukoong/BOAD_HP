#!/usr/bin/env bash
# Phat hanh ban moi:  KS_FILE_PASS='mat-khau-giai-ma' ./release.sh 1.2.0 "Ghi chu thay doi"
# - tang versionCode, build + ky bang khoa cu (giai ma signing/release.jks.enc),
# - chep APK vao releases/, cap nhat update.json -> ban phim tren may se tu bao co ban moi.
set -euo pipefail
cd "$(dirname "$0")"
NAME="$1"; NOTES="${2:-}"
: "${KS_FILE_PASS:?Can bien KS_FILE_PASS de giai ma khoa ky}"
OLD=$(grep versionCode proj/apktool.yml | grep -o "[0-9]\+")
CODE=$((OLD + 1))
sed -i "s/versionCode: '[0-9]*'/versionCode: '$CODE'/; s/versionName: .*/versionName: $NAME/" proj/apktool.yml
KS=$(mktemp --suffix=.jks)
trap 'rm -f "$KS"' EXIT
openssl enc -d -aes-256-cbc -pbkdf2 -iter 200000 -in signing/release.jks.enc -out "$KS" -pass pass:"$KS_FILE_PASS"
KEYSTORE="$KS" KS_PASS=vnkey123 ./build.sh
APK="GBOAD_HP_v$NAME.apk"
cp "build/$APK" releases/
SHA=$(sha256sum "releases/$APK" | cut -d' ' -f1)
python3 - "$CODE" "$NAME" "$APK" "$SHA" "$NOTES" <<'PY'
import json, sys
c, n, apk, sha, notes = sys.argv[1:]
try: old = json.load(open("update.json"))
except Exception: old = {}
old.update({"versionCode": int(c), "versionName": n,
           "apk": "https://raw.githubusercontent.com/HP-wukoong/BOAD_HP/main/releases/" + apk,
           "sha256": sha, "notes": notes})
old.setdefault("statsDb", "")
old["owner"] = "Nguyễn Hồ Hoài Phúc"
json.dump(old, open("update.json", "w"), ensure_ascii=False, indent=2)
PY
echo "Xong v$NAME (code $CODE). Them dong vao CHANGELOG.md roi: git add -A && git commit -m 'v$NAME' && git push"
