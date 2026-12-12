package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.inventario.compartido.modelo.RetiroLote

/**
 * Contrato puro del retiro de lote (R25).
 *
 * Define la identidad de un retiro: producto maestro + número de lote +
 * vencimiento. La clave es determinista y segura para Firestore, así dos
 * terminales que marcan el mismo lote no crean dos registros.
 *
 * No toca Firebase ni la pantalla: solo normaliza, calcula la clave y decide
 * si un lote local coincide con un retiro compartido.
 */
object RetiroLoteContrato {

    /** Normaliza el número de lote para comparar sin mayúsculas ni espacios extra. */
    fun normalizarLote(lote: String): String =
        lote.trim().uppercase().replace(Regex("\\s+"), " ")

    /**
     * Normaliza el vencimiento al formato canónico de la app ("MM/yyyy").
     *
     * Si la fecha no se puede leer, conserva el texto limpio en mayúsculas y,
     * si está vacío, usa "SIN_FECHA" para no perder la identidad del lote.
     */
    fun normalizarVencimiento(vencimiento: String): String {
        val limpio = vencimiento.trim()
        if (limpio.isBlank()) return "SIN_FECHA"
        return FechaVencimientoHelper.normalizar(limpio) ?: limpio.uppercase()
    }

    /**
     * Clave determinista del retiro.
     *
     * @param productoMaestroId Cédula que gobierna el producto.
     * @param lote Número de lote visible.
     * @param vencimiento Vencimiento visible.
     * @return SHA-256 estable, seguro como ID de documento.
     */
    fun clave(productoMaestroId: String, lote: String, vencimiento: String): String =
        HuellaOperacionCompras.calcular(
            "RETIRO_LOTE|${productoMaestroId.trim()}|" +
                "${normalizarLote(lote)}|${normalizarVencimiento(vencimiento)}"
        )

    /**
     * Dice si un lote local es el mismo lote del retiro compartido.
     *
     * @param lote Número de lote local.
     * @param vencimiento Vencimiento local.
     * @param retiro Registro compartido.
     * @return Verdadero cuando coinciden lote y vencimiento normalizados.
     */
    fun coincide(lote: String, vencimiento: String, retiro: RetiroLote): Boolean =
        normalizarLote(lote) == normalizarLote(retiro.lote) &&
            normalizarVencimiento(vencimiento) == normalizarVencimiento(retiro.vencimiento)

    /**
     * Valida parámetros mínimos para marcar un retiro sanitario compartido.
     *
     * @return Mensaje de causa humana si falta algún dato; null cuando es válido.
     */
    fun validarParametrosRetiro(
        clienteId: String,
        sucursalId: String,
        productoId: String,
        lote: String,
        motivo: String,
        fuente: String
    ): String? {
        if (clienteId.isBlank() || sucursalId.isBlank() || productoId.isBlank() ||
            lote.isBlank() || motivo.isBlank() || fuente.isBlank()
        ) {
            return "Completa el lote, la fuente y el motivo del retiro."
        }
        return null
    }

    /**
     * Valida parámetros mínimos para liberar un retiro sanitario activo.
     *
     * @return Mensaje de causa humana si falta algún dato; null cuando es válido.
     */
    fun validarParametrosLiberacion(
        clienteId: String,
        sucursalId: String,
        productoId: String,
        lote: String,
        motivoLiberacion: String
    ): String? {
        if (clienteId.isBlank() || sucursalId.isBlank() || productoId.isBlank() ||
            lote.isBlank() || motivoLiberacion.isBlank()
        ) {
            return "Indica el motivo de la liberación."
        }
        return null
    }

    /** Verdadero si el mapa crudo del lote indica un retiro sanitario activo. */
    fun estaRetirado(loteData: Map<*, *>): Boolean = loteData["retiroLoteActivo"] == true

    /** Total físico real del lote (disponible + retenido en cuarentena). */
    fun cantidadFisica(loteData: Map<*, *>): Double {
        val disponible = (loteData["cantidad"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
        val bloqueada = (loteData["cantidadBloqueada"] as? Number)?.toDouble()?.coerceAtLeast(0.0) ?: 0.0
        return disponible + bloqueada
    }

    /**
     * Escribe los campos canónicos de retiro activo sobre el mapa del lote y
     * limpia rastros de liberaciones anteriores para evitar datos contradictorios.
     */
    fun aplicarMarcaLote(
        loteData: MutableMap<String, Any>,
        clave: String,
        motivo: String,
        fuente: String,
        responsable: String,
        ahoraMs: Long
    ) {
        loteData["retiroLoteId"] = clave
        loteData["retiroLoteActivo"] = true
        loteData["retiroLoteMotivo"] = motivo.trim()
        loteData["retiroLoteFuente"] = fuente.trim()
        loteData["retiroLoteEnMs"] = ahoraMs
        loteData["retiroLotePor"] = responsable
        loteData["retiroLoteEstado"] = RetiroLote.ESTADO_ACTIVO
        loteData.remove("retiroLoteLiberadoEnMs")
        loteData.remove("retiroLoteLiberadoPor")
    }

    /**
     * Marca el mapa local del lote como liberado manteniendo trazabilidad de quién
     * y cuándo levantó el bloqueo.
     */
    fun aplicarLiberacionLote(
        loteData: MutableMap<String, Any>,
        responsable: String,
        ahoraMs: Long
    ) {
        loteData["retiroLoteActivo"] = false
        loteData["retiroLoteEstado"] = RetiroLote.ESTADO_LIBERADO
        loteData["retiroLoteLiberadoEnMs"] = ahoraMs
        loteData["retiroLoteLiberadoPor"] = responsable
    }

    /**
     * Indica si el lote retirado era el prioritario actual de consumo en la ficha,
     * para limpiar el puntero y devolver la prioridad al flujo FEFO sano.
     */
    fun debeLimpiarPrioridad(
        lotePrioritarioId: String,
        claveLote: String,
        loteData: Map<*, *>
    ): Boolean {
        val prio = lotePrioritarioId.trim()
        if (prio.isBlank()) return false
        val idLote = (loteData["loteId"] as? String).orEmpty().trim()
        val numeroLote = (loteData["numero"] as? String).orEmpty().trim()
        return prio.equals(claveLote.trim(), ignoreCase = true) ||
            (idLote.isNotBlank() && prio.equals(idLote, ignoreCase = true)) ||
            (numeroLote.isNotBlank() && prio.equals(numeroLote, ignoreCase = true))
    }
}
