package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.TipoImpactoLote
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Mapeador y Administrador Canónico de Historial de Lote (Regla R25 - SSOT Padre-Hijos).
 *
 * Centraliza la vinculación exacta, deduplicación, deducción de impacto y
 * traducción a lenguaje 100% humano y detallista de cada movimiento que afecta
 * a un lote particular, erradicando alucinaciones, revueltos de otros lotes y tecnicismos.
 */
object HistorialLoteMapper {

    private val formatoFechaExacta = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.forLanguageTag("es-ES"))
    private val formatoHora = SimpleDateFormat("h:mm a", Locale.forLanguageTag("es-ES"))

    /**
     * Extrae y devuelve la lista inmutable de movimientos exclusivos para el lote indicado.
     *
     * Reglas de verdad e integridad (R3, R20):
     * 1. Coincidencia exacta por número o ID de lote para evitar contaminación cruzada.
     * 2. Desglose matemático si el lote proviene de una venta multi-lote compuesta `LOTE (cantidad)`.
     * 3. Cero duplicación por ID de movimiento.
     * 4. Lenguaje 100% cotidiano y detallista, sin códigos crípticos de base de datos.
     * 5. Génesis canónica honesta solo si el lote tiene existencia pero no registra movimientos en Kardex.
     */
    fun extraerHistorialLote(
        lote: LoteProducto,
        movimientos: List<MovimientoInventario>
    ): List<MovimientoLote> {
        val numLote = lote.numero.trim()
        val idLote = lote.loteId.trim()
        val facturaLote = lote.nroFactura.trim()

        if (numLote.isBlank() && idLote.isBlank()) {
            return emptyList()
        }

        val regexConCantidad = if (numLote.isNotBlank()) {
            Regex("""(?i)(?:^|[\s,;/|])""" + Regex.escape(numLote) + """\s*\(([\d.,]+)\)""")
        } else null

        val idsVistos = mutableSetOf<String>()
        val resultado = mutableListOf<MovimientoLote>()

        for (mov in movimientos) {
            val movLoteNum = mov.loteNumero.trim()
            val matchConCantidad = regexConCantidad?.find(movLoteNum)

            val pertenece: Boolean
            val cantidadCalculada: Double

            when {
                // 1. Coincidencia directa exacta por número de lote o en lista separada por comas
                numLote.isNotBlank() && (
                    movLoteNum.equals(numLote, ignoreCase = true) ||
                    (movLoteNum.contains(",") && movLoteNum.split(",").any { it.trim().equals(numLote, ignoreCase = true) })
                ) -> {
                    pertenece = true
                    cantidadCalculada = abs(if (mov.cantidadTotal != 0.0) mov.cantidadTotal else mov.cantidad)
                }

                // 2. Coincidencia directa por id de lote
                idLote.isNotBlank() && (
                    movLoteNum.equals(idLote, ignoreCase = true) ||
                    (movLoteNum.contains(",") && movLoteNum.split(",").any { it.trim().equals(idLote, ignoreCase = true) })
                ) -> {
                    pertenece = true
                    cantidadCalculada = abs(if (mov.cantidadTotal != 0.0) mov.cantidadTotal else mov.cantidad)
                }

                // 3. Coincidencia en ventas compuestas con desglose exacto de cantidad: "LOTE (cantidad)"
                matchConCantidad != null -> {
                    pertenece = true
                    val cantExtraida = matchConCantidad.groupValues.getOrNull(1)?.replace(",", ".")?.toDoubleOrNull()
                    cantidadCalculada = cantExtraida ?: abs(if (mov.cantidadTotal != 0.0) mov.cantidadTotal else mov.cantidad)
                }

                // 4. Recepción de compra por factura cuando el lote nació de dicha factura (sin número en el kardex viejo)
                movLoteNum.isBlank() && mov.tipo.trim().uppercase() in listOf("ENTRADA_COMPRA", "INGRESO_INICIAL", "REABASTECIMIENTO") &&
                    facturaLote.isNotBlank() && mov.referenciaNumero.trim().equals(facturaLote, ignoreCase = true) -> {
                    pertenece = true
                    val totalLote = lote.cantidad + lote.ventasRegistradas + lote.cantidadBloqueada
                    val cantMov = abs(if (mov.cantidadTotal != 0.0) mov.cantidadTotal else mov.cantidad)
                    // Cero alucinación: Si la factura ampara varios lotes y el movimiento general tiene una cantidad
                    // superior a la del lote, asignamos la cantidad real del lote sin inventar existencias inexistentes.
                    cantidadCalculada = if (totalLote > 0.001 && cantMov > totalLote) totalLote else cantMov
                }

                else -> {
                    pertenece = false
                    cantidadCalculada = 0.0
                }
            }

            if (pertenece) {
                val movIdEfectivo = mov.id.ifBlank { "${mov.fechaMs}_${mov.tipo}_${cantidadCalculada}_${mov.loteNumero}" }
                if (!idsVistos.add(movIdEfectivo)) {
                    // Evitar registros duplicados en el listado
                    continue
                }

                val impacto = resolverTipoImpacto(mov.tipo, mov.cantidad)
                val cantidadVariacion = when (impacto) {
                    TipoImpactoLote.ENTRADA, TipoImpactoLote.CUARENTENA_LIBERACION -> cantidadCalculada
                    TipoImpactoLote.SALIDA, TipoImpactoLote.CUARENTENA_BLOQUEO, TipoImpactoLote.ANULACION -> -cantidadCalculada
                    TipoImpactoLote.INFORMATIVO -> 0.0
                }

                val fechaMsEfectiva = if (mov.fechaMs > 0L) mov.fechaMs else ProductDetailMapper.parseFechaEpochMillis(mov.fecha)
                val (fechaDetallada, fechaRelativa) = formatearFechaHoraHumana(fechaMsEfectiva, mov.fecha)

                val tipoLegibleHumano = describirOperacionHumana(mov.tipo)
                val detalleHumano = describirDetalleHumano(mov, lote)
                val responsableHumano = formatearResponsableHumano(mov.usuarioNombre)

                val costoUnitMov = if (mov.costoTotal > 0.0 && cantidadCalculada > 0.0) {
                    CostoRealLote.redondearMoneda(mov.costoTotal / cantidadCalculada)
                } else {
                    CostoRealLote.costoUnitario(lote)
                }
                val costoTotalMov = if (mov.costoTotal > 0.0) {
                    CostoRealLote.redondearMoneda(mov.costoTotal)
                } else {
                    CostoRealLote.monto(cantidadCalculada, costoUnitMov)
                }

                resultado.add(
                    MovimientoLote(
                        id = movIdEfectivo,
                        productoId = mov.productoId,
                        loteNumero = if (numLote.isNotBlank()) numLote else mov.loteNumero,
                        loteId = idLote,
                        tipo = mov.tipo,
                        tipoLegible = tipoLegibleHumano,
                        impacto = impacto,
                        cantidadVariacion = cantidadVariacion,
                        cantidadAbsoluta = cantidadCalculada,
                        stockResultante = null, // Cero alucinación: el stockResultante de MovimientoInventario es del producto general, no del lote
                        motivo = detalleHumano,
                        referenciaDocumento = mov.referenciaNumero.ifBlank { mov.referenciaId },
                        responsableNombre = responsableHumano,
                        fecha = fechaDetallada,
                        fechaMs = fechaMsEfectiva,
                        fechaRelativa = fechaRelativa,
                        costoUnitario = costoUnitMov,
                        costoTotal = costoTotalMov
                    )
                )
            }
        }

                // Génesis canónica honesta: Solo si NO hay ningún movimiento de ingreso/recepción en el Kardex
                // pero el lote existe físicamente en el producto (creado antes de la bitácora en vivo)
                val tieneEntradaRegistrada = resultado.any {
                    it.tipo in listOf("ENTRADA_COMPRA", "INGRESO_INICIAL", "REABASTECIMIENTO", "INGRESO_DIRECTO", "CREACION_PRODUCTO")
                }
                val tieneExistencia = (lote.cantidad > 0.001 || lote.ventasRegistradas > 0.001 || lote.cantidadBloqueada > 0.001)

                if (!tieneEntradaRegistrada && tieneExistencia) {
                    val totalGenesis = lote.cantidad + lote.ventasRegistradas + lote.cantidadBloqueada
                    val fechaGenesis = lote.fecha.ifBlank { lote.createdAt }
                    val fechaGenesisMs = ProductDetailMapper.parseFechaEpochMillis(fechaGenesis)
                    val (fechaDetallada, fechaRelativa) = formatearFechaHoraHumana(fechaGenesisMs, fechaGenesis)

                    val detalleGenesis = if (lote.nroFactura.isNotBlank() && lote.proveedorNombre.isNotBlank()) {
                        "Factura: ${lote.nroFactura} · Proveedor: ${lote.proveedorNombre}"
                    } else if (lote.nroFactura.isNotBlank()) {
                        "Factura de recepción: ${lote.nroFactura}"
                    } else {
                        lote.observaciones.ifBlank { "Carga de inventario al dar de alta el lote" }
                    }

                    val costoUnitGenesis = CostoRealLote.costoUnitario(lote)
                    val costoTotalGenesis = CostoRealLote.monto(totalGenesis, costoUnitGenesis)

                    resultado.add(
                        MovimientoLote(
                            id = "genesis_${lote.numero.hashCode()}",
                            productoId = "",
                            loteNumero = numLote,
                            loteId = idLote,
                            tipo = "INGRESO_INICIAL",
                            tipoLegible = if (lote.nroFactura.isNotBlank()) "Ingreso por Compra (Recepción)" else "Carga Inicial de Stock",
                            impacto = TipoImpactoLote.ENTRADA,
                            cantidadVariacion = totalGenesis,
                            cantidadAbsoluta = totalGenesis,
                            stockResultante = totalGenesis,
                            motivo = detalleGenesis,
                            referenciaDocumento = lote.nroFactura.ifBlank { "Registro inicial" },
                            responsableNombre = formatearResponsableHumano(lote.createdByUserName),
                            fecha = fechaDetallada,
                            fechaMs = if (fechaGenesisMs > 0L) fechaGenesisMs else 1L,
                            fechaRelativa = fechaRelativa,
                            costoUnitario = costoUnitGenesis,
                            costoTotal = costoTotalGenesis
                        )
                    )
                }

        // Orden descendente estricto por fecha efectiva
        return resultado.sortedByDescending { it.fechaMs }
    }

    /**
     * Resuelve el tipo de impacto operativo y sanitario sobre el lote.
     */
    private fun resolverTipoImpacto(tipo: String, cantidad: Double): TipoImpactoLote {
        val t = tipo.trim().uppercase()
        return when {
            t == "BLOQUEO_CUARENTENA_LOTE" -> TipoImpactoLote.CUARENTENA_BLOQUEO
            t == "DESBLOQUEO_LOTE" -> TipoImpactoLote.CUARENTENA_LIBERACION
            t == "CORRECCION_VENCIMIENTO" -> TipoImpactoLote.INFORMATIVO
            t == "REEMBOLSO_PROVEEDOR" -> TipoImpactoLote.INFORMATIVO
            t.contains("ANULACION") || t.contains("REVERSION") -> TipoImpactoLote.ANULACION
            t.startsWith("SALIDA_") || t == "VENTA" || t == "VENTA_POS" ||
                t == "MERMA_DESCARTE" || t == "BAJA_LOTE" || t.contains("EGRESO") -> TipoImpactoLote.SALIDA
            t.startsWith("ENTRADA_") || t.contains("COMPRA") || t.contains("INGRESO") ||
                t.contains("REABASTECIMIENTO") || t == "DEVOLUCION_CLIENTE" -> TipoImpactoLote.ENTRADA
            cantidad < 0 -> TipoImpactoLote.SALIDA
            cantidad > 0 -> TipoImpactoLote.ENTRADA
            else -> TipoImpactoLote.INFORMATIVO
        }
    }

    /**
     * Traduce códigos técnicos de base de datos a lenguaje de farmacia 100% humano.
     */
    fun describirOperacionHumana(tipo: String): String {
        val t = tipo.trim().uppercase()
        return when {
            // Ventas
            t == "SALIDA_VENTA" || t == "VENTA" || t == "VENTA_POS" || t == "DISPENSACION" -> "Venta en mostrador (POS)"
            t == "ANULACION_VENTA" || t == "ENTRADA_ANULACION" -> "Anulación de venta (Retorno a caja)"
            t == "ENTRADA_DEVOLUCION" || t == "DEVOLUCION_CLIENTE" -> "Devolución aceptada de cliente"

            // Ingresos y Compras
            t == "ENTRADA_COMPRA" -> "Ingreso por compra a proveedor"
            t == "INGRESO_INICIAL" || t == "INVENTARIO_INICIAL" -> "Carga inicial de stock"
            t == "REABASTECIMIENTO" -> "Reabastecimiento de existencias"
            t == "ENTRADA_CANJE_PROVEEDOR" -> "Reemplazo / Canje por proveedor"
            t == "ENTRADA_AJUSTE_CANJE" -> "Reposición de proveedor (canje)"
            t == "ANULACION_ENTRADA" || t == "CORRECCION_INGRESO_DIRECTO" -> "Anulación de ingreso de lote"

            // Cuarentena y Control Sanitario
            t == "BLOQUEO_CUARENTENA_LOTE" -> "Retención preventiva en cuarentena"
            t == "DESBLOQUEO_LOTE" -> "Liberación de cuarentena a venta"
            t == "CORRECCION_VENCIMIENTO" -> "Corrección de vencimiento físico"

            // Bajas, Mermas y Ajustes
            t == "SALIDA_AJUSTE_MERMA" || t == "MERMA_DESCARTE" -> "Baja de unidades por merma / daño"
            t == "SALIDA_AJUSTE_VENCIMIENTO" -> "Baja por producto vencido"
            t == "SALIDA_AJUSTE_ROTURA" -> "Baja por frasco / empaque roto"
            t == "SALIDA_AJUSTE_FALTANTE" -> "Ajuste por faltante de inventario"
            t == "ENTRADA_AJUSTE_SOBRANTE" -> "Ajuste por sobrante de inventario"
            t == "SALIDA_DEVOLUCION_PROVEEDOR" -> "Devolución física a proveedor"
            t == "SALIDA_CANJE_PROVEEDOR" -> "Salida para canje con laboratorio"
            t == "REEMBOLSO_PROVEEDOR" -> "Reembolso recibido de proveedor"

            t.startsWith("SALIDA_AJUSTE_") -> "Salida por ajuste de inventario"
            t.startsWith("ENTRADA_AJUSTE_") -> "Ingreso por ajuste de inventario"
            t.contains("ANULACION") -> "Reversión de movimiento"

            else -> t.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    /**
     * Construye una explicación detallista y humana del documento, motivo y proveedor de respaldo.
     */
    fun describirDetalleHumano(mov: MovimientoInventario, lote: LoteProducto): String {
        val t = mov.tipo.trim().uppercase()
        val refDoc = mov.referenciaNumero.trim().ifBlank { mov.referenciaId.trim() }
        val refTexto = limpiarTextoTecnico(mov.referencia.ifBlank { mov.pagoDetalle }, lote.numero)

        return when {
            // Compras
            t == "ENTRADA_COMPRA" || t.contains("COMPRA") -> {
                val factura = refDoc.ifBlank { lote.nroFactura.trim() }
                val prov = lote.proveedorNombre.trim().ifBlank { "Distribuidor" }
                if (factura.isNotBlank() && prov.isNotBlank()) "Factura: $factura · Proveedor: $prov"
                else if (factura.isNotBlank()) "Factura: $factura"
                else "Recepción de mercadería de $prov"
            }

            // Ventas
            t == "SALIDA_VENTA" || t == "VENTA" || t == "VENTA_POS" || t == "DISPENSACION" -> {
                val ticket = extraerTicket(refDoc, mov.referencia)
                if (ticket.isNotBlank()) "Comprobante de venta #$ticket"
                else if (refTexto.isNotBlank()) refTexto
                else "Dispensado en terminal de mostrador"
            }

            // Cuarentena / Desbloqueo
            t == "BLOQUEO_CUARENTENA_LOTE" -> {
                val motivo = refTexto.ifBlank { limpiarTextoTecnico(lote.motivoBloqueo, lote.numero) }
                if (motivo.isNotBlank()) "Motivo sanitario: $motivo"
                else "Unidades retenidas preventivamente fuera de venta"
            }

            t == "DESBLOQUEO_LOTE" -> {
                if (refTexto.isNotBlank()) "Motivo: $refTexto"
                else "Inspección aprobada: unidades reincorporadas a venta"
            }

            // Corrección de Vencimiento
            t == "CORRECCION_VENCIMIENTO" -> {
                if (refTexto.isNotBlank()) {
                    if (refTexto.contains("Vencimiento corregido:", ignoreCase = true) || refTexto.contains("Fecha corregida:", ignoreCase = true)) {
                        refTexto
                    } else {
                        "Motivo de corrección: $refTexto"
                    }
                } else "Alineación de fecha con el empaque físico"
            }

            // Bajas y Mermas
            t.contains("MERMA") || t.contains("BAJA") || t.contains("AJUSTE") -> {
                if (refTexto.isNotBlank()) "Justificación: $refTexto"
                else if (refDoc.isNotBlank()) "Ajuste registrado bajo acta #$refDoc"
                else "Ajuste físico de existencias verificado en sede"
            }

            // Reembolsos y devoluciones
            t == "REEMBOLSO_PROVEEDOR" -> {
                refTexto.ifBlank {
                    if (refDoc.isNotBlank()) "Comprobante de reembolso: $refDoc"
                    else "Reembolso económico registrado con proveedor"
                }
            }

            t.contains("DEVOLUCION") || t.contains("CANJE") -> {
                if (refDoc.isNotBlank() && refTexto.isNotBlank()) "Guía/Nota: $refDoc · $refTexto"
                else if (refDoc.isNotBlank()) "Guía de traslado #$refDoc"
                else refTexto.ifBlank { "Operación registrada con proveedor" }
            }

            else -> refTexto.ifBlank { if (refDoc.isNotBlank()) "Comprobante: $refDoc" else "Movimiento verificado en inventario" }
        }
    }

    /**
     * Limpia prefijos técnicos de base de datos, marcas crudas de saldo y menciones redundantes del lote.
     */
    fun limpiarTextoTecnico(raw: String, numLote: String = ""): String {
        var texto = raw.trim()
        if (texto.isBlank()) return ""

        if (texto.startsWith("AJUSTE_INV_", ignoreCase = true)) {
            val sufijo = texto.removePrefix("AJUSTE_INV_").trim()
            texto = "Ajuste de inventario #$sufijo"
        } else if (texto.startsWith("TRX_", ignoreCase = true)) {
            val sufijo = texto.removePrefix("TRX_").trim()
            texto = "Transacción #$sufijo"
        }

        // Quitar menciones redundantes del lote que ya estamos inspeccionando
        if (numLote.isNotBlank()) {
            texto = texto.replace(Regex("""(?i)\bLote:?\s*""" + Regex.escape(numLote.trim()) + """\s*(?:·|-|,)?\s*"""), "")
        }
        texto = texto.replace(Regex("""(?i)\bLote:?\s*[^·,]+·\s*"""), "")

        // Limpiar "(Saldo: X disp / Y bloq)" crudo de backend
        texto = texto.replace(Regex("""(?i)\s*\(Saldo:[^)]+\)"""), "")

        // Limpiar separadores sobrantes al inicio o fin
        texto = texto.replace(Regex("""^\s*[·\-,]\s*"""), "")
        texto = texto.replace(Regex("""\s*[·\-,]\s*$"""), "")
        texto = texto.replace(Regex("""\s*·\s*·\s*"""), " · ")

        return texto.trim()
    }

    private fun extraerTicket(refDoc: String, refTexto: String): String {
        val fuente = if (refDoc.isNotBlank()) refDoc else refTexto
        val numMatch = Regex("""(?i)\b(?:ticket|fac|bol|doc|comp)?\s*#?\s*([A-Za-z0-9\-]{3,12})\b""").find(fuente)
        return numMatch?.groupValues?.getOrNull(1) ?: refDoc.take(12)
    }

    /**
     * Limpia correos electrónicos para mostrar un nombre de persona claro.
     */
    fun formatearResponsableHumano(raw: String): String {
        val nombre = raw.trim()
        if (nombre.isBlank()) return "Administrador de farmacia"
        if (nombre.contains("@")) {
            val localPart = nombre.substringBefore("@")
            val partes = localPart.split(".", "_", "-")
            return partes.joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
        }
        return nombre
    }

    /**
     * Genera la fecha detallada (Día Mes Año, Hora) y la fecha relativa en español.
     */
    fun formatearFechaHoraHumana(fechaMs: Long, fechaStr: String): Pair<String, String> {
        val ms = if (fechaMs > 0L) fechaMs else ProductDetailMapper.parseFechaEpochMillis(fechaStr)
        if (ms <= 0L) {
            val fallback = fechaStr.ifBlank { "Fecha registrada" }
            return fallback to fallback
        }

        val date = Date(ms)
        val fechaDetallada = try {
            formatoFechaExacta.format(date)
        } catch (_: Exception) {
            fechaStr
        }

        val relativa = try {
            val instant = Instant.ofEpochMilli(ms)
            val fechaLocal = instant.atZone(ZoneId.systemDefault()).toLocalDate()
            val hoy = Instant.ofEpochMilli(com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs())
                .atZone(ZoneId.systemDefault()).toLocalDate()
            val dias = ChronoUnit.DAYS.between(fechaLocal, hoy).toInt()
            val horaStr = formatoHora.format(date)

            when (dias) {
                0 -> "Hoy, $horaStr"
                1 -> "Ayer, $horaStr"
                in 2..6 -> "Hace $dias días ($horaStr)"
                else -> fechaDetallada
            }
        } catch (_: Exception) {
            fechaDetallada
        }

        return fechaDetallada to relativa
    }

    fun formatearCantidad(valor: Double): String {
        val absVal = abs(valor)
        return if (abs(absVal - absVal.toLong()) < 0.001) absVal.toLong().toString()
        else String.format(Locale.US, "%.2f", absVal)
    }
}
