"""Licence rows and checksums of the packaged media."""

from __future__ import annotations

import hashlib
import importlib.util
import sys
from pathlib import Path
from types import ModuleType

import pytest

SCRIPT = Path(__file__).resolve().parents[1] / "scripts" / "verify-media-licences.py"
BYTES = b"picture"
DIGEST = hashlib.sha256(BYTES).hexdigest()
FILE = "app/src/main/assets/art/a.png"
SOURCE = "https://example.org/pack"


@pytest.fixture(name="module", scope="module")
def fixture_module() -> ModuleType:
    """Load the hyphenated script."""
    spec = importlib.util.spec_from_file_location("ci_verify_media_licences", SCRIPT)
    assert spec is not None and spec.loader is not None
    module = importlib.util.module_from_spec(spec)
    sys.modules[spec.name] = module
    spec.loader.exec_module(module)
    return module


def write(root: Path, *rows: str) -> None:
    """Create one media file, one ignored file, and the record."""
    art = root / FILE
    art.parent.mkdir(parents=True)
    art.write_bytes(BYTES)
    (art.parent / "atlas.json").write_text("{}", encoding="utf-8")
    record = root / "docs" / "media-licences.md"
    record.parent.mkdir()
    record.write_text("# Media\n\n| File | Source |\n| --- | --- |\n" + "\n".join(rows), encoding="utf-8")


def row(
    path: str = FILE,
    source: str = SOURCE,
    licence: str = "CC0-1.0",
    date: str = "2026-12-24",
    digest: str = DIGEST,
) -> str:
    """Build one table row."""
    return f"| `{path}` | {source} | Ana | {licence} | {date} | `{digest}` |"


def test_repository_media_is_recorded(module: ModuleType) -> None:
    """Every file this repository ships has a matching row."""
    assert module.main() == 0


def test_matching_row_passes(module: ModuleType, tmp_path: Path) -> None:
    """A complete row with the right checksum has no findings."""
    write(tmp_path, row())
    assert module.check(tmp_path) == []


def test_own_work_needs_no_link(module: ModuleType, tmp_path: Path) -> None:
    """Media drawn for the repository names no download."""
    write(tmp_path, row(source="Drawn here", licence="Own work (GPL-3.0-only)"))
    assert module.check(tmp_path) == []


@pytest.mark.parametrize(
    ("rows", "finding"),
    [
        ([], "no row in"),
        ([row(digest="0" * 64)], "checksum differs"),
        ([row(licence="CC-BY-4.0")], "is not accepted"),
        ([row(source="a disk")], "no source link"),
        ([row(source="", licence="Own work (GPL-3.0-only)")], "source or author is empty"),
        ([row(date="today")], "date is not"),
        ([row(), row()], "recorded twice"),
        ([row(), row(path="app/src/main/assets/art/gone.png")], "recorded but not packaged"),
        ([f"| `{FILE}` | too short |"], "no row in"),
    ],
)
def test_bad_records_fail(module: ModuleType, tmp_path: Path, rows: list[str], finding: str) -> None:
    """Each gap in the record is reported."""
    write(tmp_path, *rows)
    problems = module.check(tmp_path)
    assert any(finding in problem for problem in problems), problems


def test_missing_record_fails(
    module: ModuleType, tmp_path: Path, monkeypatch: pytest.MonkeyPatch, capsys: pytest.CaptureFixture[str]
) -> None:
    """No record at all fails the gate and says so."""
    monkeypatch.setattr(module, "ROOT", tmp_path)
    assert module.main() == 1
    assert "docs/media-licences.md is missing" in capsys.readouterr().err
