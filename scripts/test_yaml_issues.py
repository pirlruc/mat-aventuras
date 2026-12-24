"""Issue-id checks."""

from __future__ import annotations

import sys
from pathlib import Path
from types import ModuleType

import pytest

import issue_ids


def test_issue_id_errors() -> None:
    """Duplicate, blank, and colliding ids are reported."""
    data = {
        "milestones": [
            {
                "name": "Phase",
                "epics": [
                    {
                        "id": "MAT-1",
                        "title": "One",
                        "tasks": [
                            {"id": "MAT-1-T1", "title": "Task"},
                            {"id": "MAT-1-T2"},
                            {"id": ""},
                            {"id": "MAT-1", "title": "collides"},
                        ],
                    },
                    {"id": "MAT-1", "title": "dup"},
                    {"title": "no id"},
                    {"id": "MAT-2"},
                ],
            }
        ]
    }
    errors = issue_ids.collect_ids(data)
    assert any("duplicate epic" in item for item in errors)
    assert any("missing id" in item for item in errors)
    assert any("collides" in item for item in errors)
    assert any("missing title" in item for item in errors)


def test_issue_main(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """Main accepts an empty manifest and rejects a broken one."""
    module = scripts["validate-issues.py"]
    ok = tmp_path / "ok.yml"
    ok.write_text("milestones: []\n", encoding="utf-8")
    monkeypatch.setattr(sys, "argv", ["validate-issues.py", str(ok)])
    assert module.main() == 0
    bad = tmp_path / "bad.yml"
    bad.write_text("milestones:\n- epics:\n  - id: A\n", encoding="utf-8")
    monkeypatch.setattr(sys, "argv", ["validate-issues.py", str(bad)])
    assert module.main() == 1
    monkeypatch.setattr(sys, "argv", ["validate-issues.py", str(tmp_path / "nope.yml")])
    assert module.main() == 1
    monkeypatch.setattr(sys, "argv", ["validate-issues.py"])
    assert module.main() == 0
