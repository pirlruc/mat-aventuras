"""License scan, companion pins, and KDoc."""

from __future__ import annotations

import json
import subprocess
from pathlib import Path
from types import ModuleType

import pytest
import yaml

import kotlin_decls
import license_bill
import pin_callers

ROOT = Path(__file__).resolve().parents[1]


def test_licenses_pass(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """The version catalog has no denied license."""
    monkeypatch.setattr(scripts["verify-licenses.py"], "BILL", tmp_path / "missing.json")
    assert scripts["verify-licenses.py"].main() == 0


def test_licenses_denied_and_allow(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """A denied id and an allow-list miss both fail."""
    module = scripts["verify-licenses.py"]
    monkeypatch.setattr(module, "BILL", tmp_path / "missing.json")
    first = module.modules()[0]
    monkeypatch.setitem(module.KNOWN, first, "AGPL-3.0")
    assert module.main() == 1
    monkeypatch.setitem(module.KNOWN, first, "Apache-2.0")
    monkeypatch.setattr(module, "ALLOW", {"MIT"})
    assert module.main() == 1


def test_licenses_read_the_cyclonedx_bill(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """A denied license in the CycloneDX bill fails the gate."""
    module = scripts["verify-licenses.py"]
    bill = tmp_path / "bom.json"
    bill.write_text(
        '{"components":[{"name":"ok","licenses":[{"license":{"id":"Apache-2.0"}}]},'
        '{"name":"bad","licenses":[{"license":{"id":"BUSL-1.1"}}]}]}',
        encoding="utf-8",
    )
    monkeypatch.setattr(module, "BILL", bill)
    assert module.main() == 1


def test_license_group_name(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """group/name catalog rows become coordinates."""
    module = scripts["verify-licenses.py"]
    catalog = tmp_path / "libs.versions.toml"
    catalog.write_text(
        'mod = { module = "com.example:other" }\nlib = { group = "com.example", name = "lib" }\n',
        encoding="utf-8",
    )
    monkeypatch.setattr(module, "CATALOG", catalog)
    found = module.modules()
    assert "com.example:lib" in found
    assert "com.example:other" in found


def test_pins_mismatch(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """A missing field and a gitlink mismatch fail."""
    module = scripts["verify-companion-pins.py"]
    pins = tmp_path / "pins.yml"
    pins.write_text(
        "guardrails:\n  path: docs/guardrails\n  sha: abc\nscaffold: {}\n",
        encoding="utf-8",
    )
    monkeypatch.setattr(module, "PINS", pins)
    monkeypatch.setattr(module, "gitlink_sha", lambda path: "abc")
    assert module.main() == 1


def test_pins_match_and_missing(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """Matching pins pass. A missing file fails. The real gitlink resolves."""
    module = scripts["verify-companion-pins.py"]
    pins = tmp_path / "pins.yml"
    pins.write_text(
        "guardrails:\n  path: docs/guardrails\n  sha: abc\n  tag: '1'\n"
        "scaffold:\n  path: .github/scaffold\n  sha: def\n  tag: '2'\n",
        encoding="utf-8",
    )
    monkeypatch.setattr(module, "PINS", pins)

    def gitlink(path: str) -> str:
        """Return the sha recorded for this test's two companions."""
        return "abc" if "guardrails" in path else "def"

    monkeypatch.setattr(module, "gitlink_sha", gitlink)
    monkeypatch.setattr(module, "check_callers", lambda data, root: [])
    assert module.main() == 0
    monkeypatch.setattr(module, "PINS", tmp_path / "missing.yml")
    assert module.main() == 1
    assert "BUSL-1.1" in scripts["verify-licenses.py"].DENY
    assert "CC-BY-NC" in scripts["verify-licenses.py"].DENY


def test_kdoc_missing_and_present(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """A type outside the KDoc window fails. A documented type passes."""
    module = scripts["verify-kdoc.py"]
    source = tmp_path / "domain" / "src" / "main" / "kotlin"
    source.mkdir(parents=True)
    (source / "Sample.kt").write_text(
        "/** Documented. */\nclass Ok\n" + ("\n" * 30) + "class Missing\n  class Nested\n",
        encoding="utf-8",
    )
    monkeypatch.setattr(module, "ROOT", tmp_path)
    monkeypatch.setattr(module, "SRC_GLOBS", ("domain/src/main/kotlin/**/*.kt",))
    total, missing = kotlin_decls.scan_file(source / "Sample.kt", tmp_path)
    assert total == 2
    assert any(item.endswith(":Missing") for item in missing)
    hidden = "class Foo private constructor"
    decl = kotlin_decls.DECL.match(hidden)
    assert decl is not None
    assert kotlin_decls.is_public_decl(hidden, decl) is False
    assert module.main() == 1
    (source / "Sample.kt").write_text("/** Documented. */\nclass Ok\n", encoding="utf-8")
    assert module.main() == 0


def test_caller_refs_must_match_the_pin(tmp_path: Path) -> None:
    """A uses ref and a scripts_ref that drift from the record both fail."""
    workflows = tmp_path / ".github" / "workflows"
    workflows.mkdir(parents=True)
    (workflows / "a.yml").write_text(
        "jobs:\n"
        "  local:\n    runs-on: x\n"
        "  other:\n    uses: someone/else/.github/workflows/w.yml@abc\n"
        "  call:\n"
        "    uses: pirlruc/commondevops/.github/workflows/w.yml@good\n"
        "    with:\n      scripts_ref: stale\n",
        encoding="utf-8",
    )
    pins = {"commondevops": {"sha": "good", "tag": "v1"}}
    errors = pin_callers.check_callers(pins, tmp_path)
    assert errors == ["a.yml: commondevops ref stale != documented sha good"]


def test_maestro_digest(tmp_path: Path) -> None:
    """The digest must be well formed and present in the script."""
    script = tmp_path / "scripts" / "run-maestro.sh"
    script.parent.mkdir()
    script.write_text("none\n", encoding="utf-8")
    assert pin_callers.check_maestro({}, tmp_path) is None
    short = {"android_maestro": {"digest": "sha256:ab"}}
    assert "64 hex" in str(pin_callers.check_maestro(short, tmp_path))
    digest = "sha256:" + "a" * 64
    entry = {"android_maestro": {"digest": digest}}
    assert "does not contain" in str(pin_callers.check_maestro(entry, tmp_path))
    script.write_text(digest, encoding="utf-8")
    assert pin_callers.check_maestro(entry, tmp_path) is None


def test_license_entry_shapes(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """An expression string, a missing license, and a failing main are reported."""
    assert license_bill.component_rows({"name": "a"}) == [("a", "UNKNOWN")]
    assert license_bill.license_id({"expression": "MIT OR Apache-2.0"}) == "MIT OR Apache-2.0"
    assert license_bill.license_id({"license": {"name": "Custom"}}) == "Custom"
    module = scripts["verify-licenses.py"]
    assert module.violations("a", "AGPL-3.0") == ["a uses denied license AGPL-3.0"]
    monkeypatch.setattr(module, "THRESHOLDS", tmp_path / "missing.yml")
    assert "SSPL-1.0" in module.load_deny()
    (tmp_path / "other.yml").write_text("other: 1\n", encoding="utf-8")
    monkeypatch.setattr(module, "THRESHOLDS", tmp_path / "other.yml")
    assert "SSPL-1.0" in module.load_deny()


def test_shared_ci_deny_list_covers_the_org_list(scripts: dict[str, ModuleType]) -> None:
    """SC-LIC-005: the deny list of the gate holds every org entry and GPL conflicts."""
    workflow = yaml.safe_load((ROOT / ".github/workflows/shared-ci.yml").read_text("utf-8"))
    inputs = workflow["jobs"]["supply-chain"]["with"]
    assert inputs["license_engine"] == "spdx-deny"
    denied = set(json.loads(inputs["license_deny_list"]))
    assert scripts["verify-licenses.py"].DENY <= denied
    assert {"GPL-2.0-only", "EPL-2.0", "CDDL-1"} <= denied


def test_gitlink_mismatch(scripts: dict[str, ModuleType], monkeypatch: pytest.MonkeyPatch) -> None:
    """A gitlink that differs from the documented sha is reported."""
    module = scripts["verify-companion-pins.py"]
    monkeypatch.setattr(module, "gitlink_sha", lambda path: "other")
    entry = {"path": "docs/guardrails", "sha": "abc", "tag": "1"}
    assert "gitlink other != documented sha abc" in str(module.check_entry("guardrails", entry))


def test_gitlink_sha_reads_the_index(
    scripts: dict[str, ModuleType], tmp_path: Path, monkeypatch: pytest.MonkeyPatch
) -> None:
    """The staged object id is returned. A missing path exits."""
    for args in (["init", "-q"], ["add", "a"]):
        (tmp_path / "a").write_text("x\n", encoding="utf-8")
        subprocess.run(["git", *args], cwd=tmp_path, check=True)
    module = scripts["verify-companion-pins.py"]
    monkeypatch.setattr(module, "ROOT", tmp_path)
    assert module.gitlink_sha("a") == "587be6b4c3f93f93c489c0111bba5596147a26cb"
    with pytest.raises(SystemExit):
        module.gitlink_sha("no/such/gitlink")
