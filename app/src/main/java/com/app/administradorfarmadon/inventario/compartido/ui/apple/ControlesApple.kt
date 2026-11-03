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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Toque de iOS: el control se hunde un poquito al presionarlo y vuelve con
 * suavidad.
 *
 * Es la diferencia entre "un botón" y "un botón que responde": no hay ondas
 * ni rebotes, solo una respuesta física discreta y rápida (110 ms). Sirve para
 * las acciones propias del módulo (enviar, menú, volver) donde el control se
 * dibuja a mano.
 *
 * @receiver Modificador al que se le añade el comportamiento.
 * @param enabled false si la acción está apagada (no hunde y no suena).
 * @param escalaMinima Cuánto se hunde el control (0.96 = casi imperceptible).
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
 * Título de grupo (Ajustes de iOS: MAYÚSCULAS grises).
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
 * Título de grupo dentro de una tarjeta: mismas mayúsculas grises de iOS pero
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
 * @param texto Explicación corta en lenguaje de persona.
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
 * Línea de pelo de iOS: separador horizontal de medio píxel, sin inset.
 *
 * @param modifier Modificador de la línea.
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
 * Estado vacío de iOS: icono dentro de un círculo suave, título y explicación.
 *
 * Sirve para decir con honestidad que no hay datos (o que no aplica) sin
 * inventar ceros ni dejar la pantalla en blanco.
 *
 * @param icono Icono que resume lo que falta.
 * @param titulo Qué falta, en una frase corta.
 * @param detalle Explicación honesta del motivo.
 * @param modifier Modificador del bloque.
 */
@Composable
fun EstadoVacioApple(
    icono: ImageVector,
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
 * Píldora de filtro con aspecto iOS: totalmente redondeada, azul cuando está
 * elegida y blanca con borde de pelo cuando no.
 *
 * @param etiqueta Nombre del filtro.
 * @param conteo Cuántos productos cumplen; null si no se muestra.
 * @param seleccionado true si el filtro está puesto.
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
 * Si la etiqueta viene vacía, la fila muestra solo el valor (a la izquierda),
 * como las celdas de Ajustes que eligen un valor.
 *
 * @param titulo Nombre del filtro; vacío si la fila solo muestra el valor.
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
 * Menú de iOS: tarjeta flotante con el visto bueno a la derecha (no a la
 * izquierda como en Material).
 *
 * @param expanded true si el menú está abierto.
 * @param onDismissRequest Aviso al cerrarlo sin elegir nada.
 * @param opciones Opciones del menú, en el orden en que se muestran.
 * @param opcionVacia Opción que limpia el filtro (se muestra la primera); null si el filtro no se puede dejar sin elegir.
 * @param seleccionado Opción vigente; vacío si no hay ninguna.
 * @param onSeleccion Aviso con la opción elegida (vacío para limpiar).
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
 * Menú de iOS con clave propia: cada opción lleva su identificador real, así
 * el módulo elige por id y no por el texto mostrado (nada de búsquedas por
 * nombre que se rompen con nombres repetidos).
 *
 * @param expanded true si el menú está abierto.
 * @param onDismissRequest Aviso al cerrarlo sin elegir nada.
 * @param opciones Opciones del menú (clave, texto visible).
 * @param seleccionado Clave de la opción vigente; vacío si no hay ninguna.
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
 * @param activo true si la opción está puesta.
 * @param onToggle Aviso al activarla o desactivarla.
 * @param enabled false si la opción está bloqueada: se ve apagado y no
 * responde (la regla que la bloquea se explica al lado).
 */
/**
 * Interruptor con el aspecto nativo y exacto de iOS (SF Design System).
 *
 * Pista inactiva gris plata (#E9E9EB) con borde sutil (#D1D1D6), pista activa verde
 * vibrante (#34C759) y perilla redonda blanca con sombra de elevación real.
 *
 * @param activo true si la opción está puesta.
 * @param onToggle Aviso al activarla o desactivarla.
 * @param enabled false si la opción está bloqueada: se ve atenuada y no responde.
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
 * 🧩 SELECTOR SEGMENTADO APPLE (UISegmentedControl)
 *
 * Control deslizante moderno de iOS con fondo gris claro (#E5E5EA) y pastilla activa
 * blanca con sombra flotante. Ofrece máxima ergonomía táctil y elimina la ambigüedad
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
        color = Color(0xFFE5E5EA),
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
                    color = if (esActivo) Color.White else Color.Transparent,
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
                                color = if (esActivo) Color(0xFF000000) else Color(0xFF3C3C43)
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
 * Fila de opción con interruptor de iOS y el conteo real debajo.
 *
 * @param etiqueta Nombre de la opción.
 * @param detalle Texto bajo la etiqueta (cuántos productos cumplen).
 * @param activo true si la opción está puesta.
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
                    color = if (activo) EstiloApple.acento else FDColors.TextPrimary,
                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal
                ),
                maxLines = 1
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        InterruptorApple(activo = activo, onToggle = onToggle)
    }
}

/**
 * Campo de texto con el aspecto "inset" de iOS: fondo gris, sin contorno y
 * con el símbolo de la moneda del negocio adelante.
 *
 * @param texto Lo que la persona ha escrito (nunca se inventa un número).
 * @param onTextoCambiado Aviso con el texto nuevo.
 * @param moneda Símbolo de la moneda del negocio; vacío si no aplica.
 * @param marcador Texto de ayuda cuando el campo está vacío.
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
    BasicTextField(
        value = texto,
        onValueChange = onTextoCambiado,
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
 * Botón de texto de iOS (sin recuadro): se usa para "Listo" y "Limpiar".
 *
 * @param texto Lo que dice el botón.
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
 * Botón de pastilla de iOS: totalmente redondeado, con relleno de acento
 * (principal), tinte de acento (destacado) o gris de pista (secundario).
 *
 * El icono y el texto se centran horizontalmente cuando el botón ocupa todo
 * el ancho, para que la acción principal no quede pegada a la izquierda.
 *
 * @param texto Lo que dice el botón.
 * @param onClick Aviso al tocarlo.
 * @param icono Icono opcional a la izquierda.
 * @param principal true si es la acción principal (relleno de acento).
 * @param destacado true si está activo (tinte de acento).
 * @param habilitado false si la acción todavía no se puede hacer.
 * @param colorTexto Color propio del texto (para acciones con color de negocio).
 * @param colorFondo Color propio del relleno (para acciones destructivas).
 * @param cargando true si la acción está en curso (muestra el giro y bloquea).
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
        cargando -> if (principal || colorFondo != null) (colorFondo ?: EstiloApple.acento).copy(alpha = 0.55f) else EstiloApple.fondoPista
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
        // Centrado real del grupo icono + texto cuando el botón ocupa todo el ancho (R18).
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        if (cargando) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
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
 * Barra de búsqueda de iOS: pista gris totalmente redondeada, lupa gris y
 * aspa para limpiar cuando hay texto.
 *
 * @param texto Lo que la persona escribió.
 * @param onTextoCambiado Aviso con el texto nuevo.
 * @param marcador Texto de ayuda cuando está vacío.
 * @param modifier Modificador del contenedor.
 * @param onEnviar Aviso al terminar de escribir.
 * @param focusRequester Pide el foco al campo cuando hace falta.
 * @param altoMin Altura mínima de la pista. Por defecto 36.dp (Ajustes de iOS);
 *                los paneles anchos la suben para que la búsqueda no se vea
 *                apretada contra el resto de la columna.
 * @param colorPista Relleno de la pista. Por defecto el gris de iOS; cuando el
 *                   buscador vive dentro de una superficie blanca o carbón se
 *                   cambia al gris de campo, porque con el gris de pista el
 *                   campo se volvía invisible.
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
    colorPista: Color = EstiloApple.fondoPista
) {
    val coroutineScope = rememberCoroutineScope()
    val bufferEscaneo = remember { StringBuilder() }
    var flushJob by remember { mutableStateOf<Job?>(null) }

    Row(
        modifier = modifier
            .heightIn(min = altoMin)
            .clip(RoundedCornerShape(50))
            .background(colorPista)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = EstiloApple.grisIcono,
            modifier = Modifier.size(15.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
        ) {
            if (texto.isEmpty()) {
                Text(
                    text = marcador,
                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextTertiary),
                    maxLines = 1
                )
            }
            BasicTextField(
                value = texto,
                onValueChange = { nuevoTexto ->
                    // Si hay una ráfaga activa de pistola procesándose vía eventos de hardware,
                    // evitamos que los caracteres intermedios salpiquen la caja de texto.
                    if (bufferEscaneo.isEmpty()) {
                        onTextoCambiado(nuevoTexto)
                    }
                },
                singleLine = true,
                textStyle = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextPrimary),
                cursorBrush = SolidColor(EstiloApple.acento),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                    onSearch = {
                        flushJob?.cancel()
                        if (bufferEscaneo.isNotEmpty()) {
                            val acumulado = bufferEscaneo.toString().trim()
                            bufferEscaneo.clear()
                            val codigoFinal = if (acumulado.length >= 4) acumulado else (texto + acumulado)
                            onTextoCambiado(codigoFinal)
                        }
                        onEnviar?.invoke()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .visibleSobreTeclado(36.dp)
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                        if (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter) {
                            flushJob?.cancel()
                            if (bufferEscaneo.isNotEmpty()) {
                                val acumulado = bufferEscaneo.toString().trim()
                                bufferEscaneo.clear()
                                val codigoFinal = if (acumulado.length >= 4) acumulado else (texto + acumulado)
                                onTextoCambiado(codigoFinal)
                                onEnviar?.invoke()
                                return@onPreviewKeyEvent true
                            }
                            onEnviar?.invoke()
                            return@onPreviewKeyEvent true
                        }

                        if (keyEvent.key == Key.Backspace || keyEvent.key == Key.Escape) {
                            flushJob?.cancel()
                            bufferEscaneo.clear()
                            return@onPreviewKeyEvent false
                        }

                        val unicode = keyEvent.nativeKeyEvent.unicodeChar
                        if (unicode != 0) {
                            val char = unicode.toChar()
                            if (char.isLetterOrDigit() || char in "-_.*# ") {
                                bufferEscaneo.append(char)
                                flushJob?.cancel()
                                flushJob = coroutineScope.launch {
                                    delay(45)
                                    if (bufferEscaneo.isNotEmpty()) {
                                        val acumulado = bufferEscaneo.toString()
                                        bufferEscaneo.clear()
                                        val resultado = if (acumulado.length >= 4) acumulado else (texto + acumulado)
                                        onTextoCambiado(resultado)
                                    }
                                }
                                return@onPreviewKeyEvent true
                            }
                        }
                        false
                    }
            )
        }
        if (texto.isNotEmpty()) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Limpiar búsqueda",
                tint = EstiloApple.grisIcono,
                modifier = Modifier
                    .size(15.dp)
                    .clickable { onTextoCambiado("") }
            )
        }
    }
}

/**
 * Segmento del control segmentado de iOS.
 *
 * @param clave Identificador del segmento.
 * @param etiqueta Texto visible.
 * @param conteo Número opcional que se muestra junto al texto.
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
 * La aparición del blanco es una transición corta (180 ms, sin rebotes) para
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
 * @param altoMinSegmento Altura mínima de cada segmento. Por defecto 30.dp;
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
    colorPista: Color = EstiloApple.fondoPista,
    altoMinSegmento: Dp = 30.dp
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colorPista)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        segmentos.forEach { segmento ->
            val activo = segmento.clave == seleccionado
            // El blanco del segmento aparece con una transición corta (sin
            // rebotes): el cambio se siente suave, no un salto.
            val fondo by animateColorAsState(
                targetValue = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                label = "fondoSegmentoApple"
            )
            Row(
                modifier = (if (compacta) Modifier else Modifier.weight(1f))
                    .heightIn(min = altoMinSegmento)
                    .clip(RoundedCornerShape(9.dp))
                    .background(fondo)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSeleccion(segmento.clave) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = segmento.etiqueta,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        color = when {
                            segmento.colorAlerta != null && activo -> segmento.colorAlerta
                            activo -> FDColors.TextPrimary
                            else -> FDColors.TextSecondary
                        },
                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (segmento.conteo != null && segmento.conteo > 0) {
                    Text(
                        text = segmento.conteo.toString(),
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            color = when {
                                segmento.colorAlerta != null -> segmento.colorAlerta
                                activo -> FDColors.TextTertiary
                                else -> FDColors.TextTertiary
                            },
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.padding(start = 5.dp)
                    )
                }
            }
        }
    }
}

/**
 * Cápsula de iOS para etiquetas (receta, refrigerado, pausado).
 *
 * @param texto Texto de la etiqueta.
 * @param color Color con el que se pinta.
 * @param icono Icono opcional a la izquierda.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun InsigniaCapsula(
    texto: String,
    color: Color,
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
                color = color,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Contador de cantidad de iOS: una sola cápsula con menos, la cifra y más.
 *
 * Es el control que reemplaza a los botones sueltos de Material en el catálogo
 * y en el carrito de compras. Cuando hay una cantidad elegida, la cápsula se
 * tiñe de azul suave para que se lea de un vistazo qué productos ya están en el
 * pedido, sin agregar otra etiqueta.
 *
 * Dueño único de este control (F1): catálogo, carrito y recepción lo comparten.
 *
 * @param cantidad Unidades pedidas hoy.
 * @param onRestar Aviso al tocar menos.
 * @param onSumar Aviso al tocar más.
 * @param modifier Modificador del contenedor.
 * @param habilitado false mientras el pedido se está enviando.
 * @param minimo Cantidad mínima permitida (0 para poder vaciar la línea).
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

/** Un extremo del contador: glifo azul dentro de un círculo de toque cómodo. */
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
 * Botón flotante estilo Apple (Floating Action Capsule) para confirmación de guardado.
 *
 * Flota suavemente en la parte inferior de la pantalla con elevación, sombra sutil
 * de iOS y respuesta táctil háptica con escala suave (toqueApple). Diseñado para
 * aparecer fluidamente cuando la ficha o formulario está 100% completo y listo para guardar.
 *
 * @param texto Texto descriptivo ("Guardar en inventario", "Guardar cambios").
 * @param onClick Acción al presionar.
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

