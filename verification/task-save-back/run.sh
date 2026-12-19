#!/usr/bin/env bash
set -euo pipefail
mode="${1:?expected baseline or candidate}"
case "$mode" in
  baseline) success=BASELINE_BACK_DISCARDS_EDITOR_DURING_WRITE;;
  candidate) success=TASK_BACK_BLOCKED_DRAFT_RETAINED_AND_RETRY_SAVED;;
  *) exit 2;;
esac
package=com.bossxor.harugyeol.savebackverification
apk=build/task-save-back/app-artifacts/outputs/apk/debug/app-debug.apk
serial="${ANDROID_SERIAL:-}"
if [[ -z "$serial" ]]; then
  mapfile -t devices < <(adb devices | awk '$2=="device" {print $1}')
  [[ "${#devices[@]}" -eq 1 ]]
  serial="${devices[0]}"
fi
[[ "$serial" =~ ^emulator-[0-9]+$ ]]
adb() { command adb -s "$serial" "$@"; }
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
[[ "$(adb shell am get-current-user | tr -d '\r')" == 0 ]]
aapt=$(find "${ANDROID_SDK_ROOT:-${ANDROID_HOME:?}}/build-tools" -name aapt2 -type f | sort -V | tail -1)
permissions=$("$aapt" dump permissions "$apk")
grep -Fq "$package" <<<"$permissions"
blocked='android\.permission\.(INTERNET|REQUEST_INSTALL_PACKAGES|UPDATE_PACKAGES_WITHOUT_USER_ACTION)'
if grep -Eq "$blocked" <<<"$permissions"; then
  echo 'Refusing an APK with network or installer permissions' >&2
  exit 1
fi
installed=$(adb shell pm path "$package" || true)
if grep -q '^package:' <<<"$installed"; then
  echo 'Refusing an already installed verification package' >&2
  exit 1
fi
installed_by_probe=0
cleanup() {
  if [[ "$installed_by_probe" == 1 ]]; then adb uninstall "$package" >/dev/null 2>&1 || true; fi
  adb shell wm size reset >/dev/null 2>&1 || true
  adb shell wm density reset >/dev/null 2>&1 || true
}
trap cleanup EXIT
adb shell wm size 720x1280
adb shell wm density 360
adb install --user 0 "$apk"
installed_by_probe=1
installed_permissions=$(adb shell dumpsys package "$package")
if grep -Eq "$blocked" <<<"$installed_permissions"; then
  echo 'Refusing to launch a package with network or installer permissions' >&2
  exit 1
fi
out=$(adb shell am instrument -w --user 0 -e expected "$mode" "$package/com.bossxor.harugyeol.verification.TaskSaveBackInstrumentation")
printf '%s\n' "$out"
grep -Fq "status=$success" <<<"$out"
grep -Fq 'INSTRUMENTATION_CODE: -1' <<<"$out"
