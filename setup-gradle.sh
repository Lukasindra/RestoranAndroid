#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
[ ! -f "$ROOT/gradle/wrapper/gradle-wrapper.jar" ] || { echo 'Gradle Wrapper sudah ada.'; exit 0; }
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
URL=https://services.gradle.org/distributions/gradle-8.7-bin.zip
curl -fL "$URL" -o "$TMP/gradle.zip"
SHA=$(curl -fsSL "$URL.sha256" | tr -d '[:space:]')
if command -v sha256sum >/dev/null 2>&1; then ACTUAL=$(sha256sum "$TMP/gradle.zip" | cut -d ' ' -f 1); else ACTUAL=$(shasum -a 256 "$TMP/gradle.zip" | cut -d ' ' -f 1); fi
[ "$SHA" = "$ACTUAL" ] || { echo 'Checksum Gradle tidak cocok.' >&2; exit 1; }
unzip -q "$TMP/gradle.zip" -d "$TMP"
mkdir "$TMP/project"
printf "rootProject.name = 'wrapper-bootstrap'\n" > "$TMP/project/settings.gradle"
"$TMP/gradle-8.7/bin/gradle" -p "$TMP/project" wrapper --gradle-version 8.7 --distribution-type bin
cp "$TMP/project/gradlew" "$TMP/project/gradlew.bat" "$ROOT/"
cp "$TMP/project/gradle/wrapper/"* "$ROOT/gradle/wrapper/"
printf '\ndistributionSha256Sum=%s\n' "$SHA" >> "$ROOT/gradle/wrapper/gradle-wrapper.properties"
chmod +x "$ROOT/gradlew"
echo 'Selesai. Buka folder RestoranAndroid melalui Android Studio.'
