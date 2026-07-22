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
