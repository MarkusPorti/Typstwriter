#!/usr/bin/env bash
# Checks that a release tag is consistent and prints the CHANGELOG section of its version.
#
# Usage: release-notes.sh <tag> [<gradle.properties> [<CHANGELOG.md>]]
# Fails if the tag is not v<pluginVersion>, or if CHANGELOG.md has no dated section for the version.
set -euo pipefail

tag="$1"
properties="${2:-gradle.properties}"
changelog="${3:-CHANGELOG.md}"

version="${tag#v}"
plugin_version="$(sed -n 's/^pluginVersion *= *//p' "$properties" | tr -d '[:space:]')"
if [[ "$tag" != v* || "$version" != "$plugin_version" ]]; then
  echo "Tag $tag does not match pluginVersion $plugin_version in $properties (expected v$plugin_version)." >&2
  exit 1
fi

# The heading of the section, e.g. "## [0.2.0] - 2026-12-02".
heading="$(grep -E "^## \[$(printf '%s' "$version" | sed 's/[.]/\\./g')\]" "$changelog" || true)"
if [[ -z "$heading" ]]; then
  echo "$changelog has no section for $version." >&2
  exit 1
fi
if ! [[ "$heading" =~ \ -\ [0-9]{4}-[0-9]{2}-[0-9]{2} ]]; then
  echo "The $changelog section for $version needs a release date in the form YYYY-MM-DD, e.g. \"## [$version] - $(date +%F)\", but is: \"$heading\"." >&2
  exit 1
fi

# Everything between the heading and the next section or the link references at the end.
awk -v heading="$heading" '
  $0 == heading { found = 1; next }
  found && (/^## \[/ || /^\[[^]]+\]: /) { exit }
  found { print }
' "$changelog" | sed -e '/./,$!d' | sed -e ':a' -e '/^\n*$/{$d;N;ba' -e '}'
