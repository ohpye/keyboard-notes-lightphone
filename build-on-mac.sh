#!/bin/bash
# Builds the Keyboard Notes APK on a Mac and puts it on your Desktop.
# Run from Terminal:  bash build-on-mac.sh
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
WORK="$HOME/keyboard-notes-build"
SDK_COMMIT="02085681771c2f38a4435821714eea0443f98fc1"   # Light SDK version this tool was written against

say() { printf '\n==> %s\n' "$1"; }

if ! command -v brew >/dev/null 2>&1; then
  echo "Homebrew is needed. Install it from https://brew.sh, then run this script again."
  exit 1
fi

say "Installing Java 17 and Android build tools (skipped if already installed)"
brew list openjdk@17 >/dev/null 2>&1 || brew install openjdk@17
brew list --cask android-commandlinetools >/dev/null 2>&1 || brew install --cask android-commandlinetools

export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="$(brew --prefix)/share/android-commandlinetools"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$PATH"

say "Accepting Android SDK licenses"
yes | sdkmanager --licenses >/dev/null || true

say "Getting the Light SDK"
if [ ! -d "$WORK/light-sdk/.git" ]; then
  mkdir -p "$WORK"
  git clone https://github.com/lightphone/light-sdk.git "$WORK/light-sdk"
fi
cd "$WORK/light-sdk"
git fetch --quiet origin
git checkout --quiet --force "$SDK_COMMIT"

say "Copying in the Keyboard Notes tool"
rm -rf tool/src
cp -R "$HERE/tool/src" tool/src
cp "$HERE/tool/lighttool.toml" tool/lighttool.toml
echo "sdk.dir=$ANDROID_HOME" > local.properties

say "Building (the first build downloads a lot and can take 10+ minutes)"
./gradlew --no-daemon -DlightSdk.toolOnly=true :tool:assembleRelease

APK="$(ls tool/build/outputs/apk/release/*.apk | head -1)"
cp "$APK" "$HOME/Desktop/KeyboardNotes.apk"
say "Done: KeyboardNotes.apk is on your Desktop"
echo "Install it with:  adb install -r ~/Desktop/KeyboardNotes.apk"
