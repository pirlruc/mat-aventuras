"""validate-yaml.py, which common-doc-verify runs from scripts/."""

from __future__ import annotations

import importlib
from pathlib import Path

import pytest

validate_yaml = importlib.import_module("validate-yaml")


def test_present_file_and_matching_glob(tmp_path: Path) -> None:
    """A present file and a glob that matches are accepted."""
    (tmp_path / "ok.yml").write_text("a: 1\n", encoding="utf-8")
    assert validate_yaml.main(["--root", str(tmp_path), "ok.yml"]) == 0
    assert validate_yaml.main(["--root", str(tmp_path), "--glob", "*.yml"]) == 0


@pytest.mark.parametrize(
    ("args", "message"),
    [
        (["missing.yml"], "missing YAML file(s): missing.yml"),
        (["--glob", "*.nope"], "glob matched nothing: *.nope"),
        ([], "no YAML files to parse"),
        (["bad.yml"], "while parsing"),
    ],
)
def test_failures_are_named(
    args: list[str], message: str, tmp_path: Path, capsys: pytest.CaptureFixture[str]
) -> None:
    """Missing files, empty globs, no input and bad YAML fail with a message."""
    (tmp_path / "bad.yml").write_text(":\n", encoding="utf-8")
    assert validate_yaml.main(["--root", str(tmp_path), *args]) == 1
    assert message in capsys.readouterr().err
