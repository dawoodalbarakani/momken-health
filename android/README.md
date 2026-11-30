# Momken Health Android

Android personal health application, built with Kotlin, Jetpack Compose and Material 3.

## Development

The debug build defaults to the Android emulator host bridge:

```bash
./gradlew testDebugUnitTest
```

The app calls the Go API at `http://10.0.2.2:18083/` by default. The API is bound to the server loopback interface only.

For a physical Android device connected through an SSH local forward, forward the device's local port `18083` to the server's `127.0.0.1:18083`, then set the debug API base URL to:

```bash
./gradlew testDebugUnitTest -PapiBaseUrl=http://127.0.0.1:18083/
```

The debug OTP hint can be overridden with `-PdevOtpHint=123456`. The current local backend uses the fixed development-only code **246810**. It is never included in the release BuildConfig.

## Authentication flow

1. Enter a Yemen mobile number (national format or E.164).
2. Request the six-digit OTP.
3. Verify the OTP against `POST /v1/auth/otp/verify`.
4. The session is encrypted with AES-GCM using an Android Keystore key.
5. On sign-out, the app revokes the backend session and clears the local encrypted session.

The backend accepts the fixed development code only when `APP_ENV=development`. Do not configure `DEV_OTP_CODE` in staging or production. Production SMS delivery remains a separate provider integration.

## Current scope

The Android app currently implements phone OTP authentication and the session-bound personal health profile flow. Development APKs are built explicitly for testing; production releases require a configured production API endpoint and signing key.

### Patient profile

After OTP sign-in (and whenever an encrypted session is restored), the app loads `GET /v1/patient/profile` using the current bearer token. The patient can edit and save their personal health profile with `PUT /v1/patient/profile`; the backend binds ownership to the authenticated session. Session tokens remain encrypted with Android Keystore.

The app's native build is restricted to `arm64-v8a` through the Gradle ABI filter.

## Health home and medical records

The signed-in patient home loads a session-bound health dashboard (`GET /v1/patient/dashboard`) and medical records (`GET /v1/patient/records`). The dashboard derives BMI from the saved height and weight and shows blood type, allergies, conditions and the medical-record count. Medical records are read-only in this patient app and are populated by authorized clinical workflows; an empty state is shown when no records exist. The interface supports Arabic RTL and English LTR with an in-app language switch.
