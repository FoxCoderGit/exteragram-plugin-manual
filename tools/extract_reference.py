"""Extract only known reference assets from a hash-verified local APK."""
import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
from zipfile import ZipFile

EXPECTED_SHA256 = 'e43283c158520f2831c4bff237113cfc5fd41f370a47feca66f3ff79f6a651c4'
REPO = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apk', type=Path, required=True)
    parser.add_argument('--with-native', action='store_true')
    args = parser.parse_args()
    digest = hashlib.sha256()
    with args.apk.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(chunk)
    if digest.hexdigest() != EXPECTED_SHA256:
        parser.error('APK SHA-256 differs from the documented reference; no assets extracted.')

    root = REPO / '.local/reference'
    outputs = {}

    def save(relative, data):
        target = root / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        outputs[relative] = hashlib.sha256(data).hexdigest()

    with ZipFile(args.apk) as apk:
        app = apk.read('assets/chaquopy/app.imy')
        with ZipFile(io.BytesIO(app)) as runtime:
            for name in runtime.namelist():
                if not name.endswith('.pyc'):
                    continue
                path = PurePosixPath(name)
                if path.is_absolute() or '..' in path.parts or '\\' in name or ':' in name:
                    raise ValueError('Unexpected archive path: ' + name)
                save('python/' + name, runtime.read(name))
        save('assets/chaquopy/requirements-common.imy', apk.read('assets/chaquopy/requirements-common.imy'))
        save('assets/chaquopy/app.imy', app)
        save('build.json', apk.read('assets/chaquopy/build.json'))
        if args.with_native:
            for abi in ['arm64-v8a', 'armeabi-v7a']:
                for lib in ['libaliuhook.so', 'liblsplant.so', 'libc++_shared.so']:
                    name = 'lib/' + abi + '/' + lib
                    save(name, apk.read(name))
    root.mkdir(parents=True, exist_ok=True)
    (root / 'extraction.json').write_text(json.dumps({
        'apk_sha256': EXPECTED_SHA256, 'files': outputs}, indent=2), encoding='utf-8')
    print('Extracted {} assets into .local/reference'.format(len(outputs)))


if __name__ == '__main__':
    main()
