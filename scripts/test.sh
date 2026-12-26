#!/bin/sh
# Runs every test. Device tests uninstall the app afterwards, so they are pinned to the
# virtual phone and must never run on the real one, where they would erase the workout log.
export ANDROID_SERIAL="${TEST_EMULATOR:-emulator-5554}"
case "$ANDROID_SERIAL" in emulator-*) ;; *) echo "Refusing to test on a real phone"; exit 1 ;; esac
adb="$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
n=0; until [ "$("$adb" -s "$ANDROID_SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = 1 ]; do
  n=$((n+1)); [ $n -gt 40 ] && { echo "Virtual phone is not running"; exit 1; }; sleep 2
done
rm -rf app/build/test-results app/build/outputs/androidTest-results
./gradlew testDebugUnitTest connectedDebugAndroidTest --console=plain -q --continue 2>&1 | grep -vE '^\s+at |^$' | head -40
grep -ohE '<testsuite [^>]*' app/build/test-results/testDebugUnitTest/*.xml app/build/outputs/androidTest-results/connected/debug/*.xml |
  grep -oE '(tests|failures|errors)="[0-9]+"' | paste - - -
