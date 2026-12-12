package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.DecisionAutoConfiguracion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.SugerenciaConfiguracionProducto
import kotlin.math.abs

/**
 * Tarjeta de sugerencia automática de configuración.
 *
 * Propone solo dos ajustes: stock mínimo y aviso de vencimiento. La persona
 * los aplica con un toque; la tarjeta nunca cambia precios, códigos, ubicación,
 * estado, lotes ni FEFO.
 *
 * @param producto Ficha del producto para mostrar cajas y tabletas.
 * @param sugerencia Resultado del motor; null si aún no se puede calcular.
 * @param stockMinimoActual Mínimo vigente en el borrador.
 * @param diasActual Días de aviso vigentes en el borrador.
 * @param cargando true mientras se leen ventas o pedidos del proveedor.
 * @param error Causa real si el mes no se pudo leer.
 * @param isGuardando true mientras se guarda la configuración.
 * @param autoActivo true si el producto se ajusta solo.
 * @param decisionAuto Decisión del motor para este momento.
 * @param onCambiarAuto Enciende o apaga el ajuste automático.
 * @param onAplicar Aplica los dos valores sugeridos en una sola escritura.
 */
@Composable
internal fun SeccionSugerenciaAutomatica(
    producto: MoldeProductos,
    sugerencia: SugerenciaConfiguracionProducto?,
    stockMinimoActual: Double,
    diasActual: Int,
    cargando: Boolean,
    error: String?,
    isGuardando: Boolean,
    autoActivo: Boolean,
    decisionAuto: DecisionAutoConfiguracion?,
    onCambiarAuto: (Boolean) -> Unit,
    onAplicar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val minimoSugerido = sugerencia?.stockMinimoBase
    val diasSugeridos = sugerencia?.diasAlertaVencimiento
    val cambioMinimo = minimoSugerido != null &&
        abs(minimoSugerido - stockMinimoActual) > 0.001
    val cambioDias = diasSugeridos != null && diasSugeridos != diasActual
    val hayCambio = cambioMinimo || cambioDias

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "AUTOMÁTICO",
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.5.sp, letterSpacing = 0.5.sp),
            color = EstiloApple.grisGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // ── FILA 1: AJUSTE AUTOMÁTICO ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle neutral Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lightbulb,
                            contentDescription = null,
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Ajuste automático",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (autoActivo) "Basado en ventas de 30 días" else "Modo manual",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    InterruptorApple(
                        activo = autoActivo,
                        onToggle = { onCambiarAuto(!autoActivo) }
                    )
                }

                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.35f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 58.dp)
                )

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                when {
                    cargando -> Text(
                        text = "Calculando…",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )

                    error != null -> Text(
                        text = "Sin conexión para calcular: $error",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.rojo
                    )

                    sugerencia == null -> Text(
                        text = "Sin historial suficiente aún.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )

                    !sugerencia.tieneSugerencia -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = sugerencia.motivo,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IndicadorMuestraBaja(sugerencia)
                    }

                    else -> {
                        if (autoActivo) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val minTxt = minimoSugerido?.let { textoMinimo(it, producto) } ?: "1"
                                val diasTxt = diasSugeridos?.let { "$it d" } ?: "120 d"
                                Text(
                                    text = "Mín. $minTxt · Aviso $diasTxt",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                IndicadorMuestraBaja(sugerencia)
                            }
                        } else {
                            FilaSugerencia(
                                etiqueta = "Stock mínimo",
                                actual = textoMinimo(stockMinimoActual, producto),
                                sugerido = minimoSugerido?.let { textoMinimo(it, producto) }.orEmpty(),
                                hayCambio = cambioMinimo
                            )
                            FilaSugerencia(
                                etiqueta = "Aviso de vencimiento",
                                actual = textoDias(diasActual),
                                sugerido = diasSugeridos?.let(::textoDias).orEmpty(),
                                hayCambio = cambioDias
                            )
                            if (hayCambio) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IndicadorMuestraBaja(sugerencia)
                                    BotonPastilla(
                                        texto = if (isGuardando) "Guardando…" else "Aplicar sugerencia",
                                        onClick = onAplicar,
                                        habilitado = !isGuardando,
                                        destacado = true
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Coincide con la sugerencia",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                        color = EstiloApple.verde
                                    )
                                    IndicadorMuestraBaja(sugerencia)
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

/**
 * Muestra una insignia discreta solo cuando el historial tiene pocas ventas o pedidos.
 */
@Composable
private fun IndicadorMuestraBaja(sugerencia: SugerenciaConfiguracionProducto) {
    val ventas = sugerencia.ventasNetas30Dias
    val pedidos = sugerencia.muestrasReposicion
    val muestraBaja = (ventas in 0..2) || pedidos < 2
    if (muestraBaja) {
        InsigniaCapsula(texto = "Muestra baja", color = EstiloApple.ambar)
    }
}

/**
 * Fila de comparación entre el valor vigente y el sugerido.
 *
 * @param etiqueta Nombre del ajuste.
 * @param actual Valor vigente.
 * @param sugerido Valor sugerido.
 * @param hayCambio true cuando los valores difieren.
 */
@Composable
private fun FilaSugerencia(
    etiqueta: String,
    actual: String,
    sugerido: String,
    hayCambio: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno,
            color = FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (hayCambio) "$actual  →  $sugerido" else actual,
            style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
            color = if (hayCambio) EstiloApple.acento else FDColors.TextPrimary,
            maxLines = 1
        )
    }
}

/**
 * Formatea el mínimo como cajas + tabletas; evita "0 tabletas" cuando no hay.
 *
 * @param cantidad Cajas del envase maestro.
 * @param producto Ficha del producto.
 * @return Texto legible.
 */
private fun textoMinimo(cantidad: Double, producto: MoldeProductos): String =
    if (cantidad <= 0.001) "0" else FormatoCantidadInventario.formatear(cantidad, producto)

/**
 * Días con singular y plural correctos.
 *
 * @param dias Cantidad de días.
 * @return "1 día" o "30 días".
 */
private fun textoDias(dias: Int): String =
    if (dias == 1) "1 día" else "$dias días"
