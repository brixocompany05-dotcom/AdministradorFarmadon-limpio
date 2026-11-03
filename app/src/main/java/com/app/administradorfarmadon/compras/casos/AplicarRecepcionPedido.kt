package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.RecepcionPedidoHandler
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale

/**
 * PUERTA CANÓNICA: AplicarRecepcionPedido (R1, R3, R5.1, R13, R14).
 * Única entrada pública autorizada para asentar entregas de mercadería contra órdenes de compra,
 * garantizando el ingreso físico a stock, Kardex, factura en cuentas por pagar y cierre/actualización de orden.
 */
class AplicarRecepcionPedido(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.RecepcionPedido
    ): ResultadoOperacionFinanciera {
        // 1. Validar aislamiento y contexto de sede (R1)
        val contextoRes = OperacionComprasContexto.validar(comando)
        if (contextoRes.isFailure) {
            val err = contextoRes.exceptionOrNull() ?: IllegalStateException("Contexto inválido.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, err.message ?: "Contexto de operación inválido.")
        }

        // 2. Comprobar autorización existente si la recepción incluye dinero o saldo a favor
        val hayDinero = CalculoFinancieroFactura.tieneImporte(comando.montoPagadoEnRecepcion) ||
            comando.pagosRecepcion.isNotEmpty() ||
            CalculoFinancieroFactura.tieneImporte(comando.saldoAFavorUsado)
        if (hayDinero && !PuertaDueno.puedeOperarDinero(SessionManager.rol)) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalStateException("No tienes autorización para registrar pagos o aplicar saldo a favor."),
                "No tienes autorización para registrar pagos o aplicar saldo a favor."
            )
        }

        // 3. Reglas de negocio sobre condición de comprobante y pago
        val numFacturaLimpio = comando.numeroFactura.trim().uppercase()
        val esSC = numFacturaLimpio.isBlank() || RecepcionMercaderiaEstado.esSinComprobante(numFacturaLimpio)
        if (esSC && hayDinero) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Un comprobante sin factura (S/C) no admite pagos ni aplicación de saldo a favor."),
                "Un comprobante sin factura (S/C) no admite pagos ni aplicación de saldo a favor."
            )
        }

        val esCredito = comando.condicionPago.contains("Crédito", ignoreCase = true)
        if (esCredito && (CalculoFinancieroFactura.tieneImporte(comando.montoPagadoEnRecepcion) || comando.pagosRecepcion.isNotEmpty())) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Una factura a crédito nace pendiente y no admite pago inicial al recibir. Los pagos se registran posteriormente en Cuentas por Pagar."),
                "Una factura a crédito nace pendiente y no admite pago inicial al recibir. Los pagos se registran posteriormente en Cuentas por Pagar."
            )
        }

        val esContado = comando.condicionPago.contains("Contado", ignoreCase = true)
        if (esContado && !esSC && CalculoFinancieroFactura.tieneImporte(comando.montoFactura)) {
            val totalPagado = comando.montoPagadoEnRecepcion + comando.saldoAFavorUsado
            if (totalPagado < comando.montoFactura - CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
                val faltante = String.format(Locale.US, "%.2f", (comando.montoFactura - totalPagado))
                return ResultadoOperacionFinanciera.ErrorPermanente(
                    IllegalArgumentException("Factura al contado: registra el pago completo al recibir (faltan $faltante). Si se pagará después, elige Crédito."),
                    "Factura al contado: registra el pago completo al recibir (faltan $faltante). Si se pagará después, elige Crédito."
                )
            }
        }

        // 4. Huella canónica y delegación transaccional
        val huella = comando.calcularHuella()
        return RecepcionPedidoHandler.ejecutar(db, comando, huella)
    }
}
