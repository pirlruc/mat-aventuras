#!/usr/bin/env python3
"""Fail when a packaged media file has no licence row or a different checksum.

The rows live in docs/media-licences.md. Every image, sound, font, and video
under app/src/main needs one, with a source, an author, an accepted licence, a
date, and the SHA-256 of the shipped bytes.
"""

from __future__ import annotations

import hashlib
import pathlib
import re
import sys
from typing import NamedTuple

ROOT = pathlib.Path(__file__).resolve().parents[1]
RECORD = pathlib.Path("docs/media-licences.md")
MEDIA = pathlib.Path("app/src/main")
SUFFIXES = frozenset(
    ".png .webp .jpg .jpeg .gif .bmp .svg .ogg .mp3 .wav .m4a .aac .flac .mid"
    " .ttf .otf .woff .woff2 .mp4 .webm .glb .gltf".split()
)
# Third-party media is CC0 only. "Own work" is drawn for this repository and
# carries the repository licence.
LICENCES = frozenset({"CC0-1.0", "Own work (GPL-3.0-only)"})
COLUMNS = 6


class Row(NamedTuple):
    """One line of the media table."""

    path: str
    source: str
    author: str
    licence: str
    date: str
    digest: str


def parse_rows(text: str) -> list[Row]:
    """Return the media rows. A media row starts with a path in backticks."""
    rows: list[Row] = []
    for line in text.splitlines():
        if not line.startswith("| `"):
            continue
        cells = [cell.strip().strip("`") for cell in line.strip().strip("|").split("|")]
        if len(cells) == COLUMNS:
            rows.append(Row(*cells))
    return rows


def row_problems(row: Row) -> list[str]:
    """Return what is missing or not accepted in one row."""
    problems: list[str] = []
    if row.licence not in LICENCES:
        problems.append(f"{row.path}: licence {row.licence!r} is not accepted")
    if row.licence == "CC0-1.0" and "https://" not in row.source:
        problems.append(f"{row.path}: no source link")
    if not row.source or not row.author:
        problems.append(f"{row.path}: source or author is empty")
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", row.date):
        problems.append(f"{row.path}: date is not YYYY-MM-DD")
    return problems


def media_files(root: pathlib.Path) -> dict[str, str]:
    """Map each media file under app/src/main to its SHA-256."""
    found: dict[str, str] = {}
    for path in sorted((root / MEDIA).rglob("*")):
        if path.is_file() and path.suffix.lower() in SUFFIXES:
            found[path.relative_to(root).as_posix()] = hashlib.sha256(path.read_bytes()).hexdigest()
    return found


def record_problems(rows: list[Row]) -> list[str]:
    """Return what is wrong in the record itself."""
    paths = [row.path for row in rows]
    twice = [f"{path}: recorded twice" for path in sorted(set(paths)) if paths.count(path) > 1]
    return twice + [problem for row in rows for problem in row_problems(row)]


def check(root: pathlib.Path) -> list[str]:
    """Return every mismatch between the record and the packaged files."""
    record = root / RECORD
    if not record.is_file():
        return [f"{RECORD.as_posix()} is missing"]
    rows = parse_rows(record.read_text(encoding="utf-8"))
    problems = record_problems(rows)
    recorded = {row.path: row for row in rows}
    files = media_files(root)
    for path, digest in files.items():
        if path not in recorded:
            problems.append(f"{path}: no row in {RECORD.as_posix()} (sha256 {digest})")
        elif recorded[path].digest != digest:
            problems.append(f"{path}: checksum differs, the file is {digest}")
    problems.extend(f"{path}: recorded but not packaged" for path in recorded if path not in files)
    return problems


def main() -> int:
    """Return 0 when every packaged media file matches its row."""
    problems = check(ROOT)
    for problem in problems:
        print(f"media-licences: {problem}", file=sys.stderr)
    if problems:
        return 1
    print(f"media-licences: {len(media_files(ROOT))} files recorded")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
