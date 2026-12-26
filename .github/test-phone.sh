#!/usr/bin/env bash
set -euo pipefail

package=com.example.geelyparked
image='system-images;android-35;google_apis;x86_64'
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
export ANDROID_USER_HOME="$RUNNER_TEMP/android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
sudo setfacl -m "u:$(id -un):rw" /dev/kvm
sdkmanager --install "$image"
echo no | avdmanager create avd --name parked --package "$image" --path "$ANDROID_AVD_HOME/parked.avd"
test -f "$ANDROID_AVD_HOME/parked.ini"
adb start-server
emulator -accel-check
emulator -avd parked -port 5554 -no-window -no-audio -no-snapshot -no-boot-anim \
    -gpu swiftshader -accel on -camera-back none -camera-front none > emulator.log 2>&1 &
emulator_pid=$!
trap 'status=$?; if [[ $status != 0 ]]; then timeout 8 adb logcat -d -s AndroidRuntime:E || true; tail -30 emulator.log; fi; adb emu kill >/dev/null 2>&1 || true' EXIT
export ANDROID_SERIAL=emulator-5554
for attempt in {1..60}; do
    kill -0 "$emulator_pid"
    if adb get-state 2>/dev/null | grep -q '^device$'; then break; fi
    sleep 2
done
adb devices
adb get-state | grep -q '^device$'
for attempt in {1..90}; do
    if [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; then break; fi
    sleep 2
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell input keyevent KEYCODE_MENU
adb shell wm density 160
adb shell wm size 720x1280
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 2

launch() {
    adb logcat -c
    adb shell am start -W -S -n "$package/.MainActivity"
    sleep 4
    adb logcat -d -s AndroidRuntime:E
    adb shell pidof "$package" >/dev/null
    adb shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | grep -F "$package"
}

find_control() {
    printf 'Checking %s=%s\n' "$1" "$2" >&2
    for attempt in 1 2 3; do
        adb shell rm -f /sdcard/window.xml || continue
        timeout 25 adb shell uiautomator dump /sdcard/window.xml >/dev/null || continue
        if adb shell test -s /sdcard/window.xml; then break; fi
        sleep 1
    done
    adb shell test -s /sdcard/window.xml || return 1
    adb exec-out cat /sdcard/window.xml | python3 -c '
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.stdin)
attribute, value, *expected_text = sys.argv[1:]
control = next((node for node in root.iter("node")
                if node.get(attribute, "").casefold() == value.casefold()
                and node.get("enabled") == "true"), None)
if control is None:
    raise SystemExit("Missing control: " + value)
if expected_text and control.get("text") != expected_text[0]:
    raise SystemExit("Unexpected control text: " + str(control.get("text")))
x, y, right, bottom = map(int, re.findall(r"\d+", control.get("bounds")))
print((x+right)//2, (y+bottom)//2)
' "$@"
}

tap_control() {
    local coordinates x y
    coordinates="$(find_control "$@")"
    read -r x y <<< "$coordinates"
    adb shell input tap "$x" "$y"
}

curl -fsSL --retry 2 -o previous.apk https://github.com/Gumka13371/GeelyParkedDemo/releases/download/v2.6/ParkedWeb.apk
echo 'f7992758fb64db34871b1fe21de514f6eeab2bb50780daa6a0b822a48eddb3ad  previous.apk' | sha256sum -c
adb install previous.apk
launch
tap_control content-desc 'Открыть YouTube'
sleep 3
tap_control content-desc 'Добавить закладку'
sleep 1
find_control content-desc 'Удалить закладку'
adb install -r ParkedWeb.apk
launch
mkdir -p previews
find_control content-desc 'Поиск в интернете'
find_control content-desc 'Версия 2.7' '2.7'
adb exec-out screencap -p > previews/start.png
tap_control content-desc 'Открыть YouTube'
sleep 3
tap_control content-desc 'Действия браузера'
find_control text 'Удалить закладку'
adb shell input keyevent KEYCODE_BACK
find_control content-desc 'Открыть YouTube'

tap_control content-desc 'Действия браузера'
tap_control text 'Стартовая страница'
find_control content-desc 'Поиск в интернете'
tap_control content-desc 'Назад'
find_control content-desc 'Действия браузера'
tap_control content-desc 'Вперёд'
find_control content-desc 'Поиск в интернете'
tap_control content-desc 'Назад'

tap_control content-desc 'Новая вкладка'
find_control content-desc 'Вкладка: Новая вкладка'
if find_control content-desc 'Назад' >/dev/null 2>&1; then
    echo 'A new tab inherited another tab’s history' >&2
    exit 1
fi
tap_control content-desc 'Вкладка: YouTube'
tap_control content-desc 'Открыть панель вкладок'
find_control content-desc 'Миниатюра вкладки YouTube'
if find_control text '+ Новая вкладка' >/dev/null 2>&1; then
    echo 'The drawer duplicates the new tab button' >&2
    exit 1
fi
adb exec-out screencap -p > previews/tabs.png
tap_control content-desc 'Закрыть вкладку Новая вкладка'
adb shell input keyevent KEYCODE_BACK
find_control content-desc 'Открыть панель вкладок'
if find_control content-desc 'Вкладка: Новая вкладка' >/dev/null 2>&1; then
    echo 'Closed tab is still in the rail' >&2
    exit 1
fi
tap_control content-desc 'Действия браузера'
find_control text 'Удалить закладку'
adb shell input keyevent KEYCODE_BACK
tap_control content-desc 'Новая вкладка'
tap_control content-desc 'Поиск в интернете'
adb shell input text 'Parked%sWeb%ssmoke%stest'
tap_control content-desc 'Найти'
sleep 2
adb shell uiautomator dump /sdcard/window.xml >/dev/null
adb exec-out cat /sdcard/window.xml | python3 -c '
import sys, xml.etree.ElementTree as ET
from urllib.parse import parse_qs, urlsplit
address = ET.parse(sys.stdin).find(".//node[@content-desc=\x27Поиск или адрес\x27]")
if address is None:
    raise SystemExit("Missing address field")
url = urlsplit(address.get("text", ""))
if url.hostname in ("www.google.com", "consent.google.com") and url.path != "/search":
    url = urlsplit(parse_qs(url.query).get("continue", [""])[0])
if url.hostname != "www.google.com" or parse_qs(url.query).get("q") != ["Parked Web smoke test"]:
    raise SystemExit("Search query did not open: " + address.get("text", ""))
'
echo 'Upgrade from 2.6, bookmarks, per-tab navigation, single new-tab button and search passed'
