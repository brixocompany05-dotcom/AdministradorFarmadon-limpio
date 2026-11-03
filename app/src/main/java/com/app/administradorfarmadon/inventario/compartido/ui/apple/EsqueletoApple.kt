package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import kotlinx.coroutines.delay

/**
 * Esqueleto de carga estilo Apple, dueño único del placeholder de cualquier
 * dato que llega de internet.
 *
 * No es el bloque gris que "respira" de Android: es una superficie suave con
 * un brillo fino que la recorre en diagonal, como las tarjetas de iOS mientras
 * cargan. Respeta el modo oscuro y no inventa contenido.
 *
 * Es un componente padre: cualquier campo que espere una lista o un dato de la
 * nube lo usa con su propio tamaño. No conoce de negocios ni de pantallas.
 *
 * @param modifier Tamaño y posición del bloque (el llamador decide).
 * @param forma Esquinas del bloque (redondeadas por defecto).
 */
@Composable
fun EsqueletoApple(
    modifier: Modifier = Modifier,
    forma: Shape = RoundedCornerShape(8.dp)
) {
    val transicion = rememberInfiniteTransition(label = "esqueletoApple")
    val avance by transicion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "barridoEsqueleto"
    )
    val base = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE9E9EE)
    val brillo = Color.White.copy(alpha = if (FDColors.isDark) 0.06f else 0.5f)
    val densidad = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .clip(forma)
            .background(base)
    ) {
        val ancho = with(densidad) { maxWidth.toPx() }
            .takeIf { it.isFinite() && it > 0f } ?: 240f
        val alto = with(densidad) { maxHeight.toPx() }
            .takeIf { it.isFinite() && it > 0f } ?: 14f
        val inicio = -ancho + (ancho * 2f * avance)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            base.copy(alpha = 0f),
                            brillo,
                            base.copy(alpha = 0f)
                        ),
                        start = Offset(inicio, 0f),
                        end = Offset(inicio + ancho * 0.65f, alto)
                    )
                )
        )
    }
}

/**
 * Fila de esqueleto con la forma de una opción de catálogo: círculo a la
 * izquierda y dos líneas a la derecha. Se usa dentro de los selectores de
 * categoría y proveedor mientras la lista viaja por la red.
 *
 * @param modifier Modificador de la fila.
 */
@Composable
fun EsqueletoFilaApple(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EsqueletoApple(modifier = Modifier.size(30.dp), forma = CircleShape)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EsqueletoApple(modifier = Modifier.fillMaxWidth(0.55f).height(12.dp))
            EsqueletoApple(modifier = Modifier.fillMaxWidth(0.35f).height(10.dp))
        }
    }
}

/**
 * Lista de filas de esqueleto para un selector mientras no hay datos.
 *
 * @param filas Cuántas filas dibujar (4 por defecto).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EsqueletoListaApple(
    filas: Int = 4,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        repeat(filas) {
            EsqueletoFilaApple()
        }
    }
}

/**
 * Aviso suave de un catálogo que no se pudo leer (permiso o sesión).
 *
 * No es un error rojo ni un botón: una franja ámbar con la causa en palabras
 * simples, para que la persona sepa qué pasa sin que la pantalla la acuse.
 *
 * @param texto Causa y salida real.
 * @param modifier Modificador del aviso.
 */
@Composable
fun AvisoCatalogoApple(
    texto: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.ambar.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = texto,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

/**
 * Aviso tranquilo de espera: aparece recién a los 4 segundos, cuando la carga
 * ya se siente larga, y desaparece solo cuando llegan los datos.
 *
 * No es un error ni un botón: el esqueleto sigue animándose y la reconexión
 * ocurre por dentro. Se usa dentro del selector, donde la persona mira la
 * lista que está esperando.
 *
 * @param cargando true mientras el catálogo siga sin datos.
 * @param texto Mensaje en palabras simples (sin "Reintentar").
 * @param modifier Modificador del aviso.
 */
@Composable
fun AvisoEsperaApple(
    cargando: Boolean,
    texto: String,
    modifier: Modifier = Modifier
) {
    var visible by remember(cargando) { mutableStateOf(false) }
    LaunchedEffect(cargando) {
        if (!cargando) {
            visible = false
            return@LaunchedEffect
        }
        delay(4_000)
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(120)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = texto,
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}
