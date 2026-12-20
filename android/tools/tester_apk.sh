#!/bin/zsh
# A tester APK from the current commit: tests first, the answers on a free phone (tools/e2e; a fail stops the build, no free
# phone is only said), then a release build, checked and copied to <repo>/apk/. A phone that was used gets the new APK.
#   zsh android/tools/tester_apk.sh "one line: what is new"
# Raise versionCode and versionName in android/app/build.gradle.kts and commit before running it.
set -e
NOTE="$1"; [ -n "$NOTE" ] || { echo "say what is new: tester_apk.sh \"...\""; exit 1; }
ROOT=${0:A:h:h:h}; cd $ROOT
[ -z "$(git status --porcelain -- android)" ] || { echo "commit android/ first: an APK must match a commit"; exit 1; }
cd android
: ${JAVA_HOME:="/Applications/Android Studio.app/Contents/jbr/Contents/Home"}; export JAVA_HOME
sh ./gradlew -q :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
E2E=0; python3 tools/e2e/run.py --apk app/build/outputs/apk/debug/app-debug.apk --out $ROOT/docs/E2E_AUTO.md || E2E=$?
[ $E2E != 1 ] || { echo "the answers on the phone fell below their floor: docs/E2E_AUTO.md"; exit 1; }
VN=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts); VC=$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' app/build.gradle.kts)
SDK=${ANDROID_HOME:-$HOME/Library/Android/sdk}; BT=$(ls -d $SDK/build-tools/* | tail -1)
APK=app/build/outputs/apk/release/app-release.apk
$BT/apksigner verify $APK
OUT=$ROOT/apk/AnuLM-$VN.apk
[ ! -e $OUT ] || { echo "$OUT exists: raise the version"; exit 1; }
cp $APK $OUT; cp $APK $ROOT/apk/AnuLM-latest.apk
mkdir -p $ROOT/apk/mapping; cp app/build/outputs/mapping/release/mapping.txt $ROOT/apk/mapping/$VN.txt   # to read a tester's crash
SHA=$(git rev-parse --short HEAD); SIZE=$(( $(stat -f %z $OUT) / 1000000 ))
print -r -- "| $VN ($VC) | $(date '+%d %b %Y %H:%M') | $SHA | $SIZE MB | $NOTE |" >> $ROOT/apk/CHANGELOG.md
PHONE=$(adb devices | awk '$2=="device" && $1 !~ /^emulator/ {print $1; exit}')
if [ $E2E = 0 ]; then adb -s $PHONE install -r -d $OUT | tail -1; else echo "the answers were NOT checked on a phone"; fi
echo "$OUT ($SIZE MB, commit $SHA)"
