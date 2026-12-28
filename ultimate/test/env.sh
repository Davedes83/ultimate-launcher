# Paths for the test scripts. OUT gets the screenshots and logs.
export JAVA_HOME="${JAVA_HOME:-$(ls -d "$HOME"/Android/jdk/jdk-21* | sort -V | tail -1)}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}" ANDROID_AVD_HOME="$HOME/Android/avd"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
export R="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
export OUT="${OUT:-/tmp/ultimate-test}"; mkdir -p "$OUT"
export A="$ANDROID_HOME/platform-tools/adb -e"
export P="${P:-app.ultimatelauncher.debug}"
