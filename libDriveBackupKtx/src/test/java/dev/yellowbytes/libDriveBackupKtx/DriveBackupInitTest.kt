package dev.yellowbytes.libDriveBackupKtx

import android.content.Context
import dev.yellowbytes.libDriveBackupKtx.model.InitializationException
import org.junit.Assert.assertThrows
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class DriveBackupInitTest {

    private val context = mock(Context::class.java).apply {
        `when`(applicationContext).thenReturn(this)
    }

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
