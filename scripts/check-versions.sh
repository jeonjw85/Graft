#!/usr/bin/env bash
# Checks that every release-facing version source agrees with the others.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

fail() {
  echo "error: $*" >&2
  exit 1
}

android_version="$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' android/app/build.gradle.kts | head -1)"
android_code="$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' android/app/build.gradle.kts | head -1)"
mac_version="$(sed -n 's/.*CFBundleShortVersionString: "\(.*\)".*/\1/p' macos/project.yml | head -1)"
mac_code="$(sed -n 's/.*CFBundleVersion: "\(.*\)".*/\1/p' macos/project.yml | head -1)"
info_version="$(sed -n '/<key>CFBundleShortVersionString<\/key>/{n;s/.*<string>\(.*\)<\/string>.*/\1/p;}' macos/Sources/GraftApp/Info.plist)"
info_code="$(sed -n '/<key>CFBundleVersion<\/key>/{n;s/.*<string>\(.*\)<\/string>.*/\1/p;}' macos/Sources/GraftApp/Info.plist)"

[[ -n "$android_version" && -n "$android_code" ]] || fail "could not read Android version"
[[ -n "$mac_version" && -n "$mac_code" ]] || fail "could not read macOS version"

[[ "$android_version" == "$mac_version" ]] || fail "Android versionName '$android_version' != macOS CFBundleShortVersionString '$mac_version'"
[[ "$android_version" == "$info_version" ]] || fail "Android versionName '$android_version' != Info.plist '$info_version'"
[[ "$android_code" == "$mac_code" ]] || fail "Android versionCode '$android_code' != macOS CFBundleVersion '$mac_code'"
[[ "$android_code" == "$info_code" ]] || fail "Android versionCode '$android_code' != Info.plist '$info_code'"

compat_protocol="$(sed -n 's/.*"protocol"[[:space:]]*:[[:space:]]*\([0-9]*\).*/\1/p' protocol/compatibility.json)"
compat_min_mac="$(sed -n 's/.*"minMacAppVersion"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p' protocol/compatibility.json)"
compat_min_android="$(sed -n 's/.*"minAndroidAppVersion"[[:space:]]*:[[:space:]]*"\([^"]*\)".*/\1/p' protocol/compatibility.json)"
[[ -n "$compat_protocol" && -n "$compat_min_mac" && -n "$compat_min_android" ]] || fail "invalid protocol/compatibility.json"

kt_compat="android/core/src/main/kotlin/kr/jjw/graft/core/Compatibility.kt"
swift_compat="macos/Sources/GraftProtocol/Compatibility.swift"
kt_protocol="$(sed -n 's/.*const val PROTOCOL_VERSION = \([0-9]*\).*/\1/p' "$kt_compat" | head -1)"
kt_min_mac="$(sed -n 's/.*const val MIN_MAC_APP_VERSION = "\(.*\)".*/\1/p' "$kt_compat" | head -1)"
kt_min_android="$(sed -n 's/.*const val MIN_ANDROID_APP_VERSION = "\(.*\)".*/\1/p' "$kt_compat" | head -1)"
swift_protocol="$(sed -n 's/.*static let protocolVersion = \([0-9]*\).*/\1/p' "$swift_compat" | head -1)"
swift_min_mac="$(sed -n 's/.*static let minMacAppVersion = "\(.*\)".*/\1/p' "$swift_compat" | head -1)"
swift_min_android="$(sed -n 's/.*static let minAndroidAppVersion = "\(.*\)".*/\1/p' "$swift_compat" | head -1)"

[[ "$compat_protocol" == "$kt_protocol" && "$compat_protocol" == "$swift_protocol" ]] || fail "protocol version differs between compatibility.json, Kotlin, and Swift"
[[ "$compat_min_mac" == "$kt_min_mac" && "$compat_min_mac" == "$swift_min_mac" ]] || fail "minMacAppVersion differs between compatibility.json, Kotlin, and Swift"
[[ "$compat_min_android" == "$kt_min_android" && "$compat_min_android" == "$swift_min_android" ]] || fail "minAndroidAppVersion differs between compatibility.json, Kotlin, and Swift"

notes="docs/release-notes/v$android_version.md"
[[ -f "$notes" ]] || fail "missing release notes: $notes"

echo "versions ok: $android_version (build $android_code), protocol $compat_protocol, min Android $compat_min_android / macOS $compat_min_mac"
