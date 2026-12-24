"""Missing, duplicate, and colliding epic and task ids of docs/issues.yml."""

from __future__ import annotations

from typing import Any


def _remember(ident: str, seen: set[str], other: set[str], kind: str) -> list[str]:
    """Record one id and report duplicates or epic/task collisions."""
    errors: list[str] = []
    if ident in seen:
        errors.append(f"duplicate {kind} id: {ident}")
    if ident in other:
        other_kind = "task" if kind == "epic" else "epic"
        errors.append(f"{kind} id collides with {other_kind} id: {ident}")
    seen.add(ident)
    return errors


def _check_task(task: dict[str, Any], epic_id: str, epics: set[str], tasks: set[str]) -> list[str]:
    """Return id and title errors for one task."""
    tid = str(task.get("id") or "")
    if not tid:
        return [f"task missing id under epic {epic_id}"]
    errors = _remember(tid, tasks, epics, "task")
    if not task.get("title"):
        errors.append(f"task {tid} missing title")
    return errors


def _check_epic(
    epic: dict[str, Any], milestone: str, epics: set[str], tasks: set[str]
) -> list[str]:
    """Return id, title, and task errors for one epic."""
    eid = str(epic.get("id") or "")
    if not eid:
        return [f"epic missing id in milestone {milestone}"]
    errors = _remember(eid, epics, tasks, "epic")
    if not epic.get("title"):
        errors.append(f"epic {eid} missing title")
    for task in epic.get("tasks") or []:
        errors.extend(_check_task(task, eid, epics, tasks))
    return errors


def collect_ids(data: dict[str, Any]) -> list[str]:
    """Return manifest id errors. An empty list means the ids are unique."""
    errors: list[str] = []
    epics: set[str] = set()
    tasks: set[str] = set()
    for milestone in data.get("milestones") or []:
        name = str(milestone.get("name") or "?")
        for epic in milestone.get("epics") or []:
            errors.extend(_check_epic(epic, name, epics, tasks))
    return errors
