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
