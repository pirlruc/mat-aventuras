"""The reasons the gates print. A gate that fails without a reason is not fixable."""

from __future__ import annotations

from pathlib import Path

import defusedxml.ElementTree as ET
import pytest

import coverage_floors
import detect_changes
import kover_paths
import kover_reports
import manifest_rules


@pytest.mark.parametrize(
    ("text", "reason"),
    [
        (None, "error: missing thresholds file "),
        ("- 1\n", "error: thresholds file is not a mapping\n"),
        ("branch_coverage: 95\n", "'statement_coverage' missing or empty\n"),
        ("statement_coverage: 95\nbranch_coverage:\n", "'branch_coverage' missing or empty\n"),
    ],
)
def test_threshold_reasons(
    tmp_path: Path, capsys: pytest.CaptureFixture[str], text: str | None, reason: str
) -> None:
    """Each broken thresholds file exits 1 and says why."""
    path = tmp_path / "floors.yml"
    if text is not None:
        path.write_text(text, encoding="utf-8")
    with pytest.raises(SystemExit) as stop:
        coverage_floors.load_thresholds(path)
    assert stop.value.code == 1
    assert reason in capsys.readouterr().err


def test_counter_percent(capsys: pytest.CaptureFixture[str]) -> None:
    """The percentage is covered over all, for the asked counter only."""
    root = ET.fromstring(
        "<report><counter type='LINE' missed='1' covered='3'/>"
        "<counter type='BRANCH' missed='3' covered='1'/>"
        "<counter type='CLASS' covered='2'/><counter type='METHOD' missed='2'/></report>"
    )
    assert kover_reports.counter_percent(root, "LINE") == 75.0
    assert kover_reports.counter_percent(root, "BRANCH") == 25.0
    assert kover_reports.counter_percent(root, "CLASS") == 100.0
    assert kover_reports.counter_percent(root, "METHOD") == 0.0
    with pytest.raises(SystemExit) as stop:
        kover_reports.counter_percent(root, "INSTRUCTION")
    assert stop.value.code == 1
    assert capsys.readouterr().err == "error: no INSTRUCTION counter in Kover report\n"


def test_coverage_floor_is_inclusive(capsys: pytest.CaptureFixture[str]) -> None:
    """A percentage on the floor passes. One under it names the module."""
    assert not kover_reports.below("app", "branch", 95.0, 95)
    assert kover_reports.below("app", "branch", 94.0, 95)
    assert capsys.readouterr().err == "error: app branch coverage 94.00% < 95\n"


@pytest.mark.parametrize(
    ("variable", "expected"), [("ANDROID_HOME", True), ("ANDROID_SDK_ROOT", True)]
)
def test_sdk_from_the_environment(
    tmp_path: Path, monkeypatch: pytest.MonkeyPatch, variable: str, expected: bool
) -> None:
    """Either SDK variable counts when it names a folder."""
    monkeypatch.delenv("ANDROID_HOME", raising=False)
    monkeypatch.delenv("ANDROID_SDK_ROOT", raising=False)
    monkeypatch.setenv(variable, str(tmp_path))
    assert kover_paths.android_sdk_present(tmp_path / "repo") is expected


def test_application_flag_reasons() -> None:
    """A bare application element reports every flag."""
    errors: list[str] = []
    manifest_rules.check_application_flags(ET.fromstring("<application/>"), errors)
    assert errors == [
        'android:allowBackup must be "false"',
        'android:fullBackupContent must be "false"',
        "android:dataExtractionRules must point at data_extraction_rules",
        'android:usesCleartextTraffic must be "false"',
    ]


def test_filter_arguments_come_from_the_environment(
    tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """The workflow passes the event, base, and output file as variables."""
    seen: list[tuple[str, str, str]] = []

    def decide(event: str, base: str, before: str) -> dict[str, bool]:
        """Record the arguments."""
        seen.append((event, base, before))
        return {"code": False, "python": True}

    output = tmp_path / "out"
    output.write_text("first=1\n", encoding="utf-8")
    monkeypatch.setattr(detect_changes, "decide", decide)
    for name, value in (("EVENT", "push"), ("BASE", "main"), ("BEFORE", "abc")):
        monkeypatch.setenv(name, value)
    monkeypatch.setenv("GITHUB_OUTPUT", str(output))
    assert detect_changes.main([]) == 0
    assert seen == [("push", "main", "abc")]
    assert output.read_text(encoding="utf-8") == "first=1\ncode=false\npython=true\n"
