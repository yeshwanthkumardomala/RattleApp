#!/usr/bin/env bash
set -e

DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"

# Configure toolchains if present
if [ -d "/home/d/android-toolchain/jdk-17.0.20.1+1" ] && [ -z "$JAVA_HOME" ]; then
    export JAVA_HOME="/home/d/android-toolchain/jdk-17.0.20.1+1"
fi
if [ -d "/home/d/android-toolchain/sdk" ] && [ -z "$ANDROID_HOME" ]; then
    export ANDROID_HOME="/home/d/android-toolchain/sdk"
    export ANDROID_SDK_ROOT="/home/d/android-toolchain/sdk"
fi

if [ -n "$JAVA_HOME" ]; then
    export PATH="$JAVA_HOME/bin:$PATH"
fi
if [ -n "$ANDROID_HOME" ]; then
    export PATH="$ANDROID_HOME/platform-tools:$PATH"
fi

echo "=================================================="
echo "           Rattle - Personal Expense Ledger       "
echo "=================================================="

# Check connected devices
DEVICES=$(adb devices | grep -v "List of devices" | grep "device$" | awk '{print $1}')

if [ -z "$DEVICES" ]; then
    echo "❌ No Android device found via ADB."
    echo ""
    echo "To connect your Android phone:"
    echo "  1. Connect your phone to your computer via USB cable."
    echo "  2. Go to Settings > About Phone on your phone and tap 'Build number' 7 times to enable Developer Options."
    echo "  3. Go to Settings > System / Developer Options and enable 'USB Debugging'."
    echo "  4. Unlock your phone and accept the 'Allow USB debugging?' prompt."
    echo "  5. Run this script again: ./install.sh"
    exit 1
fi

echo "✅ Device detected: $DEVICES"
echo "Building and installing debug APK..."

cd "$DIR"
./gradlew assembleDebug

APK_PATH="$DIR/app/build/outputs/apk/debug/app-debug.apk"

if [ -f "$APK_PATH" ]; then
    echo "📲 Installing APK onto $DEVICES..."
    adb install -r "$APK_PATH"
    echo "🚀 Launching Rattle..."
    adb shell am start -n "com.rattle.app/com.rattle.app.MainActivity"
    echo "🎉 Rattle is now running on your phone!"
else
    echo "❌ APK build output not found at $APK_PATH"
    exit 1
fi
