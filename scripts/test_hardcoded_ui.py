"""User text in Kotlin code."""

from __future__ import annotations

from pathlib import Path
from types import ModuleType

import pytest


@pytest.fixture(name="module", scope="module")
def fixture_module(scripts: dict[str, ModuleType]) -> ModuleType:
    """Return the script under test."""
    return scripts["check-hardcoded-ui.py"]


@pytest.mark.parametrize(
    "code",
    [
        'Text("Olá")',
        'Text(\n    text = "Jogar",\n)',
        'contentDescription = "Fechar"',
        'speaker.say("Boa!")',
        'TextView(this).apply { text = "Saltar" }',
        'Toast.makeText(this, "Erro", 1)',
        'Text("$name ganhou")',
    ],
)
def test_a_shown_literal_is_found(module: ModuleType, code: str) -> None:
    """Text, descriptions, and speech count, on one line or on two."""
    assert module.literals(f"\n{code}\n")[0] >= 2


@pytest.mark.parametrize(
    "code",
    [
        "Text(stringResource(R.string.play))",
        'Text("$done / $every")',
        'Text("${row.points}")',
        'Modifier.testTag("prize-pause")',
        'animateFloatAsState(1f, label = "prize")',
        'speaker.say(resources.getString(line, "a"))',
        'Text("★")',
    ],
)
def test_resources_and_symbols_are_accepted(module: ModuleType, code: str) -> None:
    """Resources, numbers, tags, and symbols are the same in every language."""
    assert module.literals(code) == []


def test_only_app_and_domain_sources_are_read(module: ModuleType, tmp_path: Path) -> None:
    """A test source may hold literals."""
    for folder in ("app/src/main/kotlin", "app/src/test/kotlin"):
        file = tmp_path / folder / "Screen.kt"
        file.parent.mkdir(parents=True)
        file.write_text('Text("Olá")\n', encoding="utf-8")
    assert module.find(tmp_path) == ["app/src/main/kotlin/Screen.kt:1"]


def test_main_fails_on_a_literal(
    module: ModuleType,
    tmp_path: Path,
    monkeypatch: pytest.MonkeyPatch,
    capsys: pytest.CaptureFixture[str],
) -> None:
    """The exit code is the gate."""
    monkeypatch.setattr(module, "ROOT", tmp_path)
    assert module.main() == 0
    file = tmp_path / "domain/src/main/kotlin/A.kt"
    file.parent.mkdir(parents=True)
    file.write_text('Text("Olá")\n', encoding="utf-8")
    assert module.main() == 1
    assert "domain/src/main/kotlin/A.kt:1" in capsys.readouterr().err
