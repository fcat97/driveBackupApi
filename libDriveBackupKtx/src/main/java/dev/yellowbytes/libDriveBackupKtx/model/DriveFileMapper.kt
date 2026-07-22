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
