#!/usr/bin/env python3
"""SC-LIC-001: scan Gradle version catalog licenses against allow/deny lists.

Empty allow and deny lists still run the gate: every declared module is reported,
and the job fails only when a denied license appears.
"""

from __future__ import annotations

import pathlib
import re
import sys

from license_bill import KNOWN, bill_rows

ROOT = pathlib.Path(__file__).resolve().parents[1]
CATALOG = ROOT / "gradle" / "libs.versions.toml"
THRESHOLDS = ROOT / "docs" / "guardrails" / "supply-chain" / "profile.thresholds.yml"
# Populate as third-party licenses are classified. Empty lists mean "deny nothing yet".
ALLOW: set[str] = set()
# Same ids as supply-chain profile.thresholds.yml license_deny_list.
_DENY_FALLBACK = {
    "AGPL-3.0",
    "SSPL-1.0",
    "BUSL-1.1",
    "Commons-Clause",
    "CC-BY-NC",
}

BILL = ROOT / "build" / "reports" / "cyclonedx" / "bom.json"


def load_deny() -> set[str]:
    """Merge the org license_deny_list with the local fallback."""
    denied = set(_DENY_FALLBACK)
    if not THRESHOLDS.is_file():
        return denied
    match = re.search(
        r"license_deny_list:\s*\[([^\]]*)\]",
        THRESHOLDS.read_text(encoding="utf-8"),
    )
    if match:
        denied.update(re.findall(r'"([^"]+)"', match.group(1)))
    return denied


DENY: set[str] = load_deny()


def modules() -> list[str]:
    """Return sorted Maven coordinates declared in the version catalog."""
    text = CATALOG.read_text(encoding="utf-8")
    found = re.findall(r'module\s*=\s*"([^"]+)"', text)
    found += re.findall(r'group\s*=\s*"([^"]+)"\s*,\s*name\s*=\s*"([^"]+)"', text)
    modules: list[str] = []
    for item in found:
        if isinstance(item, tuple):
            modules.append(f"{item[0]}:{item[1]}")
        else:
            modules.append(item)
    return sorted(set(modules))


def scanned() -> list[tuple[str, str]]:
    """Return the bill rows, or the catalog rows when no bill was built."""
    if BILL.is_file():
        print(f"SC-LIC-002 license scan ({BILL}):")
        return bill_rows(BILL)
    print("SC-LIC-001 license scan (version catalog):")
    return [(module, KNOWN.get(module, "UNKNOWN")) for module in modules()]


def violations(module: str, license_id: str) -> list[str]:
    """Return why one component fails the deny or the allow list."""
    found: list[str] = []
    if license_id in DENY:
        found.append(f"{module} uses denied license {license_id}")
    if ALLOW and license_id not in ALLOW and license_id != "UNKNOWN":
        found.append(f"{module} uses {license_id} which is outside the allow list")
    return found


def main() -> int:
    """Return 0 when no component uses a denied license."""
    denied: list[str] = []
    for module, license_id in scanned():
        print(f"  {module}: {license_id}")
        denied.extend(violations(module, license_id))
    for item in denied:
        print(item, file=sys.stderr)
    if denied:
        return 1
    print("no denied licenses")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
