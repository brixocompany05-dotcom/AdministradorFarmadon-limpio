package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBadgeEstado
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Estado vacío cuando no hay una venta seleccionada.
 */
@Composable
fun DetalleVaciaState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.TouchApp,
            contentDescription = null,
            modifier = Modifier.size(38.dp),
            tint = FDColors.TextTertiary.copy(alpha = 0.35f)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Detalle de Venta",
            style = FDType.Heading3.copy(fontWeight = FontWeight.Black, fontSize = 15.sp),
            color = FDColors.TextSecondary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Selecciona una venta de la lista para ver el desglose de productos, formas de pago e imprimir el comprobante.",
            style = FDType.Body.copy(fontSize = 12.sp),
            color = FDColors.TextTertiary,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Panel de desglose financiero y operativo de la venta seleccionada.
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

    val (tipoBadge, textoBadge) = when (venta.estado) {
        Venta.ESTADO_COMPLETADA -> TipoEstadoFarmadon.EXITO to "COMPLETADA"
        Venta.ESTADO_DEVOLUCION_PARCIAL -> TipoEstadoFarmadon.ALERTA to "DEV. PARCIAL"
        Venta.ESTADO_DEVOLUCION_TOTAL -> TipoEstadoFarmadon.PELIGRO to "DEV. TOTAL"
        Venta.ESTADO_ANULADA -> TipoEstadoFarmadon.PELIGRO to "ANULADA"
        else -> TipoEstadoFarmadon.NEUTRO to venta.estado
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            // 1. Cabecera del Detalle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "${venta.tipoComprobante}: ${venta.numeroCompleto}",
                            style = FDType.Heading3.copy(fontWeight = FontWeight.Black, fontSize = 16.sp)
                        )
                        Text(fechaTexto, style = FDType.Caption, color = FDColors.TextTertiary)
                    }
                    FDBadgeEstado(texto = textoBadge, tipo = tipoBadge)
                }
            }

            // Aviso si la venta pertenece a un turno cerrado
            if (venta.estado == Venta.ESTADO_COMPLETADA && esDeTurnoCerrado) {
                item {
                    Surface(
                        color = FDColors.Warning.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                        shape = FDShapes.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lock, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                            Text(
                                "Venta de turno anterior ya cerrado. Para reembolsar o cambiar productos use DEVOLVER (Nota de Crédito); la anulación directa no descuenta dinero de turnos cerrados.",
                                style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextPrimary)
                            )
                        }
                    }
                }
            }

            // 1.1 Banner de Auditoría si la venta fue anulada
            if (venta.estado == Venta.ESTADO_ANULADA) {
                item {
                    Surface(
                        color = FDColors.Error.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.35f)),
                        shape = FDShapes.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Cancel, null, tint = FDColors.Error, modifier = Modifier.size(16.dp))
                                Text("VENTA ANULADA", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black, color = FDColors.Error))
                            }
                            Text(
                                "Motivo: ${venta.anulacionMotivo.ifBlank { "Sin motivo registrado" }}",
                                style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary
                            )
                            val anuladaFechaTexto = if (venta.anuladaEnMs > 0) fmtFecha.format(Date(venta.anuladaEnMs)) else ""
                            Text(
                                "Por: ${venta.anuladaPorNombre.ifBlank { "Usuario" }} · $anuladaFechaTexto",
                                style = FDType.Caption.copy(fontSize = 10.5.sp),
                                color = FDColors.TextSecondary
                            )
                            if (venta.numeroNotaCredito.isNotBlank()) {
                                Text(
                                    "Nota de Crédito generada: ${venta.numeroNotaCredito}",
                                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.Error)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Información del Cliente
            item {
                Surface(
                    color = FDColors.InputBackground.copy(alpha = 0.5f),
                    shape = FDShapes.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("CLIENTE", style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary)
                        Text(venta.cliente.nombre.ifBlank { "Consumidor Final" }, style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp), color = FDColors.TextPrimary)
                        if (venta.cliente.numeroDocumento.isNotBlank() && venta.cliente.tipoDocumento != "NINGUNO") {
                            Text("${venta.cliente.tipoDocumento}: ${venta.cliente.numeroDocumento}", style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextSecondary)
                        }
                    }
                }
            }

            // 3. Ítems Vendidos
            item {
                Text("PRODUCTOS (${venta.items.size})", style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary)
            }

            items(venta.items) { item ->
                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Small,
                    border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${item.cantidad}x ${item.nombreProducto}",
                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
                                style = FDType.Numeric.copy(fontWeight = FontWeight.Black, fontSize = 12.sp)
                            )
                        }
                        Text(
                            "Pres: ${item.presentacionNombre} · P.U. $simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)}",
                            style = FDType.Caption.copy(fontSize = 10.5.sp),
                            color = FDColors.TextTertiary
                        )
                        if (item.cantidadDevuelta > 0) {
                            Text(
                                "Devueltas: ${item.cantidadDevuelta} unidades",
                                style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.Error, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            // 4. Desglose de Pagos y Liquidación
            item {
                Surface(
                    color = FDColors.InputBackground.copy(alpha = 0.5f),
                    shape = FDShapes.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal:", style = FDType.Caption, color = FDColors.TextSecondary)
                            Text("$simbolo ${String.format(Locale.US, "%.2f", venta.subtotal)}", style = FDType.Numeric.copy(fontSize = 12.sp))
                        }
                        if (venta.descuento > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Descuento:", style = FDType.Caption, color = FDColors.Success)
                                Text("- $simbolo ${String.format(Locale.US, "%.2f", venta.descuento)}", style = FDType.Numeric.copy(fontSize = 12.sp, color = FDColors.Success))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total:", style = FDType.Body.copy(fontWeight = FontWeight.Black), color = FDColors.TextPrimary)
                            Text(
                                "$simbolo ${String.format(Locale.US, "%.2f", venta.total)}",
                                style = FDType.Numeric.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = if (venta.estado == Venta.ESTADO_ANULADA) FDColors.TextTertiary else FDColors.Primary
                                )
                            )
                        }

                        if (venta.totalDevueltoProrrateado > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Devoluciones (reembolso real):", style = FDType.Caption, color = FDColors.Error)
                                Text("- $simbolo ${String.format(Locale.US, "%.2f", venta.totalDevueltoProrrateado)}", style = FDType.Numeric.copy(fontSize = 12.sp, color = FDColors.Error))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Neto del comprobante:", style = FDType.Caption, color = FDColors.TextSecondary)
                                Text("$simbolo ${String.format(Locale.US, "%.2f", venta.totalNetoComprobante)}", style = FDType.Numeric.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                            }
                        }

                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

                        Text("PAGOS REALIZADOS", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black), color = FDColors.TextTertiary)
                        venta.pagos.forEach { p ->
                            val opStr = if (p.numeroOperacion.isNotBlank()) " (Op: ${p.numeroOperacion})" else ""
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${p.nombreMetodo}$opStr", style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextSecondary)
                                Text("$simbolo ${String.format(Locale.US, "%.2f", p.monto)}", style = FDType.Numeric.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold))
                            }
                        }

                        if (venta.vuelto > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Vuelto:", style = FDType.Caption, color = FDColors.Success)
                                Text("$simbolo ${String.format(Locale.US, "%.2f", venta.vuelto)}", style = FDType.Numeric.copy(fontSize = 11.5.sp, color = FDColors.Success))
                            }
                        }
                    }
                }
            }
        }

        // 5. Botones de Acción
        Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
            // IMPRIMIR es acción real solo si la caja tiene impresora (R15):
            // sin impresora nace bloqueado con su motivo y la puerta válida,
            // jamás como camino que falla al final.
            val ctxImpresora = LocalContext.current
            val tieneImpresora = remember(venta.id) {
                try {
                    ImpresionPrefs.init(ctxImpresora)
                    ImpresionPrefs.tieneImpresora
                } catch (_: Exception) { false }
            }

            val tieneDevolucion = venta.estado == Venta.ESTADO_DEVOLUCION_PARCIAL ||
                venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL ||
                venta.devolucionNumeroNotaCredito.isNotBlank() ||
                venta.items.any { it.cantidadDevuelta > 0 }

            if (tieneDevolucion && onImprimirConstanciaDevolucion != null) {
                if (devolucionesDeVenta.size >= 2) {
                    var menuExpandido by remember(venta.id) { mutableStateOf(false) }
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { menuExpandido = true },
                            enabled = !imprimiendo && tieneImpresora,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Warning)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.AssignmentReturn, null, modifier = Modifier.size(16.dp), tint = FDColors.Warning)
                            Spacer(Modifier.width(6.dp))
                            Text("IMPRIMIR CONSTANCIA (NCs: ${devolucionesDeVenta.size})", style = FDType.Label.copy(fontWeight = FontWeight.Bold, color = FDColors.Warning))
                            Icon(Icons.Default.ArrowDropDown, null, tint = FDColors.Warning)
                        }
                        DropdownMenu(
                            expanded = menuExpandido,
                            onDismissRequest = { menuExpandido = false }
                        ) {
                            devolucionesDeVenta.forEach { dev ->
                                val num = dev.numeroCompleto.ifBlank { "${dev.serie}-${dev.correlativo}" }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Constancia $num (${dev.metodoReembolso})",
                                            style = FDType.Body.copy(fontSize = 12.sp)
                                        )
                                    },
                                    onClick = {
                                        menuExpandido = false
                                        onImprimirConstanciaDevolucion(dev)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { onImprimirConstanciaDevolucion(devolucionesDeVenta.firstOrNull()) },
                        enabled = !imprimiendo && tieneImpresora,
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Warning)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.AssignmentReturn, null, modifier = Modifier.size(16.dp), tint = FDColors.Warning)
                        Spacer(Modifier.width(6.dp))
                        Text("IMPRIMIR CONSTANCIA", style = FDType.Label.copy(fontWeight = FontWeight.Bold, color = FDColors.Warning))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onImprimir,
                    enabled = !imprimiendo && tieneImpresora,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = FDShapes.Small,
                    border = BorderStroke(1.dp, FDColors.Primary)
                ) {
                    if (imprimiendo) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = FDColors.Primary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("IMPRIMIENDO…", style = FDType.Label.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary))
                    } else if (!tieneImpresora) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, modifier = Modifier.size(16.dp), tint = FDColors.TextTertiary)
                        Spacer(Modifier.width(6.dp))
                        Text("SIN IMPRESORA", style = FDType.Label.copy(fontWeight = FontWeight.Bold, color = FDColors.TextTertiary))
                    } else {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, modifier = Modifier.size(16.dp), tint = FDColors.Primary)
                        Spacer(Modifier.width(6.dp))
                        Text("IMPRIMIR", style = FDType.Label.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary))
                    }
                }

                // Si la venta está completada, permite ANULAR solo si es del turno actual y turno vigente
                if (venta.estado == Venta.ESTADO_COMPLETADA) {
                    val habilitadoAnular = !esDeTurnoCerrado && !esTurnoVencido
                    OutlinedButton(
                        onClick = onAnular,
                        enabled = habilitadoAnular,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, if (habilitadoAnular) FDColors.Error else FDColors.Border.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = FDColors.Error,
                            disabledContentColor = FDColors.TextTertiary
                        )
                    ) {
                        Icon(if (esTurnoVencido) Icons.Default.LockClock else Icons.Default.Cancel, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when {
                                esTurnoVencido -> "TURNO VENCIDO"
                                esDeTurnoCerrado -> "TURNO CERRADO"
                                else -> "ANULAR"
                            },
                            style = FDType.Label.copy(fontWeight = FontWeight.Black)
                        )
                    }
                }

                // Permite Devolver solo si no está totalmente devuelta ni anulada y el turno no está vencido
                if (venta.estado != Venta.ESTADO_ANULADA) {
                    val permiteDevolver = venta.estado != Venta.ESTADO_DEVOLUCION_TOTAL && !esTurnoVencido
                    Button(
                        onClick = onDevolver,
                        enabled = permiteDevolver,
                        modifier = Modifier.weight(1.1f).height(44.dp),
                        shape = FDShapes.Small,
                        colors = ButtonDefaults.buttonColors(containerColor = FDColors.Error)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.AssignmentReturn, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (esTurnoVencido) "BLOQUEADO" else "DEVOLVER", style = FDType.Label.copy(fontWeight = FontWeight.Black))
                    }
                }
            }
            if (!tieneImpresora) {
                Text(
                    "Esta caja aún no tiene impresora. Conecta una en Configuración > Preferencias de la Terminal.",
                    style = FDType.Caption, color = FDColors.TextSecondary
                )
            }
        }
    }
}
