"""Exercise the release gate and draft publication without GitHub API calls."""
import hashlib
import json
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

from apk_metadata import TARGETS

TOOLS = Path(__file__).resolve().parent
VERSION = "0.1.0-dev.18"
TARGET = "a" * 40

FAKE_GH = r'''#!/usr/bin/env python3
import hashlib
import json
import os
import sys
from pathlib import Path

args = sys.argv[1:]
state_path = Path("remote.json")
state = json.loads(state_path.read_text()) if state_path.exists() else None
assets_dir = Path("remote-assets")
assets_dir.mkdir(exist_ok=True)
target = os.environ["TARGET"]
tag = os.environ["RELEASE_TAG"]

def save():
    state_path.write_text(json.dumps(state))

def upload(paths):
    for path in paths:
        file = Path(path)
        if file.name == "latest.json" and os.getenv("FAIL_MANIFEST"):
            sys.exit(1)
        data = file.read_bytes()
        (assets_dir / file.name).write_bytes(data)
        state["assets"] = [a for a in state["assets"] if a["name"] != file.name]
        state["next_id"] += 1
        state["assets"].append({
            "id": state["next_id"], "name": file.name, "size": len(data),
            "state": "uploaded", "digest": "sha256:" + hashlib.sha256(data).hexdigest(),
        })
        save()

if args[0] == "api":
    path = args[1]
    if "/commits/" in path:
        if state and not state["draft"]:
            print(target)
        else:
            sys.exit(1)
    elif "/releases/assets/" in path:
        asset = next(a for a in state["assets"] if a["id"] == int(path.rsplit("/", 1)[1]))
        sys.stdout.buffer.write((assets_dir / asset["name"]).read_bytes())
    else:
        print(json.dumps({"tag_name": tag, "prerelease": state["prerelease"], "assets": state["assets"]}))
elif args[:2] == ["release", "view"]:
    if state is None:
        sys.exit(1)
    print(json.dumps({"databaseId": 1, "isDraft": state["draft"],
                      "isPrerelease": state["prerelease"], "targetCommitish": target}))
elif args[:2] == ["release", "create"]:
    if state is not None or "--draft" not in args:
        sys.exit(1)
    state = {"draft": True, "prerelease": "--prerelease" in args, "assets": [], "next_id": 0,
             "title": args[args.index("--title") + 1]}
    save()
    upload(args[3:args.index("--repo")])
elif args[:2] == ["release", "upload"]:
    upload(args[3:args.index("--repo")])
elif args[:2] == ["release", "edit"]:
    assert "--draft=false" in args
    state["draft"] = False
    save()
else:
    raise RuntimeError(args)
'''


@unittest.skipUnless(all(shutil.which(x) for x in ("bash", "jq", "sha256sum")), "release shell tools unavailable")
class PublicationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        (self.root / "tools").mkdir()
        (self.root / "dist").mkdir()
        (self.root / "bin").mkdir()
        for name in ("publish-apks.sh", "apk_metadata.py"):
            shutil.copyfile(TOOLS / name, self.root / "tools" / name)
        gh = self.root / "bin" / "gh"
        gh.write_text(FAKE_GH)
        gh.chmod(0o755)
        (self.root / "release-notes.md").write_text("# Test changelog\n")
        self.env = dict(os.environ, PATH=str(self.root / "bin") + os.pathsep + os.environ["PATH"],
                        VERSION=VERSION, TARGET=TARGET, RELEASE_TAG="ci-18",
                        GITHUB_RUN_NUMBER="18", GITHUB_REPOSITORY="owner/repo", PRERELEASE="true")

    def assets(self, variant):
        for abi in TARGETS:
            name = f"btu-classroom-{VERSION}-{variant}-{abi}.apk"
            data = name.encode()
            (self.root / "dist" / name).write_bytes(data)
            (self.root / "dist" / (name + ".sha256")).write_text(
                f"{hashlib.sha256(data).hexdigest()}  {name}\n")

    def publish(self, variant, **env):
        return subprocess.run(
            ["bash", "tools/publish-apks.sh"], cwd=self.root,
            env=dict(self.env, VARIANT=variant, **env),
            capture_output=True, text=True,
        )

    def assert_success(self, process):
        self.assertEqual(process.returncode, 0, process.stdout + process.stderr)

    def state(self):
        return json.loads((self.root / "remote.json").read_text())

    def manifest(self):
        return json.loads((self.root / "remote-assets" / "latest.json").read_text())

    def test_missing_or_corrupt_assets_do_not_create_release(self):
        self.assertNotEqual(self.publish("release").returncode, 0)
        self.assertFalse((self.root / "remote.json").exists())
        self.assets("release")
        next((self.root / "dist").glob("*.apk")).write_bytes(b"corrupt")
        self.assertNotEqual(self.publish("release").returncode, 0)
        self.assertFalse((self.root / "remote.json").exists())

    def test_first_variant_publishes_and_second_extends_manifest(self):
        self.assets("release")
        self.assert_success(self.publish("release"))
        self.assertFalse(self.state()["draft"])
        self.assertEqual(self.state()["title"], "v" + VERSION)
        self.assertEqual(len(self.manifest()["files"]), 5)
        self.assertFalse(self.manifest()["complete"])
        self.assets("debug")
        self.assert_success(self.publish("debug"))
        self.assertFalse(self.state()["draft"])
        self.assertEqual(len(self.manifest()["files"]), 10)
        self.assertTrue(self.manifest()["complete"])

    def test_failed_initial_manifest_upload_leaves_draft_only(self):
        self.assets("debug")
        self.assertNotEqual(self.publish("debug", FAIL_MANIFEST="1").returncode, 0)
        self.assertTrue(self.state()["draft"])
        self.assert_success(self.publish("debug"))
        self.assertFalse(self.state()["draft"])
        self.assertEqual(len(self.manifest()["files"]), 5)

    def test_refuse_to_replace_different_published_apk(self):
        self.assets("release")
        self.assert_success(self.publish("release"))
        apk = next((self.root / "dist").glob("*.apk"))
        apk.write_bytes(b"new")
        (apk.parent / (apk.name + ".sha256")).write_text(
            f"{hashlib.sha256(b'new').hexdigest()}  {apk.name}\n")
        self.assertNotEqual(self.publish("release").returncode, 0)
        self.assertFalse(self.state()["draft"])
        self.assertEqual(len(self.manifest()["files"]), 5)


if __name__ == "__main__":
    unittest.main()
