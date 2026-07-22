# libDriveBackupKtx Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a standalone, coroutine-native Android library `:libDriveBackupKtx` that reimplements Google Drive app-data backup as a pure data layer, publish both it and the existing `:libDriveBackup` on JitPack, and ship a GitHub Pages showcase website.

**Architecture:** New Gradle module reimplements sign-in (`androidx.credentials` CredentialManager), Drive scope authorization (`AuthorizationClient` + an internal headless resolution Activity), and Drive REST operations as `suspend` functions on `Dispatchers.IO`. Errors surface as thrown typed exceptions. The existing callback library is left untouched. The whole repo is upgraded to AGP 8 / Gradle 8 / Kotlin 1.9 / compileSdk 34 / JDK 17 to satisfy Credential Manager.

**Tech Stack:** Kotlin 1.9, Coroutines, androidx.credentials, Google Identity `AuthorizationClient`, Google Drive REST v3 (`google-api-client-android`, `google-api-services-drive`, `google-auth-library-oauth2-http`), Gradle `maven-publish`, JitPack, static HTML/CSS.

## Global Constraints

- New module namespace/package: `dev.yellowbytes.libDriveBackupKtx` (verbatim).
- New module: `minSdk 23`, `compileSdk 34`, `targetSdk 34`, version `0.1.0`.
- Repo toolchain: AGP `8.1.4`, Gradle `8.2`, Kotlin `1.9.22`, JDK 17.
- Existing `:libDriveBackup` source and public API MUST NOT change (only its shared toolchain moves).
- Error model: functions return their value and **throw** typed exceptions; no callbacks, no executor, no lifecycle observers in the new module.
- Interactive calls (`signIn`) take an `Activity`; data calls take no `Activity` and throw `NotAuthorizedException` when interactive consent is required.
- Both modules must publish on JitPack as `com.github.fcat97.driveBackupApi:libDriveBackup:<tag>` and `:libDriveBackupKtx:<tag>`.
- Website is self-contained (inline CSS, no external CDN/JS), served from `/docs`.

---

### Task 1: Upgrade repo toolchain (AGP 8 / Gradle 8 / Kotlin 1.9 / compileSdk 34)

**Files:**
- Modify: `build.gradle` (root)
- Modify: `gradle/wrapper/gradle-wrapper.properties`
- Modify: `libDriveBackup/build.gradle`
- Modify: `app/build.gradle`

**Interfaces:**
- Consumes: nothing.
- Produces: a repo that assembles under AGP 8.1.4 / Gradle 8.2 / JDK 17 with both existing modules unchanged in behavior. Later tasks assume this toolchain.

- [ ] **Step 1: Bump the Gradle wrapper**

Edit `gradle/wrapper/gradle-wrapper.properties`, change the `distributionUrl` line to:

```
distributionUrl=https\://services.gradle.org/distributions/gradle-8.2-bin.zip
```

- [ ] **Step 2: Bump plugin versions in root `build.gradle`**

Replace the whole file with:

```groovy
buildscript {
    ext {
        compose_version = '1.5.4'
    }
}

plugins {
    id 'com.android.application' version '8.1.4' apply false
    id 'com.android.library' version '8.1.4' apply false
    id 'org.jetbrains.kotlin.android' version '1.9.22' apply false
}
```

- [ ] **Step 3: Update `libDriveBackup/build.gradle` SDK + Java levels only**

In `libDriveBackup/build.gradle` change `compileSdk 33` → `compileSdk 34`, `targetSdk 33` → `targetSdk 34`, and in `compileOptions` set both to `JavaVersion.VERSION_17`, and `kotlinOptions { jvmTarget = '17' }`. Leave dependencies and the `publishing` block unchanged.

- [ ] **Step 4: Update `app/build.gradle` SDK + Java levels**

In `app/build.gradle` make the same `compileSdk`/`targetSdk` → 34 and Java 17 / `jvmTarget = '17'` changes. Do not change its dependencies.

- [ ] **Step 5: Verify the existing project still assembles**

Run: `JAVA_HOME=$(dirname $(dirname $(readlink -f $(which java)))) ./gradlew :libDriveBackup:assembleRelease --no-daemon`
(Use a JDK 17 install; if the default `java` is not 17, point `JAVA_HOME` at a JDK 17.)
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add build.gradle gradle/wrapper/gradle-wrapper.properties libDriveBackup/build.gradle app/build.gradle
git commit -m "build: upgrade to AGP 8.1.4 / Gradle 8.2 / Kotlin 1.9 / compileSdk 34 / JDK 17"
```

---

### Task 2: Scaffold the `:libDriveBackupKtx` module

**Files:**
- Modify: `settings.gradle`
- Create: `libDriveBackupKtx/build.gradle`
- Create: `libDriveBackupKtx/.gitignore`
- Create: `libDriveBackupKtx/consumer-rules.pro`
- Create: `libDriveBackupKtx/proguard-rules.pro`
- Create: `libDriveBackupKtx/src/main/AndroidManifest.xml`

**Interfaces:**
- Consumes: Task 1 toolchain.
- Produces: an empty but assemblable Android library module `:libDriveBackupKtx` with namespace `dev.yellowbytes.libDriveBackupKtx` and all runtime dependencies wired.

- [ ] **Step 1: Register the module in `settings.gradle`**

Add this line after `include ':libDriveBackup'`:

```groovy
include ':libDriveBackupKtx'
```

- [ ] **Step 2: Create `libDriveBackupKtx/.gitignore`**

```
/build
```

- [ ] **Step 3: Create empty ProGuard files**

Create `libDriveBackupKtx/consumer-rules.pro` (empty file) and `libDriveBackupKtx/proguard-rules.pro`:

```
# Add project specific ProGuard rules here.
```

- [ ] **Step 4: Create `libDriveBackupKtx/src/main/AndroidManifest.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />

</manifest>
```

- [ ] **Step 5: Create `libDriveBackupKtx/build.gradle`**

```groovy
plugins {
    id 'com.android.library'
    id 'org.jetbrains.kotlin.android'
    id 'maven-publish'
}

android {
    namespace 'dev.yellowbytes.libDriveBackupKtx'
    compileSdk 34

    defaultConfig {
        minSdk 23
        targetSdk 34

        consumerProguardFiles "consumer-rules.pro"
    }

    buildTypes {
        release {
            minifyEnabled false
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
        }
    }
    compileOptions {
        sourceCompatibility JavaVersion.VERSION_17
        targetCompatibility JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = '17'
    }
    packagingOptions {
        resources.excludes += '/META-INF/{AL2.0,LGPL2.1}'
        resources.excludes += '/META-INF/DEPENDENCIES'
    }
    publishing {
        singleVariant('release')
    }
}

dependencies {
    implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3'

    implementation 'androidx.credentials:credentials:1.2.2'
    implementation 'androidx.credentials:credentials-play-services-auth:1.2.2'
    implementation 'com.google.android.libraries.identity.googleid:googleid:1.1.0'
    implementation 'com.google.android.gms:play-services-auth:21.0.0'

    implementation 'com.google.api-client:google-api-client-android:2.2.0'
    implementation 'com.google.apis:google-api-services-drive:v3-rev20220815-2.0.0'
    implementation 'com.google.auth:google-auth-library-oauth2-http:1.16.0'

    implementation("com.google.guava:guava") {
        version { strictly '31.1-android' }
    }

    testImplementation 'junit:junit:4.13.2'
    testImplementation 'org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3'
}
```

- [ ] **Step 6: Verify the empty module assembles**

Run: `./gradlew :libDriveBackupKtx:assembleRelease --no-daemon`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 7: Commit**

```bash
git add settings.gradle libDriveBackupKtx/build.gradle libDriveBackupKtx/.gitignore libDriveBackupKtx/consumer-rules.pro libDriveBackupKtx/proguard-rules.pro libDriveBackupKtx/src/main/AndroidManifest.xml
git commit -m "feat(ktx): scaffold libDriveBackupKtx module"
```

---

### Task 3: Models, exceptions, and the Drive-file mapper (TDD)

**Files:**
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/model/FileInfo.kt`
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/model/UserInfo.kt`
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/model/Exceptions.kt`
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/model/DriveFileMapper.kt`
- Test: `libDriveBackupKtx/src/test/java/dev/yellowbytes/libDriveBackupKtx/model/DriveFileMapperTest.kt`

**Interfaces:**
- Consumes: Task 2 module.
- Produces:
  - `data class FileInfo(fileID: String, name: String, extension: String, mimeType: String, lastModified: java.util.Date?, size: Long, webLink: String?)`
  - `data class UserInfo(email: String?, name: String?)`
  - Exceptions: `InitializationException(msg)`, `NotAuthorizedException(msg)`, `UserPermissionDeniedException(msg)`, `NoUserFoundException(msg)` — all extend `Exception`.
  - `fun com.google.api.services.drive.model.File.toFileInfo(): FileInfo`

- [ ] **Step 1: Write the failing test**

`libDriveBackupKtx/src/test/java/dev/yellowbytes/libDriveBackupKtx/model/DriveFileMapperTest.kt`:

```kotlin
package dev.yellowbytes.libDriveBackupKtx.model

import com.google.api.client.util.DateTime
import com.google.api.services.drive.model.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriveFileMapperTest {

    @Test
    fun `maps a fully-populated drive file`() {
        val drive = File().apply {
            id = "abc123"
            name = "backup.json"
            fileExtension = "json"
            mimeType = "application/json"
            modifiedTime = DateTime(1_000L)
            setSize(2048L)
            webContentLink = "https://example.com/dl"
        }

        val info = drive.toFileInfo()

        assertEquals("abc123", info.fileID)
        assertEquals("backup.json", info.name)
        assertEquals("json", info.extension)
        assertEquals("application/json", info.mimeType)
        assertEquals(1_000L, info.lastModified!!.time)
        assertEquals(2048L, info.size)
        assertEquals("https://example.com/dl", info.webLink)
    }

    @Test
    fun `maps a sparse drive file with null optional fields`() {
        val drive = File().apply {
            id = "id0"
            name = "n"
        }

        val info = drive.toFileInfo()

        assertEquals("", info.extension)
        assertEquals("", info.mimeType)
        assertNull(info.lastModified)
        assertEquals(0L, info.size)
        assertNull(info.webLink)
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :libDriveBackupKtx:testReleaseUnitTest --no-daemon`
Expected: FAIL — `FileInfo` / `toFileInfo` unresolved.

- [ ] **Step 3: Create the model + exception + mapper files**

`model/FileInfo.kt`:

```kotlin
package dev.yellowbytes.libDriveBackupKtx.model

import java.util.Date

/** Drive file metadata returned by the library. */
data class FileInfo(
    val fileID: String,
    val name: String,
    val extension: String,
    val mimeType: String,
    val lastModified: Date?,
    val size: Long,
    val webLink: String?,
)
```

`model/UserInfo.kt`:

```kotlin
package dev.yellowbytes.libDriveBackupKtx.model

data class UserInfo(
    val email: String?,
    val name: String?,
)
```

`model/Exceptions.kt`:

```kotlin
package dev.yellowbytes.libDriveBackupKtx.model

/** Thrown when the library is constructed with invalid arguments. */
class InitializationException(message: String) : Exception(message)

/** Thrown by data calls when interactive sign-in/consent is required. Call signIn(activity). */
class NotAuthorizedException(
    message: String = "Not authorized. Call signIn(activity) first.",
) : Exception(message)

/** Thrown when the user declines the sign-in or Drive-scope consent. */
class UserPermissionDeniedException(
    message: String = "User denied permission",
) : Exception(message)

/** Thrown when no signed-in user is available. */
class NoUserFoundException(
    message: String = "No user found",
) : Exception(message)
```

`model/DriveFileMapper.kt`:

```kotlin
package dev.yellowbytes.libDriveBackupKtx.model

import com.google.api.services.drive.model.File
import java.util.Date

/** Map a Drive REST [File] to the library's [FileInfo]. */
internal fun File.toFileInfo(): FileInfo = FileInfo(
    fileID = id,
    name = name,
    extension = fileExtension ?: "",
    mimeType = mimeType ?: "",
    lastModified = modifiedTime?.let { Date(it.value) },
    size = getSize() ?: 0L,
    webLink = webContentLink,
)
```

- [ ] **Step 4: Run test to verify it passes**

Run: `./gradlew :libDriveBackupKtx:testReleaseUnitTest --no-daemon`
Expected: PASS (both tests).

- [ ] **Step 5: Commit**

```bash
git add libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/model libDriveBackupKtx/src/test
git commit -m "feat(ktx): models, exceptions, and Drive file mapper"
```

---

### Task 4: Drive REST operations (`DriveOps`)

**Files:**
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/drive/DriveServiceFactory.kt`
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/drive/DriveOps.kt`

**Interfaces:**
- Consumes: Task 3 (`FileInfo`, `toFileInfo`).
- Produces:
  - `internal fun buildDriveService(appName: String, accessToken: String): com.google.api.services.drive.Drive`
  - `internal class DriveOps(private val drive: Drive)` with **blocking** methods (callers wrap in `withContext(Dispatchers.IO)`):
    - `fun listFiles(): List<FileInfo>`
    - `fun getFile(fileId: String): FileInfo`
    - `fun upload(file: java.io.File, mimeType: String): String`
    - `fun download(fileId: String, outputFile: java.io.File): java.io.File`
    - `fun delete(fileId: String)`
    - `fun createRootFolder(): String`

- [ ] **Step 1: Create `drive/DriveServiceFactory.kt`**

```kotlin
package dev.yellowbytes.libDriveBackupKtx.drive

import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.auth.http.HttpCredentialsAdapter
import com.google.auth.oauth2.AccessToken
import com.google.auth.oauth2.GoogleCredentials
import com.google.api.services.drive.Drive

/**
 * Build an authorized Drive client from a raw OAuth [accessToken] obtained via
 * AuthorizationClient. No account-picker credential is used.
 */
internal fun buildDriveService(appName: String, accessToken: String): Drive {
    val credentials = GoogleCredentials.create(AccessToken(accessToken, null))
    return Drive.Builder(
        NetHttpTransport(),
        GsonFactory.getDefaultInstance(),
        HttpCredentialsAdapter(credentials),
    ).setApplicationName(appName).build()
}
```

- [ ] **Step 2: Create `drive/DriveOps.kt`**

```kotlin
package dev.yellowbytes.libDriveBackupKtx.drive

import androidx.annotation.WorkerThread
import com.google.api.client.http.FileContent
import com.google.api.services.drive.Drive
import com.google.api.services.drive.model.File as DriveFile
import dev.yellowbytes.libDriveBackupKtx.model.FileInfo
import dev.yellowbytes.libDriveBackupKtx.model.toFileInfo
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream

/** Blocking Drive app-data operations. Callers dispatch to a worker thread. */
internal class DriveOps(private val drive: Drive) {

    @WorkerThread
    fun listFiles(): List<FileInfo> {
        val result = drive.files().list()
            .setSpaces("appDataFolder")
            .setFields("nextPageToken, files(id, name, fileExtension, mimeType, modifiedTime, size, webContentLink)")
            .setPageSize(10)
            .execute()
        return result.files.orEmpty().map { it.toFileInfo() }
    }

    @WorkerThread
    fun getFile(fileId: String): FileInfo {
        val file = drive.files().get(fileId)
            .setFields("id, name, fileExtension, mimeType, modifiedTime, size, webContentLink")
            .execute()
        return file.toFileInfo()
    }

    @WorkerThread
    fun upload(file: java.io.File, mimeType: String): String {
        val metadata = DriveFile().apply {
            name = file.name
            parents = listOf("appDataFolder")
        }
        val media = FileContent(mimeType, file)
        val created = drive.files().create(metadata, media)
            .setFields("id")
            .execute()
        return created.id
    }

    @WorkerThread
    fun download(fileId: String, outputFile: java.io.File): java.io.File {
        FileOutputStream(outputFile).use { fos ->
            val baos = ByteArrayOutputStream()
            drive.files().get(fileId).executeMediaAndDownloadTo(baos)
            baos.writeTo(fos)
        }
        return outputFile
    }

    @WorkerThread
    fun delete(fileId: String) {
        drive.files().delete(fileId).execute()
    }

    @WorkerThread
    fun createRootFolder(): String {
        val metadata = DriveFile().apply {
            name = "root"
            mimeType = "application/vnd.google-apps.folder"
            parents = listOf("appDataFolder")
        }
        val created = drive.files().create(metadata)
            .setFields("id")
            .execute()
        return created.id
    }
}
```

- [ ] **Step 3: Verify it compiles**

Run: `./gradlew :libDriveBackupKtx:compileReleaseKotlin --no-daemon`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/drive
git commit -m "feat(ktx): Drive REST operations and service factory"
```

---

### Task 5: Auth — sign-in, authorization, and headless consent resolution

**Files:**
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/auth/AuthResolutionActivity.kt`
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/auth/DriveAuthenticator.kt`
- Modify: `libDriveBackupKtx/src/main/AndroidManifest.xml`

**Interfaces:**
- Consumes: Task 3 (`UserInfo`, exceptions).
- Produces:
  - `internal data class AuthState(val accessToken: String, val userInfo: UserInfo)`
  - `internal class DriveAuthenticator(context: Context, webClientId: String)` with:
    - `suspend fun signIn(activity: Activity): AuthState` — interactive; shows sign-in + consent, launching a resolution `PendingIntent` through `AuthResolutionActivity` when required. Throws `UserPermissionDeniedException` on cancel.
    - `suspend fun refreshSilently(): AuthState` — non-interactive; throws `NotAuthorizedException` if consent UI would be required.
    - `fun cachedUser(): UserInfo?`
    - `suspend fun signOut()`

- [ ] **Step 1: Add the headless activity to the manifest**

In `libDriveBackupKtx/src/main/AndroidManifest.xml`, add inside a new `<application>` element:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />

    <application>
        <activity
            android:name="dev.yellowbytes.libDriveBackupKtx.auth.AuthResolutionActivity"
            android:exported="false"
            android:theme="@android:style/Theme.Translucent.NoTitleBar" />
    </application>

</manifest>
```

- [ ] **Step 2: Create `auth/AuthResolutionActivity.kt`**

A transparent activity that launches a supplied `PendingIntent`/`IntentSender` for the Drive-scope consent screen and returns the result through a process-static continuation bridge.

```kotlin
package dev.yellowbytes.libDriveBackupKtx.auth

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.os.Bundle
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

/**
 * Headless, translucent activity that launches an authorization-consent
 * [IntentSender] and hands the result back through [pending]. Keeps launcher
 * wiring out of the caller's Activity — no pre-onCreate registration needed.
 */
internal class AuthResolutionActivity : AppCompatActivity() {

    private val launcher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        pending?.resume(if (result.resultCode == Activity.RESULT_OK) result.data else null)
        pending = null
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sender: IntentSender? = intent.getParcelableExtra(EXTRA_INTENT_SENDER)
        if (sender == null) {
            pending?.resume(null)
            pending = null
            finish()
            return
        }
        launcher.launch(IntentSenderRequest.Builder(sender).build())
    }

    companion object {
        private const val EXTRA_INTENT_SENDER = "intent_sender"

        /** Set by [DriveAuthenticator] immediately before launching this activity. */
        @Volatile
        var pending: Continuation<Intent?>? = null

        fun intent(context: android.content.Context, sender: IntentSender): Intent =
            Intent(context, AuthResolutionActivity::class.java)
                .putExtra(EXTRA_INTENT_SENDER, sender)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
```

- [ ] **Step 3: Create `auth/DriveAuthenticator.kt`**

```kotlin
package dev.yellowbytes.libDriveBackupKtx.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.api.services.drive.DriveScopes
import dev.yellowbytes.libDriveBackupKtx.model.NotAuthorizedException
import dev.yellowbytes.libDriveBackupKtx.model.UserPermissionDeniedException
import dev.yellowbytes.libDriveBackupKtx.model.UserInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

internal data class AuthState(val accessToken: String, val userInfo: UserInfo)

/**
 * Handles sign-in (Credential Manager) and Drive-scope authorization
 * (AuthorizationClient). Interactive consent resolutions are launched through
 * [AuthResolutionActivity].
 */
internal class DriveAuthenticator(
    private val context: Context,
    private val webClientId: String,
) {
    private val credentialManager = CredentialManager.create(context)
    private val authorizationClient = Identity.getAuthorizationClient(context)
    private val driveScope = Scope(DriveScopes.DRIVE_APPDATA)

    @Volatile
    private var cachedUser: UserInfo? = null

    fun cachedUser(): UserInfo? = cachedUser

    /** Interactive: sign in, then authorize the Drive appdata scope. */
    suspend fun signIn(activity: Activity): AuthState {
        val user = requestGoogleId(activity)
        val token = authorize(activity, allowInteractive = true)
        cachedUser = user
        return AuthState(token, user)
    }

    /** Non-interactive token refresh. Throws [NotAuthorizedException] if consent is needed. */
    suspend fun refreshSilently(): AuthState {
        val user = cachedUser ?: throw NotAuthorizedException()
        val token = authorize(activity = null, allowInteractive = false)
        return AuthState(token, user)
    }

    suspend fun signOut() {
        cachedUser = null
        // Credential state clears via CredentialManager on the next request; nothing else to revoke here.
    }

    private suspend fun requestGoogleId(activity: Activity): UserInfo {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        try {
            val response = credentialManager.getCredential(activity, request)
            val cred = response.credential
            if (cred is androidx.credentials.CustomCredential &&
                cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val gid = GoogleIdTokenCredential.createFrom(cred.data)
                return UserInfo(email = gid.id, name = gid.displayName)
            }
            throw UserPermissionDeniedException("Unexpected credential type")
        } catch (e: androidx.credentials.exceptions.GetCredentialException) {
            throw UserPermissionDeniedException(e.message ?: "Sign-in cancelled")
        }
    }

    /**
     * Authorize the Drive appdata scope. When [allowInteractive] and the result
     * carries a resolution PendingIntent, launch it via [AuthResolutionActivity].
     */
    private suspend fun authorize(activity: Activity?, allowInteractive: Boolean): String {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(driveScope))
            .build()

        val result: AuthorizationResult = authorizationClient.authorize(request).await()

        if (result.hasResolution()) {
            if (!allowInteractive || activity == null) throw NotAuthorizedException()
            val sender = result.pendingIntent!!.intentSender
            val data = launchResolution(activity, sender)
                ?: throw UserPermissionDeniedException("Consent cancelled")
            val resolved = authorizationClient.getAuthorizationResultFromIntent(data)
            return resolved.accessToken ?: throw UserPermissionDeniedException("No access token")
        }

        return result.accessToken ?: throw NotAuthorizedException()
    }

    private suspend fun launchResolution(
        activity: Activity,
        sender: android.content.IntentSender,
    ): Intent? = suspendCancellableCoroutine { cont ->
        AuthResolutionActivity.pending = object : kotlin.coroutines.Continuation<Intent?> {
            override val context = cont.context
            override fun resumeWith(result: Result<Intent?>) {
                cont.resume(result.getOrNull())
            }
        }
        activity.startActivity(AuthResolutionActivity.intent(activity, sender))
    }
}
```

- [ ] **Step 4: Add the coroutines-play-services dependency**

`kotlinx.coroutines.tasks.await` requires `kotlinx-coroutines-play-services`. In `libDriveBackupKtx/build.gradle`, add to `dependencies`:

```groovy
    implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3'
```

Also add `implementation 'androidx.appcompat:appcompat:1.6.1'` (AuthResolutionActivity extends AppCompatActivity).

- [ ] **Step 5: Verify it compiles**

Run: `./gradlew :libDriveBackupKtx:compileReleaseKotlin --no-daemon`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/auth libDriveBackupKtx/src/main/AndroidManifest.xml libDriveBackupKtx/build.gradle
git commit -m "feat(ktx): auth via Credential Manager + AuthorizationClient with headless resolution"
```

---

### Task 6: `DriveBackup` public facade

**Files:**
- Create: `libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/DriveBackup.kt`
- Test: `libDriveBackupKtx/src/test/java/dev/yellowbytes/libDriveBackupKtx/DriveBackupInitTest.kt`

**Interfaces:**
- Consumes: Task 3 (models/exceptions), Task 4 (`buildDriveService`, `DriveOps`), Task 5 (`DriveAuthenticator`, `AuthState`).
- Produces: the public `DriveBackup` class with the API from the spec.

- [ ] **Step 1: Write the failing test (constructor validation)**

`libDriveBackupKtx/src/test/java/dev/yellowbytes/libDriveBackupKtx/DriveBackupInitTest.kt`:

```kotlin
package dev.yellowbytes.libDriveBackupKtx

import android.content.Context
import dev.yellowbytes.libDriveBackupKtx.model.InitializationException
import org.junit.Assert.assertThrows
import org.junit.Test
import org.mockito.Mockito.mock

class DriveBackupInitTest {

    private val context = mock(Context::class.java)

    @Test
    fun `blank appId is rejected`() {
        assertThrows(InitializationException::class.java) {
            DriveBackup(appId = "", webClientId = "cid", context = context)
        }
    }

    @Test
    fun `blank webClientId is rejected`() {
        assertThrows(InitializationException::class.java) {
            DriveBackup(appId = "app", webClientId = "  ", context = context)
        }
    }
}
```

- [ ] **Step 2: Add Mockito test dependency and run to verify failure**

In `libDriveBackupKtx/build.gradle` add `testImplementation 'org.mockito:mockito-core:5.5.0'`.
Run: `./gradlew :libDriveBackupKtx:testReleaseUnitTest --no-daemon`
Expected: FAIL — `DriveBackup` unresolved.

- [ ] **Step 3: Create `DriveBackup.kt`**

```kotlin
package dev.yellowbytes.libDriveBackupKtx

import android.app.Activity
import android.content.Context
import dev.yellowbytes.libDriveBackupKtx.auth.AuthState
import dev.yellowbytes.libDriveBackupKtx.auth.DriveAuthenticator
import dev.yellowbytes.libDriveBackupKtx.drive.DriveOps
import dev.yellowbytes.libDriveBackupKtx.drive.buildDriveService
import dev.yellowbytes.libDriveBackupKtx.model.FileInfo
import dev.yellowbytes.libDriveBackupKtx.model.InitializationException
import dev.yellowbytes.libDriveBackupKtx.model.UserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Coroutine-native, UI-agnostic Google Drive app-data backup client.
 *
 * @param appId application name reported to the Drive API, e.g. com.example.app
 * @param webClientId the *Web application* OAuth client ID.
 * @param context any context; the application context is retained.
 */
class DriveBackup(
    appId: String,
    webClientId: String,
    context: Context,
) {
    init {
        if (appId.isBlank()) throw InitializationException("App id not provided")
        if (webClientId.isBlank()) throw InitializationException("Web client id not provided")
    }

    private val appName = appId
    private val appContext = context.applicationContext
    private val authenticator = DriveAuthenticator(appContext, webClientId)

    /** Interactive sign-in + Drive-scope consent. */
    suspend fun signIn(activity: Activity): UserInfo =
        authenticator.signIn(activity).userInfo

    /** Cached signed-in user, or null. */
    fun getCurrentUser(): UserInfo? = authenticator.cachedUser()

    suspend fun signOut() = authenticator.signOut()

    suspend fun getFiles(): List<FileInfo> = withOps { it.listFiles() }

    suspend fun getFile(fileId: String): FileInfo = withOps { it.getFile(fileId) }

    suspend fun uploadFile(file: File, mimeType: String): String =
        withOps { it.upload(file, mimeType) }

    suspend fun downloadFile(fileId: String, outputFile: File): File =
        withOps { it.download(fileId, outputFile) }

    suspend fun deleteFile(fileId: String) = withOps { it.delete(fileId) }

    suspend fun createRootFolder(): String = withOps { it.createRootFolder() }

    /** Refresh a token silently, build a Drive service, run [block] on IO. */
    private suspend fun <T> withOps(block: (DriveOps) -> T): T = withContext(Dispatchers.IO) {
        val state: AuthState = authenticator.refreshSilently()
        val drive = buildDriveService(appName, state.accessToken)
        block(DriveOps(drive))
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :libDriveBackupKtx:testReleaseUnitTest --no-daemon`
Expected: PASS (mapper tests + init tests).

- [ ] **Step 5: Verify the whole module assembles**

Run: `./gradlew :libDriveBackupKtx:assembleRelease --no-daemon`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add libDriveBackupKtx/src/main/java/dev/yellowbytes/libDriveBackupKtx/DriveBackup.kt libDriveBackupKtx/src/test/java/dev/yellowbytes/libDriveBackupKtx/DriveBackupInitTest.kt libDriveBackupKtx/build.gradle
git commit -m "feat(ktx): DriveBackup public facade"
```

---

### Task 7: Publishing config for JitPack (both modules)

**Files:**
- Modify: `libDriveBackupKtx/build.gradle` (add `publishing` block)
- Create: `jitpack.yml` (repo root)

**Interfaces:**
- Consumes: Task 6 (assemblable module).
- Produces: `com.github.fcat97.driveBackupApi:libDriveBackupKtx:<tag>` publishable release, plus JitPack JDK pin so both modules build on JitPack.

- [ ] **Step 1: Add the `publishing` block to `libDriveBackupKtx/build.gradle`**

Append at the end of the file (mirrors the existing module's publication):

```groovy
afterEvaluate {
    publishing {
        publications {
            maven(MavenPublication) {
                group = 'dev.yellowbytes.driveBackupApi'
                version = '0.1.0'
                artifactId = "libDriveBackupKtx"
                from components.release

                pom {
                    developers {
                        developer {
                            name = "fCat97"
                            email = "fcat48241@gmail.com"
                            url = "https://www.github.com/fCat97"
                        }
                    }
                }
            }
        }
    }
}
```

- [ ] **Step 2: Create `jitpack.yml` at repo root**

```yaml
jdk:
  - openjdk17
before_install:
  - sdk install java 17.0.10-open
  - sdk use java 17.0.10-open
install:
  - ./gradlew :libDriveBackup:publishToMavenLocal :libDriveBackupKtx:publishToMavenLocal -x test --no-daemon
```

- [ ] **Step 3: Verify both modules publish to Maven Local**

Run: `./gradlew :libDriveBackup:publishToMavenLocal :libDriveBackupKtx:publishToMavenLocal -x test --no-daemon`
Expected: `BUILD SUCCESSFUL`; artifacts appear under `~/.m2/repository/`.

- [ ] **Step 4: Commit**

```bash
git add libDriveBackupKtx/build.gradle jitpack.yml
git commit -m "build: publish both modules on JitPack (JDK 17 pin + ktx publication)"
```

---

### Task 8: GitHub Pages showcase website

**Files:**
- Create: `docs/index.html`

**Interfaces:**
- Consumes: nothing (references published coordinates + API from Task 6).
- Produces: a self-contained static site served from `/docs`.

- [ ] **Step 1: Create `docs/index.html`**

A single self-contained page: hero, feature grid, install snippet for both artifacts, side-by-side callback-vs-coroutine code samples, setup steps linking to the README. Inline CSS only, responsive, light/dark aware. Use this as the file body:

```html
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Drive Backup API — Google Drive app-data backup for Android</title>
<style>
  :root{--bg:#ffffff;--fg:#101418;--muted:#5b6570;--card:#f5f7fa;--accent:#2b7de9;--code:#0d1117;--codefg:#e6edf3;--border:#e3e8ee}
  @media (prefers-color-scheme:dark){:root{--bg:#0d1117;--fg:#e6edf3;--muted:#9aa4af;--card:#161b22;--accent:#4f9dff;--border:#222b36}}
  *{box-sizing:border-box}
  body{margin:0;font-family:-apple-system,Segoe UI,Roboto,Helvetica,Arial,sans-serif;background:var(--bg);color:var(--fg);line-height:1.6}
  .wrap{max-width:960px;margin:0 auto;padding:0 20px}
  header{text-align:center;padding:80px 20px 48px}
  header h1{font-size:clamp(2rem,5vw,3rem);margin:0 0 12px}
  header p{font-size:1.15rem;color:var(--muted);max-width:640px;margin:0 auto}
  .badges{margin-top:24px;display:flex;gap:10px;justify-content:center;flex-wrap:wrap}
  .badge{background:var(--card);border:1px solid var(--border);border-radius:999px;padding:6px 14px;font-size:.85rem;color:var(--muted)}
  section{padding:40px 0;border-top:1px solid var(--border)}
  h2{font-size:1.5rem;margin:0 0 20px}
  .grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:16px}
  .card{background:var(--card);border:1px solid var(--border);border-radius:12px;padding:20px}
  .card h3{margin:0 0 8px;font-size:1.05rem}
  .card p{margin:0;color:var(--muted);font-size:.95rem}
  pre{background:var(--code);color:var(--codefg);border-radius:12px;padding:18px;overflow-x:auto;font-size:.86rem;margin:0}
  code{font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace}
  .cols{display:grid;grid-template-columns:1fr 1fr;gap:16px}
  @media(max-width:720px){.cols{grid-template-columns:1fr}}
  .cols h4{margin:0 0 8px;font-size:.95rem;color:var(--muted)}
  footer{text-align:center;color:var(--muted);padding:48px 20px;font-size:.9rem}
  a{color:var(--accent)}
</style>
</head>
<body>
<header>
  <div class="wrap">
    <h1>Drive Backup API</h1>
    <p>A tiny Android library to upload, download, list and delete files in a user's Google Drive app-data folder. Now with a coroutine-native, UI-agnostic KTX edition.</p>
    <div class="badges">
      <span class="badge">Android · Kotlin</span>
      <span class="badge">Coroutines</span>
      <span class="badge">JitPack</span>
    </div>
  </div>
</header>

<div class="wrap">

<section>
  <h2>Two editions</h2>
  <div class="grid">
    <div class="card"><h3>libDriveBackup</h3><p>The original callback + thread-pool API, lifecycle-aware, built on <code>GoogleDriveBackupManager</code>. Stable and unchanged.</p></div>
    <div class="card"><h3>libDriveBackupKtx</h3><p>Coroutine-native rewrite. Pure data layer — call <code>suspend</code> functions from anywhere: Views, Compose, a ViewModel, or a service.</p></div>
    <div class="card"><h3>Modern auth</h3><p>Uses Credential Manager + AuthorizationClient. No <code>registerForActivityResult</code> wiring, no pre-<code>onCreate</code> setup.</p></div>
    <div class="card"><h3>App-data scope only</h3><p>Backs up to Drive's hidden <code>appDataFolder</code> — private to your app, invisible in the user's Drive UI.</p></div>
  </div>
</section>

<section>
  <h2>Install</h2>
  <pre><code>// settings.gradle — add JitPack
dependencyResolutionManagement {
    repositories {
        maven { url 'https://jitpack.io' }
    }
}

// app/build.gradle
dependencies {
    // coroutine-native edition
    implementation 'com.github.fcat97.driveBackupApi:libDriveBackupKtx:0.1.0'

    // or the original callback edition
    implementation 'com.github.fcat97.driveBackupApi:libDriveBackup:0.1.0'
}

android {
    packagingOptions {
        resources.excludes += '/META-INF/{AL2.0,LGPL2.1}'
        resources.excludes += '/META-INF/DEPENDENCIES'
    }
}</code></pre>
</section>

<section>
  <h2>Callback vs. coroutine</h2>
  <div class="cols">
    <div>
      <h4>libDriveBackup (callbacks)</h4>
      <pre><code>val manager = GoogleDriveBackupManager(
    appID = "com.example.app",
    activity = this,
    credentialID = WEB_CLIENT_ID,
)

manager.getFiles(
    onFailed = { it.printStackTrace() },
) { files ->
    // update UI
}</code></pre>
    </div>
    <div>
      <h4>libDriveBackupKtx (suspend)</h4>
      <pre><code>val drive = DriveBackup(
    appId = "com.example.app",
    webClientId = WEB_CLIENT_ID,
    context = this,
)

lifecycleScope.launch {
    drive.signIn(this@MainActivity)
    val files = drive.getFiles()   // throws on error
    // update UI
}</code></pre>
    </div>
  </div>
</section>

<section>
  <h2>Setup</h2>
  <div class="card">
    <p>Create a Google Cloud project, enable the Drive API, configure the OAuth consent screen with the <code>auth/drive.appdata</code> scope, and create a <strong>Web application</strong> OAuth client ID (that ID is your <code>webClientId</code>). Full walkthrough in the <a href="https://github.com/fcat97/driveBackupApi#readme">README</a>.</p>
  </div>
</section>

</div>

<footer>
  <div class="wrap">
    Drive Backup API — MIT licensed · <a href="https://github.com/fcat97/driveBackupApi">GitHub</a>
  </div>
</footer>
</body>
</html>
```

- [ ] **Step 2: Verify the page renders locally**

Run: `python3 -m http.server -d docs 8080` and open `http://localhost:8080/` in a browser; confirm layout, both editions, and code samples appear. Stop the server (Ctrl-C).

- [ ] **Step 3: Commit**

```bash
git add docs/index.html
git commit -m "docs: GitHub Pages showcase site"
```

---

### Task 9: README + repository wiring for the new module

**Files:**
- Modify: `README.md`

**Interfaces:**
- Consumes: Tasks 6–8.
- Produces: install/usage docs for the KTX edition and a link to the website.

- [ ] **Step 1: Add a KTX section to `README.md`**

After the existing usage section, append:

```markdown
## Coroutine-native edition (`libDriveBackupKtx`)

A UI-agnostic, coroutine-native rewrite. Add it via JitPack:

```groovy
implementation 'com.github.fcat97.driveBackupApi:libDriveBackupKtx:0.1.0'
```

Usage:

```kotlin
val drive = DriveBackup(
    appId = "com.example.app",
    webClientId = WEB_CLIENT_ID, // Web application OAuth client ID
    context = context,
)

lifecycleScope.launch {
    try {
        drive.signIn(activity)              // interactive
        val id = drive.uploadFile(file, "application/json")
        val files = drive.getFiles()
    } catch (e: NotAuthorizedException) {
        // token expired / consent needed → call signIn(activity) again
    }
}
```

All data functions are `suspend`, run on `Dispatchers.IO`, and throw typed
exceptions on failure. Only `signIn(activity)` is interactive.

See the [showcase site](https://fcat97.github.io/driveBackupApi/).
```

- [ ] **Step 2: Commit**

```bash
git add README.md
git commit -m "docs: document libDriveBackupKtx in README"
```

---

## Post-implementation manual verification (not automatable in CI)

These require a real device, a Google Cloud project, and a Web OAuth client ID.
Document results in the sample app / a scratch activity; do not gate CI on them.

1. Configure a test `MainActivity` that builds `DriveBackup` and calls `signIn`, then
   `uploadFile`, `getFiles`, `getFile`, `downloadFile`, `deleteFile`, `createRootFolder`.
2. Confirm the Credential Manager sheet appears and sign-in returns a `UserInfo`.
3. Confirm the Drive consent screen appears the first time (via `AuthResolutionActivity`)
   and that a subsequent app run refreshes silently.
4. Confirm uploaded files land in the app-data folder and round-trip via download.
5. Confirm that when the cached token is dropped, data calls throw `NotAuthorizedException`.

## Self-Review notes

- Spec coverage: module scaffold (T2), pure-data suspend API (T6), modern auth + headless
  resolution (T5), Drive ops (T4), models/exceptions (T3), interactive-vs-data split (T5/T6),
  JitPack for both modules (T7), website (T8), README (T9), toolchain upgrade (T1). All spec
  sections mapped.
- Type consistency: `AuthState`, `DriveOps` method names, `buildDriveService`, `toFileInfo`,
  and the `DriveBackup` API are used consistently across tasks.
- Testing honesty: only pure pieces (mapper, constructor validation) are unit-tested; live
  Google-API flows are covered by the documented manual verification section, matching the
  spec's testing plan.
