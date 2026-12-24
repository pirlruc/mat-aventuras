#!/usr/bin/env python3
"""Fail closed if Kover XML does not meet kotlin/profile.thresholds.yml.

CI-022 and KT-TEST-002. Gates every included module. :data and :app are
required when the Android SDK is present. An overlay below the org floors
fails closed instead of being applied.
"""

from __future__ import annotations

from pathlib import Path

from coverage_floors import load_thresholds, thresholds_path
from kover_paths import reports
from kover_reports import check_report

ROOT = Path(__file__).resolve().parents[1]
THRESHOLDS_CANDIDATES = (
    ROOT / "docs" / "guardrails" / "kotlin" / "profile.thresholds.yml",
    ROOT / "config" / "kotlin.thresholds.yml",
)


def main() -> int:
    """Return 0 when every included module meets the coverage floors."""
    thresholds = load_thresholds(thresholds_path(THRESHOLDS_CANDIDATES))
    ok = True
    for name, path in reports(ROOT):
        ok = check_report(name, path, thresholds) and ok
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
