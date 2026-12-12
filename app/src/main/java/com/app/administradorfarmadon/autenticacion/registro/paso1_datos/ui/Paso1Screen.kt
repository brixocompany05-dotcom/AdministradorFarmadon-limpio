package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.app.administradorfarmadon.compartido.normalizarDocumento
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises

/**
 * Paso 1 del registro de farmacia: Bento Grid compacto en dos columnas
 * (identidad + acceso a la izquierda; mapa + teclado Apple a la derecha).
 */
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
    onLocationManual: (Double, Double) -> Unit = { _, _ -> },
    scrollState: ScrollState = rememberScrollState(),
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
    val fNota = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val tecladoViora = LocalVioraKeyboardController.current

    val paisElegido = state.paisIso.isNotBlank()
    val cfgPais = CatalogoPaises.porIso(state.paisIso)

    AplicarBloqueoTecladoVentana()

    var campoActivo by remember { mutableStateOf<String?>(null) }
    var paisAvisado by remember { mutableStateOf(false) }
    var abrirSelectorPais by remember { mutableStateOf(false) }
    var campoPendienteTrasPais by remember { mutableStateOf<String?>(null) }
    var correoDominioLibre by remember { mutableStateOf(false) }

    val pedirPaisParaCampo: (String) -> Unit = { campo ->
        if (!paisElegido) {
            paisAvisado = true
            campoPendienteTrasPais = campo
            abrirSelectorPais = true
        }
    }

    LaunchedEffect(state.paisIso) {
        if (state.paisIso.isNotBlank()) {
            paisAvisado = false
            val pendiente = campoPendienteTrasPais
            campoPendienteTrasPais = null
            if (pendiente != null) {
                campoActivo = pendiente
            } else if (campoActivo == null) {
                campoActivo = "nombreFarmacia"
            }
        }
    }

    LaunchedEffect(campoActivo) {
        val campo = campoActivo ?: return@LaunchedEffect
        val fr = when (campo) {
            "nombreFarmacia" -> fNombre
            "dueno" -> fDueno
            "email" -> fEmail
            "telefono" -> fTel
            "ruc" -> fRuc
            "contrasena" -> fPass
            "confirmarContrasena" -> fPassConfirm
            "notaAclaratoria" -> fNota
            else -> null
        }
        fr?.requestFocus()
    }

    val puedeEscribir: (String) -> Boolean = { campo ->
        if (!paisElegido) {
            false
        } else {
            when (campo) {
                "nombreFarmacia" -> ReglasEdicionCorreccion.esEditable(campo, esCorreccion, camposACorregir)
                "dueno" -> ReglasEdicionCorreccion.esEditable(campo, esCorreccion, camposACorregir)
                "email" -> !esCorreccion
                "telefono" -> ReglasEdicionCorreccion.esEditable(campo, esCorreccion, camposACorregir)
                "ruc" -> ReglasEdicionCorreccion.esEditable(campo, esCorreccion, camposACorregir)
                "contrasena", "confirmarContrasena", "notaAclaratoria" -> true
                else -> false
            }
        }
    }

    val tieneAdvertencia: (String) -> Boolean = { campo ->
        ReglasEdicionCorreccion.tieneAdvertencia(campo, camposACorregir)
    }

    // En corrección solo se muestra la tarjeta izquierda si alguno de sus campos
    // fue observado. Si solo se pide la dirección, se muestra únicamente el mapa
    // y la nota: cero formulario de relleno.
    val pideCampoIzquierdo = !esCorreccion ||
        puedeEscribir("nombreFarmacia") ||
        puedeEscribir("dueno") ||
        puedeEscribir("ruc") ||
        puedeEscribir("telefono")

    val focoPorCampo: Map<String, FocusRequester> = remember {
        mapOf(
            "nombreFarmacia" to fNombre,
            "dueno" to fDueno,
            "email" to fEmail,
            "telefono" to fTel,
            "ruc" to fRuc,
            "contrasena" to fPass,
            "confirmarContrasena" to fPassConfirm,
            "notaAclaratoria" to fNota
        )
    }

    val mostrarConfirmarContrasena = !esCorreccion ||
        state.contrasena.isNotEmpty() ||
        state.confirmarContrasena.isNotEmpty() ||
        state.erroresCampos.containsKey("confirmarContrasena")

    val ordenCampos = buildList {
        add("nombreFarmacia")
        add("dueno")
        add("ruc")
        if (!esCorreccion) add("email")
        add("telefono")
        if (!esCorreccion) {
            add("contrasena")
            if (mostrarConfirmarContrasena) add("confirmarContrasena")
        }
        if (esCorreccion) add("notaAclaratoria")
    }

    val avanzarDesde: (String) -> Unit = { campoActual ->
        val indice = ordenCampos.indexOf(campoActual)
        val siguiente = ordenCampos.getOrNull(indice + 1)
        if (siguiente != null) {
            campoActivo = siguiente
            focoPorCampo[siguiente]?.requestFocus()
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    val retrocederDesde: (String) -> Unit = { campoActual ->
        val indice = ordenCampos.indexOf(campoActual)
        val anterior = if (indice > 0) ordenCampos.getOrNull(indice - 1) else null
        if (anterior != null) {
            campoActivo = anterior
            focoPorCampo[anterior]?.requestFocus()
        }
    }

    LaunchedEffect(state.erroresCampos) {
        val primerError = ordenCampos.firstOrNull { !state.erroresCampos[it].isNullOrBlank() }
        if (primerError != null) {
            campoActivo = primerError
            focoPorCampo[primerError]?.requestFocus()
        }
    }

    val docLimpio = state.ruc.normalizarDocumento()
    val docValido = cfgPais != null &&
        docLimpio.length in cfgPais.docMin..cfgPais.docMax &&
        (!cfgPais.docSoloNumeros || docLimpio.all { it.isDigit() })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(top = 6.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ── Columna izquierda: Tarjeta única ajustada a su contenido ──
            Column(
                modifier = Modifier
                    .weight(1.3f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (esCorreccion && !motivoRechazo.isNullOrBlank()) {
                    AvisoExpedienteObservado(motivoRechazo, camposACorregir, s)
                }

                if (pideCampoIzquierdo) {
                BentoGrupoTarjeta {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // ── Subcolumna 1: Identidad de la farmacia ──
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                        BentoCabeceraSeccion(titulo = "IDENTIDAD DE LA FARMACIA")

                        BentoCeldaPais(
                            paisIso = state.paisIso,
                            onPaisSeleccionado = { pais ->
                                paisAvisado = false
                                onPaisSeleccionado(pais.iso, pais.monedaIso, pais.simboloMoneda)
                            },
                            habilitado = !esCorreccion,
                            error = state.erroresCampos["pais"],
                            advertencia = if (tieneAdvertencia("pais")) "Verifica el país" else null,
                            resaltadoObligatorio = paisAvisado && !paisElegido,
                            abrirSelectorExterno = abrirSelectorPais,
                            onSelectorExternoConsumido = { abrirSelectorPais = false }
                        )

                        BentoCeldaCampo(
                            label = "Nombre de la farmacia",
                            value = state.nombreFarmacia,
                            onValueChange = { if (paisElegido) onFieldChanged("nombreFarmacia", it) },
                            isActive = campoActivo == "nombreFarmacia",
                            onActivate = { campoActivo = "nombreFarmacia"; onFocus() },
                            readOnly = !puedeEscribir("nombreFarmacia"),
                            onReadOnlyTap = { pedirPaisParaCampo("nombreFarmacia") },
                            placeholder = "Ej. Botica San José",
                            error = state.erroresCampos["nombreFarmacia"],
                            warningMessage = if (tieneAdvertencia("nombreFarmacia")) "Campo observado por BRIXO" else null,
                            focusRequester = fNombre,
                            onImeAction = { avanzarDesde("nombreFarmacia") },
                            tecladoVioraId = "reg_nombreFarmacia",
                            modoTecladoViora = ModoTecladoViora.ALFANUMERICO,
                            alSiguienteTeclado = { avanzarDesde("nombreFarmacia") }
                        )

                        BentoCeldaCampo(
                            label = "Nombre del dueño",
                            value = state.dueno,
                            onValueChange = { if (paisElegido) onFieldChanged("dueno", it) },
                            isActive = campoActivo == "dueno",
                            onActivate = { campoActivo = "dueno"; onFocus() },
                            readOnly = !puedeEscribir("dueno"),
                            onReadOnlyTap = { pedirPaisParaCampo("dueno") },
                            placeholder = "Ej. Ana Lucía Torres",
                            error = state.erroresCampos["dueno"],
                            warningMessage = if (tieneAdvertencia("dueno")) "Campo observado por BRIXO" else null,
                            focusRequester = fDueno,
                            onImeAction = { avanzarDesde("dueno") },
                            tecladoVioraId = "reg_dueno",
                            modoTecladoViora = ModoTecladoViora.ALFANUMERICO,
                            alSiguienteTeclado = { avanzarDesde("dueno") }
                        )

                        BentoCeldaCampo(
                            label = cfgPais?.documentoNombre ?: "DNI / RUC",
                            value = state.ruc,
                            onValueChange = { raw ->
                                if (paisElegido) {
                                    val soloNumeros = cfgPais?.docSoloNumeros != false
                                    val maxDoc = cfgPais?.docMax ?: 20
                                    val limpio = (if (soloNumeros) raw.filter { it.isDigit() } else raw).take(maxDoc)
                                    onFieldChanged("ruc", limpio)
                                }
                            },
                            isActive = campoActivo == "ruc",
                            onActivate = { campoActivo = "ruc"; onFocus() },
                            readOnly = !puedeEscribir("ruc"),
                            onReadOnlyTap = { pedirPaisParaCampo("ruc") },
                            placeholder = if (cfgPais != null) {
                                "${cfgPais.docMin}-${cfgPais.docMax} ${if (cfgPais.docSoloNumeros) "dígitos" else "car."}"
                            } else {
                                "10456789012"
                            },
                            keyboardType = if (cfgPais?.docSoloNumeros == false) KeyboardType.Text else KeyboardType.Number,
                            error = state.erroresCampos["ruc"],
                            warningMessage = if (tieneAdvertencia("ruc")) "Campo observado por BRIXO" else null,
                            focusRequester = fRuc,
                            onImeAction = { avanzarDesde("ruc") },
                            tecladoVioraId = "reg_ruc",
                            modoTecladoViora = if (cfgPais?.docSoloNumeros == false) {
                                ModoTecladoViora.CODIGO_DOCUMENTO
                            } else {
                                ModoTecladoViora.NUMERICO_ENTERO
                            },
                            longitudMaximaTeclado = cfgPais?.docMax ?: 20,
                            alSiguienteTeclado = { avanzarDesde("ruc") },
                            inlineTrailing = if (docValido && cfgPais != null) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(EstiloApple.verde.copy(alpha = 0.2f))
                                            .border(
                                                1.dp,
                                                EstiloApple.verde.copy(alpha = 0.5f),
                                                RoundedCornerShape(6.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "✓ ${cfgPais.documentoNombre}",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = EstiloApple.verde
                                        )
                                    }
                                }
                            } else null
                        )
                    }

                    VerticalDivider(
                        thickness = 1.dp,
                        color = EstiloApple.separador.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxHeight()
                    )

                    // ── Subcolumna 2: Contacto y acceso ──
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoCabeceraSeccion(titulo = "CONTACTO Y ACCESO")

                        BentoCeldaCampo(
                            label = "Correo",
                            value = state.email,
                            onValueChange = { if (paisElegido && !esCorreccion) onFieldChanged("email", it.trim()) },
                            isActive = campoActivo == "email",
                            onActivate = { campoActivo = "email"; onFocus() },
                            readOnly = !paisElegido || esCorreccion,
                            onReadOnlyTap = { pedirPaisParaCampo("email") },
                            placeholder = "usuario@gmail.com",
                            keyboardType = KeyboardType.Email,
                            cursorAntesDeArroba = !correoDominioLibre,
                            error = state.erroresCampos["email"],
                            focusRequester = fEmail,
                            onImeAction = { avanzarDesde("email") },
                            tecladoVioraId = "reg_email",
                            modoTecladoViora = ModoTecladoViora.CREDENCIALES,
                            alSiguienteTeclado = { avanzarDesde("email") },
                            headerTrailing = if (!esCorreccion && campoActivo == "email") {
                                {
                                    BentoPildorasDominio(
                                        email = state.email,
                                        dominioLibre = correoDominioLibre,
                                        habilitado = paisElegido,
                                        onDominioSeleccionado = { dominio ->
                                            if (!paisElegido) {
                                                paisAvisado = true
                                            } else {
                                                campoActivo = "email"
                                                val usuarioBase = state.email.substringBefore("@").trim()
                                                if (dominio == "Otro") {
                                                    correoDominioLibre = true
                                                    onFieldChanged(
                                                        "email",
                                                        if (usuarioBase.isNotEmpty()) "$usuarioBase@" else "@"
                                                    )
                                                } else {
                                                    correoDominioLibre = false
                                                    onFieldChanged("email", usuarioBase + dominio)
                                                }
                                                fEmail.requestFocus()
                                            }
                                        }
                                    )
                                }
                            } else null
                        )

                        BentoCeldaCampo(
                            label = "Teléfono",
                            value = state.telefono,
                            onValueChange = { raw ->
                                if (paisElegido) onFieldChanged("telefono", raw.filter { it.isDigit() }.take(15))
                            },
                            isActive = campoActivo == "telefono",
                            onActivate = { campoActivo = "telefono"; onFocus() },
                            readOnly = !puedeEscribir("telefono"),
                            onReadOnlyTap = { pedirPaisParaCampo("telefono") },
                            prefixText = cfgPais?.prefijoTel,
                            placeholder = "999 888 777",
                            keyboardType = KeyboardType.Number,
                            error = state.erroresCampos["telefono"],
                            warningMessage = if (tieneAdvertencia("telefono")) "Observado" else null,
                            focusRequester = fTel,
                            onImeAction = { avanzarDesde("telefono") },
                            tecladoVioraId = "reg_telefono",
                            modoTecladoViora = ModoTecladoViora.NUMERICO_ENTERO,
                            longitudMaximaTeclado = 15,
                            alSiguienteTeclado = { avanzarDesde("telefono") }
                        )

                        if (!esCorreccion) {
                        BentoCeldaCampo(
                            label = "Contraseña",
                            value = state.contrasena,
                            onValueChange = { if (paisElegido) onFieldChanged("contrasena", it) },
                            isActive = campoActivo == "contrasena",
                            onActivate = { campoActivo = "contrasena"; onFocus() },
                            readOnly = !paisElegido,
                            onReadOnlyTap = { pedirPaisParaCampo("contrasena") },
                            placeholder = "Mín. 8 caracteres",
                            keyboardType = KeyboardType.Password,
                            showPasswordToggle = true,
                            error = state.erroresCampos["contrasena"],
                            focusRequester = fPass,
                            onImeAction = { avanzarDesde("contrasena") },
                            tecladoVioraId = "reg_contrasena",
                            modoTecladoViora = ModoTecladoViora.ALFANUMERICO,
                            alSiguienteTeclado = if (mostrarConfirmarContrasena || esCorreccion) {
                                { avanzarDesde("contrasena") }
                            } else null,
                            alListoTeclado = if (!mostrarConfirmarContrasena && !esCorreccion) {
                                { focusManager.clearFocus(force = true) }
                            } else null
                        )

                        if (mostrarConfirmarContrasena) {
                            BentoCeldaCampo(
                                label = "Repetir contraseña",
                                value = state.confirmarContrasena,
                                onValueChange = { if (paisElegido) onFieldChanged("confirmarContrasena", it) },
                                isActive = campoActivo == "confirmarContrasena",
                                onActivate = { campoActivo = "confirmarContrasena"; onFocus() },
                                readOnly = !paisElegido,
                                onReadOnlyTap = { pedirPaisParaCampo("confirmarContrasena") },
                                placeholder = "Repite tu contraseña",
                                keyboardType = KeyboardType.Password,
                                showPasswordToggle = true,
                                imeAction = ImeAction.Done,
                                error = state.erroresCampos["confirmarContrasena"],
                                focusRequester = fPassConfirm,
                                headerTrailing = if (state.contrasena.isNotEmpty() && state.confirmarContrasena.isNotEmpty()) {
                                    {
                                        val coinciden = state.contrasena == state.confirmarContrasena
                                        val colorEstado = if (coinciden) EstiloApple.verde else EstiloApple.ambar
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colorEstado.copy(alpha = 0.16f))
                                                .border(1.dp, colorEstado.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (coinciden) "✓ Coinciden" else "No coincide",
                                                style = EstiloApple.cuerpoPequeno.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = colorEstado
                                            )
                                        }
                                    }
                                } else null,
                                onImeAction = {
                                    tecladoViora?.cerrar()
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                    onNextStep()
                                },
                                tecladoVioraId = "reg_confirmarContrasena",
                                modoTecladoViora = ModoTecladoViora.ALFANUMERICO,
                                alSiguienteTeclado = if (esCorreccion) {
                                    { avanzarDesde("confirmarContrasena") }
                                } else null,
                                alListoTeclado = if (!esCorreccion) {
                                    {
                                        tecladoViora?.cerrar()
                                        focusManager.clearFocus(force = true)
                                        onNextStep()
                                    }
                                } else null
                            )
                        }

                        if (!esCorreccion || state.contrasena.isNotEmpty()) {
                            BentoChecklistContrasenaCompacto(state.contrasena)
                        }
                        }
                    }
                }
            }

                }
            if (esCorreccion) {
                BentoGrupoTarjeta {
                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                        BentoCeldaCampo(
                            label = "Mensaje de aclaración a BRIXO (Opcional)",
                            value = state.notaAclaratoria,
                            onValueChange = { if (paisElegido) onFieldChanged("notaAclaratoria", it) },
                            isActive = campoActivo == "notaAclaratoria",
                            onActivate = { campoActivo = "notaAclaratoria"; onFocus() },
                            readOnly = !paisElegido,
                            onReadOnlyTap = { pedirPaisParaCampo("contrasena") },
                            placeholder = "Explica cualquier detalle sobre los datos corregidos...",
                            imeAction = ImeAction.Done,
                            focusRequester = fNota,
                            onImeAction = {
                                tecladoViora?.cerrar()
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                onNextStep()
                            },
                            tecladoVioraId = "reg_notaAclaratoria",
                            modoTecladoViora = ModoTecladoViora.ALFANUMERICO,
                            alListoTeclado = {
                                tecladoViora?.cerrar()
                                focusManager.clearFocus(force = true)
                                onNextStep()
                            }
                        )
                    }
                }
            }
        }

        // ── Columna derecha: Mapa de confirmación con el mismo alto que el formulario ──
        Column(
            modifier = Modifier
                .weight(0.95f)
                .widthIn(min = 340.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiniMapaConfirmacion(
                lat = state.latitud ?: -12.0464,
                lng = state.longitud ?: -77.0428,
                direccion = state.direccion,
                onLocationManual = onLocationManual,
                error = state.erroresCampos["direccion"],
                expandirMapa = true,
                onEditarClick = { onMapClick("direccion") },
                modifier = Modifier.weight(1f)
            )
        }
        }
    }
}

/**
 * Encabezado de sección Apple reutilizable (usado también en el Paso 2).
 */
@Composable
fun RegistroSection(
    title: String,
    s: MedidaAdaptativa,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = title.uppercase(),
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.padding(start = 4.dp)
        )
        content()
    }
}
