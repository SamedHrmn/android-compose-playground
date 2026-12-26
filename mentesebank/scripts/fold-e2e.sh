#!/usr/bin/env bash
# Moves the emulator's hinge at every step of a transfer, then kills the process twice.
# Covers what an instrumented test cannot: the real hinge sensor and real process death.
#
#   ./gradlew installDebug && ANDROID_HOME=/path/to/sdk scripts/fold-e2e.sh
#
# Needs one running foldable emulator. Erases the data of the demo app.
set -euo pipefail
export MSYS_NO_PATHCONV=1

APP=com.samedhrmn.mentesebank
ADB="${ADB:-${ANDROID_HOME:+$ANDROID_HOME/platform-tools/}adb}"

sh_() { "$ADB" shell "$@" | tr -d '\r'; }
fail() { echo "FAIL  $1" >&2; exit 1; }
pass() { echo "ok    $1"; }
# Reads everything before matching. "command | grep -q" would break the pipe and trip pipefail.
contains() { local all; all=$(cat); [[ "$all" =~ $1 ]]; }

# --- Screen -----------------------------------------------------------------------------------

screen() { "$ADB" exec-out uiautomator dump /dev/tty 2>/dev/null | tr '>' '\n'; }

# Prints the line of the node with this test tag, waiting for it to appear.
node() {
  local line i
  for i in $(seq 1 25); do
    line=$(screen | grep "resource-id=\"$1\"" | sed -n 1p || true)
    if [ -n "$line" ]; then printf '%s\n' "$line"; return 0; fi
    sleep 0.4
  done
  fail "\"$1\" is not on the screen"
}
text() { node "$1" | sed -E 's/.* text="([^"]*)".*/\1/'; }
absent() { ! screen | contains "resource-id=\"$1\""; }
tap() {
  local line; line=$(node "$1")
  sh_ input tap "$(sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' <<<"$line" \
    | awk '{ print int(($1 + $3) / 2), int(($2 + $4) / 2) }')"
  sleep 0.7
}
hide_keyboard() {
  if sh_ dumpsys input_method | contains 'mInputShown=true'; then sh_ input keyevent BACK; sleep 0.7; fi
}

# --- Device -----------------------------------------------------------------------------------

wake() { sh_ "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard"; }
fold_locked() { "$ADB" emu fold >/dev/null; }
fold() { fold_locked; wake; sleep 2; }
unfold() { "$ADB" emu unfold >/dev/null; wake; sleep 2; }
launch() { sh_ am start -W -n "$APP/.MainActivity" >/dev/null; sleep 1; }
start_clean() { sh_ pm clear "$APP" >/dev/null; launch; }

# What Android does to a background app when it needs memory. Saved state is kept.
kill_in_background() {
  local before; before=$(sh_ pidof "$APP")
  sh_ input keyevent HOME; sleep 3
  sh_ am kill "$APP"; sleep 1
  [ -z "$(sh_ pidof "$APP" || true)" ] || fail "the process is still alive"
  launch
  [ "$(sh_ pidof "$APP")" != "$before" ] || fail "the process was not replaced"
}

# --- Transfer ---------------------------------------------------------------------------------

open_form() { tap account_everyday; tap send_money; node transfer_form >/dev/null; }
fill_form() {
  tap recipient_kerem
  tap amount; sh_ input text 1250,50; hide_keyboard
  tap note; sh_ input text Kira; hide_keyboard
}
check_form() {
  [[ "$(text amount)" == *1250,50* ]] || fail "$1: the amount is lost"
  [[ "$(text note)" == *Kira* ]] || fail "$1: the note is lost"
  pass "form is intact after $1"
}
sms_code() { text sms | grep -oE '[0-9]{6}'; }
seconds_left() { text countdown | grep -oE '[0-9]+:[0-9]{2}' | awk -F: '{ print $1 * 60 + $2 }'; }
start_countdown() { SHOWN=$(seconds_left); SINCE=$(date +%s); }
check_countdown() {
  local now left expected
  left=$(seconds_left); now=$(date +%s); expected=$((SHOWN - (now - SINCE)))
  # Reading the screen through adb takes a moment, hence the tolerance.
  (( left >= expected - 4 && left <= expected + 4 )) || fail "$1: countdown shows $left, expected about $expected"
  pass "countdown kept running through $1 ($SHOWN s -> $left s)"
}
type_code() { tap code; sh_ input text "$1"; hide_keyboard; }
choose() { tap demo_menu; tap "scenario_$1"; sleep 0.7; }
ledger() { sh_ run-as "$APP" cat files/fake-server/ledger.json; }
payments() { ledger | grep -oE '"phase":"COMPLETED"' | wc -l | tr -d ' '; }
check_paid_once() {
  node completed >/dev/null
  [ "$(payments)" = 1 ] || fail "$1: the server recorded $(payments) payments"
  # 48,250.75 - 1,250.50
  ledger | contains '"balance":4700025' || fail "$1: wrong balance"
  pass "exactly one payment after $1"
}

echo "== Fold and unfold at every step"
unfold; start_clean
node no_account >/dev/null; fold; node accounts_list >/dev/null; absent no_account || fail "two panes while closed"
pass "accounts: one pane closed, two panes open"; unfold
tap account_everyday; fold; node movements >/dev/null; absent accounts_list || fail "two panes while closed"
unfold; node movements >/dev/null; node accounts_list >/dev/null; pass "detail: one pane closed, two panes open"
tap send_money; fill_form
fold; check_form "fold"; unfold; check_form "unfold"
tap continue; node sms >/dev/null; start_countdown
CODE=$(sms_code); type_code "$CODE"
fold; check_countdown "fold"; [ "$(sms_code)" = "$CODE" ] || fail "a new code was sent"
unfold; check_countdown "unfold"
tap confirm; fold; check_paid_once "folding on the code screen"
unfold; node completed >/dev/null; tap done; node movements >/dev/null; pass "result survives unfold"

echo "== Locked fold while the bank is working"
start_clean; choose SLOW; open_form; fill_form; tap continue; type_code "$(sms_code)"
tap confirm; fold_locked; sleep 4
sh_ dumpsys window | contains 'isKeyguardShowing=true' || fail "the phone did not lock"
if sh_ dumpsys activity activities | contains "topResumedActivity=ActivityRecord[^}]*$APP"; then fail "the app is still in front"; fi
wake; sleep 1; check_paid_once "a locked fold"
unfold

echo "== Process death on the form and on the code screen"
start_clean; open_form; fill_form
kill_in_background; check_form "process death"
tap continue; node sms >/dev/null; start_countdown; CODE=$(sms_code); type_code "$CODE"
kill_in_background; check_countdown "process death"
node confirm | contains 'enabled="false"' || fail "the one-time code was written to disk"
pass "the code has to be typed again"
type_code "$(sms_code)"; tap confirm; check_paid_once "process death"

echo "== Swiped away while the result is unknown"
start_clean; choose ANSWER_LOST; open_form; fill_form; tap continue; type_code "$(sms_code)"
tap confirm; node unknown >/dev/null
sh_ am force-stop "$APP"; launch
tap unresolved; check_paid_once "force stop with an unknown result"

echo "All checks passed on $(sh_ getprop ro.boot.qemu.avd_name) ($(sh_ wm size | tail -1))"
