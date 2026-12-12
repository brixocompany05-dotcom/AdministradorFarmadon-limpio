package com.app.administradorfarmadon.ventas.compartido.modelo

/**
 * MODELOS REALES DEL PUNTO DE VENTA (R3/R12: cero campos de relleno).
 *
 * Todo lo que ve el cajero nace de estos documentos en Firestore:
 *   - Venta            → sucursal/ventas/{id}          (comprobante con serie y correlativo)
 *   - CajaSesion       → sucursal/caja_sesiones/{id}   (turno abierto/cerrado)
 *   - EstadoCaja       → sucursal/caja_sesiones/actual (puntero atómico del turno vigente)
 *   - MovimientoCaja   → sucursal/caja_movimientos/{id}
 *   - VentaSuspendida  → sucursal/ventas_suspendidas/{id}
 *   - DevolucionVenta  → sucursal/devoluciones/{id}
 */

// ───────────────────────────── CLIENTE EN LA VENTA ─────────────────────────────

data class ClienteDeVenta(
    /** NINGUNO = Consumidor Final · DNI (8) → Boleta · RUC (11) → Factura */
    val tipoDocumento: String = "NINGUNO",
    val numeroDocumento: String = "",
    val nombre: String = "Consumidor Final",
    val direccion: String = "",
    /** Si el cliente ya existe en el directorio de la farmacia, queda enlazado. */
    val clienteId: String = ""
) {
    val esConsumidorFinal: Boolean get() = tipoDocumento == "NINGUNO"

    /** Genérico sin comprobante nominativo (incluye consumidor final). */
    val esGenerico: Boolean get() = esConsumidorFinal || esNombreGenerico(nombre)

    /** Tiene documento y nombre real: cuenta como cliente con comprobante nominativo. */
    val esReal: Boolean get() = !esConsumidorFinal && !esNombreGenerico(nombre)

    companion object {
        /** Nombres que cuentan como cliente genérico, en un solo lugar para todo el POS. */
        fun esNombreGenerico(nombre: String): Boolean {
            val n = nombre.trim()
            return n.isBlank() ||
                n.equals("Consumidor Final", ignoreCase = true) ||
                n.equals("Cliente General", ignoreCase = true)
        }
    }
}

// ───────────────────────────── ÍTEMS DE LA VENTA ─────────────────────────────

/** Qué lote físico salió y cuánto (unidades físicas). Trazabilidad pieza por pieza. */
data class LoteConsumido(
    val loteId: String = "",
    val loteNumero: String = "",
    val vencimiento: String = "",
    val cantidadFisica: Double = 0.0,
    val costoUnitarioReal: Double = 0.0
)

/**
 * Datos formales de la prescripción médica para medicamentos controlados / DIGEMID.
 * Nace de la interacción en el mostrador y se asienta en el Libro Oficial de Recetas (R25).
 */
data class DatosRecetaMedica(
    val numeroReceta: String = "",
    val fechaReceta: String = "",
    val medicoNombre: String = "",
    val medicoColegiatura: String = "",
    val esRetenida: Boolean = false,
    val pacienteNombre: String = "",
    val pacienteDocumento: String = "",
    val observaciones: String = ""
)

data class CambioMismoProductoItem(
    val cantidad: Int = 0,
    val fechaMs: Long = 0L,
    val motivo: String = ""
)

data class ItemVenta(
    val productoId: String = "",
    val nombreProducto: String = "",
    val empaque: String = "",
    val presentacionId: String = "",
    val presentacionNombre: String = "",
    /** Unidades vendidas de ESA presentación (siempre entero: 2 blíster, 1 caja…). */
    val cantidad: Int = 0,
    val precioUnitario: Double = 0.0,
    val subtotal: Double = 0.0,
    val requiereReceta: Boolean = false,
    /** La cajera marcó este producto como receta verificada en el mostrador. */
    val recetaVerificada: Boolean = false,
    /** Datos opcionales y formales de la receta para el Libro Oficial (DIGEMID). */
    val datosReceta: DatosRecetaMedica? = null,
    /** Trazabilidad de anaquel y lote sugerido por FEFO (FASE 11 H2). */
    val loteSugerido: String = "",
    val loteVencimientoSugerido: String = "",
    val ubicacionAnaquel: String = "",
    /** Lotes reales que se descontaron para esta línea (FEFO/prioridad del dueño). */
    val lotesConsumidos: List<LoteConsumido> = emptyList(),
    /** Cuántas unidades de esta línea ya regresaron por devolución. */
    val cantidadDevuelta: Int = 0,
    val costoTotalReal: Double = 0.0,
    /**
     * Unidades FÍSICAS de inventario que consume UNA unidad de esta presentación
     * (ej: caja sellada → 1.0; tableta suelta de caja x100 → 0.01). Se congela al
     * agregar al carrito para descontar en la misma unidad que el stock físico.
     * (Los números enteros viejos se leen como Double sin migrar.)
     */
    val unidadesPorPresentacion: Double = 1.0,
    /** Trazabilidad discreta de cambios 1 a 1 por el mismo producto (no altera total ni estado). */
    val cambiosMismoProducto: List<CambioMismoProductoItem> = emptyList()
) {
    val cantidadDevolvible: Int get() = (cantidad - cantidadDevuelta).coerceAtLeast(0)
}

// ───────────────────────────── PAGOS DE LA VENTA ─────────────────────────────

/** Una porción del cobro con un método concreto (pagos mixtos reales). */
data class PagoVenta(
    /** Tipo fijo: EFECTIVO, YAPE, PLIN, TRANSFERENCIA, TARJETA_POS, CHEQUE. */
    val tipoId: String = "",
    val instanciaId: String = "",
    val nombreMetodo: String = "",
    val monto: Double = 0.0,
    val numeroOperacion: String = ""
)

// ───────────────────────────── LA VENTA (COMPROBANTE) ─────────────────────────────

/**
 * Venta cerrada y cobrada. Documento único de verdad del comprobante.
 * Se escribe dentro de UNA transacción junto con stock, kardex y caja.
 */
data class Venta(
    val id: String = "",
    /** Número visible en el ticket: B001-000042 (boleta) o F001-000012 (factura). */
    val numeroCompleto: String = "",
    val tipoComprobante: String = "BOLETA", // BOLETA | FACTURA
    val serie: String = "B001",
    val correlativo: Long = 0L,
    val cliente: ClienteDeVenta = ClienteDeVenta(),
    val items: List<ItemVenta> = emptyList(),
    val totalItems: Int = 0,
    val subtotal: Double = 0.0,
    val descuento: Double = 0.0,
    val redondeo: Double = 0.0,
    val total: Double = 0.0,
    val pagos: List<PagoVenta> = emptyList(),
    val montoRecibido: Double = 0.0,
    val vuelto: Double = 0.0,
    val estado: String = ESTADO_COMPLETADA, // COMPLETADA | DEVOLUCION_PARCIAL | DEVOLUCION_TOTAL | ANULADA
    val cajaSesionId: String = "",
    val cajaId: String = "",
    val cajeroId: String = "",
    val cajeroNombre: String = "",
    /** ms corregidos por hora de servidor (consultables y ordenables sin depender del reloj local). */
    val fechaHoraMs: Long = 0L,
    /** "yyyy-MM-dd" para traer SOLO las ventas del día con un filtro simple. */
    val diaClave: String = "",
    // FASE 12: Contrato fiscal y trazabilidad de anulación
    val estadoFiscal: String = "PENDIENTE",
    val moduloOrigen: String = "POS",
    val anuladaPorId: String = "",
    val anuladaPorNombre: String = "",
    /** Rol de quien ejecutó la anulación. */
    val anuladaPorRol: String = "",
    val anulacionMotivo: String = "",
    val anuladaEnMs: Long = 0L,
    val numeroNotaCredito: String = "",
    val costoTotalReal: Double = 0.0,
    // Trazabilidad de devolución (origen POS)
    val devolucionMotivo: String = "",
    val devolucionPorId: String = "",
    val devolucionPorNombre: String = "",
    val devolucionEnMs: Long = 0L,
    val devolucionNumeroNotaCredito: String = "",
    val devolucionMetodoReembolso: String = "",
    // Vínculo de CAMBIO: NC que originó esta venta ("" = venta normal).
    val origenCambioId: String = "",
    val origenCambioNumero: String = "",
    // Vínculo de CORRECCIÓN: esta venta reemplaza a otra comprobante anulado
    // por corrección (id + número visible). Vacío = venta normal.
    val reemplazaAId: String = "",
    val reemplazaANumero: String = "",
    // Vínculo inverso: esta venta (anulada por corrección) fue reemplazada por
    // otra comprobante ya emitido. Vacío = anulada por otro motivo o vigente.
    val reemplazadaPorId: String = "",
    val reemplazadaPorNumero: String = "",
    // Rastro de receta verificada en mostrador (quién la pidió y cuándo)
    val recetaVerificada: Boolean = false,
    val recetaVerificadaPor: String = "",
    val recetaVerificadaEnMs: Long = 0L,
    val sincronizadoServidorEnMs: Long = 0L,
    /**
     * Moneda CONGELADA al cobrar (verdad multi-cliente): símbolo y código
     * vigentes de la farmacia en ese instante. El papel y la pantalla usan
     * ESTO, jamás el símbolo de la sesión actual (que pudo cambiar).
     * Vacío en documentos viejos = "S/"/"PEN" por compatibilidad.
     */
    val monedaSimbolo: String = "",
    val monedaCodigo: String = "",
    /**
     * Configuración fiscal nacional APLICADA a la venta (grupo fiscal).
     * Congelada al cobrar desde la ficha PUBLICADA vigente (paisVersion).
     * paisVersion = 0 → legado pre-ficha (reglas Perú explícitas por compatibilidad).
     * La venta histórica nunca se reinterpreta: facturación, reportes, NC y
     * devoluciones usan ESTO, jamás la ficha viva actual.
     */
    val paisIso: String = "",
    val paisVersion: Long = 0L,
    val impuestoCodigo: String = "",
    val impuestoTasa: Double = -1.0,
    val impuestoIncluido: Boolean = true,
    /** Trazabilidad congelada del programa de puntos en esta venta. */
    val puntosGanados: Long = 0L,
    val puntosCanjeados: Long = 0L,
    val descuentoPuntos: Double = 0.0
) {
    companion object {
        const val ESTADO_COMPLETADA = "COMPLETADA"
        const val ESTADO_DEVOLUCION_PARCIAL = "DEVOLUCION_PARCIAL"
        const val ESTADO_DEVOLUCION_TOTAL = "DEVOLUCION_TOTAL"
        const val ESTADO_ANULADA = "ANULADA"
    }

    val totalDevuelto: Double
        get() = items.sumOf { it.cantidadDevuelta * it.precioUnitario }

    /** Símbolo congelado para pintar dinero de ESTA venta (nunca el de sesión). */
    val simbolo: String get() = monedaSimbolo.ifBlank { "S/" }

    /** Código congelado para esta venta (compatibilidad: viejos = PEN). */
    val codigoMoneda: String get() = monedaCodigo.ifBlank { "PEN" }

    /**
     * Devolución prorrateada con el descuento original de la venta.
     * Coincide con el reembolso real calculado en [VentasRepository.registrarDevolucion]:
     * monto = cantidad × precio × (total / subtotal).
     * Sin este prorrateo, las ventas con descuento mostrarían un neto menor al dinero real.
     */
    val totalDevueltoProrrateado: Double
        get() {
            val bruto = totalDevuelto
            if (bruto <= 0.0) return 0.0
            val factor = if (subtotal > 0.0) (total / subtotal).coerceIn(0.0, 1.0) else 1.0
            return kotlin.math.round(bruto * factor * 100.0) / 100.0
        }

    /** Neto real de ESTE comprobante: total − devuelto prorrateado (0 si anulada/total). */
    val totalNetoComprobante: Double
        get() {
            if (estado == ESTADO_ANULADA || estado == ESTADO_DEVOLUCION_TOTAL) return 0.0
            return kotlin.math.round((total - totalDevueltoProrrateado).coerceAtLeast(0.0) * 100.0) / 100.0
        }
}

// ───────────────────────────── CAJA (TURNO) ─────────────────────────────

/** Turno de caja persistido: apertura, cierre y totales finales. */
data class CajaSesion(
    val id: String = "",
    val estado: String = ESTADO_ABIERTA, // ABIERTA | CERRADA
    val fondoInicial: Double = 0.0,
    val aperturaMs: Long = 0L,
    val aperturaLegible: String = "",
    val abiertoPorId: String = "",
    val abiertoPorNombre: String = "",
    val cajaId: String = "",
    // Datos del cierre (vacíos mientras está abierta)
    val cierreMs: Long = 0L,
    val cierreLegible: String = "",
    val cierreExtemporaneo: Boolean = false,
    val cierreFisicoRealMs: Long = 0L,
    val cierreFisicoRealLegible: String = "",
    val cerradoPorId: String = "",
    val cerradoPorNombre: String = "",
    val efectivoContado: Double = 0.0,
    val efectivoEsperado: Double = 0.0,
    val diferenciaEfectivo: Double = 0.0,
    val observaciones: String = "",
    /** Desglose billete/moneda contado (permite re-contar y auditar después). */
    val conteoDenominaciones: Map<String, Int> = emptyMap(),
    val ventasPorMetodo: Map<String, Double> = emptyMap(),
    val totalVentas: Double = 0.0,
    val ingresos: Double = 0.0,
    val retiros: Double = 0.0,
    val devolucionesEfectivo: Double = 0.0,
    /** Abonos de fiados cobrados en este turno, por método (cobranza, no ventas). */
    val abonosPorMetodo: Map<String, Double> = emptyMap(),
    val cantidadVentas: Int = 0,
    val cantidadDevoluciones: Int = 0,
    /** Foto original firmada al momento del cierre (auditoría post-cierre). */
    val totalVentasCierre: Double = 0.0,
    val efectivoEsperadoCierre: Double = 0.0,
    val diferenciaEfectivoCierre: Double = 0.0
) {
    val cajaIdentificador: String
        get() = cajaId.ifBlank { if (abiertoPorId.isNotBlank()) "caja_$abiertoPorId" else "caja_principal" }

    /** Total cobrado hoy por abonos de fiados (ya entró a caja). */
    val totalAbonosCobrados: Double get() = abonosPorMetodo.values.sum()
    /** Vendido a crédito en este turno: por cobrar, nunca efectivo del turno. */
    val fiadoOtorgado: Double get() = ventasPorMetodo[CuentaCorrienteContrato.TIPO_PAGO] ?: 0.0

    companion object {
        const val ESTADO_ABIERTA = "ABIERTA"
        const val ESTADO_CERRADA = "CERRADA"

        /**
         * Sintetiza el turno en curso desde el puntero vivo (una sola verdad
         * para historial y reportes): con el turno abierto, el documento de
         * la sesión aún no tiene foto final; lo vivo está en el puntero.
         * Lo no declarado (contado, diferencia) queda en 0 y la UI lo pinta
         * como "En curso"/"—": jamás como un cero afirmado.
         */
        fun sintetizarTurnoEnCurso(estadoCaja: EstadoCaja): CajaSesion? {
            if (estadoCaja.estado != ESTADO_ABIERTA) return null
            return CajaSesion(
                id = estadoCaja.sesionId.ifBlank { "turno-en-curso" },
                estado = ESTADO_ABIERTA,
                fondoInicial = estadoCaja.fondoInicial,
                aperturaMs = estadoCaja.aperturaMs,
                aperturaLegible = estadoCaja.fechaAperturaLegible(),
                abiertoPorId = estadoCaja.abiertoPorId,
                abiertoPorNombre = estadoCaja.abiertoPorNombre,
                cajaId = estadoCaja.cajaIdentificador,
                ventasPorMetodo = estadoCaja.ventasPorMetodo,
                abonosPorMetodo = estadoCaja.abonosPorMetodo,
                totalVentas = estadoCaja.totalVentas,
                ingresos = estadoCaja.ingresos,
                retiros = estadoCaja.retiros,
                devolucionesEfectivo = estadoCaja.devolucionesEfectivo,
                cantidadVentas = estadoCaja.cantidadVentas,
                cantidadDevoluciones = estadoCaja.cantidadDevoluciones,
                efectivoEsperado = estadoCaja.efectivoEsperado
            )
        }
    }
}

/**
 * Puntero atómico del turno vigente por cajero (R1/R3/R8: la caja y el turno son individuales por cajero).
 * Acumula en vivo el dinero esperado por método: es lo que el cierre compara
 * contra el conteo físico. Se actualiza SOLO dentro de transacciones.
 */
data class EstadoCaja(
    val estado: String = CajaSesion.ESTADO_CERRADA,
    val sesionId: String = "",
    val fondoInicial: Double = 0.0,
    val aperturaMs: Long = 0L,
    val abiertoPorNombre: String = "",
    val abiertoPorId: String = "",
    val cajeroId: String = "",
    val cajaId: String = "",
    /** Acumulado de ventas cobradas por tipo de pago: {EFECTIVO: 120.0, YAPE: 45.0, ...}.
     *  Va NETO: una devolución resta directamente del método por el que se reembolsó. */
    val ventasPorMetodo: Map<String, Double> = emptyMap(),
    val ingresos: Double = 0.0,
    val retiros: Double = 0.0,
    /** Informativo para el desglose del cierre: cuánto salió en reembolsos de efectivo.
     *  NO se resta del esperado (ya está neteado dentro de ventasPorMetodo). */
    val devolucionesEfectivo: Double = 0.0,
    /** Abonos de fiados cobrados en este turno, por método real de pago.
     *  NO son ventas nuevas: son cobranza de ventas ya registradas. */
    val abonosPorMetodo: Map<String, Double> = emptyMap(),
    val cantidadVentas: Int = 0,
    val cantidadDevoluciones: Int = 0
) {
    val cajaIdentificador: String
        get() = cajaId.ifBlank {
            val cid = cajeroId.ifBlank { abiertoPorId }
            if (cid.isNotBlank()) "caja_$cid" else "caja_principal"
        }
    val ventasEfectivo: Double get() = ventasPorMetodo["EFECTIVO"] ?: 0.0
    /** Lo que DEBE haber en el cajón de efectivo en este momento. */
    val efectivoEsperado: Double
        get() = fondoInicial + ventasEfectivo + ingresos - retiros
    val totalVentas: Double get() = ventasPorMetodo.values.sum()
    /** Total cobrado hoy por abonos de fiados (efectivo ya está en [ingresos]). */
    val totalAbonosCobrados: Double get() = abonosPorMetodo.values.sum()
    /** Vendido a crédito hoy: es cuenta por cobrar, NUNCA efectivo del turno. */
    val fiadoOtorgado: Double get() = ventasPorMetodo[CuentaCorrienteContrato.TIPO_PAGO] ?: 0.0
    /** Esperado digital por método: ventas de hoy + abonos de fiados de hoy. */
    fun esperadoDigitalPorMetodo(tipoId: String): Double =
        (ventasPorMetodo[tipoId] ?: 0.0) + (abonosPorMetodo[tipoId] ?: 0.0)

    fun fechaAperturaLegible(): String {
        if (aperturaMs <= 0L) return ""
        val fmt = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).apply {
            timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()
        }
        return fmt.format(java.util.Date(aperturaMs))
    }

    /**
     * Fecha larga de apertura en español (ej: "jueves 29 de agosto").
     * Se usa en la lámina de cierre guiado de turno vencido.
     */
    fun fechaAperturaLarga(): String {
        if (aperturaMs <= 0L) return ""
        val fmt = java.text.SimpleDateFormat("EEEE d 'de' MMMM", java.util.Locale.forLanguageTag("es-PE")).apply {
            timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()
        }
        return fmt.format(java.util.Date(aperturaMs))
    }
}

/** Estado operativo unificado del turno de caja para todo el POS (R1/R3/R14). */
enum class EstadoOperativoTurno {
    /** Turno abierto y vigente para la jornada de hoy → POS 100% operativo. */
    OPERATIVO,
    /** Turno abierto cuya jornada terminó → BLOQUEO OPERATIVO GLOBAL (Solo Cierre de Caja). */
    TURNO_VENCIDO,
    /** No hay turno abierto → Requiere apertura de caja para operar. */
    CAJA_CERRADA
}

/** Movimiento de dinero de la caja: venta, devolución, ingreso manual, retiro o anulación. */
data class MovimientoCaja(
    val id: String = "",
    val tipo: String = "", // VENTA | DEVOLUCION | INGRESO | RETIRO | AJUSTE_CIERRE | ANULACION
    /**
     * Dirección contable SOLO para AJUSTE_CIERRE: INGRESO (suma a caja) o
     * EGRESO (resta de caja). Los demás tipos la ignoran.
     */
    val direccion: String = "",
    /** Observación obligatoria del ajuste de cierre (qué se corrigió y por qué). */
    val observacion: String = "",
    val metodoTipo: String = "",
    val metodoNombre: String = "",
    val monto: Double = 0.0,
    val motivo: String = "",
    /** Venta/devolución que originó el movimiento (si aplica). */
    val referenciaId: String = "",
    val referenciaNumero: String = "",
    val cajaSesionId: String = "",
    val cajaId: String = "",
    val usuarioId: String = "",
    val usuarioNombre: String = "",
    val fechaMs: Long = 0L
) {
    companion object {
        const val TIPO_VENTA = "VENTA"
        const val TIPO_DEVOLUCION = "DEVOLUCION"
        const val TIPO_INGRESO = "INGRESO"
        const val TIPO_RETIRO = "RETIRO"
        /**
         * AJUSTE REALIZADO DURANTE EL CIERRE (doctrina de caja 2026-09-07):
         * declara dinero que el sistema no pudo conocer (olvido, error de
         * conteo). Vive con fecha/hora REAL de registro, atado a la sesión
         * que liquida, y JAMÁS reescribe el pasado.
         */
        const val TIPO_AJUSTE_CIERRE = "AJUSTE_CIERRE"
        const val TIPO_ANULACION = "ANULACION"

        /** Direcciones contables del ajuste de cierre. */
        const val AJUSTE_SUMA = "INGRESO"
        const val AJUSTE_RESTA = "EGRESO"
    }
}

// ───────────────────────────── VENTA SUSPENDIDA (PAUSA) ─────────────────────────────

/**
 * Tiempo durante el cual una pausa marcada "recuperando" pertenece a la
 * terminal que la reclamó. Pasado ese lapso, otra terminal puede reintentar
 * una recuperación que quedó abandonada (R9/R26).
 */
const val VENTANA_RECUPERACION_VENTA_SUSPENDIDA_MS = 120_000L

/**
 * Cada cuánto la terminal que está reanudando renueva su reclamo mientras
 * verifica stock o guarda el carrito. Muy por debajo de la ventana, para que
 * una operación lenta jamás pierda la pausa a manos de otra caja (R9/R26).
 */
const val RENOVACION_RECLAMO_VENTA_SUSPENDIDA_MS = 45_000L

/**
 * Si la renovación falla por red, se reintenta pronto. Un fallo de red no
 * significa que otra terminal haya tomado la pausa: solo se abandona cuando
 * el servidor confirma que el reclamo ya no es de esta terminal (R9/R26).
 */
const val REINTENTO_RENOVACION_RECLAMO_VENTA_SUSPENDIDA_MS = 5_000L

/** La pausa está siendo reanudada por una terminal concreta (campo `claimId`). */
const val ESTADO_PAUSA_RECUPERANDO = "recuperando"

/**
 * Estado final: el carrito ya quedó guardado localmente y la pausa ya no
 * puede mostrarse ni reanudarse de nuevo. Su borrado definitivo se reintenta
 * sin bloquear a la cajera (R3/R9).
 */
const val ESTADO_PAUSA_CONSUMIDA = "consumida"

/** Venta parqueada para seguir atendiendo; vive en la nube y se retoma desde cualquier caja. */
data class VentaSuspendida(
    val id: String = "",
    val items: List<ItemVenta> = emptyList(),
    val cliente: ClienteDeVenta = ClienteDeVenta(),
    val subtotal: Double = 0.0,
    val descuento: Double = 0.0,
    val total: Double = 0.0,
    val nota: String = "",
    val creadoPorId: String = "",
    val creadoPorNombre: String = "",
    val fechaMs: Long = 0L,
    val estado: String = "",
    val recuperandoEnMs: Long = 0L
)

// ───────────────────────────── DEVOLUCIÓN ─────────────────────────────

/** Un ítem devuelto dentro de una devolución. */
data class ItemDevolucion(
    val productoId: String = "",
    val nombreProducto: String = "",
    val presentacionId: String = "",
    val presentacionNombre: String = "",
    val cantidad: Int = 0,
    val precioUnitario: Double = 0.0,
    val monto: Double = 0.0,
    val costoUnitarioReal: Double = 0.0,
    val montoCosto: Double = 0.0,
    /** Condición física declarada (ver CondicionDevolucion en capa lógica). */
    val condicion: String = "APTA"
)

/** Parámetro de solicitud de devolución para una línea vendida. */
data class ItemDevolucionParam(
    val productoId: String = "",
    val presentacionId: String = "",
    val cantidad: Int = 0,
    /**
     * Condición física OBLIGATORIA (ver CondicionDevolucion en capa lógica):
     * sin marcarla no se confirma. Solo APTA vuelve al lote vendible.
     */
    val condicion: String = ""
)

/** Nota de crédito interna: stock regresa al lote original, dinero sale de la caja. */
data class DevolucionVenta(
    val id: String = "",
    val ventaId: String = "",
    val numeroVenta: String = "",
    val tipoDocumento: String = "NOTA_CREDITO",
    val serie: String = "NC01",
    val correlativo: Long = 0L,
    val numeroCompleto: String = "",
    val estadoFiscal: String = "PENDIENTE",
    val items: List<ItemDevolucion> = emptyList(),
    val montoReembolso: Double = 0.0,
    /** Método por el que se devolvió el dinero (reembolso real al cliente). */
    val metodoReembolso: String = "EFECTIVO",
    val motivo: String = "",
    val usuarioId: String = "",
    val usuarioNombre: String = "",
    val cajaSesionId: String = "",
    val cajaId: String = "",
    val fechaMs: Long = 0L,
    val diaClave: String = "",
    val costoTotalDevuelto: Double = 0.0,
    // Turno donde nació la venta devuelta (trazabilidad entre turnos/cajeros)
    val ventaCajaSesionId: String = "",
    val ventaCajeroId: String = "",
    val ventaCajeroNombre: String = "",
    // Vínculo de CAMBIO: boleta nueva nacida de esta devolución ("" = reembolso simple).
    val ventaNuevaId: String = "",
    val ventaNuevaNumero: String = "",
    // Productos cuyo documento ya no existe: el dinero se devolvió igual,
    // solo se saltó su restitución de stock (verdad visible, no bloqueo).
    val productosSinRestitucion: List<String> = emptyList()
) {
    /** Esta NC nació dentro de un acto de cambio (tiene boleta nueva vinculada). */
    val esCambio: Boolean get() = ventaNuevaId.isNotBlank()
}

/** Datos del emisor que van impresos en el ticket (vienen del documento de la farmacia). */
data class EmisorComprobante(
    val nombreFarmacia: String = "",
    val ruc: String = "",
    val direccion: String = "",
    val sucursalNombre: String = ""
)

// ───────────────────────────── ÍNDICE FISCAL (CONTRATO FACTURACIÓN FASE 12) ─────────────────────────────

/**
 * Índice liviano de comprobantes emitidos en POS para el módulo de Facturación Electrónica.
 * Vive en `farmacias/{f}/facturacion_documentos/{id}`.
 *
 * Aplica el Freno F3 (Moneda del contrato): preserva [monedaSimbolo] y [monedaCodigo]
 * congelados al momento de emitir para renderizar la moneda fidedigna en pantallas y comprobantes.
 */
data class FacturacionDocumento(
    val id: String = "",
    val tipo: String = "BOLETA", // BOLETA | FACTURA | NOTA_CREDITO | COMUNICACION_BAJA
    val serie: String = "B001",
    val correlativo: Long = 0L,
    val numeroCompleto: String = "",
    val clienteTipoDoc: String = "NINGUNO",
    val clienteNumeroDoc: String = "",
    val clienteNombre: String = "Consumidor Final",
    val ventaId: String = "",
    val devolucionId: String = "",
    val sucursalId: String = "",
    val total: Double = 0.0,
    val estadoEnvio: String = ESTADO_PENDIENTE, // PENDIENTE | ENVIADO | ACEPTADO | RECHAZADO | ANULADO
    val fechaMs: Long = 0L,
    val motivo: String = "",
    val moduloOrigen: String = "POS",
    /** Símbolo monetario congelado en la emisión (Freno F3). Default "S/" por compatibilidad histórica. */
    val monedaSimbolo: String = "S/",
    /** Código de moneda ISO 4217 congelado en la emisión (Freno F3). Default "PEN" por compatibilidad histórica. */
    val monedaCodigo: String = "PEN",
    // ── CAMPOS DE FASE F4 (Motor APISUNAT) ──
    val documentIdProveedor: String = "",
    val xmlUrl: String = "",
    val cdrUrl: String = "",
    val pdfUrl: String = "",
    val numeroQuemado: Boolean = false,
    val ultimoError: String = "",
    val responseTimeMs: Long = 0L,
    val reintentos: Int = 0,
    val historialIntentos: List<Map<String, Any?>> = emptyList(),
    val reemplazaADocId: String = "",
    val reemplazaANumero: String = "",
    val reemplazadoPorDocId: String = "",
    val reemplazadoPorNumero: String = ""
) {
    companion object {
        const val ESTADO_PENDIENTE = "PENDIENTE"
        const val ESTADO_ENVIADO = "ENVIADO"
        const val ESTADO_ACEPTADO = "ACEPTADO"
        const val ESTADO_RECHAZADO = "RECHAZADO"
        const val ESTADO_ANULADO = "ANULADO"
    }
}
