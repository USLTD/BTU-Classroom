import argparse
import re
import subprocess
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


def git(*args):
    return subprocess.check_output(["git", *args], text=True, encoding="utf-8").strip()


def nearest_version_tag(exclude=None):
    """Ignore synthetic ci-* tags; use only reachable, valid version tags."""
    args = ["describe", "--tags", "--abbrev=0", "--match", "v[0-9]*"]
    if exclude:
        args += ["--exclude", exclude]
    try:
        tag = git(*args, "HEAD")
        parse_tag(tag)
        return tag
    except (subprocess.CalledProcessError, ValueError):
        return None


def preview_version(run_number, base_version):
    if not re.fullmatch(r"[1-9][0-9]*", run_number):
        raise ValueError("Invalid CI run number")
    base, _ = parse_tag("v" + base_version)
    return f"{base.split('-', 1)[0]}-dev.{run_number}", f"ci-{run_number}"


def commit_changes(baseline):
    """Use the push boundary, or the previous version tag for tagged releases."""
    revision = f"{baseline}..HEAD" if baseline else "HEAD"
    output = git("log", "--max-count=101", "--format=%h%x09%s", revision)
    rows = output.splitlines() if output else []
    lines = []
    for row in rows[:100]:
        sha, subject = row.split("\t", 1)
        lines.append(f"- `{sha}` {subject}")
    if len(rows) > 100:
        lines.append("- Additional commits omitted; see the repository history.")
    return "\n".join(lines) or "- No new commits since the selected baseline."


def release_notes(changelog, version, changes, *, preview=False):
    """Curated release notes when present, plus an automatically generated commit log."""
    section = "Unreleased" if preview else version
    try:
        curated = changelog_entry(changelog, section)
    except ValueError:
        # A tag can still be published without a manually prepared section.
        curated = ""
    if not preview and not curated:
        try:
            curated = changelog_entry(changelog, "Unreleased")
        except ValueError:
            pass
    heading = "Unreleased highlights" if preview else "Release highlights"
    parts = [f"# Changelog — {version}"]
    if curated:
        parts.append(f"## {heading}\n\n{curated.strip()}")
    parts.append(f"## {'Changes in this push' if preview else 'Changes since previous version'}\n\n{changes}")
    return "\n\n".join(parts) + "\n"


def push_baseline(before, fallback):
    if re.fullmatch(r"[0-9a-f]{40,64}", before) and any(c != "0" for c in before):
        try:
            git("rev-parse", "--verify", before + "^{commit}")
            return before
        except subprocess.CalledProcessError:
            pass
    return fallback


def main():
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    title = commands.add_parser("check-title")
    title.add_argument("title")
    release = commands.add_parser("notes")
    release.add_argument("tag")
    release.add_argument("output", type=Path)
    preview = commands.add_parser("preview")
    preview.add_argument("run_number")
    preview.add_argument("before")
    preview.add_argument("output", type=Path)
    args = parser.parse_args()
    try:
        if args.command == "check-title":
            if not conventional_title(args.title):
                raise ValueError("Use a Conventional Commit title, e.g. feat(android): add release builds")
            return
        changelog = Path("CHANGELOG.md").read_text(encoding="utf-8")
        is_preview = args.command == "preview"
        if is_preview:
            baseline = nearest_version_tag()
            if baseline:
                base_version, _ = parse_tag(baseline)
            else:
                build = Path("app/build.gradle.kts").read_text(encoding="utf-8")
                match = re.search(r'versionName"\)\.orElse\("([^"]+)"\)', build)
                if not match:
                    raise ValueError("Cannot determine the default application version")
                base_version = match.group(1)
            version, tag = preview_version(args.run_number, base_version)
            prerelease = True
            baseline = push_baseline(args.before, baseline)
        else:
            version, prerelease = parse_tag(args.tag)
            tag = args.tag
            baseline = nearest_version_tag(exclude=tag)
        args.output.write_text(release_notes(changelog, version, commit_changes(baseline), preview=is_preview), encoding="utf-8")
        print(f"version={version}")
        print(f"prerelease={str(prerelease).lower()}")
        print(f"release_tag={tag}")
    except (ValueError, OSError, subprocess.CalledProcessError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
