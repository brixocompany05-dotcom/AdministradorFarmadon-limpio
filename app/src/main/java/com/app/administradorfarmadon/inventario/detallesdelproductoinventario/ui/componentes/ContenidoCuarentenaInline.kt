package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.StepperCantidadDecimal
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal
import com.app.administradorfarmadon.inventario.compartido.ui.minimoStepperDecimal

@Composable
/**
 * Pantalla para retener o liberar mercadería en cuarentena.
 *
 * Opera cantidades exactas con decimales (2.5 retiene 2.5) y pide el motivo
 * sanitario real: empieza vacío para que la persona lo escriba consciente.
 *
 * @param product Producto dueño del lote.
 * @param lote Lote en cuarentena.
 * @param onVolver Vuelve al paso anterior.
 * @param onDismissDrawer Cierra el panel lateral.
 * @param onCambiarBloqueo Retiene o libera (lote, retener, cantidad, motivo, respuesta).
 */
internal fun ContenidoCuarentenaInline(
    product: MoldeProductos,
    lote: LoteProducto,
    onVolver: () -> Unit,
    onDismissDrawer: () -> Unit,
    onCambiarBloqueo: (LoteProducto, Boolean, Double, String, (Result<Unit>) -> Unit) -> Unit
) {
    val totalDisponible = lote.cantidad
    val totalBloqueada = lote.cantidadBloqueada
    val hayDisponibles = totalDisponible > 0

    var selectedIndex by remember { mutableIntStateOf(if (hayDisponibles) 0 else 1) }
    val esBloquear = selectedIndex == 0
    val maxPermitido = if (esBloquear) totalDisponible else totalBloqueada

    // Decisión consciente: empieza en Parcial con el mínimo (nunca "Todo").
    var modoCantidadIdx by remember { mutableIntStateOf(0) } // 0 = Parcial
    var cantidadStr by remember(maxPermitido) { mutableStateOf(formatearCantidadDecimal(minimoStepperDecimal(maxPermitido))) }
    var motivo by remember(esBloquear) { mutableStateOf(motivoInicialInline()) }
    var isProcesando by remember { mutableStateOf(false) }
    var mensajeError by remember { mutableStateOf<String?>(null) }

    val cantNum = if (modoCantidadIdx == 1) maxPermitido else (cantidadStr.replace(",", ".").toDoubleOrNull() ?: 0.0)
    val esValido = cantNum > 0 && cantNum <= maxPermitido && motivo.isNotBlank()

    Column(modifier = Modifier.fillMaxSize()) {
        InlineHeader(
            titulo = "Cuarentena · ${lote.numero}",
            icono = if (esBloquear) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
            colorIcono = if (esBloquear) FDColors.Warning else FDColors.Success,
            onVolver = { if (!isProcesando) onVolver() },
            onClose = { if (!isProcesando) onDismissDrawer() }
        )

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (mensajeError != null) InlineError(mensajeError!!)

            // Barra visual nítida — verde disponible · ámbar cuarentena (sin weight 0)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(100.dp)).background(FDColors.Border)) {
                    val total = (totalDisponible + totalBloqueada).coerceAtLeast(1.0)
                    val dispFrac = (totalDisponible / total).toFloat().coerceIn(0f, 1f)
                    when {
                        dispFrac <= 0f -> Box(modifier = Modifier.fillMaxSize().background(FDColors.Warning))
                        dispFrac >= 1f -> Box(modifier = Modifier.fillMaxSize().background(FDColors.Success))
                        else -> {
                            Box(modifier = Modifier.fillMaxHeight().weight(dispFrac).background(FDColors.Success))
                            Box(modifier = Modifier.fillMaxHeight().weight(1f - dispFrac).background(FDColors.Warning))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Mostrador ${formatearCantidadDecimal(totalDisponible)}", style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.Success, fontWeight = FontWeight.Bold))
                    Text("Cuarentena ${formatearCantidadDecimal(totalBloqueada)}", style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.Warning, fontWeight = FontWeight.Bold))
                }
            }

            // Formulario directo (sin tarjetas decorativas)
            EnterpriseSegmentedControl(
                options = listOf("Retener (${formatearCantidadDecimal(totalDisponible)})", "Liberar (${formatearCantidadDecimal(totalBloqueada)})"),
                selectedIndex = selectedIndex,
                onSelect = {
                    selectedIndex = it
                    motivo = motivoInicialInline()
                    modoCantidadIdx = 0
                    cantidadStr = formatearCantidadDecimal(minimoStepperDecimal(if (it == 0) totalDisponible else totalBloqueada))
                    mensajeError = null
                },
                enabled = !isProcesando,
                activeColor = if (esBloquear) FDColors.Warning else FDColors.Success
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (esBloquear) "¿Cuánto retienes? *" else "¿Cuánto liberas? *", style = FDType.Label.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp))
                EnterpriseSegmentedControl(
                    options = listOf("Parcial", "Todo (${formatearCantidadDecimal(maxPermitido)})"),
                    selectedIndex = modoCantidadIdx,
                    onSelect = {
                        modoCantidadIdx = it
                        cantidadStr = if (it == 1) formatearCantidadDecimal(maxPermitido) else ""
                        mensajeError = null
                    },
                    enabled = !isProcesando
                )
                if (modoCantidadIdx == 0) {
                    StepperCantidadDecimal(
                        cantidad = cantNum,
                        onCantidadChange = { cantidadStr = formatearCantidadDecimal(it); mensajeError = null },
                        minimo = minimoStepperDecimal(maxPermitido),
                        maximo = maxPermitido,
                        unidad = product.empaque.ifBlank { "Und" }
                    )
                }
            }

            EnterpriseInputField(
                value = motivo,
                onValueChange = { motivo = it; mensajeError = null },
                enabled = !isProcesando,
                label = "Motivo sanitario *",
                placeholder = "Escribe el motivo sanitario real",
                minLines = 2, singleLine = false
            )

            Text(
                if (esBloquear) "Quedarán ${formatearCantidadDecimal(totalDisponible - cantNum)} ${product.empaque} en mostrador."
                else "Quedarán ${formatearCantidadDecimal(totalBloqueada - cantNum)} ${product.empaque} en cuarentena.",
                style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = if (esBloquear) FDColors.Warning else FDColors.Success
            )
        }

        // Botón principal fijo (fuera del scroll); el volver ya está en la flecha de la cabecera
        Button(
            onClick = {
                if (isProcesando) return@Button
                isProcesando = true; mensajeError = null
                onCambiarBloqueo(lote, esBloquear, cantNum, motivo) { result ->
                    isProcesando = false
                    if (result.isSuccess) onDismissDrawer()
                    else mensajeError = TraductorErroresHumanos.traducir(result.exceptionOrNull(), "cambiar la cuarentena del lote").texto()
                }
            },
            enabled = esValido && !isProcesando,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (esBloquear) FDColors.Warning else FDColors.Success, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp).height(48.dp)
        ) {
            if (isProcesando) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("PROCESANDO", style = FDType.Label.copy(fontSize = 11.sp, color = Color.White))
            } else {
                Text(if (esBloquear) "CONFIRMAR RETENCIÓN" else "LIBERAR", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White))
            }
        }
    }
}
