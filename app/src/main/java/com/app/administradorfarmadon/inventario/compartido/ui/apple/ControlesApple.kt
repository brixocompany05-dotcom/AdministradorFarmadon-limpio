package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalTextInputService
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Toque de iOS: el control se hunde un poquito al presionarlo y vuelve con
 * suavidad.
 *
 * Es la diferencia entre "un botÃ³n" y "un botÃ³n que responde": no hay ondas
 * ni rebotes, solo una respuesta fÃ­sica discreta y rÃ¡pida (110 ms). Sirve para
 * las acciones propias del mÃ³dulo (enviar, menÃº, volver) donde el control se
 * dibuja a mano.
 *
 * @receiver Modificador al que se le aÃ±ade el comportamiento.
 * @param enabled false si la acciÃ³n estÃ¡ apagada (no hunde y no suena).
 * @param escalaMinima CuÃ¡nto se hunde el control (0.96 = casi imperceptible).
 * @param onClick Aviso al tocar.
 */
@Composable
fun Modifier.toqueApple(
    enabled: Boolean = true,
    escalaMinima: Float = 0.96f,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val presionado by interaction.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionado && enabled) escalaMinima else 1f,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "toqueApple"
    )
    return this
        .graphicsLayer {
            scaleX = escala
            scaleY = escala
        }
        .clickable(
            enabled = enabled,
            interactionSource = interaction,
            indication = null
        ) { onClick() }
}

/**
 * TÃ­tulo de grupo (Ajustes de iOS: MAYÃšSCULAS grises).
 *
 * @param titulo Nombre del grupo.
 * @param modifier Modificador del texto (permite alinearlo en una fila).
 */
@Composable
fun TituloGrupo(titulo: String, modifier: Modifier = Modifier) {
    Text(
        text = titulo.uppercase(),
        style = EstiloApple.tituloGrupo,
        modifier = modifier.padding(start = 4.dp, bottom = 6.dp)
    )
}

/**
 * TÃ­tulo de grupo dentro de una tarjeta: mismas mayÃºsculas grises de iOS pero
 * sin el margen exterior que se usa en los paneles sueltos.
 *
 * @param titulo Nombre del grupo.
 */
@Composable
fun TituloGrupoTarjeta(titulo: String) {
    Text(
        text = titulo.uppercase(),
        style = EstiloApple.tituloGrupo,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

/**
 * Tarjeta agrupada de iOS: tarjeta blanca con borde de pelo donde viven las
 * filas del grupo.
 *
 * @param contenido Filas del grupo.
 */
@Composable
fun TarjetaGrupo(contenido: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                ambientColor = EstiloApple.sombraSuave,
                spotColor = EstiloApple.sombraSuave
            )
    ) {
        Column(content = contenido)
    }
}

/**
 * Nota al pie de un grupo (texto gris de iOS): explica la regla sin gritar.
 *
 * @param texto ExplicaciÃ³n corta en lenguaje de persona.
 */
@Composable
fun NotaGrupo(texto: String) {
    Text(
        text = texto,
        style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, end = 4.dp)
    )
}

/**
 * Separador de pelo entre filas de una misma tarjeta (iOS).
 */
@Composable
fun SeparadorFino() {
    LineaFina(modifier = Modifier.padding(start = 14.dp))
}

/**
 * LÃ­nea de pelo de iOS: separador horizontal de medio pÃ­xel, sin inset.
 *
 * @param modifier Modificador de la lÃ­nea.
 */
@Composable
fun LineaFina(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(EstiloApple.separador)
    )
}

/**
 * Estado vacÃ­o de iOS: icono dentro de un cÃ­rculo suave, tÃ­tulo y explicaciÃ³n.
 *
 * Sirve para decir con honestidad que no hay datos (o que no aplica) sin
 * inventar ceros ni dejar la pantalla en blanco.
 *
 * @param icono Icono que resume lo que falta.
 * @param titulo QuÃ© falta, en una frase corta.
 * @param detalle ExplicaciÃ³n honesta del motivo.
 * @param modifier Modificador del bloque.
 */
@Composable
fun EstadoVacioApple(
    icono: ImageVector? = null,
    titulo: String,
    detalle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icono != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(EstiloApple.fondoPista, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
            textAlign = TextAlign.Center
        )
    }
}

/**
 * PÃ­ldora de filtro con aspecto iOS: totalmente redondeada, azul cuando estÃ¡
 * elegida y blanca con borde de pelo cuando no.
 *
 * @param etiqueta Nombre del filtro.
 * @param conteo CuÃ¡ntos productos cumplen; null si no se muestra.
 * @param seleccionado true si el filtro estÃ¡ puesto.
 * @param onClick Aviso al tocarla.
 */
@Composable
fun PillSeleccion(
    etiqueta: String,
    conteo: Int?,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val colorTexto = if (seleccionado) Color.White else FDColors.TextPrimary
    val colorConteo = if (seleccionado) Color.White.copy(alpha = 0.72f) else FDColors.TextTertiary
    Surface(
        onClick = onClick,
        color = if (seleccionado) EstiloApple.acento else EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(50),
        border = if (seleccionado) null else BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.heightIn(min = 32.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = etiqueta,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    color = colorTexto,
                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (conteo != null) {
                Text(
                    text = conteo.toString(),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        color = colorConteo,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}

/**
 * Fila de valor de iOS: la etiqueta a la izquierda, el valor escogido a la
 * derecha y el chevron que dice "esto se abre".
 *
 * Si la etiqueta viene vacÃ­a, la fila muestra solo el valor (a la izquierda),
 * como las celdas de Ajustes que eligen un valor.
 *
 * @param titulo Nombre del filtro; vacÃ­o si la fila solo muestra el valor.
 * @param valor Valor vigente (o texto de ayuda si no hay nada elegido).
 * @param valorResaltado true si hay un valor elegido (se pinta de azul).
 * @param onClick Aviso al tocarla.
 */
@Composable
fun FilaValor(
    titulo: String,
    valor: String,
    valorResaltado: Boolean,
    onClick: () -> Unit
) {
    val estiloValor = EstiloApple.cuerpo.copy(
        color = if (valorResaltado) EstiloApple.acento else FDColors.TextSecondary
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (titulo.isBlank()) {
            Text(
                text = valor,
                style = estiloValor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            Text(
                text = valor,
                style = estiloValor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = EstiloApple.grisGrupo,
            modifier = Modifier.padding(start = 6.dp).size(16.dp)
        )
    }
}

/**
 * MenÃº de iOS: tarjeta flotante con el visto bueno a la derecha (no a la
 * izquierda como en Material).
 *
 * @param expanded true si el menÃº estÃ¡ abierto.
 * @param onDismissRequest Aviso al cerrarlo sin elegir nada.
 * @param opciones Opciones del menÃº, en el orden en que se muestran.
 * @param opcionVacia OpciÃ³n que limpia el filtro (se muestra la primera); null si el filtro no se puede dejar sin elegir.
 * @param seleccionado OpciÃ³n vigente; vacÃ­o si no hay ninguna.
 * @param onSeleccion Aviso con la opciÃ³n elegida (vacÃ­o para limpiar).
 */
@Composable
fun MenuOpciones(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    opciones: List<String>,
    opcionVacia: String?,
    seleccionado: String,
    onSeleccion: (String) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(14.dp),
        containerColor = EstiloApple.fondoTarjeta,
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .width(260.dp)
            .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
    ) {
        if (opcionVacia != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = opcionVacia,
                        style = EstiloApple.cuerpo.copy(
                            color = if (seleccionado.isBlank()) EstiloApple.acento else FDColors.TextPrimary
                        )
                    )
                },
                onClick = { onSeleccion("") },
                trailingIcon = {
                    if (seleccionado.isBlank()) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
        }
        opciones.forEach { opcion ->
            val esLaActual = seleccionado == opcion
            DropdownMenuItem(
                text = {
                    Text(
                        text = opcion,
                        style = EstiloApple.cuerpo.copy(
                            color = if (esLaActual) EstiloApple.acento else FDColors.TextPrimary
                        )
                    )
                },
                onClick = { onSeleccion(opcion) },
                trailingIcon = {
                    if (esLaActual) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
        }
    }
}

/**
 * MenÃº de iOS con clave propia: cada opciÃ³n lleva su identificador real, asÃ­
 * el mÃ³dulo elige por id y no por el texto mostrado (nada de bÃºsquedas por
 * nombre que se rompen con nombres repetidos).
 *
 * @param expanded true si el menÃº estÃ¡ abierto.
 * @param onDismissRequest Aviso al cerrarlo sin elegir nada.
 * @param opciones Opciones del menÃº (clave, texto visible).
 * @param seleccionado Clave de la opciÃ³n vigente; vacÃ­o si no hay ninguna.
 * @param onSeleccion Aviso con la clave elegida.
 */
@Composable
fun MenuOpcionesConClave(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    opciones: List<Pair<String, String>>,
    seleccionado: String,
    onSeleccion: (String) -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(14.dp),
        containerColor = EstiloApple.fondoTarjeta,
        tonalElevation = 0.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .width(260.dp)
            .border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
    ) {
        opciones.forEach { (clave, etiqueta) ->
            val esLaActual = seleccionado == clave
            DropdownMenuItem(
                text = {
                    Text(
                        text = etiqueta,
                        style = EstiloApple.cuerpo.copy(
                            color = if (esLaActual) EstiloApple.acento else FDColors.TextPrimary
                        )
                    )
                },
                onClick = { onSeleccion(clave) },
                trailingIcon = {
                    if (esLaActual) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
        }
    }
}

/**
 * Interruptor con el aspecto de iOS: pastilla verde, perilla blanca redonda.
 *
 * @param activo true si la opciÃ³n estÃ¡ puesta.
 * @param onToggle Aviso al activarla o desactivarla.
 * @param enabled false si la opciÃ³n estÃ¡ bloqueada: se ve apagado y no
 * responde (la regla que la bloquea se explica al lado).
 */
/**
 * Interruptor con el aspecto nativo y exacto de iOS (SF Design System).
 *
 * Pista inactiva gris plata (#E9E9EB) con borde sutil (#D1D1D6), pista activa verde
 * vibrante (#34C759) y perilla redonda blanca con sombra de elevaciÃ³n real.
 *
 * @param activo true si la opciÃ³n estÃ¡ puesta.
 * @param onToggle Aviso al activarla o desactivarla.
 * @param enabled false si la opciÃ³n estÃ¡ bloqueada: se ve atenuada y no responde.
 */
@Composable
fun InterruptorApple(activo: Boolean, enabled: Boolean = true, onToggle: () -> Unit) {
    val ancho = 51.dp
    val alto = 31.dp
    val radio = alto / 2
    val desplazamiento by animateDpAsState(
        targetValue = if (activo) ancho - alto else 0.dp,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
    )
    Box(
        modifier = Modifier
            .size(ancho, alto)
            .clip(RoundedCornerShape(radio))
            .background(
                when {
                    !enabled -> Color(0xFFE9E9EB).copy(alpha = 0.5f)
                    activo -> EstiloApple.verdeInterruptor
                    else -> Color(0xFFE9E9EB)
                }
            )
            .border(
                width = 0.5.dp,
                color = if (activo) EstiloApple.verdeInterruptor else Color(0xFFD1D1D6),
                shape = RoundedCornerShape(radio)
            )
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onToggle() },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = desplazamiento + 2.dp)
                .size(alto - 4.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * ðŸ§© SELECTOR SEGMENTADO APPLE (UISegmentedControl)
 *
 * Control deslizante moderno de iOS con fondo gris claro (#E5E5EA) y pastilla activa
 * blanca con sombra flotante. Ofrece mÃ¡xima ergonomÃ­a tÃ¡ctil y elimina la ambigÃ¼edad
 * de los interruptores apagados (R18/R22).
 */
@Composable
fun <T> SelectorSegmentadoApple(
    opciones: List<Pair<T, String>>,
    seleccionado: T,
    onSeleccionar: (T) -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = EstiloApple.fondoPista,
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier.padding(2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            opciones.forEach { (clave, etiqueta) ->
                val esActivo = clave == seleccionado
                Surface(
                    onClick = { if (habilitado) onSeleccionar(clave) },
                    shape = RoundedCornerShape(7.dp),
                    color = if (esActivo) EstiloApple.segmentoActivo else Color.Transparent,
                    shadowElevation = if (esActivo) 2.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Text(
                            text = etiqueta,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (esActivo) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (esActivo) EstiloApple.textoTitulo else EstiloApple.textoSecundario
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Selector booleano de dos posiciones estilo Apple Segmented Control.
 */
@Composable
fun SelectorBooleanoSegmentadoApple(
    activo: Boolean,
    onToggle: (Boolean) -> Unit,
    etiquetaFalso: String,
    etiquetaVerdadero: String,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true
) {
    SelectorSegmentadoApple(
        opciones = listOf(false to etiquetaFalso, true to etiquetaVerdadero),
        seleccionado = activo,
        onSeleccionar = onToggle,
        modifier = modifier,
        habilitado = habilitado
    )
}

/**
 * Fila de opciÃ³n con interruptor de iOS y el conteo real debajo.
 *
 * @param etiqueta Nombre de la opciÃ³n.
 * @param detalle Texto bajo la etiqueta (cuÃ¡ntos productos cumplen).
 * @param activo true si la opciÃ³n estÃ¡ puesta.
 * @param onToggle Aviso al activarla o desactivarla.
 */
@Composable
fun FilaInterruptor(
    etiqueta: String,
    detalle: String,
    activo: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = etiqueta,
                style = EstiloApple.cuerpo.copy(
                    color = EstiloApple.textoTitulo,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 2
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                maxLines = 2
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        InterruptorApple(activo = activo, onToggle = onToggle)
    }
}

/**
 * Campo de texto con el aspecto "inset" de iOS: fondo gris, sin contorno y
 * con el sÃ­mbolo de la moneda del negocio adelante.
 *
 * @param texto Lo que la persona ha escrito (nunca se inventa un nÃºmero).
 * @param onTextoCambiado Aviso con el texto nuevo.
 * @param moneda SÃ­mbolo de la moneda del negocio; vacÃ­o si no aplica.
 * @param marcador Texto de ayuda cuando el campo estÃ¡ vacÃ­o.
 * @param onEnviar Aviso al terminar de escribir (teclado "buscar").
 */
@Composable
fun CampoTextoApple(
    texto: String,
    onTextoCambiado: (String) -> Unit,
    marcador: String,
    moneda: String = "",
    onEnviar: (() -> Unit)? = null
) {
    val estadoTexto = com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado(
        textoExterno = texto,
        onTextoCambiado = onTextoCambiado
    )
    val textoVisible = estadoTexto.value.text

    BasicTextFieldAutoAjustable(
        value = estadoTexto.value,
        onValueChange = { estadoTexto.onValueChange(it) },
        singleLine = true,
        textStyle = EstiloApple.cuerpo.copy(color = FDColors.TextPrimary),
        cursorBrush = SolidColor(EstiloApple.acento),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (moneda.isBlank()) KeyboardType.Text else KeyboardType.Decimal,
            imeAction = if (onEnviar != null) ImeAction.Search else ImeAction.Done
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .visibleSobreTeclado(44.dp)
            .vioraKeyboard(
                idCampo = "campo_texto_${marcador.hashCode()}",
                etiqueta = marcador.ifBlank { "Valor" },
                valorActual = textoVisible,
                modo = if (moneda.isBlank()) ModoTecladoViora.ALFANUMERICO else ModoTecladoViora.NUMERICO_DECIMAL,
                placeholder = marcador,
                alCambiarValor = { estadoTexto.onTextoDirecto(it) },
                alListo = onEnviar
            )
            .clip(RoundedCornerShape(EstiloApple.radioCampo))
            .background(EstiloApple.fondoCampo)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        decorationBox = { campo ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (moneda.isNotBlank()) {
                    Text(
                        text = moneda,
                        style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (texto.isEmpty()) {
                        Text(
                            text = marcador,
                            style = EstiloApple.cuerpo.copy(color = FDColors.TextTertiary)
                        )
                    }
                    campo()
                }
            }
        }
    )
}

/**
 * BotÃ³n de texto de iOS (sin recuadro): se usa para "Listo" y "Limpiar".
 *
 * @param texto Lo que dice el botÃ³n.
 * @param onClick Aviso al tocarlo.
 * @param color Color del texto (azul de iOS por defecto; rojo para acciones
 * destructivas).
 */
@Composable
fun BotonTexto(texto: String, onClick: () -> Unit, color: Color = EstiloApple.acento) {
    Text(
        text = texto,
        style = EstiloApple.cuerpo.copy(
            color = color,
            fontWeight = FontWeight.SemiBold
        ),
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

/**
 * BotÃ³n de pastilla de iOS: totalmente redondeado, con relleno de acento
 * (principal), tinte de acento (destacado) o gris de pista (secundario).
 *
 * El icono y el texto se centran horizontalmente cuando el botÃ³n ocupa todo
 * el ancho, para que la acciÃ³n principal no quede pegada a la izquierda.
 *
 * @param texto Lo que dice el botÃ³n.
 * @param onClick Aviso al tocarlo.
 * @param icono Icono opcional a la izquierda.
 * @param principal true si es la acciÃ³n principal (relleno de acento).
 * @param destacado true si estÃ¡ activo (tinte de acento).
 * @param habilitado false si la acciÃ³n todavÃ­a no se puede hacer.
 * @param colorTexto Color propio del texto (para acciones con color de negocio).
 * @param colorFondo Color propio del relleno (para acciones destructivas).
 * @param cargando true si la acciÃ³n estÃ¡ en curso (muestra el giro y bloquea).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BotonPastilla(
    texto: String,
    onClick: () -> Unit,
    icono: ImageVector? = null,
    principal: Boolean = false,
    destacado: Boolean = false,
    habilitado: Boolean = true,
    colorTexto: Color? = null,
    colorFondo: Color? = null,
    cargando: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fondo = when {
        cargando -> if (principal || colorFondo != null) (colorFondo ?: EstiloApple.acento).copy(alpha = 0.72f) else EstiloApple.fondoPista
        !habilitado -> EstiloApple.fondoPista
        colorFondo != null -> colorFondo
        principal -> EstiloApple.acento
        destacado -> EstiloApple.acento.copy(alpha = 0.12f)
        else -> EstiloApple.fondoPista
    }
    val color = when {
        !habilitado && !cargando -> FDColors.TextTertiary
        colorFondo != null && colorTexto == null -> Color.White
        colorTexto != null -> colorTexto
        principal -> Color.White
        destacado -> EstiloApple.acento
        else -> FDColors.TextPrimary
    }
    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(50))
            .background(fondo)
            .focusProperties { canFocus = false }
            .clickable(enabled = habilitado && !cargando) { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        // Centrado real del grupo icono + texto cuando el botÃ³n ocupa todo el ancho (R18).
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        if (cargando) {
            CargaApple(
                size = 15.dp,
                strokeWidth = 2.dp,
                color = color
            )
        } else if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                color = color,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tarjeta compacta de resumen tipo widget: etiqueta en mayúsculas, cifra
 * tabular y, si aplica, un detalle corto. La destacada usa el acento del tema
 * y un borde suave; las demás viven sobre el subbloque neutro.
 *
 * Es la misma pieza visual en Nota de Crédito, Anulación y Registro de Pago
 * para que las tres hablen el mismo idioma (R31).
 *
 * @param etiqueta Nombre corto de la cifra (Factura, Pagado, Saldo…).
 * @param valor Cifra ya formateada con su símbolo monetario.
 * @param modifier Modificador del contenedor (normalmente weight).
 * @param detalle Línea corta opcional bajo la cifra.
 * @param destacada true si es la cifra que gobierna la operación.
 * @param colorAcento Color de la tarjeta destacada (acento o ámbar).
 */
@Composable
fun TarjetaResumenApple(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    detalle: String? = null,
    destacada: Boolean = false,
    colorAcento: Color = EstiloApple.acento,
    badge: String? = null
) {
    Surface(
        color = if (destacada) {
            colorAcento.copy(alpha = 0.08f)
        } else {
            EstiloApple.fondoSubbloque
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (destacada) {
                colorAcento.copy(alpha = 0.20f)
            } else {
                EstiloApple.bordeSubbloque
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = etiqueta.uppercase(),
                    style = TextStyle(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = if (destacada) colorAcento else EstiloApple.textoMuted
                    )
                )
                if (badge != null) {
                    Text(
                        text = badge,
                        style = TextStyle(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorAcento
                        )
                    )
                }
            }
            Text(
                text = valor,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (destacada) colorAcento else EstiloApple.textoTitulo,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detalle != null) {
                Text(
                    text = detalle,
                    style = TextStyle(fontSize = 9.sp, color = EstiloApple.textoMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Barra de bÃºsqueda de iOS: pista gris totalmente redondeada, lupa gris y
 * aspa para limpiar cuando hay texto.
 *
 * @param texto Lo que la persona escribiÃ³.
 * @param onTextoCambiado Aviso con el texto nuevo.
 * @param marcador Texto de ayuda cuando estÃ¡ vacÃ­o.
 * @param modifier Modificador del contenedor.
 * @param onEnviar Aviso al terminar de escribir.
 * @param focusRequester Pide el foco al campo cuando hace falta.
 * @param altoMin Altura mÃ­nima de la pista. Por defecto 36.dp (Ajustes de iOS);
 *                los paneles anchos la suben para que la bÃºsqueda no se vea
 *                apretada contra el resto de la columna.
 * @param colorPista Relleno de la pista. Por defecto el gris de iOS; cuando el
 *                   buscador vive dentro de una superficie blanca o carbÃ³n se
 *                   cambia al gris de campo, porque con el gris de pista el
 *                   campo se volvÃ­a invisible.
 * @param campoModifier Modificador aplicado directamente al `BasicTextField` interno.
 */
@Composable
fun BuscadorApple(
    texto: String,
    onTextoCambiado: (String) -> Unit,
    marcador: String,
    modifier: Modifier = Modifier,
    onEnviar: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    altoMin: Dp = 36.dp,
    colorPista: Color = EstiloApple.fondoPista,
    campoModifier: Modifier = Modifier,
    suppressSystemIme: Boolean = false,
    onEnfocarConTecladoDigital: (() -> Unit)? = null,
    forma: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp)
) {
    // Sincronización SSOT con TextFieldValue y cola de envíos pendientes para que
    // emisiones atrasadas del StateFlow nunca pisen letras recién tecleadas ni
    // devuelvan el cursor al final.
    var textFieldValueState by remember {
        mutableStateOf(
            TextFieldValue(
                text = texto,
                selection = TextRange(texto.length)
            )
        )
    }
    var ultimoTextoEnviado by remember { mutableStateOf(texto) }
    val enviosPendientes = remember { ArrayDeque<String>() }

    fun emitirCambioTexto(nuevoValor: TextFieldValue) {
        textFieldValueState = nuevoValor
        if (nuevoValor.text != ultimoTextoEnviado) {
            ultimoTextoEnviado = nuevoValor.text
            enviosPendientes.addLast(nuevoValor.text)
            onTextoCambiado(nuevoValor.text)
        }
    }

    LaunchedEffect(texto) {
        val idx = enviosPendientes.indexOf(texto)
        if (idx >= 0) {
            repeat(idx + 1) { enviosPendientes.removeFirst() }
        } else if (texto != textFieldValueState.text) {
            ultimoTextoEnviado = texto
            textFieldValueState = textFieldValueState.copy(
                text = texto,
                selection = TextRange(texto.length)
            )
        }
    }

    val internalFocusRequester = remember { FocusRequester() }
    val effectiveFocusRequester = focusRequester ?: internalFocusRequester
    var menuContextualAbierto by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    // Colores de selecciÃ³n oficiales Apple (azul translÃºcido) para resaltar
    // visiblemente cuando el usuario selecciona texto con el mouse o atajos (R18, R22).
    val appleTextSelectionColors = remember {
        TextSelectionColors(
            handleColor = EstiloApple.acento,
            backgroundColor = EstiloApple.acento.copy(alpha = 0.35f)
        )
    }

    CompositionLocalProvider(LocalTextSelectionColors provides appleTextSelectionColors) {
        Surface(
            shape = forma,
            color = if (FDColors.isDark) Color(0xFF2C2C2E) else colorPista,
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0x33FFFFFF) else EstiloApple.bordeTarjeta),
            shadowElevation = 0.dp,
            modifier = modifier
                .heightIn(min = altoMin)
                .pointerInput(texto, textFieldValueState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val esClickDerecho = event.type == PointerEventType.Press && event.buttons.isSecondaryPressed
                            if (esClickDerecho) {
                                event.changes.forEach { it.consume() }
                                effectiveFocusRequester.requestFocus()
                                val clip = clipboardManager.getText()?.text?.trim()
                                val puedePegarAhora = !clip.isNullOrBlank()
                                val puedeCopiarAhora = textFieldValueState.text.isNotBlank()
                                if (puedePegarAhora || puedeCopiarAhora) {
                                    menuContextualAbierto = true
                                }
                            }
                        }
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    effectiveFocusRequester.requestFocus()
                    onEnfocarConTecladoDigital?.invoke()
                }
        ) {
            Box(contentAlignment = Alignment.CenterStart) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = EstiloApple.grisIcono,
                        modifier = Modifier.size(18.dp)
                    )
                    CompositionLocalProvider(
                        LocalTextInputService provides if (suppressSystemIme) null else LocalTextInputService.current
                    ) {
                        BasicTextFieldAutoAjustable(
                            value = textFieldValueState,
                            onValueChange = { nuevoValor ->
                                emitirCambioTexto(nuevoValor)
                            },
                            singleLine = true,
                            textStyle = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextPrimary),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                onSearch = {
                                    onEnviar?.invoke()
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(effectiveFocusRequester)
                                .onFocusChanged { estadoFoco ->
                                    if (estadoFoco.isFocused) {
                                        onEnfocarConTecladoDigital?.invoke()
                                    }
                                }
                                .vioraKeyboard(
                                    idCampo = "buscador_${marcador.hashCode()}",
                                    etiqueta = marcador.removeSuffix("...").removeSuffix("…").ifBlank { "Buscar" },
                                    valorActual = texto,
                                    modo = ModoTecladoViora.ALFANUMERICO,
                                    placeholder = marcador,
                                    alCambiarValor = onTextoCambiado,
                                    alListo = onEnviar
                                )
                                .visibleSobreTeclado(36.dp)
                                .then(campoModifier)
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                                    if (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) {
                                        onEnviar?.invoke()
                                        return@onPreviewKeyEvent true
                                    }
                                    false
                                },
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (textFieldValueState.text.isEmpty()) {
                                        Text(
                                            text = marcador,
                                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextTertiary),
                                            maxLines = 1
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                    if (textFieldValueState.text.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar bÃºsqueda",
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { onTextoCambiado("") }
                        )
                    }
                }

                // MenÃº contextual Apple al hacer clic derecho con el ratÃ³n
                DropdownMenu(
                    expanded = menuContextualAbierto,
                    onDismissRequest = { menuContextualAbierto = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White,
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .widthIn(min = 190.dp)
                        .border(
                            0.5.dp,
                            if (FDColors.isDark) Color(0x35FFFFFF) else Color(0x18000000),
                            RoundedCornerShape(14.dp)
                        )
                ) {
                    val clipText = clipboardManager.getText()?.text?.trim()
                    val puedePegar = !clipText.isNullOrBlank()

                    if (puedePegar && clipText != null) {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "Pegar",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FDColors.TextPrimary
                                        )
                                    )
                                    Text(
                                        text = clipText.take(24) + if (clipText.length > 24) "…" else "",
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 11.sp,
                                            color = EstiloApple.acento
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            leadingIcon = {
                                Text(
                                    text = "📋",
                                    fontSize = 14.sp
                                )
                            },
                            onClick = {
                                menuContextualAbierto = false
                                textFieldValueState = TextFieldValue(
                                    text = clipText,
                                    selection = androidx.compose.ui.text.TextRange(clipText.length)
                                )
                                onTextoCambiado(clipText)
                            }
                        )
                    }

                    if (textFieldValueState.text.isNotBlank()) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Copiar",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FDColors.TextPrimary
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copiar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            onClick = {
                                menuContextualAbierto = false
                                clipboardManager.setText(AnnotatedString(textFieldValueState.text))
                            }
                        )

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Borrar todo",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FDColors.Error
                                    )
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Borrar",
                                    tint = FDColors.Error,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            onClick = {
                                menuContextualAbierto = false
                                textFieldValueState = TextFieldValue("")
                                onTextoCambiado("")
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Segmento del control segmentado de iOS.
 *
 * @param clave Identificador del segmento.
 * @param etiqueta Texto visible.
 * @param conteo NÃºmero opcional que se muestra junto al texto.
 * @param colorAlerta Color de alerta cuando el segmento tiene algo que avisar.
 */
data class SegmentoApple(
    val clave: String,
    val etiqueta: String,
    val conteo: Int? = null,
    val colorAlerta: Color? = null
)


/**
 * Control segmentado de iOS: una pista gris con el segmento elegido en blanco.
 *
 * La apariciÃ³n del blanco es una transiciÃ³n corta (180 ms, sin rebotes) para
 * que el cambio se sienta suave. En modo compacto el control se ajusta a su
 * contenido (como una barra de herramientas de iPadOS); en modo normal reparte
 * todo el ancho disponible.
 *
 * @param segmentos Segmentos del control, en orden.
 * @param seleccionado Clave del segmento activo.
 * @param onSeleccion Aviso con el segmento elegido.
 * @param modifier Modificador del contenedor.
 * @param compacta true si el control debe ajustarse a su contenido.
 * @param colorPista Color de la pista del control. Por defecto el gris de iOS;
 *                  se cambia cuando el control vive sobre un fondo de ese mismo
 *                  gris, para que la pista no se pierda y las dos opciones se
 *                  sigan leyendo como un solo control.
 * @param altoMinSegmento Altura mÃ­nima de cada segmento. Por defecto 30.dp;
 *                        en un riel ancho se sube para que el filtro no se
 *                        lea apretado ni con los dedos juntos.
 */
@Composable
fun SegmentoAppleControl(
    segmentos: List<SegmentoApple>,
    seleccionado: String,
    onSeleccion: (String) -> Unit,
    modifier: Modifier = Modifier,
    compacta: Boolean = false,
    colorPista: Color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE3E3E8),
    altoMinSegmento: Dp = 32.dp
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colorPista,
        modifier = modifier.height(38.dp)
    ) {
        Row(
            modifier = (if (compacta) Modifier else Modifier.fillMaxWidth())
                .height(38.dp)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            segmentos.forEach { segmento ->
                val activo = segmento.clave == seleccionado
                val fondo = if (activo) {
                    if (FDColors.isDark) Color(0xFF636366) else Color.White
                } else Color.Transparent

                Surface(
                    onClick = { onSeleccion(segmento.clave) },
                    shape = RoundedCornerShape(9.dp),
                    color = fondo,
                    border = if (activo && !FDColors.isDark) BorderStroke(0.5.dp, Color(0x15000000)) else null,
                    shadowElevation = if (activo) 1.5.dp else 0.dp,
                    modifier = (if (compacta) Modifier else Modifier.weight(1f))
                        .height(32.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .then(if (compacta) Modifier else Modifier.fillMaxWidth())
                            .height(32.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = segmento.etiqueta,
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 13.sp,
                                color = when {
                                    segmento.colorAlerta != null && activo -> segmento.colorAlerta
                                    activo -> if (FDColors.isDark) Color.White else EstiloApple.textoTitulo
                                    else -> EstiloApple.textoSecundario
                                },
                                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                                letterSpacing = (-0.2).sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (segmento.conteo != null && segmento.conteo > 0) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = when {
                                    segmento.colorAlerta != null -> segmento.colorAlerta.copy(alpha = 0.15f)
                                    activo -> EstiloApple.acento.copy(alpha = 0.12f)
                                    else -> Color.Black.copy(alpha = 0.06f)
                                },
                                modifier = Modifier.padding(start = 6.dp)
                            ) {
                                Text(
                                    text = segmento.conteo.toString(),
                                    style = TextStyle(
                                        fontFamily = InterPremium,
                                        fontSize = 11.sp,
                                        color = when {
                                            segmento.colorAlerta != null -> segmento.colorAlerta
                                            activo -> EstiloApple.acento
                                            else -> EstiloApple.textoSecundario
                                        },
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * CÃ¡psula de iOS para etiquetas (receta, refrigerado, pausado).
 *
 * @param texto Texto de la etiqueta.
 * @param color Color del fondo y del icono.
 * @param colorTexto Color del texto; por defecto el mismo color de la cÃ¡psula.
 *   Las pantallas de inventario pasan un color neutro: el color vive en el
 *   icono y en el fondo, nunca en el texto.
 * @param icono Icono opcional a la izquierda.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun InsigniaCapsula(
    texto: String,
    color: Color,
    colorTexto: Color = color,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(10.dp)
            )
        }
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 11.sp,
                color = colorTexto,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Contador de cantidad de iOS: una sola cÃ¡psula con menos, la cifra y mÃ¡s.
 *
 * Es el control que reemplaza a los botones sueltos de Material en el catÃ¡logo
 * y en el carrito de compras. Cuando hay una cantidad elegida, la cÃ¡psula se
 * tiÃ±e de azul suave para que se lea de un vistazo quÃ© productos ya estÃ¡n en el
 * pedido, sin agregar otra etiqueta.
 *
 * DueÃ±o Ãºnico de este control (F1): catÃ¡logo, carrito y recepciÃ³n lo comparten.
 *
 * @param cantidad Unidades pedidas hoy.
 * @param onRestar Aviso al tocar menos.
 * @param onSumar Aviso al tocar mÃ¡s.
 * @param modifier Modificador del contenedor.
 * @param habilitado false mientras el pedido se estÃ¡ enviando.
 * @param minimo Cantidad mÃ­nima permitida (0 para poder vaciar la lÃ­nea).
 */
@Composable
fun ControlCantidadApple(
    cantidad: Int,
    onRestar: () -> Unit,
    onSumar: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    minimo: Int = 0
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (cantidad > minimo) EstiloApple.acento.copy(alpha = 0.10f)
                else EstiloApple.fondoPista
            )
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconoControlCantidad(
            icono = Icons.Default.Remove,
            descripcion = "Quitar una unidad",
            habilitado = habilitado && cantidad > minimo,
            onClick = onRestar
        )
        Text(
            text = "$cantidad",
            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = if (cantidad > minimo) EstiloApple.acento else FDColors.TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(26.dp)
        )
        IconoControlCantidad(
            icono = Icons.Default.Add,
            descripcion = "Agregar una unidad",
            habilitado = habilitado,
            onClick = onSumar
        )
    }
}

/** Un extremo del contador: glifo azul dentro de un cÃ­rculo de toque cÃ³modo. */
@Composable
private fun IconoControlCantidad(
    icono: ImageVector,
    descripcion: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .toqueApple(enabled = habilitado, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = descripcion,
            tint = if (habilitado) EstiloApple.acento else FDColors.TextTertiary.copy(alpha = 0.5f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/**
 * BotÃ³n flotante estilo Apple (Floating Action Capsule) para confirmaciÃ³n de guardado.
 *
 * Flota suavemente en la parte inferior de la pantalla con elevaciÃ³n, sombra sutil
 * de iOS y respuesta tÃ¡ctil hÃ¡ptica con escala suave (toqueApple). DiseÃ±ado para
 * aparecer fluidamente cuando la ficha o formulario estÃ¡ 100% completo y listo para guardar.
 *
 * @param texto Texto descriptivo ("Guardar en inventario", "Guardar cambios").
 * @param onClick AcciÃ³n al presionar.
 * @param modifier Modificador visual opcional.
 * @param icono Icono destacado (por defecto Icons.Default.Check).
 */
@Composable
fun BotonFlotanteGuardarApple(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icono: ImageVector = Icons.Default.Check
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = EstiloApple.acento,
        border = BorderStroke(0.5.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.25f)),
        shadowElevation = 8.dp,
        modifier = modifier
            .height(50.dp)
            .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(50),
                ambientColor = EstiloApple.sombraSuave,
                spotColor = EstiloApple.acento.copy(alpha = 0.45f)
            )
            .toqueApple(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = texto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color.White
                )
            )
        }
    }
}

