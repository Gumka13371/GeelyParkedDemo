#!/usr/bin/env bash
set -euo pipefail

package=com.example.geelyparked
image='system-images;android-35;google_apis;x86_64'
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
sudo setfacl -m "u:$(id -un):rw" /dev/kvm
sdkmanager --install "$image"
echo no | avdmanager create avd --name parked --package "$image"
emulator -avd parked -no-window -no-audio -no-snapshot -no-boot-anim \
    -gpu swiftshader_indirect -accel on > emulator.log 2>&1 &
trap 'adb emu kill >/dev/null 2>&1 || true' EXIT
timeout 150 adb wait-for-device
for attempt in {1..90}; do
    if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell input keyevent KEYCODE_MENU

launch() {
    adb logcat -c
    adb shell am start -W -S -n "$package/.MainActivity"
    sleep 4
    adb logcat -d -s AndroidRuntime:E
    adb shell pidof "$package" >/dev/null
    adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$package"
}

check_star() {
    adb shell uiautomator dump /sdcard/window.xml >/dev/null
    adb exec-out cat /sdcard/window.xml | python3 -c '
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.stdin)
star = root.find(".//node[@content-desc=\x27" + sys.argv[1] + "\x27]")
if star is None or star.get("enabled") != "true":
    raise SystemExit("Missing bookmark control: " + sys.argv[1])
x, y, right, bottom = map(int, re.findall(r"\d+", star.get("bounds")))
print((x+right)//2, (y+bottom)//2)
' "$1"
}

curl -fsSL --retry 2 -o previous.apk https://github.com/Gumka13371/GeelyParkedDemo/releases/download/v2.2/ParkedWeb.apk
echo '47cc2cce70a8ee1c4ba81baf899d39246d5f11fb42105d3a3d2da5fd7ba5c70d  previous.apk' | sha256sum -c
adb install previous.apk
launch || echo 'Previous version did not stay open'
adb uninstall "$package"

adb install ParkedWeb.apk
launch
read -r x y < <(check_star 'Добавить закладку')
adb shell input tap "$x" "$y"
sleep 1
check_star 'Удалить закладку'
adb install -r ParkedWeb.apk
launch
check_star 'Удалить закладку'
echo 'Launch and bookmark retention passed'
