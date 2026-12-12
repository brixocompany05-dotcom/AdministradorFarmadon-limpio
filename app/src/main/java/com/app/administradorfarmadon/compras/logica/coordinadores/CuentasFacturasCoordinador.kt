package com.app.administradorfarmadon.compras.logica.coordinadores

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.casos.AplicarAbonoFactura
import com.app.administradorfarmadon.compras.casos.AplicarAnulacionAbonoFactura
import com.app.administradorfarmadon.compras.casos.AplicarAnulacionFactura
import com.app.administradorfarmadon.compras.casos.AplicarNotaCreditoFactura
import com.app.administradorfarmadon.compras.casos.AplicarProrrogaVencimiento
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.ComprasHelper
import com.app.administradorfarmadon.compras.logica.ComprasUiState
import com.app.administradorfarmadon.compras.logica.LineaAnulacionVista
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.logica.saldoYaAcreditadoPorNotas
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinador de Cuentas por Pagar y operaciones financieras sobre facturas (R5.1, R9, R14).
 *
 * Responsabilidad única:
 * Centraliza abonos de pago, prórrogas de vencimiento, emisión de notas de crédito
 * y el flujo de anulación integral de facturas de compra.
 */
class CuentasFacturasCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val generacionContexto: AtomicInteger,
    private val inventarioRepository: InventarioFirestoreRepository,
    private val aplicarAbono: AplicarAbonoFactura,
    private val aplicarAnulacionAbono: AplicarAnulacionAbonoFactura,
    private val aplicarNotaCredito: AplicarNotaCreditoFactura,
    private val aplicarAnulacion: AplicarAnulacionFactura,
    private val aplicarProrroga: AplicarProrrogaVencimiento
) {
    private var ultimoAbonoIntentoId: String = ""
    private var huellaUltimoAbono: String = ""
    private var ultimoNotaIntentoId: String = ""
    private var huellaUltimoNota: String = ""
    private var ultimoAnulacionIntentoId: String = ""
    private var huellaUltimoAnulacion: String = ""
    private var ultimoProrrogaIntentoId: String = ""
    private var huellaUltimoProrroga: String = ""

    private val esUsuarioAutorizadoPlata: Boolean
        get() = com.app.administradorfarmadon.compartido.logica.PuertaDueno.puedeOperarDinero(SessionManager.rol)

    /**
     * Establece el identificador de la factura activa seleccionada para detalle e inspección contable.
     *
     * @param facturaId Identificador único de la factura de compra en Firestore.
     */
    fun seleccionarFactura(facturaId: String) {
        uiState.update { it.copy(facturaSeleccionadaId = facturaId) }
    }

    /**
     * Deselecciona la factura activa cuando esta es retirada remotamente o eliminada de la base de datos.
     */
    fun deseleccionarFacturaPorRetiroRemoto() {
        uiState.update {
            it.copy(
                facturaSeleccionadaId = null,
                mensajeInfo = "El comprobante ya no existe en el sistema."
            )
        }
    }

    /**
     * Aplica el filtro de estado financiero sobre el listado de facturas en pantalla.
     *
     * @param filtro Criterio de filtro ("TODAS", "PENDIENTES", "VENCIDAS", "PAGADAS").
     */
    fun setFiltroEstadoFactura(filtro: String) {
        uiState.update { it.copy(filtroEstadoFactura = filtro) }
    }

    /**
     * Abre el diálogo de registro de abono o liquidación total para la factura indicada.
     *
     * @param factura Documento comercial sobre el cual se registrará el pago.
     */
    fun abrirDialogoAbono(factura: FacturaCompra) {
        if (!esUsuarioAutorizadoPlata) {
            uiState.update {
                it.copy(mensajeError = "Solo el dueño o administración puede registrar abonos y pagos de facturas.")
            }
            return
        }
        uiState.update {
            it.copy(
                mostrarDialogoAbono = true,
                facturaParaAbonarId = factura.id,
                mensajeError = null,
                errorAbono = null
            )
        }
    }

    /**
     * Cierra el diálogo de abono descartando cualquier cambio no confirmado.
     */
    fun cerrarDialogoAbono() {
        if (uiState.value.procesandoPago) return
        uiState.update {
            it.copy(
                mostrarDialogoAbono = false,
                facturaParaAbonarId = null,
                mensajeError = null,
                errorAbono = null
            )
        }
    }

    /**
     * Cierra el diálogo de abono informando a la persona sobre una invalidación concurrente (R18 / R19).
     *
     * @param mensaje Causa de negocio o motivo por el que se cerró el diálogo.
     */
    fun cerrarDialogoAbonoConExplicacion(mensaje: String) {
        if (uiState.value.procesandoPago) return
        uiState.update {
            it.copy(
                mostrarDialogoAbono = false,
                facturaParaAbonarId = null,
                mensajeInfo = mensaje,
                mensajeError = null,
                errorAbono = null
            )
        }
    }

    /**
     * Registra un abono parcial o liquidación total contra una factura de compra (R9, R14, R25).
     *
     * Valida autorización de dinero, idempotencia durable por huella y ejecuta la transacción
     * atómica actualizando saldos, estados y el journal contable.
     *
     * @param facturaId ID de la factura de compra destino.
     * @param monto Total del dinero a abonar.
     * @param metodoPago Nombre del método de pago principal.
     * @param numeroOperacion Referencia o número de operación del pago.
     * @param pagos Desglose de pagos mixtos (si aplica).
     */
    fun registrarAbonoFactura(
        facturaId: String,
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        pagos: List<PagoDetalle> = emptyList()
    ) {
        if (uiState.value.procesandoPago) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update { it.copy(errorAbono = "Solo el dueño o administración puede registrar abonos y pagos de facturas.") }
            return
        }

        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val emailCapturado = SessionManager.email

        val huellaActual = CalculoFinancieroFactura.generarHuellaAbono(
            monto = monto,
            metodoPago = metodoPago,
            numeroOperacion = numeroOperacion,
            pagos = pagos,
            usuarioEmail = emailCapturado,
            notas = ""
        )
        val idIntento = if (ultimoAbonoIntentoId.isNotBlank() && huellaUltimoAbono == huellaActual) {
            ultimoAbonoIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoAbonoIntentoId = it
                huellaUltimoAbono = huellaActual
            }
        }

        uiState.update {
            it.copy(procesandoPago = true, errorAbono = null, mensajeError = null, mensajeExito = null, mensajeInfo = null)
        }
        scope.launch {
            val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }
            val usuarioEmail = emailCapturado.ifBlank { "" }

            val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
                operacionId = idIntento,
                farmaciaId = farmaciaCapturada,
                sucursalId = sucursalCapturada,
                usuarioEmail = usuarioEmail,
                usuarioNombre = usuarioNombre,
                facturaId = facturaId,
                monto = monto,
                metodoPago = metodoPago,
                numeroOperacion = numeroOperacion,
                pagos = pagos,
                notas = ""
            )
            val res = aplicarAbono.ejecutar(cmd)

            if (farmaciaCapturada != SessionManager.clienteIdGarantizado || sucursalCapturada != SessionManager.sucursalIdEfectiva) {
                uiState.update { it.copy(procesandoPago = false) }
                return@launch
            }

            when (res) {
                is ResultadoOperacionFinanciera.Aplicada -> {
                    ultimoAbonoIntentoId = ""
                    huellaUltimoAbono = ""
                    val montoStr = String.format(Locale.US, "%.2f", monto)
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            mostrarDialogoAbono = false,
                            facturaParaAbonarId = null,
                            errorAbono = null,
                            mensajeExito = " Abono de ${SessionManager.monedaSimboloEfectivo} $montoStr registrado con éxito."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.YaAplicada -> {
                    ultimoAbonoIntentoId = ""
                    huellaUltimoAbono = ""
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            mostrarDialogoAbono = false,
                            facturaParaAbonarId = null,
                            errorAbono = null,
                            mensajeInfo = "Ese pago ya estaba registrado; no se sumó de nuevo."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Conflicto -> {
                    ultimoAbonoIntentoId = ""
                    huellaUltimoAbono = ""
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            errorAbono = "Conflicto en la operación de pago: ${res.motivo}"
                        )
                    }
                }
                is ResultadoOperacionFinanciera.ErrorReintentable -> {
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            errorAbono = "Firebase no confirmó el abono por un problema de conexión. Reintenta el mismo pago; no se duplicará. Detalle: ${res.causa}"
                        )
                    }
                }
                is ResultadoOperacionFinanciera.ErrorPermanente -> {
                    ultimoAbonoIntentoId = ""
                    huellaUltimoAbono = ""
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            errorAbono = "No se pudo registrar el abono: ${res.causa}"
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Pendiente -> {
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            mensajeInfo = res.mensaje.ifBlank { "El abono se encuentra en proceso." }
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Desconocido -> {
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            errorAbono = "Estado incierto tras fallo de conexión: ${res.motivo}. Conserva el comprobante antes de reintentar."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Cancelada -> {
                    ultimoAbonoIntentoId = ""
                    huellaUltimoAbono = ""
                    uiState.update {
                        it.copy(
                            procesandoPago = false,
                            mensajeInfo = "Abono cancelado: ${res.motivo}"
                        )
                    }
                }
            }
        }
    }

    /**
     * Anula de forma auditada un pago registrado por error (R3, R9, R25).
     *
     * El abono original no se borra: queda marcado como anulado con responsable,
     * fecha y motivo. La factura y la recepción vuelven al saldo real; luego la
     * persona puede registrar el pago correcto desde el flujo normal.
     *
     * @param facturaId Factura que contiene el pago.
     * @param abonoId Identificador del pago a anular.
     * @param motivo Explicación auditable de la corrección.
     */
    fun anularAbonoFactura(
        facturaId: String,
        abonoId: String,
        motivo: String = ""
    ) {
        if (uiState.value.procesandoPago) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update {
                it.copy(mensajeError = "Solo el dueño o administración puede anular pagos de facturas.")
            }
            return
        }
        if (facturaId.isBlank() || abonoId.isBlank()) return

        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val emailCapturado = SessionManager.email
        val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }
        val motivoFinal = motivo.trim().ifBlank { "Corrección de pago registrado por error" }

        val cmd = ComandoOperacionCompras.AnularAbonoFactura(
            operacionId = "anular-abono-$abonoId",
            farmaciaId = farmaciaCapturada,
            sucursalId = sucursalCapturada,
            usuarioEmail = emailCapturado,
            usuarioNombre = usuarioNombre,
            facturaId = facturaId,
            abonoId = abonoId,
            motivo = motivoFinal
        )

        uiState.update {
            it.copy(
                procesandoPago = true,
                mensajeError = null,
                mensajeExito = null,
                mensajeInfo = null,
                errorAbono = null
            )
        }
        scope.launch {
            val res = aplicarAnulacionAbono.ejecutar(cmd)

            if (farmaciaCapturada != SessionManager.clienteIdGarantizado ||
                sucursalCapturada != SessionManager.sucursalIdEfectiva
            ) {
                uiState.update { it.copy(procesandoPago = false) }
                return@launch
            }

            when (res) {
                is ResultadoOperacionFinanciera.Aplicada -> uiState.update {
                    it.copy(procesandoPago = false, mensajeExito = res.mensaje)
                }
                is ResultadoOperacionFinanciera.YaAplicada -> uiState.update {
                    it.copy(procesandoPago = false, mensajeInfo = res.mensaje)
                }
                is ResultadoOperacionFinanciera.Conflicto -> uiState.update {
                    it.copy(
                        procesandoPago = false,
                        mensajeError = "El pago cambió mientras lo anulabas: ${res.motivo}"
                    )
                }
                is ResultadoOperacionFinanciera.ErrorReintentable -> uiState.update {
                    it.copy(
                        procesandoPago = false,
                        mensajeError = "No se confirmó la anulación por conexión. Reintenta; el pago no se duplicará. Detalle: ${res.causa}"
                    )
                }
                is ResultadoOperacionFinanciera.ErrorPermanente -> uiState.update {
                    it.copy(procesandoPago = false, mensajeError = res.causa)
                }
                is ResultadoOperacionFinanciera.Pendiente -> uiState.update {
                    it.copy(
                        procesandoPago = false,
                        mensajeInfo = res.mensaje.ifBlank { "La anulación se encuentra en proceso." }
                    )
                }
                is ResultadoOperacionFinanciera.Desconocido -> uiState.update {
                    it.copy(
                        procesandoPago = false,
                        mensajeError = "Estado incierto de la anulación: ${res.motivo}. Revisa la factura antes de reintentar."
                    )
                }
                is ResultadoOperacionFinanciera.Cancelada -> uiState.update {
                    it.copy(procesandoPago = false, mensajeInfo = res.motivo)
                }
            }
        }
    }

    /**
     * Abre el diálogo modal para prorrogar la fecha de vencimiento de pago de una factura a crédito.
     *
     * @param factura Documento comercial cuyo vencimiento será postergado.
     */
    fun abrirDialogoProrroga(factura: FacturaCompra) {
        if (!esUsuarioAutorizadoPlata) {
            uiState.update {
                it.copy(mensajeError = "Solo el dueño o administración puede prorrogar vencimientos.")
            }
            return
        }
        uiState.update {
            it.copy(
                mostrarDialogoProrroga = true,
                facturaParaProrrogaId = factura.id,
                mensajeError = null,
                errorProrroga = null
            )
        }
    }

    /**
     * Cierra el diálogo de prórroga de vencimiento limpiando errores residuales.
     */
    fun cerrarDialogoProrroga() {
        if (uiState.value.procesandoProrroga) return
        uiState.update {
            it.copy(
                mostrarDialogoProrroga = false,
                facturaParaProrrogaId = null,
                mensajeError = null,
                errorProrroga = null
            )
        }
    }

    /**
     * Aplica la prórroga de fecha de vencimiento sobre una factura a crédito (R1, R14, R19).
     *
     * Desacopla cualquier mensaje de error en [ComprasUiState.errorProrroga] para que sea visible
     * directamente en el diálogo sin afectar el bus global de notificaciones.
     *
     * @param facturaId ID de la factura de compra a prorrogar.
     * @param nuevaFechaVencimiento Nueva fecha acordada en formato legible (dd/MM/yyyy).
     * @param motivo Justificación obligatoria del nuevo plazo otorgado por el proveedor.
     */
    fun prorrogarVencimientoFactura(facturaId: String, nuevaFechaVencimiento: String, motivo: String = "") {
        if (uiState.value.procesandoProrroga) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update {
                it.copy(errorProrroga = "Solo el dueño o administración puede prorrogar vencimientos.")
            }
            return
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val rolCapturado = SessionManager.rol
        val emailCapturado = SessionManager.email
        val nombreCapturado = SessionManager.nombreUsuario

        val huellaActual = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "",
            farmaciaId = farmaciaCapturada,
            sucursalId = sucursalCapturada,
            usuarioEmail = emailCapturado,
            usuarioNombre = nombreCapturado,
            usuarioRol = rolCapturado,
            facturaId = facturaId,
            nuevaFechaVencimiento = nuevaFechaVencimiento,
            motivo = motivo
        ).calcularPayloadHuella()

        val opId = if (ultimoProrrogaIntentoId.isNotBlank() && huellaUltimoProrroga == huellaActual) {
            ultimoProrrogaIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoProrrogaIntentoId = it
                huellaUltimoProrroga = huellaActual
            }
        }

        uiState.update { it.copy(procesandoProrroga = true, errorProrroga = null) }
        scope.launch {
            val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
                operacionId = opId,
                farmaciaId = farmaciaCapturada,
                sucursalId = sucursalCapturada,
                usuarioEmail = emailCapturado,
                usuarioNombre = nombreCapturado,
                usuarioRol = rolCapturado,
                facturaId = facturaId,
                nuevaFechaVencimiento = nuevaFechaVencimiento,
                motivo = motivo
            )
            val res = aplicarProrroga.ejecutar(cmd)
            when (res) {
                is ResultadoOperacionFinanciera.Aplicada,
                is ResultadoOperacionFinanciera.YaAplicada -> {
                    ultimoProrrogaIntentoId = ""
                    huellaUltimoProrroga = ""
                    uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            mostrarDialogoProrroga = false,
                            facturaParaProrrogaId = null,
                            errorProrroga = null,
                            mensajeExito = "Fecha de vencimiento prorrogada a $nuevaFechaVencimiento."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Conflicto -> {
                    ultimoProrrogaIntentoId = ""
                    huellaUltimoProrroga = ""
                    uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            errorProrroga = "Conflicto al prorrogar vencimiento: ${res.motivo}"
                        )
                    }
                }
                is ResultadoOperacionFinanciera.ErrorReintentable -> {
                    uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            errorProrroga = "Error de conexión al prorrogar vencimiento: ${res.causa}. Reintenta."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.ErrorPermanente -> {
                    ultimoProrrogaIntentoId = ""
                    huellaUltimoProrroga = ""
                    uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            errorProrroga = res.causa
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Pendiente -> {
                    uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            mensajeInfo = res.mensaje.ifBlank { "La prórroga se encuentra en proceso." }
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Desconocido -> {
                    uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            errorProrroga = "Estado de prórroga no confirmado: ${res.motivo}. Verifica la fecha antes de reintentar."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Cancelada -> {
                    ultimoProrrogaIntentoId = ""
                    huellaUltimoProrroga = ""
                    uiState.update {
                        it.copy(
                            procesandoProrroga = false,
                            mensajeInfo = "Prórroga cancelada: ${res.motivo}"
                        )
                    }
                }
            }
        }
    }

    /**
     * Abre el diálogo modal de emisión y registro de nota de crédito para la factura seleccionada.
     *
     * @param factura Documento comercial sobre el cual se aplicará el ajuste por nota de crédito.
     */
    fun abrirDialogoNotaCredito(factura: FacturaCompra) {
        if (!esUsuarioAutorizadoPlata) {
            uiState.update {
                it.copy(mensajeError = "Solo el dueño o administración puede registrar notas de crédito.")
            }
            return
        }
        uiState.update {
            it.copy(
                mostrarDialogoNotaCredito = true,
                facturaParaNotaCreditoId = factura.id,
                mensajeError = null,
                errorNotaCredito = null
            )
        }
    }

    /**
     * Cierra el diálogo de nota de crédito descartando cualquier dato no guardado.
     */
    fun cerrarDialogoNotaCredito() {
        if (uiState.value.procesandoNotaCredito) return
        uiState.update {
            it.copy(
                mostrarDialogoNotaCredito = false,
                facturaParaNotaCreditoId = null,
                errorNotaCredito = null
            )
        }
    }

    /**
     * Registra un ajuste de factura por nota de crédito emitida por el proveedor (R3, R9, R14).
     *
     * @param facturaId ID de la factura afectada.
     * @param numeroDocumento Número oficial impreso en la nota de crédito física o electrónica.
     * @param monto Importe monetario a deducir de la deuda de papel.
     * @param motivo Justificación comercial o fiscal de la emisión.
     */
    fun registrarNotaCredito(
        facturaId: String,
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        productoId: String = "",
        productoNombre: String = "",
        loteNumero: String = "",
        cantidad: Double = 0.0,
        lineas: List<ComandoOperacionCompras.LineaNotaCredito> = emptyList()
    ) {
        if (uiState.value.procesandoNotaCredito) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update {
                it.copy(errorNotaCredito = "Solo el dueño o administración puede registrar notas de crédito. Pídele ayuda a un usuario de administración.")
            }
            return
        }

        val huellaActual = ComprasHelper.huellaNotaCredito(
            facturaId = facturaId,
            numeroDocumento = numeroDocumento,
            monto = monto,
            motivo = motivo,
            productoId = productoId,
            loteNumero = loteNumero,
            cantidad = cantidad,
            lineas = lineas
        )
        val idIntento = if (ultimoNotaIntentoId.isNotBlank() && huellaUltimoNota == huellaActual) {
            ultimoNotaIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoNotaIntentoId = it
                huellaUltimoNota = huellaActual
            }
        }

        uiState.update {
            it.copy(
                procesandoNotaCredito = true,
                mensajeError = null,
                mensajeExito = null,
                mensajeInfo = null,
                errorNotaCredito = null
            )
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        scope.launch {
            val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }
            val usuarioEmail = SessionManager.email
            val cmd = ComandoOperacionCompras.RegistrarNotaCreditoFactura(
                operacionId = idIntento,
                farmaciaId = farmaciaCapturada,
                sucursalId = sucursalCapturada,
                usuarioEmail = usuarioEmail,
                usuarioNombre = usuarioNombre,
                facturaId = facturaId,
                numeroDocumento = numeroDocumento,
                monto = monto,
                motivo = motivo,
                productoId = productoId,
                productoNombre = productoNombre,
                loteNumero = loteNumero,
                cantidad = cantidad,
                lineas = lineas,
                usuarioRol = SessionManager.rol
            )
            val res = aplicarNotaCredito.ejecutar(cmd)

            if (farmaciaCapturada != SessionManager.clienteIdGarantizado || sucursalCapturada != SessionManager.sucursalIdEfectiva) {
                uiState.update { it.copy(procesandoNotaCredito = false) }
                return@launch
            }

            when (res) {
                is ResultadoOperacionFinanciera.Aplicada -> {
                    ultimoNotaIntentoId = ""
                    huellaUltimoNota = ""
                    val montoStr = String.format(Locale.US, "%.2f", monto)
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            mostrarDialogoNotaCredito = false,
                            facturaParaNotaCreditoId = null,
                            errorNotaCredito = null,
                            mensajeExito = "Nota de crédito $numeroDocumento por ${SessionManager.monedaSimboloEfectivo} $montoStr registrada."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.YaAplicada -> {
                    ultimoNotaIntentoId = ""
                    huellaUltimoNota = ""
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            mostrarDialogoNotaCredito = false,
                            facturaParaNotaCreditoId = null,
                            errorNotaCredito = null,
                            mensajeInfo = "La nota de crédito $numeroDocumento ya estaba registrada; no se aplicó de nuevo."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Conflicto -> {
                    ultimoNotaIntentoId = ""
                    huellaUltimoNota = ""
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            errorNotaCredito = "Conflicto al registrar nota de crédito: ${res.motivo}"
                        )
                    }
                }
                is ResultadoOperacionFinanciera.ErrorReintentable -> {
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            errorNotaCredito = "Error de conexión al registrar la nota de crédito. Puedes reintentar sin duplicar: ${res.causa}"
                        )
                    }
                }
                is ResultadoOperacionFinanciera.ErrorPermanente -> {
                    ultimoNotaIntentoId = ""
                    huellaUltimoNota = ""
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            errorNotaCredito = "No se pudo registrar la nota de crédito: ${res.causa}"
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Pendiente -> {
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            mensajeInfo = res.mensaje.ifBlank { "La nota de crédito se encuentra en proceso." }
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Desconocido -> {
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            errorNotaCredito = "Estado de nota de crédito no confirmado: ${res.motivo}. Verifica la factura antes de reintentar."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Cancelada -> {
                    ultimoNotaIntentoId = ""
                    huellaUltimoNota = ""
                    uiState.update {
                        it.copy(
                            procesandoNotaCredito = false,
                            mensajeInfo = "Nota de crédito cancelada: ${res.motivo}"
                        )
                    }
                }
            }
        }
    }

    /**
     * Abre el diálogo de anulación integral de factura de compra (R1, R3, R9, R25).
     *
     * Valida permisos ejecutivos de dinero, fija [ComprasUiState.facturaParaAnularId] como SSOT
     * y precarga las líneas de stock del estante físico para conciliación transparente.
     *
     * @param factura Documento comercial a anular.
     */
    fun abrirDialogoAnularFactura(factura: FacturaCompra) {
        if (!esUsuarioAutorizadoPlata) {
            uiState.update {
                it.copy(mensajeError = "Solo el dueño o un encargado puede anular facturas. Pídele ayuda al dueño.")
            }
            return
        }
        uiState.update {
            it.copy(
                mostrarDialogoAnulacion = true,
                facturaParaAnularId = factura.id,
                procesandoAnulacion = false,
                cargandoLineasAnulacion = true,
                lineasAnulacion = emptyList(),
                mensajeError = null,
                errorAnulacion = null
            )
        }
        val farmaciaCtx = SessionManager.clienteIdGarantizado
        val sucursalCtx = SessionManager.sucursalIdEfectiva
        val generacionCtx = generacionContexto.get()
        scope.launch {
            try {
                val lotesPorProducto = try {
                    inventarioRepository.leerLotesFrescos(
                        farmaciaId = farmaciaCtx,
                        sucursalId = sucursalCtx,
                        productoIds = factura.items.map { it.productoId }
                    ).getOrThrow()
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    throw IllegalStateException("No se pudo leer el estante actual para comparar con la factura. Reintenta: ${e.message}")
                }
                if (generacionContexto.get() != generacionCtx ||
                    SessionManager.clienteIdGarantizado != farmaciaCtx ||
                    SessionManager.sucursalIdEfectiva != sucursalCtx
                ) return@launch
                val lineas = factura.items.map { item ->
                    val lotes = lotesPorProducto[item.productoId]
                    val productoExiste = lotes != null
                    val loteRes = lotes?.let { FechaVencimientoHelper.resolverLote(it, item.loteNumero) }
                    val loteData = loteRes?.second as? Map<*, *>
                    val disponible = ((loteData?.get("cantidad") as? Number)?.toDouble() ?: 0.0)
                        .coerceAtLeast(0.0)
                    val retenido = ((loteData?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0)
                        .coerceAtLeast(0.0)
                    val fisico = disponible + retenido
                    val devuelve = kotlin.math.min(item.cantidadTotal, fisico)
                    LineaAnulacionVista(
                        productoId = item.productoId,
                        productoNombre = item.productoNombre,
                        loteNumero = item.loteNumero,
                        vencimiento = loteData?.get("vencimiento") as? String ?: item.vencimiento,
                        entro = item.cantidadTotal,
                        hoy = disponible,
                        retenido = retenido,
                        devuelve = devuelve,
                        noVuelve = (item.cantidadTotal - devuelve).coerceAtLeast(0.0),
                        loteExiste = loteRes != null,
                        productoExiste = productoExiste
                    )
                }
                if (generacionContexto.get() != generacionCtx ||
                    SessionManager.clienteIdGarantizado != farmaciaCtx ||
                    SessionManager.sucursalIdEfectiva != sucursalCtx
                ) return@launch
                uiState.update { it.copy(cargandoLineasAnulacion = false, lineasAnulacion = lineas) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (generacionContexto.get() != generacionCtx ||
                    SessionManager.clienteIdGarantizado != farmaciaCtx ||
                    SessionManager.sucursalIdEfectiva != sucursalCtx
                ) return@launch
                uiState.update {
                    it.copy(
                        cargandoLineasAnulacion = false,
                        mostrarDialogoAnulacion = false,
                        facturaParaAnularId = null,
                        mensajeError = "No se pudo leer el inventario actual para comparar con la factura: ${e.message}"
                    )
                }
            }
        }
    }

    /**
     * Cierra el diálogo de anulación de factura limpiando las líneas de auditoría temporal.
     */
    fun cerrarDialogoAnularFactura() {
        if (uiState.value.procesandoAnulacion) return
        uiState.update {
            it.copy(
                mostrarDialogoAnulacion = false,
                facturaParaAnularId = null,
                lineasAnulacion = emptyList(),
                errorAnulacion = null
            )
        }
    }

    /**
     * Ejecuta la confirmación de anulación integral de la factura de compra (R1, R3, R9, R25).
     *
     * Anula el comprobante, reconcilia dinero pagado (saldo a favor, devolución recibida o pérdida),
     * actualiza o descuenta existencias físicas en lote/kardex según corresponda, y anula en cascada
     * los abonos asociados garantizando cero huérfanos.
     *
     * @param motivo Justificación obligatoria de la anulación.
     * @param respuestaPlata Destino del dinero pagado ("SALDO_A_FAVOR", "DEVOLUCION_RECIBIDA", "PERDIDA").
     * @param metodoDevolucion Método por el cual el proveedor reintegró el dinero (si aplica).
     * @param referenciaDevolucion Número de comprobante o referencia de la devolución (si aplica).
     * @param conDevolucion true para devolver mercadería física del estante; false para anulación administrativa sin tocar stock.
     */
    fun confirmarAnulacionFactura(
        motivo: String,
        respuestaPlata: String?,
        metodoDevolucion: String? = null,
        referenciaDevolucion: String? = null,
        conDevolucion: Boolean = true,
        devolverRetenidas: Boolean = false
    ) {
        val factura = uiState.value.facturaParaAnular ?: return
        if (uiState.value.procesandoAnulacion) return
        if (!esUsuarioAutorizadoPlata) {
            uiState.update { it.copy(mensajeError = "Solo el dueño o administración puede anular facturas.") }
            return
        }
        if (factura.esAnulada) {
            uiState.update { it.copy(errorAnulacion = "Esta factura ya fue anulada por otro usuario. Nada cambió.") }
            return
        }
        val plata = factura.plataPagadaEnFactura
        val yaAcreditadoVm = saldoYaAcreditadoPorNotas(
            uiState.value.proveedores.firstOrNull { it.id == factura.proveedorId }, factura.id
        )
        val plataADecidirVm = (plata - yaAcreditadoVm).coerceAtLeast(0.0)
        if (plataADecidirVm > 0.01) {
            if (!esUsuarioAutorizadoPlata) {
                uiState.update { it.copy(errorAnulacion = "Solo el dueño o administración puede anular una factura con dinero ya pagado. Pídele ayuda a un usuario de administración.") }
                return
            }
            if (respuestaPlata == null) {
                uiState.update { it.copy(errorAnulacion = "Indica qué pasa con el dinero ya pagado: saldo a favor, devolución recibida o pérdida. La plata no puede quedar a medias.") }
                return
            }
            if (respuestaPlata == "DEVOLUCION_RECIBIDA" && metodoDevolucion.isNullOrBlank()) {
                uiState.update { it.copy(errorAnulacion = "Indica en qué te devolvieron el dinero (efectivo, transferencia, cheque u otro).") }
                return
            }
        }
        val farmaciaCapturada = SessionManager.clienteIdGarantizado
        val sucursalCapturada = SessionManager.sucursalIdEfectiva
        val rolCapturado = SessionManager.rol
        val emailCapturado = SessionManager.email
        val nombreCapturado = SessionManager.nombreUsuario

        val huellaActual = ComandoOperacionCompras.AnularFactura(
            operacionId = "",
            farmaciaId = farmaciaCapturada,
            sucursalId = sucursalCapturada,
            usuarioEmail = emailCapturado,
            usuarioNombre = nombreCapturado,
            usuarioRol = rolCapturado,
            facturaId = factura.id,
            motivo = motivo,
            conDevolucion = conDevolucion,
            devolverRetenidas = devolverRetenidas,
            respuestaPlata = respuestaPlata ?: "",
            metodoDevolucion = metodoDevolucion.orEmpty(),
            referenciaDevolucion = referenciaDevolucion.orEmpty()
        ).calcularPayloadHuella()

        val opId = if (ultimoAnulacionIntentoId.isNotBlank() && huellaUltimoAnulacion == huellaActual) {
            ultimoAnulacionIntentoId
        } else {
            UUID.randomUUID().toString().also {
                ultimoAnulacionIntentoId = it
                huellaUltimoAnulacion = huellaActual
            }
        }
        uiState.update { it.copy(procesandoAnulacion = true, mensajeError = null, errorAnulacion = null) }
        scope.launch {
            val cmd = ComandoOperacionCompras.AnularFactura(
                operacionId = opId,
                farmaciaId = farmaciaCapturada,
                sucursalId = sucursalCapturada,
                usuarioEmail = emailCapturado,
                usuarioNombre = nombreCapturado,
                usuarioRol = rolCapturado,
                facturaId = factura.id,
                motivo = motivo,
                conDevolucion = conDevolucion,
                devolverRetenidas = devolverRetenidas,
                respuestaPlata = respuestaPlata ?: "",
                metodoDevolucion = metodoDevolucion.orEmpty(),
                referenciaDevolucion = referenciaDevolucion.orEmpty()
            )
            val res = aplicarAnulacion.ejecutar(cmd)
            when (res) {
                is ResultadoOperacionFinanciera.Aplicada -> {
                    ultimoAnulacionIntentoId = ""
                    huellaUltimoAnulacion = ""
                    uiState.update {
                        it.copy(
                            procesandoAnulacion = false,
                            mostrarDialogoAnulacion = false,
                            facturaParaAnularId = null,
                            lineasAnulacion = emptyList(),
                            errorAnulacion = null,
                            mensajeExito = res.mensaje
                        )
                    }
                }
                is ResultadoOperacionFinanciera.YaAplicada -> {
                    ultimoAnulacionIntentoId = ""
                    huellaUltimoAnulacion = ""
                    uiState.update {
                        it.copy(
                            procesandoAnulacion = false,
                            mostrarDialogoAnulacion = false,
                            facturaParaAnularId = null,
                            lineasAnulacion = emptyList(),
                            errorAnulacion = null,
                            mensajeExito = "La factura ya había sido anulada (por esta operación o por otro usuario). Nada cambió."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Conflicto -> {
                    ultimoAnulacionIntentoId = ""
                    huellaUltimoAnulacion = ""
                    uiState.update { it.copy(procesandoAnulacion = false, errorAnulacion = res.motivo) }
                }
                is ResultadoOperacionFinanciera.ErrorReintentable -> {
                    uiState.update { it.copy(procesandoAnulacion = false, errorAnulacion = "Error de conexión al anular factura: ${res.causa}. Reintenta.") }
                }
                is ResultadoOperacionFinanciera.ErrorPermanente -> {
                    ultimoAnulacionIntentoId = ""
                    huellaUltimoAnulacion = ""
                    uiState.update { it.copy(procesandoAnulacion = false, errorAnulacion = res.causa) }
                }
                is ResultadoOperacionFinanciera.Pendiente -> {
                    uiState.update {
                        it.copy(
                            procesandoAnulacion = false,
                            mensajeInfo = res.mensaje.ifBlank { "La anulación se encuentra en proceso." }
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Desconocido -> {
                    uiState.update {
                        it.copy(
                            procesandoAnulacion = false,
                            errorAnulacion = "Estado de anulación no confirmado: ${res.motivo}. Consulta el estado de la factura antes de reintentar."
                        )
                    }
                }
                is ResultadoOperacionFinanciera.Cancelada -> {
                    ultimoAnulacionIntentoId = ""
                    huellaUltimoAnulacion = ""
                    uiState.update {
                        it.copy(
                            procesandoAnulacion = false,
                            mensajeInfo = "Anulación cancelada: ${res.motivo}"
                        )
                    }
                }
            }
        }
    }

    /**
     * Limpia huellas y estados de intento en vuelo al cambiar de sucursal o cerrar sesión (R1).
     */
    fun limpiarPorCambioDeSucursal() {
        ultimoAbonoIntentoId = ""
        huellaUltimoAbono = ""
        ultimoNotaIntentoId = ""
        huellaUltimoNota = ""
        ultimoAnulacionIntentoId = ""
        huellaUltimoAnulacion = ""
        ultimoProrrogaIntentoId = ""
        huellaUltimoProrroga = ""
    }
}
