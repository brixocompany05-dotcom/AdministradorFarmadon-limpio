package com.app.administradorfarmadon.compras.logica.coordinadores

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.casos.AplicarSaldoProveedor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ComprasUiState
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinador de saldo a favor de proveedores (R5.1, R14).
 *
 * Responsabilidad única:
 * Centraliza la aplicación de créditos a facturas, el registro de reembolsos
 * y la declaración de saldo perdido, con validación de autorización financiera.
 */
class SaldoProveedorCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val aplicarSaldoProveedor: AplicarSaldoProveedor
) {
    private var ultimoEgresoSaldoIntentoId: String = ""
    private var huellaUltimoEgresoSaldo: String = ""

    private val esUsuarioAutorizadoPlata: Boolean
        get() = com.app.administradorfarmadon.compartido.logica.PuertaDueno.puedeOperarDinero(SessionManager.rol)

    /**
     * Aplica el crédito acumulado a favor de un proveedor hacia el saldo pendiente de una factura.
     * Gobernado reactivamente por [ComprasUiState.procesandoSaldoAFavor] (SSOT / R25).
     *
     * @param proveedorId ID del proveedor titular del saldo a favor.
     * @param facturaDestinoId ID de la factura de compra a la que se aplicará el descuento.
     * @param consumos Lista detallada de consumos por nota de crédito.
     * @param notas Comentarios u observaciones de la operación.
     * @param onComplete Callback con el resultado de la aplicación contable.
     */
    fun aplicarCreditoAFactura(
        proveedorId: String,
        facturaDestinoId: String,
        consumos: List<ComandoOperacionCompras.ConsumoCreditoNota>,
        notas: String = "",
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (uiState.value.procesandoSaldoAFavor) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede aplicar créditos de proveedores.") }
            onComplete(Result.failure(IllegalStateException("Sin autorización de dinero/administración.")))
            return
        }
        val consumosStr = consumos.sortedBy { it.creditoId }
            .joinToString(";") { "${it.creditoId}:${it.monto}" }
        val huella = "$proveedorId|$facturaDestinoId|$consumosStr|$notas"
        val idIntento = if (ultimoEgresoSaldoIntentoId.isNotBlank() && huellaUltimoEgresoSaldo == huella) {
            ultimoEgresoSaldoIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoEgresoSaldoIntentoId = it
                huellaUltimoEgresoSaldo = huella
            }
        }

        uiState.update { it.copy(procesandoSaldoAFavor = true) }
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val usuarioEmail = SessionManager.email
        val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        scope.launch {
            try {
                val res = aplicarSaldoProveedor.aplicarCreditoFactura(
                    ComandoOperacionCompras.AplicarCreditoFactura(
                        operacionId = idIntento,
                        farmaciaId = clienteId,
                        sucursalId = sucursalId,
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = usuarioNombre,
                        proveedorId = proveedorId,
                        facturaDestinoId = facturaDestinoId,
                        consumosNotas = consumos,
                        notas = notas,
                        usuarioRol = SessionManager.rol
                    )
                )
                val result = when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.success(Unit)
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(IllegalStateException(res.motivo))
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        Result.failure(Exception(res.causa, res.error))
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(Exception(res.causa, res.error))
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> Result.failure(IllegalStateException(res.mensaje.ifBlank { "Aplicación de crédito en proceso." }))
                    is ResultadoOperacionFinanciera.Desconocido -> Result.failure(IllegalStateException(res.motivo.ifBlank { "Estado desconocido." }))
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Operación cancelada." }))
                    }
                }
                onComplete(result)
            } finally {
                uiState.update { it.copy(procesandoSaldoAFavor = false) }
            }
        }
    }

    /**
     * Registra un reembolso monetario recibido del proveedor amortizando el crédito a favor.
     *
     * @param proveedorId ID del proveedor que emite el reembolso.
     * @param comprobante Referencia o código del comprobante bancario del reintegro.
     * @param consumos Detalle opcional de qué notas de crédito fueron reembolsadas.
     * @param monto Monto total devuelto si no se especificaron consumos individuales.
     * @param motivo Explicación del reembolso.
     * @param onComplete Callback con el resultado.
     */
    fun registrarReembolsoCredito(
        proveedorId: String,
        comprobante: String,
        consumos: List<ComandoOperacionCompras.ConsumoCreditoNota> = emptyList(),
        monto: Double = 0.0,
        motivo: String = "",
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (uiState.value.procesandoSaldoAFavor) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede registrar reembolsos de proveedores.") }
            onComplete(Result.failure(IllegalStateException("Sin autorización de dinero/administración.")))
            return
        }
        val consumosStr = consumos.sortedBy { it.creditoId }
            .joinToString(";") { "${it.creditoId}:${it.monto}" }
        val montoTotal = if (consumos.isNotEmpty()) consumos.sumOf { it.monto } else monto
        val huella = "$proveedorId|$comprobante|$consumosStr|$montoTotal|$motivo"
        val idIntento = if (ultimoEgresoSaldoIntentoId.isNotBlank() && huellaUltimoEgresoSaldo == huella) {
            ultimoEgresoSaldoIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoEgresoSaldoIntentoId = it
                huellaUltimoEgresoSaldo = huella
            }
        }

        uiState.update { it.copy(procesandoSaldoAFavor = true) }
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val usuarioEmail = SessionManager.email
        val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        scope.launch {
            try {
                val res = aplicarSaldoProveedor.registrarReembolso(
                    ComandoOperacionCompras.RegistrarReembolsoSaldo(
                        operacionId = idIntento,
                        farmaciaId = clienteId,
                        sucursalId = sucursalId,
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = usuarioNombre,
                        proveedorId = proveedorId,
                        comprobante = comprobante,
                        consumosNotas = consumos,
                        monto = montoTotal,
                        motivo = motivo,
                        usuarioRol = SessionManager.rol
                    )
                )
                val result = when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.success(Unit)
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(IllegalStateException(res.motivo))
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        Result.failure(Exception(res.causa, res.error))
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(Exception(res.causa, res.error))
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> Result.failure(IllegalStateException(res.mensaje.ifBlank { "Reembolso en proceso." }))
                    is ResultadoOperacionFinanciera.Desconocido -> Result.failure(IllegalStateException(res.motivo.ifBlank { "Estado desconocido." }))
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Operación cancelada." }))
                    }
                }
                onComplete(result)
            } finally {
                uiState.update { it.copy(procesandoSaldoAFavor = false) }
            }
        }
    }

    /**
     * Declara un saldo a favor como irrecuperable o perdido (ej. proveedor quebrado o cese de operaciones).
     *
     * @param proveedorId ID del proveedor.
     * @param monto Monto monetario a dar de baja contable.
     * @param motivo Justificación obligatoria de la pérdida.
     * @param consumos Notas de crédito específicas amortizadas.
     * @param onComplete Callback con el resultado.
     */
    fun declararSaldoPerdido(
        proveedorId: String,
        monto: Double,
        motivo: String,
        consumos: List<ComandoOperacionCompras.ConsumoCreditoNota> = emptyList(),
        onComplete: (Result<Unit>) -> Unit
    ) {
        if (uiState.value.procesandoSaldoAFavor) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede declarar un saldo como perdido.") }
            onComplete(Result.failure(IllegalStateException("Sin autorización de dinero/administración.")))
            return
        }
        val consumosStr = consumos.sortedBy { it.creditoId }
            .joinToString(";") { "${it.creditoId}:${it.monto}" }
        val montoTotal = if (consumos.isNotEmpty()) consumos.sumOf { it.monto } else monto
        val huella = "$proveedorId|PERDIDO|$consumosStr|$montoTotal|$motivo"
        val idIntento = if (ultimoEgresoSaldoIntentoId.isNotBlank() && huellaUltimoEgresoSaldo == huella) {
            ultimoEgresoSaldoIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoEgresoSaldoIntentoId = it
                huellaUltimoEgresoSaldo = huella
            }
        }

        uiState.update { it.copy(procesandoSaldoAFavor = true) }
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val usuarioEmail = SessionManager.email
        val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        scope.launch {
            try {
                val res = aplicarSaldoProveedor.declararPerdida(
                    ComandoOperacionCompras.DeclararPerdidaSaldo(
                        operacionId = idIntento,
                        farmaciaId = clienteId,
                        sucursalId = sucursalId,
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = usuarioNombre,
                        proveedorId = proveedorId,
                        monto = montoTotal,
                        motivo = motivo,
                        consumosNotas = consumos,
                        usuarioRol = SessionManager.rol
                    )
                )
                val result = when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.success(Unit)
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(IllegalStateException(res.motivo))
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        Result.failure(Exception(res.causa, res.error))
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(Exception(res.causa, res.error))
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> Result.failure(IllegalStateException(res.mensaje.ifBlank { "Operación de saldo en proceso." }))
                    is ResultadoOperacionFinanciera.Desconocido -> Result.failure(IllegalStateException(res.motivo.ifBlank { "Estado desconocido de saldo." }))
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        ultimoEgresoSaldoIntentoId = ""
                        huellaUltimoEgresoSaldo = ""
                        Result.failure(IllegalStateException(res.motivo.ifBlank { "Operación de saldo cancelada." }))
                    }
                }
                onComplete(result)
            } finally {
                uiState.update { it.copy(procesandoSaldoAFavor = false) }
            }
        }
    }

    /**
     * Limpia huellas y banderas de procesamiento en vuelo por cambio de contexto de sucursal.
     */
    fun limpiarPorCambioDeSucursal() {
        uiState.update { it.copy(procesandoSaldoAFavor = false) }
        ultimoEgresoSaldoIntentoId = ""
        huellaUltimoEgresoSaldo = ""
    }
}
