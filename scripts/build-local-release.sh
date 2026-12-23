#!/usr/bin/env bash
# Build the same source using the standalone Android toolchain; never store the signing password here.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_PLATFORM_JAR:?API 35 android.jar}"
: "${ANDROID_BUILD_TOOLS:?Android SDK build-tools}"
: "${ECJ_JAR:?Eclipse ECJ compiler}"
: "${HA_RELEASE_KEYSTORE:?Private project keystore path outside source tree}"
: "${HA_RELEASE_SIGNING_PASS:?Private environment variable}"
: "${OUTPUT_APK:?Output APK path}"
out=build/local-release
mkdir -p "$out"/{gen,classes,dex}
"$ANDROID_BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o "$out/res.zip"
python3 - <<'PY'
from pathlib import Path
import re
g=Path('app/build.gradle').read_text()
code=re.search(r'versionCode (\d+)',g).group(1)
name=re.search(r"versionName '([^']+)'",g).group(1)
s=Path('app/src/main/AndroidManifest.xml').read_text()
# Standalone aapt2 has no Gradle build-type merger. Explicitly disable debugging.
s=s.replace('android:allowBackup="false"','android:allowBackup="false" android:debuggable="false"')
s=s.replace('<manifest xmlns:android="http://schemas.android.com/apk/res/android">',f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="info.kolsms.hadoorcontrol" android:versionCode="{code}" android:versionName="{name}">\n    <uses-sdk android:minSdkVersion="30" android:targetSdkVersion="35"/>')
Path('build/local-release/AndroidManifest.xml').write_text(s)
PY
"$ANDROID_BUILD_TOOLS/aapt2" link -I "$ANDROID_PLATFORM_JAR" --manifest "$out/AndroidManifest.xml" --java "$out/gen" -o "$out/resources.apk" "$out/res.zip"
java -jar "$ECJ_JAR" -1.8 -proc:none -encoding UTF-8 -bootclasspath "$ANDROID_PLATFORM_JAR:$ANDROID_BUILD_TOOLS/core-lambda-stubs.jar" -d "$out/classes" $(find app/src/main/java "$out/gen" -name '*.java')
"$ANDROID_BUILD_TOOLS/d8" --min-api 30 --lib "$ANDROID_PLATFORM_JAR" --output "$out/dex" $(find "$out/classes" -name '*.class')
cp "$out/resources.apk" "$out/unsigned.apk"
(cd "$out/dex" && zip -q ../unsigned.apk classes.dex)
"$ANDROID_BUILD_TOOLS/zipalign" -f -p 4 "$out/unsigned.apk" "$out/aligned.apk"
"$ANDROID_BUILD_TOOLS/apksigner" sign --ks "$HA_RELEASE_KEYSTORE" --ks-key-alias ha-door-control --ks-pass env:HA_RELEASE_SIGNING_PASS --out "$OUTPUT_APK" "$out/aligned.apk"
"$ANDROID_BUILD_TOOLS/apksigner" verify --verbose --print-certs "$OUTPUT_APK"
