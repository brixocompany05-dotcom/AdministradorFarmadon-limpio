package com.app.administradorfarmadon.configuracion.pos.modelo

/**
 * Configuración operativa del Punto de Venta (POS) aislada por sucursal (R1/R3/R4).
 *
 * Filosofía Enterprise: Reglas Fijas = Permiso Directo (Cero burocracia).
 * - Dentro de los topes configurados, el cajero cobra y opera directamente.
 * - Fuera de los topes, la operación se bloquea limpiamente con guía visible.
 * - El control es posterior: trazabilidad completa en acta (cajero, turno, fecha, motivo).
 *
 * Ruta en Firestore:
 *   farmacias/{f}/sucursales/{s}/catalogos/posConfig
 */
data class PosConfig(
    val farmaciaId: String = "",
    val sucursalId: String = "",
    val descuento: PosDescuentoConfig = PosDescuentoConfig(),
    val caja: PosCajaConfig = PosCajaConfig(),
    val pagos: PosPagosConfig = PosPagosConfig(),
    val ticket: PosTicketConfig = PosTicketConfig(),
    val receta: PosRecetaConfig = PosRecetaConfig(),
    val documento: PosDocumentoConfig = PosDocumentoConfig(),
    val devolucion: PosDevolucionConfig = PosDevolucionConfig(),
    val fiado: PosFiadoConfig = PosFiadoConfig(),
    val actualizadoPorId: String = "",
    val actualizadoPorNombre: String = "",
    val actualizadoPorRol: String = "",
    val actualizadoEnMs: Long = 0L,
    val existeEnServidor: Boolean = false,
    val esBorrador: Boolean = true
) {
    /**
     * Una configuración es VIGENTE únicamente si el documento existe físicamente
     * en Firestore y fue guardado explícitamente por un administrador (R3/R12).
     * Sin documento guardado = PENDIENTE (no vende silenciosamente).
     */
    val estaVigente: Boolean
        get() = existeEnServidor && !esBorrador

    /**
     * Evalúa si un descuento excede los topes configurados para la sede.
     *
     * Un tope en 0 significa "sin límite". Así una botica recién empezada no
     * nace con un monto fijo impuesto: el dueño decide después si quiere un
     * techo de margen.
     */
    fun excedeLimitesDescuento(pct: Double, monto: Double): Boolean {
        val excedePct = descuento.maxPct > 0.0 && pct > descuento.maxPct
        val excedeMonto = descuento.maxMonto > 0.0 && monto > descuento.maxMonto
        return excedePct || excedeMonto
    }
}

/**
 * Topes de descuento de la venta por mostrador.
 *
 * Ambos nacen en 0 = sin límite. El dueño puede fijar un porcentaje, un monto
 * o ambos según el tamaño y el margen de su negocio.
 *
 * @param maxPct Porcentaje máximo de descuento autorizado (0 = sin límite).
 * @param maxMonto Monto máximo de descuento por venta (0 = sin límite).
 */
/**
 * Fiado (cuenta corriente) de la sede: nace APAGADO y solo el dueño lo
 * enciende en Configuración → Fiado. Apagado, el POS jamás ofrece la opción.
 *
 * @param activo Interruptor maestro de la sede.
 * @param plazoDiasDefecto Plazo en días para clientes sin plazo propio.
 * @param limiteDefectoCentimos Límite por defecto en céntimos de la moneda
 * de la sede (0 = sin límite, patrón de la casa para topes).
 * @param permitirParcial Si la venta fiada puede pagarse en parte ahora
 * (pago mixto con cuenta) o debe fiarse completa.
 * @param bloquearSiVencida Si hay deuda vencida, no se fía de nuevo hasta
 * abonar (el dueño puede apagarlo si prefiere tolerancia).
 */
data class PosFiadoConfig(
    val activo: Boolean = false,
    val plazoDiasDefecto: Int = 15,
    val limiteDefectoCentimos: Long = 30_000L,
    val permitirParcial: Boolean = true,
    val bloquearSiVencida: Boolean = true
)

data class PosDescuentoConfig(
    val maxPct: Double = 0.0,
    val maxMonto: Double = 0.0
) {
    /** Verdadero solo si la sede fijó al menos un tope de descuento. */
    val tieneTope: Boolean
        get() = maxPct > 0.0 || maxMonto > 0.0
}

/**
 * Reglas de medios de pago de la sede.
 * @param permitirPagoMixto Autoriza cobrar una venta con más de un método de pago
 * (p. ej. efectivo + Yape). Nace activado porque es una forma de pago real en
 * mostrador; la sede que no lo acepte lo apaga.
 */
data class PosPagosConfig(
    val permitirPagoMixto: Boolean = true
)

/**
 * Preferencias de control de efectivo y arqueo.
 *
 * Los topes de retiro nacen en 0 = sin límite para no imponer montos a una
 * botica pequeña ni a una grande. El dueño los activa cuando los necesita.
 *
 * @param retiroMax Monto máximo por retiro individual (0 = sin límite).
 * @param retiroMaxDiario Tope acumulado de retiros por turno (0 = sin límite).
 * @param redondearEfectivo Si el total en efectivo se ajusta a S/ 0.10.
 */
data class PosCajaConfig(
    val retiroMax: Double = 0.0,
    val retiroMaxDiario: Double = 0.0,
    val redondearEfectivo: Boolean = false
) {
    /** Verdadero solo si la sede fijó al menos un tope de retiro. */
    val tieneTopeRetiro: Boolean
        get() = retiroMax > 0.0 || retiroMaxDiario > 0.0
}

/**
 * Opciones de impresión de comprobantes de venta.
 * @param copias Número de copias impresas (por defecto 1)
 * @param pie Mensaje de despedida al pie del ticket
 * @param abrirCajonConEfectivo Si la impresora envía pulso de apertura al cajón tras cobrar con efectivo
 */
data class PosTicketConfig(
    val copias: Int = 1,
    val pie: String = "Gracias por su compra",
    val abrirCajonConEfectivo: Boolean = true
)

/**
 * Reglas de validación para medicamentos con receta médica obligatoria.
 * @param exigirConfirmacion Bloquea el cobro hasta que el cajero confirme receta física/digital
 */
data class PosRecetaConfig(
    val exigirConfirmacion: Boolean = true
)

/**
 * Reglas de documento del cliente por monto de venta (R16: multi-cliente).
 *
 * @param montoMinimoDocObligatorio Desde este total (moneda de la sede) se exige
 * documento. En 0 se aplica automáticamente el piso legal del país; la sede no
 * tiene que memorizar ni teclear un monto fijo.
 */
data class PosDocumentoConfig(
    val montoMinimoDocObligatorio: Double = 0.0
) {
    companion object {
        /** SUNAT: boletas desde este monto exigen DNI del comprador. */
        const val PISO_LEGAL_SUNAT: Double = 700.0

        /** ¿Rigen las reglas fiscales peruanas? Solo PE o legado en blanco. */
        fun esPeru(paisIso: String = ""): Boolean {
            val p = paisIso.trim().uppercase()
            return p.isBlank() || p == "PE"
        }

        /** Dígito verificador RUC Perú (módulo 11). Falso = RUC inventado. */
        fun esRucValido(ruc: String): Boolean {
            val n = ruc.filter { it.isDigit() }
            if (n.length != 11) return false
            val factores = intArrayOf(5, 4, 3, 2, 7, 6, 5, 4, 3, 2)
            var suma = 0
            for (i in 0 until 10) {
                suma += (n[i] - '0') * factores[i]
            }
            val resto = suma % 11
            val esperado = when (val d = 11 - resto) {
                10 -> 0
                11 -> 1
                else -> d
            }
            return (n[10] - '0') == esperado
        }

        /**
         * ¿El documento cumple el formato de SU país? (número ya normalizado).
         * Fuente: ficha nacional PUBLICADA (ConfigNacional); sin ficha rige
         * legado explícito. Perú: DNI 8 / RUC 11 exactos.
         */
        fun validaFormatoDocumento(tipo: String, numeroLimpio: String, paisIso: String = ""): Boolean {
            return com.app.administradorfarmadon.compartido.logica.ConfigNacional.validaDocumento(
                tipo, numeroLimpio, paisIso
            )
        }

        /** Mensaje humano del formato esperado en ese país. */
        fun mensajeFormatoDocumento(paisIso: String = ""): String {
            return "El documento debe ser ${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisIso)}"
        }
    }

    /** ¿Esta venta necesita documento del cliente según su total y su país? */
    fun exigeDocumento(totalVenta: Double, paisIso: String = ""): Boolean {
        // Umbral nacional publicado (PE-SUNAT: 700 en boleta) o piso legal legado.
        val piso = com.app.administradorfarmadon.compartido.logica.ConfigNacional.exigeDocDesde(paisIso)
            .takeIf { it > 0 } ?: PISO_LEGAL_SUNAT.takeIf { esPeru(paisIso) } ?: 0.0
        return totalVenta >= montoMinimoDocObligatorio.coerceAtLeast(piso)
    }

    /** Umbral real aplicado (sede, con regla nacional publicada o piso legal). */
    fun umbralDocumento(paisIso: String = ""): Double {
        val piso = com.app.administradorfarmadon.compartido.logica.ConfigNacional.exigeDocDesde(paisIso)
            .takeIf { it > 0 } ?: PISO_LEGAL_SUNAT.takeIf { esPeru(paisIso) } ?: 0.0
        return montoMinimoDocObligatorio.coerceAtLeast(piso)
    }
}

/**
 * Configuración de devoluciones y cambios por sede (R1/R12/R29).
 *
 * Cada farmacia decide sus propias políticas de plazo, empaque sellado,
 * cadena de frío, medicamentos con receta/controlados, cambios de producto
 * y autorización de encargado.
 *
 * @param plazoDias Plazo en días para aceptar devoluciones tras la compra (0 = sin límite).
 * @param soloEmpaqueSelladoParaReingreso Si solo empaques sellados e íntegros vuelven a stock vendible (lo abierto va a merma).
 * @param bloquearReingresoCadenaFrio Si productos refrigerados / cadena de frío nunca vuelven a stock vendible.
 * @param bloquearDevolucionRecetaOControlados Si medicamentos con receta o controlados requieren bloqueo/merma y no vuelven a estantería.
 * @param permitirCambioProducto Si la sede permite cambiar por otro producto (igual, mayor o menor precio).
 * @param permitirCambioMenorValorConVuelto Si al cambiar por un producto más barato se permite devolver la diferencia de dinero al cliente.
 * @param exigirAutorizacionEncargado Si devoluciones/cambios requieren visto bueno de encargado/administrador.
 * @param montoTopeSinAutorizacion Monto máximo que un cajero puede devolver sin encargado (0 = sin tope).
 * @param preferirMismoMedioPago Si el reembolso se precarga y guía al mismo medio con que pagó el cliente.
 */
data class PosDevolucionConfig(
    val plazoDias: Int = 0,
    val soloEmpaqueSelladoParaReingreso: Boolean = true,
    val bloquearReingresoCadenaFrio: Boolean = true,
    val bloquearDevolucionRecetaOControlados: Boolean = true,
    val permitirCambioProducto: Boolean = true,
    val permitirCambioMenorValorConVuelto: Boolean = true,
    val exigirAutorizacionEncargado: Boolean = false,
    val montoTopeSinAutorizacion: Double = 0.0,
    val preferirMismoMedioPago: Boolean = true
)

