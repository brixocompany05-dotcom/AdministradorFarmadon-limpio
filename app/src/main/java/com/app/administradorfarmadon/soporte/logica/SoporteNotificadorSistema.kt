package com.app.administradorfarmadon.soporte.logica

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.app.administradorfarmadon.PantallaPrincipal
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.notificaciones.NotificationChannels
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket

/**
 * Notificador del sistema para mensajes nuevos de soporte cuando la app está en segundo plano.
 *
 * Usa un único ID fijo para actualizar la misma notificación (sin acumular varias) y coordina
 * con [SonidosSoporte] para que el sonido del sistema nunca se duplique ni se corte a medias.
 */
object SoporteNotificadorSistema {
    private const val NOTIFICATION_ID_SOPORTE = 9401

    @Volatile
    private var notificacionActiva: Boolean = false

    fun mostrarEnSegundoPlano(
        context: Context,
        ticket: SoporteTicket,
        totalNoLeidos: Int
    ) {
        val appCtx = context.applicationContext
        val tienePermiso = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appCtx,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val debeSonarAhora = SonidosSoporte.puedeAlertarAhora()

        if (!tienePermiso) {
            // Si el usuario no otorgó permiso visual en Android 13+, al menos suena con el canal oficial.
            if (debeSonarAhora) {
                SonidosSoporte.emitirRecibido(appCtx)
            }
            return
        }

        val manager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        NotificationChannels.createNotificationChannels(appCtx)

        if (debeSonarAhora) {
            SonidosSoporte.registrarAvisoExterno()
        }

        val intent = Intent(appCtx, PantallaPrincipal::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            NOTIFICATION_ID_SOPORTE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val agente = ticket.responsableAgenteNombre.trim().ifBlank { "Soporte BRIXO" }
        val titulo = if (totalNoLeidos > 1) {
            "$agente · $totalNoLeidos mensajes nuevos"
        } else {
            "Nuevo mensaje de $agente"
        }
        val cuerpo = ticket.ultimoMensaje.trim()
            .ifBlank { ticket.asunto.trim() }
            .ifBlank { "Toca para abrir el chat de soporte" }

        val notificacion = NotificationCompat.Builder(appCtx, NotificationChannels.CHANNEL_SUPPORT_MESSAGES)
            .setSmallIcon(R.mipmap.ic_laucchericonoappviora)
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cuerpo))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(!debeSonarAhora)
            .setContentIntent(pendingIntent)
            .build()

        notificacionActiva = true
        manager.notify(NOTIFICATION_ID_SOPORTE, notificacion)
    }

    fun cancelar(context: Context) {
        if (notificacionActiva) {
            notificacionActiva = false
            // Evita que al volver a abrir la app desde la notificación vuelva a sonar enseguida.
            SonidosSoporte.registrarAvisoExterno()
        }
        val manager = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        manager.cancel(NOTIFICATION_ID_SOPORTE)
    }
}
