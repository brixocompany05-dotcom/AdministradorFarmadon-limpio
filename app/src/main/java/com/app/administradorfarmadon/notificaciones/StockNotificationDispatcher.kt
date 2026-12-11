package com.app.administradorfarmadon.notificaciones

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.app.administradorfarmadon.PantallaPrincipal
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.AlertaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Despachador inteligente de notificaciones de inventario (stock crítico, mínimo y vencidos).
 *
 * Garantías de diseño:
 * - Solo dispara en transiciones reales o escalamientos (NORMAL -> STOCK_BAJO -> STOCK_AGOTADO / VENCIDO).
 * - Si un producto se repone o retira su lote vencido, limpia su estado previo para volver a avisar si recae.
 * - Si aparecen más de 3 alertas nuevas de golpe (ej. carga inicial de sede), agrupa en 1 resumen sin inundar.
 * - El próximo a vencer nunca sale como aviso individual: solo suma al resumen agrupado.
 * - El crítico (≤30 días) avisa una vez al entrar a esa ventana, por lote como el próximo.
 * - Nunca bloquea ni modifica transacciones de inventario; todo corre en solo lectura post-operación.
 */
object StockNotificationDispatcher {

    private const val TAG = "StockNotifDispatcher"
    private const val GROUP_KEY_STOCK = "com.app.administradorfarmadon.STOCK_ALERTS"
    private const val SUMMARY_NOTIFICATION_ID = 9000
    private const val PREFS_PREFIX = "farmadon_stock_alert_states"
    private const val MAX_INDIVIDUAL_ALERTS_PER_BATCH = 3
    const val EXTRA_OPEN_PRODUCT_ID = "OPEN_PRODUCT_ID"
    const val EXTRA_OPEN_ALERTAS_PANEL = "OPEN_INVENTORY_ALERTS"

    sealed interface DestinoNotificacion {
        data class AbrirProducto(val productId: String) : DestinoNotificacion
        data object AbrirPanelAlertas : DestinoNotificacion
    }

    @Volatile
    private var appContext: Context? = null

    private val _destinoPendiente = MutableStateFlow<DestinoNotificacion?>(null)
    val destinoPendiente: StateFlow<DestinoNotificacion?> = _destinoPendiente.asStateFlow()

    private val lock = Any()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun capturarIntent(intent: Intent?) {
        if (intent == null) return
        val productId = intent.getStringExtra(EXTRA_OPEN_PRODUCT_ID)?.trim().orEmpty()
        if (productId.isNotBlank()) {
            _destinoPendiente.value = DestinoNotificacion.AbrirProducto(productId)
            intent.removeExtra(EXTRA_OPEN_PRODUCT_ID)
            return
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_ALERTAS_PANEL, false)) {
            _destinoPendiente.value = DestinoNotificacion.AbrirPanelAlertas
            intent.removeExtra(EXTRA_OPEN_ALERTAS_PANEL)
        }
    }

    fun consumirDestino() {
        _destinoPendiente.value = null
    }

    /** Al cerrar sesión no sobrevive ni destino de navegación ni aviso visible. */
    fun limpiarAlCerrarSesion() {
        _destinoPendiente.value = null
        appContext?.let { ctx ->
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.cancel(SUMMARY_NOTIFICATION_ID)
        }
    }

    fun cancelarNotificacionAlerta(productId: String, tipo: String, subclave: String = "") {
        val ctx = appContext ?: return
        if (productId.isBlank()) return
        val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val clave = EvaluadorTransicionAlertas.claveEstado(productId, tipo, subclave)
        manager.cancel(kotlin.math.abs(clave.hashCode()))
    }

    /**
     * Evalúa y notifica transiciones sobre el universo completo de la sede.
     * Limpia automáticamente productos recuperados para permitir futuras alertas.
     */
    fun sincronizarYNotificarAlertas(
        farmaciaId: String,
        sucursalId: String,
        alertas: List<AlertaProducto>,
        readAlertKeys: Set<String>
    ) {
        val ctx = appContext ?: return
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return

        procesarTransiciones(
            context = ctx,
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            alertas = alertas,
            readAlertKeys = readAlertKeys,
            evaluadosIds = emptySet(),
            esUniversoCompleto = true
        )
    }

    /**
     * Evalúa únicamente los productos afectados justo después de una venta, salida,
     * retención en cuarentena o ajuste de stock (solo lectura, sin listeners nuevos).
     */
    suspend fun evaluarProductosPostOperacion(
        farmaciaId: String,
        sucursalId: String,
        productIds: Collection<String>
    ) {
        val ctx = appContext ?: return
        val ids = productIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (farmaciaId.isBlank() || sucursalId.isBlank() || ids.isEmpty()) return

        withContext(Dispatchers.IO) {
            try {
                val col = FarmadonPaths.inventario(FarmadonFirestore.db, farmaciaId, sucursalId)
                val productos = ids.mapNotNull { pid ->
                    runCatching {
                        val snap = col.document(pid).get().await()
                        ProductoParser.parseToPharm(snap)
                    }.getOrNull()
                }
                if (productos.isEmpty()) return@withContext

                val alertas = InventarioAlertasLogic.calcularAlertas(productos)
                procesarTransiciones(
                    context = ctx,
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    alertas = alertas,
                    readAlertKeys = emptySet(),
                    evaluadosIds = ids.toSet(),
                    esUniversoCompleto = false
                )
            } catch (e: Exception) {
                Log.w(TAG, "Evaluación post-operación omitida sin afectar flujo: ${e.message}")
            }
        }
    }

    private fun procesarTransiciones(
        context: Context,
        farmaciaId: String,
        sucursalId: String,
        alertas: List<AlertaProducto>,
        readAlertKeys: Set<String>,
        evaluadosIds: Set<String>,
        esUniversoCompleto: Boolean
    ) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        // Sin permiso no se evalúa ni se guarda estado alguno: las transiciones
        // quedan pendientes de verdad y saldrán en la próxima evaluación cuando
        // el permiso exista, en vez de quemarse como "ya avisadas".
        if (!tienePermisoNotificaciones(context)) return

        val (resultado, recuperados) = synchronized(lock) {
            val prefs = prefsPara(context, farmaciaId, sucursalId)
            val previos = leerEstadosPrevios(prefs)
            val eval = EvaluadorTransicionAlertas.evaluar(
                alertasActuales = alertas,
                estadosPrevios = previos,
                readAlertKeys = readAlertKeys,
                evaluadosIds = evaluadosIds,
                esUniversoCompleto = esUniversoCompleto
            )
            guardarEstados(prefs, eval.nuevosEstados)
            val idsRecuperados = previos.keys - eval.nuevosEstados.keys
            eval to idsRecuperados
        }

        // Auto-cierre limpio: si un producto se repuso o retiró su lote vencido, quita su notificación.
        // La clave recuperada ya es la identidad de la alerta (por lote si aplica):
        // se cancela exactamente esa notificación, sin tocar las de sus otros lotes.
        recuperados.forEach { clave ->
            manager.cancel(kotlin.math.abs(clave.hashCode()))
        }
        if (esUniversoCompleto && resultado.nuevosEstados.isEmpty()) {
            manager.cancel(SUMMARY_NOTIFICATION_ID)
        }

        if (resultado.porNotificar.isEmpty()) return

        NotificationChannels.createNotificationChannels(context)

        // El próximo a vencer es preventivo: nunca como aviso individual por producto,
        // solo dentro del resumen (como los lotes grandes). Lo urgente sí sale individual.
        // El resumen describe la situación ACTIVA completa cuando la evaluación es de
        // la sede entera; en una evaluación parcial (post-operación) solo puede
        // describir lo evaluado, que es justo lo que acaba de cambiar.
        val alertasParaResumen = if (esUniversoCompleto) {
            alertas.filter { it.tipo in EvaluadorTransicionAlertas.TIPOS_PUSH_INVENTARIO }
        } else {
            resultado.porNotificar
        }
        val proximosPorVencer = resultado.porNotificar.filter { it.tipo == TipoAlerta.VENCIMIENTO_PROXIMO }
        val urgentes = resultado.porNotificar.filter { it.tipo != TipoAlerta.VENCIMIENTO_PROXIMO }
        if (urgentes.size > MAX_INDIVIDUAL_ALERTS_PER_BATCH || (urgentes.isEmpty() && proximosPorVencer.isNotEmpty())) {
            mostrarResumenLote(context, manager, alertasParaResumen)
        } else {
            urgentes.forEach { alerta ->
                mostrarAlertaIndividual(context, manager, alerta)
            }
            if (resultado.porNotificar.size > 1) {
                mostrarResumenLote(context, manager, alertasParaResumen)
            }
        }
    }

    private fun mostrarAlertaIndividual(
        context: Context,
        manager: NotificationManager,
        alerta: AlertaProducto
    ) {
        val intent = Intent(context, PantallaPrincipal::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_PRODUCT_ID", alerta.productId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            alerta.productId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = when (alerta.tipo) {
            TipoAlerta.VENCIDO, TipoAlerta.VENCIMIENTO_PROXIMO, TipoAlerta.VENCIMIENTO_CRITICO ->
                NotificationChannels.CHANNEL_EXPIRY_ALERTS
            else -> NotificationChannels.CHANNEL_STOCK_ALERTS
        }

        val titulo = when (alerta.tipo) {
            TipoAlerta.VENCIDO -> "Lote vencido: ${alerta.productName}"
            TipoAlerta.VENCIMIENTO_CRITICO -> "Vence pronto: ${alerta.productName}"
            TipoAlerta.VENCIMIENTO_PROXIMO -> "Por vencer: ${alerta.productName}"
            TipoAlerta.STOCK_AGOTADO -> "Sin stock: ${alerta.productName}"
            TipoAlerta.STOCK_BAJO -> "Stock bajo: ${alerta.productName}"
            else -> alerta.productName
        }

        val accionHint = when (alerta.tipo) {
            TipoAlerta.VENCIDO -> "Toca para retirar el lote"
            TipoAlerta.VENCIMIENTO_PROXIMO, TipoAlerta.VENCIMIENTO_CRITICO -> "Toca para revisar el lote"
            TipoAlerta.STOCK_AGOTADO -> "Toca para reponer"
            TipoAlerta.STOCK_BAJO -> "${alerta.valorReferencia} · Toca para revisar"
            else -> "Toca para abrir"
        }

        val cuerpoCorto = "${alerta.mensaje} · $accionHint"

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_laucchericonoappviora)
            .setContentTitle(titulo)
            .setContentText(cuerpoCorto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cuerpoCorto))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setGroup(GROUP_KEY_STOCK)
            .build()

        // Identidad por alerta (por lote en vencimientos): dos lotes urgentes del
        // mismo producto no se pisan una única notificación en la bandeja.
        val notificationId = kotlin.math.abs(EvaluadorTransicionAlertas.claveEstado(alerta).hashCode())
        manager.notify(notificationId, notification)
    }

    private fun mostrarResumenLote(
        context: Context,
        manager: NotificationManager,
        alertas: List<AlertaProducto>
    ) {
        val agotados = alertas.count { it.tipo == TipoAlerta.STOCK_AGOTADO }
        val bajos = alertas.count { it.tipo == TipoAlerta.STOCK_BAJO }
        val vencidos = alertas.count { it.tipo == TipoAlerta.VENCIDO }
        val criticos = alertas.count { it.tipo == TipoAlerta.VENCIMIENTO_CRITICO }
        val proximos = alertas.count { it.tipo == TipoAlerta.VENCIMIENTO_PROXIMO }
        val detalle = listOfNotNull(
            if (vencidos > 0) "$vencidos lote${if (vencidos == 1) "" else "s"} vencido${if (vencidos == 1) "" else "s"}" else null,
            if (criticos > 0) "$criticos lote${if (criticos == 1) "" else "s"} vence${if (criticos == 1) "" else "n"} en ≤30 días" else null,
            if (proximos > 0) "$proximos lote${if (proximos == 1) "" else "s"} por vencer" else null,
            if (agotados > 0) "$agotados sin stock" else null,
            if (bajos > 0) "$bajos en mínimo/bajo" else null
        ).joinToString(" · ").ifBlank { "${alertas.size} alertas de inventario" }

        // El resumen tiene que decir CUÁL producto, no solo cuántos: con uno solo
        // su nombre es el título; con varios, la lista desplegada los nombra.
        val nombres = alertas.map { it.productName.trim() }.filter { it.isNotEmpty() }.distinct()
        val productosDistintos = alertas.map { it.productId }.distinct().size
        val titulo = if (nombres.size == 1) {
            nombres.first()
        } else if (productosDistintos == 1) {
            "1 producto requiere atención"
        } else {
            "$productosDistintos productos requieren atención"
        }
        // Texto visible sin desplegar: un producto -> su mensaje completo (lote y
        // días); varios -> los primeros nombres. El detalle por alerta va en la
        // lista desplegada de abajo, una línea por lote/producto.
        val texto = when {
            nombres.size == 1 ->
                alertas.firstOrNull { it.productName.trim() == nombres.first() }?.mensaje ?: detalle
            nombres.size > 1 ->
                nombres.take(3).joinToString(", ") +
                    if (nombres.size > 3) " y +${nombres.size - 3} más" else ""
            else -> detalle
        }

        val intent = Intent(context, PantallaPrincipal::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ALERTAS_PANEL, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            SUMMARY_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val estiloResumen = NotificationCompat.InboxStyle().setSummaryText(detalle)
        alertas.take(5).forEach { alerta ->
            val nombreLinea = alerta.productName.ifBlank { "Producto" }
            estiloResumen.addLine("$nombreLinea — ${alerta.mensaje}")
        }
        if (alertas.size > 5) estiloResumen.addLine("y ${alertas.size - 5} más")

        val summary = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_STOCK_ALERTS)
            .setSmallIcon(R.mipmap.ic_laucchericonoappviora)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(estiloResumen)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setGroup(GROUP_KEY_STOCK)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .build()

        manager.notify(SUMMARY_NOTIFICATION_ID, summary)
    }

    private fun tienePermisoNotificaciones(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun prefsPara(context: Context, farmaciaId: String, sucursalId: String): SharedPreferences {
        val safeFarm = farmaciaId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val safeSuc = sucursalId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return context.applicationContext.getSharedPreferences(
            "${PREFS_PREFIX}_${safeFarm}_$safeSuc",
            Context.MODE_PRIVATE
        )
    }

    private fun leerEstadosPrevios(prefs: SharedPreferences): Map<String, String> =
        prefs.all.mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()

    private fun guardarEstados(prefs: SharedPreferences, estados: Map<String, String>) {
        prefs.edit().apply {
            clear()
            estados.forEach { (k, v) -> putString(k, v) }
        }.apply()
    }
}
