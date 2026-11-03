package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Estado vacío cuando no hay una venta seleccionada estilo Apple iPadOS.
 */
@Composable
fun DetalleVaciaState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7),
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            text = "Selecciona una venta",
            fontFamily = InterPremium,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Toca cualquier comprobante de la lista izquierda para consultar el desglose de productos, reimprimir el ticket o gestionar devoluciones.",
            fontFamily = InterPremium,
            fontSize = 13.sp,
            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

/**
 * Panel de comprobante de venta estilo Apple Wallet / iPadOS.
 * Diseñado de forma modular:
 * - Tarjeta Hero de estado y Total general
 * - Cuadrícula de metadatos (Cliente y Métodos de cobro)
 * - Tabla de productos desglosada
 * - Resumen financiero (Subtotal, Descuentos, IGV y Total)
 * - Botonera inferior ergonómica en cápsula
 */
@Composable
fun PanelDetalleVentaDia(
    venta: Venta,
    simbolo: String,
    esDeTurnoCerrado: Boolean = false,
    esTurnoVencido: Boolean = false,
    imprimiendo: Boolean = false,
    devolucionesDeVenta: List<DevolucionVenta> = emptyList(),
    onImprimir: () -> Unit,
    onDevolver: () -> Unit,
    onAnular: () -> Unit,
    onImprimirConstanciaDevolucion: ((DevolucionVenta?) -> Unit)? = null
) {
    val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val fechaTexto = if (venta.fechaHoraMs > 0) fmtFecha.format(Date(venta.fechaHoraMs)) else "--"

    val (colorEstado, textoEstado) = when (venta.estado) {
        Venta.ESTADO_COMPLETADA -> Color(0xFF34C759) to "Venta Completada"
        Venta.ESTADO_DEVOLUCION_PARCIAL -> Color(0xFFFF9F0A) to "Devolución Parcial"
        Venta.ESTADO_DEVOLUCION_TOTAL -> Color(0xFFFF3B30) to "Devolución Total"
        Venta.ESTADO_ANULADA -> Color(0xFFFF3B30) to "Venta Anulada"
        else -> Color(0xFF8E8E93) to venta.estado
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // CUERPO SCROLLABLE DEL RECIBO DIGITAL
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Tarjeta Hero Total y Estado
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "ESTADO DE OPERACIÓN",
                                fontFamily = InterPremium,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp,
                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(colorEstado, CircleShape)
                                )
                                Text(
                                    text = textoEstado,
                                    fontFamily = InterPremium,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorEstado
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TOTAL",
                                fontFamily = InterPremium,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp,
                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                            )
                            Text(
                                text = "$simbolo ${String.format(Locale.US, "%.2f", venta.total)}",
                                fontFamily = InterPremium,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.6).sp,
                                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                            )
                        }
                    }
                }
            }

            // 2. Metadatos (Cliente y Forma de Pago en cajas Apple)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val docCliente = if (venta.cliente.numeroDocumento.isNotBlank() && venta.cliente.tipoDocumento != "NINGUNO") {
                        " (${venta.cliente.tipoDocumento}: ${venta.cliente.numeroDocumento})"
                    } else ""

                    BoxMetadatoApple(
                        titulo = "Cliente Receptor",
                        valor = "${venta.cliente.nombre.ifBlank { "Consumidor Final" }}$docCliente",
                        modifier = Modifier.weight(1f)
                    )

                    val metodoTexto = if (venta.pagos.isNotEmpty()) {
                        venta.pagos.joinToString(", ") { it.nombreMetodo }
                    } else "Efectivo"

                    BoxMetadatoApple(
                        titulo = "Forma de Pago",
                        valor = "$metodoTexto (Cubierto)",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 3. Avisos de auditoría de turno (si aplican)
            if (venta.estado == Venta.ESTADO_ANULADA) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (FDColors.isDark) Color(0xFF330B0B) else Color(0xFFFEEBEE),
                        border = BorderStroke(0.5.dp, Color(0xFFFF3B30).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "ANULACIÓN AUDITADA",
                                fontFamily = InterPremium,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF3B30)
                            )
                            Text(
                                text = "Motivo: ${venta.anulacionMotivo.ifBlank { "Sin motivo" }}",
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                            )
                            if (venta.numeroNotaCredito.isNotBlank()) {
                                Text(
                                    text = "Nota de Crédito: ${venta.numeroNotaCredito}",
                                    fontFamily = InterPremium,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFFF3B30)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Tabla de Productos estilo Apple
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        // Header de la tabla
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7))
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "CANT / PRODUCTO",
                                fontFamily = InterPremium,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp,
                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                            )
                            Text(
                                text = "TOTAL",
                                fontFamily = InterPremium,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.3.sp,
                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                            )
                        }

                        // Filas de productos
                        venta.items.forEachIndexed { index, item ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFEBEBED),
                                    thickness = 0.5.dp
                                )
                            }
                            FilaItemComprobanteApple(item = item, simbolo = simbolo)
                        }
                    }
                }
            }

            // 5. Cuadro de Liquidación Financiera
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val subtotal = venta.subtotal
                    val igv = venta.total - subtotal

                    FilaTotalComprobante("Subtotal (Op. Gravada)", "$simbolo ${String.format(Locale.US, "%.2f", subtotal)}")
                    if (venta.descuento > 0.0) {
                        FilaTotalComprobante("Descuento", "- $simbolo ${String.format(Locale.US, "%.2f", venta.descuento)}", Color(0xFFFF9F0A))
                    }
                    FilaTotalComprobante("IGV (18%)", "$simbolo ${String.format(Locale.US, "%.2f", igv)}")

                    HorizontalDivider(
                        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total Comprobante",
                            fontFamily = InterPremium,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        )
                        Text(
                            text = "$simbolo ${String.format(Locale.US, "%.2f", venta.total)}",
                            fontFamily = InterPremium,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        )
                    }
                }
            }
        }

        // 6. BARRA INFERIOR DE ACCIONES (ERGONÓMICA ESTILO APPLE)
        BarraAccionesComprobanteApple(
            imprimiendo = imprimiendo,
            esDeTurnoCerrado = esDeTurnoCerrado,
            esTurnoVencido = esTurnoVencido,
            estadoVenta = venta.estado,
            onImprimir = onImprimir,
            onDevolver = onDevolver,
            onAnular = onAnular
        )
    }
}

/**
 * Caja individual de metadatos en tarjeta
 */
@Composable
private fun BoxMetadatoApple(
    titulo: String,
    valor: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = titulo.uppercase(Locale.getDefault()),
                fontFamily = InterPremium,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
            )
            Text(
                text = valor,
                fontFamily = InterPremium,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Fila de un producto dentro de la tabla del comprobante
 */
@Composable
private fun FilaItemComprobanteApple(
    item: com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta,
    simbolo: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF0F0F3),
                modifier = Modifier.size(width = 28.dp, height = 22.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${item.cantidad}x",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.nombreProducto,
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                )

                val loteTexto = when {
                    item.lotesConsumidos.isNotEmpty() -> " · Lote: ${item.lotesConsumidos.joinToString { it.loteNumero }}"
                    item.loteSugerido.isNotBlank() -> " · Lote: ${item.loteSugerido}"
                    else -> ""
                }
                Text(
                    text = "${item.presentacionNombre}$loteTexto",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                )
            }
        }

        Text(
            text = "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
            fontFamily = InterPremium,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )
    }
}

/**
 * Fila de total individual en el desglose financiero
 */
@Composable
private fun FilaTotalComprobante(
    label: String,
    valor: String,
    colorValor: Color = Color.Unspecified
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterPremium,
            fontSize = 12.sp,
            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
        )
        Text(
            text = valor,
            fontFamily = InterPremium,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (colorValor != Color.Unspecified) colorValor else (if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F))
        )
    }
}

/**
 * Barra inferior de acciones del comprobante: Imprimir, Devolver y Anular
 */
@Composable
private fun BarraAccionesComprobanteApple(
    imprimiendo: Boolean,
    esDeTurnoCerrado: Boolean,
    esTurnoVencido: Boolean,
    estadoVenta: String,
    onImprimir: () -> Unit,
    onDevolver: () -> Unit,
    onAnular: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()
    val tieneImpresora = estadoImpresora.tieneImpresoraAsignada

    Surface(
        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Botón Primario: Imprimir Ticket en Azul Apple
            Button(
                onClick = onImprimir,
                enabled = !imprimiendo && tieneImpresora,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0071E3),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .height(44.dp)
            ) {
                if (imprimiendo) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Imprimiendo...",
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (!tieneImpresora) "Sin impresora" else "Imprimir ticket",
                        fontFamily = InterPremium,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Botón Secundario: Devolución
            if (estadoVenta != Venta.ESTADO_ANULADA) {
                val permiteDevolver = estadoVenta != Venta.ESTADO_DEVOLUCION_TOTAL && !esTurnoVencido
                Surface(
                    onClick = onDevolver,
                    enabled = permiteDevolver,
                    shape = CircleShape,
                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7)),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.AssignmentReturn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Devolución",
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        )
                    }
                }
            }

            // Botón Destructivo: Anulación Protegida en cápsula circular sutil
            if (estadoVenta == Venta.ESTADO_COMPLETADA) {
                val habilitadoAnular = !esDeTurnoCerrado && !esTurnoVencido
                Surface(
                    onClick = onAnular,
                    enabled = habilitadoAnular,
                    shape = CircleShape,
                    color = if (habilitadoAnular) (if (FDColors.isDark) Color(0xFF330B0B) else Color(0xFFFEEBEE)) else (if (FDColors.isDark) Color(0xFF242426) else Color(0xFFF5F5F7)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Anular venta",
                            tint = if (habilitadoAnular) Color(0xFFFF3B30) else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
