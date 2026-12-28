#!/usr/bin/env bash
set -euo pipefail

repository="$(mktemp -d)"
trap 'rm -rf -- "$repository"' EXIT

version="$(sed -n 's/^qavlenVersion=//p' gradle.properties | tr -d '\r')"
if [[ "$version" == *-SNAPSHOT ]]; then
  library_version="$version"
else
  library_version="v$version"
fi

./gradlew publishToMavenLocal -x test --no-configuration-cache "-Dmaven.repo.local=$repository"
bom="$repository/com/github/QuadrixYT18/Qavlen/qavlen-bom/$library_version/qavlen-bom-$library_version"
python3 scripts/check_bom.py "$library_version" "$bom.pom" "$bom.module"

consumer_args=(
  "-PqavlenVerificationVersion=$version"
  "-PqavlenVerificationRepository=$repository"
)
./gradlew -p examples/consumer/manual-jvm run "${consumer_args[@]}"
./gradlew -p examples/consumer/plugin-smoke run "${consumer_args[@]}"
./gradlew -p examples/consumer/menus build :paper-java:qavlenVerifyJar :paper-kotlin:qavlenVerifyJar "${consumer_args[@]}"
./gradlew -p examples/consumer/updater build :paper-java:qavlenVerifyJar :paper-kotlin:qavlenVerifyJar "${consumer_args[@]}"
./gradlew -p examples/consumer/auto-commands verifyDiscovery "${consumer_args[@]}"
./gradlew -p examples/consumer/minestom-updater verifyBundle "${consumer_args[@]}"
