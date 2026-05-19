#!/bin/bash
# ZhiPu API verification script — requires device connected via ADB
# API key stored in local.properties (gitignored)

set -e

DEVICE=${1:-218ad8d5}
ZHIPU_KEY="3f000493fbb4486789b8092fc7cdbba7.zya9k599o0S9aXbL"

echo "=== Clearing app data ==="
adb shell pm clear com.nazare.assistant

echo "=== Launching app ==="
adb shell am start -n com.nazare.assistant/.MainActivity
sleep 3

echo "=== Opening Settings ==="
adb shell input tap 84 203  # Menu
sleep 1
adb shell input tap 200 743  # Settings
sleep 2

echo "=== Selecting ZHIPU provider ==="
adb shell input tap 287 1006  # ZHIPU radio
sleep 1

echo "=== Entering API Key ==="
adb shell input tap 540 1585  # Token field
sleep 0.5
# Use keyevent to avoid input issues
adb shell input text "$ZHIPU_KEY"
sleep 1

echo "=== Saving token ==="
adb shell input swipe 540 1400 540 700 200
sleep 1
adb shell input tap 200 1780  # Save button
sleep 2

echo "=== Going back to Chat ==="
adb shell input tap 84 203  # Menu
sleep 1
adb shell input tap 200 407  # Chat
sleep 2

echo "=== Sending test message ==="
adb logcat -c
adb shell input tap 540 2113  # Input field
sleep 0.5
adb shell input text "hello zhipu"
sleep 0.5
adb shell input tap 960 1380  # Send (keyboard mode)
echo "Waiting for response..."
sleep 10

echo "=== Checking logs ==="
adb logcat -d | grep NAZARE | tail -8
