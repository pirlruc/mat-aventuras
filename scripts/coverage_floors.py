"""Coverage floors from the pinned Kotlin pack and the local overlay (CI-022)."""

from __future__ import annotations

import sys
from pathlib import Path
from typing import Any

import yaml

REQUIRED = ("statement_coverage", "branch_coverage")


def load_thresholds(path: Path) -> dict[str, Any]:
    """Load statement and branch floors. Exit 1 when a required key is empty."""
    if not path.is_file():
        print(f"error: missing thresholds file {path}", file=sys.stderr)
        sys.exit(1)
    data = yaml.safe_load(path.read_text(encoding="utf-8"))
    if not isinstance(data, dict):
        print("error: thresholds file is not a mapping", file=sys.stderr)
        sys.exit(1)
    for key in REQUIRED:
        if key not in data or data[key] in (None, ""):
            print(f"error: required threshold {key!r} missing or empty", file=sys.stderr)
            sys.exit(1)
    return data


def require_not_below(local: dict[str, Any], org: dict[str, Any]) -> None:
    """Exit 1 when the overlay is below an org floor."""
    for key in REQUIRED:
        if float(local[key]) < float(org[key]):
            print(
                f"error: overlay {key} {local[key]} is below org default {org[key]}",
                file=sys.stderr,
            )
            sys.exit(1)


def thresholds_path(candidates: tuple[Path, Path]) -> Path:
    """Prefer the pinned pack, and refuse an overlay below the org floors."""
    primary, overlay = candidates
    if primary.is_file() and overlay.is_file():
        require_not_below(load_thresholds(overlay), load_thresholds(primary))
        return overlay
    for path in candidates:
        if path.is_file():
            return path
    print(
        "error: missing thresholds file " + " or ".join(str(path) for path in candidates),
        file=sys.stderr,
    )
    sys.exit(1)
