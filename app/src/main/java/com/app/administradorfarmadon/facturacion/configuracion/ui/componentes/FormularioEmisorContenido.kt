package com.app.administradorfarmadon.facturacion.configuracion.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigUiState
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaDosCamposApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.ExternalLink
import compose.icons.feathericons.Eye
import compose.icons.feathericons.EyeOff
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Headphones
import compose.icons.feathericons.Key
import compose.icons.feathericons.Lock
import compose.icons.feathericons.MapPin
import compose.icons.feathericons.Search
import compose.icons.feathericons.Shield

/**
 * Formulario de configuración del emisor fiscal en formato plano de una sola capa (2026+).
 *
 * Elimina cajas anidadas dentro de la tarjeta principal, separando los 4 bloques
 * mediante aire y divisores finos de `0.5.dp`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormularioEmisorContenido(
    state: FacturacionConfigUiState,
    viewModel: FacturacionConfigViewModel,
    onSolicitarAyudaBrixo: (() -> Unit)? = null
) {
    var mostrarToken by remember { mutableStateOf(false) }
    var mostrarGuiaRapida by remember(state.estaCompleta) { mutableStateOf(!state.estaCompleta) }
    val uriHandler = LocalUriHandler.current
    val focusManager = LocalFocusManager.current
    val controllerViora = LocalVioraKeyboardController.current
    val focusRuc = remember { FocusRequester() }
    val focusRazon = remember { FocusRequester() }
    val focusDireccion = remember { FocusRequester() }
    val focusPersonaId = remember { FocusRequester() }
    val focusToken = remember { FocusRequester() }
    val rucValido = state.formRuc.trim().length == 11 && state.formRuc.trim().all { it.isDigit() }
    val credencialesCargadas = state.formPersonaId.isNotBlank() && state.formPersonaToken.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. IDENTIDAD TRIBUTARIA
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CabeceraBloqueEmisor(
                titulo = "Identidad tributaria",
                insignia = if (rucValido) "RUC 11 dígitos válido" else "Contribuyente único",
                colorPunto = if (rucValido) EstiloApple.verde else null
            )

            FilaDosCamposApple(
                primero = { modificador ->
                    FDCampoEntradaSerio(
                        valor = state.formRuc,
                        onValorCambio = { viewModel.onFieldChanged("ruc", it) },
                        etiqueta = "RUC (11 dígitos)",
                        placeholder = "20XXXXXXXXX",
                        iconoInicio = FeatherIcons.Shield,
                        iconoFin = {
                            val rucListo = rucValido && state.puedeEditar
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (rucListo) EstiloApple.acento.copy(alpha = 0.14f)
                                        else EstiloApple.fondoPista
                                    )
                                    .toqueApple(
                                        enabled = rucListo && !state.consultandoSunatRuc,
                                        onClick = { viewModel.consultarRucEnSunat(soloCompletarVacios = false) }
                                    )
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                if (state.consultandoSunatRuc) {
                                    CargaApple(size = 12.dp, strokeWidth = 1.8.dp, color = EstiloApple.acento)
                                } else {
                                    Icon(
                                        imageVector = FeatherIcons.Search,
                                        contentDescription = "Completar desde SUNAT",
                                        tint = if (rucListo) EstiloApple.acento else EstiloApple.textoMuted,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = if (state.consultandoSunatRuc) "Buscando" else "SUNAT",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (rucListo) EstiloApple.acento else EstiloApple.textoMuted
                                    )
                                )
                            }
                        },
                        esError = state.formErrores.containsKey("ruc"),
                        textoError = state.formErrores["ruc"],
                        textoAyuda = state.infoConsultaRuc,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        focusRequester = focusRuc,
                        alSiguiente = { runCatching { focusRazon.requestFocus() } },
                        habilitado = state.puedeEditar,
                        modifier = modificador
                    )
                },
                segundo = { modificador ->
                    FDCampoEntradaSerio(
                        valor = state.formRazonSocial,
                        onValorCambio = { viewModel.onFieldChanged("razonSocial", it) },
                        etiqueta = "Razón social fiscal",
                        placeholder = "Razón social registrada ante SUNAT",
                        iconoInicio = FeatherIcons.FileText,
                        esError = state.formErrores.containsKey("razonSocial"),
                        textoError = state.formErrores["razonSocial"],
                        focusRequester = focusRazon,
                        accionTeclado = ImeAction.Next,
                        alSiguiente = { runCatching { focusDireccion.requestFocus() } },
                        mostrarLimpiar = true,
                        habilitado = state.puedeEditar,
                        modifier = modificador
                    )
                }
            )

            FDCampoEntradaSerio(
                valor = state.formDireccionFiscal,
                onValorCambio = { viewModel.onFieldChanged("direccionFiscal", it) },
                etiqueta = "Dirección fiscal principal",
                placeholder = "Domicilio tributario completo",
                iconoInicio = FeatherIcons.MapPin,
                esError = state.formErrores.containsKey("direccionFiscal"),
                textoError = state.formErrores["direccionFiscal"],
                focusRequester = focusDireccion,
                accionTeclado = ImeAction.Next,
                alSiguiente = { runCatching { focusPersonaId.requestFocus() } },
                mostrarLimpiar = true,
                habilitado = state.puedeEditar,
                modifier = Modifier.fillMaxWidth()
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))

        // 2. CREDENCIALES APISUNAT
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CabeceraBloqueEmisor(
                titulo = "Credenciales APISUNAT",
                insignia = if (credencialesCargadas) "Credenciales cargadas" else "Requeridas",
                colorPunto = if (credencialesCargadas) EstiloApple.verde else EstiloApple.ambar
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (mostrarGuiaRapida) "Cómo obtener estas claves en 3 pasos" else "Pasos para conectar APISUNAT",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario
                    )
                )
                Text(
                    text = if (mostrarGuiaRapida) "Ocultar" else "Ver pasos",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.acento
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .toqueApple { mostrarGuiaRapida = !mostrarGuiaRapida }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            if (mostrarGuiaRapida) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(EstiloApple.fondoSubbloque)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PasoApisunatCompacto("1", "En SUNAT en Línea: crea tu Usuario Secundario SOL y tu CDT (Certificado Digital gratuito).")
                    PasoApisunatCompacto("2", "En apisunat.com: inicia sesión, vincula tu RUC + CDT + Usuario SOL y copia tu Persona ID y Token.")
                    PasoApisunatCompacto("3", "Pega ambos valores aquí abajo y pulsa «Guardar y verificar conexión».")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(EstiloApple.acento.copy(alpha = 0.14f))
                                .toqueApple {
                                    runCatching { uriHandler.openUri("https://apisunat.com") }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.ExternalLink,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Abrir apisunat.com",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.acento
                                )
                            )
                        }

                        if (onSolicitarAyudaBrixo != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoTarjeta)
                                    .toqueApple(onClick = onSolicitarAyudaBrixo)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Headphones,
                                    contentDescription = null,
                                    tint = EstiloApple.textoSecundario,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Pedir activación a Soporte",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = EstiloApple.textoTitulo
                                    )
                                )
                            }
                        }
                    }
                }
            }

            FilaDosCamposApple(
                primero = { modificador ->
                    FDCampoEntradaSerio(
                        valor = state.formPersonaId,
                        onValorCambio = { viewModel.onFieldChanged("personaId", it) },
                        etiqueta = "Persona ID",
                        placeholder = "Identificador APISUNAT",
                        iconoInicio = FeatherIcons.Key,
                        esError = state.formErrores.containsKey("personaId"),
                        textoError = state.formErrores["personaId"],
                        focusRequester = focusPersonaId,
                        accionTeclado = ImeAction.Next,
                        alSiguiente = { runCatching { focusToken.requestFocus() } },
                        mostrarLimpiar = true,
                        habilitado = state.puedeEditar,
                        modifier = modificador
                    )
                },
                segundo = { modificador ->
                    FDCampoEntradaSerio(
                        valor = state.formPersonaToken,
                        onValorCambio = { viewModel.onFieldChanged("personaToken", it) },
                        etiqueta = "Persona Token",
                        placeholder = "Token confidencial",
                        iconoInicio = FeatherIcons.Lock,
                        iconoFin = {
                            IconButton(onClick = { mostrarToken = !mostrarToken }) {
                                Icon(
                                    imageVector = if (mostrarToken) FeatherIcons.EyeOff else FeatherIcons.Eye,
                                    contentDescription = if (mostrarToken) "Ocultar token" else "Ver token",
                                    tint = EstiloApple.textoSecundario,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        },
                        visualTransformation = if (mostrarToken) VisualTransformation.None else PasswordVisualTransformation(),
                        esError = state.formErrores.containsKey("personaToken"),
                        textoError = state.formErrores["personaToken"],
                        focusRequester = focusToken,
                        accionTeclado = ImeAction.Done,
                        alListo = {
                            controllerViora?.cerrar()
                            focusManager.clearFocus(force = true)
                        },
                        habilitado = state.puedeEditar,
                        modifier = modificador
                    )
                }
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))

        // 3. ENTORNO DE EMISIÓN
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val esProduccion = state.formModo == EmisorFiscal.MODO_PRODUCCION
            CabeceraBloqueEmisor(
                titulo = "Entorno de operación SUNAT",
                insignia = if (esProduccion) "Producción real" else "Sandbox pruebas",
                colorPunto = if (esProduccion) EstiloApple.verde else EstiloApple.ambar
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EstiloApple.fondoPista)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EntornoSegmentoPill(
                    titulo = "Desarrollo / Pruebas",
                    subtitulo = "Simulación sin validez SUNAT",
                    activo = !esProduccion,
                    colorActivo = EstiloApple.ambar,
                    habilitado = state.puedeEditar,
                    onClick = { viewModel.onModoChanged(EmisorFiscal.MODO_DESARROLLO) },
                    modifier = Modifier.weight(1f)
                )
                EntornoSegmentoPill(
                    titulo = "Producción SUNAT",
                    subtitulo = "Emisión oficial tributaria",
                    activo = esProduccion,
                    colorActivo = EstiloApple.verde,
                    habilitado = state.puedeEditar,
                    onClick = { viewModel.onModoChanged(EmisorFiscal.MODO_PRODUCCION) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))

        // 4. SERIES FISCALES EXCLUSIVAS DE ESTA SEDE (R1)
        val sedesVisibles = remember(state.sedes, state.sucursalActivaId) {
            state.sedes.filter { it.id == state.sucursalActivaId }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CabeceraBloqueEmisor(
                titulo = "Series fiscales de esta sede",
                insignia = state.sucursalActivaNombre.ifBlank { "Sede activa" },
                colorPunto = EstiloApple.acento
            )

            if (sedesVisibles.isEmpty()) {
                Text(
                    text = "Sincronizando las series tributarias asignadas a ${state.sucursalActivaNombre}…",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sedesVisibles.forEach { sede ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(EstiloApple.fondoSubbloque)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sede.nombre.ifBlank { "Sucursal" },
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EstiloApple.textoTitulo
                                    )
                                )
                                if (sede.esPrincipal) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(EstiloApple.acento)
                                        )
                                        Text(
                                            text = "Sede principal",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 12.sp,
                                                color = EstiloApple.textoSecundario
                                            )
                                        )
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChipSerie("Boleta", sede.serieBoleta.ifBlank { "B001" })
                                ChipSerie("Factura", sede.serieFactura.ifBlank { "F001" })
                                ChipSerie("NC Boleta", sede.serieNotaCreditoBoleta.ifBlank { "BC01" })
                                ChipSerie("NC Factura", sede.serieNotaCreditoFactura.ifBlank { "FC01" })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CabeceraBloqueEmisor(
    titulo: String,
    insignia: String,
    colorPunto: Color?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = titulo.uppercase(),
            style = EstiloApple.tituloGrupo.copy(
                fontSize = 11.sp,
                letterSpacing = 0.5.sp,
                color = EstiloApple.textoMuted
            )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (colorPunto != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
            }
            Text(
                text = insignia,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoSecundario
                )
            )
        }
    }
}

@Composable
private fun EntornoSegmentoPill(
    titulo: String,
    subtitulo: String,
    activo: Boolean,
    colorActivo: Color,
    habilitado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
        shadowElevation = if (activo) 1.5.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = habilitado, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (activo) colorActivo else EstiloApple.textoMuted.copy(alpha = 0.35f))
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario
                    )
                )
                Text(
                    text = subtitulo,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 11.sp,
                        color = EstiloApple.textoMuted
                    )
                )
            }
        }
    }
}

@Composable
private fun ChipSerie(etiqueta: String, valor: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(EstiloApple.fondoTarjeta)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 11.5.sp,
                color = EstiloApple.textoSecundario
            )
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                color = EstiloApple.textoTitulo
            )
        )
    }
}

@Composable
private fun PasoApisunatCompacto(numero: String, texto: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = numero,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.textoTitulo
                )
            )
        }
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = EstiloApple.textoSecundario
            )
        )
    }
}
