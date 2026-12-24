"""The manifest rules that keep child data and engine heaps in place."""

from __future__ import annotations

from xml.etree.ElementTree import Element as XmlElement

PACKAGE = "pt.mataventuras.app"
ANDROID = "{http://schemas.android.com/apk/res/android}"
TOOLS = "{http://schemas.android.com/tools}"

PLUGIN_PROCESSES = {
    "pt.mataventuras.plugin.KartPluginActivity": ":engine3d",
    "pt.mataventuras.plugin.RunnerPluginActivity": ":engine2d",
    "pt.mataventuras.app.engine.Kart3dActivity": ":engine3d",
    "pt.mataventuras.app.engine.Platformer2dActivity": ":engine2d",
}


def attr(element: XmlElement, name: str, ns: str = ANDROID) -> str:
    """Return a trimmed Android or tools attribute."""
    return (element.get(f"{ns}{name}") or "").strip()


def fqcn(name: str) -> str:
    """Expand a leading-dot class name with the application package."""
    if name.startswith("."):
        return PACKAGE + name
    return name


def check_internet(root: XmlElement, errors: list[str]) -> None:
    """Require the INTERNET permission to be removed.

    Args:
        root: The manifest element.
        errors: List that receives one message per violation.
    """
    for uses in root.findall("uses-permission"):
        name = attr(uses, "name")
        node = attr(uses, "node", TOOLS)
        if name == "android.permission.INTERNET" and node != "remove":
            errors.append("INTERNET must be tools:node=remove")


def check_application_flags(application: XmlElement, errors: list[str]) -> None:
    """Require backup and cleartext flags to stay off.

    Args:
        application: The application element of the manifest.
        errors: List that receives one message per violation.
    """
    if attr(application, "allowBackup") != "false":
        errors.append('android:allowBackup must be "false"')
    if attr(application, "fullBackupContent") != "false":
        errors.append('android:fullBackupContent must be "false"')
    rules = attr(application, "dataExtractionRules")
    if "@xml/data_extraction_rules" not in rules:
        errors.append("android:dataExtractionRules must point at data_extraction_rules")
    if attr(application, "usesCleartextTraffic") != "false":
        errors.append('android:usesCleartextTraffic must be "false"')


def index_components(application: XmlElement) -> dict[str, XmlElement]:
    """Index application children by fully qualified android:name."""
    names: dict[str, XmlElement] = {}
    for child in list(application):
        name = fqcn(attr(child, "name"))
        if name:
            names[name] = child
    return names


def check_plugins(names: dict[str, XmlElement], errors: list[str]) -> None:
    """Require reward activities to be unexported and process-isolated.

    Args:
        names: Application children by fully qualified name.
        errors: List that receives one message per violation.
    """
    for class_name, process in PLUGIN_PROCESSES.items():
        element = names.get(class_name)
        if element is None:
            errors.append(f"missing {class_name}")
            continue
        if attr(element, "exported") != "false":
            errors.append(f"{class_name} must be android:exported=false")
        if attr(element, "process") != process:
            errors.append(f"{class_name} must use android:process={process}")


def check_stripped(names: dict[str, XmlElement], errors: list[str]) -> None:
    """Require Godot merge stubs to be tools:node=remove."""
    stripped = (
        "org.godotengine.godot.utils.ProcessPhoenix",
        "androidx.core.content.FileProvider",
        "androidx.profileinstaller.ProfileInstallReceiver",
    )
    for class_name in stripped:
        element = names.get(class_name)
        if element is None:
            errors.append(f"missing tools:node=remove stub for {class_name}")
            continue
        if attr(element, "node", TOOLS) != "remove":
            errors.append(f"{class_name} must be tools:node=remove")
