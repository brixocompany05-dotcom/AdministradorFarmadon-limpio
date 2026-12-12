package com.app.administradorfarmadon.clientes.logica

import com.app.administradorfarmadon.clientes.modelo.AvisoHoy
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/** Pestañas claras y directas de CRM y Fidelización. */
enum class SeccionCrm {
    DIRECTORIO,
    FRECUENTES,
    AVISOS
}

/**
 * Estado UI único del módulo CRM y Fidelización (R8 Verdad Vigente).
 */
data class ClientesUiState(
    val seccionActiva: SeccionCrm = SeccionCrm.DIRECTORIO,
    val clientes: List<ClienteFarmacia> = emptyList(),
    val totalClientesServidor: Int = 0,
    val cargando: Boolean = true,
    val filtroTexto: String = "",
    /** Filtro por tipo de documento: "TODOS", "DNI" o "RUC". */
    val filtroTipoDocumento: String = "TODOS",
    val clienteSeleccionado: ClienteFarmacia? = null,
    val historialVentas: List<Venta> = emptyList(),
    val cargandoHistorial: Boolean = false,
    /** Ventas reales recientes de la sede (alimentan Clientes frecuentes). */
    val ventasRecientes: List<Venta> = emptyList(),
    /** «Por avisar hoy»: solo fiado vencido real de la sede. */
    val avisosHoy: List<AvisoHoy> = emptyList(),
    val cargandoAvisos: Boolean = false,
    val errorAvisos: String? = null,
    /** Avisos ya tocados en esta sesión (desaparecen de la cola del día). */
    val avisosCompletados: Set<String> = emptySet(),
    /** Reglas activas de acumulación y canje de puntos de la farmacia. */
    val fidelizacionConfig: FidelizacionConfig = FidelizacionConfig(),
    /** Diálogo para crear o editar datos de contacto de un cliente. */
    val mostrarFormularioCliente: Boolean = false,
    val clienteEnEdicion: ClienteFarmacia? = null,
    val guardandoCliente: Boolean = false,
    val errorFormularioCliente: String? = null,
    /** Diálogo para encender/ajustar las reglas de puntos. */
    val mostrarConfigPuntos: Boolean = false,
    val guardandoConfigPuntos: Boolean = false,
    val errorConfigPuntos: String? = null,
    val error: String? = null,
    val mensajeExito: String? = null
) {
    val clientesFiltrados: List<ClienteFarmacia>
        get() {
            val porTipo = if (filtroTipoDocumento == "TODOS") {
                clientes
            } else {
                clientes.filter { it.tipoDocumento.equals(filtroTipoDocumento, ignoreCase = true) }
            }
            if (filtroTexto.isBlank()) return porTipo
            val q = filtroTexto.trim().uppercase()
            return porTipo.filter {
                it.nombre.uppercase().contains(q) ||
                    it.numeroDocumento.contains(q) ||
                    it.telefono.contains(q) ||
                    it.direccion.uppercase().contains(q)
            }
        }

    /** Avisos del día todavía sin tocar, enriqueciendo teléfono desde el directorio vivo. */
    val avisosVisibles: List<AvisoHoy>
        get() {
            val telPorDoc = clientes
                .filter { it.telefono.isNotBlank() }
                .associateBy { it.numeroDocumento.filter { c -> c.isDigit() } }
            return avisosHoy
                .filterNot { it.id in avisosCompletados }
                .map { aviso ->
                    if (aviso.telefono.length >= 9) aviso
                    else {
                        val doc = aviso.documento.filter { it.isDigit() }
                        val telVivo = telPorDoc[doc]?.telefono.orEmpty()
                        if (telVivo.isBlank()) aviso
                        else aviso.copy(
                            telefono = com.app.administradorfarmadon.clientes.ui.componentes.normalizarTelefonoWhatsApp(telVivo)
                        )
                    }
                }
        }

    /** Ranking real de clientes frecuentes con producto habitual. */
    val clientesFrecuentes: List<ClienteFrecuenteResumen>
        get() = ClientesFrecuentesCalculadora.calcular(clientes, ventasRecientes)

    /** Cuántos clientes hay de cada tipo de documento (para los contadores). */
    val conteoPorTipo: Map<String, Int>
        get() = clientes.groupingBy { it.tipoDocumento.trim().uppercase() }.eachCount()

    val clientesConWhatsApp: Int
        get() = clientes.count { it.telefono.filter { c -> c.isDigit() }.length >= 9 }

    val clientesConPuntos: Int
        get() = clientes.count { it.puntos > 0L }

    val totalComprasCliente: Double
        get() = kotlin.math.round(
            historialVentas.filter { it.estado != Venta.ESTADO_DEVOLUCION_TOTAL && it.estado != Venta.ESTADO_ANULADA }
                .sumOf { v ->
                    if (v.estado == Venta.ESTADO_DEVOLUCION_PARCIAL) (v.total - v.totalDevuelto).coerceAtLeast(0.0)
                    else v.total
                } * 100.0
        ) / 100.0

    val totalOperacionesCliente: Int
        get() = historialVentas.count { it.estado != Venta.ESTADO_ANULADA }

    val ticketPromedioCliente: Double
        get() = if (totalOperacionesCliente > 0 && totalComprasCliente > 0.0) {
            kotlin.math.round((totalComprasCliente / totalOperacionesCliente) * 100.0) / 100.0
        } else 0.0
}
