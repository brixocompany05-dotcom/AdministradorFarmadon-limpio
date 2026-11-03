package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.datos.Paso1UiState
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica.ReglasEdicionCorreccion
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises

@Composable
fun PasoDatosNegocioForm(
    state: Paso1UiState,
    esCorreccion: Boolean,
    motivoRechazo: String?,
    camposACorregir: List<String>,
    onFieldChanged: (String, String) -> Unit,
    onPaisSeleccionado: (String, String, String) -> Unit,
    onNextStep: () -> Unit,
    s: MedidaAdaptativa,
    onMapClick: (String) -> Unit,
    isProgrammaticScroll: MutableState<Boolean>,
    onFocus: () -> Unit,
) {
    val fNombre = remember { FocusRequester() }
    val fDueno = remember { FocusRequester() }
    val fEmail = remember { FocusRequester() }
    val fTel = remember { FocusRequester() }
    val fRuc = remember { FocusRequester() }
    val fPass = remember { FocusRequester() }
    val fPassConfirm = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Cero auto-foco ni auto-apertura de teclado al entrar:
    // Permite que la persona lea la pantalla cómodamente primero. El teclado solo
    // se abre cuando la persona toca explícitamente un campo de texto.

    // REGLA DE PRODUCTO: el país se elige PRIMERO; hasta entonces todo el resto
    // del formulario permanece bloqueado (moneda, prefijo y documento dependen de él).
    val paisElegido = state.paisIso.isNotBlank()
    val cfgPais = CatalogoPaises.porIso(state.paisIso)

    val esEditable: (String) -> Boolean = { campo ->
        ReglasEdicionCorreccion.esEditable(campo, esCorreccion, camposACorregir)
    }

    val tieneAdvertencia: (String) -> Boolean = { campo ->
        ReglasEdicionCorreccion.tieneAdvertencia(campo, camposACorregir)
    }

    // ── Navegación con el teclado, en ORDEN VISUAL ──
    // El Enter avanza al campo siguiente de la pantalla, no al primer hueco:
    // saltar de lado obligaba a la persona a buscar dónde estaba el cursor.
    val focoPorCampo: Map<String, FocusRequester> = remember {
        mapOf(
            "nombreFarmacia" to fNombre,
            "dueno" to fDueno,
            "email" to fEmail,
            "telefono" to fTel,
            "ruc" to fRuc,
            "contrasena" to fPass,
            "confirmarContrasena" to fPassConfirm
        )
    }
    val ordenCampos = listOf(
        "nombreFarmacia",
        "dueno",
        "email",
        "telefono",
        "ruc",
        "contrasena",
        "confirmarContrasena"
    )

    val avanzarDesde: (String) -> Unit = { campoActual ->
        val indice = ordenCampos.indexOf(campoActual)
        val siguiente = ordenCampos.getOrNull(indice + 1)
        if (siguiente != null) {
            focoPorCampo[siguiente]?.requestFocus()
        } else {
            // Último campo: Enter solo cierra el teclado. Dar el paso se hace
            // tocando "Continuar", que valida y avisa qué falta.
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    // Cuando la validación falla, la persona va directo al campo que está mal:
    // sin esto tenía que buscar el error a ojo por toda la pantalla.
    LaunchedEffect(state.erroresCampos) {
        val primerError = ordenCampos.firstOrNull { !state.erroresCampos[it].isNullOrBlank() }
        if (primerError != null) {
            focoPorCampo[primerError]?.requestFocus()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(s.gapXLarge)
    ) {
        if (esCorreccion && !motivoRechazo.isNullOrBlank()) {
            AvisoExpedienteObservado(
                motivoRechazo = motivoRechazo,
                camposACorregir = camposACorregir,
                s = s
            )
        }

        RegistroSection(title = "IDENTIFICACIÓN Y CONTACTO", s = s) {
            // ── PAÍS DE OPERACIÓN: PRIMERO, sin excepciones ──
            // La moneda y el prefijo nacen del país y viajan internos.
            // MIENTRAS NO HAYA PAÍS el selector vive SIEMPRE: elegirlo es
            // prerrequisito, no una "corrección" más (cero deadlocks en
            // correcciones legadas cuyo país nunca existió).
            com.app.administradorfarmadon.organizacion.ui.componentes.SelectorPaisProfesional(
                paisIso = state.paisIso,
                onPaisSeleccionado = { pais ->
                    onPaisSeleccionado(
                        pais.iso,
                        pais.monedaIso,
                        pais.simboloMoneda
                    )
                },
                habilitado = esEditable("pais") || !paisElegido,
                esObligatorio = true,
                error = state.erroresCampos["pais"],
                advertencia = if (tieneAdvertencia("pais")) "La central solicitó corregir este campo" else null
            )
            if (!paisElegido) {
                Text(
                    text = "Elige tu país para habilitar el formulario: define tu documento, teléfono y moneda.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary
                )
            }

            val warnNombre = tieneAdvertencia("nombreFarmacia")
            val editNombre = esEditable("nombreFarmacia")
            RegistroTextField(
                label = "Nombre de la farmacia *",
                value = state.nombreFarmacia,
                onValueChange = { if (editNombre && paisElegido) onFieldChanged("nombreFarmacia", it) },
                onFocus = onFocus,
                readOnly = !editNombre || !paisElegido,
                error = state.erroresCampos["nombreFarmacia"],
                isWarning = warnNombre,
                warningMessage = if (warnNombre) "La central solicitó corregir este campo" else null,
                focusRequester = fNombre,
                keyboardType = KeyboardType.Text,
                onImeAction = { avanzarDesde("nombreFarmacia") },
                isProgrammaticScroll = isProgrammaticScroll,
                s = s, modifier = Modifier.fillMaxWidth()
            )

            val warnDueno = tieneAdvertencia("dueno")
            val editDueno = esEditable("dueno")
            RegistroTextField(
                label = "Nombre del dueño *",
                value = state.dueno,
                onValueChange = { if (editDueno && paisElegido) onFieldChanged("dueno", it) },
                onFocus = onFocus,
                readOnly = !editDueno || !paisElegido,
                error = state.erroresCampos["dueno"],
                isWarning = warnDueno,
                warningMessage = if (warnDueno) "La central solicitó corregir este campo" else null,
                focusRequester = fDueno,
                keyboardType = KeyboardType.Text,
                onImeAction = { avanzarDesde("dueno") },
                isProgrammaticScroll = isProgrammaticScroll,
                s = s, modifier = Modifier.fillMaxWidth()
            )

            val warnEmail = tieneAdvertencia("email")
            RegistroTextField(
                label = "Correo electrónico *",
                value = state.email,
                onValueChange = { if (paisElegido) onFieldChanged("email", it) },
                onFocus = onFocus,
                readOnly = esCorreccion || !paisElegido,
                error = if (esCorreccion) null else state.erroresCampos["email"],
                isWarning = warnEmail,
                warningMessage = if (warnEmail) "La central solicitó corregir este campo" else null,
                keyboardType = KeyboardType.Email,
                focusRequester = fEmail,
                onImeAction = { avanzarDesde("email") },
                isProgrammaticScroll = isProgrammaticScroll,
                s = s, modifier = Modifier.fillMaxWidth()
            )

            val warnTel = tieneAdvertencia("telefono")
            val editTel = esEditable("telefono")
            RegistroTextField(
                label = "Teléfono *",
                value = state.telefono,
                onValueChange = { if (editTel && paisElegido) onFieldChanged("telefono", it) },
                readOnly = !editTel || !paisElegido,
                error = state.erroresCampos["telefono"],
                isWarning = warnTel,
                warningMessage = if (warnTel) "La central solicitó corregir este campo" else null,
                keyboardType = KeyboardType.Phone,
                visualTransformation = PhoneNumberVisualTransformation(),
                prefixText = CatalogoPaises.prefijoTel(state.paisIso).ifBlank { null },
                onFocus = onFocus,
                focusRequester = fTel,
                onImeAction = { avanzarDesde("telefono") },
                isProgrammaticScroll = isProgrammaticScroll,
                s = s, modifier = Modifier.fillMaxWidth()
            )

            val warnRuc = tieneAdvertencia("ruc")
            val editRuc = esEditable("ruc")
            val hintDocumento = when {
                cfgPais == null -> "Elige el país para definir tu documento"
                else -> "${cfgPais.documentoNombre}: entre ${cfgPais.docMin} y ${cfgPais.docMax} ${if (cfgPais.docSoloNumeros) "dígitos" else "caracteres"}"
            }
            RegistroTextField(
                label = "${cfgPais?.documentoNombre ?: "Documento"} *",
                value = state.ruc,
                onValueChange = { if (editRuc && paisElegido) onFieldChanged("ruc", it) },
                onFocus = onFocus,
                readOnly = !editRuc || !paisElegido,
                error = state.erroresCampos["ruc"],
                isWarning = warnRuc,
                warningMessage = if (warnRuc) "La central solicitó corregir este campo" else null,
                keyboardType = if (cfgPais?.docSoloNumeros != false) KeyboardType.Number else KeyboardType.Text,
                placeholder = hintDocumento,
                focusRequester = fRuc,
                onImeAction = { avanzarDesde("ruc") },
                isProgrammaticScroll = isProgrammaticScroll,
                s = s, modifier = Modifier.fillMaxWidth()
            )

            val warnDir = tieneAdvertencia("direccion")
            val editDir = esEditable("direccion")
            FDTarjetaDireccionProfesional(
                direccion = state.direccion,
                onClick = { if (editDir && paisElegido) onMapClick("direccion") },
                habilitado = editDir && paisElegido,
                error = state.erroresCampos["direccion"],
                advertencia = if (warnDir) "La central solicitó corregir este campo" else null,
                s = s
            )
        }

        if (!esCorreccion) {
            RegistroSection(title = "SEGURIDAD DE LA CUENTA", s = s) {
                RegistroTextField(
                    label = "Contraseña *",
                    value = state.contrasena,
                    onValueChange = { if (paisElegido) onFieldChanged("contrasena", it) },
                    onFocus = onFocus,
                    readOnly = !paisElegido,
                    error = state.erroresCampos["contrasena"],
                    keyboardType = KeyboardType.Password,
                    showPasswordToggle = true,
                    focusRequester = fPass,
                    onImeAction = { avanzarDesde("contrasena") },
                    isProgrammaticScroll = isProgrammaticScroll,
                    s = s,
                    modifier = Modifier.fillMaxWidth()
                )

                ChecklistContrasena(state.contrasena, s)

                RegistroTextField(
                    label = "Confirmar contraseña *",
                    value = state.confirmarContrasena,
                    onValueChange = { if (paisElegido) onFieldChanged("confirmarContrasena", it) },
                    onFocus = onFocus,
                    readOnly = !paisElegido,
                    error = state.erroresCampos["confirmarContrasena"],
                    keyboardType = KeyboardType.Password,
                    showPasswordToggle = true,
                    imeAction = ImeAction.Done,
                    focusRequester = fPassConfirm,
                    onImeAction = { avanzarDesde("confirmarContrasena") },
                    isProgrammaticScroll = isProgrammaticScroll,
                    s = s, modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            RegistroSection(title = "ACLARACIÓN O DESCARGO PARA EL AUDITOR DE BRIXO", s = s) {
                RegistroTextField(
                    label = "Mensaje de Aclaración a BRIXO (Opcional)",
                    value = state.notaAclaratoria,
                    onValueChange = { if (paisElegido) onFieldChanged("notaAclaratoria", it) },
                    onFocus = onFocus,
                    readOnly = !paisElegido,
                    placeholder = "Explica cualquier detalle o justificación sobre los datos corregidos...",
                    keyboardType = KeyboardType.Text,
                    onImeAction = {
                        // Último campo del formulario: Enter cierra el teclado.
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    },
                    isProgrammaticScroll = isProgrammaticScroll,
                    s = s,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}


/**
 * Encabezado de sección con el aspecto de iOS.
 *
 * Sin tarjeta alrededor: en iOS un formulario son los campos grises "inset"
 * sueltos sobre el fondo gris agrupado, con un encabezado de grupo discreto
 * encima. Envolverlos en una tarjeta blanca era lo que hacía que esta
 * pantalla se viera como un formulario de Android.
 */
@Composable
fun RegistroSection(
    title: String,
    s: MedidaAdaptativa,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Título de grupo de Ajustes de iOS: mayúsculas, gris y discreto.
        Text(
            text = title.uppercase(),
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.padding(start = 4.dp)
        )
        content()
    }
}
