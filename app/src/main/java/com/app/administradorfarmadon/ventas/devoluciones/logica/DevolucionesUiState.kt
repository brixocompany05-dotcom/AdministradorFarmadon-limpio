package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.logica.estadoOperativo
import com.app.administradorfarmadon.ventas.compartido.modelo.*
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ConstructorCambio

/**
 * Estado UI de Devoluciones y Notas de Crédito (R1/R3/R8).
 * Cumple con R6: separación explícita del estado de presentación frente a la lógica del ViewModel.
 */
data class DevolucionesUiState(
    val posConfig: PosConfig = PosConfig(),
    val busquedaTexto: String = "",
    val buscando: Boolean = false,
    val resultadosBusqueda: List<Venta> = emptyList(),
    val diaSeleccionado: String = "",
    val ventasDelDia: List<Venta> = emptyList(),
    val ventaSeleccionada: Venta? = null,
    // Llave: "${item.productoId}_${item.presentacionId}" -> cantidad a devolver
    val itemsSeleccionados: Map<String, Int> = emptyMap(),
    // Llave idéntica -> condición física OBLIGATORIA (CondicionDevolucion.*).
    val condicionesPorItem: Map<String, String> = emptyMap(),
    val motivo: String = "",
    val metodosPagoDisponibles: List<InstanciaPago> = emptyList(),
    val instanciaReembolsoId: String = "",
    val estadoCaja: EstadoCaja = EstadoCaja(),
    // Mientras no llega el primer estado vivo no se afirma ni abierta ni cerrada.
    val cajaCargando: Boolean = true,
    val procesandoDevolucion: Boolean = false,
    val idempotenciaIdActual: String = "",
    // Hoja de revisión previa: nada se ejecuta sin pasar por ella.
    val mostrarRevisionFinal: Boolean = false,
    // ── Acto de cambio (NC + venta nueva vinculadas) ──
    val busquedaCambio: String = "",
    val buscandoCambio: Boolean = false,
    val resultadosCambio: List<MoldeProductos> = emptyList(),
    val busquedaCambioTruncada: Boolean = false,
    val presentacionesExpandidas: Set<String> = emptySet(),
    val itemsNuevos: List<ItemCambioNuevo> = emptyList(),
    val metodoNuevoId: String = "",
    val idemCambioActual: String = "",
    val procesandoCambio: Boolean = false,
    val cambioPendiente: CambioPendienteUi? = null,
    val cambiosPendientesServidor: List<DevolucionVenta> = emptyList(),
    val confirmandoDescarte: Boolean = false,
    val avisoImpresion: String? = null,
    val error: String? = null,
    // Aviso aislado de LECTURA (no se pudieron leer reglas/métodos/cambios pendientes).
    // Distinto del error de operación: aquí SÍ aplica REINTENTAR (reanuda la lectura).
    // Un error de operación (devolución fallida) NO lleva REINTENTAR genérico: reconectar
    // no vuelve a registrarla, así que ofrecerlo vestiría el fallo (F6).
    val errorLectura: String? = null,
    val mensajeExito: String? = null
) {
    val cajaAbierta: Boolean
        get() = estadoCaja.estado == CajaSesion.ESTADO_ABIERTA

    val totalItemsADevolver: Int
        get() = itemsSeleccionados.values.sum()

    val montoBrutoDevolucion: Double
        get() {
            val v = ventaSeleccionada ?: return 0.0
            val suma = v.items.sumOf { item ->
                val cant = itemsSeleccionados["${item.productoId}_${item.presentacionId}"] ?: 0
                item.precioUnitario * cant
            }
            return kotlin.math.round(suma * 100.0) / 100.0
        }

    val factorDescuento: Double
        get() {
            val v = ventaSeleccionada ?: return 1.0
            return if (v.subtotal > 0.0) (v.total / v.subtotal) else 1.0
        }

    val montoReembolsoCalculado: Double
        get() {
            val v = ventaSeleccionada ?: return 0.0
            val factor = factorDescuento
            val sumaReembolsos = v.items.sumOf { item ->
                val cant = itemsSeleccionados["${item.productoId}_${item.presentacionId}"] ?: 0
                if (cant > 0) {
                    val montoBrutoItem = item.precioUnitario * cant
                    kotlin.math.round(montoBrutoItem * factor * 100.0) / 100.0
                } else 0.0
            }
            return kotlin.math.round(sumaReembolsos * 100.0) / 100.0
        }
    val metodosReembolsoDisponibles: List<InstanciaPago>
        get() = metodosPagoDisponibles.filter { it.activa && it.tipoId != "TARJETA_POS" }

    val instanciaReembolsoSeleccionada: InstanciaPago?
        get() = metodosReembolsoDisponibles.firstOrNull { it.id == instanciaReembolsoId }

    val efectivoInsuficienteEnCaja: Boolean
        get() = (instanciaReembolsoSeleccionada?.tipoId == "EFECTIVO") &&
            (montoReembolsoCalculado > estadoCaja.efectivoEsperado + 0.009)

    /**
     * La venta nació en otro turno o la cobró otro cajero: el reembolso sale
     * del turno actual y queda registrado con su origen para que el arqueo cuadre.
     */
    val esDevolucionOtroTurno: Boolean
        get() {
            val v = ventaSeleccionada ?: return false
            if (v.cajaSesionId.isNotBlank() && v.cajaSesionId != estadoCaja.sesionId) return true
            val miId = SessionManager.idCajera.trim()
            return v.cajeroId.isNotBlank() && miId.isNotBlank() && v.cajeroId != miId
        }

    val textoOrigenDevolucion: String
        get() {
            val v = ventaSeleccionada ?: return ""
            if (!esDevolucionOtroTurno) return ""
            val quien = v.cajeroNombre.ifBlank { "otro cajero" }.trim()
            return "Esta venta ${v.numeroCompleto} la cobró $quien en otro turno. El reembolso saldrá de tu turno actual y quedará registrado con ese origen."
        }

    val plazoDiasDevolucion: Int
        get() = posConfig.devolucion.plazoDias

    val plazoValido: Boolean
        get() = ventaSeleccionada?.let { ReglaPlazoDevolucion.evaluar(it, plazoDiasDevolucion).dentroDePlazo } ?: true

    val puedeRegistrarDevolucion: Boolean
        get() = estadoCaja.estadoOperativo == EstadoOperativoTurno.OPERATIVO &&
            ventaSeleccionada != null &&
            plazoValido &&
            totalItemsADevolver > 0 &&
            condicionesCompletas &&
            motivoValido &&
            instanciaReembolsoSeleccionada != null &&
            !efectivoInsuficienteEnCaja &&
            !procesandoDevolucion &&
            !procesandoCambio

    /** Sin condición marcada en cada línea no se confirma: lo malo no vuelve por descuido. */
    val condicionesCompletas: Boolean
        get() = itemsSeleccionados.keys.isNotEmpty() &&
            itemsSeleccionados.keys.all { clave ->
                CondicionDevolucion.esValida(condicionesPorItem[clave].orEmpty())
            }

    val motivoValido: Boolean
        get() = CatalogoMotivosCaja.esMotivoDevolucionValido(motivo)

    // ── Pata 2 del cambio: lo nuevo se vende a precio lleno de HOY ──

    val totalNuevos: Double
        get() = kotlin.math.round(itemsNuevos.sumOf { it.subtotal } * 100.0) / 100.0

    val metodoNuevoSeleccionado: InstanciaPago?
        get() = metodosPagoDisponibles.firstOrNull { it.id == metodoNuevoId }
            ?: metodosPagoDisponibles.firstOrNull { it.tipoId == "EFECTIVO" }
            ?: metodosPagoDisponibles.firstOrNull()

    val recetaNuevosOk: Boolean
        get() = itemsNuevos.none { it.requiereReceta && !it.recetaVerificada }

    val netoCambio: NetoCambio
        get() = ConstructorCambio.calcularNeto(
            montoDevuelto = montoReembolsoCalculado,
            metodoDevuelto = instanciaReembolsoSeleccionada?.tipoId.orEmpty(),
            montoNuevo = totalNuevos,
            metodoNuevo = metodoNuevoSeleccionado?.tipoId.orEmpty()
        )

    val puedeConfirmarCambio: Boolean
        get() = estadoCaja.estadoOperativo == EstadoOperativoTurno.OPERATIVO &&
            ventaSeleccionada != null &&
            plazoValido &&
            totalItemsADevolver > 0 &&
            condicionesCompletas &&
            motivoValido &&
            itemsNuevos.isNotEmpty() &&
            recetaNuevosOk &&
            metodoNuevoSeleccionado != null &&
            instanciaReembolsoSeleccionada != null &&
            !efectivoInsuficienteEnCaja &&
            !procesandoCambio &&
            !procesandoDevolucion
}

/**
 * NC emitida cuya boleta nueva quedó pendiente (falla o app muerta entre
 * patas): guarda lo necesario para completar SOLO la pata 2 con el mismo ID.
 */
data class CambioPendienteUi(
    val devolucion: DevolucionVenta,
    val itemsNuevos: List<ItemCambioNuevo> = emptyList(),
    val cliente: ClienteDeVenta = ClienteDeVenta(),
    val idemVentaNueva: String = "",
    val confirmoReceta: Boolean = false,
    val errorVenta: String = ""
)
