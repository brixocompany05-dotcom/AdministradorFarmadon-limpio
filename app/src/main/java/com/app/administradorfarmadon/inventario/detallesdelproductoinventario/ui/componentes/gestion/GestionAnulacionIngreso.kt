package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.formatearCantidadLote

/**
 * Bloque de Gestión: Anulación de Ingreso (Reversión Administrativa).
 *
 * Cumple estrictamente con las reglas de negocio reales del servidor ([IngresoDirectoHandler]):
 * 1. Si el lote registra ventas ([LoteProducto.ventasRegistradas] > 0), está bloqueado legalmente
 *    para evitar dejar comprobantes fiscales o recetas huérfanas.
 * 2. Si el lote pertenece a una factura comercial formal ([ProductoParser.esFacturaFormal]),
 *    no se puede anular directamente en la ficha del producto: debe anularse la factura o
 *    emitirse nota de crédito en Cuentas por Pagar.
 * 3. Si el lote tiene unidades en cuarentena ([LoteProducto.cantidadBloqueada] > 0), deben
 *    liberarse o descartarse antes de anular la entrada.
 * 4. Únicamente si el lote cumple todas las condiciones sanitarias y fiscales se habilita
 *    la acción destructiva con confirmación y motivo auditado.
 */
@Composable
internal fun TarjetaGestionAnulacion(
    lote: LoteProducto,
    empaqueStr: String,
    confirmando: Boolean,
    motivo: String,
    onMotivoChange: (String) -> Unit,
    procesando: Boolean,
    error: String?,
    onIniciarConfirmacion: () -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val yaVendio = lote.ventasRegistradas > 0.001
    val esFacturaFormal = ProductoParser.esFacturaFormal(lote.nroFactura)
    val tieneCuarentena = lote.cantidadBloqueada > 0.001
    val totalUnidades = lote.cantidad + lote.cantidadBloqueada

    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── Cabecera limpia y neutral ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val iconoCabecera = when {
                        yaVendio -> Icons.Outlined.Lock
                        esFacturaFormal -> Icons.AutoMirrored.Outlined.ReceiptLong
                        tieneCuarentena -> Icons.Outlined.Shield
                        else -> Icons.Outlined.Delete
                    }
                    val tintCabecera = when {
                        yaVendio || esFacturaFormal -> FDColors.TextTertiary
                        tieneCuarentena -> FDColors.TextSecondary
                        else -> FDColors.Error
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(FDColors.Surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconoCabecera,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = tintCabecera
                        )
                    }
                    Column {
                        Text(
                            text = "Anulación de ingreso",
                            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        val subtitulo = when {
                            yaVendio -> "Protegido por ventas fiscales"
                            esFacturaFormal -> "Lote de factura comercial registrada"
                            tieneCuarentena -> "Unidades retenidas en cuarentena"
                            else -> "Reversión por carga errónea o duplicada"
                        }
                        Text(
                            text = subtitulo,
                            style = FDType.Caption.copy(fontSize = 10.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            // ── Estados honestos de negocio (Verdad visible R3, R18) ──
            when {
                // Caso 1: Lote con ventas registradas
                yaVendio -> {
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Lote bloqueado por auditoría de ventas",
                                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                            )
                            Text(
                                text = "Tiene ventas registradas (${formatearCantidadLote(lote.ventasRegistradas)} $empaqueStr). No es anulable.",
                                style = FDType.Caption.copy(fontSize = 10.5.sp, lineHeight = 15.sp, color = FDColors.TextSecondary)
                            )
                        }
                    }
                }

                // Caso 2: Lote originado por factura comercial formal
                esFacturaFormal -> {
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Factura comercial formal (${lote.nroFactura})",
                                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                            )
                            Text(
                                text = "Lote vinculado a factura formal (${lote.nroFactura}). Anular desde Compras.",
                                style = FDType.Caption.copy(fontSize = 10.5.sp, lineHeight = 15.sp, color = FDColors.TextSecondary)
                            )
                        }
                    }
                }

                // Caso 3: Lote con unidades en cuarentena
                tieneCuarentena -> {
                    Surface(
                        color = FDColors.Surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Unidades bloqueadas en cuarentena",
                                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                            )
                            Text(
                                text = "Tiene ${formatearCantidadLote(lote.cantidadBloqueada)} $empaqueStr en cuarentena. Liberar antes de anular.",
                                style = FDType.Caption.copy(fontSize = 10.5.sp, lineHeight = 15.sp, color = FDColors.TextSecondary)
                            )
                        }
                    }
                }

                // Caso 4: Anulable (sin confirmación activa)
                !confirmando -> {

                    OutlinedButton(
                        onClick = onIniciarConfirmacion,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = FDColors.Surface,
                            contentColor = FDColors.Error
                        ),
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .bounceClick()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(15.dp), tint = FDColors.Error)
                            Text("Anular ingreso de este lote", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                }

                // Caso 5: Modo confirmación activa
                else -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = FDColors.Surface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Acción irreversible: Retirar lote del sistema",
                                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = FDColors.Error)
                                )
                                Text(
                                    text = "Se eliminará el lote ${lote.numero.uppercase()} y se darán de baja sus ${formatearCantidadLote(totalUnidades)} $empaqueStr en auditoría.",
                                    style = FDType.Caption.copy(fontSize = 10.5.sp, lineHeight = 15.sp, color = FDColors.TextSecondary)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = motivo,
                            onValueChange = onMotivoChange,
                            label = { Text("Motivo de anulación obligatorio (mínimo 5 letras)") },
                            placeholder = { Text("Ej: Factura duplicada cargada por error") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = FDColors.Error,
                                unfocusedBorderColor = FDColors.Border
                            )
                        )

                        if (error != null) {
                            Text(error, style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.Error))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCancelar,
                                enabled = !procesando,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier.weight(1f).height(36.dp).bounceClick()
                            ) {
                                Text("Cancelar", style = FDType.Label.copy(fontSize = 11.sp, color = FDColors.TextSecondary))
                            }

                            Button(
                                onClick = onConfirmar,
                                enabled = !procesando,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FDColors.Error,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.weight(1.3f).height(36.dp).bounceClick()
                            ) {
                                if (procesando) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Text("Confirmar anulación", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
