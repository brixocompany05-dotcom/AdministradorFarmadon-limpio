package com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Módulo especializado en la validación integral previa al cobro y en el ajuste
 * automático de líneas de pago para el Punto de Venta (POS).
 */
object ValidadorCobroPos {

    /**
     * Auto-ajusta las líneas de pago cuando cambia el total de la venta o cuando se agregan ítems.
     *
     * Regla de negocio (R22/F2): la línea de cobro NACE sola solo cuando la sede tiene un único
     * método activo. Con dos o más métodos la cajera debe elegir con un toque: así una venta
     * pagada por Yape nunca queda registrada como efectivo por descuido y la caja cuadra.
     *
     * Si ya existe una única línea digital (Yape/Plin/Tarjeta), se ajusta al total exacto.
     * Si es efectivo, respeta el monto ingresado por el cliente si cubre el total o lo completa si falta.
     */
    fun autoAjustarLineasPago(state: NuevaVentaUiState): NuevaVentaUiState {
        val total = state.total
        if (state.carrito.isEmpty()) {
            return state.copy(lineasPago = emptyList())
        }
        if (state.lineasPago.isEmpty()) {
            val unicoMetodo = state.metodosPagoDisponibles.singleOrNull() ?: return state
            val tipoMetodo = TIPOS_PAGO_FIJOS.firstOrNull { it.id == unicoMetodo.tipoId }
            val nombreMetodo = tipoMetodo?.nombre ?: unicoMetodo.tipoId
            return state.copy(
                lineasPago = listOf(
                    PagoVenta(
                        tipoId = unicoMetodo.tipoId,
                        instanciaId = unicoMetodo.id,
                        nombreMetodo = nombreMetodo,
                        monto = total,
                        numeroOperacion = ""
                    )
                )
            )
        }
        if (state.lineasPago.size == 1) {
            val unica = state.lineasPago.first()
            if (unica.tipoId == "EFECTIVO") {
                if (unica.monto < total - 0.009) {
                    return state.copy(
                        lineasPago = listOf(unica.copy(monto = total))
                    )
                }
            } else if (unica.monto != total) {
                return state.copy(
                    lineasPago = listOf(unica.copy(monto = total))
                )
            }
        }
        return state
    }

    /**
     * Una sola verdad de "¿se puede cobrar?": junta TODO lo que falta en una sola pasada.
     * Quien cobra muestra todo junto de una vez en vez de arrojar un error por cada toque.
     */
    fun motivosNoListoParaCobrar(
        estado: NuevaVentaUiState,
        validarPago: Boolean = false
    ): List<String> {
        val faltas = mutableListOf<String>()
        val checkTurno = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estado.estadoCaja,
            "cobrar o registrar ventas",
            SessionManager.idCajera
        )
        val turnoFallo = checkTurno.isFailure
        if (turnoFallo) {
            faltas.add(checkTurno.exceptionOrNull()?.message ?: "Tu turno no permite cobrar.")
        }
        if (!estado.checklist.todoListo) {
            faltas.add("Completar la configuración de la sede")
        }
        if (!turnoFallo) {
            if (!estado.cajaAbierta) {
                faltas.add("Abrir la caja en Cierre de Caja")
            }
            if (estado.estadoCaja.esDeJornadaAnterior()) {
                faltas.add("Cerrar la caja de ayer con su arqueo")
            }
        }


        if (estado.carrito.isEmpty()) {
            faltas.add("Agregar productos al carrito")
        }
        if (estado.carrito.any { it.productoId.startsWith("mock_") }) {
            faltas.add("Quitar los productos de prueba")
        }
        if (estado.hayProblemasDisponibilidad) {
            faltas.add("Retirar lo agotado o cambiar presentación")
        }

        val docCli = estado.cliente.numeroDocumento.filter { it.isDigit() }
        val tipoCli = estado.cliente.tipoDocumento.trim().uppercase()
        // Documento del país de la farmacia (R16): Perú DNI 8/RUC 11, resto su catálogo.
        val paisCobro = try {
            SessionManager.paisIso.trim().uppercase()
        } catch (_: Exception) { "" }
        val docLimpioPais = com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
            .normalizarDocumento(paisCobro, estado.cliente.numeroDocumento).trim()
        if (docLimpioPais.isNotBlank() && tipoCli != "NINGUNO" &&
            !PosDocumentoConfig.validaFormatoDocumento(tipoCli, docLimpioPais, paisCobro)
        ) {
            faltas.add("Corregir el documento (${PosDocumentoConfig.mensajeFormatoDocumento(paisCobro)})")
        }
        if (tipoCli == "RUC" && docLimpioPais.length == 11 && PosDocumentoConfig.esPeru(paisCobro) &&
            !PosDocumentoConfig.esRucValido(docLimpioPais)
        ) {
            faltas.add("El RUC no pasa la verificación (dígito inválido)")
        }

        // Documento obligatorio desde el umbral de la sede (piso SUNAT solo en Perú).
        val umbralDoc = estado.posConfig.documento.umbralDocumento(paisCobro)
        if (estado.cliente.esConsumidorFinal && estado.posConfig.documento.exigeDocumento(estado.total, paisCobro)) {
            val simCobro = try {
                SessionManager.monedaSimbolo.ifBlank { "S/" }
            } catch (_: Exception) { "S/" }
            faltas.add(
                "Agregar ${com.app.administradorfarmadon.organizacion.datos.CatalogoPaises.nombreDoc(paisCobro)} del cliente (ventas desde $simCobro ${
                    String.format(
                        Locale.US,
                        "%.2f",
                        umbralDoc
                    )
                } lo exigen)"
            )
        }

        if (estado.metodosPagoDisponibles.isEmpty()) {
            faltas.add("Activar un método de pago en Configuración")
        }
        // R22/F2: con varios métodos activos, nadie elige por la cajera. La venta
        // no se confirma hasta que ella toque con qué pagó el cliente.
        val sinMetodoElegido = validarPago &&
            estado.carrito.isNotEmpty() &&
            estado.lineasPago.none { it.monto > 0.009 } &&
            estado.metodosPagoDisponibles.size > 1
        if (sinMetodoElegido) {
            faltas.add("Selecciona el método de cobro")
        }
        if (estado.descuentoInvalido) {
            faltas.add("Ajustar el descuento (el total quedó en cero)")
        }
        if (estado.descuentoExcedeTope) {
            faltas.add("Bajar el descuento al tope de la sede")
        }
        if (validarPago && !sinMetodoElegido && estado.sumaPagos < estado.total - 0.009) {
            val simFalta = try {
                SessionManager.monedaSimbolo.ifBlank { "S/" }
            } catch (_: Exception) { "S/" }
            faltas.add(
                "Completar el pago (faltan $simFalta ${
                    String.format(
                        Locale.US,
                        "%.2f",
                        (estado.total - estado.sumaPagos).coerceAtLeast(0.0)
                    )
                })"
            )
        }
        if (estado.hayExcesoNoEfectivo) {
            faltas.add("Yape/Plin/Tarjeta no pueden pasar el total")
        }
        // Fiado: manda el interruptor maestro de la sede y el cupo del
        // cliente (la transacción revalida todo contra Firestore al cobrar).
        if (estado.montoFiadoCarritoCentimos > 0L) {
            when {
                !estado.posConfig.fiado.activo -> faltas.add("El fiado no está activado en esta sede")
                estado.cuentaCargando -> faltas.add("Verificando la cuenta del cliente…")
                estado.fiadoBloqueadoPorVencida -> faltas.add("Primero abona la deuda vencida del cliente")
                !estado.cuentaPermiteFiado -> faltas.add("Este cliente no tiene fiado habilitado")
                estado.fiadoExcedeLimite -> {
                    val simF = try { SessionManager.monedaSimbolo.ifBlank { "S/" } } catch (_: Exception) { "S/" }
                    faltas.add(
                        "El fiado supera el límite del cliente (disponible $simF ${
                            String.format(Locale.US, "%.2f", CuentaCorrienteReglas.montoDesdeCentimos(estado.cuentaDisponibleCentimos))
                        })"
                    )
                }
            }
        }
        return faltas
    }
}
