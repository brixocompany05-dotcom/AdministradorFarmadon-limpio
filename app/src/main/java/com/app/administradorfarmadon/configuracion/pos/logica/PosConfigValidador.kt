package com.app.administradorfarmadon.configuracion.pos.logica

import com.app.administradorfarmadon.configuracion.pos.modelo.*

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
        val maxPct = state.maxPctStr.toDoubleOrNull() ?: 0.0
        val maxMonto = state.maxMontoStr.toDoubleOrNull() ?: 0.0
        val retiroMax = state.retiroMaxStr.toDoubleOrNull() ?: 0.0
        val retiroDiario = state.retiroMaxDiarioStr.toDoubleOrNull() ?: 0.0
        val copias = state.copiasTicketStr.toIntOrNull()
        val montoMinDoc = state.montoMinDocStr.toDoubleOrNull() ?: 0.0

        if (maxPct < 0.0 || maxPct > 100.0) {
            return ResultadoValidacionPos.Error("El porcentaje máximo de descuento debe estar entre 0% y 100%. 0 = sin límite.")
        }
        if (maxMonto < 0.0) {
            return ResultadoValidacionPos.Error("El monto máximo de descuento debe ser mayor o igual a 0. 0 = sin límite.")
        }
        if (retiroMax < 0.0) {
            return ResultadoValidacionPos.Error("El retiro máximo debe ser mayor o igual a 0. 0 = sin límite.")
        }
        if (retiroDiario < 0.0) {
            return ResultadoValidacionPos.Error("El retiro máximo por turno debe ser mayor o igual a 0. 0 = sin límite.")
        }
        if (copias == null || copias < 1 || copias > 5) {
            return ResultadoValidacionPos.Error("El número de copias del ticket debe ser entre 1 y 5.")
        }
        if (montoMinDoc < 0.0) {
            return ResultadoValidacionPos.Error("El monto mínimo para pedir documento debe ser mayor o igual a 0. 0 = según la ley del país.")
        }
        val plazoDias = if (state.plazoDevolucionDiasStr.isBlank()) 0 else state.plazoDevolucionDiasStr.toIntOrNull()
        if (plazoDias == null || plazoDias < 0 || plazoDias > 365) {
            return ResultadoValidacionPos.Error("El plazo para aceptar devoluciones debe ser 0 (sin límite) o entre 1 y 365 días.")
        }

        val montoTopeDev = state.montoTopeDevolucionSinAuthStr.toDoubleOrNull() ?: 0.0
        if (montoTopeDev < 0.0) {
            return ResultadoValidacionPos.Error("El monto tope de devolución sin encargado debe ser mayor o igual a 0.")
        }

        return ResultadoValidacionPos.Valido(configuracionDesde(state, farmaciaId))
    }

    /**
     * Construye la configuración que representan los campos del formulario.
     *
     * No valida: se usa para comparar el estado actual con la última
     * configuración guardada. Los valores en 0 conservan su significado de
     * "sin límite" o "según la ley".
     *
     * @param state Campos actuales del formulario.
     * @param farmaciaId Identificador de la farmacia.
     * @return Configuración lista para guardar o comparar.
     */
    fun configuracionDesde(state: PosConfigUiState, farmaciaId: String = ""): PosConfig {
        val maxPct = state.maxPctStr.toDoubleOrNull() ?: 0.0
        val maxMonto = state.maxMontoStr.toDoubleOrNull() ?: 0.0
        val retiroMax = state.retiroMaxStr.toDoubleOrNull() ?: 0.0
        val retiroDiario = state.retiroMaxDiarioStr.toDoubleOrNull() ?: 0.0
        val copias = state.copiasTicketStr.toIntOrNull() ?: 1
        val montoMinDoc = state.montoMinDocStr.toDoubleOrNull() ?: 0.0
        val plazoDias = if (state.plazoDevolucionDiasStr.isBlank()) {
            0
        } else {
            state.plazoDevolucionDiasStr.toIntOrNull() ?: 0
        }
        val montoTopeDev = state.montoTopeDevolucionSinAuthStr.toDoubleOrNull() ?: 0.0

        return PosConfig(
            farmaciaId = farmaciaId,
            sucursalId = state.sucursalSeleccionadaId,
            descuento = PosDescuentoConfig(
                maxPct = maxPct,
                maxMonto = maxMonto
            ),
            caja = PosCajaConfig(
                retiroMax = retiroMax,
                retiroMaxDiario = retiroDiario,
                redondearEfectivo = state.redondearEfectivo
            ),
            pagos = PosPagosConfig(
                permitirPagoMixto = state.permitirPagoMixto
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
                plazoDias = plazoDias,
                soloEmpaqueSelladoParaReingreso = state.soloEmpaqueSelladoParaReingreso,
                bloquearReingresoCadenaFrio = state.bloquearReingresoCadenaFrio,
                bloquearDevolucionRecetaOControlados = state.bloquearDevolucionRecetaOControlados,
                permitirCambioProducto = state.permitirCambioProducto,
                permitirCambioMenorValorConVuelto = state.permitirCambioMenorValorConVuelto,
                exigirAutorizacionEncargado = state.exigirAutorizacionEncargadoDev,
                montoTopeSinAutorizacion = montoTopeDev,
                preferirMismoMedioPago = state.preferirMismoMedioPagoDev
            )
        )
    }

    /**
     * Indica si el formulario difiere de la última configuración leída o guardada.
     *
     * Sin una configuración original se considera que hay cambios: es la
     * primera vez que se va a guardar. Compara solo las reglas, no los sellos
     * de auditoría ni el identificador de la sede.
     *
     * @param state Campos actuales del formulario.
     * @return Verdadero si hay algo real que guardar.
     */
    fun hayCambios(state: PosConfigUiState): Boolean {
        val original = state.configOriginal ?: return true
        val actual = configuracionDesde(state)
        return actual.descuento != original.descuento ||
            actual.caja != original.caja ||
            actual.pagos != original.pagos ||
            actual.ticket != original.ticket ||
            actual.receta != original.receta ||
            actual.documento != original.documento ||
            actual.devolucion != original.devolucion
    }
}
