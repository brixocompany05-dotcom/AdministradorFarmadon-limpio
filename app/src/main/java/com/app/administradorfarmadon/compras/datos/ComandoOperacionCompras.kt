package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import java.util.Locale

/**
 * Contrato unificado de comandos de entrada para todas las operaciones que modifican
 * facturas, pagos, notas de crédito, pedidos, devoluciones y saldos a favor (R1, R3, R14).
 *
 * Cada comando encapsula:
 * 1. Contexto obligatorio de farmacia y sucursal (R1).
 * 2. Identificador unívoco de operación / intento para idempotencia (R14).
 * 3. Identidad del usuario responsable para auditoría.
 * 4. Datos del negocio completos para el cálculo determinista de la huella SHA-256.
 */
sealed interface ComandoOperacionCompras {
    val operacionId: String
    val farmaciaId: String
    val sucursalId: String
    val usuarioEmail: String
    val usuarioNombre: String
    val usuarioRol: String get() = ""

    fun calcularPayloadHuella(): String

    fun calcularHuella(): String =
        CalculoFinancieroFactura.sha256Hex(calcularPayloadHuella())

    data class RegistrarAbonoFactura(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val facturaId: String,
        val monto: Double,
        val metodoPago: String,
        val numeroOperacion: String = "",
        val pagos: List<PagoDetalle> = emptyList(),
        val notas: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            val listaPagos = if (pagos.isNotEmpty()) {
                pagos.map {
                    "${it.metodoPago.trim().uppercase()}:${String.format(Locale.US, "%.2f", it.monto)}:${it.numeroOperacion.trim().uppercase()}"
                }.sorted()
            } else {
                listOf("${metodoPago.trim().uppercase()}:${String.format(Locale.US, "%.2f", monto)}:${numeroOperacion.trim().uppercase()}")
            }
            val pagosStr = listaPagos.joinToString(";")
            return "REGISTRAR_ABONO|$farmaciaId|$sucursalId|$facturaId|${String.format(Locale.US, "%.2f", monto)}|$pagosStr|${usuarioEmail.trim().lowercase()}|${notas.trim()}"
        }
    }

    data class RegistrarNotaCreditoFactura(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val facturaId: String,
        val numeroDocumento: String,
        val monto: Double,
        val motivo: String,
        val productoId: String = "",
        val productoNombre: String = "",
        val loteNumero: String = "",
        val cantidad: Double = 0.0,
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "REGISTRAR_NC|$farmaciaId|$sucursalId|$facturaId|${numeroDocumento.trim().uppercase()}|${String.format(Locale.US, "%.2f", monto)}|${motivo.trim().uppercase()}|$productoId|${loteNumero.trim().uppercase()}|${String.format(Locale.US, "%.2f", cantidad)}"
        }
    }

    data class RegistrarDevolucionProveedor(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val productId: String,
        val loteNumero: String,
        val cantidadDevuelta: Double,
        val guiaRetiro: String,
        val motivo: String,
        val modalidadCompensacion: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "REGISTRAR_DEV_PROV|$farmaciaId|$sucursalId|${productId.trim()}|${loteNumero.trim().uppercase()}|${String.format(Locale.US, "%.2f", cantidadDevuelta)}|${guiaRetiro.trim().uppercase()}|${motivo.trim().uppercase()}|${modalidadCompensacion.trim().uppercase()}"
        }
    }

    data class AnularFactura(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val facturaId: String,
        val motivo: String,
        val conDevolucion: Boolean = true,
        val respuestaPlata: String = "",
        val metodoDevolucion: String = "",
        val referenciaDevolucion: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "ANULAR_FACTURA|$farmaciaId|$sucursalId|${facturaId.trim()}|${motivo.trim().uppercase()}|$conDevolucion|${respuestaPlata.trim().uppercase()}|${metodoDevolucion.trim().uppercase()}|${referenciaDevolucion.trim().uppercase()}"
        }
    }

    data class CorregirIngresoDirecto(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val productId: String,
        val loteNumero: String,
        val motivo: String,
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "CORREGIR_INGRESO_DIRECTO|$farmaciaId|$sucursalId|${productId.trim()}|${loteNumero.trim().uppercase()}|${motivo.trim().uppercase()}"
        }
    }

    data class IngresoNoCompra(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val productId: String,
        val productoNombre: String,
        val empaque: String,
        val loteNumero: String,
        val vencimiento: String,
        val cantidad: Double,
        val tipo: String, // MUESTRA | DONACION | SOBRANTE | INVENTARIO_INICIAL
        val motivo: String,
        val costoUnitario: Double = 0.0,
        val proveedorNombre: String = "",
        val proveedorId: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "INGRESO_NO_COMPRA|$farmaciaId|$sucursalId|${productId.trim()}|${loteNumero.trim().uppercase()}|$tipo|${String.format(Locale.US, "%.2f", cantidad)}|${vencimiento.trim()}|${String.format(Locale.US, "%.4f", costoUnitario)}|${motivo.trim().uppercase()}"
        }
    }

    data class SalidaAjuste(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val productId: String,
        val productoNombre: String,
        val loteNumero: String,
        val cantidad: Double,
        val tipo: String, // MERMA | PERDIDA | ERROR_INVENTARIO | VENCIDO | DANO
        val motivo: String,
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "SALIDA_AJUSTE|$farmaciaId|$sucursalId|${productId.trim()}|${loteNumero.trim().uppercase()}|$tipo|${String.format(Locale.US, "%.2f", cantidad)}|${motivo.trim().uppercase()}"
        }
    }

    data class RegistrarCanjeProducto(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val productId: String,
        val loteOrigenNumero: String,
        val cantidadCanjeada: Double,
        val nuevoLoteNumero: String,
        val nuevoVencimiento: String,
        val guiaCanje: String,
        val motivo: String,
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "CANJE_PRODUCTO|$farmaciaId|$sucursalId|${productId.trim()}|${loteOrigenNumero.trim().uppercase()}|${String.format(Locale.US, "%.2f", cantidadCanjeada)}|${nuevoLoteNumero.trim().uppercase()}|${nuevoVencimiento.trim()}|${guiaCanje.trim().uppercase()}|${motivo.trim().uppercase()}"
        }
    }

    data class ProrrogarVencimiento(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val facturaId: String,
        val nuevaFechaVencimiento: String,
        val motivo: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "PRORROGAR_VENCIMIENTO|$farmaciaId|$sucursalId|${facturaId.trim()}|${nuevaFechaVencimiento.trim()}|${motivo.trim().uppercase()}"
        }
    }

    data class MarcarRevisionFactura(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val facturaId: String,
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "MARCAR_REVISION|$farmaciaId|$sucursalId|${facturaId.trim()}|${usuarioEmail.trim().lowercase()}|${usuarioNombre.trim().uppercase()}"
        }
    }

    data class RecepcionPedido(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val posTerminalId: String = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.posTerminalId,
        val pedidoId: String,
        val numeroFactura: String,
        val condicionPago: String,
        val fechaVencimientoPago: String,
        val fechaEmisionPapel: String = "",
        val montoFactura: Double,
        val montoPagadoEnRecepcion: Double = 0.0,
        val metodoPago: String = "",
        val pagosRecepcion: List<PagoDetalle> = emptyList(),
        val saldoAFavorUsado: Double = 0.0,
        val items: List<ItemRecepcionEntrega>,
        val cerrarConAjuste: Boolean = false,
        val notasActa: String = "",
        val causaDiferencia: String = "",
        val detalleDiferencia: String = "",
        val faltantesDescartados: List<String> = emptyList(),
        val versionPedidoAlAbrir: Long? = null,
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            val itemsStr = items.sortedBy { it.productoId + it.loteNumero }
                .joinToString(";") { "${it.productoId}:${it.loteNumero}:${it.cantidadTotal}:${String.format(Locale.US, "%.2f", it.costoUnitarioReal)}" }
            val listaPagos = if (pagosRecepcion.isNotEmpty()) {
                pagosRecepcion.map {
                    "${it.metodoPago.trim().uppercase()}:${String.format(Locale.US, "%.2f", it.monto)}:${it.numeroOperacion.trim().uppercase()}"
                }.sorted()
            } else if (montoPagadoEnRecepcion > 0.0) {
                listOf("${metodoPago.trim().uppercase()}:${String.format(Locale.US, "%.2f", montoPagadoEnRecepcion)}:")
            } else {
                emptyList()
            }
            val pagosStr = listaPagos.joinToString(";")
            val faltantesStr = faltantesDescartados.sorted().joinToString(";")
            // La fecha de vencimiento entra en la huella porque cambia el contenido financiero.
            // La de emisión no entra: cuando queda vacía se completa con el día del asentado
            // y un reintento al día siguiente no debe parecer otra operación.
            return "RECEPCION_PEDIDO|$farmaciaId|$sucursalId|${pedidoId.trim()}|${numeroFactura.trim().uppercase()}|${condicionPago.trim().uppercase()}|${fechaVencimientoPago.trim()}|${String.format(Locale.US, "%.2f", montoFactura)}|${String.format(Locale.US, "%.2f", montoPagadoEnRecepcion)}|$pagosStr|${String.format(Locale.US, "%.2f", saldoAFavorUsado)}|$cerrarConAjuste|$itemsStr|${causaDiferencia.trim().uppercase()}|${detalleDiferencia.trim()}|$faltantesStr"
        }
    }

    data class AnexarFactura(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val pedidoId: String,
        val numeroFactura: String,
        val montoTotal: Double = 0.0,
        val condicionPago: String = "Crédito",
        val fechaVencimientoPago: String = "",
        val fechaEmisionPapel: String = "",
        val metodoPago: String = "",
        val numeroComprobantePago: String = "",
        val causaDiferencia: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            return "ANEXAR_FACTURA|$farmaciaId|$sucursalId|${pedidoId.trim()}|${numeroFactura.trim().uppercase()}|${String.format(Locale.US, "%.2f", montoTotal)}|${condicionPago.trim().uppercase()}|${fechaEmisionPapel.trim()}|${fechaVencimientoPago.trim()}|${metodoPago.trim().uppercase()}|${numeroComprobantePago.trim().uppercase()}|${causaDiferencia.trim().uppercase()}|${usuarioEmail.trim().lowercase()}"
        }
    }

    data class ConsumoCreditoNota(
        val creditoId: String,
        val notaCreditoId: String = "",
        val numeroDocumento: String = "",
        val monto: Double = 0.0
    )

    data class AplicarCreditoFactura(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val proveedorId: String,
        val facturaDestinoId: String,
        val consumosNotas: List<ConsumoCreditoNota>,
        val notas: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        val montoTotal: Double get() = consumosNotas.sumOf { it.monto }

        override fun calcularPayloadHuella(): String {
            val consumosStr = consumosNotas.sortedBy { it.creditoId }
                .joinToString(";") { "${it.creditoId.trim().uppercase()}:${String.format(Locale.US, "%.2f", it.monto)}" }
            return "APLICAR_CREDITO_FACTURA|$farmaciaId|$sucursalId|${proveedorId.trim()}|${facturaDestinoId.trim()}|$consumosStr|${notas.trim()}"
        }
    }

    data class RegistrarReembolsoSaldo(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val proveedorId: String,
        val comprobante: String,
        val consumosNotas: List<ConsumoCreditoNota> = emptyList(),
        val monto: Double = 0.0,
        val motivo: String = "",
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        val montoTotal: Double get() = if (consumosNotas.isNotEmpty()) consumosNotas.sumOf { it.monto } else monto

        override fun calcularPayloadHuella(): String {
            val consumosStr = consumosNotas.sortedBy { it.creditoId }
                .joinToString(";") { "${it.creditoId.trim().uppercase()}:${String.format(Locale.US, "%.2f", it.monto)}" }
            return "REGISTRAR_REEMBOLSO|$farmaciaId|$sucursalId|${proveedorId.trim()}|${String.format(Locale.US, "%.2f", montoTotal)}|${comprobante.trim().uppercase()}|$consumosStr|${motivo.trim().uppercase()}"
        }
    }

    data class DeclararPerdidaSaldo(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val proveedorId: String,
        val monto: Double,
        val motivo: String,
        val consumosNotas: List<ConsumoCreditoNota> = emptyList(),
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        val montoTotal: Double get() = if (consumosNotas.isNotEmpty()) consumosNotas.sumOf { it.monto } else monto

        override fun calcularPayloadHuella(): String {
            val consumosStr = consumosNotas.sortedBy { it.creditoId }
                .joinToString(";") { "${it.creditoId.trim().uppercase()}:${String.format(Locale.US, "%.2f", it.monto)}" }
            return "PERDIDA_SALDO|$farmaciaId|$sucursalId|${proveedorId.trim()}|${String.format(Locale.US, "%.2f", montoTotal)}|$consumosStr|${motivo.trim().uppercase()}"
        }
    }

    data class DescartarFaltantesPedido(
        override val operacionId: String,
        override val farmaciaId: String,
        override val sucursalId: String,
        override val usuarioEmail: String,
        override val usuarioNombre: String,
        val pedidoId: String,
        val productoIds: List<String>,
        override val usuarioRol: String = ""
    ) : ComandoOperacionCompras {
        override fun calcularPayloadHuella(): String {
            val productosStr = productoIds.sorted().joinToString(";")
            return "DESCARTAR_FALTANTES|$farmaciaId|$sucursalId|${pedidoId.trim()}|$productosStr|${usuarioEmail.trim().lowercase()}"
        }
    }
}
