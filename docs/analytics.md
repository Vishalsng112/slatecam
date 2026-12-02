# Website and download analytics

SlateCam the app has **no** analytics, no tracking SDK and no telemetry. This
document describes the separate, aggregate counting used by the project website
and how to read the download numbers.

## What is measured

| Signal | Where | How |
|---|---|---|
| Website visits | `vishalsng112.github.io/slatecam/` | One count per browser per day |
| Download clicks | SlateCam website | Counted when a link marked `data-track="download"` is clicked |
| GitHub APK downloads | GitHub release assets | Exact, counted by GitHub |
| F-Droid installs | Not published | F-Droid does not expose per-app download counts |

Downloads from the GitHub release are the authoritative number for that
channel. The click counter also includes people who open the release page and
do not finish a download, and clients that block the request.

## The website counter

`slatecam/analytics.js` is loaded only by the SlateCam page.

- A visit is counted at most once per browser per day. The date is kept in
  `localStorage`, not a cookie.
- If storage is blocked, the visit is not counted, so private/incognito sessions
  do not inflate the number.
- Download links carry `data-track="download"` and send one event per click.
- `Do Not Track` and `Global Privacy Control` disable both counters.
- No fingerprint, cookie, user ID, referrer, screen size or personal data is
  sent. The counters are two plain integers:
  - `slatecam.vishalsng112.github.io/visits`
  - `slatecam.vishalsng112.github.io/download-clicks`

The counters are hosted by [Abacus](https://abacus.jasoncameron.dev/), a free
integer-as-a-service API. Requests necessarily reach that service (and the
visitor's IP is handled by it like any HTTP request), but the counter itself
stores no per-visitor data. If a stricter first-party setup is wanted later,
replace `analytics.js` with a GoatCounter or self-hosted Umami snippet; the
query script only needs the new endpoint.

## Scheduled collection

`.github/workflows/analytics.yml` runs `scripts/analytics.sh` every Monday at
06:00 UTC and on manual dispatch. The workflow uses the repository token with
`contents: read` and writes the output to the Actions step summary; it does not
commit results back to the repository.

## Reading the numbers

```sh
scripts/analytics.sh
```

It prints the site visits, download clicks and the GitHub release asset counts.
The GitHub counts need `gh` (or fall back to the public API with `curl`).

Public badges:

- Total downloads:
  `https://img.shields.io/github/downloads/Vishalsng112/slatecam/total`
- Latest release:
  `https://img.shields.io/github/v/release/Vishalsng112/slatecam`

## Admin keys and resetting

The Abacus namespace and counter names are public; the admin keys are not.
They live in `~/.slatecam-analytics.env` (mode `600`) and are never committed.
`.gitignore` also blocks common copies of that file.

Example reset (keys are read from the environment file):

```sh
. ~/.slatecam-analytics.env
curl -X POST -H "Authorization: Bearer $ABACUS_ADMIN_VISITS" \
  "https://abacus.jasoncameron.dev/reset/$ABACUS_NAMESPACE/visits"
curl -X POST -H "Authorization: Bearer $ABACUS_ADMIN_DOWNLOAD_CLICKS" \
  "https://abacus.jasoncameron.dev/reset/$ABACUS_NAMESPACE/download-clicks"
```

Deleting a counter uses `/delete/:namespace/:key` with the same header. Do not
reset counters casually: the number is cumulative.

## Caveats

- A client-side counter can be inflated by repeated requests. Treat it as a
  trend, not a billing-grade measurement. GitHub asset counts are exact for
  GitHub downloads.
- F-Droid builds its own APKs, so all F-Droid installs are invisible to the
  GitHub counter.
- The app store listing should never add a tracking SDK: F-Droid treats
  `Tracking` as an anti-feature, and the privacy promise in `PRIVACY.md` would
  be broken.
