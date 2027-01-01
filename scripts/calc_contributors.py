#!/usr/bin/env python3
"""Works out how a donation is split between the human contributors of NEXUS.

    points(commit) = 1 + min(lines added + lines removed, 1000) / 100
    share(person)  = points of their commits / points of all counted commits * 100

- Merges, generated files and copied files (see NOT_WRITTEN) do not count.
- A commit by an AI or bot, or with one in a Co-authored-by line, counts for nobody, also not for its human author.
- Human co-authors split the points of a commit equally.
- Shares are rounded to 0.1 so that they add up to exactly 100.0 (largest remainder).
- Only people in contributors.json with "isHumanVerified": true get a share. The maintainer sets that.

Run it from a full clone, after merging: python scripts/calc_contributors.py
It updates docs/contributors/contributors.json, and the digest that the app checks. Commit both together.
"""
import hashlib
import json
import re
import subprocess
import sys
from collections import defaultdict
from fractions import Fraction
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
FOLDER = ROOT / "docs/contributors"
INTEGRITY = ROOT / "android/app/src/main/kotlin/org/nexus/app/donate/DonationIntegrity.kt"

# Whole words, so that a "Raider" is not taken for "aider". Somebody really named Claude needs another name in git.
AI = re.compile(
    r"\[bot\]|(?<![a-z])(dependabot|renovate|github[- ]actions|claude|anthropic|copilot|openai|chatgpt|gemini|codex|cursor|aider)(ai|bot|code)?(?![a-z])",
    re.IGNORECASE,
)
CO_AUTHOR = re.compile(r"^\s*co-authored-by:\s*(.*?)\s*(?:<([^>]*)>)?\s*$", re.IGNORECASE | re.MULTILINE)
NOT_WRITTEN = re.compile(r"^(graphify-out|licenses|docs/contributors)/|/assets/(stickers|licenses)/|(^|/)(LICENSE|Cargo\.lock|gradlew(\.bat)?)$")
NOREPLY = re.compile(r"(?:\d+\+)?([a-z0-9-]+)@users\.noreply\.github\.com", re.IGNORECASE)
HANDLE = re.compile(r"[A-Za-z0-9](-?[A-Za-z0-9]){0,38}")
MAX_QR_BYTES = 300_000


def is_ai(*identity):
    return any(AI.search(text or "") for text in identity)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def read_commits(repo):
    """(people as [(name, email)], lines) per commit, the author first."""
    # NUL is the one character that a message cannot contain, so nobody can fake another commit.
    command = ["git", "-C", str(repo), "log", "--no-merges", "--numstat", "--format=%x00%an%x00%ae%x00%B%x00"]
    parts = subprocess.run(command, check=True, capture_output=True).stdout.decode("utf-8", "replace").split("\0")[1:]
    commits = []
    for name, email, message, changes in zip(*[iter(parts)] * 4):
        lines = 0
        for change in changes.strip().splitlines():
            added, removed, path = change.split("\t", 2)
            if added != "-" and not NOT_WRITTEN.search(path):
                lines += int(added) + int(removed)
        commits.append(([(name, email), *CO_AUTHOR.findall(message)], lines))
    return commits


def percentages(points):
    """Shares in percent with one decimal that add up to exactly 100."""
    total = sum(points.values())
    exact = {who: Fraction(p) * 1000 / total for who, p in points.items()}
    tenths = {who: int(share) for who, share in exact.items()}
    by_remainder = sorted(exact, key=lambda who: (tenths[who] - exact[who], who))
    for who in by_remainder[: 1000 - sum(tenths.values())]:
        tenths[who] += 1
    return {who: t / 10 for who, t in tenths.items()}


def split(commits, entries):
    """Percent per handle, how many AI commits were left out, and who has no verified entry."""
    handles = {e["github"].lower(): e["github"] for e in entries if e.get("isHumanVerified") is True}
    emails = {h.lower(): e["github"] for e in entries if e.get("isHumanVerified") is True for h in e.get("gitEmailSha256", [])}

    def handle(email):
        known = emails.get(digest(email.strip().lower().encode()))
        noreply = NOREPLY.fullmatch(email.strip())
        return known or (handles.get(noreply[1].lower()) if noreply else None)

    points, excluded, unknown = defaultdict(Fraction), 0, set()
    for people, lines in commits:
        if any(is_ai(*person) for person in people):
            excluded += 1
            continue
        known = {handle(email) for _, email in people} - {None}
        unknown |= {name for name, email in people if not handle(email)}
        for who in known:
            points[who] += (1 + Fraction(min(lines, 1000), 100)) / len(known)
    return (percentages(points) if points else {}), excluded, unknown


def check(entries, folder):
    """Stops at anything that should not reach the app."""
    seen = set()
    for e in entries:
        who, name = e["github"], e["displayName"]
        if not HANDLE.fullmatch(who):
            sys.exit(f"{who!r} is not a GitHub handle")
        if not name.strip() or len(name) > 40 or not name.isprintable():
            sys.exit(f"{who}: displayName needs 1 to 40 visible characters")
        if is_ai(who, name):
            sys.exit(f"{who}: AI and bot accounts cannot be paid")
        for identity in [who.lower(), *(h.lower() for h in e.get("gitEmailSha256", []))]:
            if identity in seen:
                sys.exit(f"{who}: {identity} is listed twice")
            seen.add(identity)
        e.pop("qrSha256", None)
        if e.get("qrFile"):
            if e["qrFile"] not in (f"qr/{who}.png", f"qr/{who}.webp"):
                sys.exit(f"{who}: qrFile must be qr/{who}.png or qr/{who}.webp")
            try:
                image = (folder / e["qrFile"]).read_bytes()
            except OSError:
                sys.exit(f"{who}: {e['qrFile']} is missing")
            is_image = image.startswith(b"\x89PNG\r\n\x1a\n") if e["qrFile"].endswith(".png") else image[:4] == b"RIFF" and image[8:12] == b"WEBP"
            if not is_image or len(image) > MAX_QR_BYTES:
                sys.exit(f"{who}: the QR code must be a real PNG or WebP up to {MAX_QR_BYTES} bytes")
            e["qrSha256"] = digest(image)


def main():
    file = FOLDER / "contributors.json"
    entries = json.loads(file.read_text("utf-8"))["contributors"]
    check(entries, FOLDER)
    shares, excluded, unknown = split(read_commits(ROOT), entries)
    if not shares:
        sys.exit("No commit counts for a verified human, so there is nothing to split.")
    for e in entries:
        e["isHumanVerified"] = e.get("isHumanVerified") is True
        e["sharePercent"] = shares.get(e["github"], 0.0)
    entries.sort(key=lambda e: (-e["sharePercent"], e["github"].lower()))
    data = (json.dumps({"aiExcludedCount": excluded, "contributors": entries}, indent=2, ensure_ascii=False) + "\n").encode()
    source, found = re.subn(r'(CONTRIBUTORS = ")[0-9a-f]{64}"', rf'\g<1>{digest(data)}"', INTEGRITY.read_text("utf-8"))
    if found != 1:
        sys.exit(f"No digest to update in {INTEGRITY}")
    file.write_bytes(data)
    INTEGRITY.write_text(source, "utf-8", newline="\n")
    for e in entries:
        print(f"{e['sharePercent']:5.1f}%  {e['github']}{'' if e['isHumanVerified'] else '  (not verified)'}")
    print(f"{excluded} AI or bot commits left out")
    if unknown:
        print("WARNING: these people have commits but no verified entry, so others get their share:", ", ".join(sorted(unknown)), file=sys.stderr)


if __name__ == "__main__":
    main()
