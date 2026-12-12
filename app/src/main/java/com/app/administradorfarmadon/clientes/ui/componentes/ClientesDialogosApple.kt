package com.app.administradorfarmadon.clientes.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.logica.ClienteFormularioReglas
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.aModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.rememberCampoTextoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import com.app.administradorfarmadon.compartido.ui.texto.TextoAutoAjustable
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.UserPlus
import compose.icons.feathericons.X

/**
 * Diálogo limpio para registrar o editar los datos de un cliente
 * (tipo y número de documento, nombre, WhatsApp, dirección y notas),
 * conectado al 100 % al teclado Viora y validación estricta de envío.
 */
@Composable
fun DialogoFormularioClienteApple(
    visible: Boolean,
    clienteInicial: ClienteFarmacia?,
    guardando: Boolean,
    errorMensaje: String?,
    onCerrar: () -> Unit,
    onGuardar: (
        tipoDocumento: String,
        numeroDocumento: String,
        nombre: String,
        telefono: String,
        direccion: String,
        notas: String
    ) -> Unit
) {
    if (!visible) return

    val paisIso = remember {
        runCatching { SessionManager.paisIso }.getOrDefault("")
    }
    val esEdicionExistente = clienteInicial != null && clienteInicial.id.isNotBlank()
    val claveCliente = remember(clienteInicial) {
        listOf(
            clienteInicial?.id.orEmpty(),
            clienteInicial?.tipoDocumento.orEmpty(),
            clienteInicial?.numeroDocumento.orEmpty(),
            clienteInicial?.nombre.orEmpty(),
            clienteInicial?.telefono.orEmpty(),
            clienteInicial?.direccion.orEmpty(),
            clienteInicial?.notas.orEmpty()
        ).joinToString("|")
    }

    val (tipoInicial, numeroInicial) = remember(claveCliente, paisIso) {
        ClienteFormularioReglas.resolverEstadoInicial(clienteInicial, paisIso)
    }
    val opcionesDoc = remember(tipoInicial, paisIso) {
        ClienteFormularioReglas.opcionesTipoDocumento(paisIso, tipoInicial)
    }

    var tipoDoc by remember(claveCliente) { mutableStateOf(tipoInicial) }
    var numeroDoc by remember(claveCliente) { mutableStateOf(numeroInicial) }
    var nombre by remember(claveCliente) { mutableStateOf(clienteInicial?.nombre.orEmpty()) }
    var telefono by remember(claveCliente) { mutableStateOf(clienteInicial?.telefono.orEmpty()) }
    var direccion by remember(claveCliente) { mutableStateOf(clienteInicial?.direccion.orEmpty()) }
    var notas by remember(claveCliente) { mutableStateOf(clienteInicial?.notas.orEmpty()) }

    val focoDoc = remember { FocusRequester() }
    val focoNombre = remember { FocusRequester() }
    val focoTelefono = remember { FocusRequester() }
    val focoDireccion = remember { FocusRequester() }
    val focoNotas = remember { FocusRequester() }

    val validacion = remember(tipoDoc, numeroDoc, nombre, telefono, paisIso) {
        ClienteFormularioReglas.validar(
            tipoDocumento = tipoDoc,
            numeroDocumento = numeroDoc,
            nombre = nombre,
            telefono = telefono,
            paisIso = paisIso
        )
    }
    val botonHabilitado = validacion.esValido && !guardando

    Dialog(
        onDismissRequest = { if (!guardando) onCerrar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            val vioraController = LocalVioraKeyboardController.current
            DisposableEffect(Unit) {
                onDispose { vioraController?.cerrar() }
            }

            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Cabecera del diálogo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            EstiloApple.acento.copy(alpha = 0.16f),
                                            EstiloApple.acento.copy(alpha = 0.08f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.UserPlus,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (esEdicionExistente) "Editar cliente" else "Nuevo cliente",
                                color = EstiloApple.textoTitulo,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Solo documento y nombre son necesarios; WhatsApp, dirección y notas son opcionales.",
                                color = EstiloApple.textoSecundario,
                                fontSize = 12.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple(enabled = !guardando) {
                                    vioraController?.cerrar()
                                    onCerrar()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Cerrar",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

                    // Cuerpo desplazable sobre teclado Viora
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AnimatedVisibility(visible = !errorMensaje.isNullOrBlank()) {
                            Surface(
                                color = EstiloApple.rojo.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.AlertCircle,
                                        contentDescription = null,
                                        tint = EstiloApple.rojo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = errorMensaje.orEmpty(),
                                        color = EstiloApple.textoTitulo,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }
                        }

                        // Selector de tipo de documento (siempre activo en alta y edición) + Número
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Tipo de documento",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(EstiloApple.fondoCampo)
                                        .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(12.dp))
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    opcionesDoc.forEach { opcion ->
                                        val activo = tipoDoc.equals(opcion, ignoreCase = true)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(9.dp))
                                                .background(if (activo) EstiloApple.segmentoActivo else Color.Transparent)
                                                .then(
                                                    if (activo) Modifier.border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(9.dp))
                                                    else Modifier
                                                )
                                                .toqueApple(enabled = !guardando) {
                                                    tipoDoc = opcion
                                                }
                                                .padding(horizontal = 4.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            TextoAutoAjustable(
                                                text = opcion,
                                                color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                                                style = TextStyle(
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
                                                ),
                                                tamanoMinimoSp = 10.5f
                                            )
                                        }
                                    }
                                }
                            }

                            CampoModalCrmApple(
                                idCampo = "crm_cli_num_doc_$claveCliente",
                                etiqueta = "Número de $tipoDoc",
                                valor = numeroDoc,
                                onValorChange = { nuevo ->
                                    numeroDoc = ClienteFormularioReglas.limpiarNumeroDocumento(
                                        numero = nuevo,
                                        tipoDocumento = tipoDoc,
                                        paisIso = paisIso
                                    )
                                },
                                placeholder = when (tipoDoc.uppercase()) {
                                    "RUC" -> "11 dígitos"
                                    "DNI" -> "8 dígitos"
                                    else -> "Número de documento"
                                },
                                habilitado = !guardando,
                                keyboardType = KeyboardType.Number,
                                modoViora = ModoTecladoViora.NUMERICO_ENTERO,
                                focusRequester = focoDoc,
                                alSiguiente = { focoNombre.requestFocus() },
                                mostrarLimpiar = true,
                                modifier = Modifier.weight(1.35f)
                            )
                        }

                        CampoModalCrmApple(
                            idCampo = "crm_cli_nombre_$claveCliente",
                            etiqueta = if (tipoDoc.equals("RUC", ignoreCase = true)) "Razón social" else "Nombre completo",
                            valor = nombre,
                            onValorChange = { nombre = it },
                            placeholder = if (tipoDoc.equals("RUC", ignoreCase = true)) {
                                "Ej. Botica San Martín SAC"
                            } else {
                                "Ej. María Quispe Ramos"
                            },
                            habilitado = !guardando,
                            capitalizacion = KeyboardCapitalization.Words,
                            focusRequester = focoNombre,
                            alSiguiente = { focoTelefono.requestFocus() },
                            mostrarLimpiar = true
                        )

                        CampoModalCrmApple(
                            idCampo = "crm_cli_telefono_$claveCliente",
                            etiqueta = "Celular / WhatsApp (opcional)",
                            valor = telefono,
                            onValorChange = { nuevo -> telefono = nuevo.filter { it.isDigit() }.take(15) },
                            placeholder = "Ej. 987654321",
                            notaAyuda = "Úsalo si luego quieres enviarle avisos o mensajes por WhatsApp.",
                            habilitado = !guardando,
                            keyboardType = KeyboardType.Number,
                            modoViora = ModoTecladoViora.NUMERICO_ENTERO,
                            focusRequester = focoTelefono,
                            alSiguiente = { focoDireccion.requestFocus() },
                            mostrarLimpiar = true
                        )

                        CampoModalCrmApple(
                            idCampo = "crm_cli_direccion_$claveCliente",
                            etiqueta = "Dirección (opcional)",
                            valor = direccion,
                            onValorChange = { direccion = it },
                            placeholder = "Ej. Av. Los Próceres 240",
                            habilitado = !guardando,
                            capitalizacion = KeyboardCapitalization.Sentences,
                            focusRequester = focoDireccion,
                            alSiguiente = { focoNotas.requestFocus() },
                            mostrarLimpiar = true
                        )

                        CampoModalCrmApple(
                            idCampo = "crm_cli_notas_$claveCliente",
                            etiqueta = "Notas de atención (opcional)",
                            valor = notas,
                            onValorChange = { notas = it },
                            placeholder = "Ej. Toma Losartán los 15 de cada mes / pide delivery",
                            habilitado = !guardando,
                            capitalizacion = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                            focusRequester = focoNotas,
                            alListo = {
                                if (botonHabilitado) {
                                    vioraController?.cerrar()
                                    onGuardar(tipoDoc, numeroDoc, nombre, telefono, direccion, notas)
                                }
                            },
                            mostrarLimpiar = true
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            val pendiente = validacion.mensajePendiente
                            if (!pendiente.isNullOrBlank()) {
                                Text(
                                    text = pendiente,
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple(enabled = !guardando) {
                                    vioraController?.cerrar()
                                    onCerrar()
                                }
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cancelar",
                                color = EstiloApple.textoTitulo,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (botonHabilitado) EstiloApple.acento
                                    else EstiloApple.fondoPista
                                )
                                .then(
                                    if (!botonHabilitado) {
                                        Modifier.border(0.5.dp, EstiloApple.bordeTarjeta, CircleShape)
                                    } else Modifier
                                )
                                .toqueApple(enabled = botonHabilitado) {
                                    vioraController?.cerrar()
                                    onGuardar(tipoDoc, numeroDoc, nombre, telefono, direccion, notas)
                                }
                                .padding(horizontal = 20.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (guardando) {
                                CargaApple(size = 14.dp, strokeWidth = 2.dp, color = EstiloApple.textoMuted)
                            } else {
                                Text(
                                    text = if (esEdicionExistente) "Guardar cambios" else "Registrar cliente",
                                    color = if (botonHabilitado) Color.White else EstiloApple.textoMuted,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampoModalCrmApple(
    idCampo: String,
    etiqueta: String,
    valor: String,
    onValorChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    notaAyuda: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    modoViora: ModoTecladoViora = keyboardType.aModoTecladoViora(),
    capitalizacion: KeyboardCapitalization = KeyboardCapitalization.None,
    imeAction: ImeAction = ImeAction.Next,
    focusRequester: FocusRequester? = null,
    alSiguiente: (() -> Unit)? = null,
    alListo: (() -> Unit)? = null,
    mostrarLimpiar: Boolean = false
) {
    val controllerViora = LocalVioraKeyboardController.current
    val tfValue = rememberCampoTextoViora(idCampo, valor)
    var enfocado by remember { mutableStateOf(false) }

    val colorBorde by animateColorAsState(
        targetValue = if (enfocado) EstiloApple.acento else EstiloApple.bordeSubbloque,
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "borde_campo_modal_crm"
    )
    val fondo by animateColorAsState(
        targetValue = if (enfocado) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
        animationSpec = tween(130, easing = FastOutSlowInEasing),
        label = "fondo_campo_modal_crm"
    )

    Column(
        modifier = modifier.visibleSobreTeclado(if (notaAyuda != null) 96.dp else 76.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = etiqueta,
            color = EstiloApple.textoSecundario,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2
        )

        BasicTextFieldAutoAjustable(
            value = tfValue.value,
            onValueChange = { nuevo ->
                val ant = tfValue.value.text
                tfValue.onValueChange(nuevo)
                if (nuevo.text != ant) onValorChange(nuevo.text)
            },
            enabled = habilitado,
            singleLine = true,
            textStyle = TextStyle(
                color = if (habilitado) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                fontSize = 14.5.sp,
                fontFeatureSettings = if (keyboardType == KeyboardType.Number || keyboardType == KeyboardType.Decimal) "tnum" else null
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                capitalization = capitalizacion,
                autoCorrectEnabled = false,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onNext = { alSiguiente?.invoke() },
                onDone = { alListo?.invoke() ?: controllerViora?.ocultar() }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { enfocado = it.isFocused }
                .vioraKeyboard(
                    idCampo = idCampo,
                    etiqueta = etiqueta,
                    valorActual = valor,
                    modo = modoViora,
                    habilitado = habilitado,
                    placeholder = placeholder,
                    alListo = alListo,
                    alSiguiente = alSiguiente,
                    cerrarAlListo = imeAction == ImeAction.Done && alSiguiente == null,
                    alCambiarValor = onValorChange,
                    cursorInicial = tfValue.value.selection.start
                ),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(fondo)
                        .border(
                            width = if (enfocado) 1.5.dp else 0.75.dp,
                            color = colorBorde,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (valor.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = EstiloApple.textoMuted,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                    if (mostrarLimpiar && habilitado && valor.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoCampo)
                                .clickable { onValorChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Limpiar $etiqueta",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        )

        if (!notaAyuda.isNullOrBlank()) {
            Text(
                text = notaAyuda,
                color = EstiloApple.textoMuted,
                fontSize = 11.5.sp
            )
        }
    }
}
