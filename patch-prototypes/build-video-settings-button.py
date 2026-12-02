"""Build local MyTube Video settings-button candidate from the signed no-M test APK.

The APK in this directory is private output. Do not copy the signing key to a repo.
Run the signing/verification step separately after this script.
"""

from hashlib import sha256
from pathlib import Path
from subprocess import run
from zipfile import ZipFile
from shutil import copy2
import os

ROOT = Path(__file__).resolve().parent
WORK = ROOT / "video-settings-button-build"
SOURCE = ROOT / "MyTube-21.47.483-no-m-splash-test.apk"
OUTPUT = WORK / "MyTube-21.47.483-settings-button-unsigned.apk"
JAVA_HOME = ROOT.parent / "android-tools/jdk/zulu21.54.201-ca-jdk21.0.13.1-win_x64/bin"
SDK = ROOT.parent / "android-tools/sdk"
ANDROID_JAR = SDK / "platforms/android-35/android.jar"
BUILD_TOOLS = SDK / "build-tools/35.0.0"

EXPECTED = {
    "classes9.dex": "567a8b6ea531a83fb7c07d4bdea7212433e0c5c1d85c1416a98dc9da6939c33d",
    "classes12.dex": "c7c7229b4ef2e492f56aae6b7c7ef1744771df508f50ba0ef9feaa6064a73486",
    "classes14.dex": "3952c609f90fcf891b242a974b88978c0f22c36a10dee64713610f16b1552bdb",
}

STUBS = {
    "app/morphe/extension/youtube/patches/utils/ProtoNode.java": """
        package app.morphe.extension.youtube.patches.utils;
        import java.util.List;
        public class ProtoNode {
            public static List<ProtoNode> parse(byte[] value) { return null; }
            public static List<ProtoNode> textNodes(List<ProtoNode> value) { return null; }
            public static byte[] write(List<ProtoNode> value) { return null; }
            public String getText() { return null; }
            public void setText(String value) { }
        }
    """,
    "app/morphe/extension/youtube/patches/components/LayoutComponentsFilter.java": """
        package app.morphe.extension.youtube.patches.components;
        public class LayoutComponentsFilter {
            public static boolean isHistoryBrowse() { return false; }
        }
    """,
    "app/morphe/extension/youtube/settings/YouTubeActivityHook.java": """
        package app.morphe.extension.youtube.settings;
        import android.content.Context;
        public class YouTubeActivityHook {
            public static void openSettings(Context context, String key) { }
        }
    """,
    "app/morphe/extension/youtube/shared/NavigationBar.java": """
        package app.morphe.extension.youtube.shared;
        public class NavigationBar {
            public enum NavigationButton {
                LIBRARY;
                public static NavigationButton getSelectedNavigationButton() { return null; }
            }
        }
    """,
}


def command(*args):
    environment = os.environ.copy()
    environment["JAVA_HOME"] = str(JAVA_HOME.parent)
    run([str(arg) for arg in args], check=True, env=environment)


def build():
    WORK.mkdir(exist_ok=True)
    stubs = WORK / "stubs"
    for name, body in STUBS.items():
        file = stubs / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(body, encoding="utf-8")

    class_dir = WORK / "classes"
    class_dir.mkdir(exist_ok=True)
    sources = [
        ROOT / "gray-src/pl/ttc/mytube/GrayThumbnails.java",
        ROOT / "morphe-patches-src/extensions/youtube/src/main/java/pl/ttc/mytube/PremiumSettingsButton.java",
        ROOT / "morphe-patches-src/extensions/youtube/src/main/java/pl/ttc/mytube/MyTubeSettings.java",
        *(stubs / name for name in STUBS),
    ]
    command(JAVA_HOME / "javac.exe", "-source", "8", "-target", "8",
            "-cp", ANDROID_JAR, "-d", class_dir, *sources)

    package_classes = class_dir / "pl/ttc/mytube"
    gray_classes = sorted(package_classes.glob("GrayThumbnails*.class"))
    helper_classes = sorted(package_classes.glob("PremiumSettingsButton*.class"))
    helper_classes += sorted(package_classes.glob("MyTubeSettings*.class"))
    assert gray_classes and len(helper_classes) >= 2
    gray_dex = WORK / "gray-dex"
    gray_dex.mkdir(exist_ok=True)
    command(BUILD_TOOLS / "d8.bat", "--min-api", "26", "--lib", ANDROID_JAR,
            "--output", gray_dex, *gray_classes)
    gray_smali = WORK / "gray-smali"
    command(JAVA_HOME / "java.exe", "-jar", ROOT / "tools/baksmali.jar", "d",
            gray_dex / "classes.dex", "-o", gray_smali)
    package_smali = ROOT / "video-activity-smali/pl/ttc/mytube"
    for old in package_smali.glob("GrayThumbnails*.smali"):
        old.unlink()
    for new in (gray_smali / "pl/ttc/mytube").glob("GrayThumbnails*.smali"):
        copy2(new, package_smali / new.name)

    dex_dir = WORK / "helper-dex"
    dex_dir.mkdir(exist_ok=True)
    command(BUILD_TOOLS / "d8.bat", "--min-api", "26", "--lib", ANDROID_JAR,
            "--output", dex_dir, *helper_classes)

    command(JAVA_HOME / "java.exe", "-jar", ROOT / "tools/smali.jar", "a",
            ROOT / "video-activity-smali", "-o", WORK / "classes9.dex")
    command(JAVA_HOME / "java.exe", "-jar", ROOT / "tools/smali.jar", "a",
            ROOT / "video-short-classes12-smali", "-o", WORK / "classes12.dex")
    command(JAVA_HOME / "java.exe", "-jar", ROOT / "tools/smali.jar", "a",
            WORK / "classes14-smali", "-o", WORK / "classes14.dex")

    with ZipFile(SOURCE) as source, ZipFile(OUTPUT, "w") as output:
        for name, digest in EXPECTED.items():
            assert sha256(source.read(name)).hexdigest() == digest, name
        for entry in source.infolist():
            name = entry.filename
            if name.startswith("META-INF/") and name.endswith((".RSA", ".SF", "MANIFEST.MF")):
                continue
            replacement = WORK / name
            output.writestr(entry, replacement.read_bytes() if name in EXPECTED else source.read(name))
        output.write(dex_dir / "classes.dex", "classes15.dex")
    print(OUTPUT)


if __name__ == "__main__":
    build()
