#!/usr/bin/env bash
# Print a checkout of an ops repository at the commit docs/companion-pins.yml records.
# Usage: fetch-ops.sh androiddevops|commondevops|pydevops
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
name="${1:?usage: fetch-ops.sh REPOSITORY}"
sha="$(awk -v key="${name}:" '
    $1 == key { found = 1; next }
    found && /^[^ #]/ { exit }
    found && $1 == "sha:" { gsub(/"/, "", $2); print $2; exit }
' "${ROOT}/docs/companion-pins.yml")"
if [[ ! "${sha}" =~ ^[0-9a-f]{40}$ ]]; then
    echo "error: docs/companion-pins.yml records no commit for ${name}" >&2
    exit 1
fi
dest="${ROOT}/.ci-tools/ops/${name}-${sha}"
if [[ ! -f "${dest}/.git/complete" ]]; then
    mkdir -p "${dest}"
    git -C "${dest}" init -q
    git -C "${dest}" fetch -q --depth 1 "https://github.com/pirlruc/${name}.git" "${sha}"
    git -C "${dest}" checkout -q --detach FETCH_HEAD
    : >"${dest}/.git/complete"
fi
echo "${dest}"
