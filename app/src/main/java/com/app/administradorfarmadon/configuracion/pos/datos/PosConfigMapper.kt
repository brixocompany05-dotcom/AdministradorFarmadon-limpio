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
            retiroMax = (rawCaja?.get("retiroMax") as? Number)?.toDouble() ?: 500.0,
            vueltoMax = (rawCaja?.get("vueltoMax") as? Number)?.toDouble() ?: 200.0,
            entregaCiegaTurno = rawCaja?.get("entregaCiegaTurno") as? Boolean ?: true,
            ingresoMax = (rawCaja?.get("ingresoMax") as? Number)?.toDouble() ?: 10000.0,
            ajusteMax = (rawCaja?.get("ajusteMax") as? Number)?.toDouble() ?: 1000.0,
            retiroMaxDiario = (rawCaja?.get("retiroMaxDiario") as? Number)?.toDouble() ?: 2000.0,
            fondoMax = (rawCaja?.get("fondoMax") as? Number)?.toDouble() ?: 2000.0,
            redondearEfectivo = rawCaja?.get("redondearEfectivo") as? Boolean ?: false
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
                ?: PosDocumentoConfig.PISO_LEGAL_SUNAT
        )

        val rawDevolucion = raw["devolucion"] as? Map<String, Any?>
        val devolucion = PosDevolucionConfig(
            plazoDias = (rawDevolucion?.get("plazoDias") as? Number)?.toInt() ?: 0
        )

        val esBorradorDoc = (raw["esBorrador"] as? Boolean) ?: false

        return PosConfig(
            farmaciaId = farmaciaId,
            sucursalId = sucursalId,
            descuento = descuento,
            caja = caja,
            ticket = ticket,
            receta = receta,
            documento = documento,
            devolucion = devolucion,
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
                "vueltoMax" to config.caja.vueltoMax,
                "entregaCiegaTurno" to config.caja.entregaCiegaTurno,
                "ingresoMax" to config.caja.ingresoMax,
                "ajusteMax" to config.caja.ajusteMax,
                "retiroMaxDiario" to config.caja.retiroMaxDiario,
                "fondoMax" to config.caja.fondoMax,
                "redondearEfectivo" to config.caja.redondearEfectivo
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
            "devolucion" to mapOf(
                "plazoDias" to config.devolucion.plazoDias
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
