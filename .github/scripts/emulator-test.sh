#!/usr/bin/env bash
# 가상 폰에서 여명을 직접 눌러 보는 점검. 화면은 shots/ 에, 결과는 shots/result.txt 에 남는다.
set -u
APK="$1"
PKG=app.yeomyeong
OUT=shots
mkdir -p "$OUT"
FAIL=0
ADB_BIN="$(command -v adb)"
adb() { timeout 45 "$ADB_BIN" "$@"; }
log() { echo "$*" | tee -a "$OUT/result.txt"; }
check() { if [ "$2" = "1" ]; then log "PASS  $1"; else log "FAIL  $1"; FAIL=1; fi; }
shot() { sleep "${2:-2}"; dismiss_anr; adb exec-out screencap -p > "$OUT/$1.png"; }
bc() { adb shell am broadcast -n "$PKG/.debug.DebugReceiver" -a "app.yeomyeong.debug.$1" >/dev/null; }
overlay_on() { adb shell dumpsys window windows | grep -c "YeomyeongOverlay" | awk '{print ($1>0)?1:0}'; }
resumed() { adb shell dumpsys activity activities | grep -E "topResumedActivity|mResumedActivity" | head -1; }
lock_active() {
  adb logcat -c; bc STATE; sleep 1
  adb logcat -d -s YM_TEST | grep -o "lock=[a-z]*" | tail -1 | grep -q "lock=true" && echo 1 || echo 0
}
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 1
  local xy
  xy=$(python3 - "$1" <<'EOF'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1]
root = ET.parse('/tmp/ui.xml').getroot()
parent = {c: p for p in root.iter() for c in p}
def clickable(n):
    while n is not None:
        if n.get('clickable') == 'true': return True
        n = parent.get(n)
    return False
nodes = sorted(root.iter('node'), key=lambda n: not clickable(n))
hit = [n for n in nodes if want in ((n.get('text') or '').strip(), (n.get('content-desc') or '').strip())]
hit = hit or [n for n in nodes if want in (n.get('text') or '') or want in (n.get('content-desc') or '')]
if hit:
    x1, y1, x2, y2 = map(int, re.findall(r'\d+', hit[0].get('bounds')))
    print((x1 + x2) // 2, (y1 + y2) // 2)
EOF
)
  [ -n "$xy" ] || return 1
  adb shell input tap $xy
}

# 가상 폰의 런처가 느려서 뜨는 "응답 없음" 창을 닫는다
dismiss_anr() {
  for i in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/anr.xml >/dev/null 2>&1 || return 0
    grep -q "isn't responding\|Wait" /tmp/anr.xml || return 0
    tap_text "Wait" >/dev/null 2>&1 || adb shell input keyevent KEYCODE_BACK
    sleep 2
  done
}
# 화면에 글자가 보이는지 (응답 없음 창을 치우며 몇 번 다시 본다)
has_text() {
  for i in 1 2 3 4; do
    dismiss_anr
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 && grep -q "$1" /tmp/ui.xml && { echo 1; return; }
    sleep 3
  done
  echo 0
}

# 막 켜진 가상 폰이 안정될 때까지 기다린다
adb wait-for-device
for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break; sleep 2; done
sleep 45
adb shell settings put global hide_error_dialogs 1
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true

adb install -r "$APK" || { log "FAIL  install"; exit 1; }
log "PASS  install"

# 1. 권한 없이 처음 열면 권한 안내가 나온다
adb shell am start -n "$PKG/.ui.MainActivity" >/dev/null
shot 01_setup 10
check "첫 실행에 권한 안내 화면" "$(has_text '사용 정보 접근')"
adb shell input swipe 540 1800 540 300 300; adb shell input swipe 540 1800 540 300 300
check "권한이 없으면 다 했어요 버튼 대신 안내" "$(has_text '필수 권한 3개를 먼저')"
shot 01b_setup_bottom 1

# 권한을 켠다 (실제 폰에서는 사용자가 안내를 따라 켠다)
adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
adb shell appops set "$PKG" GET_USAGE_STATS allow
adb shell dumpsys deviceidle whitelist +"$PKG" >/dev/null
adb shell pm grant "$PKG" android.permission.CAMERA
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS
adb shell am force-stop "$PKG"
adb shell am start -n "$PKG/.ui.MainActivity" >/dev/null
sleep 4
adb shell input swipe 540 1800 540 300 300; adb shell input swipe 540 1800 540 300 300
check "권한을 켜면 다 했어요 버튼" "$(has_text '다 했어요')"
shot 02_setup_done 1

# 2. 폰 안 사진 비교
adb logcat -c
bc MATCH
sleep 15
adb logcat -d -s YM_TEST | grep -E "MATCH|DISTINCT" | sed 's/^.*YM_TEST: //' | tee -a "$OUT/result.txt"
check "사진 비교 5쌍 모두 맞음" "$(adb logcat -d -s YM_TEST | grep -q 'MATCH_SUMMARY 5/5' && echo 1 || echo 0)"

# 3. 견본 사진·잠금을 넣고 첫 화면
bc SEED
sleep 2
adb shell am force-stop "$PKG"
adb shell am start -n "$PKG/.ui.MainActivity" >/dev/null
shot 03_home 8
tap_text "세면대" ; shot 04_target 3

# 4. 지금 잠가 보기
check "미션 사진 화면이 열림" "$(has_text '이 사진을 쓰는 잠금')"
tap_text "지금 잠가 보기" || bc LOCK
shot 05_locked 4
check "잠가 보기 후 덮개가 덮임" "$(overlay_on)"
check "잠금 상태가 저장됨" "$(lock_active)"

# 5. 홈 버튼
adb shell input keyevent KEYCODE_HOME
shot 06_after_home 3
check "홈 버튼 뒤에도 덮개 유지" "$(overlay_on)"

# 6. 다른 앱 열기 (파일 앱)
adb shell am start -a android.intent.action.GET_CONTENT -t "*/*" >/dev/null
shot 07_other_app 4
check "다른 앱을 열어도 덮개 유지" "$(overlay_on)"

# 7. 설정 앱은 잠금 화면이 다시 올라와야 한다
adb shell am start -a android.settings.SETTINGS >/dev/null
shot 08_settings 4
log "resumed after settings: $(resumed)"
check "설정 앱을 열면 잠금 화면이 다시 올라옴" "$(resumed | grep -q 'LockActivity' && echo 1 || echo 0)"

# 8. 전화 앱은 비켜 준다
adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell am start -a android.intent.action.DIAL >/dev/null
shot 09_dialer 4
check "전화 화면에서는 덮개를 치움" "$( [ "$(overlay_on)" = "0" ] && echo 1 || echo 0)"
adb shell input keyevent KEYCODE_HOME
shot 10_back_home 3
check "전화를 닫으면 다시 덮임" "$(overlay_on)"

# 10. 카메라 화면
bc OPEN_CAMERA
shot 11_camera 5
check "카메라 화면이 열리면 덮개를 치움" "$( [ "$(overlay_on)" = "0" ] && echo 1 || echo 0)"

# 11. 긴급 해제: 틀린 문장 → 맞는 문장
tap_text "긴급 해제" || bc OPEN_EMERGENCY
shot 12_emergency 3
tap_text "문장 적기"
sleep 1
adb shell input text "wake%sup%slater"
tap_text "긴급 해제하기" || { adb shell input keyevent KEYCODE_BACK; sleep 1; tap_text "긴급 해제하기"; }
shot 13_wrong 2
check "틀린 문장으로는 안 풀림" "$(lock_active)"
tap_text "wake up later"
adb shell input keyevent KEYCODE_MOVE_END
for i in 1 2 3 4 5; do adb shell input keyevent KEYCODE_DEL; done
adb shell input text "now%splease"
tap_text "긴급 해제하기" || { adb shell input keyevent KEYCODE_BACK; sleep 1; tap_text "긴급 해제하기"; }
shot 14_unlocked 3
check "직접 정한 문장으로 풀림" "$( [ "$(lock_active)" = "0" ] && echo 1 || echo 0)"
check "풀린 뒤 덮개 사라짐" "$( [ "$(overlay_on)" = "0" ] && echo 1 || echo 0)"
tap_text "닫기"
adb shell am start -n "$PKG/.ui.MainActivity" >/dev/null
shot 15_home_after 3
tap_text "설정" ; shot 16_settings 3
adb shell input keyevent KEYCODE_BACK
tap_text "기록 전체" ; shot 17_history 3
check "기록 화면에 달력이 보임" "$(has_text '사진으로 풂')"
tap_text "이전 달" ; shot 18_history_prev 2
adb shell input swipe 540 1700 540 500 400
shot 19_history_chart 2
check "요일별 시각 그래프가 보임" "$(has_text '요일별로 일어난 시각')"

adb logcat -d -b crash > "$OUT/crash.txt" 2>/dev/null
check "앱이 한 번도 죽지 않음" "$( grep -q "$PKG" "$OUT/crash.txt" && echo 0 || echo 1)"
log "DONE fail=$FAIL"
exit 0
