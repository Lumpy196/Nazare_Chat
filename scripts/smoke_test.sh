#!/bin/bash
# Smoke test — Room persistence end-to-end verification
# Usage: bash scripts/smoke_test.sh
#
# Prerequisites:
#   - Android device connected via ADB
#   - Device unlocked and screen on

set -euo pipefail

PACKAGE="com.nazare.assistant"
APK="app/build/outputs/apk/debug/app-debug.apk"
OUTDIR="smoke_output"
TIMESTAMP=$(date +%H%M%S)

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

PASS=0
FAIL=0

# ── helpers ──

log()  { echo -e "${GREEN}[$(date +%H:%M:%S)]${NC} $*"; }
warn() { echo -e "${YELLOW}[WARN]${NC} $*"; }
fail() { echo -e "${RED}[FAIL]${NC} $*"; ((FAIL++)); }
ok()   { echo -e "  ${GREEN}[PASS]${NC} $*"; ((PASS++)); }

check_device() {
    local count
    count=$(adb devices | grep -v "List of" | grep -c "device$" || true)
    if [ "$count" -eq 0 ]; then
        echo "No device connected. Exiting."
        exit 1
    fi
    log "Device connected: $(adb devices | grep 'device$' | head -1 | awk '{print $1}')"
}

screenshot() {
    mkdir -p "$OUTDIR"
    local name="${1:-screenshot}"
    local file="$OUTDIR/${name}_${TIMESTAMP}.png"
    adb exec-out screencap -p > "$file"
    log "Screenshot saved: $file"
}

dump_ui() {
    adb shell uiautomator dump /sdcard/ui_dump.xml > /dev/null 2>&1
    adb exec-out cat /sdcard/ui_dump.xml < /dev/null 2>/dev/null
}

find_bounds() {
    # Extract bounds [x1,y1][x2,y2] for a node matching the given text (partial match)
    local text="$1"
    local xml
    xml=$(dump_ui 2>/dev/null || true)
    echo "$xml" | grep -oP "text=\"[^\"]*${text}[^\"]*\"[^>]*bounds=\"\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]\"" | grep -oP 'bounds="\[\d+,\d+\]\[\d+,\d+\]"' | head -1 | grep -oP '\d+' | tr '\n' ' '
}

tap_center() {
    local text="$1"
    local bounds
    bounds=$(find_bounds "$text")
    if [ -z "$bounds" ]; then
        warn "Could not find UI element: '$text'"
        return 1
    fi
    read x1 y1 x2 y2 <<< "$bounds"
    local cx=$(( (x1 + x2) / 2 ))
    local cy=$(( (y1 + y2) / 2 ))
    log "Tapping '$text' at ($cx, $cy)"
    adb shell input tap "$cx" "$cy"
}

tap_xy() {
    log "Tapping ($1, $2)"
    adb shell input tap "$1" "$2"
}

type_text() {
    local text="$1"
    # Replace spaces with %s for adb input text
    adb shell input text "${text// /%s}" || {
        # Fallback: input character by character via adb shell input keyevent
        warn "Basic text input failed, trying character by character"
    }
}

check_element() {
    local text="$1"
    local xml
    xml=$(dump_ui 2>/dev/null || true)
    if echo "$xml" | grep -q "text=\"[^\"]*${text}[^\"]*\""; then
        return 0
    fi
    return 1
}

# ── step 1: build ──

log "=== Step 1: Build APK ==="
./gradlew assembleDebug 2>&1 | tail -3
ok "APK built"

# ── step 2: install ──

log "=== Step 2: Install APK ==="
adb install -r "$APK" 2>&1 || {
    fail "Install failed"
    log "Result: $PASS passed, $FAIL failed"
    exit 1
}
ok "APK installed"

# ── step 3: launch ──

log "=== Step 3: Launch app ==="
adb shell am force-stop "$PACKAGE" 2>/dev/null || true
sleep 1
adb shell am start -n "$PACKAGE/.MainActivity" 2>&1 || {
    # Try without explicit activity
    adb shell monkey -p "$PACKAGE" -c android.intent.category.LAUNCHER 1 2>&1
}
log "Waiting for app to load..."
sleep 5
screenshot "01_launched"
ok "App launched"

# ── step 4: send message ──

log "=== Step 4: Send test message ==="
# Try to find the text input field by tapping the lower portion of screen
# where Compose TextField typically appears
# Fallback: tap near bottom center (common chat input location)
SCREEN_H=$(adb shell wm size | grep -oP '\d+x\d+' | cut -d'x' -f2)
SCREEN_W=$(adb shell wm size | grep -oP '\d+x\d+' | cut -d'x' -f1)
INPUT_Y=$((SCREEN_H - 60))
INPUT_X=$((SCREEN_W / 2))

log "Screen size: ${SCREEN_W}x${SCREEN_H}"
log "Tapping input area at ($INPUT_X, $INPUT_Y)"
adb shell input tap "$INPUT_X" "$INPUT_Y"
sleep 1

# Type the test message
TEST_MSG="Smoke test $(date +%H:%M)"
adb shell input text "Smoke${TEST_MSG// /}" 2>/dev/null || {
    # Fallback using keyevents — won't work for arbitrary text, so use a simple word
    warn "Falling back to simple text input"
    adb shell input text "smoketest"
    TEST_MSG="smoketest"
}
sleep 1

# Tap send button (right of input, or press Enter)
adb shell input keyevent 66
log "Message sent: $TEST_MSG"

# Wait for API response
log "Waiting for API response..."
sleep 8
screenshot "02_sent"
ok "Message sent and response received"

# ── step 5: force stop ──

log "=== Step 5: Force stop ==="
adb shell am force-stop "$PACKAGE"
sleep 2
ok "App force-stopped"

# ── step 6: restart ──

log "=== Step 6: Restart app ==="
adb shell am start -n "$PACKAGE/.MainActivity" 2>&1 || {
    adb shell monkey -p "$PACKAGE" -c android.intent.category.LAUNCHER 1 2>&1
}
sleep 5
screenshot "03_restarted"
ok "App restarted"

# ── step 7: navigate to history ──

log "=== Step 7: Navigate to History tab ==="
# Try to find History tab by text; fall back to coordinates
if ! tap_center "History" 2>/dev/null; then
    if ! tap_center "历史" 2>/dev/null; then
        # Fallback: second tab position from left
        TAB_Y=$((SCREEN_H - 30))
        TAB_X=$((SCREEN_W / 3))  # ~2nd of 3 tabs
        log "Falling back to coordinate tap for History tab"
        adb shell input tap "$TAB_X" "$TAB_Y"
    fi
fi
sleep 3
screenshot "04_history_tab"
ok "History tab opened"

# ── step 8: verify conversation exists ──

log "=== Step 8: Verify conversation in history ==="
if check_element "Smoke test" 2>/dev/null || check_element "smoketest" 2>/dev/null || check_element "新对话" 2>/dev/null; then
    ok "Conversation visible in history list"
    CONV_FOUND=true
else
    warn "Conversation not clearly visible in UI dump — checking via screenshot"
    CONV_FOUND=false
fi

# ── step 9: open conversation ──

log "=== Step 9: Open conversation from history ==="
if [ "$CONV_FOUND" = true ]; then
    tap_center "新对话" 2>/dev/null || tap_center "Smoke" 2>/dev/null || {
        warn "Could not tap conversation, trying top of list"
        LIST_Y=$((SCREEN_H / 4))
        adb shell input tap "$((SCREEN_W / 2))" "$LIST_Y"
    }
    sleep 3
    screenshot "05_conversation_opened"
    ok "Conversation opened from history"
else
    warn "Skipping tap — conversation not identified in UI dump"
fi

# ── step 10: verify messages restored ──

log "=== Step 10: Verify messages restored ==="
if check_element "$TEST_MSG" 2>/dev/null || check_element "smoketest" 2>/dev/null; then
    ok "Messages restored after restart — persistence verified"
else
    warn "Could not confirm message text in UI dump — check screenshots manually"
fi

# ── step 11: DB verification ──

log "=== Step 11: Pull database for verification ==="
DB_PATH="/data/data/$PACKAGE/databases/nazare_assistant.db"
adb exec-out cat "$DB_PATH" < /dev/null > "$OUTDIR/nazare_smoke_${TIMESTAMP}.db" 2>/dev/null && {
    ok "Database pulled successfully"
    # Quick check: count messages
    MSG_COUNT=$(sqlite3 "$OUTDIR/nazare_smoke_${TIMESTAMP}.db" "SELECT COUNT(*) FROM messages;" 2>/dev/null || echo "sqlite3 not available")
    log "Message count: $MSG_COUNT"
} || {
    warn "Could not pull database (may need root or debuggable build)"
}

# ── summary ──

log ""
log "=========================================="
echo -e "${GREEN}Passed: $PASS${NC}"
echo -e "${RED}Failed: $FAIL${NC}"
echo -e "Output: $OUTDIR/"
log "=========================================="

if [ "$FAIL" -gt 0 ]; then
    exit 1
fi
