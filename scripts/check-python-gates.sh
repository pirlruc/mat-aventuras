#!/usr/bin/env bash
# Local run of pydevops python-scripts.yml, the gate of python-quality.yml.
# Usage: check-python-gates.sh [mutation|audit]
#   no argument  the gates of a pull request
#   mutation     the scheduled mutation score of shared-ci.yml
#   audit        the scheduled pip-audit of shared-ci.yml
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${ROOT}"

DEVOPS="$(bash scripts/fetch-ops.sh pydevops)"
export DEVOPS
VENV="${ROOT}/.ci-tools/python-gates"
locks=(.github/dependencies/python-gates/tools.txt requirements-ci.txt)
[[ -x "${VENV}/bin/python" ]] || uv venv --quiet --python 3.13 "${VENV}"
uv pip install --quiet --require-hashes --python "${VENV}/bin/python" \
    -r "${locks[0]}" -r "${locks[1]}"
export PATH="${VENV}/bin:${PATH}"
# The same copy that python-scripts.yml reads, since it has no guardrails token.
export PROFILE=config/python.thresholds.yml
export EXCLUDE=scripts/lint-doc-links.py

case "${1:-}" in
"") bash "${DEVOPS}/scripts/python_scripts_gates.sh" ;;
mutation)
    export ALSO_COPY=$'app/src/main\ndocs\ngradle\n.github/workflows'
    export MUTMUT_STATS_OUT="${ROOT}/.ci-tools/mutmut.json"
    bash "${DEVOPS}/scripts/python_scripts_mutation.sh"
    ;;
audit)
    for lock in "${locks[@]}"; do
        pip-audit --require-hashes --disable-pip -r "${lock}"
    done
    ;;
*)
    echo "usage: check-python-gates.sh [mutation|audit]" >&2
    exit 2
    ;;
esac
