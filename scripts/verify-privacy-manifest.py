#!/usr/bin/env python3
"""Fail closed when the host manifest would leak child data or engine heaps.

Kids' profiles and the parental PIN hash must not be ADB-backupable. Reward
Activities must stay in :engine2d / :engine3d. Godot's merged FileProvider and
ProcessPhoenix must be stripped so the APK cannot grant URIs or reincarnate the
Compose launcher. A GLES restart is a host relaunch (`restart` result extra),
not ProcessPhoenix.
"""

from __future__ import annotations

import sys
from pathlib import Path

import defusedxml.ElementTree as ET

from manifest_rules import (
    check_application_flags,
    check_internet,
    check_plugins,
    check_stripped,
    index_components,
)

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"


def fail(message: str) -> int:
    """Print an error and return the failure status."""
    print(f"error: {message}", file=sys.stderr)
    return 1


def main() -> int:
    """Return 0 when the host manifest matches the privacy rules."""
    if not MANIFEST.is_file():
        return fail(f"missing {MANIFEST}")
    root = ET.parse(MANIFEST).getroot()
    if root is None:
        return fail(f"empty {MANIFEST}")
    application = root.find("application")
    if application is None:
        return fail("missing <application>")
    errors: list[str] = []
    check_internet(root, errors)
    check_application_flags(application, errors)
    names = index_components(application)
    check_plugins(names, errors)
    check_stripped(names, errors)
    if errors:
        for item in errors:
            print(f"error: {item}", file=sys.stderr)
        return 1
    print("privacy manifest: allowBackup=false, engines isolated, Godot merge stubs stripped")
    return 0


if __name__ == "__main__":
    sys.exit(main())
