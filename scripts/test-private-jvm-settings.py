#!/usr/bin/env python3
"""Exercise the actual container entrypoint without logging test credential values."""
import os
from pathlib import Path
import secrets
import subprocess
import tempfile
import unittest

ENTRY = Path(__file__).resolve().parents[1] / 'docker-entrypoint.sh'
OPTIONS = ('JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS')


class PrivateSettings(unittest.TestCase):
    def run_entry(self, supplied, expected, ok=True):
        with tempfile.TemporaryDirectory() as directory:
            fake = Path(directory) / 'java'
            fake.write_text("""#!/bin/sh
set -eu
[ "$CLAMAV_TRUSTSTORE_PASSWORD" = "$EXPECTED" ] || exit 21
case "${JAVA_TOOL_OPTIONS:-}${JDK_JAVA_OPTIONS:-}${_JAVA_OPTIONS:-} $*" in
    *trustStorePassword*|*"$EXPECTED"*) exit 22 ;;
esac
[ "${JAVA_TOOL_OPTIONS:-}" = "$EXPECTED_FLAGS" ] || exit 23
[ "$4" = "/app/clamav-web-client.jar" ] && [ "$5" = "--check" ] || exit 24
""")
            fake.chmod(0o700)
            env = dict(PATH=directory + os.pathsep + os.environ['PATH'],
                       EXPECTED=expected, EXPECTED_FLAGS='')
            env.update(supplied)
            result = subprocess.run(['sh', ENTRY, '--check'], env=env, capture_output=True, timeout=5)
            self.assertNotIn(expected.encode(), result.stdout + result.stderr)
            self.assertEqual(result.returncode, 0 if ok else 1)

    def test_existing_flags_and_quoted_password(self):
        for name in OPTIONS:
            with self.subTest(name=name):
                secret = secrets.token_hex(16) + ' a $pecial=part'
                flags = '-Djavax.net.ssl.trustStore=/app/conf/test -Dfile.encoding=UTF-8'
                opt = '-Djavax.net.ssl.trustStorePassword="' + secret + '"'
                self.run_entry({name: opt}, secret)
                self.run_entry({'JAVA_TOOL_OPTIONS': flags.replace(' ', ' ' + opt + ' '),
                                'EXPECTED_FLAGS': flags}, secret)

    def test_unquoted_and_dedicated_password(self):
        secret = secrets.token_hex(18)
        self.run_entry({'JAVA_TOOL_OPTIONS': '-Djavax.net.ssl.trustStorePassword=' + secret}, secret)
        self.run_entry({'CLAMAV_TRUSTSTORE_PASSWORD': secret}, secret)

    def test_malformed_and_conflicting_sources_stop_before_java(self):
        secret = secrets.token_hex(16)
        opt = '-Djavax.net.ssl.trustStorePassword=' + secret
        for bad in (opt + '"', opt + ' ' + opt, opt + '\n-Xmx1g'):
            self.run_entry({'JAVA_TOOL_OPTIONS': bad}, secret, False)
        self.run_entry({'JAVA_TOOL_OPTIONS': opt, 'CLAMAV_TRUSTSTORE_PASSWORD': secrets.token_hex(16)},
                       secret, False)


if __name__ == '__main__':
    unittest.main()
