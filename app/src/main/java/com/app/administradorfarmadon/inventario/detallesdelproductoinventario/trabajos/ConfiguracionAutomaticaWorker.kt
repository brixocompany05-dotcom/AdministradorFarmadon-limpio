package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.trabajos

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
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.RevisorCatalogoAutomatico
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.ResultadoRevisionProducto
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/**
 * Revisa el catálogo para que el ajuste automático no dependa de abrir Ajustes.
 *
 * Trabaja en segundo plano con la sesión activa de la farmacia. No cruza
 * tenants: si no hay sesión, no escribe. Procesa un lote de fichas por corrida
 * y deja la fecha de la siguiente revisión en cada producto para no leer el
 * catálogo completo todos los días.
 *
 * @param appContext Contexto de la aplicación.
 * @param workerParams Parámetros de WorkManager.
 */
class ConfiguracionAutomaticaWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "ConfiguracionAutoWorker"
        private const val NOMBRE_PERIODICA = "configuracion_automatica_catalogo_periodica"
        private const val NOMBRE_ARRANQUE = "configuracion_automatica_catalogo_arranque"
        private const val PREFS = "configuracion_automatica_catalogo"
        private const val INTERVALO_MINIMO_MS = 24L * 60L * 60L * 1000L

        // La corrida de arranque y la periódica pueden coincidir: se serializan
        // en el mismo proceso para no leer ni escribir dos veces el mismo lote.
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
            val solicitud = PeriodicWorkRequestBuilder<ConfiguracionAutomaticaWorker>(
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
         * Pide una revisión temprana al abrir la app o iniciar sesión.
         *
         * La corrida se salta sola si ya hubo una revisión en las últimas
         * 24 horas; no duplica trabajo.
         *
         * @param context Contexto de la aplicación.
         */
        fun encolarArranque(context: Context) {
            val solicitud = OneTimeWorkRequestBuilder<ConfiguracionAutomaticaWorker>()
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

    override suspend fun doWork(): Result = candado.withLock { ejecutarRevision() }

    private suspend fun ejecutarRevision(): Result {
        val clienteId = SessionManager.clienteIdGarantizado
        val usuario = FirebaseAuth.getInstance().currentUser
        if (clienteId.isBlank() || usuario == null) return Result.success()

        val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { "principal" }
        val ahoraMs = HoraServidor.ahoraMs()
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val claveUltima = "ultima_${clienteId}_${sucursalId}"
        val claveCursor = "cursor_${clienteId}_${sucursalId}"

        if (ahoraMs - prefs.getLong(claveUltima, 0L) < INTERVALO_MINIMO_MS) {
            return Result.success()
        }

        val cursor = prefs.getString(claveCursor, "").orEmpty()
        Log.i(TAG, "Revisión de catálogo: farmacia=$clienteId sucursal=$sucursalId cursor='$cursor'")
        val revisor = RevisorCatalogoAutomatico()
        val lote = try {
            revisor.leerLote(clienteId, sucursalId, cursor)
        } catch (e: FirebaseFirestoreException) {
            if (esErrorDeRed(e)) return Result.retry()
            Log.e(TAG, "No se pudo leer el catálogo para revisión: ${e.message}", e)
            return Result.failure()
        } catch (e: Exception) {
            Log.e(TAG, "Fallo leyendo el catálogo para revisión: ${e.message}", e)
            return Result.failure()
        }

        if (lote.isEmpty()) {
            Log.i(TAG, "Catálogo sin fichas para revisar; se reinicia el cursor.")
            prefs.edit()
                .putString(claveCursor, "")
                .putLong(claveUltima, ahoraMs)
                .apply()
            return Result.success()
        }
        Log.i(TAG, "Fichas del lote: ${lote.size}")

        val correo = usuario.email?.takeIf { it.isNotBlank() }
            ?: SessionManager.email.takeIf { it.isNotBlank() }
            ?: "sistema"

        for (documento in lote) {
            // Si la persona cambió de farmacia, sucursal o cerró sesión, se
            // corta: jamás se escribe en un contexto que ya no es el de la corrida.
            if (SessionManager.clienteIdGarantizado != clienteId ||
                SessionManager.sucursalIdEfectiva != sucursalId
            ) {
                return Result.success()
            }
            try {
                val resultado = revisor.revisarProducto(
                    doc = documento,
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    ahoraMs = ahoraMs,
                    usuarioEmail = correo
                )
                registrarResultado(documento.id, resultado)
            } catch (e: FirebaseFirestoreException) {
                if (esErrorDeRed(e)) return Result.retry()
                Log.e(TAG, "Revisión falló para ${documento.id}: ${e.message}", e)
            } catch (e: Exception) {
                Log.e(TAG, "Revisión falló para ${documento.id}: ${e.message}", e)
            }
        }

        val siguienteCursor = if (lote.size < RevisorCatalogoAutomatico.LIMITE_PRODUCTOS) {
            ""
        } else {
            lote.last().id
        }
        prefs.edit()
            .putString(claveCursor, siguienteCursor)
            .putLong(claveUltima, ahoraMs)
            .apply()
        return Result.success()
    }

    private fun esErrorDeRed(error: FirebaseFirestoreException): Boolean =
        error.code == FirebaseFirestoreException.Code.UNAVAILABLE

    private fun registrarResultado(productoId: String, resultado: ResultadoRevisionProducto) {
        Log.d(TAG, "Revisión $productoId -> $resultado")
        if (resultado == ResultadoRevisionProducto.APLICADO) {
            Log.i(TAG, "Ajuste automático aplicado en $productoId")
        }
    }
}
