#!/usr/bin/env python3
"""Check the real libmspack recipe with offline substitutes for abuild hooks."""
from pathlib import Path
import subprocess
import tempfile
import unittest

RECIPE = Path(__file__).resolve().parents[1] / 'docker/libmspack/APKBUILD'
CDN = 'libmspack-0.12alpha.tar.gz::https://deb.debian.org/debian/pool/main/libm/libmspack/libmspack_0.12.orig.tar.gz'
MIRROR = 'https://distcache.freebsd.org/ports-distfiles'
HOOKS = """
set -eu
srcdir="$2/src"
. "$1"
SRCDEST="$2/cache"
DISTFILES_MIRROR="$3"
download_status="$4"
verify_status="$5"
uri_fetch() {
    test -d "$SRCDEST" || exit 7
    echo "$1"
    return "$download_status"
}
default_fetch() {
    echo "verify:$DISTFILES_MIRROR:$source"
    return "$verify_status"
}
fetch
"""


class FetchTest(unittest.TestCase):
    def exercise(self, mirror='', download=0, verify=0):
        with tempfile.TemporaryDirectory() as work:
            result = subprocess.run(['sh', '-c', HOOKS, 'check', RECIPE, work, mirror,
                                     str(download), str(verify)], text=True, capture_output=True)
            self.assertEqual(result.returncode, verify, result.stderr)
            chosen = mirror or (MIRROR if download else '')
            expected = [] if mirror else [CDN]
            expected.append(f'verify:{chosen}:https://www.cabextract.org.uk/libmspack/libmspack-0.12alpha.tar.gz')
            self.assertEqual(result.stdout.splitlines(), expected)

    def test_digest_required_on_every_path(self):
        for status in (0, 9):
            self.exercise(verify=status)
            self.exercise(download=1, verify=status)
            self.exercise(mirror='/custom', verify=status)
        self.assertIn('1834d1079a6e8db9546fa95d3a1fc2cf676124a8a60bbdd7f30b2db4eb4ad683  libmspack-0.12alpha.tar.gz',
                      RECIPE.read_text())


if __name__ == '__main__':
    unittest.main()
