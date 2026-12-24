#!/bin/sh
# SC-DEP-004: gitlink SHA must equal the peeled annotated tag in
# docs/companion-pins.yml. common-pins-verify runs this with sh, so it
# does not import PyYAML.
set -eu

ROOT="$(git rev-parse --show-toplevel)"
cd "${ROOT}"

# Peeled commits for annotated tags guardrails 1.23.0 and github-scaffold 1.23.0.
GR_TAG="1.23.0"
GR_EXPECT="dbf920f7bdf22f763221895a05be995aa1bb6bc5"
SC_TAG="1.23.0"
SC_EXPECT="6147210a9d803e4d94833f325843cd50dc27fa9b"

# Prefer the index so a staged bump matches before the commit. CI has no
# staged bump, so the index and HEAD are the same commit.
gr="$(git rev-parse ':docs/guardrails' 2>/dev/null || git rev-parse 'HEAD:docs/guardrails')"
sc="$(git rev-parse ':.github/scaffold' 2>/dev/null || git rev-parse 'HEAD:.github/scaffold')"

status=0
if [ "${gr}" != "${GR_EXPECT}" ]; then
    echo "SC-DEP-004: docs/guardrails gitlink ${gr} != ${GR_TAG} ${GR_EXPECT}" >&2
    status=1
fi
if [ "${sc}" != "${SC_EXPECT}" ]; then
    echo "SC-DEP-004: .github/scaffold gitlink ${sc} != ${SC_TAG} ${SC_EXPECT}" >&2
    status=1
fi
if [ "${status}" -ne 0 ]; then
    exit 1
fi

echo "SC-DEP-004: docs/guardrails @ ${GR_TAG} (${GR_EXPECT})"
echo "SC-DEP-004: .github/scaffold @ ${SC_TAG} (${SC_EXPECT})"
