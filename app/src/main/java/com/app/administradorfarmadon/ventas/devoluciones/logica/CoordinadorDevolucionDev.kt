package com.app.administradorfarmadon.ventas.devoluciones.logica

import android.content.Context
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ConstructorCambio
import com.app.administradorfarmadon.ventas.devoluciones.ejecucion.logica.GestorEjecucionDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.reembolso.logica.GestorReembolsoDevolucion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Dueño del reembolso simple (R3/R9: un solo reloj, una sola identidad).
 * La nota de crédito se anuncia solo cuando el servidor la confirma; ante un
 * error se conserva la selección y se muestra la causa real con su siguiente
 * paso. La constancia en papel es aparte: fallar el papel nunca pierde
 * ni duplica la devolución.
 */
internal class CoordinadorDevolucionDev(
    private val scope: CoroutineScope,
    private val leer: () -> DevolucionesUiState,
    private val actualizar: ((DevolucionesUiState) -> DevolucionesUiState) -> Unit,
    private val gestorReembolso: GestorReembolsoDevolucion,
    private val gestorEjecucion: GestorEjecucionDevolucion,
    private val alCancelarObservadorVenta: () -> Unit,
    private val alImprimirDevolucion: (Context?, DevolucionVenta, ClienteDeVenta, String) -> Unit
) {
    /** Abre la hoja de revisión previa. Nada se ejecuta aquí: el SÍ ejecuta. */
    fun solicitarRevision() {
        val estado = leer()
        if (estado.procesandoDevolucion || estado.procesandoCambio) return
        val venta = estado.ventaSeleccionada
        if (venta == null && estado.cambioPendiente == null) return
        val evalPlazo = venta?.let { ReglaPlazoDevolucion.evaluar(it, estado.plazoDiasDevolucion) }
        if (evalPlazo != null && !evalPlazo.dentroDePlazo) {
            actualizar { it.copy(error = evalPlazo.mensajeBloqueo) }
            return
        }
        if (!estado.puedeRegistrarDevolucion && !estado.puedeConfirmarCambio && estado.cambioPendiente == null) {
            val eval = gestorReembolso.evaluarAprobacion(estado)
            if (eval is GestorReembolsoDevolucion.EvaluacionDevolucion.Bloqueado) {
                actualizar { it.copy(error = eval.razon) }
                return
            }
        }
        actualizar { it.copy(mostrarRevisionFinal = true) }
    }

    fun confirmarDevolucion(context: Context? = null) {
        val estado = leer()
        if (estado.procesandoDevolucion) return
        val venta = estado.ventaSeleccionada ?: return
        val evalPlazo = ReglaPlazoDevolucion.evaluar(venta, estado.plazoDiasDevolucion)
        if (!evalPlazo.dentroDePlazo) {
            actualizar { it.copy(error = evalPlazo.mensajeBloqueo) }
            return
        }

        scope.launch {
            when (val evaluacion = gestorReembolso.evaluarAprobacion(estado)) {
                is GestorReembolsoDevolucion.EvaluacionDevolucion.Bloqueado -> {
                    actualizar { it.copy(error = evaluacion.razon) }
                }
                is GestorReembolsoDevolucion.EvaluacionDevolucion.ProcederDirecto -> {
                    val tipoReembolso = estado.instanciaReembolsoSeleccionada?.tipoId ?: "EFECTIVO"
                    val params = ConstructorCambio.paramsDevolucion(
                        venta,
                        estado.itemsSeleccionados,
                        estado.condicionesPorItem
                    )
                    ejecutarDevolucion(venta, params, tipoReembolso, context)
                }
            }
        }
    }

    private fun ejecutarDevolucion(
        venta: Venta,
        params: List<ItemDevolucionParam>,
        tipoReembolso: String,
        context: Context? = null
    ) {
        scope.launch {
            actualizar { it.copy(procesandoDevolucion = true, error = null) }
            val estado = leer()
            val res = gestorEjecucion.ejecutarDevolucion(
                ventaId = venta.id,
                params = params,
                motivo = estado.motivo,
                tipoReembolso = tipoReembolso,
                idempotenciaId = estado.idempotenciaIdActual
            )

            res.onSuccess { dev ->
                alCancelarObservadorVenta()
                actualizar {
                    it.copy(
                        procesandoDevolucion = false,
                        ventaSeleccionada = null,
                        itemsSeleccionados = emptyMap(),
                        condicionesPorItem = emptyMap(),
                        motivo = "",
                        idempotenciaIdActual = "",
                        mostrarRevisionFinal = false,
                        mensajeExito = buildString {
                            append("Nota de crédito ${dev.numeroCompleto.ifBlank { dev.id }} registrada. Reembolso de ${try { SessionManager.monedaSimbolo.ifBlank { "S/" } } catch (_: Exception) { "S/" }} ${String.format(Locale.US, "%.2f", dev.montoReembolso)} por ${dev.metodoReembolso}.")
                            append(detalleMermaDev(dev))
                        }
                    )
                }
                alImprimirDevolucion(context, dev, venta.cliente, venta.simbolo)
            }.onFailure { err ->
                val diag = DiagnosticoOperacionPos.analizar(err)
                actualizar {
                    it.copy(
                        procesandoDevolucion = false,
                        error = diag.mensajeCompleto()
                    )
                }
            }
        }
    }
}