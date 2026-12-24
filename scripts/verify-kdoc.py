#!/usr/bin/env python3
"""KT-DOC-001: public Kotlin types carry KDoc. No numeric coverage ratio."""

from __future__ import annotations

import pathlib
import sys

from kotlin_decls import scan_file

ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC_GLOBS = (
    "domain/src/main/kotlin/**/*.kt",
    "data/src/main/kotlin/**/*.kt",
    "app/src/main/kotlin/**/*.kt",
)


def main() -> int:
    """Return 0 when every public Kotlin type has KDoc."""
    missing: list[str] = []
    total = 0
    for pattern in SRC_GLOBS:
        for path in sorted(ROOT.glob(pattern)):
            count, found = scan_file(path, ROOT)
            total += count
            missing.extend(found)
    print(f"kdoc public types: {total - len(missing)}/{total} documented")
    if missing:
        print("KT-DOC-001 missing KDoc on public types:", file=sys.stderr)
        for item in missing[:40]:
            print(f"  {item}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
