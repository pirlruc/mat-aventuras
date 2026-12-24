#!/usr/bin/env bash
# Local CI parity (CI-008). Host PATH first; no extra OS packages.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

# The infra-lint step calls yamllint from PATH, as the ci-lint image provides it.
LINT_VENV="${ROOT}/.ci-tools/lint"
[[ -x "${LINT_VENV}/bin/python" ]] || uv venv --quiet "${LINT_VENV}"
uv pip install --quiet --no-config --python "${LINT_VENV}/bin/python" yamllint==1.38.0
export PATH="${PATH}:${LINT_VENV}/bin"

# The reusable workflows of commondevops, with the inputs of each caller.
# token-audit is left out: a local run has no PAT to check.
sh scripts/run-ops-local.sh .github/workflows/ci.yml
sh scripts/run-ops-local.sh .github/workflows/shared-ci.yml --skip token-audit
sh scripts/run-ops-local.sh .github/workflows/dco.yml

bash scripts/check-python-gates.sh
bash scripts/check-godot.sh
bash scripts/run-mobsfscan.sh
bash scripts/ci-local.sh

cat <<'NOTE'
check-ci-local: passed. Not run here, so CI is the first check of them:
  token-audit, dependency-review, CodeQL, Gradle wrapper validation,
  emulator and Maestro runs, the release workflow, and the required-check
  aggregate jobs.
  Scheduled only: check-python-gates.sh mutation and check-python-gates.sh audit.
NOTE
