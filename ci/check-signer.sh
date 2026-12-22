#!/usr/bin/env bash
# Gate every APK before it goes on the page.
#   ci/check-signer.sh <file.apk> [expected-sha256-of-cert]
# Refuses the public/shared identities that let anyone else sign an update for the same app:
#   CN=Android Debug  -> the Android debug keystore, public by design
#   *PROOF*           -> a throwaway certificate used for a proof build
#   missing/other     -> an empty or unexpected DN
# With an expected digest it also refuses a different certificate, which is how an app silently
# changes owner between releases.
set -uo pipefail
f="${1:-}"; expect="${2:-}"
[ -n "$f" ] && [ -f "$f" ] || { echo "usage: ci/check-signer.sh <file.apk> [cert-sha256]" >&2; exit 2; }
BT="${ANDROID_HOME:-/tmp/asdk}/build-tools/36.0.0"
[ -x "$BT/apksigner" ] || BT="$(dirname "$(command -v apksigner)")"
out="$("$BT/apksigner" verify --print-certs "$f" 2>&1)" || { echo "FAIL: $f does not verify" >&2; echo "$out" >&2; exit 1; }
dn="$(printf '%s\n' "$out" | grep -o 'certificate DN: .*' | head -1 | cut -c17-)"
dig="$(printf '%s\n' "$out" | grep -o 'SHA-256 digest: .*' | head -1 | cut -c18-)"
echo "DN:   ${dn:-<none>}"
echo "CERT: ${dig:-<none>}"
case "$dn" in
  *"CN=Android Debug"*) echo "FAIL: signed with the public Android debug key - anyone can update this app" >&2; exit 1;;
  *PROOF*)              echo "FAIL: signed with a proof/throwaway certificate" >&2; exit 1;;
  "")                   echo "FAIL: no signer certificate" >&2; exit 1;;
esac
if [ -n "$expect" ] && [ "$dig" != "$expect" ]; then
  echo "FAIL: certificate is $dig but this app must be signed by $expect" >&2; exit 1
fi
echo "SIGNER OK"
