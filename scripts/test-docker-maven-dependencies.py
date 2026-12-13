#!/usr/bin/env python3
"""Exercise the Docker dependency step without contacting Maven Central."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("docker-maven-dependencies.sh").resolve()


class DependencyRetryTest(unittest.TestCase):
    def run_step(self, errors, expected, delays):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp)
            (path / "mvn").write_text("""#!/bin/sh
set -eu
test "$*" = "-B -ntp -q -DskipTests dependency:go-offline" || exit 17
error=$(head -n 1 errors)
sed -i '1d' errors
[ -n "$error" ] || exit 0
echo "[ERROR] $error" >&2
exit 9
""")
            (path / "sleep").write_text('#!/bin/sh\necho "$1" >> delays\n')
            for name in ("mvn", "sleep"):
                (path / name).chmod(0o700)
            (path / "errors").write_text("\n".join(errors) + "\n")
            (path / "delays").touch()
            env = dict(os.environ, PATH=temp + os.pathsep + os.environ["PATH"])
            result = subprocess.run(["sh", SCRIPT], cwd=path, env=env, timeout=5,
                                    capture_output=True, text=True)
            self.assertEqual(result.returncode, expected, result.stderr)
            self.assertEqual((path / "delays").read_text().splitlines(), delays)

    def test_temporary_server_failures(self):
        self.run_step(["Could not transfer artifact from central: status code: 429, reason phrase: Too Many Requests",
                       "Could not transfer metadata from central: HTTP Status: 503"], 0, ["30", "60"])

    def test_persistent_rate_limit_fails(self):
        self.run_step(["Could not transfer artifact from central: status code: 429"] * 4, 9, ["30", "60", "120"])

    def test_other_errors_are_not_retried(self):
        for error in ("Invalid POM", "Could not transfer artifact: status code: 403", "Unexpected 503"):
            with self.subTest(error=error):
                self.run_step([error], 9, [])

    def test_initial_success(self):
        self.run_step([], 0, [])


if __name__ == "__main__":
    unittest.main()
