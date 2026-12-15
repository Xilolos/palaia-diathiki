package gr.bibles.oldtestament.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import kotlinx.coroutines.flow.MutableSharedFlow

object UpdateInstallBus {
    val confirmIntents = MutableSharedFlow<Intent>(extraBufferCapacity = 1)

    @Volatile
    var hasActiveCollector: Boolean = false
}

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                } ?: return

                if (UpdateInstallBus.hasActiveCollector &&
                    UpdateInstallBus.confirmIntents.tryEmit(confirmIntent)
                ) {
                    return
                }

                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(confirmIntent) }
            }

            PackageInstaller.STATUS_SUCCESS,
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit

            else -> {
                Toast.makeText(
                    context,
                    "Η εγκατάσταση της ενημέρωσης δεν ολοκληρώθηκε.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
