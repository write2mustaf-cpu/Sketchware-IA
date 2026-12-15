#!/usr/bin/env bash
# Run a Gradle task with retries.
#
# Hosted runners share egress IPs, and Maven Central answers HTTP 429 when the
# same coordinates are requested by many builds at once. Gradle treats that as a
# hard resolution failure, so retry the whole invocation with backoff.

set -uo pipefail

attempts="${GRADLE_ATTEMPTS:-4}"
delay="${GRADLE_RETRY_DELAY:-45}"

for attempt in $(seq 1 "$attempts"); do
  echo "::group::Gradle attempt ${attempt}/${attempts}: $*"
  ./gradlew --no-daemon --stacktrace \
    -Dorg.gradle.internal.repository.max.retries=6 \
    -Dorg.gradle.internal.repository.initial.backoff=10000 \
    "$@"
  status=$?
  echo "::endgroup::"

  if [ "$status" -eq 0 ]; then
    exit 0
  fi

  echo "Gradle exited with ${status} on attempt ${attempt}/${attempts}"
  if [ "$attempt" -lt "$attempts" ]; then
    sleep $(( delay * attempt ))
  fi
done

exit 1
