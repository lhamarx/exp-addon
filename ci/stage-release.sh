#!/bin/sh
# The half of a release that does not care where it is published: run after `gradle build-all`, it copies the
# shippable jars into release-jars/ and writes release.env (VERSION, ADDON_ID) for the CI that publishes them.
# .gitlab-ci.yml and .github/workflows/ci.yml both call it, so a release has the same contents on either side.
set -eu

prop() { grep "^$1=" gradle.properties | cut -d'=' -f2 | tr -d '[:space:]'; }

VERSION=$(prop mod_version)
ADDON_ID=$(prop addon_id)

rm -rf release-jars
mkdir -p release-jars
find 26.3/build/libs 26.2/build/libs -name '*.jar' ! -name '*-sources.jar' ! -name '*-dev.jar' \
  -exec cp {} release-jars/ \; 2>/dev/null || true
ls -l release-jars

# An empty upload loop is not an error, so without this a release with no downloads would go out silently.
if [ -z "$(ls -A release-jars)" ]; then
  echo "No jars to release - build first (gradle build-all), or re-run the build job on this commit."
  exit 1
fi

printf 'VERSION=%s\nADDON_ID=%s\n' "$VERSION" "$ADDON_ID" > release.env
echo "Staged v$VERSION of $ADDON_ID"
