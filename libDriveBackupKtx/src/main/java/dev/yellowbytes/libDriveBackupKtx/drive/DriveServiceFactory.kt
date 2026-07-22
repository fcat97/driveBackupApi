package dev.yellowbytes.libDriveBackupKtx.drive

import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.auth.http.HttpCredentialsAdapter
import com.google.auth.oauth2.AccessToken
import com.google.auth.oauth2.GoogleCredentials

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
