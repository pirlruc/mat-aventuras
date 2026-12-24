"""The path filters of the changes jobs."""

from __future__ import annotations

from collections.abc import Sequence
from pathlib import Path

import pytest

import detect_changes


def fake_git(names: str, calls: list[list[str]]) -> detect_changes.Git:
    """Return a git runner that records calls and reports one diff."""

    def run(args: Sequence[str]) -> str:
        """Record one call."""
        calls.append(list(args))
        return names if args[0] == "diff" else ""

    return run


@pytest.mark.parametrize(
    "path",
    [
        "app/src/main/AndroidManifest.xml",
        "gradlew",
        "gradlew.bat",
        "config/detekt.yml",
        ".github/workflows/android-gradle.yml",
        ".editorconfig",
        "docs/guardrails",
        "requirements-ci.txt",
        ".devcontainer/Dockerfile",
        "scripts/verify-coverage.py",
    ],
)
def test_code_paths(path: str) -> None:
    """A change that can alter the Android build runs the Android jobs."""
    assert detect_changes.CODE.search(path)


@pytest.mark.parametrize("path", ["README.md", "docs/issues.yml", "docs/architecture.md"])
def test_documentation_only(path: str) -> None:
    """A documentation change runs neither group."""
    flags = detect_changes.decide("pull_request", "main", "", fake_git(path, []))
    assert flags == {"code": False, "python": False}


def test_pull_request_diffs_the_base() -> None:
    """A pull request fetches the base and lists both sides of a rename."""
    calls: list[list[str]] = []
    flags = detect_changes.decide(
        "pull_request", "main", "", fake_git("app/a.kt\nscripts/a.py", calls)
    )
    assert flags == {"code": True, "python": True}
    assert calls[0] == ["fetch", "--depth=1", "origin", "main"]
    assert "--no-renames" in calls[1]


def test_push_and_other_events() -> None:
    """A push filters only Python. Other events run everything."""
    pushed = detect_changes.decide("push", "", "a" * 40, fake_git("README.md", []))
    assert pushed == {"code": True, "python": False}
    for event, before in (("push", detect_changes.NO_COMMIT), ("schedule", "")):
        assert detect_changes.decide(event, "", before, fake_git("", [])) == {
            "code": True,
            "python": True,
        }


def test_main_writes_the_output(tmp_path: Path) -> None:
    """The flags go to the step output file."""
    output = tmp_path / "out"
    assert detect_changes.main(["--event", "schedule", "--output", str(output)]) == 0
    assert output.read_text(encoding="utf-8") == "code=true\npython=true\n"


def test_git_runs(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    """The default runner returns the output of git."""
    monkeypatch.chdir(tmp_path)
    assert detect_changes.git(["--version"]).startswith("git version")


def test_main_without_an_output_file(
    monkeypatch: pytest.MonkeyPatch, capsys: pytest.CaptureFixture[str]
) -> None:
    """Outside a runner the flags are only printed."""
    monkeypatch.delenv("GITHUB_OUTPUT", raising=False)
    assert detect_changes.main(["--event", "workflow_dispatch"]) == 0
    assert capsys.readouterr().out == "code=true\npython=true\n"
