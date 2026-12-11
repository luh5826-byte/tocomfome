package br.com.tocomfome.entregador

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder

/**
 * Serviço em primeiro plano (ForegroundService) para manter o envio de GPS
 * do entregador ativo mesmo com a tela bloqueada no Android.
 */
class LocationForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "tocomfome_courier_location"
        const val NOTIFICATION_ID = 1001
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        startForeground(NOTIFICATION_ID, notification)
        // Na integração final: iniciar FusedLocationProviderClient (5-10s) -> UPSERT courier_locations
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Localização do Entregador",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantém você visível para receber corridas no TôComFome."
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("TôComFome Entregador • Online")
            .setContentText("Você está disponível para receber corridas em Reserva - PR.")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()
    }
}
