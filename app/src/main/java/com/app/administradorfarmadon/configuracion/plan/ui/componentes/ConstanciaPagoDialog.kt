package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.configuracion.plan.datos.HistorialPagoItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.util.Locale

/**
 * Constancia digital de pago de BRIXO, con el aspecto de iOS.
 *
 * Hoja flotante con el monto protagonista, el desglose en filas etiqueta →
 * valor y dos acciones al pie: copiar el detalle contable o cerrar.
 *
 * @param pago Datos reales del pago asentado.
 * @param nombreFarmacia Nombre de la farmacia.
 * @param rucFarmacia RUC de la farmacia.
 * @param monedaSimbolo Símbolo de la moneda del negocio.
 * @param emisorRazonSocial Razón social del emisor BRIXO.
 * @param emisorRuc RUC del emisor BRIXO.
 * @param onDismiss Aviso al cerrar la hoja.
 */
@Composable
fun ConstanciaPagoDialog(
    pago: HistorialPagoItem,
    nombreFarmacia: String,
    rucFarmacia: String,
    monedaSimbolo: String = "S/",
    emisorRazonSocial: String = "",
    emisorRuc: String = "",
    onDismiss: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copiadoExitoso by remember { mutableStateOf(false) }

    val emisorTexto = if (emisorRazonSocial.isNotBlank()) {
        "$emisorRazonSocial${if (emisorRuc.isNotBlank()) " (RUC: $emisorRuc)" else ""}"
    } else {
        "BRIXO Central"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Surface(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Cabecera
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconoAjusteApple(
                            icono = Icons.Default.Verified,
                            color = EstiloApple.verde
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Constancia digital BRIXO",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Comprobante de operación asentada",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    LineaFina()

                    // Monto protagonista
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Monto del movimiento",
                            style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                        )
                        Text(
                            text = "$monedaSimbolo ${String.format(Locale.US, "%.2f", pago.monto)}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = pago.concepto,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Desglose de la operación
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilaDetalleConstancia(label = "Emisor", valor = emisorTexto)
                        FilaDetalleConstancia(
                            label = "Farmacia",
                            valor = "${nombreFarmacia.ifBlank { "Mi Farmacia" }}${if (rucFarmacia.isNotBlank()) " (RUC: $rucFarmacia)" else ""}"
                        )
                        if (pago.banco.isNotBlank()) {
                            FilaDetalleConstancia(label = "Banco / Medio", valor = pago.banco)
                        }
                        if (pago.numeroOperacion.isNotBlank()) {
                            FilaDetalleConstancia(label = "N° Operación", valor = pago.numeroOperacion)
                        }
                        FilaDetalleConstancia(label = "Fecha y hora", valor = pago.fecha)
                        FilaDetalleConstancia(label = "Asesor BRIXO", valor = pago.admin)
                        if (pago.vigenciaHasta.isNotBlank() && pago.vigenciaHasta != "—") {
                            FilaDetalleConstancia(label = "Nueva vigencia", valor = pago.vigenciaHasta)
                        }
                        if (pago.motivo.isNotBlank()) {
                            FilaDetalleConstancia(label = "Observación / Nota", valor = pago.motivo)
                        }
                    }

                    // Comprobante adjunto
                    if (pago.comprobanteUrl.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Comprobante bancario adjunto",
                                style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                            )
                            coil.compose.AsyncImage(
                                model = pago.comprobanteUrl,
                                contentDescription = "Voucher bancario",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit
                            )
                        }
                    }

                    LineaFina()

                    // Acciones
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BotonPastilla(
                            texto = if (copiadoExitoso) "Copiado" else "Copiar datos",
                            onClick = {
                                val textoContable = buildString {
                                    appendLine("--- CONSTANCIA DE PAGO BRIXO ---")
                                    appendLine("Emisor: $emisorTexto")
                                    appendLine("Farmacia: ${nombreFarmacia.ifBlank { "Mi Farmacia" }}${if (rucFarmacia.isNotBlank()) " (RUC: $rucFarmacia)" else ""}")
                                    appendLine("Concepto: ${pago.concepto}")
                                    appendLine("Monto: $monedaSimbolo ${String.format(Locale.US, "%.2f", pago.monto)}")
                                    appendLine("Fecha: ${pago.fecha}")
                                    appendLine("Asesor: ${pago.admin}")
                                    if (pago.vigenciaHasta.isNotBlank() && pago.vigenciaHasta != "—") {
                                        appendLine("Vigencia hasta: ${pago.vigenciaHasta}")
                                    }
                                    // Verdad, no maquillaje: el dato solo garantiza que el movimiento
                                    // fue registrado en la auditoría oficial de BRIXO. No afirmamos
                                    // "aprobado/conciliado" porque ningún campo del sistema lo prueba.
                                    val estadoContable = "REGISTRO AUDITADO POR BRIXO"
                                    appendLine("Estado: $estadoContable")
                                    appendLine("--------------------------------")
                                }
                                clipboardManager.setText(AnnotatedString(textoContable))
                                copiadoExitoso = true
                            },
                            icono = if (copiadoExitoso) Icons.Default.Check else Icons.Default.ContentCopy,
                            colorFondo = if (copiadoExitoso) EstiloApple.verde else null,
                            modifier = Modifier.weight(1f)
                        )

                        BotonPastilla(
                            texto = "Cerrar",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fila etiqueta → valor de la constancia, con el aspecto de iOS.
 *
 * @param label Nombre del dato.
 * @param valor Valor del dato.
 */
@Composable
private fun FilaDetalleConstancia(label: String, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextTertiary
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.End
        )
    }
}
