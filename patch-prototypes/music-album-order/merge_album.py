"""Merge the album queue patch into the current Music APK without losing local features."""

from pathlib import Path
from zipfile import ZipFile
import shutil
import struct
import subprocess
import os

ROOT = Path(__file__).resolve().parent
PRIVATE = ROOT.parent
CURRENT = PRIVATE / "updater-build/MyTube-Music-updater-v2-test.apk"
PATCHED = ROOT / "music-album-patched.apk"
SMALI7 = ROOT / "new-smali7"
SMALI9 = ROOT / "old-smali9"
OLD7 = ROOT / "old-smali7"
OLD9 = ROOT / "old-smali9"


def copy_checked(source: Path, target: Path) -> None:
    if not source.is_file():
        raise FileNotFoundError(source)
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, target)


# The old APK contains our thumbnail hook; keep it in the new patcher's DEX.
copy_checked(
    OLD7 / "com/google/android/apps/youtube/music/activities/MusicActivity.smali",
    SMALI7 / "com/google/android/apps/youtube/music/activities/MusicActivity.smali",
)
for source in (OLD7 / "pl/ttc/mytube").glob("GrayThumbnails*.smali"):
    copy_checked(source, SMALI7 / "pl/ttc/mytube" / source.name)

# The new album class has patched protobuf bridge methods in classes7.dex.
# Remove its inert old copy from the current updater DEX.
old_album = SMALI9 / "app/morphe/extension/music/patches/album/PlayAlbumSongsPatch.smali"
if not old_album.exists():
    raise FileNotFoundError(old_album)
old_album.unlink()

settings = SMALI9 / "app/morphe/extension/music/settings/Settings.smali"
content = settings.read_text(encoding="utf-8")
for old, new in [
    (
        'const-string v7, "morphe_music_play_album_songs"\n\n    invoke-direct {v5, v7, v6, v10}',
        'const-string v7, "morphe_music_play_album_songs"\n\n    invoke-direct {v5, v7, v1, v10}',
    ),
    (
        'const-string v7, "morphe_music_auto_song_version"\n\n    invoke-direct {v5, v7, v1}',
        'const-string v7, "morphe_music_auto_song_version"\n\n    invoke-direct {v5, v7, v6}',
    ),
]:
    if content.count(old) != 1:
        raise RuntimeError(f"Expected exactly one setting occurrence: {old[:80]}")
    content = content.replace(old, new)
settings.write_text(content, encoding="utf-8")

bridge = SMALI9 / "pl/ttc/mytube/UpdateBridge.smali"
content = bridge.read_text(encoding="utf-8")
old = '.method private static currentBuild(Ljava/lang/String;)I\n    .registers 2\n\n    .line 281\n    const-string v0, "video"\n\n    invoke-virtual {v0, p0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z\n\n    const/4 p0, 0x2'
if content.count(old) != 1:
    raise RuntimeError("Updater build 2 marker missing")
bridge.write_text(content.replace(old, old[:-1] + "3", 1), encoding="utf-8")

java = str(Path(os.environ["JAVA_HOME"]) / "bin/java.exe")
smali = str(PRIVATE / "tools/smali.jar")
for name, source in (("classes7.dex", SMALI7), ("classes9.dex", SMALI9)):
    subprocess.run([java, "-jar", smali, "a", str(source), "-o", str(ROOT / name)], check=True)

version_old = struct.pack("<I", 94752241)
version_new = struct.pack("<I", 94752242)
with ZipFile(CURRENT) as current, ZipFile(PATCHED) as patched:
    manifest = current.read("AndroidManifest.xml")
    if manifest.count(version_old) != 1:
        raise RuntimeError("Current manifest versionCode is ambiguous")
    manifest = manifest.replace(version_old, version_new, 1)
    replacements = {
        "AndroidManifest.xml": manifest,
        "classes.dex": patched.read("classes.dex"),
        "classes2.dex": patched.read("classes2.dex"),
        "classes7.dex": (ROOT / "classes7.dex").read_bytes(),
        "classes9.dex": (ROOT / "classes9.dex").read_bytes(),
    }
    for name in (
        "res/xml/morphe_prefs.xml",
        "res/xml/morphe_prefs_icons.xml",
        "res/xml/morphe_prefs_icons_bold.xml",
    ):
        replacements[name] = patched.read(name)
    with ZipFile(ROOT / "music-album-unsigned.apk", "w") as output:
        for item in current.infolist():
            name = item.filename
            if name.startswith("META-INF/") and name.endswith((".RSA", ".SF", ".DSA", ".EC")):
                continue
            output.writestr(item, replacements.get(name, current.read(name)))
    if not set(replacements) <= set(current.namelist()):
        raise RuntimeError("One or more replacement entries missing")
print("Merged album patch into Music build 3")
