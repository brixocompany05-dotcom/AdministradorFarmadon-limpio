package com.app.administradorfarmadon.ventas.nuevaventa.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.compartido.escaneo.MotivoEscaneoPos
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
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
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.IngredienteActivoPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.ResultadoEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.AlertaDuplicidadTerapeuticaPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DetectorDuplicidadTerapeuticaPos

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
 * Aviso flotante del escaneo en mostrador.
 *
 * No bloquea ni interrumpe el siguiente escaneo: el cajero puede seguir
 * pasando productos mientras el aviso se retira solo.
 *
 * @param motivo Hecho comprobado del escaneo (nunca un error genérico).
 * @param nombreProducto Nombre del producto cuando se pudo resolver.
 * @param codigo Código escaneado.
 * @param timestamp Momento del aviso: un escaneo nuevo reemplaza al anterior.
 */
data class AvisoEscaneoPos(
    val motivo: MotivoEscaneoPos,
    val nombreProducto: String = "",
    val codigo: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Estado del panel de equivalentes y genéricos para un medicamento del buscador o del carrito.
 *
 * @param origen Producto cuya fórmula clínica se consulta.
 * @param itemCarritoAReemplazar Si viene del carrito, al elegir un equivalente reemplaza
 * este ítem conservando la cantidad deseada; si es null (buscador), agrega el sustituto.
 */
data class EstadoPanelEquivalentesPos(
    val origen: MoldeProductos,
    val itemCarritoAReemplazar: ItemVenta? = null,
    val cargando: Boolean = true,
    val resultado: ResultadoEquivalentesPos? = null,
    val error: String? = null
)

/**
 * Estado UI completo para Nueva Venta / POS (R1/R3/R8/R10/R14).
 * Define exclusivamente la representación visual y contratos de validación de la pantalla.
 */
data class NuevaVentaUiState(
    val carrito: List<ItemVenta> = emptyList(),
    val mapaDisponibilidad: Map<String, DisponibilidadItemCarrito> = emptyMap(),
    val presentacionesPorProducto: Map<String, List<PresentacionProducto>> = emptyMap(),
    /** Lotes vendibles vivos por producto (orden FEFO): alimentan el selector de lote del carrito. */
    val lotesPorProducto: Map<String, List<LoteProducto>> = emptyMap(),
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
    /**
     * Aviso flotante del último escaneo (sin stock, vencido o no encontrado).
     * Es informativo: no bloquea la pantalla ni corta el siguiente escaneo.
     */
    val avisoEscaneo: AvisoEscaneoPos? = null,
    val itemEliminadoParaDeshacer: ItemVenta? = null,
    val tokenDeshacerItem: Long = 0L,
    // Foto del carrito antes de Vaciar, para deshacer con un toque (R33).
    val carritoVaciadoParaDeshacer: List<ItemVenta>? = null,
    val descuentoVaciadoParaDeshacer: Double = 0.0,
    val clienteVaciadoParaDeshacer: ClienteDeVenta? = null,
    val lineasPagoVaciadoParaDeshacer: List<PagoVenta>? = null,
    val tokenDeshacerVaciar: Long = 0L,
    val cliente: ClienteDeVenta = ClienteDeVenta(),
    val directorioClientes: List<ClienteFarmacia> = emptyList(),
    val fidelizacionConfig: com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig =
        com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig(),
    val canjearPuntosActivos: Boolean = false,
    // Cuenta corriente (fiado) del cliente en esta sede: solo se carga y se
    // muestra si el dueño activó el módulo en Configuración (posConfig.fiado).
    val cuentaSaldoCentimos: Long = 0L,
    val cuentaLimiteCentimos: Long = 0L,
    val cuentaPermiteFiado: Boolean = false,
    val cuentaPlazoDias: Int = 15,
    val cuentaProximoVencimientoMs: Long = 0L,
    val cuentaCargando: Boolean = false,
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
    val registrandoFaltanteKey: String? = null,
    val panelEquivalentes: EstadoPanelEquivalentesPos? = null,
    val formulasClinicasPorProducto: Map<String, String> = emptyMap(),
    val ingredientesPorProducto: Map<String, List<IngredienteActivoPos>> = emptyMap(),
    // Estado de Caja y Métodos
    val estadoCaja: EstadoCaja = EstadoCaja(),
    val metodosPagoDisponibles: List<InstanciaPago> = emptyList(),
    val lineasPago: List<PagoVenta> = emptyList(),
    /**
     * Pulso del día (informativo): comprobantes de hoy y su neto real
     * (total − devuelto prorrateado − anuladas). Lo alimenta la escucha
     * en vivo de Ventas del Día; falso hasta que llegue el primer dato.
     */
    val pulsoDiaTickets: Int = 0,
    val pulsoDiaNeto: Double = 0.0,
    val pulsoDiaListo: Boolean = false,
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
    // Apertura In-Situ de Turno de Caja (R25, R29)
    val mostrarDialogoApertura: Boolean = false,
    val abriendoCaja: Boolean = false,
    val errorAperturaCaja: String? = null,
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
            val base = kotlin.math.round((subtotal - descuentoTotalAplicado).coerceAtLeast(0.0) * 100.0) / 100.0
            val aplica = posConfig.caja.redondearEfectivo && tieneEfectivo
            return RedondeoPos.calcular(base, aplica)
        }

    /** Cliente en directorio correspondiente al cliente actual en venta (solo si es real). */
    val clienteFidelizacionActual: ClienteFarmacia?
        get() {
            if (!cliente.esReal) return null
            val doc = cliente.numeroDocumento.filter { it.isDigit() }
                .ifBlank { cliente.clienteId.filter { it.isDigit() } }
            if (doc.isBlank()) return null
            return directorioClientes.firstOrNull {
                it.numeroDocumento.filter { c -> c.isDigit() } == doc
            }
        }

    val puntosClienteActual: Long
        get() = clienteFidelizacionActual?.puntos ?: 0L

    val resumenCanjePuntos: com.app.administradorfarmadon.clientes.logica.ResultadoCanjePuntos
        get() {
            if (!fidelizacionConfig.activo || !cliente.esReal) {
                return com.app.administradorfarmadon.clientes.logica.ResultadoCanjePuntos()
            }
            val montoTrasManual = kotlin.math.round((subtotal - descuento).coerceAtLeast(0.0) * 100.0) / 100.0
            return com.app.administradorfarmadon.clientes.logica.FidelizacionReglas.calcularCanjeDisponible(
                puntosCliente = puntosClienteActual,
                montoTrasDescuentoManual = montoTrasManual,
                config = fidelizacionConfig
            )
        }

    val puntosACanjear: Long
        get() = if (canjearPuntosActivos && resumenCanjePuntos.esElegible) resumenCanjePuntos.puntosAUsar else 0L

    val descuentoPorPuntos: Double
        get() = if (canjearPuntosActivos && resumenCanjePuntos.esElegible) resumenCanjePuntos.descuentoMonto else 0.0

    val descuentoTotalAplicado: Double
        get() = kotlin.math.round((descuento + descuentoPorPuntos) * 100.0) / 100.0

    val puntosAGanarEstaVenta: Long
        get() = if (fidelizacionConfig.activo && cliente.esReal) {
            com.app.administradorfarmadon.clientes.logica.FidelizacionReglas.calcularPuntosGanados(total, fidelizacionConfig)
        } else 0L

    val total: Double
        get() = calculoRedondeo.totalRedondeado

    val redondeo: Double
        get() = calculoRedondeo.ajuste

    val totalItems: Int
        get() = carrito.sumOf { it.cantidad }

    /**
     * Alertas clínicas derivadas cuando dos o más productos distintos del carrito
     * comparten el mismo principio activo (SSOT derivado puro).
     */
    val alertasDuplicidadTerapeutica: List<AlertaDuplicidadTerapeuticaPos>
        get() = DetectorDuplicidadTerapeuticaPos.detectar(
            carrito = carrito,
            ingredientesPorProducto = ingredientesPorProducto
        )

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

    val montoFaltante: Double
        get() = kotlin.math.round((total - sumaPagos).coerceAtLeast(0.0) * 100.0) / 100.0

    val todosMetodosActivos: Boolean
        get() = lineasPago.all { linea ->
            // El fiado no es una instancia de métodos de pago: manda el
            // interruptor maestro de la sede (PosFiadoConfig.activo).
            if (linea.tipoId == com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato.TIPO_PAGO) {
                posConfig.fiado.activo
            } else {
                metodosPagoDisponibles.any { inst ->
                    (linea.instanciaId.isNotBlank() && inst.id == linea.instanciaId) ||
                            (linea.instanciaId.isBlank() && inst.tipoId == linea.tipoId)
                }
            }
        }

    /** Monto de esta venta que iría a la cuenta corriente, en céntimos. */
    val montoFiadoCarritoCentimos: Long
        get() = com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
            .centimosDesdeMonto(
                lineasPago.filter {
                    it.tipoId == com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato.TIPO_PAGO
                }.sumOf { it.monto }
            )

    /** Disponible para fiar ahora (saldo + fx), en céntimos. Long.MAX_VALUE = sin tope. */
    val cuentaDisponibleCentimos: Long
        get() = com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas.disponibleTrasCargo(
            cuenta = com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente(
                permiteFiado = cuentaPermiteFiado,
                limiteCentimos = cuentaLimiteCentimos,
                saldoCentimos = cuentaSaldoCentimos
            ),
            montoCargoCentimos = montoFiadoCarritoCentimos
        )

    /** La operación intenta fiar por encima del límite del cliente. */
    val fiadoExcedeLimite: Boolean
        get() = montoFiadoCarritoCentimos > 0L &&
            cuentaLimiteCentimos > 0L &&
            cuentaSaldoCentimos + montoFiadoCarritoCentimos > cuentaLimiteCentimos

    /** ¿La deuda actual del cliente ya venció y sigue pendiente? */
    val cuentaVencida: Boolean
        get() = com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas.estaVencida(
            cuenta = com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente(
                permiteFiado = cuentaPermiteFiado,
                limiteCentimos = cuentaLimiteCentimos,
                plazoDias = cuentaPlazoDias,
                saldoCentimos = cuentaSaldoCentimos,
                proximoVencimientoMs = cuentaProximoVencimientoMs
            ),
            ahoraMs = System.currentTimeMillis()
        )

    /** Mora bloqueante: la sede lo exige y la deuda está vencida. */
    val fiadoBloqueadoPorVencida: Boolean
        get() = posConfig.fiado.bloquearSiVencida && cuentaVencida

    /** ¿El fiado puede ofrecerse a este cliente en esta sede? (regla única de visibilidad) */
    val fiadoOfrecible: Boolean
        get() = posConfig.fiado.activo && cliente.esReal && cuentaPermiteFiado && !fiadoBloqueadoPorVencida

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
                descuentoInvalido ||
                descuentoExcedeTope ||
                sumaPagos < total - 0.009 ||
                hayExcesoNoEfectivo ||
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
