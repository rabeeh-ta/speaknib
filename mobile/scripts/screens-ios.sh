#!/bin/sh
# Goes through the first run in the iPhone simulator and takes a picture of each screen: screens-ios.sh Speaknib.app folder
# Needs Maestro (https://maestro.mobile.dev).
set -e
app="$1"
mkdir -p "$2"
out="$(cd "$2" && pwd)"
flow="$(cd "$(dirname "$0")" && pwd)/screens-ios.yaml"

# the biggest phone of the newest system: the App Store scales its pictures down for the others
phone=$(xcrun simctl list devices available -j | python3 -c '
import json, re, sys
all = [(tuple(map(int, re.findall(r"\d+", system.rsplit(".", 1)[1]))), d["name"], d["udid"])
       for system, devices in json.load(sys.stdin)["devices"].items() if "iOS" in system
       for d in devices if d["name"].endswith("Pro Max")]
print(max(all)[2])')
xcrun simctl boot "$phone"
xcrun simctl bootstatus "$phone" -b >/dev/null
xcrun simctl status_bar "$phone" override --time 9:41 --batteryState charged --batteryLevel 100 --wifiBars 3 --cellularBars 4
xcrun simctl install "$phone" "$app"
xcrun simctl privacy "$phone" grant microphone com.speaknib.www
xcrun simctl spawn "$phone" defaults write -g AppleKeyboards -array com.speaknib.www.keyboard "en_US@sw=QWERTY;hw=Automatic"
cd "$out"
# the first start on a rented Mac takes minutes
export MAESTRO_DRIVER_STARTUP_TIMEOUT=600000 MAESTRO_CLI_NO_ANALYTICS=1
maestro --device "$phone" test --test-output-dir "$out/run" "$flow" || { xcrun simctl io "$phone" screenshot "$out/failed.png"; exit 1; }
# it keeps them in a folder of its own for each run
find "$out/run" -name "[0-9]-*.png" -exec cp {} "$out" \;
rm -r "$out/run"
ls "$out"/1-hello.png "$out"
