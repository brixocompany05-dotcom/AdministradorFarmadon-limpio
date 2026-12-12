package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Percent
import compose.icons.feathericons.RotateCcw
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino

/**
 * Categorías simples de Reglas de caja para mostrar una sola área clara a la vez.
 */
enum class CategoriaReglaPos(val titulo: String, val icono: ImageVector, val colorAcento: Color) {
    COBROS("Cobros y efectivo", FeatherIcons.CreditCard, Color(0xFF34C759)),
    DESCUENTOS("Descuentos", FeatherIcons.Percent, Color(0xFF007AFF)),
    TICKETS("Tickets y recetas", FeatherIcons.FileText, Color(0xFF5856D6)),
    DEVOLUCIONES("Devoluciones", FeatherIcons.RotateCcw, Color(0xFFFF9500))
}

/**
 * Resume en 1 línea comprensible qué está configurado en cada categoría.
 */
fun resumenCategoriaPos(categoria: CategoriaReglaPos, state: PosConfigUiState): String {
    return when (categoria) {
        CategoriaReglaPos.COBROS -> {
            val pago = if (state.permitirPagoMixto) "Pago combinado" else "Un método"
            val retiro = state.retiroMaxStr.toDoubleOrNull() ?: 0.0
            val retiroTxt = if (retiro > 0.0) "Retiro máx. S/ ${retiro.toInt()}" else "Sin tope de retiro"
            "$pago · $retiroTxt"
        }
        CategoriaReglaPos.DESCUENTOS -> {
            val pct = state.maxPctStr.toDoubleOrNull() ?: 0.0
            val monto = state.maxMontoStr.toDoubleOrNull() ?: 0.0
            when {
                pct > 0.0 && monto > 0.0 -> "Hasta ${pct.toInt()}% · S/ ${monto.toInt()}"
                pct > 0.0 -> "Hasta ${pct.toInt()}% por venta"
                monto > 0.0 -> "Hasta S/ ${monto.toInt()} por venta"
                else -> "Sin límite fijo"
            }
        }
        CategoriaReglaPos.TICKETS -> {
            val copias = state.copiasTicketStr.toIntOrNull() ?: 1
            val copiaTxt = if (copias == 1) "1 copia" else "$copias copias"
            val recetaTxt = if (state.exigirConfirmacionReceta) "Pide receta" else "Sin aviso receta"
            "$copiaTxt · $recetaTxt"
        }
        CategoriaReglaPos.DEVOLUCIONES -> {
            val dias = state.plazoDevolucionDiasStr.toIntOrNull() ?: 0
            val plazoTxt = when (dias) {
                0 -> "Sin límite de días"
                1 -> "Solo mismo día"
                else -> "Hasta $dias días"
            }
            val cambioTxt = if (state.permitirCambioProducto) "Con cambio" else "Sin cambio"
            "$plazoTxt · $cambioTxt"
        }
    }
}

/**
 * Riel lateral compacto estilo Ajustes de iPadOS para navegar entre las 4 áreas de Reglas de caja.
 */
@Composable
fun RielSeccionesPosVertical(
    seleccionada: CategoriaReglaPos,
    state: PosConfigUiState,
    onSeleccionar: (CategoriaReglaPos) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Áreas de caja",
                style = EstiloApple.tituloGrupo,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
            )

            CategoriaReglaPos.entries.forEachIndexed { index, categoria ->
                val activa = categoria == seleccionada
                val interaction = remember { MutableInteractionSource() }
                val presionado by interaction.collectIsPressedAsState()
                val fondo by animateColorAsState(
                    targetValue = when {
                        activa -> EstiloApple.acento.copy(alpha = 0.12f)
                        presionado -> EstiloApple.fondoPista
                        else -> Color.Transparent
                    },
                    animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                    label = "fondoCatPos"
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(fondo)
                        .heightIn(min = 52.dp)
                        .clickable(
                            interactionSource = interaction,
                            indication = null
                        ) { onSeleccionar(categoria) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconoAjusteApple(
                        icono = categoria.icono,
                        color = categoria.colorAcento,
                        atenuado = !activa
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = categoria.titulo,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (activa) EstiloApple.acento else FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = resumenCategoriaPos(categoria, state),
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Icon(
                        imageVector = FeatherIcons.ChevronRight,
                        contentDescription = null,
                        tint = if (activa) EstiloApple.acento else EstiloApple.grisIcono.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (index < CategoriaReglaPos.entries.lastIndex) {
                    SeparadorFino()
                }
            }
        }
    }
}

/**
 * Selector horizontal compacto en píldoras para ventanas pequeñas.
 */
@Composable
fun SelectorSeccionesPosHorizontal(
    seleccionada: CategoriaReglaPos,
    onSeleccionar: (CategoriaReglaPos) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CategoriaReglaPos.entries.forEach { categoria ->
            val activa = categoria == seleccionada
            Surface(
                onClick = { onSeleccionar(categoria) },
                shape = RoundedCornerShape(99.dp),
                color = if (activa) EstiloApple.acento else EstiloApple.fondoTarjeta,
                border = BorderStroke(0.6.dp, if (activa) EstiloApple.acento else FDColors.Border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = categoria.icono,
                        contentDescription = null,
                        tint = if (activa) Color.White else EstiloApple.acento,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = categoria.titulo,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (activa) Color.White else FDColors.TextPrimary
                    )
                }
            }
        }
    }
}
