"""Prints the java command that starts an ATLauncher instance in another game directory.

The arguments are separated by NUL bytes. The player is offline, so no account is involved.

    python3 launch_command.py <launcher dir> <instance name> <game dir>
"""

import json
import re
import sys
from pathlib import Path


def allowed(entry: dict) -> bool:
    rules = entry.get("rules")
    if rules is None:
        return True
    return any(
        rule["action"] == "allow" and "features" not in rule and rule.get("os", {}).get("name") == "osx"
        for rule in rules
    )


def arguments(entries: list) -> list[str]:
    flat: list[str] = []
    for entry in entries:
        if isinstance(entry, str):
            flat.append(entry)
        elif allowed(entry):
            value = entry["value"]
            flat += [value] if isinstance(value, str) else value
    return flat


def main() -> None:
    launcher, name, game_dir = Path(sys.argv[1]), sys.argv[2], Path(sys.argv[3])
    instance = json.loads((launcher / "instances" / name / "instance.json").read_text())
    settings = instance["launcher"]
    libraries = launcher / "libraries"
    jars = [
        libraries / library["downloads"]["artifact"]["path"]
        for library in instance["libraries"]
        if allowed(library) and "artifact" in library["downloads"]
    ]
    version = instance["id"]
    jars.append(libraries / f"net/minecraft/client/{version}/client-{version}.jar")
    natives = game_dir / "natives"
    natives.mkdir(exist_ok=True)

    values = {
        "auth_player_name": "BootProfile",
        "version_name": version,
        "game_directory": str(game_dir),
        "assets_root": str(launcher / "assets"),
        "assets_index_name": instance["assets"],
        "auth_uuid": "0" * 32,
        "auth_access_token": "0",
        "clientid": "",
        "auth_xuid": "",
        "user_type": "legacy",
        "version_type": "release",
        "natives_directory": str(natives),
        "launcher_name": "boot-profile",
        "launcher_version": "1",
        "classpath": ":".join(map(str, jars)),
        "classpath_separator": ":",
        "library_directory": str(libraries),
    }
    java = next((launcher / "runtimes/minecraft" / instance["javaVersion"]["component"]).glob("**/bin/java"))
    command = [
        str(java),
        f"-Xmx{settings['maximumMemory']}M",
        *settings["javaArguments"].split(),
        *arguments(instance["arguments"]["jvm"]),
        instance["mainClass"],
        *arguments(instance["arguments"]["game"]),
    ]
    filled = [re.sub(r"\$\{(\w+)\}", lambda match: values[match[1]], argument) for argument in command]
    sys.stdout.write("\0".join(filled) + "\0")


main()
