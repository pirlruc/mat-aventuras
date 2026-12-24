#!/usr/bin/env python3
"""Decide which path-filtered jobs a GitHub event needs (CI-044).

android-gradle, android-codeql, android-mobsf, ci, and python-quality each have a
``changes`` job that runs this file, so the filters exist once. Standard library
only: the job runs it before anything is installed.
"""

from __future__ import annotations

import argparse
import os
import re
import subprocess
import sys
from collections.abc import Callable, Sequence
from pathlib import Path

# Anything that can change what the Android jobs build, test, or scan.
CODE = re.compile(
    r"^(app|data|domain|gradle|libs|scripts|config)/"
    r"|^(build|settings)\.gradle\.kts$"
    r"|^gradle\.properties$"
    r"|^gradlew(\.bat)?$"
    r"|^\.editorconfig$"
    r"|^\.github/(workflows|dependencies)/"
    r"|^docs/guardrails$"
    r"|^\.gitmodules$"
    r"|(^|/)(requirements[^/]*\.txt|uv\.lock|pyproject\.toml|Dockerfile)$"
)

# Anything that can change what the Python gates read.
PYTHON = re.compile(
    r"\.py$"
    r"|^scripts/"
    r"|(^|/)(requirements[^/]*\.(in|txt)|uv\.lock|pyproject\.toml|Dockerfile)$"
    r"|^\.python-version$"
    r"|^\.github/(workflows|dependencies)/"
    r"|^docs/guardrails$"
    r"|^\.gitmodules$"
    r"|^docs/(companion-pins|guardrail-deviations)\.yml$"
    r"|^gradle/libs\.versions\.toml$"
    r"|^config/python\.thresholds\.yml$"
    r"|^app/src/main/(AndroidManifest\.xml|res/xml/)"
)

NO_COMMIT = "0" * 40

Git = Callable[[Sequence[str]], str]


def git(args: Sequence[str]) -> str:
    """Run git in the working directory and return its output."""
    # Fixed argv, no shell.
    done = subprocess.run(["git", *args], check=True, capture_output=True, text=True)
    return done.stdout


def changed(spec: Sequence[str], run: Git) -> list[str]:
    """Return the paths of a diff. A rename lists the old and the new path."""
    return run(["diff", "--name-only", "--no-renames", *spec]).splitlines()


def decide(event: str, base: str, before: str, run: Git = git) -> dict[str, bool]:
    """Return which filtered job groups must run.

    A pull request is compared with its base. A push runs every Android job and
    compares the Python paths with the commit before the push. A schedule, a
    manual run, and the first push of a branch run everything.

    Args:
        event: ``github.event_name``.
        base: ``github.base_ref``, for a pull request.
        before: ``github.event.before``, for a push.
        run: Git runner.

    Returns:
        ``code`` and ``python`` flags.
    """
    if event == "pull_request":
        run(["fetch", "--depth=1", "origin", base])
        names = changed([f"origin/{base}...HEAD"], run)
        return {
            "code": any(CODE.search(name) for name in names),
            "python": any(PYTHON.search(name) for name in names),
        }
    if event == "push" and before not in ("", NO_COMMIT):
        names = changed([before, "HEAD"], run)
        return {"code": True, "python": any(PYTHON.search(n) for n in names)}
    return {"code": True, "python": True}


def main(argv: Sequence[str] | None = None) -> int:
    """Write ``code=`` and ``python=`` lines to the step output file.

    Args:
        argv: Command-line arguments without the program name.

    Returns:
        0 when the outputs are written.
    """
    parser = argparse.ArgumentParser(description="Path filter for CI jobs.")
    parser.add_argument("--event", default=os.environ.get("EVENT", ""))
    parser.add_argument("--base", default=os.environ.get("BASE", ""))
    parser.add_argument("--before", default=os.environ.get("BEFORE", ""))
    parser.add_argument("--output", default=os.environ.get("GITHUB_OUTPUT"))
    args = parser.parse_args(argv)
    flags = decide(args.event, args.base, args.before)
    lines = "".join(f"{key}={str(value).lower()}\n" for key, value in flags.items())
    sys.stdout.write(lines)
    if args.output:
        with Path(args.output).open("a", encoding="utf-8") as handle:
            handle.write(lines)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
