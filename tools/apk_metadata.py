"""Collect standalone ABI APKs and produce an update manifest from published assets."""
import argparse
import json
import re
import shutil
import zipfile
from pathlib import Path
from urllib.parse import quote

ABIS = ("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
TARGETS = (*ABIS, "universal")
VARIANTS = ("debug", "release")


def validate_abis(path, abi):
    with zipfile.ZipFile(path) as archive:
        actual = {name.split("/")[1] for name in archive.namelist()
                  if name.startswith("lib/") and name.endswith(".so") and name.count("/") >= 2}
    expected = set(ABIS) if abi == "universal" else {abi}
    if actual != expected:
        raise ValueError(f"{path.name}: expected ABIs {sorted(expected)}, found {sorted(actual)}")


def collect(variant, source, destination):
    metadata = json.loads((source / "output-metadata.json").read_text())
    outputs = {}
    for element in metadata["elements"]:
        filters = element["filters"]
        if not filters:
            abi = "universal"
        elif len(filters) == 1 and filters[0]["filterType"] == "ABI":
            abi = filters[0]["value"]
        else:
            raise ValueError("Unexpected APK output filters")
        name = element["outputFile"]
        if abi not in TARGETS or abi in outputs or Path(name).name != name or not name.endswith(".apk"):
            raise ValueError("Unexpected or duplicate APK output")
        path = source / name
        validate_abis(path, abi)
        outputs[abi] = path
    if set(outputs) != set(TARGETS):
        raise ValueError(f"Missing APK outputs: {set(TARGETS) - set(outputs)}")
    destination.mkdir(parents=True, exist_ok=True)
    for abi, path in outputs.items():
        shutil.copyfile(path, destination / f"{variant}-{abi}.apk")


def manifest(release, version, code, target, repository, checksums):
    files = []
    assets = {asset["name"]: asset for asset in release["assets"] if asset.get("state") == "uploaded"}
    tag = release["tag_name"]
    for variant in VARIANTS:
        for abi in TARGETS:
            name = f"btu-classroom-{version}-{variant}-{abi}.apk"
            asset = assets.get(name)
            checksum = assets.get(name + ".sha256")
            if not asset or not checksum:
                continue
            content = (checksums / (name + ".sha256")).read_text().strip().split()
            if len(content) != 2 or not re.fullmatch(r"[a-f0-9]{64}", content[0]) or content[1] != name:
                raise ValueError(f"Invalid checksum file for {name}")
            digest = content[0]
            if asset.get("digest") and asset["digest"] != f"sha256:{digest}":
                raise ValueError(f"GitHub asset digest mismatch for {name}")
            if asset["size"] <= 0:
                raise ValueError(f"Empty APK: {name}")
            files.append({
                "variant": variant,
                "abi": abi,
                "applicationId": "ge.usltd.btu_classroom" + (".debug" if variant == "debug" else ""),
                "name": name,
                "url": f"https://github.com/{repository}/releases/download/{quote(tag, safe='')}/{quote(name)}",
                "size": asset["size"],
                "sha256": digest,
                "minSdk": 26,
            })
    if not files:
        raise ValueError("No signed APK/checksum pairs were published")
    return {
        "schemaVersion": 1,
        "version": version,
        "versionCode": code,
        "tag": tag,
        "commit": target,
        "prerelease": release["prerelease"],
        "complete": len(files) == len(VARIANTS) * len(TARGETS),
        "files": files,
    }


def main():
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    gather = commands.add_parser("collect")
    gather.add_argument("variant", choices=VARIANTS)
    gather.add_argument("source", type=Path)
    gather.add_argument("destination", type=Path)
    generate = commands.add_parser("manifest")
    generate.add_argument("release", type=Path)
    generate.add_argument("version")
    generate.add_argument("code", type=int)
    generate.add_argument("target")
    generate.add_argument("repository")
    generate.add_argument("checksums", type=Path)
    generate.add_argument("output", type=Path)
    args = parser.parse_args()
    if args.command == "collect":
        collect(args.variant, args.source, args.destination)
    else:
        result = manifest(json.loads(args.release.read_text()), args.version, args.code,
                          args.target, args.repository, args.checksums)
        args.output.write_text(json.dumps(result, indent=2) + "\n")


if __name__ == "__main__":
    main()
