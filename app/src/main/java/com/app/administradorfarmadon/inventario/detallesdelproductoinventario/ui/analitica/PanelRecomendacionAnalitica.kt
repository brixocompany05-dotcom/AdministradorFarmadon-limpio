package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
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
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.RecomendacionAnalitica
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.TonoRecomendacion

/**
 * Banner Ejecutivo de Diagnóstico de Demanda estilo iPadOS.
 *
 * Muestra el diagnóstico principal en formato gráfico y compacto:
 * burbuja de icono translúcida, titular limpio en una sola línea, píldora de
 * estado patrimonial y acción directa sin textos densos ni bordes alarmistas.
 *
 * @param recomendacion Resultado determinista del motor.
 * @param esCompacto true cuando el ancho es reducido.
 * @param periodoTruncado true cuando el tope de seguridad recortó el mes.
 * @param mostrarDetalle true si el desglose matemático está abierto.
 * @param onMostrarDetalleChange Aviso para abrir o cerrar el desglose.
 * @param accionPrincipal Acción directa opcional (asignar proveedor / definir mínimo).
 * @param modifier Modificador externo.
 */
@Composable
fun PanelRecomendacionAnalitica(
    recomendacion: RecomendacionAnalitica,
    esCompacto: Boolean = false,
    periodoTruncado: Boolean = false,
    mostrarDetalle: Boolean = false,
    onMostrarDetalleChange: (Boolean) -> Unit = {},
    accionPrincipal: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val color = when (recomendacion.tono) {
        TonoRecomendacion.VERDE -> EstiloApple.verde
        TonoRecomendacion.AMBAR -> EstiloApple.ambar
        TonoRecomendacion.ROJO -> EstiloApple.rojo
        TonoRecomendacion.AZUL -> EstiloApple.acento
    }
    val icono = when (recomendacion.tono) {
        TonoRecomendacion.VERDE, TonoRecomendacion.AZUL -> Icons.Outlined.CheckCircle
        TonoRecomendacion.AMBAR -> Icons.Outlined.Shield
        TonoRecomendacion.ROJO -> Icons.Outlined.WarningAmber
    }
    // El estado del desglose vive arriba para no perderse al cambiar de
    // pestaña y volver (R33).

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    stiffness = Spring.StiffnessMedium,
                    dampingRatio = Spring.DampingRatioNoBouncy
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(color.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icono,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = recomendacion.titulo,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoTitulo
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val chipTexto = recomendacion.chips.firstOrNull() ?: if (recomendacion.tono == TonoRecomendacion.VERDE || recomendacion.tono == TonoRecomendacion.AMBAR) "Stock Seguro" else "Atención"
                            InsigniaCapsula(
                                texto = chipTexto,
                                color = color,
                                colorTexto = EstiloApple.textoTitulo
                            )
                        }
                        Text(
                            text = recomendacion.detalle,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                color = EstiloApple.textoSecundario
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (accionPrincipal != null) {
                    Spacer(Modifier.width(12.dp))
                    Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                        accionPrincipal()
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (mostrarDetalle) "Ocultar desglose" else "Ver desglose",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.acento
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onMostrarDetalleChange(!mostrarDetalle) }
                        .padding(horizontal = 6.dp, vertical = 12.dp)
                )

                if (!esCompacto && recomendacion.coberturaDias != null) {
                    Text(
                        text = "${recomendacion.coberturaDias} ${if (recomendacion.coberturaDias == 1) "día de stock" else "días de stock"}",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoSecundario
                        )
                    )
                }

                // El periodo vive dentro de la tarjeta grande: ahorra una fila
                // completa de la pestaña y no se pierde al leer la decisión.
                InsigniaCapsula(
                    texto = if (periodoTruncado) "30 días · parcial" else "Últimos 30 días",
                    color = if (periodoTruncado) EstiloApple.ambar else EstiloApple.textoSecundario
                )
            }

            if (periodoTruncado) {
                Text(
                    text = "Ventana parcial: las semanas más antiguas pueden salir cortas.",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.ambar
                )
            }

            AnimatedVisibility(visible = mostrarDetalle) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)
                    Text(
                        text = recomendacion.porque,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, lineHeight = 16.sp, color = EstiloApple.textoSecundario)
                    )
                    Text(
                        text = recomendacion.confianza,
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = EstiloApple.textoMuted)
                    )
                }
            }
        }
    }
}
