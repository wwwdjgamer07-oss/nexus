# How donations are split

In the app, **Settings → About → Support NEXUS → Contributors** shows each human contributor's share, and how to pay them directly.
There is no server and no common pot: a sponsor pays each person separately, and nobody is obliged to pay everybody.

## How shares are calculated

`scripts/calc_contributors.py` reads `git log --no-merges`:

    points(commit) = 1 + min(lines added + lines removed, 1000) / 100
    share(person)  = points of their commits / points of all counted commits * 100

Generated and copied files (lock files, stickers, licenses, the code graph) do not count. Human co-authors split the points of a commit
equally. Shares are rounded to 0.1% and always add up to 100%.

Only commits on `main` count, and contributions get there only through pull requests that the maintainer approved and merged.

## AI and bots are never paid

AI and bot accounts are strictly ineligible. A commit by one, **or with one in a `Co-authored-by:` line**, counts for nobody, also not for its human author.
`aiExcludedCount` in `contributors.json` says how many were left out. This relies on what the commits say: undisclosed AI use cannot be detected.

People may use AI tools to assist their work. Only the person can be paid, never the tool or its account, and commits that name an AI or bot as
author or co-author still count for nobody. Please do not hide such a co-author to get a share.

## How to get your share

1. Get at least one commit merged, made with your GitHub `noreply` address or an address you can name in step 2.
2. Open a pull request that adds
   - your payment QR code as `docs/contributors/qr/<github_handle>.png` or `.webp` (up to 300 kB, optional), and
   - an entry in `docs/contributors/contributors.json`:

         { "github": "<github_handle>", "displayName": "Your name", "role": "Contributor", "qrFile": "qr/<github_handle>.png" }

     If you do not use the `noreply` address, add `"gitEmailSha256": ["<SHA-256 of your lowercase git address>"]`.

The `protect-payment` check fails on these pull requests until the maintainer adds the `author-approved` label.

The QR code and what it contains, such as your UPI ID, become public and stay in the git history.

## For the maintainer

`@wwwdjgamer07-oss` has the final say over every payout entry and over `contributors.json`.

1. Check that the pull request comes from that GitHub account, and that it changes only that person's entry and picture.
2. Scan the QR code, and have the person confirm the account it shows.
3. After merging, set `"isHumanVerified": true` and run `python scripts/calc_contributors.py` in a full clone. It also updates the digest that
   the app checks, so changed lists or pictures are refused. Commit everything together. The app shows it from the next release on.

Never take a payment target from a link, a message or anything else outside a reviewed pull request.
