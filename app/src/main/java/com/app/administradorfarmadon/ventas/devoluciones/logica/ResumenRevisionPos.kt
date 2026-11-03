package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ConstructorCambio
import java.util.Locale

/** Una fila de la hoja de revisión previa (etiqueta fija + valor real). */
data class LineaRevision(
    val etiqueta: String,
    val valor: String
)

enum class ModoRevision {
    DEVOLUCION,
    CAMBIO,
    PENDIENTE,
    DESCARTE
}

/** Todo lo que la hoja de revisión muestra y el botón SÍ que corresponde. */
data class ResumenRevision(
    val titulo: String,
    val modo: ModoRevision,
    val lineas: List<LineaRevision>,
    val textoBotonSi: String
)

/**
 * Arma el resumen de la revisión previa a devolver o cambiar (lógica pura,
 * sin Android: probada con ResumenRevisionPosTest). Reutiliza el neto
 * existente; no calcula dinero nuevo.
 */
object ResumenRevisionPos {

    /** "Todos aptos" · "2 aptos · 1 va a merma" · "Todo va a merma". */
    fun condicionResumida(condiciones: List<String>): String {
        val total = condiciones.size
        if (total == 0) return ""
        val aptos = condiciones.count { CondicionDevolucion.esAptaParaReventa(it) }
        val merma = total - aptos
        return when {
            merma == 0 -> "Todos aptos"
            aptos == 0 -> "Todo va a merma"
            merma == 1 -> "$aptos aptos · 1 va a merma"
            else -> "$aptos aptos · $merma van a merma"
        }
    }

    private fun dinero(simbolo: String, monto: Double): String =
        "$simbolo ${String.format(Locale.US, "%.2f", monto)}"

    fun armarDescarte(
        uiState: DevolucionesUiState,
        simbolo: String = "S/"
    ): ResumenRevision? {
        val pendiente = uiState.cambioPendiente ?: return null
        val dev = pendiente.devolucion
        val lineas = listOf(
            LineaRevision("Nota de Crédito:", "NC ${dev.numeroCompleto}"),
            LineaRevision("Reembolso emitido:", "${dinero(simbolo, dev.montoReembolso)} (${dev.metodoReembolso})"),
            LineaRevision("Atención:", "La Nota de Crédito ya fue emitida. Descartar dejará la devolución como un reembolso simple y no se creará la venta nueva.")
        )
        return ResumenRevision(
            titulo = "Descartar venta del cambio",
            modo = ModoRevision.DESCARTE,
            lineas = lineas,
            textoBotonSi = "Sí, descartar cambio"
        )
    }

    /**
     * @param esOtroTurno Venta cobrada en otro turno (en producción sale del
     * estado; en pruebas se pasa explícito para no tocar sesión).
     */
    fun armar(
        uiState: DevolucionesUiState,
        simbolo: String = "S/",
        esOtroTurno: Boolean = uiState.esDevolucionOtroTurno
    ): ResumenRevision? {
        if (uiState.confirmandoDescarte) {
            return armarDescarte(uiState, simbolo)
        }
        val pendiente = uiState.cambioPendiente
        val venta = uiState.ventaSeleccionada

        // Caso 3: cambio pendiente (NC ya emitida, falta la venta nueva).
        if (pendiente != null && (venta == null || uiState.totalItemsADevolver == 0)) {
            val dev = pendiente.devolucion
            val nuevos = pendiente.itemsNuevos
            val totalNuevo = kotlin.math.round(nuevos.sumOf { it.subtotal } * 100.0) / 100.0
            val metodoNuevo = uiState.metodoNuevoSeleccionado?.tipoId.orEmpty()
            val neto = ConstructorCambio.calcularNeto(
                montoDevuelto = dev.montoReembolso,
                metodoDevuelto = dev.metodoReembolso,
                montoNuevo = totalNuevo,
                metodoNuevo = metodoNuevo
            )
            val lineas = mutableListOf(
                LineaRevision("Venta:", "NC ${dev.numeroCompleto}"),
                LineaRevision("Cliente:", pendiente.cliente.nombre.ifBlank { "Cliente General" }),
                LineaRevision("Devuelve:", dinero(simbolo, dev.montoReembolso)),
                LineaRevision("Condición:", condicionResumida(dev.items.map { it.condicion })),
                LineaRevision(
                    "Se lleva:",
                    "${nuevos.sumOf { it.cantidad }} u. · ${dinero(simbolo, totalNuevo)}"
                ),
                LineaRevision("Resultado:", "${neto.etiquetaNeto.uppercase()} ${dinero(simbolo, kotlin.math.abs(neto.montoDiferencia))}"),
                LineaRevision(
                    "Forma:",
                    listOf(dev.metodoReembolso, metodoNuevo).filter { it.isNotBlank() }.joinToString(" / ")
                )
            )
            if (dev.motivo.isNotBlank()) lineas.add(LineaRevision("Motivo:", dev.motivo))
            if (esOtroTurno) lineas.add(LineaRevision("Origen:", "Venta de otro turno"))
            return ResumenRevision(
                titulo = "Revisa antes de completar el cambio",
                modo = ModoRevision.PENDIENTE,
                lineas = lineas,
                textoBotonSi = "Sí, completar cambio"
            )
        }

        if (venta == null || uiState.totalItemsADevolver == 0) return null

        val lineas = mutableListOf(
            LineaRevision("Venta:", "${venta.tipoComprobante} ${venta.numeroCompleto}".trim()),
            LineaRevision("Cliente:", venta.cliente.nombre.ifBlank { "Cliente General" }),
            LineaRevision(
                "Devuelve:",
                "${uiState.totalItemsADevolver} u. · ${dinero(simbolo, uiState.montoReembolsoCalculado)}"
            ),
            LineaRevision(
                "Condición:",
                condicionResumida(
                    uiState.itemsSeleccionados.keys.mapNotNull { uiState.condicionesPorItem[it] }
                )
            )
        )

        val esCambio = uiState.itemsNuevos.isNotEmpty()
        if (esCambio) {
            val neto = uiState.netoCambio
            lineas.add(
                LineaRevision(
                    "Se lleva:",
                    "${uiState.itemsNuevos.sumOf { it.cantidad }} u. · ${dinero(simbolo, uiState.totalNuevos)}"
                )
            )
            lineas.add(
                LineaRevision(
                    "Resultado:",
                    "${neto.etiquetaNeto.uppercase()} ${dinero(simbolo, kotlin.math.abs(neto.montoDiferencia))}"
                )
            )
            lineas.add(
                LineaRevision(
                    "Forma:",
                    listOf(
                        uiState.instanciaReembolsoSeleccionada?.tipoId.orEmpty(),
                        uiState.metodoNuevoSeleccionado?.tipoId.orEmpty()
                    ).filter { it.isNotBlank() }.joinToString(" / ")
                )
            )
        } else {
            lineas.add(
                LineaRevision(
                    "Forma:",
                    uiState.instanciaReembolsoSeleccionada?.tipoId.orEmpty()
                )
            )
        }
        if (uiState.motivo.isNotBlank()) lineas.add(LineaRevision("Motivo:", uiState.motivo))
        if (esOtroTurno) lineas.add(LineaRevision("Origen:", "Venta de otro turno"))

        return ResumenRevision(
            titulo = if (esCambio) "Revisa antes de confirmar el cambio" else "Revisa antes de devolver",
            modo = if (esCambio) ModoRevision.CAMBIO else ModoRevision.DEVOLUCION,
            lineas = lineas,
            textoBotonSi = if (esCambio) "Sí, confirmar cambio" else "Sí, devolver"
        )
    }
}
