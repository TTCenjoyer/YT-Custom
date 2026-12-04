"""Build a Music patch bundle with album tracks enabled and heuristic queue edits off by default."""

from pathlib import Path
from subprocess import run
from zipfile import ZipFile
import json
import os
import shutil

ROOT = Path(__file__).resolve().parent
PRIVATE = ROOT.parent
SOURCE = PRIVATE / "music-song-first-build"
SMALI = ROOT / "smali"
if not SMALI.exists():
    shutil.copytree(SOURCE / "smali", SMALI)

settings = SMALI / "app/morphe/extension/music/settings/Settings.smali"
content = settings.read_text(encoding="utf-8")
changes = [
    (
        'const-string v7, "morphe_music_play_album_songs"\n\n    invoke-direct {v5, v7, v6, v10}',
        'const-string v7, "morphe_music_play_album_songs"\n\n    invoke-direct {v5, v7, v1, v10}',
    ),
    (
        'const-string v7, "morphe_music_auto_song_version"\n\n    invoke-direct {v5, v7, v1}',
        'const-string v7, "morphe_music_auto_song_version"\n\n    invoke-direct {v5, v7, v6}',
    ),
]
for old, new in changes:
    if content.count(old) != 1:
        raise RuntimeError(f"Expected exactly one setting occurrence: {old[:80]}")
    content = content.replace(old, new)
settings.write_text(content, encoding="utf-8")

java = str(Path(os.environ["JAVA_HOME"]) / "bin/java.exe")
extension = ROOT / "music.mpe"
run([java, "-jar", str(PRIVATE / "tools/smali.jar"), "a", str(SMALI), "-o", str(extension)], check=True)
with ZipFile(SOURCE / "patches-song-first.mpp") as original:
    with ZipFile(ROOT / "patches-album-order.mpp", "w") as updated:
        for entry in original.infolist():
            data = extension.read_bytes() if entry.filename == "extensions/music.mpe" else original.read(entry)
            updated.writestr(entry, data)

options = json.loads((PRIVATE / "music-song-first.json").read_text(encoding="utf-8"))
options[0]["patches"]["Play album songs"]["enabled"] = True
(ROOT / "options.json").write_text(json.dumps(options, indent=2), encoding="utf-8")
print("Prepared album-order bundle and options")
