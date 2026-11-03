package com.app.administradorfarmadon.inventario.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resumeWithException

/**
 * Política de espera y clasificación de errores de un catálogo que llega de la
 * nube. Es pura (sin Firebase ni Android): se puede probar sin emulador.
 *
 * - Un fallo de red se reintenta solo, con espera creciente, sin pedirle nada
 *   a la persona.
 * - Un permiso o una sesión vencida no se arreglan esperando: se muestran con
 *   su causa y su salida real.
 */
internal object PoliticaReintentoCatalogo {

    private val ESPERAS_MS = longArrayOf(1_000, 2_000, 4_000, 8_000, 16_000, 30_000)

    /**
     * Espera antes del siguiente intento (máximo 30 s).
     *
     * @param intento Número de reintento (0 = primero).
     * @return Milisegundos a esperar.
     */
    fun esperaMs(intento: Int): Long = ESPERAS_MS[intento.coerceIn(0, ESPERAS_MS.lastIndex)]

    /**
     * Dice si el error es definitivo (no se cura reintentando).
     *
     * @param codigo Código de Firestore tal como lo entrega el SDK.
     * @return true para permiso, sesión, índice o consulta inválida.
     */
    fun esDefinitivo(codigo: String?): Boolean =
        codigo == "PERMISSION_DENIED" ||
            codigo == "UNAUTHENTICATED" ||
            codigo == "FAILED_PRECONDITION" ||
            codigo == "INVALID_ARGUMENT"
}

/**
 * Observador padre de catálogos de Firestore (categorías, proveedores y
 * cualquier lista que dependa de internet).
 *
 * Responsabilidad única: convertir una consulta en un [EstadoCatalogo] honesto.
 * - Primero la caché local (sin pantalla vacía) y después la verdad del servidor.
 * - Si la red falla, se reconecta solo con espera creciente; la pantalla no
 *   muestra ningún botón "Reintentar".
 * - Si el acceso es definitivo (permiso, sesión, índice), se detiene con un
 *   mensaje claro en vez de girar para siempre.
 *
 * La pantalla solo dibuja el estado; no decide reglas de red.
 */
object ObservadorCatalogoFirestore {

    private const val TAG = "ObservadorCatalogo"

    /**
     * Observa una consulta y emite su estado vivo.
     *
     * @param consulta Consulta ya ordenada/filtrada por el repositorio.
     * @param nombreCatalogo Nombre en palabras simples ("las categorías").
     * @param mapear Traductor de documento a elemento (null = se omite).
     * @return Flujo de estados que sobrevive a los cortes de red.
     */
    fun <T> observar(
        consulta: Query,
        nombreCatalogo: String,
        mapear: (DocumentSnapshot) -> T?
    ): Flow<EstadoCatalogo<T>> = channelFlow {
        var ultimaLista: List<T> = emptyList()
        var intento = 0
        send(EstadoCatalogo.Cargando)
        while (isActive) {
            try {
                escucharUnaVez(consulta, mapear) { estado ->
                    if (estado is EstadoCatalogo.Disponible) {
                        ultimaLista = estado.items
                        intento = 0
                    }
                    trySend(estado)
                }
                return@channelFlow
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val codigo = (e as? FirebaseFirestoreException)?.code?.name
                if (PoliticaReintentoCatalogo.esDefinitivo(codigo)) {
                    Log.e(TAG, "Catálogo $nombreCatalogo sin acceso: ${e.message}", e)
                    send(EstadoCatalogo.SinAcceso(mensajeSinAcceso(nombreCatalogo, codigo)))
                    return@channelFlow
                }
                Log.w(TAG, "Catálogo $nombreCatalogo esperando red (intento $intento): ${e.message}")
                send(
                    if (ultimaLista.isEmpty()) {
                        EstadoCatalogo.Cargando
                    } else {
                        EstadoCatalogo.Disponible(ultimaLista, sincronizando = true)
                    }
                )
                delay(PoliticaReintentoCatalogo.esperaMs(intento))
                intento++
            }
        }
    }

    /**
     * Una sola sesión de escucha. Termina con la excepción de Firestore o con
     * la cancelación del colector; nunca deja el listener colgado.
     *
     * @param consulta Consulta a escuchar.
     * @param mapear Traductor de documento a elemento.
     * @param onEstado Aviso con cada estado leído.
     */
    private suspend fun <T> escucharUnaVez(
        consulta: Query,
        mapear: (DocumentSnapshot) -> T?,
        onEstado: (EstadoCatalogo<T>) -> Unit
    ) {
        suspendCancellableCoroutine<Unit> { continuacion ->
            // Se guarda en un arreglo para que el callback pueda quitar el
            // listener aunque llegue antes de terminar la asignación.
            val registro = arrayOfNulls<ListenerRegistration>(1)
            registro[0] = consulta.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    registro[0]?.remove()
                    if (continuacion.isActive) continuacion.resumeWithException(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull(mapear).orEmpty()
                val desdeCache = snapshot?.metadata?.isFromCache == true
                onEstado(EstadoCatalogo.Disponible(items, sincronizando = desdeCache))
            }
            continuacion.invokeOnCancellation { registro[0]?.remove() }
        }
    }

    /**
     * Mensaje humano para un error definitivo.
     *
     * @param nombreCatalogo "las categorías" o "los proveedores".
     * @param codigo Código de Firestore.
     * @return Texto listo para mostrar.
     */
    private fun mensajeSinAcceso(nombreCatalogo: String, codigo: String?): String = when (codigo) {
        "UNAUTHENTICATED" ->
            "Tu sesión venció. Vuelve a iniciar sesión para ver $nombreCatalogo."

        "PERMISSION_DENIED" ->
            "No tienes permiso para ver $nombreCatalogo de esta farmacia. Pide a tu administrador que revise tu acceso."

        else ->
            "No se pudo cargar $nombreCatalogo. Avisa a soporte."
    }
}
