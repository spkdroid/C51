#!/usr/bin/env bash
#
# Starts the mock server, boots an emulator if none is running, installs the debug app and sets
# the emulator up so the app shows offers near a chosen city.
#
#   scripts/install.sh                     # Toronto, port 8080
#   scripts/install.sh --city vancouver
#   scripts/install.sh --lat 45.50 --lng -73.57
#   scripts/install.sh --avd Pixel_9_API_37 --port 9090
#   scripts/install.sh --set-location --city montreal   # just move the device and reopen the app
#   scripts/install.sh --stop              # stop the mock server (and the emulator, if this script booted it)
#
# Works in Git Bash on Windows, and on macOS and Linux.

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
STATE_DIR="$ROOT/build/install"
PACKAGE="com.check.coupon"

PORT=8080
CITY="toronto"
LAT=""
LNG=""
AVD=""
STOP=false
SET_LOCATION_ONLY=false

usage() {
  sed -n '3,12p' "$0" | sed 's/^# \{0,1\}//'
  exit "${1:-0}"
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --city) CITY="$2"; shift 2 ;;
    --lat) LAT="$2"; shift 2 ;;
    --lng) LNG="$2"; shift 2 ;;
    --avd) AVD="$2"; shift 2 ;;
    --port) PORT="$2"; shift 2 ;;
    --stop) STOP=true; shift ;;
    --set-location) SET_LOCATION_ONLY=true; shift ;;
    -h|--help) usage 0 ;;
    *) echo "Unknown option: $1" >&2; usage 1 ;;
  esac
done

log()  { printf '\033[1;34m==>\033[0m %s\n' "$*"; }
fail() { printf '\033[1;31mError:\033[0m %s\n' "$*" >&2; exit 1; }

# --- Locations ------------------------------------------------------------------------------------

if [[ -z "$LAT" || -z "$LNG" ]]; then
  [[ -n "$LAT$LNG" ]] && fail "--lat and --lng go together"
  case "$CITY" in
    toronto)       LAT=43.6532; LNG=-79.3832 ;;
    vancouver)     LAT=49.2827; LNG=-123.1207 ;;
    montreal)      LAT=45.5019; LNG=-73.5674 ;;
    mountain-view) LAT=37.4220; LNG=-122.0841 ;;
    *) fail "Unknown city '$CITY'. Use toronto, vancouver, montreal or mountain-view, or pass --lat/--lng." ;;
  esac
fi

# --- Android SDK ----------------------------------------------------------------------------------

find_sdk() {
  local dir="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
  if [[ -z "$dir" && -f "$ROOT/local.properties" ]]; then
    dir="$(sed -n 's/^sdk\.dir=//p' "$ROOT/local.properties" | sed 's/\\:/:/g; s/\\\\/\//g')"
  fi
  [[ -z "$dir" ]] && fail "Android SDK not found. Set ANDROID_HOME."
  # Git Bash: turn C:\Users\... into /c/Users/...
  command -v cygpath >/dev/null && dir="$(cygpath -u "$dir")"
  echo "$dir"
}

SDK="$(find_sdk)"
EXE=""; [[ "${OS:-}" == "Windows_NT" ]] && EXE=".exe"

ADB="$SDK/platform-tools/adb$EXE"
[[ -x "$ADB" ]] || ADB="$(command -v adb || true)"
[[ -n "$ADB" ]] || fail "adb not found in $SDK/platform-tools"

# sdkmanager can leave the current emulator in a folder like emulator-2; take the newest one.
find_emulator() {
  local best="" best_version="0"
  for dir in "$SDK"/emulator*; do
    [[ -x "$dir/emulator$EXE" ]] || continue
    local version
    version="$(sed -n 's/^Pkg\.Revision=//p' "$dir/source.properties" 2>/dev/null || true)"
    version="${version:-0}"
    if [[ -z "$best" || "$(printf '%s\n%s\n' "$best_version" "$version" | sort -V | tail -1)" == "$version" ]]; then
      best="$dir/emulator$EXE"; best_version="$version"
    fi
  done
  echo "$best"
}

# --- Stop -----------------------------------------------------------------------------------------

stop_all() {
  if [[ -f "$STATE_DIR/mock-server.pid" ]]; then
    local pid; pid="$(cat "$STATE_DIR/mock-server.pid")"
    if kill "$pid" 2>/dev/null; then log "Stopped mock server (pid $pid)"; fi
    rm -f "$STATE_DIR/mock-server.pid"
  else
    log "No mock server started by this script"
  fi
  if "$ADB" get-state >/dev/null 2>&1; then
    for provider in gps network; do
      "$ADB" shell cmd location providers remove-test-provider "$provider" >/dev/null 2>&1 || true
    done
  fi
  if [[ -f "$STATE_DIR/emulator.serial" ]]; then
    local serial; serial="$(cat "$STATE_DIR/emulator.serial")"
    "$ADB" -s "$serial" emu kill >/dev/null 2>&1 && log "Stopped emulator $serial"
    rm -f "$STATE_DIR/emulator.serial"
  fi
}

# The emulator's console `geo fix` doesn't reach the GPS stack on recent system images, so the
# location is injected through test providers instead. Fused Location reads them like real ones.
set_location() {
  "$ADB" shell cmd location set-location-enabled true
  "$ADB" shell appops set com.android.shell android:mock_location allow
  for provider in gps network; do
    "$ADB" shell cmd location providers add-test-provider "$provider" >/dev/null 2>&1 || true
    "$ADB" shell cmd location providers set-test-provider-enabled "$provider" true
    "$ADB" shell cmd location providers set-test-provider-location "$provider" --location "$LAT,$LNG" --accuracy 20
  done
  "$ADB" emu geo fix "$LNG" "$LAT" >/dev/null 2>&1 || true   # also move the emulator's own GPS (longitude first)
}

restart_app() {
  "$ADB" shell am force-stop "$PACKAGE"
  "$ADB" shell am start -n "$PACKAGE/.MainActivity" >/dev/null
}

if $STOP; then stop_all; exit 0; fi

if $SET_LOCATION_ONLY; then
  log "Moving the device to $LAT, $LNG"
  set_location
  restart_app
  exit 0
fi

mkdir -p "$STATE_DIR"
command -v java >/dev/null || [[ -n "${JAVA_HOME:-}" ]] || fail "Java not found. Install JDK 17 or newer."

# --- 1. Mock server -------------------------------------------------------------------------------

server_up() { curl -sf "http://localhost:$PORT/health" >/dev/null 2>&1; }

if server_up; then
  log "Mock server already running on port $PORT"
else
  log "Building the mock server"
  (cd "$ROOT" && ./gradlew -q :mock-server:installDist)
  BIN="$ROOT/mock-server/build/install/mock-server/bin/mock-server"
  log "Starting the mock server on port $PORT (log: build/install/mock-server.log)"
  nohup "$BIN" --port "$PORT" >"$STATE_DIR/mock-server.log" 2>&1 &
  echo $! >"$STATE_DIR/mock-server.pid"
  for _ in $(seq 1 60); do server_up && break; sleep 1; done
  server_up || fail "Mock server didn't start. See build/install/mock-server.log"
fi

# --- 2. Emulator ----------------------------------------------------------------------------------

running_emulator() { "$ADB" devices | awk '/^emulator-[0-9]+\tdevice$/ { print $1; exit }'; }

SERIAL="${ANDROID_SERIAL:-$(running_emulator)}"
if [[ -n "$SERIAL" ]]; then
  log "Using running emulator $SERIAL"
else
  EMULATOR="$(find_emulator)"
  [[ -n "$EMULATOR" ]] || fail "No emulator in $SDK. Install it with: sdkmanager emulator"
  if [[ -z "$AVD" ]]; then
    AVD="$("$EMULATOR" -list-avds 2>/dev/null | grep -v '^INFO' | head -1 | tr -d '\r')"
    [[ -n "$AVD" ]] || fail "No emulator (AVD) found. Create one in Android Studio's Device Manager, or pass --avd."
  fi
  log "Booting emulator '$AVD'"
  nohup "$EMULATOR" -avd "$AVD" -no-snapshot-save -no-boot-anim >"$STATE_DIR/emulator.log" 2>&1 &
  "$ADB" wait-for-device
  SERIAL="$(running_emulator)"
  [[ -n "$SERIAL" ]] || { sleep 5; SERIAL="$(running_emulator)"; }
  [[ -n "$SERIAL" ]] || fail "Emulator didn't come up. See build/install/emulator.log"
  echo "$SERIAL" >"$STATE_DIR/emulator.serial"
  printf '    waiting for boot'
  for _ in $(seq 1 150); do
    [[ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == "1" ]] && break
    printf '.'; sleep 2
  done
  echo
  [[ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == "1" ]] || fail "Emulator didn't finish booting"
  # boot_completed fires before the launcher is up; launching the app too early on a cold boot
  # tends to trip "System UI isn't responding".
  for _ in $(seq 1 30); do
    "$ADB" -s "$SERIAL" shell dumpsys window 2>/dev/null | grep -i 'mCurrentFocus' | grep -qi launcher && break
    sleep 2
  done
fi
export ANDROID_SERIAL="$SERIAL"
SDK_INT="$("$ADB" shell getprop ro.build.version.sdk | tr -d '\r')"

# --- 3. App ---------------------------------------------------------------------------------------

log "Building and installing the debug app"
(cd "$ROOT" && ./gradlew -q :app:installDebug "-Pcoupon.debugBaseUrl=http://10.0.2.2:$PORT/")

# --- 4. Device setup ------------------------------------------------------------------------------

log "Granting permissions"
"$ADB" shell pm grant "$PACKAGE" android.permission.ACCESS_FINE_LOCATION
"$ADB" shell pm grant "$PACKAGE" android.permission.ACCESS_COARSE_LOCATION
if [[ "$SDK_INT" -ge 37 ]]; then
  # Android 17 blocks private addresses like 10.0.2.2 without this.
  "$ADB" shell pm grant "$PACKAGE" android.permission.ACCESS_LOCAL_NETWORK
fi

log "Turning on location and moving the device to $LAT, $LNG"
set_location

log "Launching the app"
restart_app

cat <<EOF

Done. The app on $SERIAL should list offers near $LAT, $LNG.

  Offers near a point:  curl "http://localhost:$PORT/c51/coupons.php?lat=$LAT&lng=$LNG"
  Move the device:      scripts/install.sh --set-location --city vancouver
  Server scenarios:     curl -X POST http://localhost:$PORT/_mock/scenario/error
  Stop everything:      scripts/install.sh --stop
EOF
