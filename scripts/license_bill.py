"""Read the licenses of a CycloneDX JSON bill (SC-LIC-002), and name the catalog ones."""

from __future__ import annotations

import json
import pathlib
from typing import Any

# Known SPDX identifiers for catalog artifacts (offline, no Maven fetch).
KNOWN: dict[str, str] = {
    "org.jetbrains.kotlin:kotlin-stdlib": "Apache-2.0",
    "org.jetbrains.kotlinx:kotlinx-coroutines-android": "Apache-2.0",
    "androidx.core:core-ktx": "Apache-2.0",
    "androidx.activity:activity-compose": "Apache-2.0",
    "androidx.lifecycle:lifecycle-runtime-ktx": "Apache-2.0",
    "androidx.lifecycle:lifecycle-viewmodel-compose": "Apache-2.0",
    "androidx.room:room-runtime": "Apache-2.0",
    "androidx.room:room-ktx": "Apache-2.0",
    "androidx.compose:compose-bom": "Apache-2.0",
    "androidx.compose.ui:ui": "Apache-2.0",
    "androidx.compose.material3:material3": "Apache-2.0",
    "com.google.android.material:material": "Apache-2.0",
    "junit:junit": "EPL-1.0",
    "dev.detekt:detekt-gradle-plugin": "Apache-2.0",
    "io.gitlab.arturbosch.detekt:detekt-gradle-plugin": "Apache-2.0",
    "org.jlleitschuh.gradle:ktlint-gradle": "MIT",
    "org.jetbrains.kotlinx:kover-gradle-plugin": "Apache-2.0",
    "org.godotengine:godot": "MIT",
    "androidx.fragment:fragment-ktx": "Apache-2.0",
    "androidx.security:security-crypto": "Apache-2.0",
    "net.zetetic:sqlcipher-android": "BSD-3-Clause",
}


def license_id(entry: dict[str, Any]) -> str:
    """Return the SPDX id, name, or expression of one license entry."""
    node = entry.get("license") or entry.get("expression") or {}
    if isinstance(node, str):
        return node
    return str(node.get("id") or node.get("name") or "UNKNOWN")


def component_rows(component: dict[str, Any]) -> list[tuple[str, str]]:
    """Return one component name paired with each of its licenses."""
    name = str(component.get("bom-ref") or component.get("name") or "unknown")
    ids = [license_id(entry) for entry in component.get("licenses") or []]
    return [(name, item) for item in ids or ["UNKNOWN"]]


def bill_rows(path: pathlib.Path) -> list[tuple[str, str]]:
    """Return component name and SPDX id pairs from a CycloneDX JSON bill."""
    document = json.loads(path.read_text(encoding="utf-8"))
    components = document.get("components", [])
    return [row for component in components for row in component_rows(component)]
