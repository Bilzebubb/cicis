#!/bin/sh
# Rilis Cicis: build APK bertanda tangan kunci rilis, lalu unggah ke GitHub Releases.
# Situs (cicis.pages.dev) dan cek pembaruan di aplikasi otomatis memakai rilis terbaru ini.
# Pakai: naikkan versionCode/versionName di android/app/build.gradle.kts, commit + push, lalu:
#   sh scripts/rilis.sh "catatan rilis"
set -e
cd "$(dirname "$0")/../android"
[ -f keystore.properties ] || { echo "keystore.properties tidak ada: kunci rilis dibutuhkan." >&2; exit 1; }
# APK harus dibuat dari commit yang sama dengan tag rilis (gh membuat tag di commit terakhir yang ada di GitHub)
[ -z "$(git status --porcelain)" ] || { echo "Ada perubahan yang belum di-commit." >&2; exit 1; }
git fetch -q
[ "$(git rev-parse HEAD)" = "$(git rev-parse @{u})" ] || { echo "Commit lokal belum sama dengan GitHub: push (atau pull) dulu." >&2; exit 1; }
V=$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)
if gh release view "v$V" >/dev/null 2>&1; then echo "Rilis v$V sudah ada. Naikkan versionName dulu." >&2; exit 1; fi
./gradlew testDebugUnitTest assembleRelease -q
APK="build/Cicis_${V}_android.apk"
mkdir -p build
cp app/build/outputs/apk/release/app-release.apk "$APK"
gh release create "v$V" "$APK" --title "Cicis $V" --notes "${1:-Cicis $V}"
echo "Rilis v$V terbit."
