#!/usr/bin/env python3
"""Fail when Kotlin code shows or says a literal text (KT-LINT-001, APP-I18N-001).

A child reads or hears these texts, so they live in the string resources of
every language. Tags, keys, and labels of animations are not user text.
"""

from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCES = (pathlib.Path("app/src/main/kotlin"), pathlib.Path("domain/src/main/kotlin"))
# A literal with two letters in a row.
WORDS = r'"[^"]*[^\W\d_]{2}[^"]*"'
TEMPLATE = re.compile(r"\$\{[^}\n]*\}|\$\w+")
USES = re.compile(
    r"(?:(?<![A-Za-z.])Text\(\s*(?:text\s*=\s*)?"
    r"|(?:contentDescription|stateDescription|placeholder|supportingText)\s*=\s*"
    r"|\.(?:say|queue|speak|setText|setTitle|setMessage)\(\s*"
    r"|(?<![A-Za-z])(?:text|hint)\s*=\s*"
    r"|Toast\.makeText\([^,]*,\s*)" + WORDS
)


def literals(text: str) -> list[int]:
    """Return the lines on which a literal is shown or said. Values in a template are not words."""
    text = TEMPLATE.sub("", text)
    return [text.count("\n", 0, match.start()) + 1 for match in USES.finditer(text)]


def find(root: pathlib.Path) -> list[str]:
    """Return each literal under [root] as path:line."""
    return [
        f"{path.relative_to(root)}:{line}"
        for source in SOURCES
        for path in sorted((root / source).rglob("*.kt"))
        for line in literals(path.read_text(encoding="utf-8"))
    ]


def main() -> int:
    """Print each literal and fail when there is one."""
    hits = find(ROOT)
    for hit in hits:
        print(f"{hit}: user text belongs in the string resources", file=sys.stderr)
    return 1 if hits else 0


if __name__ == "__main__":
    sys.exit(main())
