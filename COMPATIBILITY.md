# Compatibility and test guide

## Build baseline

- Android `minSdk`: 24.
- Build and target SDK: 35.
- LSPosed: Xposed API level 93 or newer, as declared in the manifest.
- The module only hooks packages selected in LSPosed scope. A target app must be force-stopped and restarted after changing scope.

## Android matrix

| Android version | API | Status | Notes |
| --- | ---: | --- | --- |
| Android 7–9 | 24–28 | Not smoke-tested | Clipboard flag uses the compatibility extra key on these versions. |
| Android 10–12L | 29–32 | Not smoke-tested | Background clipboard behavior can vary by ROM; Accessibility is an optional fallback. |
| Android 13 | 33 | Device smoke-tested | Updated install and parser/clipboard self-test passed. LSPosed notification hooks and real source-app notifications were not exercised. |
| Android 14+ | 34+ | Not smoke-tested | Provider relay validates the Binder caller UID against the claimed source package. |

## App-specific checks

The package list is in `app/src/main/res/values/strings.xml` under `xposed_scope`.

1. Install the APK and enable the module in LSPosed.
2. Select only the target apps you want to use, then force-stop and reopen each one.
3. Run **Test parser + copy clipboard** in the module app. This checks parser examples with source-specific thresholds and copies only a synthetic test value.
4. Send a new test notification through each selected app. Do not use a real account code as a test fixture.
5. Check the clipboard and LSPosed logs. Logs include status and source package only; redact any unrelated notification text before sharing a report.

Notification preview settings affect what the hook can see. If an app hides notification content, the module cannot extract its code from that notification. Gmail may render snippets through `RemoteViews`, so test with preview text enabled.

## Unit tests

Run the parser suite from the project root:

```bash
./gradlew testDebugUnitTest
```

The suite covers ordinary chat/order messages, adjacent-line context, grouped codes, Unicode digits, and ambiguous candidates. Unit tests do not validate LSPosed hooks or OEM clipboard behavior; those need a device smoke test.

## Issue report template

- Android version and API level:
- Device model (optional):
- LSPosed version:
- Source app and version:
- Expected result:
- Actual result:
- Was notification preview enabled?
- Redacted `OtpBridge` status lines:

Do not include OTP values, full notification text, phone numbers, email addresses, or account identifiers.
