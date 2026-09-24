package com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.cierrecaja.arqueo.logica.CalculadoraArqueoPos
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
import com.app.administradorfarmadon.ventas.compartido.ui.POSBadge
import com.app.administradorfarmadon.ventas.compartido.ui.POSDenominationCounter
import java.util.Locale
import kotlin.math.abs

/**
 * Panel interactivo para el conteo físico de billetes y monedas en gaveta.
 */
@Composable
fun PanelArqueoDenominaciones(
    uiState: CierreCajaUiState,
    modoConteoBilletes: Boolean,
    simboloMoneda: String,
    onCambiarModo: (Boolean) -> Unit,
    onActualizarDenominacion: (String, Int) -> Unit
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Conteo Físico de Arqueo",
                    style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    "Ingresa la cantidad física de billetes y monedas en gaveta",
                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }

            // Selector Billetes / Monedas
            Row(
                modifier = Modifier
                    .width(220.dp)
                    .background(FDColors.InputBackground, FDShapes.Small)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabMiniArqueo(
                    "Billetes",
                    modoConteoBilletes,
                    modifier = Modifier.weight(1f),
                    enabled = !uiState.procesandoAccion
                ) { onCambiarModo(true) }
                TabMiniArqueo(
                    "Monedas",
                    !modoConteoBilletes,
                    modifier = Modifier.weight(1f),
                    enabled = !uiState.procesandoAccion
                ) { onCambiarModo(false) }
            }
        }

        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

        val denoms = if (modoConteoBilletes) {
            CalculadoraArqueoPos.DENOMINACIONES_BILLETES
        } else {
            CalculadoraArqueoPos.DENOMINACIONES_MONEDAS
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(denoms) { denom ->
                val cant = uiState.conteoDenominaciones[denom] ?: 0
                POSDenominationCounter(
                    denominacion = denom,
                    cantidad = cant,
                    onCantidadChange = { nuevaCant -> onActualizarDenominacion(denom, nuevaCant) },
                    simbolo = simboloMoneda,
                    esMoneda = !modoConteoBilletes,
                    enabled = !uiState.procesandoAccion
                )
            }
        }

        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

        // Barra de Totales (ciego: se oculta hasta confirmar)
        Surface(
            color = FDColors.InputBackground,
            shape = FDShapes.Medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.esCierreCiego) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Conteo a ciegas: el resultado se muestra al confirmar.",
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                }
            } else {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "TOTAL CONTADO EN GAVETA",
                            style = FDType.Label.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = FDColors.TextSecondary
                            )
                        )
                        Text(
                            formatearMoneda(uiState.totalContado),
                            style = FDType.Numeric.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = FDColors.TextPrimary
                            )
                        )
                    }

                    val dif = uiState.diferenciaEfectivo
                    val (colorDif, textoDif) = when {
                        abs(dif) < 0.01 -> FDColors.Success to "CUADRADA"
                        dif < 0 -> FDColors.Error to "FALTANTE"
                        else -> FDColors.Warning to "SOBRANTE"
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "DIFERENCIA",
                                style = FDType.Label.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorDif
                                )
                            )
                            POSBadge(
                                texto = textoDif,
                                tipo = if (abs(dif) < 0.01) TipoEstadoFarmadon.EXITO else TipoEstadoFarmadon.PELIGRO
                            )
                        }
                        Text(
                            formatearMoneda(dif),
                            style = FDType.Numeric.copy(
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = colorDif
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TabMiniArqueo(
    label: String,
    activo: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (activo) FDColors.Primary else Color.Transparent,
        shape = FDShapes.Small,
        modifier = modifier.height(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = FDType.Label.copy(
                    fontSize = 12.sp,
                    fontWeight = if (activo) FontWeight.Black else FontWeight.Bold
                ),
                color = if (activo) FDColors.PrimaryText else FDColors.TextTertiary
            )
        }
    }
}
