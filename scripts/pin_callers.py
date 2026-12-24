"""The workflow refs and image digests that must match docs/companion-pins.yml."""

from __future__ import annotations

from pathlib import Path
from typing import Any

import yaml

OPS_REPOS = ("androiddevops", "commondevops", "pydevops")
REF_INPUTS = ("scripts_ref", "devops_ref")


def check_maestro(data: dict[str, Any], root: Path) -> str | None:
    """Return an error when the Maestro script does not use the recorded digest.

    Args:
        data: Parsed docs/companion-pins.yml.
        root: Repository root that holds scripts/run-maestro.sh.

    Returns:
        The error text, or None when the digest matches or none is recorded.
    """
    maestro = data.get("android_maestro") or {}
    if not maestro:
        return None
    digest = str(maestro.get("digest") or "")
    if not digest.startswith("sha256:") or len(digest) != 71:
        return "android_maestro digest must be sha256 and 64 hex characters"
    script = (root / "scripts" / "run-maestro.sh").read_text(encoding="utf-8")
    if digest not in script:
        return "run-maestro.sh does not contain the maestro digest"
    print(f"ok: android-maestro {digest}")
    return None


def ops_calls(root: Path) -> list[tuple[str, str, str]]:
    """Return (ops repository, file, ref) for every ref a workflow takes from one.

    Args:
        root: Repository root that holds .github/workflows.

    Returns:
        One entry per uses, scripts_ref and devops_ref value, in file order.
    """
    found: list[tuple[str, str, str]] = []
    for path in sorted((root / ".github" / "workflows").glob("*.yml")):
        document = yaml.safe_load(path.read_text(encoding="utf-8")) or {}
        for job in (document.get("jobs") or {}).values():
            found.extend(job_refs(job, path.name))
    return found


def job_refs(job: dict[str, Any], name: str) -> list[tuple[str, str, str]]:
    """Return the refs of one job that calls a reusable workflow of an ops repo.

    Args:
        job: One entry of a workflow's jobs mapping.
        name: Workflow file name, used in the error text.

    Returns:
        An empty list for a job that does not call an ops repository.
    """
    uses = str(job.get("uses") or "")
    target, _, ref = uses.partition("@")
    parts = target.split("/")
    if len(parts) < 2 or parts[1] not in OPS_REPOS:
        return []
    inputs = job.get("with") or {}
    refs = [ref] + [str(inputs[key]) for key in REF_INPUTS if key in inputs]
    return [(parts[1], name, item) for item in refs]


def check_callers(data: dict[str, Any], root: Path) -> list[str]:
    """Return every workflow ref that differs from the recorded pin (CI-034).

    Args:
        data: Parsed docs/companion-pins.yml.
        root: Repository root that holds .github/workflows.

    Returns:
        One message per ref that is not the recorded commit of its repository.
    """
    calls = ops_calls(root)
    errors: list[str] = []
    for repo, name, ref in calls:
        expected = str((data.get(repo) or {}).get("sha") or "")
        if ref != expected:
            errors.append(f"{name}: {repo} ref {ref} != documented sha {expected}")
    for repo in sorted({item[0] for item in calls}):
        print(f"ok: checked {repo} {(data.get(repo) or {}).get('tag')}")
    return errors
