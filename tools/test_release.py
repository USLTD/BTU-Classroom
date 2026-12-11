import unittest

from release import changelog_entry, conventional_title, parse_tag, preview_version, release_notes, push_baseline
from unittest.mock import patch


class ReleaseTest(unittest.TestCase):
    def test_stable_and_prerelease_tags(self):
        self.assertEqual(parse_tag("v0.1.0"), ("0.1.0", False))
        self.assertEqual(parse_tag("v0.1.0-rc.1"), ("0.1.0-rc.1", True))
        for tag in ("main", "v0.01.0", "v0.1.0-rc.01", "v0.1.0+build", "v0.1.0-"):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                parse_tag(tag)

    def test_matches_only_exact_changelog_heading(self):
        changelog = """# Changelog

## [Unreleased]

- Pending

## [0.1.0] - 2026-12-03

- Stable

### Limitations

- Read-only

## [0.1.0-rc.1]

- Candidate
"""
        self.assertEqual(
            changelog_entry(changelog, "0.1.0"), "- Stable\n\n### Limitations\n\n- Read-only\n"
        )
        self.assertEqual(changelog_entry(changelog, "0.1.0-rc.1"), "- Candidate\n")
        with self.assertRaises(ValueError):
            changelog_entry(changelog, "0.1.1")

    def test_requires_a_conventional_title(self):
        self.assertTrue(conventional_title("feat(android): add a smaller APK"))
        self.assertTrue(conventional_title("fix!: drop an obsolete route"))
        for title in ("Changes #1", "feat:", "feat: ", "feat: first\nsecond"):
            self.assertFalse(conventional_title(title))

    def test_preview_identifiers_are_unique_and_not_version_tags(self):
        self.assertEqual(preview_version("16", "0.1.0-rc.1"), ("0.1.0-dev.16", "ci-16"))
        self.assertEqual(preview_version("17", "0.1.0"), ("0.1.0-dev.17", "ci-17"))
        for run in ("0", "01", "main", "1\nrelease_tag=v9.9.9"):
            with self.assertRaises(ValueError):
                preview_version(run, "0.1.0")

    def test_preview_changelog_includes_current_push_and_unreleased_highlights(self):
        changelog = "# Changelog\n\n## [Unreleased]\n\n- Pending fix\n"
        notes = release_notes(changelog, "0.1.0-dev.16", "- `abc1234` fix: improve CI", preview=True)
        self.assertIn("Unreleased highlights", notes)
        self.assertIn("Pending fix", notes)
        self.assertIn("Changes in this push", notes)
        self.assertIn("fix: improve CI", notes)

    def test_tag_changelog_prefers_matching_section_and_falls_back_to_unreleased(self):
        changelog = "# Changelog\n\n## [Unreleased]\n\n- Pending\n\n## [0.1.0]\n\n- Stable\n"
        notes = release_notes(changelog, "0.1.0", "- Commit")
        self.assertIn("- Stable", notes)
        self.assertNotIn("- Pending", notes)
        self.assertIn("- Pending", release_notes(changelog, "0.1.1", "- Commit"))
        self.assertIn("- Commit", release_notes("# Changelog", "0.1.2", "- Commit"))

    def test_push_boundary_is_validated(self):
        with patch("release.git", return_value="a" * 40):
            self.assertEqual(push_baseline("a" * 40, "v0.1.0"), "a" * 40)
        self.assertEqual(push_baseline("0" * 40, "v0.1.0"), "v0.1.0")
        self.assertEqual(push_baseline("--all", "v0.1.0"), "v0.1.0")


if __name__ == "__main__":
    unittest.main()
