#!/usr/bin/env bash
# Generate a new release keystore and APK Signature Scheme v3 rotation lineage.
# Run on Linux with JDK 17+ and Android SDK build-tools (apksigner).
# Writes secrets to ./signing-secrets/ (gitignored). Does not print secret values.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT_DIR="${1:-$ROOT/signing-secrets}"
ALIAS="${SIGNING_KEY_ALIAS:-jbd-bms-release}"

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
  echo "Cannot find $name. Install Android SDK build-tools and set ANDROID_HOME." >&2
  exit 1
}

b64_file() {
  local src="$1"
  local dest="$2"
  if base64 -w 0 </dev/null >/dev/null 2>&1; then
    base64 -w 0 "$src" > "$dest"
  else
    base64 "$src" | tr -d '\n' > "$dest"
  fi
}

if ! command -v keytool >/dev/null 2>&1; then
  echo "keytool not found. Install JDK 17+." >&2
  exit 1
fi
if ! command -v openssl >/dev/null 2>&1; then
  echo "openssl not found." >&2
  exit 1
fi

APKSIGNER="$(find_sdk_tool apksigner)"

umask 077
mkdir -p "$OUT_DIR"
chmod 700 "$OUT_DIR"

KEYSTORE="$OUT_DIR/jbd-bms-release.jks"
LINEAGE="$OUT_DIR/lineage.bin"
STORE_PASS_FILE="$OUT_DIR/store.password"
KEY_PASS_FILE="$OUT_DIR/key.password"
ALIAS_FILE="$OUT_DIR/key.alias"

if [ -f "$KEYSTORE" ]; then
  echo "Refusing to overwrite existing keystore in $OUT_DIR" >&2
  exit 1
fi

# PKCS12 uses one password for the store and the key.
openssl rand -base64 32 | tr -d '\n' > "$STORE_PASS_FILE"
cp "$STORE_PASS_FILE" "$KEY_PASS_FILE"
STORE_PASS="$(cat "$STORE_PASS_FILE")"
KEY_PASS="$STORE_PASS"

keytool -genkeypair \
  -keystore "$KEYSTORE" \
  -storetype PKCS12 \
  -alias "$ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10950 \
  -storepass "$STORE_PASS" \
  -keypass "$KEY_PASS" \
  -dname "CN=JBD BMS Release, O=sonic934, C=US" \
  >/dev/null 2>&1

OLD_KEYSTORE="$OUT_DIR/old-leaked.jks"
OLD_KEYSTORE_COMMIT="${OLD_KEYSTORE_COMMIT:-dc34e83d34f4fdeb952d9dc34ca96b8a92d4c9a5}"
OLD_KEYSTORE_SHA256="${OLD_KEYSTORE_SHA256:-da678c6faa0a45068792ab5e4799004dfe85fc4aed706eb63cfae9cad3567e8f}"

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
echo "$OLD_KEYSTORE_SHA256  $OLD_KEYSTORE" | sha256sum -c - >/dev/null

# installed-data stays true so existing 2.2.2 installs can update and keep app data.
# rollback stays false so the leaked key cannot install an update after rotation.
OLD_KS_PASS=android OLD_KEY_PASS=android \
SIGNING_STORE_PASSWORD="$STORE_PASS" SIGNING_KEY_PASSWORD="$KEY_PASS" \
"$APKSIGNER" rotate \
  --out "$LINEAGE" \
  --old-signer --ks "$OLD_KEYSTORE" --ks-pass env:OLD_KS_PASS --ks-key-alias androiddebugkey --key-pass env:OLD_KEY_PASS \
  --set-installed-data true \
  --set-shared-uid false \
  --set-permission false \
  --set-rollback false \
  --set-auth false \
  --new-signer --ks "$KEYSTORE" --ks-pass env:SIGNING_STORE_PASSWORD --ks-key-alias "$ALIAS" --key-pass env:SIGNING_KEY_PASSWORD

rm -f "$OLD_KEYSTORE"

b64_file "$KEYSTORE" "$OUT_DIR/keystore.b64"
b64_file "$LINEAGE" "$OUT_DIR/lineage.b64"
printf '%s' "$ALIAS" > "$ALIAS_FILE"

# Mapping file lists secret names and source files, never secret values.
cat > "$OUT_DIR/SECRETS.txt" <<EOF
Upload these GitHub Actions repository secrets. Copy file contents; do not commit this folder.

SIGNING_KEYSTORE_B64      <- keystore.b64
SIGNING_STORE_PASSWORD    <- store.password
SIGNING_KEY_ALIAS         <- key.alias
SIGNING_KEY_PASSWORD      <- key.password
SIGNING_LINEAGE_B64       <- lineage.b64
EOF

echo "Created signing material in a local gitignored folder."
echo "Secret names and source files are listed in that folder's SECRETS.txt."
echo "Do not commit the output folder or paste its secret files into git, issues, or chat."
echo
echo "Lineage certificates and old-key capabilities (public metadata only):"
"$APKSIGNER" lineage --in "$LINEAGE" --print-certs -v
