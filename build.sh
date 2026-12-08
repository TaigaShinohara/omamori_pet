#!/bin/bash
# omamori_pet build helper for this VM (see AGENTS.md "Android build in this VM").
set -e
cd "$(dirname "$0")"
export JAVA_HOME=~/workspace/tools/jdk21
export ANDROID_HOME=~/workspace/tools/android-sdk
export ANDROID_SDK_ROOT=~/workspace/tools/android-sdk
export OMAMORI_MIRROR=http://127.0.0.1:18080
export GRADLE_USER_HOME=~/workspace/omamori_pet/.gradle-home
export JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true"
export GRADLE_OPTS="-Xmx512m -Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true"
if ! curl -s -o /dev/null --max-time 3 http://127.0.0.1:18080/central/junit/junit/4.13.2/junit-4.13.2.pom; then
  (cd ~/workspace/tools && nohup python3 mirror.py > /tmp/mirror.log 2>&1 &)
  sleep 1
fi
# Builds are serialized VM-wide (user rule 2026-11-23): run Gradle under the
# shared build lock so only one build runs at a time across all projects.
# Callers that already hold the lock (run-tests.sh) set BUILD_LOCK_HELD=1.
if [ "${BUILD_LOCK_HELD:-}" = "1" ]; then
  exec ~/workspace/tools/gradle-9.4.1/bin/gradle "$@" \
  -Dorg.gradle.daemon=false -Dkotlin.daemon.enabled=false --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1024m -Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true"
fi
exec ~/workspace/tools/with-build-lock.sh \
  ~/workspace/tools/gradle-9.4.1/bin/gradle "$@" \
  -Dorg.gradle.daemon=false -Dkotlin.daemon.enabled=false --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1024m -Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true"
