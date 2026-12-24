"""Find the Kover XML reports and compare their counters with the floors."""

from __future__ import annotations

import os
import sys
from pathlib import Path
from typing import Any
from xml.etree.ElementTree import Element as XmlElement

import defusedxml.ElementTree as ET


def android_sdk_present(root: Path) -> bool:
    """Return true when ANDROID_HOME or local.properties sdk.dir is a directory."""
    env = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if env and Path(env).is_dir():
        return True
    local = root / "local.properties"
    if not local.is_file():
        return False
    for raw in local.read_text(encoding="utf-8").splitlines():
        if raw.startswith("sdk.dir="):
            path = raw.split("=", 1)[1].strip().replace("\\\\", "/")
            return Path(path).is_dir()
    return False


def reports(root: Path) -> list[tuple[str, Path]]:
    """Return Kover report paths. Android modules are included only with an SDK."""
    found = [("domain", root / "domain" / "build" / "reports" / "kover" / "report.xml")]
    if android_sdk_present(root):
        found.append(("data", find_android_report(root, "data")))
        found.append(("app", find_android_report(root, "app")))
    return found


def find_android_report(root: Path, module: str) -> Path:
    """Pick the first existing Android Kover XML, or the debug default path."""
    base = root / module / "build" / "reports" / "kover"
    candidates = [
        base / "reportDebug.xml",
        base / "xml" / "reportDebug.xml",
        base / "report.xml",
        base / "xml" / "report.xml",
    ]
    for path in candidates:
        if path.is_file():
            return path
    nested = sorted(base.glob("**/*.xml")) if base.is_dir() else []
    if nested:
        return nested[0]
    return candidates[0]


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
