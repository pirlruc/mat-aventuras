"""Compare the counters of one Kover XML report with the floors."""

from __future__ import annotations

import sys
from pathlib import Path
from typing import Any
from xml.etree.ElementTree import Element as XmlElement

import defusedxml.ElementTree as ET


def counter_percent(root: XmlElement, kind: str) -> float:
    """Return the covered percent for a Kover counter type."""
    for counter in root.findall("counter"):
        if counter.get("type") == kind:
            missed = int(counter.get("missed", "0"))
            covered = int(counter.get("covered", "0"))
            total = missed + covered
            if total == 0:
                print(
                    f"error: {kind} counter has zero instrumentable lines",
                    file=sys.stderr,
                )
                sys.exit(1)
            return 100.0 * covered / total
    print(f"error: no {kind} counter in Kover report", file=sys.stderr)
    sys.exit(1)


def below(name: str, kind: str, percent: float, floor: object) -> bool:
    """Print and return true when one percentage is under its floor."""
    if percent + 1e-9 >= float(str(floor)):
        return False
    print(f"error: {name} {kind} coverage {percent:.2f}% < {floor}", file=sys.stderr)
    return True


def report_root(path: Path) -> XmlElement | None:
    """Return the root of a Kover report, or None with the reason printed."""
    if not path.is_file():
        print(f"error: missing Kover report {path}", file=sys.stderr)
        return None
    root = ET.parse(path).getroot()
    if root is None:
        print(f"error: empty Kover report {path}", file=sys.stderr)
    return root


def check_report(name: str, path: Path, thresholds: dict[str, Any]) -> bool:
    """Return true when one module report meets both floors."""
    root = report_root(path)
    if root is None:
        return False
    line = counter_percent(root, "LINE")
    branch = counter_percent(root, "BRANCH")
    low = [
        below(name, "statement", line, thresholds["statement_coverage"]),
        below(name, "branch", branch, thresholds["branch_coverage"]),
    ]
    if any(low):
        return False
    print(f"ok: LINE {line:.2f}% BRANCH {branch:.2f}% ({name})")
    return True
