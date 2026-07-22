# Design: `libDriveBackupKtx` — coroutine-native Drive backup

**Date:** 2026-07-22
**Status:** Approved
**Author:** nayeem.zxc@gmail.com (with Claude)

## Summary

The existing `:libDriveBackup` library is built on a single-thread `ExecutorService`
and callbacks, with an Activity-lifecycle-bound sign-in flow (`registerForActivityResult`
registered before `onCreate`). This project adds a new, standalone, **coroutine-native**
library `:libDriveBackupKtx` that reimplements the same capabilities as a **pure data
layer** usable from any UI framework (Views, Compose, plain services).

It also covers:
- A static **showcase website** hosted on GitHub Pages.
- **JitPack** configuration so that *both* the old and the new modules publish as
  separate artifacts.

## Decisions (from brainstorming)

- **Build strategy:** Full reimplementation in the new module. It does **not** depend on
  `:libDriveBackup` and does not reuse its internal use-case objects.
- **Auth stack:** Modern — `androidx.credentials.CredentialManager` for sign-in and Google
  Identity Services `AuthorizationClient` for the Drive `appdata` scope. No pre-`onCreate`
  registration.
- **Error model:** Idiomatic coroutines — functions return their value and **throw** typed
  exceptions on failure.
- **Compose module:** Dropped. The KTX core is a UI-agnostic data layer; Compose apps call
  the suspend functions from `rememberCoroutineScope` / a `ViewModel` like any other suspend
  API. No separate Compose artifact.
- **Coexistence:** New module added; existing `:libDriveBackup` left completely untouched.
- **Naming/domain:** New module namespace/package `dev.yellowbytes.libDriveBackupKtx`
  (domain yellowbytes.dev). Publishing group `dev.yellowbytes` for local Maven; JitPack
  uses `com.github.fcat97` coordinates (see Publishing).
- **Entry-point class name:** `DriveBackup`.
- **Toolchain:** The modern auth stack requires `compileSdk 34`, which forces a repo-wide
  build upgrade. Decision: upgrade the whole project — AGP `8.1.x`, Gradle `8.x`, Kotlin
  `1.9.x`, `compileSdk 34`, JDK 17. Both modules build on the new toolchain; the existing
  `:libDriveBackup` keeps its public API but now builds under AGP 8 / JDK 17 (verify its
  build + publish still succeed).

## Non-goals

- No changes to the public API or behavior of the existing `:libDriveBackup`.
- No Compose-specific artifact.
- No download/upload progress streaming (YAGNI for v1).
- No automated integration tests against live Google APIs.

## Architecture

### Module & packaging

- New Gradle module `:libDriveBackupKtx`, Android library plugin.
- Namespace/package: `dev.yellowbytes.libDriveBackupKtx`.
- Standalone: models, exceptions, and Drive logic reimplemented in the new package.
- `minSdk` = **23** (Credential Manager requirement). `compileSdk`/`targetSdk` = 34.
- Kotlin, `kotlinx-coroutines-android`.
- Version `0.1.0`.

### Pure data layer

- No executor, no callbacks, no lifecycle observers.
- Every network operation is a `suspend fun` running on `Dispatchers.IO`.
- Single public entry point: **`DriveBackup`**, constructed with `appId` + `webClientId`
  and an application `Context`.

### Auth (modern stack)

- **Sign-in:** `CredentialManager` + Google ID option (`com.google.android.libraries.identity.googleid`).
  A suspend call that shows its own UI given an `Activity`. Returns account info → `UserInfo`.
- **Drive scope authorization:** `AuthorizationClient.authorize(...)` requesting
  `DriveScopes.DRIVE_APPDATA`.
  - If the result requires consent, it returns a `PendingIntent`. The library launches it
    via a small **internal headless `Activity`** and bridges the result back through
    `suspendCancellableCoroutine`. No launcher wiring leaks to the caller.
  - The resulting OAuth access token is cached and used to build the Drive REST service.
- **Interactive vs. data split:**
  - *Interactive* calls take an `Activity` and may show UI: `signIn(activity)`.
  - *Data* calls take no `Activity`. They attempt a **silent** token refresh (needs only
    `Context`, no UI); if fresh consent is required, they throw `NotAuthorizedException`
    instructing the caller to call `signIn(activity)` again.

### Public API

```kotlin
class DriveBackup(appId: String, webClientId: String, context: Context) {
    suspend fun signIn(activity: Activity): UserInfo
    fun getCurrentUser(): UserInfo?                 // cached, non-suspend
    suspend fun signOut()
    suspend fun getFiles(): List<FileInfo>
    suspend fun getFile(fileId: String): FileInfo
    suspend fun uploadFile(file: File, mimeType: String): String   // returns fileId
    suspend fun downloadFile(fileId: String, outputFile: File): File
    suspend fun deleteFile(fileId: String)
    suspend fun createRootFolder(): String
}
```

### Models & exceptions (reimplemented in new package)

- `FileInfo(fileID, name, extension, mimeType, lastModified, size, webLink)`
- `UserInfo(...)` — same shape as the original.
- Exceptions: `InitializationException`, `NotAuthorizedException`,
  `UserPermissionDeniedException`, `NoUserFoundException`.

### Internal structure

- `DriveBackup` — public facade; owns token cache + credential state.
- `auth/` — `CredentialManager` sign-in, `AuthorizationClient` scope authorization, headless
  resolution `Activity`.
- `drive/` — Drive REST service builder + operation helpers (list, get, upload, download,
  delete, create folder).
- `model/` — data classes + exceptions + response→`FileInfo` mappers.

## Dependencies (new module)

- `org.jetbrains.kotlinx:kotlinx-coroutines-android`
- `androidx.credentials:credentials`
- `androidx.credentials:credentials-play-services-auth`
- `com.google.android.libraries.identity.googleid:googleid`
- `com.google.android.gms:play-services-auth` (AuthorizationClient)
- `com.google.api-client:google-api-client-android`
- `com.google.apis:google-api-services-drive`
- `com.google.auth:google-auth-library-oauth2-http`
- Guava `strictly 31.1-android` (same META-INF exclusions as the old lib documented for consumers).

## Showcase website (GitHub Pages)

- Static, self-contained single-page site served from the repo's **`/docs`** directory
  (GitHub Pages → "Deploy from branch" → `master` `/docs`).
- Content: hero/tagline, feature highlights, install snippet (JitPack) for **both** the
  callback API and the new KTX API, side-by-side code samples showing the coroutine API,
  and setup steps (link back to README's Google Cloud setup).
- Self-contained: inline CSS, no external CDN/JS dependencies, responsive, light/dark aware.
- Lives at `/docs/index.html` (plus assets in `/docs/`). Since the design spec also lives
  under `docs/superpowers/`, GitHub Pages will still serve `index.html` from `/docs` root;
  the `superpowers/` subfolder is harmless (not linked).

## Publishing (JitPack — both modules)

- JitPack builds the repo at a git tag and publishes each subproject that applies
  `maven-publish` as a separate artifact:
  - `com.github.fcat97.driveBackupApi:libDriveBackup:<tag>` (existing)
  - `com.github.fcat97.driveBackupApi:libDriveBackupKtx:<tag>` (new)
- Add `maven-publish` to `:libDriveBackupKtx` mirroring the existing module's publication
  block (component `release`, POM developer info).
- Add a root **`jitpack.yml`** pinning the JDK (JDK 17) so the Android Gradle Plugin builds
  on JitPack's runners.
- Keep the `:app` sample module out of JitPack artifacts (it does not apply `maven-publish`).
- Document the new install coordinates in README + website.

## Testing

Live Google API integration tests are impractical in CI. Plan:
- Unit-test the pure pieces: Drive-response → `FileInfo` mapping, error classification.
- Document a manual/instrumented smoke path in the sample app.

## Risks / open questions

- `AuthorizationClient` access tokens are short-lived (~1h); silent refresh path must be
  verified on-device.
- JitPack multi-module builds can be finicky with AGP versions; the `jitpack.yml` JDK pin
  and a clean tag build are the mitigation. Verify with a test tag/branch build.
