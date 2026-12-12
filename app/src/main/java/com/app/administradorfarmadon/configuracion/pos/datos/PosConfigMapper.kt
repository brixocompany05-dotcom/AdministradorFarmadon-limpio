package com.app.administradorfarmadon.configuracion.pos.datos

import com.app.administradorfarmadon.configuracion.pos.modelo.*

/**
 * Mapper para convertir entre documentos de Firestore y el modelo [PosConfig].
 * Mantiene la regla R1 (aislamiento por farmacia y sede) y R3 (verdad visible).
 */
object PosConfigMapper {

    @Suppress("UNCHECKED_CAST")
    fun mapearDocumentoAPosConfig(
        raw: Map<String, Any?>?,
        farmaciaId: String,
        sucursalId: String,
        existe: Boolean = false
    ): PosConfig {
        if (raw == null) {
            return PosConfig(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                existeEnServidor = false,
                esBorrador = true
            )
        }

        val descuento = leerTopesDescuento(raw)

        val rawCaja = raw["caja"] as? Map<String, Any?>
        val caja = PosCajaConfig(
            retiroMax = (rawCaja?.get("retiroMax") as? Number)?.toDouble() ?: 0.0,
            retiroMaxDiario = (rawCaja?.get("retiroMaxDiario") as? Number)?.toDouble() ?: 0.0,
            redondearEfectivo = rawCaja?.get("redondearEfectivo") as? Boolean ?: false
        )

        val rawPagos = raw["pagos"] as? Map<String, Any?>
        val pagos = PosPagosConfig(
            permitirPagoMixto = rawPagos?.get("permitirPagoMixto") as? Boolean ?: true
        )

        val rawTicket = raw["ticket"] as? Map<String, Any?>
        val ticket = PosTicketConfig(
            copias = (rawTicket?.get("copias") as? Number)?.toInt() ?: 1,
            pie = rawTicket?.get("pie")?.toString() ?: "Gracias por su compra",
            abrirCajonConEfectivo = rawTicket?.get("abrirCajonConEfectivo") as? Boolean ?: true
        )

        val rawReceta = raw["receta"] as? Map<String, Any?>
        val receta = PosRecetaConfig(
            exigirConfirmacion = rawReceta?.get("exigirConfirmacion") as? Boolean ?: true
        )

        val rawDocumento = raw["documento"] as? Map<String, Any?>
        val documento = PosDocumentoConfig(
            montoMinimoDocObligatorio = (rawDocumento?.get("montoMinimoDocObligatorio") as? Number)?.toDouble()
                ?: 0.0
        )

        val rawFiado = raw["fiado"] as? Map<String, Any?>
        val fiado = PosFiadoConfig(
            activo = rawFiado?.get("activo") as? Boolean ?: false,
            plazoDiasDefecto = (rawFiado?.get("plazoDiasDefecto") as? Number)?.toInt() ?: 15,
            limiteDefectoCentimos = (rawFiado?.get("limiteDefectoCentimos") as? Number)?.toLong() ?: 30_000L,
            permitirParcial = rawFiado?.get("permitirParcial") as? Boolean ?: true,
            bloquearSiVencida = rawFiado?.get("bloquearSiVencida") as? Boolean ?: true
        )

        val rawDevolucion = raw["devolucion"] as? Map<String, Any?>
        val devolucion = PosDevolucionConfig(
            plazoDias = (rawDevolucion?.get("plazoDias") as? Number)?.toInt() ?: 0,
            soloEmpaqueSelladoParaReingreso = rawDevolucion?.get("soloEmpaqueSelladoParaReingreso") as? Boolean ?: true,
            bloquearReingresoCadenaFrio = rawDevolucion?.get("bloquearReingresoCadenaFrio") as? Boolean ?: true,
            bloquearDevolucionRecetaOControlados = rawDevolucion?.get("bloquearDevolucionRecetaOControlados") as? Boolean ?: true,
            permitirCambioProducto = rawDevolucion?.get("permitirCambioProducto") as? Boolean ?: true,
            permitirCambioMenorValorConVuelto = rawDevolucion?.get("permitirCambioMenorValorConVuelto") as? Boolean ?: true,
            exigirAutorizacionEncargado = rawDevolucion?.get("exigirAutorizacionEncargado") as? Boolean ?: false,
            montoTopeSinAutorizacion = (rawDevolucion?.get("montoTopeSinAutorizacion") as? Number)?.toDouble() ?: 0.0,
            preferirMismoMedioPago = rawDevolucion?.get("preferirMismoMedioPago") as? Boolean ?: true
        )

        val esBorradorDoc = (raw["esBorrador"] as? Boolean) ?: false

        return PosConfig(
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            descuento = descuento,
            caja = caja,
            pagos = pagos,
            ticket = ticket,
            receta = receta,
            documento = documento,
            devolucion = devolucion,
            fiado = fiado,
            actualizadoPorId = raw["actualizadoPorId"]?.toString() ?: "",
            actualizadoPorNombre = raw["actualizadoPorNombre"]?.toString() ?: "",
            actualizadoPorRol = raw["actualizadoPorRol"]?.toString() ?: "",
            actualizadoEnMs = (raw["actualizadoEnMs"] as? Number)?.toLong() ?: 0L,
            existeEnServidor = existe,
            esBorrador = esBorradorDoc
        )
    }

    /**
     * Extrae los topes de descuento permitidos para el mostrador.
     */
    @Suppress("UNCHECKED_CAST")
    fun leerTopesDescuento(raw: Map<String, Any?>?): PosDescuentoConfig {
        val rawDescuento = raw?.get("descuento") as? Map<String, Any?>
        return PosDescuentoConfig(
            maxPct = (rawDescuento?.get("maxPct") as? Number)?.toDouble() ?: 10.0,
            maxMonto = (rawDescuento?.get("maxMonto") as? Number)?.toDouble() ?: 50.0
        )
    }

    /**
     * Construye el mapa estructurado para persistir en Firestore con auditoría.
     */
    fun crearMapaParaGuardar(
        config: PosConfig,
        farmaciaId: String,
        sucursalId: String,
        usuarioId: String,
        usuarioNombre: String,
        rolUsuario: String,
        ahoraMs: Long = System.currentTimeMillis()
    ): Map<String, Any?> {
        return mapOf(
            "farmaciaId" to farmaciaId,
            "sucursalId" to sucursalId,
            "esBorrador" to false,
            "descuento" to mapOf(
                "maxPct" to config.descuento.maxPct,
                "maxMonto" to config.descuento.maxMonto
            ),
            "caja" to mapOf(
                "retiroMax" to config.caja.retiroMax,
                "retiroMaxDiario" to config.caja.retiroMaxDiario,
                "redondearEfectivo" to config.caja.redondearEfectivo
            ),
            "pagos" to mapOf(
                "permitirPagoMixto" to config.pagos.permitirPagoMixto
            ),
            "ticket" to mapOf(
                "copias" to config.ticket.copias,
                "pie" to config.ticket.pie.trim(),
                "abrirCajonConEfectivo" to config.ticket.abrirCajonConEfectivo
            ),
            "receta" to mapOf(
                "exigirConfirmacion" to config.receta.exigirConfirmacion
            ),
            "documento" to mapOf(
                "montoMinimoDocObligatorio" to config.documento.montoMinimoDocObligatorio
            ),
            "fiado" to mapOf(
                "activo" to config.fiado.activo,
                "plazoDiasDefecto" to config.fiado.plazoDiasDefecto,
                "limiteDefectoCentimos" to config.fiado.limiteDefectoCentimos,
                "permitirParcial" to config.fiado.permitirParcial,
                "bloquearSiVencida" to config.fiado.bloquearSiVencida
            ),
            "devolucion" to mapOf(
                "plazoDias" to config.devolucion.plazoDias,
                "soloEmpaqueSelladoParaReingreso" to config.devolucion.soloEmpaqueSelladoParaReingreso,
                "bloquearReingresoCadenaFrio" to config.devolucion.bloquearReingresoCadenaFrio,
                "bloquearDevolucionRecetaOControlados" to config.devolucion.bloquearDevolucionRecetaOControlados,
                "permitirCambioProducto" to config.devolucion.permitirCambioProducto,
                "permitirCambioMenorValorConVuelto" to config.devolucion.permitirCambioMenorValorConVuelto,
                "exigirAutorizacionEncargado" to config.devolucion.exigirAutorizacionEncargado,
                "montoTopeSinAutorizacion" to config.devolucion.montoTopeSinAutorizacion,
                "preferirMismoMedioPago" to config.devolucion.preferirMismoMedioPago
            ),
            "guardadoPorId" to usuarioId,
            "guardadoPorNombre" to usuarioNombre.trim(),
            "guardadoPorRol" to rolUsuario.trim(),
            "guardadoEnMs" to ahoraMs,
            "actualizadoPorId" to usuarioId,
            "actualizadoPorNombre" to usuarioNombre.trim(),
            "actualizadoPorRol" to rolUsuario.trim(),
            "actualizadoEnMs" to ahoraMs
        )
    }
}
