package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.organizacion.datos.PaisInfo
import com.app.administradorfarmadon.organizacion.ui.componentes.BanderaPais
import com.app.administradorfarmadon.organizacion.ui.componentes.DialogoSeleccionPais

/**
 * Cabecera de sección Bento para las columnas del Paso 1 del registro.
 *
 * @param titulo Nombre de la sección en mayúsculas suaves.
 * @param subtitulo Etiqueta breve opcional alineada a la derecha.
 */
@Composable
fun BentoCabeceraSeccion(
    titulo: String,
    subtitulo: String = "",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = titulo.uppercase(),
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.1.sp
            ),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitulo.isNotBlank()) {
            Text(
                text = subtitulo,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = FDColors.TextTertiary,
                maxLines = 1
            )
        }
    }
}

/**
 * Contenedor Bento agrupado con esquinas redondeadas y borde hairline Apple.
 */
@Composable
fun BentoGrupoTarjeta(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/**
 * Celda Bento para elegir el país de operación usando [DialogoSeleccionPais].
 */
@Composable
fun BentoCeldaPais(
    paisIso: String,
    onPaisSeleccionado: (PaisInfo) -> Unit,
    habilitado: Boolean,
    error: String?,
    advertencia: String?,
    resaltadoObligatorio: Boolean,
    modifier: Modifier = Modifier,
    abrirSelectorExterno: Boolean = false,
    onSelectorExternoConsumido: () -> Unit = {}
) {
    var mostrarDialogo by remember { mutableStateOf(false) }
    LaunchedEffect(abrirSelectorExterno, habilitado) {
        if (abrirSelectorExterno && habilitado) {
            mostrarDialogo = true
            onSelectorExternoConsumido()
        }
    }
    val paisActual = remember(paisIso) { CatalogoPaises.porIso(paisIso) }
    val hayError = error != null || resaltadoObligatorio

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "País de operación",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
            color = when {
                hayError -> EstiloApple.rojo
                advertencia != null -> EstiloApple.ambar
                else -> FDColors.TextSecondary
            },
            maxLines = 1
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (hayError) EstiloApple.rojo.copy(alpha = 0.08f)
                    else EstiloApple.fondoLienzoInterior
                )
                .border(
                    width = 1.dp,
                    color = when {
                        hayError -> EstiloApple.rojo.copy(alpha = 0.7f)
                        paisActual == null -> EstiloApple.acento.copy(alpha = 0.55f)
                        else -> EstiloApple.bordeTarjeta
                    },
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(enabled = habilitado) { mostrarDialogo = true }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (paisActual != null) {
                BanderaPais(paisActual)
                Text(
                    text = paisActual.nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    text = "Elegir país",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = EstiloApple.acento,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Cambiar país",
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }

        if (error != null) {
            Text(
                text = error,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = EstiloApple.rojo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (resaltadoObligatorio) {
            Text(
                text = "Elige primero tu país",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = EstiloApple.rojo,
                maxLines = 1
            )
        }
    }

    DialogoSeleccionPais(
        visible = mostrarDialogo,
        onSeleccionar = { pais ->
            mostrarDialogo = false
            onPaisSeleccionado(pais)
        },
        onDismiss = { mostrarDialogo = false }
    )
}

/**
 * Celda editable dentro de una tarjeta Bento agrupada.
 *
 * Muestra fondo azul sutil + punto indicador cuando [isActive] es true, admite
 * prefijo fijo (ej. `+51`), cabecera derecha (píldoras de dominio, insignia de
 * documento o botón `Mostrar`), botón rápido `×` y cursor antes de `@` para correos.
 */
@Composable
fun BentoCeldaCampo(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isActive: Boolean,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    prefixText: String? = null,
    hintDerecha: String? = null,
    error: String? = null,
    warningMessage: String? = null,
    readOnly: Boolean = false,
    onReadOnlyTap: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    cursorAntesDeArroba: Boolean = false,
    showPasswordToggle: Boolean = false,
    focusRequester: FocusRequester? = null,
    onImeAction: (() -> Unit)? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    inlineTrailing: (@Composable () -> Unit)? = null,
    tecladoVioraId: String? = null,
    modoTecladoViora: ModoTecladoViora? = null,
    longitudMaximaTeclado: Int = 120,
    alSiguienteTeclado: (() -> Unit)? = null,
    alListoTeclado: (() -> Unit)? = null
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val isPassword = keyboardType == KeyboardType.Password
    val interactionSource = remember { MutableInteractionSource() }

    val tecladoViora = LocalVioraKeyboardController.current
    val sesionTeclado = tecladoViora?.sesionActiva
    var tfValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    LaunchedEffect(value, cursorAntesDeArroba, sesionTeclado?.cursorPos) {
        if (value != tfValue.text) {
            val tieneDominio = value.contains("@") &&
                !value.endsWith("@") &&
                value.substringAfterLast("@").contains(".")
            val indiceArroba = value.indexOf("@")
            val cursorTeclado = if (tecladoVioraId != null && sesionTeclado?.idCampo == tecladoVioraId) {
                sesionTeclado.cursorPos.coerceIn(0, value.length)
            } else {
                null
            }
            val objetivo = when {
                cursorTeclado != null -> cursorTeclado
                cursorAntesDeArroba && tieneDominio && indiceArroba > 0 -> indiceArroba
                else -> value.length
            }
            tfValue = TextFieldValue(value, TextRange(objetivo))
        }
    }

    val fondoCaja = when {
        error != null -> EstiloApple.rojo.copy(alpha = 0.08f)
        isActive && !readOnly -> EstiloApple.acento.copy(alpha = 0.06f)
        else -> EstiloApple.fondoLienzoInterior
    }
    val bordeCaja = when {
        error != null -> EstiloApple.rojo.copy(alpha = 0.75f)
        isActive && !readOnly -> EstiloApple.acento.copy(alpha = 0.85f)
        warningMessage != null -> EstiloApple.ambar.copy(alpha = 0.7f)
        else -> EstiloApple.bordeTarjeta
    }

    val altoReservaBento = if (error != null || warningMessage != null) 88.dp else 72.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .visibleSobreTeclado(altoReservaBento)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                if (readOnly) {
                    onReadOnlyTap?.invoke()
                } else {
                    onActivate()
                    focusRequester?.requestFocus()
                }
            },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = label,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = when {
                        error != null -> EstiloApple.rojo
                        isActive && !readOnly -> EstiloApple.acento
                        warningMessage != null -> EstiloApple.ambar
                        else -> FDColors.TextSecondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (readOnly && warningMessage == null) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Bloqueado",
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            if (headerTrailing != null) {
                headerTrailing()
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(fondoCaja)
                .border(1.dp, bordeCaja, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (prefixText != null) {
                Text(
                    text = prefixText,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextSecondary
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotBlank()) {
                    Text(
                        text = placeholder,
                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextFieldAutoAjustable(
                    value = tfValue,
                    onValueChange = { nuevo ->
                        tfValue = nuevo
                        if (tecladoVioraId != null) {
                            tecladoViora?.actualizarCursor(tecladoVioraId, nuevo.selection.start)
                        }
                        if (nuevo.text != value) {
                            onValueChange(nuevo.text)
                        }
                    },
                    enabled = !readOnly,
                    readOnly = readOnly,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .then(
                            if (tecladoVioraId != null) {
                                Modifier.vioraKeyboard(
                                    idCampo = tecladoVioraId,
                                    etiqueta = label.removeSuffix(" *"),
                                    valorActual = value,
                                    modo = modoTecladoViora ?: keyboardType.aModoTecladoViora(),
                                    habilitado = !readOnly,
                                    placeholder = placeholder,
                                    longitudMaxima = longitudMaximaTeclado,
                                    alCambiarValor = onValueChange,
                                    alSiguiente = alSiguienteTeclado,
                                    alListo = alListoTeclado
                                )
                            } else {
                                Modifier
                            }
                        )
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused && !readOnly) {
                                onActivate()
                            }
                        },
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (readOnly && warningMessage == null) FDColors.TextTertiary else FDColors.TextPrimary
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPassword) KeyboardType.Text else keyboardType,
                        capitalization = if (isPassword || keyboardType == KeyboardType.Email) {
                            KeyboardCapitalization.None
                        } else if (keyboardType == KeyboardType.Text) {
                            KeyboardCapitalization.Words
                        } else {
                            KeyboardCapitalization.None
                        },
                        imeAction = imeAction,
                        autoCorrectEnabled = false
                    ),
                    keyboardActions = KeyboardActions(onAny = { onImeAction?.invoke() }),
                    visualTransformation = if (isPassword && !passwordVisible) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    cursorBrush = SolidColor(EstiloApple.acento)
                )
            }

            if (!hintDerecha.isNullOrBlank() && value.isEmpty()) {
                Text(
                    text = hintDerecha,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }

            if (inlineTrailing != null) {
                inlineTrailing()
            }

            if (isPassword && showPasswordToggle) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña",
                    tint = FDColors.TextTertiary,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .clickable { passwordVisible = !passwordVisible }
                )
            } else if (isActive && !readOnly && value.isNotEmpty() && inlineTrailing == null) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Limpiar campo",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }

        if (error != null) {
            Text(
                text = error,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = EstiloApple.rojo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else if (warningMessage != null) {
            Text(
                text = warningMessage,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                color = EstiloApple.ambar,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Píldoras de dominio rápido para el campo de correo electrónico (R31: sin dropdown).
 */
@Composable
fun BentoPildorasDominio(
    email: String,
    dominioLibre: Boolean,
    habilitado: Boolean,
    onDominioSeleccionado: (String) -> Unit
) {
    val dominios = listOf(
        "@gmail.com" to "@gmail",
        "@hotmail.com" to "@hotmail",
        "@outlook.com" to "@outlook",
        "Otro" to "Otro"
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dominios.forEach { (dominio, etiqueta) ->
            val seleccionado = if (dominio == "Otro") {
                dominioLibre
            } else {
                !dominioLibre && email.endsWith(dominio, ignoreCase = true)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (seleccionado) EstiloApple.acento.copy(alpha = 0.18f)
                        else EstiloApple.fondoPista
                    )
                    .border(
                        width = 1.dp,
                        color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.7f) else EstiloApple.bordeTarjeta,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable(enabled = habilitado) { onDominioSeleccionado(dominio) }
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = etiqueta,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 10.sp,
                        fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (seleccionado) EstiloApple.acento else FDColors.TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Indicador de fortaleza con barra horizontal y requisitos en una línea.
 */
@Composable
fun BentoChecklistContrasenaCompacto(pass: String) {
    val reglas = listOf(
        "Mínimo 8 caracteres" to (pass.length >= 8),
        "1 mayúscula" to pass.any { it.isUpperCase() },
        "1 número" to pass.any { it.isDigit() }
    )
    val cumplidas = reglas.count { it.second }
    val progreso = cumplidas / 3f
    val colorBarra = when (cumplidas) {
        0 -> EstiloApple.separador
        1, 2 -> EstiloApple.ambar
        else -> EstiloApple.verde
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(EstiloApple.separador.copy(alpha = 0.55f))
        ) {
            if (progreso > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progreso)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colorBarra)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            reglas.forEach { (etiqueta, cumplida) ->
                Text(
                    text = etiqueta,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 11.sp,
                        fontWeight = if (cumplida) FontWeight.Medium else FontWeight.Normal
                    ),
                    color = if (cumplida) EstiloApple.verde else FDColors.TextTertiary,
                    maxLines = 1
                )
            }
        }
    }
}
