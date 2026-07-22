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
