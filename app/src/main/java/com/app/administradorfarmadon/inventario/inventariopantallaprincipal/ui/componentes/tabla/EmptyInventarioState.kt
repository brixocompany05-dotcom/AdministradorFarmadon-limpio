package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple

/**
 * Tipo de estado vacío de la lista de inventario.
 */
enum class IconoVacio {
    TODO_AL_DIA,
    SIN_ALERTAS,
    SIN_PAUSADOS,
    SIN_RESULTADOS,
    VACIO
}

/**
 * Elige el estado visual correcto según el caso de vacío.
 */
fun iconoParaCaso(hasFilters: Boolean, tab: String): IconoVacio {
    return when {
        tab == "POR_REPONER" -> IconoVacio.TODO_AL_DIA
        tab == "POR_VENCER" -> IconoVacio.SIN_ALERTAS
        tab == "PAUSADOS" -> IconoVacio.SIN_PAUSADOS
        hasFilters -> IconoVacio.SIN_RESULTADOS
        else -> IconoVacio.VACIO
    }
}

/**
 * Estado vacío de la tabla de inventario con animación minimalista estilo Apple.
 *
 * Sin íconos de Android, sin chips decorativos y sin párrafos largos:
 * una animación vectorial suave, título claro, subtítulo breve y una sola
 * acción en cápsula cuando aplica.
 */
@Composable
fun EmptyInventarioState(
    hasFilters: Boolean,
    onClearFilters: () -> Unit,
    s: MedidaAdaptativa,
    tab: String = "TODOS",
    onNavigateToCrearProducto: (() -> Unit)? = null,
    onNavigateToImportarCatalogo: (() -> Unit)? = null
) {
    val caso = iconoParaCaso(hasFilters, tab)

    val titulo = when {
        hasFilters -> "Sin resultados"
        tab == "POR_REPONER" -> "Stock al día"
        tab == "POR_VENCER" -> "Sin vencimientos próximos"
        tab == "PAUSADOS" -> "Sin productos pausados"
        else -> "Inventario vacío"
    }

    val subtitulo = when {
        hasFilters -> "Ajusta la búsqueda o limpia los filtros."
        tab == "POR_REPONER" -> "No hay productos por debajo del mínimo."
        tab == "POR_VENCER" -> "Todos los lotes están vigentes."
        tab == "PAUSADOS" -> "Todos los productos están activos."
        else -> "Agrega tu primer producto para empezar."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimacionVacioApple(caso = caso)

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = titulo,
            color = EstiloApple.textoTitulo,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = subtitulo,
            color = EstiloApple.textoSecundario,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 340.dp)
        )

        if (hasFilters || tab != "TODOS" || onNavigateToCrearProducto != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasFilters || tab != "TODOS") {
                    CapsulaAccionVacioApple(
                        texto = if (tab != "TODOS" && !hasFilters) "Ver todos" else "Limpiar filtros",
                        principal = true,
                        onClick = onClearFilters
                    )
                } else if (onNavigateToCrearProducto != null) {
                    CapsulaAccionVacioApple(
                        texto = "+ Nuevo producto",
                        principal = true,
                        onClick = onNavigateToCrearProducto
                    )
                    if (onNavigateToImportarCatalogo != null) {
                        CapsulaAccionVacioApple(
                            texto = "Traer de otra sede",
                            principal = false,
                            onClick = onNavigateToImportarCatalogo
                        )
                    }
                }
            }
        }
    }
}

/**
 * Estado vacío cuando una búsqueda no encuentra coincidencias.
 */
@Composable
fun SinResultadosBusqueda(
    consulta: String,
    codigoParaCrear: String?,
    onCrearConCodigo: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AnimacionVacioApple(caso = IconoVacio.SIN_RESULTADOS)

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Sin resultados para \"$consulta\"",
            color = EstiloApple.textoTitulo,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = if (codigoParaCrear != null) {
                "Este código aún no está registrado."
            } else {
                "Prueba con otro nombre o código."
            },
            color = EstiloApple.textoSecundario,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        if (codigoParaCrear != null) {
            Spacer(modifier = Modifier.height(16.dp))
            CapsulaAccionVacioApple(
                texto = "Crear con código $codigoParaCrear",
                principal = true,
                onClick = { onCrearConCodigo(codigoParaCrear) }
            )
        }
    }
}

/**
 * Animación vectorial minimalista estilo Apple (halo respirante + trazo fino animado).
 */
@Composable
private fun AnimacionVacioApple(caso: IconoVacio) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(caso) { visible = true }

    val progresoEntrada by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "entradaVacio"
    )

    val pulsoInfinito = rememberInfiniteTransition(label = "pulsoVacio")
    val escalaHalo by pulsoInfinito.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haloVacio"
    )

    val colorAcento = when (caso) {
        IconoVacio.TODO_AL_DIA, IconoVacio.SIN_ALERTAS -> EstiloApple.verde
        IconoVacio.SIN_PAUSADOS -> EstiloApple.textoSecundario
        IconoVacio.SIN_RESULTADOS -> EstiloApple.textoSecundario
        IconoVacio.VACIO -> EstiloApple.acento
    }

    Box(
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = 0.85f + (0.15f * progresoEntrada)
                scaleY = 0.85f + (0.15f * progresoEntrada)
                alpha = progresoEntrada
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(72.dp)) {
            val radioHalo = (size.minDimension / 2f) * escalaHalo * 0.92f
            drawCircle(
                color = colorAcento.copy(alpha = 0.10f),
                radius = radioHalo
            )
            drawCircle(
                color = colorAcento.copy(alpha = 0.16f),
                radius = size.minDimension * 0.34f
            )

            val cx = size.width / 2f
            val cy = size.height / 2f
            val stroke = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            when (caso) {
                IconoVacio.TODO_AL_DIA, IconoVacio.SIN_ALERTAS -> {
                    val path = Path().apply {
                        moveTo(cx - 10.dp.toPx(), cy + 1.dp.toPx())
                        lineTo(cx - 3.dp.toPx(), cy + 8.dp.toPx())
                        lineTo(cx + 11.dp.toPx(), cy - 7.dp.toPx())
                    }
                    drawPath(path = path, color = colorAcento, style = stroke)
                }

                IconoVacio.SIN_PAUSADOS -> {
                    val offsetX = 5.dp.toPx()
                    val halfH = 8.dp.toPx()
                    drawLine(
                        color = colorAcento,
                        start = Offset(cx - offsetX, cy - halfH),
                        end = Offset(cx - offsetX, cy + halfH),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = colorAcento,
                        start = Offset(cx + offsetX, cy - halfH),
                        end = Offset(cx + offsetX, cy + halfH),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                IconoVacio.SIN_RESULTADOS -> {
                    val r = 8.dp.toPx()
                    val centerLupa = Offset(cx - 2.dp.toPx(), cy - 2.dp.toPx())
                    drawCircle(
                        color = colorAcento,
                        radius = r,
                        center = centerLupa,
                        style = stroke
                    )
                    drawLine(
                        color = colorAcento,
                        start = Offset(centerLupa.x + r * 0.72f, centerLupa.y + r * 0.72f),
                        end = Offset(cx + 10.dp.toPx(), cy + 10.dp.toPx()),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                IconoVacio.VACIO -> {
                    val w = 22.dp.toPx()
                    val h = 18.dp.toPx()
                    drawRoundRect(
                        color = colorAcento,
                        topLeft = Offset(cx - w / 2f, cy - h / 2f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = stroke
                    )
                    drawLine(
                        color = colorAcento,
                        start = Offset(cx - w / 2f, cy - h * 0.12f),
                        end = Offset(cx + w / 2f, cy - h * 0.12f),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun CapsulaAccionVacioApple(
    texto: String,
    principal: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (principal) EstiloApple.acento else EstiloApple.fondoPista)
            .toqueApple(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            color = if (principal) Color.White else EstiloApple.textoTitulo,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
