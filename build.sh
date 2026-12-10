#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "$0")" && pwd)
game=${PZ_ROOT:-'/home/cjstorrs/games/Project Zomboid Linux 42.20.0/game/projectzomboid'}
game_jar=${PROJECT_ZOMBOID_JAR:-"$game/projectzomboid.jar"}
agent_jar=${ZOMBIE_BUDDY_JAR:-"$game/ZombieBuddy.jar"}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
javac_command=${JAVAC:-javac}
class_path="$game_jar"
javac_version=$("$javac_command" -version 2>&1)
javac_major=${javac_version#javac }
javac_major=${javac_major%%.*}
if (( javac_major < 25 )); then
    # javac reads only the API of these temporary class copies. The game JAR is never rewritten.
    class_path="$work/game-api.jar"
    python3 - "$game_jar" "$class_path" "$javac_major" <<'PY'
import sys
import zipfile

source, target, javac_major = sys.argv[1:]
version = (int(javac_major) + 44).to_bytes(2, "big")
with zipfile.ZipFile(source) as source_jar, zipfile.ZipFile(target, "w") as output:
    for name in source_jar.namelist():
        if name.endswith(".class") and not name.startswith("META-INF/"):
            data = source_jar.read(name)
            output.writestr(name, data[:6] + min(data[6:8], version) + data[8:])
PY
fi
mapfile -d '' sources < <(find "$root/src/main/java" -name '*.java' -print0 | sort -z)
"$javac_command" --release 17 -cp "$class_path:$agent_jar" -d "$work/classes" "${sources[@]}"
jar --create --file "$root/42.22/media/java/cjsWildSurvivors.jar" --date=2000-01-01T00:00:00Z -C "$work/classes" .
