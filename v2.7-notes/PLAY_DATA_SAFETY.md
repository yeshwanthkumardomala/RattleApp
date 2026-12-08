# Google Play: Data safety answers (Play build of Rattle v2.7)

Use these when filling in Play Console → App content → Data safety. They describe the **Play flavor** (no SMS, no self-updater). Privacy policy URL, once GitHub Pages is on: `https://yeshwanthkumardomala.github.io/RattleApp/privacy.html`

## Overview questions

| Question | Answer | Why |
|---|---|---|
| Does your app collect or share any required user data types? | **No** | Nothing is sent to the developer. Data sent to the user's own Drive/Sheet happens only at the user's request, and Play counts user-initiated transfers to the user's own accounts as not "collected" by the developer. Double-check against Play's current definitions on the day of upload. |
| Is all user data encrypted in transit? | **Yes** | All network calls are HTTPS (cleartext blocked by network security config). |
| Do you provide a way for users to request deletion? | **Yes** | Delete any entry in-app; uninstall removes everything; sync can be turned off. |

If you prefer to declare the optional sync conservatively, declare **Financial info → Purchase history / Other financial info**, purpose **App functionality**, **optional**, **not shared**, **encrypted in transit**.

## Permissions to justify (Play build)

| Permission | Used for |
|---|---|
| `INTERNET` | Optional Google Drive sync and Google Sheets sync |
| Notification listener (`BIND_NOTIFICATION_LISTENER_SERVICE`) | Detect payments from payment/bank app notifications only (allowlist). Requires the in-app disclosure screen before the system settings page. |
| `CAMERA` | Receipt scanning |
| `RECORD_AUDIO` | Voice expense entry |
| `FOREGROUND_SERVICE` + special use / microphone types | Shake-to-add and voice listening while the user has them on |
| `USE_BIOMETRIC` | Optional fingerprint lock |
| `POST_NOTIFICATIONS` | Reminders, reply-to-log notification |
| `VIBRATE` | Gesture feedback |
| `RECEIVE_BOOT_COMPLETED` (if present) | Restore reminders after restart |

Not in the Play build: `READ_SMS`, `RECEIVE_SMS`, `REQUEST_INSTALL_PACKAGES` (removed by `integrate.py` for the Play flavor).

## Things to confirm before upload

1. Confirm the original v2.6.0 app (the part not rebuilt) has no analytics/crash SDKs. The audit found none, but re-check the final AAB with `aapt dump permissions` and a quick `jadx` search for `firebase`, `crashlytics`, `analytics`.
2. Foreground service "special use" needs a written justification in Play Console (shake-to-add gesture detection).
3. Notification listener apps get extra review: keep the disclosure screen as the first step.
4. Target audience: 18+ (finance app).
