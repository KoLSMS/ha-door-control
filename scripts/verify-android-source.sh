#!/usr/bin/env bash
# Independent unsigned build using the official Android SDK and JDK, with no Maven dependencies.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Android SDK is required}"
compile_sdk=$(sed -nE 's/^[[:space:]]*compileSdk ([0-9]+)$/\1/p' app/build.gradle)
: "${compile_sdk:?compileSdk missing}"
tools="$ANDROID_HOME/build-tools/${compile_sdk}.0.0"
platform="$ANDROID_HOME/platforms/android-${compile_sdk}/android.jar"
out=build/ci-unsigned
rm -rf "$out"
mkdir -p "$out"/{gen,classes,dex}
"$tools/aapt2" compile --dir app/src/main/res -o "$out/res.zip"
python3 - <<'PY'
from pathlib import Path
import re
g=Path('app/build.gradle').read_text()
code=re.search(r'versionCode (\d+)',g).group(1)
name=re.search(r"versionName '([^']+)'",g).group(1)
min_sdk=re.search(r'minSdk (\d+)',g).group(1)
target_sdk=re.search(r'targetSdk (\d+)',g).group(1)
s=Path('app/src/main/AndroidManifest.xml').read_text()
s=s.replace('android:allowBackup="false"','android:allowBackup="false" android:debuggable="false"')
s=s.replace('<manifest xmlns:android="http://schemas.android.com/apk/res/android">',f'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="info.kolsms.hadoorcontrol" android:versionCode="{code}" android:versionName="{name}">\n    <uses-sdk android:minSdkVersion="{min_sdk}" android:targetSdkVersion="{target_sdk}"/>')
Path('build/ci-unsigned/AndroidManifest.xml').write_text(s)
PY
"$tools/aapt2" link -I "$platform" --manifest "$out/AndroidManifest.xml" --java "$out/gen" -o "$out/resources.apk" "$out/res.zip"
mapfile -t sources < <(find app/src/main/java "$out/gen" -type f -name '*.java' | sort)
javac -source 8 -target 8 -encoding UTF-8 -proc:none -bootclasspath "$platform:$tools/core-lambda-stubs.jar" -d "$out/classes" "${sources[@]}"
mapfile -t classes < <(find "$out/classes" -type f -name '*.class' | sort)
"$tools/d8" --min-api 30 --lib "$platform" --output "$out/dex" "${classes[@]}"
cp "$out/resources.apk" "$out/unsigned.apk"
(cd "$out/dex" && TZ=UTC touch -t 200001010000 classes.dex && zip -X -q ../unsigned.apk classes.dex)
"$tools/zipalign" -f -p 4 "$out/unsigned.apk" "$out/aligned.apk"
"$tools/aapt2" dump badging "$out/aligned.apk" | grep -F "name='info.kolsms.hadoorcontrol'"
"$tools/aapt2" dump badging "$out/aligned.apk" | grep -F "targetSdkVersion:'$(sed -nE 's/^[[:space:]]*targetSdk ([0-9]+)$/\1/p' app/build.gradle)'"
test -s "$out/dex/classes.dex"
