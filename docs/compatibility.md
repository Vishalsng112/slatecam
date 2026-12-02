# Device compatibility

SlateCam gates features on verified hardware capability, never on brand, model,
or SoC name. This document defines the tiers and how a device moves between
them. It is the contract that the prober (Phase 1) and the device database
(Phase 7) both implement.

## Tiers

| Tier | Requirements | What the user gets |
|---|---|---|
| **Cinema** | Hardware level `FULL` or `LEVEL_3`; `MANUAL_SENSOR`; `MANUAL_POST_PROCESSING`; `DYNAMIC_RANGE_TEN_BIT`; HEVC Main10 (advertised, or proven by a passing encode); **and** passing `hevc_main10_encode` and `camera_hlg10_session` verdicts | 10-bit HLG recording, full manual control, GPU profiles and monitoring tools |
| **Cinema claimed** | Every cinema requirement present, but one or both verdicts are `not_run` or `fail` | 8-bit until the device report proves the 10-bit path |
| **Standard** | Hardware level `LIMITED` or better; `MANUAL_SENSOR`; hardware HEVC (8-bit) | 8-bit manual recording, profiles and monitoring in 8-bit |
| **Basic** | Camera2 API works, auto or limited manual control | 8-bit recording, auto exposure, no cinema features |
| **Unsupported** | No usable Camera2 surface path | Not shipped a feature set |

A device reaches **Cinema** only through verification. Claimed capability gets
it to **Cinema claimed**; the report's encode and session verdicts move it up or
keep it in 8-bit. A device may encode Main10 without advertising it (MediaTek
HALs commonly do), so a passing encode counts in place of the advertised
profile. `TierEvaluator` in `:core:probe` is the implementation; the table above
and that function must agree.

## Claimed vs verified

- **Claimed** — what `CameraCharacteristics` and `MediaCodecList` report. Cheap,
  and often wrong or optimistic on vendor builds.
- **Verified** — what the prober and a short test recording actually produce:
  the codec produced output at the expected profile, the clip carries the
  expected color metadata, and the decoder reads it back.

The capture UI offers only what the gates allow. Every refusal carries a
plain-language reason in state (`FeatureGate.reason`, surfaced as `hlgReason`
and `recordingError`), and the capture chrome shows that reason beside each
disabled control. The probe's recommended ten-bit profile is reported separately
from the verdict: the app offers HLG10 only after the encode and session checks
pass, and never forces HDR10 behind the verdict.

The device report screen runs the scan. Its verdicts are what the gates read;
claimed capability alone enables nothing.

## How a device becomes supported

1. The prober runs and produces a JSON report — see
   [probe-schema.md](probe-schema.md) for the contract.
2. A maintainer or the device owner records a short verification clip.
3. If the device needs a workaround, a quirk entry is added.
4. The entry ships in the next device table update.

The implemented database format, matching rules, calibration workflow and
opt-in report paths are documented in
[device-database.md](device-database.md).

## Quirk entries

Quirks are narrow, evidence-backed overrides. Each entry records:

- Stable device key (manufacturer + model + build fingerprint prefix)
- Affected Android version range
- The failing request or capability
- The workaround
- A link to the report that demonstrated the bug

Example entry (the full schema and matching rules are in
[device-database.md](device-database.md)):

```json
{
  "id": "poco-duchamp-force-8bit",
  "match": {
    "device_key": "xiaomi/duchamp",
    "camera_id": null,
    "fingerprint_prefix": "POCO/duchamp_in/duchamp:",
    "min_sdk": 33,
    "max_sdk": null
  },
  "issue": "ten_bit_encode_claim_unverified",
  "action": "force_8bit",
  "value": null,
  "reason": "Encoder reports Main10 but writes an 8-bit Main stream.",
  "report": "docs/evidence/test-devices.md#10-bit-hlg-attempt--rejected-by-evidence-2026-11-23"
}
```

The action must be one of the known actions in
[device-database.md](device-database.md#known-quirk-actions); unknown actions are
kept as data and ignored, so a newer database cannot crash an older app.

Rules for accepting a quirk:

- Specific to a device or device family, not a whole brand.
- Justified by a reproducible report.
- Re-evaluated when a new Android version ships for the device.

## What we promise

- No device is advertised as cinema-capable without a verified clip.
- A feature is offered only when a gate allows it, and the refusal reason is
  carried in state (see the note above on surfacing it in the UI).
- A user can export their full capability report at any time.
