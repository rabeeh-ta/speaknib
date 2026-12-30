#!/bin/sh
# Builds the speech engine for phones and takes over the language list of the desktop app.
# Needs: rustup target add aarch64-linux-android; cargo install cargo-ndk; the Android NDK.
set -e
cd "$(dirname "$0")/.."
mkdir -p src/generated
cp ../src-tauri/catalog.json ../src-tauri/names.json src/generated/
cd engine
cargo ndk -t arm64-v8a -P 24 -o ../modules/speaknib/android/src/main/jniLibs build --release
