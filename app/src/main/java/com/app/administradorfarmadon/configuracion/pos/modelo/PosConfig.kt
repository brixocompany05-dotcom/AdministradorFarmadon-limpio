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
    val ticket: PosTicketConfig = PosTicketConfig(),
    val receta: PosRecetaConfig = PosRecetaConfig(),
    val documento: PosDocumentoConfig = PosDocumentoConfig(),
    val devolucion: PosDevolucionConfig = PosDevolucionConfig(),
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

    /** Evalúa si un descuento excede los topes duros permitidos para la sede. */
    fun excedeLimitesDescuento(pct: Double, monto: Double): Boolean {
        return pct > descuento.maxPct || monto > descuento.maxMonto
    }
}

/**
 * Topes duros de descuentos en la venta por mostrador.
 * @param maxPct Porcentaje máximo de descuento autorizado para el cajero (por defecto 10%)
 * @param maxMonto Monto máximo en soles de descuento por venta (por defecto S/ 50.00)
 */
data class PosDescuentoConfig(
    val maxPct: Double = 10.0,
    val maxMonto: Double = 50.0
)

/**
 * Políticas de control de efectivo y arqueo.
 * Los topes nacen altos para no estorbar a la botica simple; la grande los baja.
 * @param retiroMax Monto máximo permitido por retiro individual de caja (S/ 500.00)
 * @param vueltoMax Vuelto máximo permitido por operación en efectivo (S/ 200.00)
 * @param entregaCiegaTurno Si el cajero debe declarar efectivo sin ver el saldo teórico
 * @param ingresoMax Tope por ingreso manual individual (anti-inflado de caja)
 * @param ajusteMax Tope por ajuste de cierre individual (diferencias grandes piden revisión)
 * @param retiroMaxDiario Tope acumulado de retiros por turno (anti-fraccionamiento)
 * @param fondoMax Fondo inicial máximo aceptado al abrir turno
 */
data class PosCajaConfig(
    val retiroMax: Double = 500.0,
    val vueltoMax: Double = 200.0,
    val entregaCiegaTurno: Boolean = true,
    val ingresoMax: Double = 10000.0,
    val ajusteMax: Double = 1000.0,
    val retiroMaxDiario: Double = 2000.0,
    val fondoMax: Double = 2000.0,
    val redondearEfectivo: Boolean = false
)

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
 * @param montoMinimoDocObligatorio Desde este total (moneda de la sede) se exige documento.
 * Debajo, el documento es opcional y la venta sale como boleta simple.
 * Perú: SUNAT exige documento desde S/ 700.00 (piso legal). Fuera del Perú
 * manda SOLO lo configurado en la sede: jamás se impone ley peruana.
 */
data class PosDocumentoConfig(
    val montoMinimoDocObligatorio: Double = PISO_LEGAL_SUNAT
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
 * Configuración de devoluciones por sede.
 * @param plazoDias Plazo en días para aceptar devoluciones tras la compra (0 = sin límite).
 */
data class PosDevolucionConfig(
    val plazoDias: Int = 0
)

