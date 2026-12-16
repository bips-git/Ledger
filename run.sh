#!/usr/bin/env bash
# ./run.sh            build the release APK (shrunk, smooth; signed with the local debug key)
# ./run.sh install    build, install on the USB-connected phone (keeps app data), restart the app
# ./run.sh debug ...  same, but a debug build (faster to build, slower on the phone)
set -euo pipefail
cd "$(dirname "$0")"
source ~/Android/env.sh
VARIANT=release
if [ "${1:-}" = debug ]; then VARIANT=debug; shift; fi
TASK=assemble${VARIANT^}
gradle --console=plain -q "$TASK"
APK=app/build/outputs/apk/$VARIANT/app-$VARIANT.apk
echo "Built $APK ($(du -h "$APK" | cut -f1))"
if [ "${1:-}" = install ]; then
  adb install -r "$APK"
  adb shell am force-stop com.bipul.ledger
  adb shell am start -n com.bipul.ledger/.MainActivity
fi
