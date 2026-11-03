package com.app.administradorfarmadon.ventas.nuevaventa.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.logica.RedondeoPos
import com.app.administradorfarmadon.ventas.compartido.logica.ResultadoRedondeo
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ChecklistAperturaSede
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida

sealed interface ResultadoDocUi {
    data class Encontrado(
        val tipo: String,
        val numero: String,
        val nombreCompleto: String,
        val direccion: String = "",
        val esDeDirectorio: Boolean = false
    ) : ResultadoDocUi

    data class Error(
        val tipo: String,
        val numero: String,
        val mensaje: String
    ) : ResultadoDocUi
}

data class SugerenciaPresentacion(
    val presentacionId: String,
    val nombre: String,
    val precioVenta: Double,
    val stockDisponible: Int
)

sealed interface DisponibilidadItemCarrito {
    data class Disponible(
        val stockDisponible: Int = Int.MAX_VALUE
    ) : DisponibilidadItemCarrito

    data class PresentacionAgotada(
        val sugerencias: List<SugerenciaPresentacion> = emptyList()
    ) : DisponibilidadItemCarrito

    data class ProductoAgotado(
        val motivo: String = ""
    ) : DisponibilidadItemCarrito
}

/**
 * Origen del evento de alerta sobre el producto (Buscador o Carrito)
 * para evitar contaminación visual cruzada entre ambos paneles (R1/R3).
 */
enum class OrigenAlertaProducto {
    BUSCADOR,
    CARRITO
}

/**
 * Alerta contextual flotante anclada al ítem específico del producto (búsqueda o carrito).
 * En lugar de banners globales en el tope de la pantalla, cada aviso nace directamente de su producto
 * y respeta el panel desde donde se interactuó (Buscador vs Carrito).
 */
data class AlertaItemProducto(
    val productoId: String,
    val presentacionId: String,
    val mensaje: String,
    val origen: OrigenAlertaProducto,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Estado UI completo para Nueva Venta / POS (R1/R3/R8/R10/R14).
 * Define exclusivamente la representación visual y contratos de validación de la pantalla.
 */
data class NuevaVentaUiState(
    val carrito: List<ItemVenta> = emptyList(),
    val mapaDisponibilidad: Map<String, DisponibilidadItemCarrito> = emptyMap(),
    val presentacionesPorProducto: Map<String, List<PresentacionProducto>> = emptyMap(),
    val isOnline: Boolean = NetworkHealthMonitor.isOnline(),
    /**
     * Código ISO de la moneda de la farmacia (PEN, USD, ...). Gobierna los
     * billetes rápidos del cobro en efectivo; nunca se escriben montos a mano
     * en la pantalla (R12/F3). Si la sesión aún no trae moneda, se usa la del
     * país y, como último recurso legado, PEN.
     */
    val monedaCodigo: String = runCatching {
        SessionManager.monedaCodigo.ifBlank {
            CatalogoPaises.monedaDe(SessionManager.paisIso).first.ifBlank { "PEN" }
        }
    }.getOrDefault("PEN"),
    /**
     * Tres verdades distintas: conectividad ≠ velocidad ≠ resultado.
     * Lenta = hay conexión pero tarda (los paneles NO se ocultan, la venta
     * sigue con su idempotencia para no duplicar). Solo desconectado
     * bloquea, y solo con evidencia real (el monitor nace DESCONECTADO y
     * valida con sondas; al volver, exige red validada antes de habilitar).
     */
    val conexionLenta: Boolean = false,
    val alertaItemProducto: AlertaItemProducto? = null,
    val itemEliminadoParaDeshacer: ItemVenta? = null,
    val tokenDeshacerItem: Long = 0L,
    val cliente: ClienteDeVenta = ClienteDeVenta(),
    val directorioClientes: List<ClienteFarmacia> = emptyList(),
    val descuento: Double = 0.0,
    // Puerta Única: Checklist de Apertura de Sede (R1/R3/R8/R12)
    val checklist: ChecklistAperturaSede = ChecklistAperturaSede(),
    val checklistCargado: Boolean = false,
    // Reglas de Venta y Caja POS (por sede)
    val posConfig: PosConfig = PosConfig(),
    val mostrarDialogoDescuento: Boolean = false,
    // Facturación Electrónica SUNAT (FASE F2)
    val emisorCompleto: Boolean = false,
    // Búsqueda y Resultados
    val busquedaTexto: String = "",
    val buscando: Boolean = false,
    val resultadosBusqueda: List<MoldeProductos> = emptyList(),
    // Si hay más coincidencias que las mostradas, se avisa en vez de ocultarlas en silencio.
    val busquedaTruncada: Boolean = false,
    // R3: la búsqueda terminó y no hubo nada: se muestra "Sin resultados para 'X'".
    val busquedaSinResultados: Boolean = false,
    // Estado de Caja y Métodos
    val estadoCaja: EstadoCaja = EstadoCaja(),
    val metodosPagoDisponibles: List<InstanciaPago> = emptyList(),
    val lineasPago: List<PagoVenta> = emptyList(),
    // Ventas Suspendidas
    val ventasSuspendidas: List<VentaSuspendida> = emptyList(),
    val mostrarSheetSuspendidas: Boolean = false,
    /** Pausa que originó el carrito actual (para confirmar su consumo al abrir la app). */
    val pausaOrigenId: String = "",
    val ventaPendienteReanudacion: VentaSuspendida? = null,
    val suspendiendoVenta: Boolean = false,
    val reanudandoVentaId: String? = null,
    val descartandoVentaId: String? = null,
    // R3: eliminar una pausa pide confirmación (es destructivo sin deshacer).
    val confirmarEliminarSuspendidaId: String? = null,
    val vaciandoCarrito: Boolean = false,
    // Diálogo y Flujo de Cobro
    val mostrarOverlayCobro: Boolean = false,
    val procesandoCobro: Boolean = false,
    val ventaExitosa: Venta? = null,
    val idempotenciaIdActual: String = "",
    val ventaEnDuda: Boolean = false,
    /** Hay una consulta o descarte de la venta en duda en curso (evita doble toque). */
    val consultandoVentaEnDuda: Boolean = false,
    // Boleta Bluetooth (decisión del dueño: nada de PDF).
    // La venta ya quedó guardada: esto solo dice la verdad del papel.
    // Sin impresora o con fallo, la venta NO se bloquea ni se pierde.
    val tieneImpresora: Boolean = false,
    val impresoraNombre: String = "",
    val bluetoothApagado: Boolean = false,
    val imprimiendoTicket: Boolean = false,
    val mensajeImpresion: String? = null,
    val errorImpresion: String? = null,
    // Consulta DNI/RUC
    val consultandoDoc: Boolean = false,
    val resultadoConsultaDoc: ResultadoDocUi? = null,
    // Notificaciones
    val error: String? = null,
    // Aviso aislado: no se pudieron LEER las reglas de la sede (red/permiso). Distinto
    // del error de cobro: aquí SÍ aplica REINTENTAR (reanudar la lectura), no re-cobrar.
    val errorLecturaPos: String? = null,
    /** Aviso no bloqueante del vigía de stock/precio; tiene reintento propio (R8). */
    val errorFrescura: String? = null,
    // Escuchas vivas caídas: cada una tiene su propio aviso (R8/R19).
    val errorCaja: String? = null,
    val cajaConsultada: Boolean = false,
    val cajaLecturaVigente: Boolean = false,
    val errorMetodosPago: String? = null,
    val metodosPagoLecturaVigente: Boolean = false,
    val errorSuspendidas: String? = null,
    val errorClientes: String? = null,
    val errorEmisor: String? = null,
    val mensajeExito: String? = null
) {
    /**
     * Pausas que la cajera puede reanudar ahora. Se excluye la pausa que ya
     * originó el carrito actual: sus productos ya están cargados y volver a
     * reanudarla los duplicaría (R9/R26). Es una proyección calculada desde
     * [ventasSuspendidas] y [pausaOrigenId], no una copia paralela del estado.
     */
    val ventasSuspendidasVisibles: List<VentaSuspendida>
        get() = if (pausaOrigenId.isBlank()) {
            ventasSuspendidas
        } else {
            ventasSuspendidas.filterNot { it.id == pausaOrigenId }
        }

    val subtotal: Double
        get() = kotlin.math.round(carrito.sumOf { it.precioUnitario * it.cantidad } * 100.0) / 100.0

    /**
     * Determina si la venta actual contiene efectivo (directo o mixto con línea efectivo).
     * Si todavía no hay líneas agregadas (carrito o inicio de cobro), se asume efectivo por defecto
     * para reflejar el redondeo comercial habitual de la sede.
     */
    val tieneEfectivo: Boolean
        get() = if (lineasPago.isNotEmpty()) {
            lineasPago.any { it.tipoId == "EFECTIVO" }
        } else {
            true
        }

    val calculoRedondeo: ResultadoRedondeo
        get() {
            val base = kotlin.math.round((subtotal - descuento).coerceAtLeast(0.0) * 100.0) / 100.0
            val aplica = posConfig.caja.redondearEfectivo && tieneEfectivo
            return RedondeoPos.calcular(base, aplica)
        }

    val total: Double
        get() = calculoRedondeo.totalRedondeado

    val redondeo: Double
        get() = calculoRedondeo.ajuste

    val totalItems: Int
        get() = carrito.sumOf { it.cantidad }

    val requiereReceta: Boolean
        get() = carrito.any { it.requiereReceta }

    /** Receta por producto: cada línea que la pide debe quedar marcada en su fila. */
    val recetaRequeridos: Int
        get() = carrito.count { it.requiereReceta }

    val recetaVerificados: Int
        get() = carrito.count { it.requiereReceta && it.recetaVerificada }

    val recetaTodoVerificado: Boolean
        get() = carrito.none { it.requiereReceta && !it.recetaVerificada }

    val cajaAbierta: Boolean
        get() = estadoCaja.estado == CajaSesion.ESTADO_ABIERTA

    val sumaPagos: Double
        get() = kotlin.math.round(lineasPago.sumOf { it.monto } * 100.0) / 100.0

    val pagosEfectivo: Double
        get() = kotlin.math.round(lineasPago.filter { it.tipoId == "EFECTIVO" }
            .sumOf { it.monto } * 100.0) / 100.0

    val pagosNoEfectivo: Double
        get() = kotlin.math.round(lineasPago.filter { it.tipoId != "EFECTIVO" }
            .sumOf { it.monto } * 100.0) / 100.0

    val excesoNoEfectivo: Double
        get() = kotlin.math.round((pagosNoEfectivo - total).coerceAtLeast(0.0) * 100.0) / 100.0

    val hayExcesoNoEfectivo: Boolean
        get() = excesoNoEfectivo > 0.009

    val vuelto: Double
        get() = if (hayExcesoNoEfectivo) 0.0 else kotlin.math.round(
            (sumaPagos - total).coerceAtLeast(
                0.0
            ) * 100.0
        ) / 100.0

    val excedeVueltoMax: Boolean
        get() = posConfig.estaVigente && vuelto > (posConfig.caja.vueltoMax + 0.009)

    val montoFaltante: Double
        get() = kotlin.math.round((total - sumaPagos).coerceAtLeast(0.0) * 100.0) / 100.0

    val todosMetodosActivos: Boolean
        get() = lineasPago.all { linea ->
            metodosPagoDisponibles.any { inst ->
                (linea.instanciaId.isNotBlank() && inst.id == linea.instanciaId) ||
                        (linea.instanciaId.isBlank() && inst.tipoId == linea.tipoId)
            }
        }

    val hayItemsAgotados: Boolean
        get() = mapaDisponibilidad.values.any {
            it is DisponibilidadItemCarrito.PresentacionAgotada || it is DisponibilidadItemCarrito.ProductoAgotado
        }

    val hayProblemasDisponibilidad: Boolean
        get() = hayItemsAgotados

    /** Porcentaje real del descuento sobre el subtotal vivo (0 si no hay subtotal). */
    val descuentoPct: Double
        get() = if (subtotal > 0.0) (descuento / subtotal) * 100.0 else 0.0

    /** El descuento quedó igual o mayor al subtotal tras cambiar el carrito: venta en S/0, prohibido. */
    val descuentoInvalido: Boolean
        get() = descuento > 0.0 && subtotal > 0.0 && descuento >= subtotal - 0.0001

    /** El descuento superó el tope de la sede tras cambiar el carrito o los topes. */
    val descuentoExcedeTope: Boolean
        get() = descuento > 0.0 && subtotal > 0.0 && posConfig.excedeLimitesDescuento(
            descuentoPct,
            descuento
        )

    /** Valida los requisitos de negocio y turno para cobrar (R11: Firebase decide la conectividad). */
    val puedeCobrar: Boolean
        get() {
            if (!checklist.todoListo ||
                !ReglaBloqueoTurnoCaja.esOperativo(estadoCaja) ||
                !cajaConsultada ||
                !cajaLecturaVigente ||
                !metodosPagoLecturaVigente ||
                carrito.isEmpty() ||
                !recetaTodoVerificado ||
                descuentoInvalido ||
                descuentoExcedeTope ||
                sumaPagos < total - 0.009 ||
                hayExcesoNoEfectivo ||
                excedeVueltoMax ||
                lineasPago.isEmpty() ||
                !todosMetodosActivos ||
                hayProblemasDisponibilidad
            ) return false
            val tipoCli = cliente.tipoDocumento.trim().uppercase()
            val paisCobro = try {
                com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso.trim().uppercase()
            } catch (_: Exception) { "" }
            val docLimpio = try {
                com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
                    .normalizarDocumento(paisCobro, cliente.numeroDocumento).trim()
            } catch (_: Exception) { cliente.numeroDocumento.trim() }
            if (docLimpio.isNotBlank() && tipoCli != "NINGUNO" &&
                !com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig
                    .validaFormatoDocumento(tipoCli, docLimpio, paisCobro)
            ) return false
            if (tipoCli == "RUC" && docLimpio.length == 11 &&
                com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esPeru(paisCobro) &&
                !com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig.esRucValido(docLimpio)
            ) return false
            val faltaDoc = try {
                cliente.esConsumidorFinal && posConfig.documento.exigeDocumento(total, paisCobro)
            } catch (_: Exception) { false }
            if (faltaDoc) return false
            return true
        }
}
