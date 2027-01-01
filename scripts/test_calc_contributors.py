"""python scripts/test_calc_contributors.py"""
import random
import subprocess
import tempfile
import unittest
from pathlib import Path

from calc_contributors import check, digest, is_ai, percentages, read_commits, split

ANN = ("Ann", "1+ann@users.noreply.github.com")
BOB = ("Bob", "bob@example.org")
CLAUDE = ("Claude Opus 5.6", "noreply@anthropic.com")
ENTRIES = [
    {"github": "ann", "displayName": "Ann", "isHumanVerified": True},
    {"github": "bob", "displayName": "Bob", "isHumanVerified": True, "gitEmailSha256": [digest(b"bob@example.org")]},
    {"github": "eve", "displayName": "Eve", "isHumanVerified": False},
]


class Contributors(unittest.TestCase):
    def test_ai_is_recognised_and_people_are_not_taken_for_it(self):
        for name in ["dependabot[bot]", "some-app[bot]", "renovate-bot", "GitHub Actions", "github-actions", "Claude", "claude-code", "ClaudeBot",
                     "Copilot", "copilot-swe-agent", "OpenAI", "ChatGPT", "gemini-cli", "Codex", "Cursor Agent", "aider (gpt-4)"]:
            self.assertTrue(is_ai(name, "x@example.org"), name)
        self.assertTrue(is_ai("Helper", "noreply@anthropic.com"))
        for name in ["Raider", "Claudette", "Precursor", "Ann", "Abbot"]:
            self.assertFalse(is_ai(name, "x@example.org"), name)

    def test_ai_commits_count_for_nobody(self):
        commits = [([ANN], 100), ([BOB, CLAUDE], 1000), ([CLAUDE], 1000), ([("x[bot]", "x@example.org")], 5), ([ANN, ("Copilot", "c@github.com")], 9)]
        self.assertEqual(split(commits, ENTRIES), ({"ann": 100.0}, 4, set()))
        self.assertEqual(split(commits[1:], ENTRIES), ({}, 4, set()))

    def test_points_follow_the_formula(self):
        # 2 points for Ann; 11 for Bob, as lines are capped; one shared commit of 1 point.
        self.assertEqual(split([([ANN], 100), ([BOB], 90_000), ([ANN, BOB], 0)], ENTRIES)[0], {"ann": 17.9, "bob": 82.1})

    def test_only_verified_people_get_a_share(self):
        eve = ("Eve", "eve@users.noreply.github.com")
        self.assertEqual(split([([ANN], 1), ([eve], 900)], ENTRIES), ({"ann": 100.0}, 0, {"Eve"}))

    def test_shares_always_add_up_to_100(self):
        chance = random.Random(1)
        for _ in range(2_000):
            shares = percentages({str(i): chance.randint(1, 5_000) for i in range(chance.randint(1, 40))})
            self.assertEqual(sum(round(s * 10) for s in shares.values()), 1000)
        self.assertEqual(percentages({"a": 1, "b": 1, "c": 1}), {"a": 33.4, "b": 33.3, "c": 33.3})

    def test_entries_are_checked(self):
        with tempfile.TemporaryDirectory() as folder:
            (Path(folder) / "qr").mkdir()
            (Path(folder) / "qr/ann.png").write_bytes(b"\x89PNG\r\n\x1a\n...")
            (Path(folder) / "qr/bob.png").write_bytes(b"<svg>")
            good = {"github": "ann", "displayName": "Ann", "qrFile": "qr/ann.png", "qrSha256": "old"}
            check([good], Path(folder))
            self.assertEqual(good["qrSha256"], digest(b"\x89PNG\r\n\x1a\n..."))
            bob = {"github": "bob", "displayName": "Bob"}
            for bad in [[bob | {"qrFile": "qr/bob.png"}], [bob | {"qrFile": "qr/ann.png"}], [bob | {"qrFile": "https://x.org/bob.png"}], [bob | {"qrFile": "qr/bob.webp"}],
                        [bob, bob], [bob | {"github": "../bob"}], [bob | {"displayName": "B\u202eob"}], [bob | {"github": "claude"}]]:
                with self.assertRaises(SystemExit, msg=str(bad)):
                    check(bad, Path(folder))

    def test_a_real_history_is_read(self):
        with tempfile.TemporaryDirectory() as repo:
            def git(*args):
                subprocess.run(["git", "-C", repo, "-c", "user.name=Ann", "-c", "user.email=" + ANN[1], "-c", "commit.gpgsign=false", *args], check=True, capture_output=True)
            git("init")
            (Path(repo) / "a.txt").write_text("1\n2\n3\n")
            (Path(repo) / "Cargo.lock").write_text("generated\n")
            git("add", ".")
            git("commit", "-m", "one")
            git("commit", "--allow-empty", "-m", "two\n\nco-authored-by: Claude Opus <noreply@anthropic.com>\n\nMore text after it")
            commits = read_commits(repo)
        self.assertEqual(commits, [([ANN, ("Claude Opus", "noreply@anthropic.com")], 0), ([ANN], 3)])


if __name__ == "__main__":
    unittest.main()
