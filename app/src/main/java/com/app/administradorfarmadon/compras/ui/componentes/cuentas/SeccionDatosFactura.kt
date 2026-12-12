package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Pestaña FICHA de una factura de compra bajo el estándar 2026
 * «Interfaz Táctil, Visual y Silenciosa» (`12-cerebro-diseno` §R31).
 *
 * - **Cero tablas grises de ERP:** se elimina la cuadrícula encasillada con líneas
 *   verticales y se presenta una ficha plana de dos columnas limpias.
 * - **Cero repetición con la cabecera:** el nombre del proveedor y el RUC ya viven
 *   en el encabezado fijo del panel, por lo que aquí solo se muestran los metadatos
 *   del comprobante y el balance directo en una sola capa.
 */
@Composable
fun SeccionDatosFactura(
    factura: FacturaCompra,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    val tipoSerie = buildString {
        append(factura.tipoDoc.ifBlank { "Factura" })
        if (factura.serie.isNotBlank()) append(" · Serie ${factura.serie}")
    }
    val condicionTexto = if (factura.esContado) {
        "Al contado"
    } else {
        factura.condicionPago.ifBlank { "Al crédito" }
    }
    val vencimientoTexto = if (factura.esContado) {
        "Liquidación inmediata"
    } else {
        factura.fechaVencimientoPago.ifBlank { "Sin fecha asignada" }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // ── 1. Metadatos del comprobante en grilla abierta de 2 columnas (sin bordes de tabla) ──
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                DatoFichaPlanaApple(
                    etiqueta = "Comprobante",
                    valor = tipoSerie,
                    modifier = Modifier.weight(1f)
                )
                DatoFichaPlanaApple(
                    etiqueta = "Orden de compra",
                    valor = factura.pedidoNumeroOrden.ifBlank { "Ingreso directo" },
                    esCodigoDestacado = factura.pedidoNumeroOrden.isNotBlank(),
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(
                color = EstiloApple.separador.copy(alpha = 0.3f),
                thickness = 0.5.dp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                DatoFichaPlanaApple(
                    etiqueta = "Emisión y recepción",
                    valor = buildString {
                        append(factura.fechaEmision.ifBlank { "—" })
                        if (factura.fechaRegistro.isNotBlank() && factura.fechaRegistro != factura.fechaEmision) {
                            append(" · Recibida ")
                            append(factura.fechaRegistro)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                DatoFichaPlanaApple(
                    etiqueta = "Condición y vencimiento",
                    valor = "$condicionTexto · $vencimientoTexto",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ── 2. Resumen de cuenta limpio en una sola pieza inset (Apple Pay Receipt) ──
        Surface(
            color = EstiloApple.fondoPista.copy(alpha = if (FDColors.isDark) 0.55f else 0.7f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilaBalancePlanoApple(
                    etiqueta = "Importe del comprobante",
                    valor = formatoMontoFactura(simboloMoneda, factura.totalPapel)
                )

                if (factura.totalAjustes > 0.01) {
                    FilaBalancePlanoApple(
                        etiqueta = "Notas de crédito aplicadas",
                        valor = "− " + formatoMontoFactura(simboloMoneda, factura.totalAjustes),
                        colorValor = FDColors.TextPrimary,
                        semiBold = true
                    )
                }

                FilaBalancePlanoApple(
                    etiqueta = "Pagos registrados",
                    valor = formatoMontoFactura(simboloMoneda, factura.totalAbonadoReal),
                    colorValor = FDColors.TextPrimary,
                    semiBold = factura.totalAbonadoReal > 0.01
                )

                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.35f),
                    thickness = 0.5.dp
                )

                val saldoPendiente = factura.saldoPendienteReal
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (saldoPendiente > 0.01) "Saldo por pagar" else "Saldo pendiente",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = formatoMontoFactura(simboloMoneda, saldoPendiente),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }

        if (factura.notas.isNotBlank()) {
            Surface(
                color = EstiloApple.fondoPista.copy(alpha = 0.5f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = factura.notas,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/** Dato individual de la ficha plana: etiqueta suave arriba y valor limpio abajo. */
@Composable
private fun DatoFichaPlanaApple(
    etiqueta: String,
    valor: String,
    esCodigoDestacado: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = FDColors.TextTertiary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (esCodigoDestacado) EstiloApple.acento else FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Fila de balance financiero con números tabulares (`tnum`). */
@Composable
private fun FilaBalancePlanoApple(
    etiqueta: String,
    valor: String,
    colorValor: Color = FDColors.TextPrimary,
    semiBold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            ),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontWeight = if (semiBold) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor,
            maxLines = 1
        )
    }
}

/** Formato de dinero alineado con la lista y el hero. */
private fun formatoMontoFactura(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
