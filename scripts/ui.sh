#!/bin/bash
# Drives the app on the virtual phone. Source it, then: tap "Text" | seen "Text" | shot name
ADB="${ADB:-$LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe}"
export MSYS_NO_PATHCONV=1
a(){ "$ADB" -s "${TEST_EMULATOR:-emulator-5554}" "$@"; }
# Many phones are 360 units wide; the virtual phone's own setting would be 412 and hide things that don't fit.
likephone(){ a shell wm density 480; }
dump(){ a exec-out uiautomator dump /dev/tty 2>/dev/null | sed 's/<node/\n<node/g'; }
tap(){ local n="${2:-1}" b; b=$(dump | grep -F -e "text=\"$1\"" -e "content-desc=\"$1\"" | sed -n "${n}p" | grep -oE 'bounds="[^"]*"' | grep -oE '[0-9]+' | tr '\n' ' ')
  [ -z "$b" ] && { echo "NOT FOUND: $1"; return 1; }; set -- $b; a shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 0.8; }
seen(){ dump | grep -qF "$1" && echo "ok: $1" || echo "MISSING: $1"; }
texts(){ dump | grep -oE 'text="[^"]+"' | sed 's/^text=//'; }
shot(){ a exec-out screencap -p > "app/build/$1.png"; }
# sheet out.png a b c: puts those shots side by side
sheet(){ local out="$1" n=$(($#-1)) t="$(cygpath -m "$PWD")/app/build"; shift
  { echo '<body style="margin:0;display:flex;gap:8px;background:#777">'; for s in "$@"; do echo "<img style='width:430px' src='file:///${t// /%20}/$s.png'>"; done; } > app/build/sheet.html
  "/c/Program Files/Google/Chrome/Application/chrome.exe" --headless=new --disable-gpu --hide-scrollbars --allow-file-access-from-files --user-data-dir="$t/chrome" --window-size=$((n*438)),956 --screenshot="$t/$out" "file:///${t// /%20}/sheet.html" >/dev/null 2>&1; }
