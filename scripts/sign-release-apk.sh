#!/usr/bin/env bash
# Sign a release APK with the rotated key and v3 lineage.
# The leaked keystore is used only to build the proof-of-rotation; it does not sign the APK.
set -euo pipefail

UNSIGNED_APK="${1:?usage: sign-release-apk.sh <unsigned.apk> <out.apk>}"
OUT_APK="${2:?usage: sign-release-apk.sh <unsigned.apk> <out.apk>}"

: "${SIGNING_KEYSTORE_FILE:?SIGNING_KEYSTORE_FILE is required}"
: "${SIGNING_STORE_PASSWORD:?SIGNING_STORE_PASSWORD is required}"
: "${SIGNING_KEY_ALIAS:?SIGNING_KEY_ALIAS is required}"
: "${SIGNING_KEY_PASSWORD:?SIGNING_KEY_PASSWORD is required}"

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORKDIR="$(mktemp -d)"
trap 'rm -rf "$WORKDIR"' EXIT

find_sdk_tool() {
  local name="$1"
  if command -v "$name" >/dev/null 2>&1; then
    command -v "$name"
    return
  fi
  local sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
  if [ -n "$sdk" ]; then
    local candidate
    candidate="$(ls -1d "$sdk"/build-tools/*/ 2>/dev/null | sort -V | tail -n 1 || true)"
    if [ -n "$candidate" ] && [ -x "${candidate}${name}" ]; then
      echo "${candidate}${name}"
      return
    fi
  fi
  echo "Cannot find $name. Install Android SDK build-tools." >&2
  exit 1
}

APKSIGNER="$(find_sdk_tool apksigner)"
ZIPALIGN="$(find_sdk_tool zipalign)"

OLD_KEYSTORE="${OLD_KEYSTORE_FILE:-$WORKDIR/old-leaked.jks}"
OLD_STORE_PASS="${OLD_KEYSTORE_PASSWORD:-android}"
OLD_KEY_ALIAS="${OLD_KEY_ALIAS:-androiddebugkey}"
OLD_KEY_PASS="${OLD_KEY_PASSWORD:-android}"
# Public commit that still contains the leaked keystore. History is not rewritten.
OLD_KEYSTORE_COMMIT="${OLD_KEYSTORE_COMMIT:-dc34e83d34f4fdeb952d9dc34ca96b8a92d4c9a5}"
OLD_KEYSTORE_SHA256="${OLD_KEYSTORE_SHA256:-da678c6faa0a45068792ab5e4799004dfe85fc4aed706eb63cfae9cad3567e8f}"
OLD_CERT_SHA256="8b408e751266f49714d45e7b0b23945e410cdf1c3dbf57bbe71d89d8df320bd1"

LINEAGE_FILE="${SIGNING_LINEAGE_FILE:-$WORKDIR/lineage.bin}"

if [ ! -f "$LINEAGE_FILE" ]; then
  if [ ! -f "$OLD_KEYSTORE" ]; then
    if git -C "$ROOT" cat-file -e "${OLD_KEYSTORE_COMMIT}:keystore/jbd-bms.jks" 2>/dev/null; then
      git -C "$ROOT" show "${OLD_KEYSTORE_COMMIT}:keystore/jbd-bms.jks" > "$OLD_KEYSTORE"
    else
      git -C "$ROOT" fetch --depth=1 origin "${OLD_KEYSTORE_COMMIT}" >/dev/null 2>&1 || true
      if git -C "$ROOT" cat-file -e "${OLD_KEYSTORE_COMMIT}:keystore/jbd-bms.jks" 2>/dev/null; then
        git -C "$ROOT" show "${OLD_KEYSTORE_COMMIT}:keystore/jbd-bms.jks" > "$OLD_KEYSTORE"
      else
        curl -fsSL -o "$OLD_KEYSTORE" \
          "https://github.com/sonic934/bms/raw/${OLD_KEYSTORE_COMMIT}/keystore/jbd-bms.jks"
      fi
    fi
  fi
  echo "$OLD_KEYSTORE_SHA256  $OLD_KEYSTORE" | sha256sum -c -
  export OLD_KS_PASS="$OLD_STORE_PASS"
  export OLD_KEY_PASS="$OLD_KEY_PASS"
  "$APKSIGNER" rotate \
    --out "$LINEAGE_FILE" \
    --old-signer --ks "$OLD_KEYSTORE" --ks-pass "env:OLD_KS_PASS" --ks-key-alias "$OLD_KEY_ALIAS" --key-pass "env:OLD_KEY_PASS" \
    --set-installed-data true \
    --set-shared-uid false \
    --set-permission false \
    --set-rollback false \
    --set-auth false \
    --new-signer --ks "$SIGNING_KEYSTORE_FILE" --ks-pass "env:SIGNING_STORE_PASSWORD" --ks-key-alias "$SIGNING_KEY_ALIAS" --key-pass "env:SIGNING_KEY_PASSWORD"
fi

ALIGNED="$WORKDIR/aligned.apk"
"$ZIPALIGN" -p -f 4 "$UNSIGNED_APK" "$ALIGNED"

# minSdk 28: only v3 is required. Disable v1/v2 so the leaked key is not used as a signer.
# --rotation-min-sdk-version 28 puts the new key in the v3 block Android 9+ verifies.
"$APKSIGNER" sign \
  --ks "$SIGNING_KEYSTORE_FILE" \
  --ks-pass "env:SIGNING_STORE_PASSWORD" \
  --ks-key-alias "$SIGNING_KEY_ALIAS" \
  --key-pass "env:SIGNING_KEY_PASSWORD" \
  --lineage "$LINEAGE_FILE" \
  --rotation-min-sdk-version 28 \
  --v1-signing-enabled false \
  --v2-signing-enabled false \
  --v3-signing-enabled true \
  --v4-signing-enabled false \
  --out "$OUT_APK" \
  "$ALIGNED"

VERIFY_OUT="$WORKDIR/verify.txt"
"$APKSIGNER" verify --print-certs -v --min-sdk-version 28 "$OUT_APK" | tee "$VERIFY_OUT"

if grep -qi "$OLD_CERT_SHA256" "$VERIFY_OUT"; then
  echo "Refusing to publish: APK is still signed by the leaked certificate." >&2
  exit 1
fi
if ! grep -q "Verified using v3 scheme (APK Signature Scheme v3): true" "$VERIFY_OUT"; then
  echo "Refusing to publish: APK is missing a v3 signature." >&2
  exit 1
fi

echo "Signed $OUT_APK with rotated v3 lineage."
