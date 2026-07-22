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
