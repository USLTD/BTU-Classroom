import unittest

from release import changelog_entry, conventional_title, parse_tag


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


if __name__ == "__main__":
    unittest.main()
