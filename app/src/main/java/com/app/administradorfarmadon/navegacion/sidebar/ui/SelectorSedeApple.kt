package com.app.administradorfarmadon.navegacion.sidebar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/**
 * Selector de sede del menú lateral, compacto y monocromático (R31 · R32).
 *
 * La sede activa se muestra como texto limpio, sin punto verde: una sede en
 * funcionamiento no es una señal de "en línea". Las sedes en mantenimiento se
 * muestran con un punto ámbar y la palabra **Mantenimiento**, sin íconos de
 * Android ni bloques de color.
 *
 * El disparador es una fila fina, no una tarjeta grande. Al abrirlo, la lista
 * aparece en una hoja centrada y predecible.
 *
 * @param sedes Todas las sedes, activas y en mantenimiento.
 * @param sedeActualId Id de la sede activa.
 * @param sedeActualNombre Nombre visible de la sede activa.
 * @param puedeCambiar Si la persona puede elegir sede.
 * @param onSeleccionar Aviso con la sede elegida (solo sedes activas).
 * @param modifier Modificador externo opcional.
 */
@Composable
fun SelectorSedeApple(
    sedes: List<Sucursal>,
    sedeActualId: String,
    sedeActualNombre: String,
    puedeCambiar: Boolean = true,
    onSeleccionar: (Sucursal) -> Unit,
    modifier: Modifier = Modifier
) {
    var abierto by remember { mutableStateOf(false) }

    val sedesOrdenadas = remember(sedes) {
        sedes.sortedWith(
            compareByDescending<Sucursal> { it.esPrincipal }
                .thenBy { it.nombre.trim().lowercase() }
        )
    }
    val actual = remember(sedeActualId, sedeActualNombre, sedesOrdenadas) {
        sedesOrdenadas.firstOrNull { it.id == sedeActualId }
            ?: sedesOrdenadas.firstOrNull { it.nombre.equals(sedeActualNombre, ignoreCase = true) }
    }
    val enMantenimiento = actual?.activa == false
    val nombreVisible = actual?.nombre?.takeIf { it.isNotBlank() } ?: sedeActualNombre

    if (sedesOrdenadas.isEmpty() || nombreVisible.isBlank()) return

    FilaSedeDisparador(
        nombre = nombreVisible,
        enMantenimiento = enMantenimiento,
        puedeCambiar = puedeCambiar,
        abierto = abierto,
        onAbrir = { abierto = true },
        modifier = modifier
    )

    if (abierto && puedeCambiar) {
        SelectorSedeHoja(
            sedes = sedesOrdenadas,
            sedeActualId = sedeActualId,
            onCerrar = { abierto = false },
            onSeleccionar = { sede ->
                abierto = false
                onSeleccionar(sede)
            }
        )
    }
}

/**
 * Fila fina que abre el selector. Sin tarjeta grande ni ícono: solo el aviso de
 * mantenimiento cuando aplica, el nombre de la sede y un chevron discreto.
 */
@Composable
private fun FilaSedeDisparador(
    nombre: String,
    enMantenimiento: Boolean,
    puedeCambiar: Boolean,
    abierto: Boolean,
    onAbrir: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaccion = remember { MutableInteractionSource() }
    val presionada by interaccion.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionada) 0.988f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 600f),
        label = "presionSede"
    )
    val rotacionChevron by animateFloatAsState(
        targetValue = if (abierto) 180f else 0f,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "chevronSede"
    )
    // Con una sola sede no hay nada que elegir: se muestra el dato limpio,
    // sin caja, sin borde y sin chevron. La caja solo aparece cuando la
    // persona realmente puede cambiar de sede (o cuando hay que avisar
    // que está en mantenimiento).
    val conCaja = puedeCambiar || enMantenimiento

    var filaModifier: Modifier = modifier
        .fillMaxWidth()
        .graphicsLayer {
            scaleX = if (conCaja) escala else 1f
            scaleY = if (conCaja) escala else 1f
        }
    if (conCaja) {
        filaModifier = filaModifier
            .clip(RoundedCornerShape(10.dp))
            .border(
                width = 0.5.dp,
                color = SidebarTheme.Border.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(
                enabled = puedeCambiar,
                interactionSource = interaccion,
                indication = null,
                onClick = onAbrir
            )
    }
    filaModifier = filaModifier.padding(
        horizontal = if (conCaja) 10.dp else 2.dp,
        vertical = if (conCaja) 7.dp else 2.dp
    )

    Row(
        modifier = filaModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PuntoEstadoSede(enMantenimiento = enMantenimiento)
        Spacer(Modifier.width(8.dp))
        Text(
            text = nombre,
            color = if (enMantenimiento) SidebarTheme.TextSecondary else SidebarTheme.TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (enMantenimiento) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Mantenimiento",
                color = Color(0xFFF59E0B).copy(alpha = 0.9f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        } else if (puedeCambiar) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Cambiar de sede",
                tint = SidebarTheme.TextSecondary.copy(alpha = 0.8f),
                modifier = Modifier
                    .size(15.dp)
                    .rotate(rotacionChevron)
            )
        }
    }
}

/**
 * Hoja centrada con las sedes. Entra con desvanecido y escala; cada fila
 * anima su borde y su fondo sin llenar la pantalla de color.
 */
@Composable
private fun SelectorSedeHoja(
    sedes: List<Sucursal>,
    sedeActualId: String,
    onCerrar: () -> Unit,
    onSeleccionar: (Sucursal) -> Unit
) {
    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = true
        )
    ) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.46f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCerrar
                )
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                    scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.965f),
                exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.985f)
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 430.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    TokensFarmadon.colores.cardElevada,
                                    TokensFarmadon.colores.cardBase
                                )
                            )
                        )
                        .border(
                            width = 0.7.dp,
                            color = TokensFarmadon.colores.cardBorde,
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cambiar de sede",
                                    color = TokensFarmadon.colores.textoPrincipal,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "Elige dónde vas a operar.",
                                    color = TokensFarmadon.colores.textoSecundario,
                                    fontSize = 12.5.sp
                                )
                            }
                            CerrarSedeBoton(onClick = onCerrar)
                        }

                        Spacer(Modifier.height(16.dp))

                        sedes.forEachIndexed { indice, sede ->
                            if (indice > 0) Spacer(Modifier.height(8.dp))
                            FilaSedeHoja(
                                sede = sede,
                                seleccionada = sede.id == sedeActualId,
                                onClick = { onSeleccionar(sede) }
                            )
                        }

                        if (sedes.any { !it.activa }) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "Las sedes en mantenimiento no se pueden usar.",
                                color = TokensFarmadon.colores.textoTerciario,
                                fontSize = 10.5.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila de sede: nombre, estado y una marca mínima. La activa se tiñe apenas;
 * la de mantenimiento se apaga y muestra su punto ámbar.
 */
@Composable
private fun FilaSedeHoja(
    sede: Sucursal,
    seleccionada: Boolean,
    onClick: () -> Unit
) {
    val activa = sede.activa
    val marca = TokensFarmadon.colores.textoPrincipal
    val ambar = Color(0xFFF59E0B)

    val fondo by animateColorAsState(
        targetValue = if (seleccionada) marca.copy(alpha = 0.06f) else Color.Transparent,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "fondoFilaSede"
    )
    val borde by animateColorAsState(
        targetValue = when {
            seleccionada -> marca.copy(alpha = 0.24f)
            !activa -> TokensFarmadon.colores.cardBorde.copy(alpha = 0.45f)
            else -> TokensFarmadon.colores.cardBorde.copy(alpha = 0.8f)
        },
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "bordeFilaSede"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(fondo)
            .border(0.7.dp, borde, RoundedCornerShape(14.dp))
            .clickable(
                enabled = activa,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PuntoEstadoSede(enMantenimiento = !activa)

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sede.nombre.ifBlank { "Sede sin nombre" },
                color = if (!activa) TokensFarmadon.colores.textoSecundario else TokensFarmadon.colores.textoPrincipal,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when {
                    !activa -> "En mantenimiento"
                    sede.esPrincipal && sede.direccion.isNotBlank() ->
                        "Principal · ${sede.direccion}"
                    sede.esPrincipal -> "Sede principal"
                    sede.direccion.isNotBlank() -> sede.direccion
                    else -> "Sede operativa"
                },
                color = if (!activa) ambar.copy(alpha = 0.75f) else TokensFarmadon.colores.textoSecundario,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.width(8.dp))

        when {
            seleccionada -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = marca,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Activa",
                    color = marca,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            !activa -> Text(
                text = "Mantenimiento",
                color = ambar.copy(alpha = 0.9f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/**
 * Aviso de mantenimiento de la sede.
 *
 * Una sede operativa no lleva punto verde: ese color se lee como "en línea" y
 * confunde. La sede en funcionamiento se muestra como texto limpio.
 */
@Composable
private fun PuntoEstadoSede(enMantenimiento: Boolean) {
    if (!enMantenimiento) return
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(TokensFarmadon.colores.estadoAlerta)
    )
}

/** Cierre circular fino, sin botón Material. */
@Composable
private fun CerrarSedeBoton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(TokensFarmadon.colores.cardBase.copy(alpha = 0.8f))
            .border(0.6.dp, TokensFarmadon.colores.cardBorde, CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = "Cerrar",
            tint = TokensFarmadon.colores.textoSecundario,
            modifier = Modifier.size(13.dp)
        )
    }
}
