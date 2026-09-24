package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDCampoTexto

/**
 * Panel de cobro directo para métodos electrónicos (Yape, Plin, Tarjetas POS, Transferencias bancarias).
 * Muestra la confirmación del método, campo opcional de N° de operación y los datos de la cuenta/titular de la sede.
 */
@Composable
fun PanelPagoDirecto(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    tipoId: String,
    nombreMetodo: String,
    icono: ImageVector,
    instancia: InstanciaPago?,
    onActualizarLineas: (List<PagoVenta>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Sincronizar automáticamente que la línea de pago cubra el 100% del total conservando N° operación
        LaunchedEffect(uiState.total, tipoId) {
            val total = uiState.total
            val lineaActual = uiState.lineasPago.firstOrNull()
            val opExistente = if (lineaActual?.tipoId == tipoId) lineaActual.numeroOperacion else ""
            if (lineaActual == null || lineaActual.tipoId != tipoId || lineaActual.monto != total) {
                onActualizarLineas(
                    listOf(
                        PagoVenta(
                            tipoId = tipoId,
                            instanciaId = instancia?.id ?: "",
                            nombreMetodo = nombreMetodo,
                            monto = total,
                            numeroOperacion = opExistente
                        )
                    )
                )
            }
        }

        // Ficha única y compacta: método + total
        Surface(
            color = FDColors.InputBackground.copy(alpha = 0.5f),
            shape = FDShapes.Small,
            border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = nombreMetodo,
                    style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)}",
                    style = FDType.Numeric.copy(fontSize = 17.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Primary
                )
            }
        }

        // N° de operación opcional
        val lineaActual = uiState.lineasPago.firstOrNull()
        val numeroOp = if (lineaActual?.tipoId == tipoId) lineaActual.numeroOperacion else ""

        FDCampoTexto(
            valor = numeroOp,
            onValorCambio = { nuevoOp ->
                val opLimpio = nuevoOp.take(20)
                onActualizarLineas(
                    listOf(
                        PagoVenta(
                            tipoId = tipoId,
                            instanciaId = instancia?.id ?: "",
                            nombreMetodo = nombreMetodo,
                            monto = uiState.total,
                            numeroOperacion = opLimpio
                        )
                    )
                )
            },
            etiqueta = "N° de operación (opcional)",
            placeholder = "Ej. 0457123",
            textoAyuda = "Escríbelo si tu Yape o banco te dio un número. Sale impreso en el ticket.",
            modifier = Modifier.fillMaxWidth()
        )

        // Datos del método (número Yape, cuenta, titular)
        val datosMetodo = instancia?.datos.orEmpty().filterValues { it.isNotBlank() }
        if (datosMetodo.isNotEmpty()) {
            Surface(
                color = FDColors.SurfaceElevated,
                shape = FDShapes.Small,
                border = BorderStroke(1.dp, FDColors.BorderStrong),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = FDColors.Primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = datosMetodo.entries.joinToString(" · ") { (k, v) -> "${k.replaceFirstChar { it.uppercase() }}: $v" },
                        style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }
    }
}
