"""Find the Kover XML reports of the modules that can be measured here."""

from __future__ import annotations

import os
from pathlib import Path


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
