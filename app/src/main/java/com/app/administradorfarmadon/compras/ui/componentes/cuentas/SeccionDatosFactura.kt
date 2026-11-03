package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Sección RESUMEN de una factura de compra (R1, R3, R25).
 *
 * Datos fiscales y comerciales ordenados en un contenedor Apple Grouped Inset
 * de dos columnas idéntico a macOS/iPadOS, y desglose de montos con divisores finos.
 */
@Composable
fun SeccionDatosFactura(
    factura: FacturaCompra,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    val tipoSerie = buildString {
        append(factura.tipoDoc.ifBlank { "FACTURA" })
        if (factura.serie.isNotBlank()) append(" · Serie ${factura.serie}")
    }

    val colorBorde = if (FDColors.isDark) FDColors.BorderStrong else Color(0x1F000000)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // SECCIÓN 1: DATOS FISCALES Y COMERCIALES
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "DATOS DEL DOCUMENTO Y PROVEEDOR",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = FDColors.TextTertiary,
                modifier = Modifier.padding(start = 4.dp)
            )

            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colorBorde),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Fila 1: Proveedor | RUC
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        CeldaDatoApple(
                            etiqueta = "Proveedor",
                            valor = factura.proveedorNombre.ifBlank { "—" },
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(color = colorBorde, thickness = 0.5.dp)
                        CeldaDatoApple(
                            etiqueta = "RUC",
                            valor = factura.rucProveedor.ifBlank { "—" },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = colorBorde, thickness = 0.5.dp)

                    // Fila 2: Tipo de Comprobante | Orden de Compra
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        CeldaDatoApple(
                            etiqueta = "Tipo de Comprobante",
                            valor = tipoSerie,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(color = colorBorde, thickness = 0.5.dp)
                        CeldaDatoApple(
                            etiqueta = "Orden de Compra",
                            valor = factura.pedidoNumeroOrden.ifBlank { "—" },
                            esDestacado = factura.pedidoNumeroOrden.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = colorBorde, thickness = 0.5.dp)

                    // Fila 3: Fecha Emisión | Vencimiento
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        CeldaDatoApple(
                            etiqueta = "Fecha de Emisión",
                            valor = factura.fechaEmision.ifBlank { "—" },
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(color = colorBorde, thickness = 0.5.dp)
                        val textoVence = buildString {
                            append(if (factura.esContado) "Contado" else factura.fechaVencimientoPago.ifBlank { "Sin fecha" })
                            if (factura.condicionPago.isNotBlank()) append(" (${factura.condicionPago})")
                        }
                        CeldaDatoApple(
                            etiqueta = "Vencimiento",
                            valor = textoVence,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // SECCIÓN 2: DESGLOSE FINANCIERO
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "DESGLOSE FINANCIERO",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = FDColors.TextTertiary,
                modifier = Modifier.padding(start = 4.dp)
            )

            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colorBorde),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FilaFinancieraApple(
                        etiqueta = "Total en papel",
                        valor = formatoMontoFactura(simboloMoneda, factura.totalPapel)
                    )

                    HorizontalDivider(color = colorBorde, thickness = 0.5.dp)

                    // El total de notas vive UNA sola vez, en la sección "NOTAS DE CRÉDITO"
                    // del historial (SeccionHistorialPagos); aquí no se repite (R25, F1).
                    FilaFinancieraApple(
                        etiqueta = "Total efectivo",
                        valor = formatoMontoFactura(simboloMoneda, factura.totalEfectivo)
                    )

                    HorizontalDivider(color = colorBorde, thickness = 0.5.dp)

                    FilaFinancieraApple(
                        etiqueta = "Total abonado",
                        valor = formatoMontoFactura(simboloMoneda, factura.totalAbonadoReal),
                        colorValor = Color(0xFF248A3D),
                        bold = true
                    )

                    HorizontalDivider(color = colorBorde, thickness = 0.5.dp)

                    // Fila destacada de Saldo pendiente
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF252528) else Color(0xFFF9F9FB),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Saldo pendiente",
                                style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = formatoMontoFactura(simboloMoneda, factura.saldoPendienteReal),
                                style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = if (factura.saldoPendienteReal > 0.01) FDColors.Warning else Color(0xFF248A3D)
                            )
                        }
                    }
                }
            }
        }

        if (factura.notas.isNotBlank()) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, colorBorde),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Nota: ${factura.notas}",
                    style = EstiloApple.cuerpo.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/** Celda clave-valor para la cuadrícula de 2 columnas. */
@Composable
private fun CeldaDatoApple(
    etiqueta: String,
    valor: String,
    esDestacado: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Normal),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 12.5.sp,
                fontWeight = if (esDestacado) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = if (esDestacado) EstiloApple.acento else FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Fila financiera con etiqueta a la izquierda y valor a la derecha. */
@Composable
private fun FilaFinancieraApple(
    etiqueta: String,
    valor: String,
    colorValor: Color = FDColors.TextPrimary,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Normal),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = if (bold) FDType.Numeric.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold)
            else FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Normal),
            color = colorValor,
            maxLines = 1
        )
    }
}

/** Formato de dinero alineado con la lista y el hero. */
private fun formatoMontoFactura(simbolo: String, monto: Double): String =
    "$simbolo " + String.format(Locale.US, "%,.2f", monto)
