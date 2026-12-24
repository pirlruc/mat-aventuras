#!/usr/bin/env python3
"""Parse docs/issues.yml and fail on missing or duplicate epic/task ids."""

from __future__ import annotations

import sys
from pathlib import Path

import yaml

from issue_ids import collect_ids

ROOT = Path(__file__).resolve().parents[1]


def main() -> int:
    """Return 0 when the manifest ids are present and unique."""
    path = ROOT / "docs" / "issues.yml"
    if len(sys.argv) > 1:
        path = Path(sys.argv[1])
    if not path.is_file():
        print(f"error: manifest not found: {path}", file=sys.stderr)
        return 1
    data = yaml.safe_load(path.read_text(encoding="utf-8")) or {}
    errors = collect_ids(data)
    if errors:
        print("error: " + "; ".join(errors), file=sys.stderr)
        return 1
    print(f"manifest ok: {path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
