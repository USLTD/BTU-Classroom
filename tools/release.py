import argparse
import re
from pathlib import Path

TAG = re.compile(r"v((?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*))"
                 r"(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?")
TITLE = re.compile(r"(?:build|chore|ci|docs|feat|fix|perf|refactor|revert|style|test)"
                   r"(?:\([a-z0-9][a-z0-9./_-]*\))?!?: \S[^\r\n]*")


def parse_tag(tag):
    match = TAG.fullmatch(tag)
    if not match:
        raise ValueError("Expected a version tag such as v0.1.0 or v0.1.0-rc.1")
    version, suffix = match.groups()
    if not suffix:
        return version, False
    if any(part.isdigit() and len(part) > 1 and part.startswith("0") for part in suffix.split(".")):
        raise ValueError("Numeric prerelease identifiers cannot start with zero")
    return f"{version}-{suffix}", True


def conventional_title(title):
    return TITLE.fullmatch(title) is not None


def changelog_entry(changelog, version):
    section = re.compile(r"^## \[" + re.escape(version) + r"\](?: - \d{4}-\d{2}-\d{2})?[ \t]*\n"
                         r"(.*?)(?=^## |\Z)", re.MULTILINE | re.DOTALL)
    matches = section.findall(changelog)
    if len(matches) != 1 or not matches[0].strip():
        raise ValueError(f"Add a nonempty ## [{version}] entry to CHANGELOG.md before tagging")
    return matches[0].strip() + "\n"


def main():
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    title = commands.add_parser("check-title")
    title.add_argument("title")
    release = commands.add_parser("notes")
    release.add_argument("tag")
    release.add_argument("output", type=Path)
    args = parser.parse_args()
    try:
        if args.command == "check-title":
            if not conventional_title(args.title):
                raise ValueError("Use a Conventional Commit title, e.g. feat(android): add release builds")
            return
        version, prerelease = parse_tag(args.tag)
        changelog = Path("CHANGELOG.md").read_text(encoding="utf-8")
        args.output.write_text(changelog_entry(changelog, version), encoding="utf-8")
        print(f"version={version}")
        print(f"prerelease={str(prerelease).lower()}")
    except (ValueError, OSError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
