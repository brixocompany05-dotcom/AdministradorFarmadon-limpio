package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.ui.componentes.historial.recordarFlingHistorialControlado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.CreditoDisponibleNota
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.MovimientoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Estado de un movimiento del historial de saldo con el proveedor.
 *
 * El historial solo contiene registros que ya no representan dinero pendiente:
 * [APLICADO], [REEMBOLSADO] o [SIN_EFECTO]. El estado [VIGENTE] se conserva para
 * clasificar con honestidad cualquier movimiento que aún tenga saldo vivo y no
 * se dibuja en esta vista, porque ese dinero se consulta en `Créditos y Notas`.
 */
internal enum class EstadoMovimientoSaldo(val rotulo: String) {
    VIGENTE("Vigente"),
    APLICADO("Aplicado"),
    REEMBOLSADO("Reembolsado"),
    SIN_EFECTO("Sin efecto")
}

/**
 * Pestaña `Historial`: auditoría silenciosa de los movimientos ya cerrados.
 *
 * - **Sin resumen duplicado:** el saldo vigente ya vive en la cabecera del
 *   proveedor y en `Créditos y Notas`; repetirlo aquí confundiría.
 * - **Sin segundo riel de pestañas:** la vista es una sola lista continua; el
 *   filtro interno duplicaba navegación y rompía la coherencia visual (R31).
 * - **Estado explícito por fila:** cada movimiento lleva su cápsula `Aplicado`,
 *   `Reembolsado` o `Sin efecto`, y el monto cerrado pierde el color de dinero
 *   disponible para que nadie crea que todavía se le debe (R3, R31).
 *
 * @param proveedor Proveedor con su historial completo de saldo.
 * @param facturasProveedor Facturas cargadas para abrir el documento de origen.
 * @param simboloMoneda Símbolo del contrato del negocio.
 * @param onAbrirFacturaOrigen Abre la factura vinculada a un movimiento.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelHistorialSaldoProveedor(
    proveedor: Proveedor,
    facturasProveedor: List<FacturaCompra>,
    simboloMoneda: String,
    onAbrirFacturaOrigen: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val creditosVigentes = remember(proveedor) { proveedor.calcularCreditosDisponibles() }
    val movimientosCerrados = remember(proveedor, creditosVigentes) {
        proveedor.historialSaldoAFavor
            .filter { mov ->
                clasificarMovimientoSaldo(mov, creditosVigentes) != EstadoMovimientoSaldo.VIGENTE
            }
            .sortedByDescending { it.fechaMs }
    }

    if (movimientosCerrados.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Todavía no hay movimientos cerrados con este proveedor.",
                style = EstiloApple.cuerpo.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            flingBehavior = recordarFlingHistorialControlado(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp)
        ) {
            itemsIndexed(
                items = movimientosCerrados,
                key = { _, mov -> mov.id.ifBlank { mov.fechaMs.toString() } }
            ) { indice, mov ->
                if (indice > 0) {
                    HorizontalDivider(
                        color = EstiloApple.separador.copy(alpha = 0.35f),
                        thickness = 0.5.dp
                    )
                }
                FilaMovimientoSaldo(
                    mov = mov,
                    factura = facturaDeMovimiento(mov, facturasProveedor),
                    simboloMoneda = simboloMoneda,
                    estado = clasificarMovimientoSaldo(mov, creditosVigentes),
                    onAbrirFactura = onAbrirFacturaOrigen
                )
            }
        }
    }
}

/**
 * Clasifica un movimiento según su efecto real sobre el saldo disponible.
 *
 * @param mov Movimiento del historial.
 * @param creditosVigentes Créditos con saldo disponible hoy.
 * @return Estado visible del movimiento.
 */
internal fun clasificarMovimientoSaldo(
    mov: MovimientoSaldoProveedor,
    creditosVigentes: List<CreditoDisponibleNota>
): EstadoMovimientoSaldo {
    val tipo = mov.tipo.trim().uppercase(Locale.US)
    return when {
        tipo.contains("REEMBOLSO") ||
            tipo.contains("COBRADO_EFECTIVO") ||
            tipo.contains("COBRO_EFECTIVO") -> EstadoMovimientoSaldo.REEMBOLSADO

        tipo.contains("PERDID") ||
            tipo.contains("DECLARADO_PERDIDO") ||
            tipo.contains("RECONCILIACION") -> EstadoMovimientoSaldo.SIN_EFECTO

        esEgresoMovimientoSaldo(tipo) || mov.monto < 0.0 -> EstadoMovimientoSaldo.APLICADO

        creditosVigentes.any { coincideCreditoConMovimiento(it, mov) } ->
            EstadoMovimientoSaldo.VIGENTE

        else -> EstadoMovimientoSaldo.APLICADO
    }
}

/**
 * Indica si el tipo de movimiento representa una salida de saldo, aunque el
 * registro viejo haya guardado el monto en positivo.
 *
 * @param tipo Tipo crudo del movimiento.
 * @return Verdadero si descuenta saldo a favor.
 */
internal fun esEgresoMovimientoSaldo(tipo: String): Boolean {
    val t = tipo.trim().uppercase(Locale.US)
    return t.contains("USO") ||
        t.contains("USADO") ||
        t.contains("REEMBOLSO") ||
        t.contains("COBRADO_EFECTIVO") ||
        t.contains("COBRO_EFECTIVO") ||
        t.contains("PERDID") ||
        t.contains("RECONCILIACION") ||
        t.contains("CONSUMO")
}

/**
 * Une un crédito vigente con el movimiento que lo originó.
 *
 * @param credito Crédito disponible.
 * @param mov Movimiento de ingreso.
 * @return Verdadero si el movimiento pertenece a ese crédito.
 */
private fun coincideCreditoConMovimiento(
    credito: CreditoDisponibleNota,
    mov: MovimientoSaldoProveedor
): Boolean {
    if (credito.creditoId.isNotBlank() &&
        credito.creditoId.equals(mov.creditoId, ignoreCase = true)
    ) {
        return true
    }
    if (mov.numeroDocumento.isNotBlank() &&
        credito.numeroDocumento.equals(mov.numeroDocumento, ignoreCase = true)
    ) {
        return true
    }
    if (credito.creditoId == "CREDITO_ANTERIOR") {
        val esIngresoHistorico = mov.monto > 0.0 &&
            !mov.tipo.equals("SALDO_A_FAVOR_NOTA_CREDITO", ignoreCase = true)
        if (!esIngresoHistorico) return false
        val origen = credito.facturaOrigen.trim()
        return origen.isBlank() ||
            mov.facturaNumero.equals(origen, ignoreCase = true) ||
            mov.facturaOrigen.equals(origen, ignoreCase = true) ||
            mov.facturaId.equals(origen, ignoreCase = true)
    }
    return false
}

/**
 * Busca la factura vinculada a un movimiento del historial.
 *
 * @param mov Movimiento del historial.
 * @param facturas Facturas cargadas del proveedor.
 * @return Factura vinculada o null si no está cargada.
 */
private fun facturaDeMovimiento(
    mov: MovimientoSaldoProveedor,
    facturas: List<FacturaCompra>
): FacturaCompra? = facturas.firstOrNull {
    it.id == mov.facturaId ||
        it.numeroFactura.equals(mov.facturaNumero, ignoreCase = true)
}
