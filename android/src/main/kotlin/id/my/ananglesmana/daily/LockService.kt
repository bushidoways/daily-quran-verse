package id.my.ananglesmana.daily

import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PowerManager
import android.util.Log
import kotlin.concurrent.thread

/**
 * Pilihan bahasa, dibuka launcher saat widget ditaruh atau disetel ulang.
 * Hanya dari layar aplikasi seperti ini sistem mengizinkan LockService menyala.
 */
class PlacedActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        startForegroundService(Intent(this, LockService::class.java))
        // Ditutup tanpa memilih pun widgetnya tetap terpasang
        setResult(RESULT_OK, Intent().putExtra(EXTRA_APPWIDGET_ID, intent.getIntExtra(EXTRA_APPWIDGET_ID, 0)))
        AlertDialog.Builder(this)
            .setTitle(R.string.language)
            .setSingleChoiceItems(arrayOf("Indonesia", "English"), if (indonesian(this)) 0 else 1) { dialog, choice ->
                prefs(this).edit().putBoolean("indonesian", choice == 0).apply()
                dialog.dismiss()
            }
            .setOnDismissListener {
                sendBroadcast(Intent(this, VerseWidget::class.java).setAction(LANGUAGE))
                finish()
            }
            .show()
    }
}

/** SCREEN_OFF hanya dikirim ke proses yang sedang hidup, jadi butuh foreground service. */
class LockService : Service() {

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Tanpa wake lock, HP bisa tertidur sebelum ayatnya selesai diunduh
            val awake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "odov:lock")
            awake.acquire(20_000)
            thread {
                // Hari baru dibuka dengan ayat hariannya, setelah itu acak
                runCatching { fetch(context, if (shownToday(context)) randomPassage(context) else null) }
                    .onSuccess { render(context) }
                    .onFailure { Log.w("LockService", "Ayat lama dipertahankan", it) }
                if (awake.isHeld) awake.release()
            }
        }
    }

    override fun onCreate() {
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = NotificationChannel("lock", getString(R.string.lock_service), NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val notification = Notification.Builder(this, channel.id)
            .setSmallIcon(R.drawable.ic_another)
            .setContentTitle(getString(R.string.lock_service))
            .build()
        runCatching { startForeground(1, notification) }.onFailure { stopSelf() }
        return START_STICKY
    }

    override fun onDestroy() = unregisterReceiver(screenOff)

    override fun onBind(intent: Intent?) = null
}
