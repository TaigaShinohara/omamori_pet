#!/bin/bash
# Runs the unit-test suite (plain logic + Robolectric + Roborazzi screenshot
# tests) directly with JUnitCore, one module at a time.
#
# Why not just `./build.sh :mobile:testDebugUnitTest`? On this build VM the
# Gradle daemon + test worker together have repeatedly been OOM-killed, so
# the supported path here is: Gradle compiles, JUnitCore runs in a single
# modest JVM (same pattern as the sibling projects on this VM).
#
# Everything runs under the VM-wide build lock (user rule 2026-11-23).
#
# Usage:
#   ./run-tests.sh           verify screenshots against the goldens
#   ./run-tests.sh record    (re)record the screenshot goldens
#   ./run-tests.sh mobile    verify, mobile module only
#   ./run-tests.sh wear      verify, wear module only
set -e
cd "$(dirname "$0")"

if [ "${BUILD_LOCK_HELD:-}" != "1" ]; then
  export BUILD_LOCK_HELD=1
  exec ~/workspace/tools/with-build-lock.sh "$0" "$@"
fi

MODE="verify"
MODULES="mobile wear"
for arg in "$@"; do
  case "$arg" in
    record) MODE="record" ;;
    verify) MODE="verify" ;;
    mobile) MODULES="mobile" ;;
    wear) MODULES="wear" ;;
    *) echo "unknown arg: $arg" >&2; exit 64 ;;
  esac
done

export JAVA_HOME=~/workspace/tools/jdk21
export JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true"

for mod in $MODULES; do
  echo "=== $mod: compile + classpath ==="
  # bundleDebugClassesToRuntimeJar matters: the test classpath references
  # that jar for the module's own main classes, and compileDebugUnitTestKotlin
  # alone does not refresh it (a stale jar from another branch silently
  # causes NoClassDefFoundError for main classes).
  # packageDebugUnitTestForUnitTest matters too: Robolectric reads resources
  # from apk-for-local-test.ap_ (test_config.properties), and a stale one
  # from another branch causes Resources$NotFoundException for new strings.
  ./build.sh ":$mod:compileDebugUnitTestKotlin" ":$mod:bundleDebugClassesToRuntimeJar" ":$mod:packageDebugUnitTestForUnitTest" ":$mod:writeTestClasspath"

  # AGP 9 built-in Kotlin puts unit-test classes here (older layouts used
  # build/tmp/kotlin-classes/debugUnitTest).
  CLASSES_DIR="$mod/build/intermediates/built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes"
  if [ ! -d "$CLASSES_DIR" ]; then
    CLASSES_DIR="$mod/build/tmp/kotlin-classes/debugUnitTest"
  fi
  CP=$(cat "$mod/build/test-classpath.txt")

  mapfile -t TEST_CLASSES < <(
    cd "$CLASSES_DIR" && find . -name "*Test.class" ! -name "*\$*" \
      | sed 's|^\./||; s|\.class$||; s|/|.|g' | sort
  )
  echo "=== $mod: running ${#TEST_CLASSES[@]} test classes ($MODE) ==="

  # user.timezone is pinned: some screens format a stored epoch as wall-clock
  # time, and an unpinned JVM timezone makes goldens differ between runs.
  PROPS=(-Xmx1g -Duser.timezone=Asia/Tokyo -Droborazzi.output.dir="$PWD/$mod/src/test/screenshots")
  if [ "$MODE" = "record" ]; then
    PROPS+=(-Droborazzi.test.record=true)
  else
    PROPS+=(-Droborazzi.test.verify=true)
  fi
  ROBO_DEPS="$PWD/.local/robolectric-deps"
  if [ -d "$ROBO_DEPS" ]; then
    PROPS+=(-Drobolectric.offline=true -Drobolectric.dependency.dir="$ROBO_DEPS")
  fi

  # Roborazzi golden paths are relative to the module dir.
  (cd "$mod" && ~/workspace/tools/jdk21/bin/java "${PROPS[@]}" \
    -cp "$CP" org.junit.runner.JUnitCore "${TEST_CLASSES[@]}")
done
echo "ALL DONE ($MODE)"
