#!/bin/sh
# Builds the version to install: share/Buff-<version>.apk. Stops if it is not signed with its own key.
# Raise versionCode and versionName in app/build.gradle.kts first; a phone refuses an update with a lower number.
# signing/ is not in Git. It holds buff-friends.jks (alias "buff") and signing.properties with one line: password=...
set -e
[ -f signing/buff-friends.jks ] || { echo "The key is missing: signing/buff-friends.jks. An app signed with another key can't update the one from the Releases page."; exit 1; }
./gradlew assembleFriends -q --console=plain
apk=app/build/outputs/apk/friends/app-friends.apk
tools=$(ls -d "$LOCALAPPDATA"/Android/Sdk/build-tools/* | tail -1)
"$tools/apksigner.bat" verify --print-certs "$apk" | grep -q "CN=Buff" || { echo "Not signed with the right key"; exit 1; }
version=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
mkdir -p share; cp "$apk" "share/Buff-$version.apk"; ls -l "share/Buff-$version.apk" | awk '{printf "%.1f MB ", $5/1048576}'; echo "share/Buff-$version.apk"
