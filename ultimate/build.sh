#!/usr/bin/env bash
# Build Ultimate Launcher and, optionally, install it on a phone connected by USB.
#   ultimate/build.sh             signed release build
#   ultimate/build.sh --install   build, then install on the connected phone
#   ultimate/build.sh --debug     debug build, installs beside the release one
#   ultimate/build.sh --test      signed release build as another app, "Ultimate Test", to try beside the installed one
#   ultimate/build.sh --play      signed bundle for Google Play, and the same as an app for testing
set -euo pipefail
cd "$(dirname "$0")/.."

type=Release install=false channel=Ultimate test=()
for arg in "$@"; do
    case "$arg" in
        --debug) type=Debug ;;
        --install) install=true ;;
        --play) channel=Play ;;
        --test) test=(-PtestApp) ;;
        *) sed -n '2,7p' "$0"; exit 2 ;;
    esac
done

if [[ ${#test[@]} -gt 0 && ( $type == Debug || $channel == Play ) ]]; then echo "--test goes alone or with --install." >&2; exit 2; fi

export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
if [[ -z "${JAVA_HOME:-}" ]]; then
    jdk="$(ls -d "$HOME"/Android/jdk/jdk-21* 2>/dev/null | sort -V | tail -1 || true)"
    if [[ -n "$jdk" ]]; then export JAVA_HOME="$jdk"; fi
fi

# Without a key, Gradle quietly signs with a throwaway debug key, and a phone would then refuse the
# build as an update. A debug build is a separate app, so it can do without.
key_dir="${KEY_DIR:-$HOME/Android/keys/ultimate-launcher}"
if [[ ! -f keystore.properties ]]; then
    if [[ -f "$key_dir/keystore.properties" ]]; then
        install -m 600 "$key_dir/keystore.properties" keystore.properties
    elif [[ $type == Release ]]; then
        echo "A release build needs a signing key: see ultimate/README.md. Without one, use --debug." >&2
        exit 1
    fi
fi

# Reusing earlier Kotlin output made 0.2.0 crash at launch: a class that was compiled again had lost
# its Compose $stable field. So every build compiles all Kotlin code again, which is slower.
bundle=()
if [[ $channel == Play ]]; then bundle=("bundleBaseWithQuickstepPlay$type"); fi
./gradlew "${bundle[@]}" "assembleBaseWithQuickstep$channel$type" \
    "compileBaseWithQuickstep$channel${type}Kotlin" --rerun \
    -Pkotlin.incremental=false "${test[@]}" \
    --console=plain --max-workers=6

dir="build/outputs/apk/baseWithQuickstep$channel/${type,,}"
apk="$(ls -t "$dir"/*.apk | head -1)"
# It must not be taken for the real one
if [[ ${#test[@]} -gt 0 ]]; then
    mv "$apk" "$dir/UltimateTest.apk"
    apk="$dir/UltimateTest.apk"
fi
echo "Built: $PWD/$apk"
if [[ $channel == Play ]]; then echo "For Google Play: $(ls -t "$PWD/build/outputs/bundle/baseWithQuickstepPlay$type"/*.aab | head -1)"; fi

if $install; then
    "$ANDROID_HOME/platform-tools/adb" install -r "$apk"
fi
