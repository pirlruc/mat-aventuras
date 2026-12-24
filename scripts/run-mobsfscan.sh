#!/usr/bin/env bash
# Local run of the MobSF source scan of .github/workflows/android-mobsf.yml.
# The lock and both checks come from the androiddevops commit this repository pins.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${ROOT}"

DEVOPS="$(bash scripts/fetch-ops.sh androiddevops)"
VENV="${ROOT}/.ci-tools/mobsf-venv"
OUT="${ROOT}/app/build/reports"
mkdir -p "${OUT}"

UV_PROJECT_ENVIRONMENT="${VENV}" uv sync --quiet --frozen --no-install-project \
    --only-group mobsfscan --project "${DEVOPS}/scripts" --python 3.12
# mobsfscan finds semgrep on PATH. Without it the scan passes with only the
# rules that need no engine (CI-035).
export PATH="${VENV}/bin:${PATH}"
semgrep --version
paths=(app/src/main domain/src/main data/src/main)
mobsfscan --type android --json -o "${OUT}/mobsf.json" --no-fail "${paths[@]}"
python3 "${DEVOPS}/scripts/check-mobsfscan-engine.py" "${OUT}/mobsf.json"
mobsfscan --type android --sarif -o "${OUT}/mobsfscan.sarif" --no-fail "${paths[@]}"
python3 "${DEVOPS}/scripts/fail-on-sarif-severity.py" --min-severity high \
    "${OUT}/mobsfscan.sarif"
