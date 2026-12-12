package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.teclado.viora.rememberCampoTextoViora
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.SelectorPresentacionCompacta
import com.app.administradorfarmadon.inventario.compartido.logica.CapturaPresentaciones
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.Minus
import compose.icons.feathericons.Check
import compose.icons.feathericons.Plus

/**
 * Cabecera flotante estilo iPadOS (sin barra sólida ni línea divisoria) para las
 * pantallas de acción sobre un lote (Ajustar conteo, Sacar stock, Retener, Retirar).
 */
@Composable
fun CabeceraAccionLoteApple(
    titulo: String,
    subtitulo: String,
    procesando: Boolean,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    tutorialId: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoAgrupado)
            .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(enabled = !procesando) { onVolver() }
                .bounceClick()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = FeatherIcons.ChevronLeft,
                    contentDescription = "Volver",
                    tint = if (procesando) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = titulo,
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitulo.isNotBlank()) {
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Escenario doble panel 64% / 36% para tablet horizontal; en pantallas angostas
 * apila ambos paneles verticalmente con scroll fluido.
 */
@Composable
fun EscenarioAccionLote6436(
    modifier: Modifier = Modifier,
    panelIzquierdo: @Composable (Modifier) -> Unit,
    panelDerecho: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        val esTabletAncho = maxWidth >= 820.dp
        if (esTabletAncho) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top
            ) {
                panelIzquierdo(
                    Modifier
                        .weight(0.64f)
                        .fillMaxHeight()
                )
                panelDerecho(
                    Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                panelIzquierdo(Modifier.fillMaxWidth())
                panelDerecho(Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Tarjeta base Apple Expressive (radio 24dp, borde pelo fino) para los paneles
 * de acción de lote.
 */
@Composable
fun TarjetaAccionLoteApple(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content
        )
    }
}

/**
 * Insignia en cápsula para estados y presentaciones dentro de las acciones de lote.
 */
@Composable
fun BadgePillAccionLote(
    texto: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = CircleShape,
        modifier = modifier
    ) {
        Text(
            text = texto,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

/**
 * Escenario central de captura numérica con botones circulares de 58dp, cifra
 * tabular grande editable en el sitio y píldoras rápidas.
 */
@Composable
fun StepperCantidadLoteApple(
    titulo: String,
    subtitulo: String,
    etiquetaBadge: String,
    captura: CapturaPresentaciones,
    indiceSeleccionado: Int,
    onSeleccionarPresentacion: (Int) -> Unit,
    habilitado: Boolean,
    puedeRestar: Boolean,
    puedeSumar: Boolean,
    onMenos: () -> Unit,
    onMas: () -> Unit,
    onValorTexto: (String) -> Unit,
    etiquetaUnidad: String,
    colorAcento: Color = EstiloApple.acento,
    botonesRapidos: @Composable RowScope.() -> Unit = {},
    modifier: Modifier = Modifier
) {
    val indice = indiceSeleccionado.coerceIn(0, (captura.filas.size - 1).coerceAtLeast(0))
    val valorTexto = captura.textoValor(indice)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoSecundario
                )
            }
            BadgePillAccionLote(texto = etiquetaBadge, color = EstiloApple.acento)
        }

        if (captura.filas.size > 1) {
            SelectorPresentacionCompacta(
                captura = captura,
                indiceSeleccionado = indice,
                habilitado = habilitado,
                onSeleccionar = onSeleccionarPresentacion
            )
        }

        Surface(
            color = EstiloApple.fondoPista.copy(alpha = 0.55f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Botón restar circular
                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        shadowElevation = if (puedeRestar && habilitado) 1.dp else 0.dp,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .clickable(enabled = puedeRestar && habilitado) { onMenos() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.Minus,
                                contentDescription = "Restar",
                                tint = if (puedeRestar && habilitado) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .widthIn(min = 120.dp, max = 180.dp)
                            .visibleSobreTeclado(72.dp)
                    ) {
                        val campoCantidadLote = rememberCampoTextoViora(
                            idCampo = "accion_lote_cantidad",
                            valorActual = valorTexto
                        )
                        BasicTextFieldAutoAjustable(
                            value = campoCantidadLote.value,
                            onValueChange = { nuevo ->
                                val filtrado = nuevo.text.filter { it.isDigit() || it == '.' || it == ',' }
                                    .replace(',', '.')
                                campoCantidadLote.onValueChange(nuevo.copy(text = filtrado))
                                onValorTexto(filtrado)
                            },
                            enabled = habilitado,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = EstiloApple.cifra.copy(
                                fontSize = 44.sp,
                                fontWeight = FontWeight.Bold,
                                color = EstiloApple.textoTitulo,
                                textAlign = TextAlign.Center,
                                fontFeatureSettings = "tnum"
                            ),
                            cursorBrush = SolidColor(colorAcento),
                            modifier = Modifier
                                .fillMaxWidth()
                                .vioraKeyboard(
                                    idCampo = "accion_lote_cantidad",
                                    etiqueta = etiquetaUnidad,
                                    valorActual = valorTexto,
                                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                    habilitado = habilitado,
                                    alCambiarValor = { txt ->
                                        val filtrado = txt.filter { it.isDigit() || it == '.' || it == ',' }
                                            .replace(',', '.')
                                        onValorTexto(filtrado)
                                    }
                                )
                        )
                        Text(
                            text = etiquetaUnidad,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoSecundario,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    // Botón sumar circular expresivo
                    val fondoMas = if (puedeSumar && habilitado) colorAcento else EstiloApple.fondoPista
                    val tintMas = if (puedeSumar && habilitado) Color.White else EstiloApple.textoMuted
                    Surface(
                        shape = CircleShape,
                        color = fondoMas,
                        shadowElevation = if (puedeSumar && habilitado) 2.dp else 0.dp,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .clickable(enabled = puedeSumar && habilitado) { onMas() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = FeatherIcons.Plus,
                                contentDescription = "Sumar",
                                tint = tintMas,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    content = botonesRapidos
                )
            }
        }
    }
}

/**
 * Píldora rápida reutilizable dentro del stepper (+1, +5, Igualar al sistema, etc.).
 */
@Composable
fun PillRapidaAccionLote(
    texto: String,
    icono: ImageVector? = null,
    habilitado: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(enabled = habilitado) { onClick() }
            .bounceClick()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icono != null) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (habilitado) EstiloApple.acento else EstiloApple.textoMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = texto,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (habilitado) EstiloApple.textoTitulo else EstiloApple.textoMuted
            )
        }
    }
}

/**
 * Caja comparativa lado a lado (Antes -> Después) para el panel derecho.
 */
@Composable
fun CajaComparacionLoteApple(
    izqEtiqueta: String,
    izqValor: String,
    izqUnidad: String,
    derEtiqueta: String,
    derValor: String,
    derUnidad: String,
    colorDerecho: Color = EstiloApple.textoTitulo,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoPista.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = izqEtiqueta,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoSecundario
                )
                Text(
                    text = izqValor,
                    style = EstiloApple.cifra.copy(
                        fontSize = if (izqValor.length > 6) 19.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = izqUnidad,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = FeatherIcons.ArrowRight,
                        contentDescription = null,
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = derEtiqueta,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoSecundario
                )
                Text(
                    text = derValor,
                    style = EstiloApple.cifra.copy(
                        fontSize = if (derValor.length > 6) 19.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colorDerecho,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = derUnidad,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Fila clave-valor limpia dentro de las tarjetas resumen del panel derecho.
 */
@Composable
fun FilaResumenAccionLote(
    etiqueta: String,
    valor: String,
    colorValor: Color = EstiloApple.textoTitulo
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = EstiloApple.textoSecundario
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

data class MotivoAccionCardItem(
    val id: String,
    val titulo: String,
    val icono: ImageVector,
    val subtitulo: String? = null
)

/**
 * Lista agrupada estilo iOS para elegir motivo de salida, retención o retiro
 * en un solo toque: insignia Feather discreta, título + subtítulo breve y
 * check limpio a la derecha cuando está elegido.
 */
@Composable
fun GridMotivosAccionLote(
    motivos: List<MotivoAccionCardItem>,
    seleccionadoId: String,
    colorAcento: Color,
    habilitado: Boolean,
    onSeleccionar: (MotivoAccionCardItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            motivos.forEachIndexed { indice, item ->
                if (indice > 0) {
                    HorizontalDivider(
                        color = EstiloApple.bordeSubbloque,
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(start = 64.dp)
                    )
                }
                FilaMotivoAccionLote(
                    item = item,
                    seleccionado = item.id == seleccionadoId,
                    colorAcento = colorAcento,
                    habilitado = habilitado,
                    onClick = { onSeleccionar(item) }
                )
            }
        }
    }
}

@Composable
private fun FilaMotivoAccionLote(
    item: MotivoAccionCardItem,
    seleccionado: Boolean,
    colorAcento: Color,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (seleccionado) colorAcento.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(160),
        label = "fondoMotivo"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondo)
            .clickable(enabled = habilitado) { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (seleccionado) colorAcento.copy(alpha = 0.16f) else EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icono,
                contentDescription = null,
                tint = if (seleccionado) colorAcento else EstiloApple.textoSecundario,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.titulo,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 15.sp,
                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (seleccionado) colorAcento else EstiloApple.textoTitulo,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            item.subtitulo?.takeIf { it.isNotBlank() }?.let { subtitulo ->
                Text(
                    text = subtitulo,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoSecundario,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (seleccionado) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colorAcento),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.Check,
                    contentDescription = "Seleccionado",
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

/**
 * Formatea una cantidad numérica sin decimales innecesarios para las cajas
 * comparativas de acciones sobre lotes.
 */
fun formatearCantidadCompactaLote(valor: Double): String {
    val redondeado = kotlin.math.round(valor)
    return if (kotlin.math.abs(valor - redondeado) < 0.001) {
        redondeado.toInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
    }
}

/**
 * Caja de aviso contextual en el panel derecho (ej. bloqueo en farmacia o lote en 0).
 */
@Composable
fun BannerAlertaAccionLote(
    icono: ImageVector,
    texto: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.10f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.28f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = texto,
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = EstiloApple.textoTitulo,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

