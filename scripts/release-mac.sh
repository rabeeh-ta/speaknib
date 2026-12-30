#!/bin/sh
# Signed, notarized .dmg. ~/.apple-signing/notary.env sets APPLE_API_ISSUER, APPLE_API_KEY (the key's ID) and
# APPLE_API_KEY_PATH (its .p8 file): an App Store Connect team key.
set -eu
. "$HOME/.apple-signing/notary.env"
export APPLE_API_ISSUER APPLE_API_KEY APPLE_API_KEY_PATH
export APPLE_SIGNING_IDENTITY="${APPLE_SIGNING_IDENTITY:-Developer ID Application}"
cd "$(dirname "$0")/.."
CI=true npx tauri build --bundles app,dmg
