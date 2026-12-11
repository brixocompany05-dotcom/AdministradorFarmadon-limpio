package com.app.administradorfarmadon.notificaciones

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.RelojServidorSincronizador
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.base_datos.AlertPersistenceManager
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/**
 * Evaluación diaria de alertas de inventario aunque nadie abra esa pantalla.
 *
 * Sin esto, un lote solo cambia de peldaño (próximo → crítico → vencido) cuando
 * alguien entra a Inventario o mueve ese producto: los cruces por calendario
 * quedaban sin aviso. Aquí se reutiliza exactamente el mismo camino que la
 * pantalla: foto completa de la sede → puerta única de alertas → despachador.
 * No abre ninguna escucha nueva (R35): es una lectura paginada por corrida.
 *
 * Costo acotado: a lo sumo una lectura completa por día y sede, con gate de
 * 24 horas; la corrida de arranque y la periódica comparten la misma marca.
 *
 * @param appContext Contexto de la aplicación.
 * @param workerParams Parámetros de WorkManager.
 */
class AlertasInventarioWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "AlertasInventarioWorker"
        private const val NOMBRE_PERIODICA = "alertas_inventario_periodica"
        private const val NOMBRE_ARRANQUE = "alertas_inventario_arranque"
        private const val PREFS = "alertas_inventario_evaluacion"
        private const val INTERVALO_MINIMO_MS = 24L * 60L * 60L * 1000L

        // Arranque y periódica pueden coincidir: se serializan en el mismo
        // proceso para no evaluar ni avisar dos veces el mismo cambio.
        private val candado = Mutex()

        /**
         * Programa la revisión diaria aunque la app esté cerrada.
         *
         * Android puede retrasarla si la tablet está apagada, sin red o con
         * restricciones de batería; no se promete una hora exacta.
         *
         * @param context Contexto de la aplicación.
         */
        fun programarPeriodica(context: Context) {
            val solicitud = PeriodicWorkRequestBuilder<AlertasInventarioWorker>(
                24,
                TimeUnit.HOURS,
                1,
                TimeUnit.HOURS
            )
                .setConstraints(restriccionDeRed())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NOMBRE_PERIODICA,
                ExistingPeriodicWorkPolicy.KEEP,
                solicitud
            )
        }

        /**
         * Pide una evaluación temprana al abrir la app o iniciar sesión.
         *
         * La corrida se salta sola si ya hubo una evaluación en las últimas
         * 24 horas; no duplica trabajo ni avisos.
         *
         * @param context Contexto de la aplicación.
         */
        fun encolarArranque(context: Context) {
            val solicitud = OneTimeWorkRequestBuilder<AlertasInventarioWorker>()
                .setConstraints(restriccionDeRed())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                NOMBRE_ARRANQUE,
                ExistingWorkPolicy.KEEP,
                solicitud
            )
        }

        /**
         * Cancela la periódica y la de arranque (cierre de sesión): sin
         * cuenta en la tablet no queda ningún trabajo programado. Vuelven a
         * programarse al iniciar sesión (AppFarmadon).
         */
        fun cancelarTodo(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork(NOMBRE_PERIODICA)
            wm.cancelUniqueWork(NOMBRE_ARRANQUE)
        }

        private fun restriccionDeRed(): Constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
    }

    override suspend fun doWork(): Result = candado.withLock { ejecutarEvaluacion() }

    private suspend fun ejecutarEvaluacion(): Result {
        if (FirebaseAuth.getInstance().currentUser == null) return Result.success()
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) return Result.success()
        val sucursalId = SessionManager.sucursalIdEfectiva

        // En un proceso recién despertado el offset puede no estar cargado:
        // se sincroniza con el servidor (o se restaura el último bueno) antes
        // de comparar cualquier fecha de vencimiento.
        RelojServidorSincronizador.sincronizar(applicationContext)
        val ahoraMs = HoraServidor.ahoraMs()
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val claveUltima = "ultima_${clienteId}_$sucursalId"
        if (ahoraMs - prefs.getLong(claveUltima, 0L) < INTERVALO_MINIMO_MS) {
            return Result.success()
        }

        val productos = try {
            InventarioFirestoreRepository().leerTodosLosProductos(clienteId, sucursalId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (esErrorDeRed(e)) return Result.retry()
            Log.e(TAG, "No se pudo leer el inventario para evaluar alertas: ${e.message}", e)
            return Result.failure()
        } catch (e: Exception) {
            Log.e(TAG, "Fallo leyendo el inventario para evaluar alertas: ${e.message}", e)
            return Result.failure()
        }

        val readKeys = try {
            AlertPersistenceManager.getReadAlerts(clienteId).keys
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (esErrorDeRed(e)) return Result.retry()
            Log.e(TAG, "No se pudieron leer las alertas vistas: ${e.message}", e)
            return Result.failure()
        } catch (e: Exception) {
            Log.e(TAG, "Fallo leyendo las alertas vistas: ${e.message}", e)
            return Result.failure()
        }

        // Si la sesión cambió durante las lecturas, se corta sin avisar: jamás
        // se despacha con el contexto de una sede que ya no es la activa.
        if (SessionManager.clienteIdGarantizado != clienteId ||
            SessionManager.sucursalIdEfectiva != sucursalId
        ) {
            return Result.success()
        }

        val alertas = InventarioAlertasLogic.calcularAlertas(productos)
        Log.i(
            TAG,
            "Evaluación diaria: farmacia=$clienteId sucursal=$sucursalId " +
                "productos=${productos.size} alertas=${alertas.size}"
        )
        StockNotificationDispatcher.sincronizarYNotificarAlertas(
            clienteId,
            sucursalId,
            alertas,
            readKeys
        )

        prefs.edit().putLong(claveUltima, ahoraMs).apply()
        return Result.success()
    }

    private fun esErrorDeRed(error: FirebaseFirestoreException): Boolean =
        error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
}
