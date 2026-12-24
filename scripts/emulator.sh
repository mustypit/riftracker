#!/usr/bin/env bash
# A real Android phone in a cloud session, without KVM: Google's emulator in slow software mode.
#   scripts/emulator.sh 28    small and usable: boots in ~3 min, taps answer in seconds (360x780 dp)
#   scripts/emulator.sh 35    Pixel 9a size (1080x2424, 420 dpi), camera hole, gestures, Android 15:
#                             boots in ~9 min, slower
# Boots it in the background and returns once it's ready. Then use adb:
#   adb install -r app/build/outputs/apk/debug/app-debug.apk        (~1.5 min; needs assembleDebug)
#   adb shell am start -W -n io.github.mustypit.rifttracker/.ui.MainActivity
#   adb shell input tap X Y; adb exec-out screencap -p > shot.png   (wait 5-15 s in between)
#   adb emu kill
# Too slow to judge smoothness. Don't run Gradle beside it. Long `input text` loses letters.
set -euo pipefail
API=${1:-28}
export ANDROID_HOME=${ANDROID_HOME:-/opt/android-sdk} ANDROID_AVD_HOME=${ANDROID_AVD_HOME:-$HOME/.android/avd}
export ANDROID_I_WANT_MY_TCG=yes   # the emulator's own switch to run without a hardware accelerator
BIN=$ANDROID_HOME/cmdline-tools/latest/bin; ADB=$ANDROID_HOME/platform-tools/adb
IMAGE="system-images;android-$API;default;x86_64"; NAME=rift$API
mkdir -p "$ANDROID_AVD_HOME"
(yes || true) | "$BIN/sdkmanager" emulator "$IMAGE" >/dev/null
# avdmanager has no Pixel 9a; the Pixel 9 has the same screen.
echo no | "$BIN/avdmanager" create avd -n "$NAME" -k "$IMAGE" -d "$([ "$API" = 28 ] && echo pixel || echo pixel_9)" -f >/dev/null
SIZE=(); MEMORY=6144
if [ "$API" = 28 ]; then SIZE=(-skin 720x1560); MEMORY=3072; fi
LOG=${TMPDIR:-/tmp}/emulator-$API.log
nohup "$ANDROID_HOME/emulator/emulator" -avd "$NAME" -accel off -no-window -no-audio -no-boot-anim -no-snapshot \
  -no-metrics -gpu swiftshader_indirect -memory "$MEMORY" -cores 4 -no-sim "${SIZE[@]}" > "$LOG" 2>&1 &
PID=$!
for _ in $(seq 180); do
  kill -0 $PID 2>/dev/null || { tail -5 "$LOG"; exit 1; }
  [ "$(timeout 8 "$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break
  sleep 5
done
[ "$(timeout 8 "$ADB" shell getprop sys.boot_completed | tr -d '\r')" = 1 ] || { echo "Not up after 15+ minutes: $LOG"; exit 1; }
"$ADB" shell settings put global hide_error_dialogs 1   # "System UI isn't responding" popups
if [ "$API" = 28 ]; then
  "$ADB" shell "wm density 320; cmd overlay enable com.android.internal.display.cutout.emulation.tall"
else
  "$ADB" shell "cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
    cmd overlay enable com.android.internal.emulation.pixel_8; cmd overlay enable com.android.systemui.emulation.pixel_8"
  # These keep stalling in software mode and slow everything else down.
  for p in phone bluetooth providers.telephony messaging calendar deskclock quicksearchbox; do
    "$ADB" shell pm disable-user --user 0 com.android.$p >/dev/null 2>&1 || true
  done
fi
echo "Android $("$ADB" shell getprop ro.build.version.release | tr -d '\r') is up (log: $LOG)"
