package com.yami.netguard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean

class BlockVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.yami.netguard.START"
        const val EXTRA_PACKAGES = "packages"
        private const val CHANNEL = "yami_vpn"
        private const val NOTIFICATION_ID = 41
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)
    private var worker: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START) {
            stopSelf()
            return START_NOT_STICKY
        }
        val packages = intent.getStringArrayListExtra(EXTRA_PACKAGES).orEmpty().distinct()
        if (packages.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, buildNotification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
        stopTunnel()
        try {
            val builder = Builder()
                .setSession("𝐘𝐀𝐌𝐈")
                .setMtu(1500)
                .addAddress("10.77.0.1", 32)
                .addRoute("0.0.0.0", 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                builder.addAddress("fd77:77::1", 128)
                builder.addRoute("::", 0)
            }
            var added = 0
            packages.forEach {
                try {
                    builder.addAllowedApplication(it)
                    added++
                } catch (_: PackageManager.NameNotFoundException) {
                }
            }
            if (added == 0) {
                stopSelf()
                return START_NOT_STICKY
            }
            vpnInterface = builder.establish()
            if (vpnInterface == null) {
                stopSelf()
                return START_NOT_STICKY
            }
            running.set(true)
            val fd = vpnInterface!!.fileDescriptor
            worker = Thread {
                try {
                    FileInputStream(fd).use { input ->
                        val buffer = ByteArray(32767)
                        while (running.get()) {
                            val count = input.read(buffer)
                            if (count < 0) break
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    running.set(false)
                }
            }.apply {
                name = "YamiPacketDropper"
                isDaemon = true
                start()
            }
        } catch (e: Exception) {
            stopTunnel()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "YAMI network control", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("𝐘𝐀𝐌𝐈")
                .setContentText("حجب اتصال التطبيقات المحددة نشط")
                .setContentIntent(open)
                .setOngoing(true)
                .build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle("𝐘𝐀𝐌𝐈")
                .setContentText("حجب اتصال التطبيقات المحددة نشط")
                .setContentIntent(open)
                .setOngoing(true)
                .build()
        }
    }

    private fun stopTunnel() {
        running.set(false)
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        worker?.interrupt()
        worker = null
    }

    override fun onRevoke() {
        stopTunnel()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }
}
