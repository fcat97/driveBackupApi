package dev.yellowbytes.libDriveBackupKtx.auth

import android.app.Activity
import android.content.Context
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
        val cont = pending
        pending = null
        cont?.resume(if (result.resultCode == Activity.RESULT_OK) result.data else null)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        val sender: IntentSender? = intent.getParcelableExtra(EXTRA_INTENT_SENDER)
        if (sender == null) {
            val cont = pending
            pending = null
            cont?.resume(null)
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

        fun intent(context: Context, sender: IntentSender): Intent =
            Intent(context, AuthResolutionActivity::class.java)
                .putExtra(EXTRA_INTENT_SENDER, sender)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
