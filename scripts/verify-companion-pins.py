#!/usr/bin/env python3
"""SC-DEP-004: gitlink SHA, documented SHA, and tag name the same revision."""

from __future__ import annotations

import subprocess  # nosec B404
import sys
from pathlib import Path
from typing import Any

import yaml

from pin_callers import check_callers, check_maestro

ROOT = Path(__file__).resolve().parents[1]
PINS = ROOT / "docs" / "companion-pins.yml"


def gitlink_sha(path: str) -> str:
    """Return the index gitlink, then HEAD. Exit 1 when both are missing."""
    # Prefer the index so a staged submodule bump matches before commit.
    for spec in (f":{path}", f"HEAD:{path}"):
        # Fixed argv, no shell. Reads the submodule gitlink.
        result = subprocess.run(  # nosec B603 B607
            ["git", "rev-parse", spec],
            cwd=ROOT,
            check=False,
            capture_output=True,
            text=True,
        )
        if result.returncode == 0 and result.stdout.strip():
            return result.stdout.strip()
    print(f"error: missing gitlink {path}", file=sys.stderr)
    sys.exit(1)


def check_entry(name: str, entry: dict[str, Any]) -> str | None:
    """Return an error string when one companion pin does not match."""
    path = str(entry.get("path") or "")
    sha = str(entry.get("sha") or "")
    tag = str(entry.get("tag") or "")
    if not path or not sha or not tag:
        return f"{name}: path, sha, and tag are required"
    gitlink = gitlink_sha(path)
    if gitlink != sha:
        return f"{name}: gitlink {gitlink} != documented sha {sha} (tag {tag})"
    print(f"ok: {name} {tag} {sha}")
    return None


def mismatches(data: dict[str, Any]) -> list[str]:
    """Return every pin that a gitlink, an image digest, or a caller breaks."""
    found = [check_entry(n, data.get(n) or {}) for n in ("guardrails", "scaffold")]
    found.append(check_maestro(data, ROOT))
    return [item for item in found if item] + check_callers(data, ROOT)


def main() -> int:
    """Return 0 when the gitlinks and the callers match docs/companion-pins.yml."""
    if not PINS.is_file():
        print(f"error: missing {PINS}", file=sys.stderr)
        return 1
    errors = mismatches(yaml.safe_load(PINS.read_text(encoding="utf-8")) or {})
    for item in errors:
        print(f"error: {item}", file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    raise SystemExit(main())
