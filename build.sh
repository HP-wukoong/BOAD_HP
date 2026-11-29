#!/usr/bin/env bash
# Build Ban phim BS Viet: javac -> dex (dx qua dex2jar) -> apktool (tai nguyen) -> ky APK
# Dung: KEYSTORE=... KS_PASS=... ./build.sh   (can JDK 17+, internet lan dau de tai cong cu)
set -euo pipefail
cd "$(dirname "$0")"
T=.tools; mkdir -p $T
[ -f $T/apktool.jar ] || curl -sSL -o $T/apktool.jar https://github.com/iBotPeaches/Apktool/releases/download/v2.10.0/apktool_2.10.0.jar
[ -d $T/dex-tools-v2.4 ] || { curl -sSL -o $T/d2j.zip https://github.com/pxb1988/dex2jar/releases/download/v2.4/dex-tools-v2.4.zip && unzip -qo $T/d2j.zip -d $T; }
[ -f $T/android34.jar ] || curl -sSL -o $T/android34.jar https://raw.githubusercontent.com/Reginer/aosp-android-jar/main/android-34/android.jar
[ -f $T/uber.jar ] || curl -sSL -o $T/uber.jar https://github.com/patrickfav/uber-apk-signer/releases/download/v1.3.0/uber-apk-signer-1.3.0.jar
VER=$(grep versionName proj/apktool.yml | awk '{print $2}' | tr -d "'")
rm -rf build && mkdir -p build/classes
javac --release 8 -nowarn -encoding UTF-8 -cp $T/android34.jar -d build/classes src/vn/hp/bskey/*.java
(cd build/classes && jar cf ../app.jar vn)
sh $T/dex-tools-v2.4/d2j-jar2dex.sh -f -o build/classes.dex build/app.jar
java -jar $T/apktool.jar b proj -o build/res.apk
python3 - <<'PY'
import zipfile
zin=zipfile.ZipFile('build/res.apk'); zout=zipfile.ZipFile('build/unsigned.apk','w',zipfile.ZIP_DEFLATED)
for it in zin.infolist():
    ni=zipfile.ZipInfo(it.filename,date_time=(2026,1,1,0,0,0))
    ni.compress_type=zipfile.ZIP_STORED if it.filename in('resources.arsc',) or it.filename.endswith('.ttf') else zipfile.ZIP_DEFLATED
    zout.writestr(ni,zin.read(it.filename))
ni=zipfile.ZipInfo('classes.dex',date_time=(2026,1,1,0,0,0)); ni.compress_type=zipfile.ZIP_DEFLATED
zout.writestr(ni,open('build/classes.dex','rb').read()); zout.close()
PY
java -jar $T/uber.jar -a build/unsigned.apk -o build/out --ks "$KEYSTORE" --ksAlias vnkey --ksPass "$KS_PASS" --ksKeyPass "$KS_PASS"
cp build/out/unsigned-aligned-signed.apk "build/BanPhim_BS_Viet_v$VER.apk"
echo "OK -> build/BanPhim_BS_Viet_v$VER.apk"
