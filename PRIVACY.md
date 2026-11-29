# Privacy

SlateCam is a camera app. It records what you point it at and saves the result
to your device.

- **No account.** There is nothing to sign up for.
- **No analytics, ads or tracking SDKs.** The app contains no telemetry client.
- **No cloud.** Camera frames, recordings and settings stay on the device. The
  app works fully offline.
- **Clips** are written through Android MediaStore to `Movies/SlateCam`, where
  any gallery app can see them. Deleting a clip in SlateCam deletes it from the
  device.
- **Device reports are opt-in.** The Device report screen runs a local probe,
  shows you the JSON it produced, and shares nothing unless you export or send
  it yourself. A report contains device, camera and encoder capabilities — not
  photos, clips, location or contacts.
- **Permissions** are requested only when needed: camera and microphone for
  capture, notifications for the recording foreground service. You can revoke
  them in Android settings at any time; the app then explains what is disabled.

## Website

The SlateCam project website (`vishalsng112.github.io/slatecam`) is separate
from the app and uses a cookieless aggregate counter:

- One visit per browser per day, stored in `localStorage`, not a cookie.
- Download clicks on the website are counted.
- Do Not Track and Global Privacy Control are honoured.
- No fingerprint, user ID, referrer or personal data is collected.
- The counters are two plain integers hosted by Abacus. GitHub provides the
  exact APK download counts for the GitHub releases.

The app itself sends nothing. See [`docs/analytics.md`](docs/analytics.md) for
the full description.

Questions about privacy can be raised in the
[issue tracker](https://github.com/Vishalsng112/slatecam/issues).
