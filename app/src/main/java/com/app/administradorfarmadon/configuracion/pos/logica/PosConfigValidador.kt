package com.app.administradorfarmadon.configuracion.pos.logica

import com.app.administradorfarmadon.configuracion.pos.modelo.*
import java.util.Locale

/**
 * Resultado de validar las reglas de configuración del POS.
 */
sealed class ResultadoValidacionPos {
    data class Valido(val config: PosConfig) : ResultadoValidacionPos()
    data class Error(val mensaje: String) : ResultadoValidacionPos()
}

/**
 * Validador puro de reglas de negocio y formateador de entradas para el POS (R3/R4).
 */
object PosConfigValidador {

    /**
     * Limpia y normaliza una entrada numérica decimal (hasta 9 caracteres, máximo 1 punto decimal).
     */
    fun filtrarDecimal(v: String): String {
        val digitosYPuntos = v.filter { it.isDigit() || it == '.' }
        val primero = digitosYPuntos.indexOf('.')
        return if (primero == -1) {
            digitosYPuntos.take(9)
        } else {
            (digitosYPuntos.substring(0, primero + 1) + digitosYPuntos.substring(primero + 1).replace(".", "")).take(9)
        }
    }

    /**
     * Limpia y limita una entrada entera a solo dígitos y longitud máxima dada.
     */
    fun filtrarEntero(v: String, maxDigitos: Int): String {
        return v.filter { it.isDigit() }.take(maxDigitos)
    }

    /**
     * Valida que los valores del formulario respeten los límites operativos del sistema.
     */
    fun validar(state: PosConfigUiState, farmaciaId: String): ResultadoValidacionPos {
        val maxPct = state.maxPctStr.toDoubleOrNull()
        val maxMonto = state.maxMontoStr.toDoubleOrNull()
        val retiroMax = state.retiroMaxStr.toDoubleOrNull()
        val vueltoMax = state.vueltoMaxStr.toDoubleOrNull()
        val copias = state.copiasTicketStr.toIntOrNull()
        val montoMinDoc = state.montoMinDocStr.toDoubleOrNull()
        val ingresoMax = state.ingresoMaxStr.toDoubleOrNull() ?: 0.0
        val ajusteMax = state.ajusteMaxStr.toDoubleOrNull() ?: 0.0
        val retiroDiario = state.retiroMaxDiarioStr.toDoubleOrNull() ?: 0.0
        val fondoMax = state.fondoMaxStr.toDoubleOrNull() ?: 0.0

        if (maxPct == null || maxPct < 0.0 || maxPct > 100.0) {
            return ResultadoValidacionPos.Error("El porcentaje máximo de descuento debe estar entre 0% y 100%.")
        }
        if (maxMonto == null || maxMonto < 0.0) {
            return ResultadoValidacionPos.Error("El monto máximo de descuento en soles debe ser mayor o igual a 0.")
        }
        if (retiroMax == null || retiroMax < 0.0) {
            return ResultadoValidacionPos.Error("El retiro máximo permitido en soles debe ser mayor o igual a 0.")
        }
        if (vueltoMax == null || vueltoMax < 0.0) {
            return ResultadoValidacionPos.Error("El vuelto máximo permitido en soles debe ser mayor o igual a 0.")
        }
        if (copias == null || copias < 1 || copias > 5) {
            return ResultadoValidacionPos.Error("El número de copias del ticket debe ser entre 1 y 5.")
        }
        if (montoMinDoc == null || montoMinDoc < PosDocumentoConfig.PISO_LEGAL_SUNAT) {
            val pisoStr = String.format(Locale.US, "%.2f", PosDocumentoConfig.PISO_LEGAL_SUNAT)
            return ResultadoValidacionPos.Error(
                "El monto mínimo para pedir documento debe ser S/ $pisoStr o más. SUNAT exige DNI en boletas desde ese monto."
            )
        }
        val plazoDias = if (state.plazoDevolucionDiasStr.isBlank()) 0 else state.plazoDevolucionDiasStr.toIntOrNull()
        if (plazoDias == null || plazoDias < 0 || plazoDias > 365) {
            return ResultadoValidacionPos.Error("El plazo para aceptar devoluciones debe ser 0 (sin límite) o entre 1 y 365 días.")
        }

        val config = PosConfig(
            farmaciaId = farmaciaId,
            sucursalId = state.sucursalSeleccionadaId,
            descuento = PosDescuentoConfig(
                maxPct = maxPct,
                maxMonto = maxMonto
            ),
            caja = PosCajaConfig(
                retiroMax = retiroMax,
                vueltoMax = vueltoMax,
                entregaCiegaTurno = state.entregaCiegaTurno,
                ingresoMax = ingresoMax,
                ajusteMax = ajusteMax,
                retiroMaxDiario = retiroDiario,
                fondoMax = fondoMax,
                redondearEfectivo = state.redondearEfectivo
            ),
            ticket = PosTicketConfig(
                copias = copias,
                pie = state.pieTicket.trim(),
                abrirCajonConEfectivo = state.abrirCajonConEfectivo
            ),
            receta = PosRecetaConfig(
                exigirConfirmacion = state.exigirConfirmacionReceta
            ),
            documento = PosDocumentoConfig(
                montoMinimoDocObligatorio = montoMinDoc
            ),
            devolucion = PosDevolucionConfig(
                plazoDias = plazoDias
            )
        )
        return ResultadoValidacionPos.Valido(config)
    }
}
