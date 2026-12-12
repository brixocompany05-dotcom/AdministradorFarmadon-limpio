package com.app.administradorfarmadon.inventario.compartido.ui.apple

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal

/**
 * Altura única de los controles del formulario (cómodo al tacto en tablet).
 */
private val ALTURA_CAMPO = 46.dp

/**
 * Campo de texto con el aspecto "inset" de iOS.
 *
 * Fondo gris sin contorno, anillo de color al enfocarse y, sobre todo, el
 * campo siempre queda por encima del teclado: la persona nunca escribe a
 * ciegas ni tiene que cerrar el teclado a mano.
 *
 * @param valor Texto actual.
 * @param onValorChange Aviso con el texto nuevo.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param modifier Modificador del contenedor.
 * @param icono Icono a la izquierda (opcional).
 * @param error true si el campo está en error.
 * @param teclado Tipo de teclado.
 * @param prefijo Texto fijo a la izquierda (por ejemplo, el símbolo de la moneda).
 * @param habilitado false si el campo es de solo lectura.
 * @param estiloTexto Estilo del texto escrito (permite cifras protagonistas).
 * @param alto Alto del campo.
 * @param fondo Color de fondo del campo; transparente permite edición en el sitio.
 * @param estiloPrefijo Estilo opcional del prefijo (por ejemplo, el símbolo de moneda).
 * @param contenidoFinal Contenido a la derecha del campo (botón de ojo, etc.).
 * @param transformacionVisual Cómo se muestra el texto (ocultar contraseñas).
 */
@Composable
fun CampoInsetApple(
    valor: String,
    onValorChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    error: Boolean = false,
    teclado: KeyboardType = KeyboardType.Text,
    prefijo: String? = null,
    habilitado: Boolean = true,
    estiloTexto: TextStyle = EstiloApple.cuerpo,
    alto: Dp = ALTURA_CAMPO,
    fondo: Color = EstiloApple.fondoCampo,
    estiloPrefijo: TextStyle? = null,
    contenidoFinal: (@Composable () -> Unit)? = null,
    transformacionVisual: VisualTransformation = VisualTransformation.None,
    focusRequester: FocusRequester = remember { FocusRequester() },
    accionTeclado: ImeAction = ImeAction.Next,
    alSiguiente: (() -> Unit)? = null,
    alListo: (() -> Unit)? = null,
    cerrarAlListo: Boolean = accionTeclado == ImeAction.Done && alSiguiente == null,
    mostrarLimpiar: Boolean = false
) {
    var tieneFoco by remember { mutableStateOf(false) }
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current

    val colorAnillo = when {
        !habilitado -> Color.Transparent
        error -> FDColors.Error
        tieneFoco -> EstiloApple.acento
        else -> Color.Transparent
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(alto)
            .visibleSobreTeclado(alto),
        shape = RoundedCornerShape(EstiloApple.radioCampo),
        color = fondo,
        border = if (habilitado && (error || tieneFoco)) BorderStroke(1.5.dp, colorAnillo) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (icono != null) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = when {
                        !habilitado -> FDColors.TextTertiary
                        error -> FDColors.Error
                        tieneFoco -> EstiloApple.acento
                        else -> FDColors.TextTertiary
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            if (!prefijo.isNullOrBlank()) {
                Text(
                    text = prefijo,
                    style = estiloPrefijo ?: estiloTexto.copy(
                        fontSize = 15.sp,
                        color = if (habilitado) FDColors.TextSecondary else FDColors.TextTertiary
                    )
                )
            }
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (valor.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = estiloTexto.copy(fontSize = 14.sp, color = FDColors.TextTertiary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val estadoTexto = rememberTextoSincronizado(valor, onValorChange)
                BasicTextFieldAutoAjustable(
                    value = estadoTexto.value,
                    onValueChange = { estadoTexto.onValueChange(it) },
                    enabled = habilitado,
                    singleLine = true,
                    visualTransformation = transformacionVisual,
                    textStyle = estiloTexto.copy(
                        color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                    ),
                    cursorBrush = if (habilitado) SolidColor(EstiloApple.acento) else SolidColor(Color.Transparent),
                    keyboardOptions = KeyboardOptions(keyboardType = teclado, imeAction = accionTeclado),
                    keyboardActions = KeyboardActions(
                        onNext = { alSiguiente?.invoke() },
                        onDone = {
                            if (alListo != null) {
                                alListo()
                            } else {
                                controllerViora?.cerrar()
                                focusManager.clearFocus(force = true)
                            }
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { tieneFoco = it.isFocused }
                        .vioraKeyboard(
                            idCampo = "inset_${placeholder.hashCode()}",
                            etiqueta = placeholder.ifBlank { "Campo" },
                            valorActual = estadoTexto.value.text,
                            modo = teclado.aModoTecladoViora(),
                            habilitado = habilitado,
                            placeholder = placeholder,
                            alSiguiente = alSiguiente,
                            alListo = alListo,
                            cerrarAlListo = cerrarAlListo,
                            alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                        )
                )
            }

            if (contenidoFinal != null) {
                contenidoFinal()
            } else if (mostrarLimpiar && habilitado && valor.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .clickable { onValorChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.X,
                        contentDescription = "Limpiar campo",
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Área de texto con el aspecto "inset" de iOS, para varios renglones.
 *
 * Comparte el lenguaje con [CampoInsetApple]: mismo fondo gris sin contorno y
 * mismo anillo de color al enfocarse, pero crece hacia abajo para que la
 * persona pueda contar un problema con calma sin que el texto quede encerrado
 * en una caja.
 *
 * @param valor Texto actual.
 * @param onValorChange Aviso con el texto nuevo.
 * @param placeholder Texto de ayuda cuando está vacío.
 * @param modifier Modificador del contenedor.
 * @param minAlto Alto mínimo del área.
 * @param error true si el campo está en error.
 * @param habilitado false si el campo es de solo lectura.
 */
@Composable
fun AreaTextoApple(
    valor: String,
    onValorChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minAlto: Dp = 120.dp,
    error: Boolean = false,
    habilitado: Boolean = true
) {
    var tieneFoco by remember { mutableStateOf(false) }

    val colorAnillo = when {
        !habilitado -> Color.Transparent
        error -> FDColors.Error
        tieneFoco -> EstiloApple.acento
        else -> Color.Transparent
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .visibleSobreTeclado(minAlto),
        shape = RoundedCornerShape(EstiloApple.radioCampo),
        color = EstiloApple.fondoCampo,
        border = if (habilitado && (error || tieneFoco)) BorderStroke(1.5.dp, colorAnillo) else null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minAlto)
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            if (valor.isEmpty()) {
                Text(
                    text = placeholder,
                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp, color = FDColors.TextTertiary)
                )
            }
            val estadoArea = rememberTextoSincronizado(valor, onValorChange)
            BasicTextFieldAutoAjustable(
                value = estadoArea.value,
                onValueChange = { estadoArea.onValueChange(it) },
                enabled = habilitado,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                ),
                cursorBrush = if (habilitado) SolidColor(EstiloApple.acento) else SolidColor(Color.Transparent),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { tieneFoco = it.isFocused }
                    .vioraKeyboard(
                        idCampo = "area_${placeholder.hashCode()}",
                        etiqueta = placeholder.ifBlank { "Observaciones" },
                        valorActual = estadoArea.value.text,
                        modo = ModoTecladoViora.ALFANUMERICO,
                        habilitado = habilitado,
                        placeholder = placeholder,
                        longitudMaxima = 400,
                        alCambiarValor = { estadoArea.onTextoDirecto(it) }
                    )
            )
        }
    }
}

/**
 * Fila de opción con el aspecto de Ajustes de iOS.
 *
 * Icono a la izquierda, título y descripción al centro y un visto bueno azul
 * a la derecha cuando está elegida. La fila entera es tocable.
 *
 * @param icono Icono de la opción.
 * @param titulo Título de la opción.
 * @param descripcion Explicación bajo el título (opcional).
 * @param seleccionado true si esta opción está elegida.
 * @param onClick Aviso al tocarla.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FilaOpcionApple(
    icono: ImageVector,
    titulo: String,
    descripcion: String?,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorFila by animateColorAsState(
        targetValue = if (seleccionado) EstiloApple.acento.copy(alpha = 0.07f) else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "colorFilaOpcion"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(colorFila)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(
                    if (seleccionado) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = if (seleccionado) EstiloApple.acento else FDColors.TextSecondary,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    color = if (seleccionado) EstiloApple.acento else FDColors.TextPrimary,
                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!descripcion.isNullOrBlank()) {
                Text(
                    text = descripcion,
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (seleccionado) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Botón redondo de iOS para sumar o restar unidades.
 *
 * @param menos true si es el botón de restar.
 * @param habilitado false si la acción no se puede hacer.
 * @param onClick Aviso al tocarlo.
 */
@Composable
private fun BotonRedondoCantidad(
    menos: Boolean,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (habilitado) EstiloApple.fondoPista else Color.Transparent)
            .clickable(enabled = habilitado, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (menos) Icons.Default.Remove else Icons.Default.Add,
            contentDescription = if (menos) "Restar una unidad" else "Sumar una unidad",
            tint = if (habilitado) FDColors.TextPrimary else FDColors.TextDisabled,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Balance visible de una operación de cantidad (Antes → Después).
 *
 * Lo usan Entrada, Salida y Ajustar para que la persona vea, en la misma
 * cápsula, de dónde sale la cifra y en qué queda el stock.
 *
 * @param etiquetaAntes Rótulo del stock actual ("Actual", "En lote", "En sistema").
 * @param valorAntes Cifra actual con su unidad ("12 Cajas").
 * @param etiquetaDespues Rótulo del stock resultante ("Nuevo", "Quedarán", "En estante").
 * @param valorDespues Cifra resultante con su unidad.
 * @param textoAjuste Diferencia en palabras ("+5", "−2", "Ajuste: −2").
 * @param colorAjuste Color de la diferencia (verde entra, rojo sale).
 */
data class BalanceCantidad(
    val etiquetaAntes: String,
    val valorAntes: String,
    val etiquetaDespues: String,
    val valorDespues: String,
    val textoAjuste: String,
    val colorAjuste: Color = FDColors.TextSecondary
)

/**
 * Selector maestro de cantidad, al estilo iOS (R25: una sola pieza).
 *
 * La cifra manda: se lee de un vistazo, se ajusta con dos botones redondos o
 * con píldoras de salto en AMBOS sentidos, y se puede escribir directo tocando
 * el número (el teclado numérico se abre sobre la misma cifra). El número
 * desliza con la animación corta de iOS cuando cambia.
 *
 * @param cantidad Cantidad vigente.
 * @param onCantidadChange Aviso con la cantidad nueva, ya acotada al tope.
 * @param modifier Modificador del contenedor.
 * @param minimo Valor mínimo permitido.
 * @param maximo Tope real (nulo = sin tope).
 * @param atajosResta Saltos rápidos que restan.
 * @param atajosSuma Saltos rápidos que suman.
 * @param atajoTodo Valor del atajo "Todo" (nulo = no se muestra).
 * @param balance Cápsula Antes → Después debajo de la cifra.
 */
@Composable
fun SelectorCantidadApple(
    cantidad: Double,
    onCantidadChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    minimo: Double = 1.0,
    maximo: Double? = null,
    atajosResta: List<Double> = listOf(10.0, 5.0),
    atajosSuma: List<Double> = listOf(5.0, 10.0),
    atajoTodo: Double? = null,
    balance: BalanceCantidad? = null
) {
    val tope = maximo ?: Double.MAX_VALUE
    var editando by remember { mutableStateOf(false) }
    var texto by remember { mutableStateOf("") }
    val foco = remember { FocusRequester() }
    val teclado = LocalFocusManager.current

    /**
     * Cierra la edición directa y aplica la cifra escrita, acotada al tope.
     *
     * Un texto vacío o inválido conserva la cantidad anterior: jamás deja el
     * formulario en cero por un borrón del teclado (R22).
     */
    fun confirmarEdicion() {
        if (!editando) return
        editando = false
        val escrita = texto.replace(',', '.').toDoubleOrNull() ?: return
        val acotada = escrita.coerceIn(minimo, tope)
        if (acotada != cantidad) onCantidadChange(acotada)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                BotonRedondoCantidad(
                    menos = true,
                    habilitado = cantidad > minimo + 0.0001,
                    onClick = { onCantidadChange((cantidad - 1.0).coerceAtLeast(minimo)) }
                )

                Box(
                    modifier = Modifier.widthIn(min = 108.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (editando) {
                        BasicTextFieldAutoAjustable(
                            value = texto,
                            onValueChange = { crudo ->
                                texto = crudo
                                    .filter { it.isDigit() || it == '.' || it == ',' }
                                    .take(9)
                            },
                            singleLine = true,
                            textStyle = EstiloApple.cifra.copy(
                                fontSize = 40.sp,
                                color = FDColors.TextPrimary,
                                textAlign = TextAlign.Center
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    confirmarEdicion()
                                    teclado.clearFocus()
                                }
                            ),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            modifier = Modifier
                                .width(132.dp)
                                .focusRequester(foco)
                                .vioraKeyboard(
                                    idCampo = remember { "paso_cantidad_${java.util.UUID.randomUUID()}" },
                                    etiqueta = "Cantidad",
                                    valorActual = texto,
                                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                    longitudMaxima = 9,
                                    alCambiarValor = { crudo ->
                                        texto = crudo
                                            .filter { it.isDigit() || it == '.' || it == ',' }
                                            .take(9)
                                    },
                                    alListo = {
                                        confirmarEdicion()
                                        teclado.clearFocus()
                                    }
                                )
                                .onFocusChanged { estadoFoco ->
                                    if (!estadoFoco.isFocused) confirmarEdicion()
                                }
                        )
                        LaunchedEffect(Unit) { foco.requestFocus() }
                    } else {
                        AnimatedContent(
                            targetState = cantidad,
                            transitionSpec = {
                                val sube = targetState >= initialState
                                (
                                    slideInVertically(
                                        animationSpec = spring(
                                            stiffness = Spring.StiffnessMedium,
                                            dampingRatio = Spring.DampingRatioNoBouncy
                                        )
                                    ) { alto -> if (sube) alto else -alto } +
                                        fadeIn(tween(160))
                                    ).togetherWith(
                                    slideOutVertically(
                                        animationSpec = spring(
                                            stiffness = Spring.StiffnessMedium,
                                            dampingRatio = Spring.DampingRatioNoBouncy
                                        )
                                    ) { alto -> if (sube) -alto else alto } +
                                        fadeOut(tween(120))
                                )
                            },
                            label = "cifraCantidad"
                        ) { valor ->
                            Text(
                                text = formatearCantidadDecimal(valor),
                                style = EstiloApple.cifra.copy(fontSize = 40.sp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        texto = textoEditable(valor)
                                        editando = true
                                    }
                                    .padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                BotonRedondoCantidad(
                    menos = false,
                    habilitado = cantidad < tope - 0.0001,
                    onClick = { onCantidadChange((cantidad + 1.0).coerceAtMost(tope)) }
                )
            }

            if (!editando) {
                Text(
                    text = "Toca la cifra para escribirla",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary,
                    textAlign = TextAlign.Center
                )
            }

            if (balance != null) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${balance.etiquetaAntes}: ${balance.valorAntes}  →  " +
                                "${balance.etiquetaDespues}: ${balance.valorDespues}",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = balance.textoAjuste,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = balance.colorAjuste
                            )
                        )
                    }
                }
            }

            if (atajosResta.isNotEmpty() || atajosSuma.isNotEmpty() || atajoTodo != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    atajosResta.forEach { salto ->
                        PastillaSaltoCantidad(
                            texto = "−${formatearCantidadDecimal(salto)}",
                            habilitada = cantidad - salto >= minimo - 0.0001,
                            onClick = { onCantidadChange((cantidad - salto).coerceAtLeast(minimo)) }
                        )
                    }
                    atajosSuma.forEach { salto ->
                        PastillaSaltoCantidad(
                            texto = "+${formatearCantidadDecimal(salto)}",
                            habilitada = cantidad + salto <= tope + 0.0001,
                            onClick = { onCantidadChange((cantidad + salto).coerceAtMost(tope)) }
                        )
                    }
                    if (atajoTodo != null) {
                        PastillaSaltoCantidad(
                            texto = "Todo (${formatearCantidadDecimal(atajoTodo)})",
                            habilitada = cantidad < atajoTodo - 0.0001,
                            destacada = true,
                            onClick = { onCantidadChange(atajoTodo.coerceIn(minimo, tope)) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Píldora de salto de cantidad, atenuada cuando el tope ya no la permite.
 *
 * @param texto Lo que dice la píldora ("−10", "+5", "Todo (12)").
 * @param habilitada false si el salto saldría del rango permitido.
 * @param onClick Aviso al tocarla.
 * @param destacada true para el atajo "Todo" (tinte de acento).
 */
@Composable
private fun PastillaSaltoCantidad(
    texto: String,
    habilitada: Boolean,
    onClick: () -> Unit,
    destacada: Boolean = false
) {
    Surface(
        color = when {
            !habilitada -> EstiloApple.fondoPista.copy(alpha = 0.45f)
            destacada -> EstiloApple.acento.copy(alpha = 0.12f)
            else -> EstiloApple.fondoPista
        },
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = habilitada, onClick = onClick)
    ) {
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    !habilitada -> FDColors.TextDisabled
                    destacada -> EstiloApple.acento
                    else -> FDColors.TextPrimary
                }
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

/**
 * Cifra lista para editar: sin decimales inventados y con punto decimal.
 *
 * @param cantidad Cantidad vigente.
 * @return Texto editable ("12", "1.5").
 */
private fun textoEditable(cantidad: Double): String =
    if (cantidad % 1.0 == 0.0) {
        cantidad.toLong().toString()
    } else {
        java.math.BigDecimal.valueOf(cantidad).stripTrailingZeros().toPlainString()
    }

/**
 * Barra inferior fija con el resumen de la operación y la acción principal.
 *
 * Como en iOS: se despega del contenido, el resumen va a la izquierda en
 * gris y la acción a la derecha en azul.
 *
 * @param resumen Título del resumen de lo que se va a hacer.
 * @param detalle Línea secundaria del resumen (opcional).
 * @param textoBoton Texto del botón de acción.
 * @param habilitado false si todavía no se puede confirmar.
 * @param procesando true mientras guarda.
 * @param colorBoton Color de fondo del botón (verde para ingresos, azul para salidas).
 * @param onClick Aviso al confirmar.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BarraAccionInferiorApple(
    resumen: String,
    detalle: String?,
    textoBoton: String,
    habilitado: Boolean,
    procesando: Boolean,
    colorBoton: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shadowElevation = 8.dp
    ) {
        Column {
            HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resumen,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 14.sp,
                            color = FDColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!detalle.isNullOrBlank()) {
                        Text(
                            text = detalle,
                            style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Surface(
                    color = if (habilitado || procesando) colorBoton else EstiloApple.fondoPista,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = habilitado && !procesando) { onClick() }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentColor = if (habilitado || procesando) Color.White else FDColors.TextTertiary
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (procesando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        }
                        Text(
                            text = textoBoton,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (habilitado || procesando) Color.White else FDColors.TextTertiary
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Nota informativa de iOS: tarjeta gris con icono, sin borde de color.
 *
 * @param icono Icono de la nota.
 * @param titulo Título de la nota.
 * @param texto Explicación.
 * @param colorIcono Color del icono (gris por defecto; ámbar o rojo en avisos).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun NotaInformativaApple(
    icono: ImageVector,
    titulo: String,
    texto: String,
    modifier: Modifier = Modifier,
    colorIcono: Color = EstiloApple.grisIcono
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(colorIcono.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = colorIcono,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
                Text(
                    text = texto,
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                )
            }
        }
    }
}

