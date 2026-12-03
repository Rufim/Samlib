#!/bin/bash
# Ручной сбор baseline-профиля на устройстве с root (эмулятор google_apis + `adb root`).
# Нужен там, где :app:generateBaselineProfile не работает: Android 37+ (benchmark не понимает
# новый вывод `pm dump-profiles`) и прошивки, добавляющие extras в ответ `am broadcast` (ZTE/Nubia).
# Использование: baselineprofile/collect-with-root.sh <serial>   (устройство должно иметь сеть)
set -euo pipefail

SERIAL="${1:?serial устройства, например emulator-5554}"
ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
A="adb -s $SERIAL"
PKG=ru.samlib.client.bp
APK="$ROOT_DIR/app/build/outputs/apk/nonMinifiedRelease/app-nonMinifiedRelease.apk"
OUT="$ROOT_DIR/app/src/main/generated/baselineProfiles/baseline-prof.txt"

(cd "$ROOT_DIR" && ./gradlew --console=plain -q :app:assembleNonMinifiedRelease)
$A root >/dev/null
$A wait-for-device

dumpui() { $A shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; $A exec-out cat /sdcard/ui.xml; }
center() {
  python3 -I -c '
import sys, re
x = sys.stdin.read(); q = sys.argv[1]
for m in re.finditer(r"<node [^>]*>", x):
    n = m.group(0)
    t = (re.search(r" text=\"([^\"]*)\"", n) or [None, ""])[1]
    d = (re.search(r" content-desc=\"([^\"]*)\"", n) or [None, ""])[1]
    if q in t or q == d:
        b = list(map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups()))
        print((b[0] + b[2]) // 2, (b[1] + b[3]) // 2); break
' "$1"
}
waitfor() {
  for _ in $(seq 1 30); do
    c=$(dumpui | center "$1"); [ -n "$c" ] && { echo "$c"; return 0; }; sleep 1
  done
  return 1
}

$A install -r "$APK" >/dev/null
$A shell cmd package compile --reset $PKG >/dev/null
$A shell pm clear $PKG >/dev/null

# Сценарий: запуск → лента «Новинки» → прокрутка → открытие произведения → прокрутка → назад.
for it in 1 2 3; do
  $A shell am force-stop $PKG
  $A shell am start -W -n $PKG/ru.samlib.client.MainActivity >/dev/null
  waitfor "k • " >/dev/null || { echo "лента не загрузилась (итерация $it)" >&2; exit 1; }
  $A shell input swipe 540 1800 540 600 200; sleep 1
  $A shell input swipe 540 600 540 1800 200; sleep 1
  $A shell input tap $(dumpui | center "k • ")
  if waitfor "Поиск по книге" >/dev/null; then
    sleep 2
    $A shell input swipe 540 1800 540 600 200; sleep 1
    $A shell input swipe 540 1800 540 600 200; sleep 1
    $A shell input keyevent KEYCODE_BACK
    waitfor "k • " >/dev/null || true
  fi
done

$A shell kill -s SIGUSR1 "$($A shell pidof $PKG | tr -d '\r')"
sleep 3
$A shell pm dump-profiles --dump-classes-and-methods $PKG >/dev/null
$A exec-out cat /data/misc/profman/$PKG-primary.prof.txt | sort -u > "$OUT"
$A uninstall $PKG >/dev/null || true
echo "Сохранено правил: $(wc -l < "$OUT") → $OUT"
