"""Exercise the installer without root, network access, or Synology hardware.

Run with: INSTALL_TEST_SHELL=dash python3 -m unittest discover -s tests -v
Only filesystem paths are redirected in a temporary copy of the installer.
"""

import hashlib
import os
from pathlib import Path
import shlex
import shutil
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]


class InstallerTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.bin = self.root / "bin"
        self.bin.mkdir()
        self.target = self.root / "agent.kexe"
        self.conf = self.root / "ddns_provider.conf"
        self.original_conf = "[OtherProvider]\n  queryurl=https://example.com/\n"
        self.conf.write_text(self.original_conf)
        self.shell = shlex.split(os.environ.get("INSTALL_TEST_SHELL", "sh"))
        self.shell[0] = shutil.which(self.shell[0]) or self.shell[0]
        # No bash, real sudo, or real curl is reachable through PATH.
        for command in ("grep", "mv", "chmod", "tee", "sed", "mktemp", "rm", "tail", "wc", "awk"):
            resolved = shutil.which(command)
            if resolved:
                (self.bin / command).symlink_to(resolved)
        self.stub("id", 'printf "%s\\n" "${TEST_UID:-1000}"')
        self.stub("uname", 'printf "%s\\n" "$TEST_ARCH"')
        self.stub("sudo", 'exec "$@"')
        self.stub("sha256sum", '''
python3 -c 'import hashlib, sys; p = sys.argv[1]; print(hashlib.sha256(open(p, "rb").read()).hexdigest(), p)' "$1"
''' if False else '''
if [ -n "$TEST_ACTUAL_HASH" ]; then
    printf '%s  %s\\n' "$TEST_ACTUAL_HASH" "$1"
else
    printf '0000000000000000000000000000000000000000000000000000000000000000  %s\\n' "$1"
fi
''')
        self.stub("curl", '''
if [ "$1" = "-fsSL" ] && [ "$2" = "-o" ] && [ "$#" = 4 ]; then
    OUT="$3"
    URL="$4"
    case "$URL" in
        *.sha256)
            if [ -n "$TEST_EXPECTED_HASH" ]; then
                printf '%s  asset.kexe\\n' "$TEST_EXPECTED_HASH" > "$OUT"
                exit 0
            fi
            exit 22
            ;;
        *)
            if [ "$TEST_DOWNLOAD_FAIL" = 1 ]; then exit 7; fi
            printf '%s\\n' "$URL" > "$OUT"
            exit 0
            ;;
    esac
fi
exit 2
''')
        source = (ROOT / "install.sh").read_text()
        source = source.replace(
            "/usr/syno/bin/ddns/KTSynologyDDNSCloudflareMultidomain.kexe",
            str(self.target),
        ).replace("/etc.defaults/ddns_provider.conf", str(self.conf))
        source = source.replace("/tmp/KTSynologyDDNS", str(self.root / "KTSynologyDDNS"))
        self.script = self.root / "install.sh"
        self.script.write_text(source)

    def stub(self, name, body):
        path = self.bin / name
        path.write_text("#!/bin/sh\n" + body + "\n")
        path.chmod(0o755)

    def run_installer(
        self,
        arch,
        extra_args=None,
        download_fail=False,
        expected_hash="",
        actual_hash="",
        uid="1000",
    ):
        args = self.shell + [str(self.script)] + (extra_args or [])
        return subprocess.run(
            args,
            env={
                **os.environ,
                "PATH": str(self.bin),
                "TEST_ARCH": arch,
                "TEST_DOWNLOAD_FAIL": "1" if download_fail else "0",
                "TEST_EXPECTED_HASH": expected_hash,
                "TEST_ACTUAL_HASH": actual_hash,
                "TEST_UID": uid,
            },
            capture_output=True,
            text=True,
            timeout=10,
        )

    def assert_installed(self, arch, asset, version="latest", extra_args=None):
        result = self.run_installer(arch, extra_args=extra_args)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(result.stderr, "")
        if version == "latest":
            expected_url = (
                "https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/"
                "releases/latest/download/" + asset + "\n"
            )
        else:
            expected_url = (
                "https://github.com/mrikirill/KTSynologyDDNSCloudflareMultidomain/"
                "releases/download/" + version + "/" + asset + "\n"
            )
        self.assertEqual(self.target.read_text(), expected_url)
        self.assertEqual(self.target.stat().st_mode & 0o777, 0o755)
        self.assertEqual(
            self.conf.read_text(),
            self.original_conf
            + "[Cloudflare]\n  modulepath="
            + str(self.target)
            + "\n  queryurl=https://www.cloudflare.com/\n",
        )

    def test_arm64_install_without_bash(self):
        self.assert_installed("aarch64", "KTSynologyDDNSCloudflareMultidomainLinuxArm64.kexe")

    def test_x64_install_without_bash(self):
        self.assert_installed("x86_64", "KTSynologyDDNSCloudflareMultidomainLinuxX64.kexe")

    def test_pinned_version_install(self):
        self.assert_installed(
            "x86_64",
            "KTSynologyDDNSCloudflareMultidomainLinuxX64.kexe",
            version="v1.5.0",
            extra_args=["--version", "v1.5.0"],
        )

    def test_root_user_skips_sudo(self):
        (self.bin / "sudo").unlink()
        result = self.run_installer("x86_64", uid="0")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertTrue(self.target.exists())

    def test_checksum_verification_succeeds_when_matching(self):
        digest = hashlib.sha256(b"dummy").hexdigest()
        result = self.run_installer("x86_64", expected_hash=digest, actual_hash=digest)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("SHA-256 checksum verified.", result.stdout)

    def test_checksum_mismatch_aborts_without_modifying_target(self):
        self.target.write_text("existing agent")
        result = self.run_installer(
            "x86_64",
            expected_hash="aaaa" * 16,
            actual_hash="bbbb" * 16,
        )
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Checksum verification failed", result.stderr)
        self.assertEqual(self.target.read_text(), "existing agent")
        self.assertEqual(self.conf.read_text(), self.original_conf)

    def test_replaces_existing_cloudflare_section(self):
        self.conf.write_text(
            "[Cloudflare]\n  modulepath=/old/path\n  queryurl=https://old/\n"
            + self.original_conf
        )
        result = self.run_installer("x86_64")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        conf_text = self.conf.read_text()
        self.assertEqual(conf_text.count("[Cloudflare]"), 1)
        self.assertIn("[OtherProvider]", conf_text)
        self.assertIn(f"modulepath={self.target}", conf_text)

    def test_unsupported_architecture_leaves_system_unchanged(self):
        result = self.run_installer("armv7l")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Unsupported architecture", result.stdout)
        self.assertFalse(self.target.exists())
        self.assertEqual(self.conf.read_text(), self.original_conf)

    def test_download_failure_preserves_existing_installation(self):
        self.target.write_text("existing agent")
        result = self.run_installer("aarch64", download_fail=True)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Failed to download", result.stdout)
        self.assertEqual(self.target.read_text(), "existing agent")
        self.assertEqual(self.conf.read_text(), self.original_conf)
