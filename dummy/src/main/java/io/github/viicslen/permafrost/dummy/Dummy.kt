package io.github.viicslen.permafrost.dummy

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.widget.TextView

/** Start with `--ez active true` to also run a foreground service. */
class DummyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "Permafrost Dummy" })
        if (intent.getBooleanExtra("active", false)) startForegroundService(Intent(this, DummyService::class.java))
    }
}

class DummyService : Service() {
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("dummy", "Dummy", NotificationManager.IMPORTANCE_LOW))
        val notification = Notification.Builder(this, "dummy").setSmallIcon(android.R.drawable.ic_media_play).build()
        startForeground(1, notification)
        return START_NOT_STICKY
    }
}

class DummyListener : NotificationListenerService()

/** Any query from adb starts the process, which is how the watcher is tested. */
class DummyProvider : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) = null
    override fun getType(uri: Uri) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?) = 0
}
