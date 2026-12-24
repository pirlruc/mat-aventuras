"""Find public Kotlin types without KDoc."""

from __future__ import annotations

import pathlib
import re

DECL = re.compile(
    r"^(\s*)(?:(?:data|inner|enum|sealed|abstract|open|value|inline)\s+)*"
    r"(class|interface|object|typealias)\s+([A-Za-z_][A-Za-z0-9_]*)",
)
SKIP_NAMES = {"Companion"}


def is_public_decl(raw: str, match: re.Match[str]) -> bool:
    """Return true for a top-level public type declaration."""
    indent = match.group(1)
    name = match.group(3)
    if name in SKIP_NAMES or indent != "":
        return False
    hidden = ("private ", "internal ", "protected ")
    return not any(token in raw for token in hidden)


def scan_file(path: pathlib.Path, root: pathlib.Path) -> tuple[int, list[str]]:
    """Count public types in one file and list those without KDoc."""
    missing: list[str] = []
    total = 0
    lines = path.read_text(encoding="utf-8").splitlines()
    for index, raw in enumerate(lines):
        match = DECL.match(raw.rstrip())
        if match is None or not is_public_decl(raw, match):
            continue
        total += 1
        lookback = "\n".join(lines[max(0, index - 24) : index])
        if "/**" not in lookback:
            name = match.group(3)
            missing.append(f"{path.relative_to(root)}:{index + 1}:{name}")
    return total, missing
