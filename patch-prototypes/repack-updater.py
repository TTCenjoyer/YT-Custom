from pathlib import Path
from zipfile import ZipFile

BASE = Path(__file__).parent
PRIVATE = BASE.parent

JOBS = (
    (
        PRIVATE / 'video-settings-button-build/MyTube-21.47.483-settings-button-test.apk',
        BASE / 'video-rebuilt.apk',
        {'classes15.dex': BASE / 'video-classes15-update.dex'},
        BASE / 'MyTube-Video-updater-unsigned.apk',
    ),
    (
        PRIVATE / 'music-song-first-build/MyTube-Music-9.47.52-song-first-test.apk',
        BASE / 'music-rebuilt.apk',
        {'classes9.dex': BASE / 'music-classes9-update.dex'},
        BASE / 'MyTube-Music-updater-unsigned.apk',
    ),
)

for original, rebuilt, replacements, target in JOBS:
    with ZipFile(rebuilt) as build:
        manifest = build.read('AndroidManifest.xml')
    with ZipFile(original) as source, ZipFile(target, 'w') as output:
        names = set()
        for item in source.infolist():
            name = item.filename
            names.add(name)
            if name == 'AndroidManifest.xml':
                data = manifest
            elif name in replacements:
                data = replacements[name].read_bytes()
            elif name.startswith('META-INF/') and name.endswith(('.RSA', '.SF', '.DSA', '.EC')):
                continue
            else:
                data = source.read(name)
            output.writestr(item, data)
        assert 'AndroidManifest.xml' in names
        assert all(name in names for name in replacements)
    print(target.name, target.stat().st_size)
