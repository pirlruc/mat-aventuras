"""Load the CI helpers, hyphenated file names included."""

from __future__ import annotations

import importlib
from types import ModuleType

import pytest

NAMES = (
    "validate-issues.py",
    "verify-licenses.py",
    "verify-companion-pins.py",
    "verify-kdoc.py",
    "verify-privacy-manifest.py",
    "verify-coverage.py",
    "verify-media-licences.py",
    "check-hardcoded-ui.py",
)


@pytest.fixture(scope="module")
def scripts() -> dict[str, ModuleType]:
    """Import the CI helpers once per test module.

    The import name is the file stem, so mutmut can match each mutant to it.
    """
    return {name: importlib.import_module(name.removesuffix(".py")) for name in NAMES}
