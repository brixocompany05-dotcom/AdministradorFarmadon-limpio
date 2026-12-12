package com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonLiquidoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.ventas.cierrecaja.logica.ReglaArqueoCierre
import java.util.Locale
import kotlin.math.abs

/**
 * Confirmación de cierre de turno (sin bloqueos ni trampas).
 *
 * Si la caja no cuadra (faltante o sobrante), advierte con calma, ofrece declarar
 * el faltante como egreso en un toque si olvidaron registrarlo, y permite
 * confirmar el cierre directamente si prefieren dejar el faltante asentado.
 */
@Composable
fun DialogoConfirmarCierre(
    procesando: Boolean,
    totalContado: Double = 0.0,
    efectivoEsperado: Double = 0.0,
    cantidadVentas: Int = 0,
    totalVentas: Double = 0.0,
    conteoDenominaciones: Map<String, Int> = emptyMap(),
    errorCierre: String? = null,
    simboloMoneda: String = "S/",
    onDeclararEgresoFaltante: ((Double) -> Unit)? = null,
    onConfirmar: () -> Unit,
    onCerrar: () -> Unit
) {
    val esperadoNegativo = efectivoEsperado < -ReglaArqueoCierre.UMBRAL_ESPERADO
    val diff = totalContado - efectivoEsperado
    val faltante = if (esperadoNegativo) 0.0 else ReglaArqueoCierre.evaluarFaltante(totalContado, efectivoEsperado)
    val sobrante = if (!esperadoNegativo && diff > ReglaArqueoCierre.UMBRAL_ESPERADO) diff else 0.0
    val formato: (Double) -> String = { m ->
        "$simboloMoneda ${String.format(Locale.US, "%.2f", m)}"
    }

    Dialog(
        onDismissRequest = {
            if (!procesando) {
                onCerrar()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!procesando && errorCierre.isNullOrBlank()) {
                    Text(
                        text = when {
                            esperadoNegativo -> "Salidas mayores al efectivo"
                            faltante > 0.0 -> "La caja no cuadra"
                            sobrante > 0.0 -> "Sobrante en caja"
                            else -> "¿Cerrar el turno?"
                        },
                        style = EstiloApple.tituloSeccion,
                        color = FDColors.TextPrimary
                    )
                }

                val estadoVisual = when {
                    procesando -> 1
                    !errorCierre.isNullOrBlank() -> 2
                    else -> 0
                }
                AnimatedContent(
                    targetState = estadoVisual,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "estadoCerrar"
                ) { fase ->
                    when (fase) {
                        1 -> {
                            val filtroConteo = FiltrosAnimacionCierre.clasificarConteo(conteoDenominaciones)
                            val textoConteo = when (filtroConteo) {
                                FiltroConteoCierre.SOLO_BILLETES -> "Contando billetes y cerrando..."
                                FiltroConteoCierre.SOLO_MONEDAS -> "Contando monedas y cerrando..."
                                FiltroConteoCierre.AMBOS -> "Contando billetes y monedas..."
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AnimacionCierreCaja.Procesando(filtro = filtroConteo)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    "Cerrando tu turno",
                                    style = EstiloApple.tituloSeccion,
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    textoConteo,
                                    style = EstiloApple.cuerpo,
                                    color = EstiloApple.textoSecundario,
                                    maxLines = 1
                                )
                            }
                        }
                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AnimacionCierreCaja.Resultado(filtro = FiltroResultadoCierre.ERROR_CONEXION)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    "No se pudo cerrar el turno",
                                    style = EstiloApple.tituloSeccion,
                                    color = FDColors.TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = errorCierre ?: "Revisa tu conexión e intenta de nuevo.",
                                    style = EstiloApple.cuerpo,
                                    color = EstiloApple.textoSecundario
                                )
                            }
                        }
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            when {
                                esperadoNegativo -> {
                                    Surface(
                                        color = EstiloApple.ambar.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Las salidas del turno superaron al efectivo ingresado en ${formato(abs(efectivoEsperado))} (contaste ${formato(totalContado)}).",
                                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                                color = FDColors.TextPrimary
                                            )
                                            Text(
                                                text = "Si cubriste un gasto de tu bolsillo o falta anotar una reposición, puedes cerrar el turno igual y quedará asentado para administración.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                color = EstiloApple.textoSecundario
                                            )
                                        }
                                    }
                                }
                                faltante > 0.0 -> {
                                    Surface(
                                        color = EstiloApple.ambar.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Faltan ${formato(faltante)} respecto al esperado (${formato(efectivoEsperado)}).",
                                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                                color = FDColors.TextPrimary
                                            )
                                            Text(
                                                text = "Si salió dinero sin anotar (gasto, vuelto o retiro), decláralo como egreso antes de cerrar. Si no sabes el motivo, puedes cerrar el turno igual.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                color = EstiloApple.textoSecundario
                                            )
                                            if (onDeclararEgresoFaltante != null) {
                                                Surface(
                                                    onClick = { onDeclararEgresoFaltante(faltante) },
                                                    shape = CircleShape,
                                                    color = EstiloApple.fondoTarjeta,
                                                    border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.5f))
                                                ) {
                                                    Text(
                                                        text = "Declarar egreso de ${formato(faltante)}",
                                                        style = EstiloApple.cuerpoPequeno.copy(
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 12.5.sp
                                                        ),
                                                        color = EstiloApple.ambar,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                sobrante > 0.0 -> {
                                    Text(
                                        text = "Sobran ${formato(sobrante)} frente al esperado. Puedes confirmar y este sobrante quedará registrado en el cierre.",
                                        style = EstiloApple.cuerpo,
                                        color = EstiloApple.textoSecundario
                                    )
                                }
                                else -> {
                                    Surface(
                                        color = EstiloApple.verde.copy(alpha = 0.09f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Caja cuadrada: ${formato(totalContado)} contado = ${formato(efectivoEsperado)} esperado.",
                                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                                color = FDColors.TextPrimary
                                            )
                                            Text(
                                                text = "$cantidadVentas ventas en el turno (${formato(totalVentas)} total). Esta acción cierra el turno.",
                                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                                color = EstiloApple.textoSecundario
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                }

                when {
                    procesando -> Unit
                    !errorCierre.isNullOrBlank() -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            BotonLiquidoApple(
                                texto = "Intentar de nuevo",
                                onClick = onConfirmar,
                                habilitado = true
                            )
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BotonTexto(
                                texto = "Volver",
                                onClick = onCerrar
                            )
                            Spacer(modifier = Modifier.size(width = 8.dp, height = 0.dp))
                            BotonLiquidoApple(
                                texto = if (faltante > 0.0 || esperadoNegativo) "Cerrar igual" else "Cerrar turno",
                                onClick = onConfirmar,
                                habilitado = true
                            )
                        }
                    }
                }
            }
        }
    }
}
