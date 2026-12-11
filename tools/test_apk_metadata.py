import json
import tempfile
import unittest
import zipfile
from pathlib import Path

from apk_metadata import ABIS, TARGETS, collect, manifest, validate_abis


class ApkMetadataTest(unittest.TestCase):
    def make_apk(self, path, abis):
        with zipfile.ZipFile(path, "w") as archive:
            for abi in abis:
                archive.writestr(f"lib/{abi}/libsample.so", b"fixture")

    def test_collect_all_standalone_outputs(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            elements = []
            for abi in TARGETS:
                name = abi + ".apk"
                self.make_apk(root / name, ABIS if abi == "universal" else [abi])
                elements.append({"outputFile": name, "filters": [] if abi == "universal" else
                                 [{"filterType": "ABI", "value": abi}]})
            (root / "output-metadata.json").write_text(json.dumps({"elements": elements}))
            collect("release", root, root / "dist")
            self.assertEqual({f"release-{abi}.apk" for abi in TARGETS},
                             {p.name for p in (root / "dist").iterdir()})
            elements.pop()
            (root / "output-metadata.json").write_text(json.dumps({"elements": elements}))
            with self.assertRaises(ValueError):
                collect("release", root, root / "dist")

    def test_abi_mismatch_is_rejected(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "wrong.apk"
            self.make_apk(path, ["x86"])
            with self.assertRaises(ValueError):
                validate_abis(path, "arm64-v8a")
            with self.assertRaises(ValueError):
                validate_abis(path, "universal")

    def test_manifest_lists_only_published_matching_checksum_pairs(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            name = "btu-classroom-0.1.0-dev.17-release-arm64-v8a.apk"
            digest = "a" * 64
            (root / (name + ".sha256")).write_text(f"{digest}  {name}\n")
            release = {"tag_name": "ci-17", "prerelease": True, "assets": [
                {"name": name, "state": "uploaded", "size": 1234, "digest": "sha256:" + digest},
                {"name": name + ".sha256", "state": "uploaded"},
                {"name": name.replace("arm64-v8a", "x86"), "state": "uploaded", "size": 23},
            ]}
            result = manifest(release, "0.1.0-dev.17", 17, "abc", "owner/repo", root)
            self.assertFalse(result["complete"])
            self.assertEqual(len(result["files"]), 1)
            self.assertEqual(result["files"][0]["sha256"], digest)
            self.assertEqual(result["files"][0]["url"],
                             "https://github.com/owner/repo/releases/download/ci-17/" + name)
            release["assets"][0]["digest"] = "sha256:" + "b" * 64
            with self.assertRaises(ValueError):
                manifest(release, "0.1.0-dev.17", 17, "abc", "owner/repo", root)

    def test_manifest_rejects_empty_release(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(ValueError):
                manifest({"tag_name": "ci-17", "prerelease": True, "assets": []},
                         "0.1.0-dev.17", 17, "abc", "owner/repo", Path(tmp))


if __name__ == "__main__":
    unittest.main()
