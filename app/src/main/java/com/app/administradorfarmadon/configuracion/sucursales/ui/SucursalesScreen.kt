package com.app.administradorfarmadon.configuracion.sucursales.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Storefront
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui.AddressPickerDialog
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesViewModel
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.ConfettiAnimation
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.DialogoDescartarCambios
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.DialogoEliminarSedePasos
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.DialogoEmisorFiscalIncompleto
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.DialogoLimitePlan
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.EmptyDetailPlaceholder
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.SucursalesDirectorioPanel
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.SucursalFormularioPanel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl

/**
 * PANTALLA DE GESTIÓN DE SEDES Y SUCURSALES con el aspecto de iOS / iPadOS.
 *
 * Fondo gris agrupado (negro puro en modo oscuro, estilo AMOLED), cabecera
 * con título grande, control segmentado para filtrar por estado y dos
 * paneles: a la izquierda el directorio de sedes y a la derecha el expediente
 * de la sede elegida.
 *
 * En tablet horizontal y escritorio el reparto es 35% / 65%; en teléfono los
 * paneles se apilan y la lista ocupa toda la pantalla.
 */
@Composable
fun SucursalesScreen(
    viewModel: SucursalesViewModel,
    onVolver: () -> Unit,
    onIrAConfiguracionFiscal: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = recordarMedidaAdaptativa()
    val context = LocalContext.current
    val panelAbierto = state.esModoCreacion || state.sucursalSeleccionada != null
    val listState = rememberLazyListState()

    var mostrarSelectorMapa by remember { mutableStateOf(false) }
    var dispararConfeti by remember { mutableStateOf(false) }
    var avisoExito by remember { mutableStateOf<String?>(null) }

    val mensajeExito = state.mensajeExito
    LaunchedEffect(mensajeExito) {
        if (!mensajeExito.isNullOrBlank()) {
            if (mensajeExito.contains("Sede registrada", ignoreCase = true) ||
                mensajeExito.contains("exitosamente", ignoreCase = true)
            ) {
                dispararConfeti = true
            }
            avisoExito = mensajeExito
            viewModel.limpiarMensajes()
        }
    }

    val focusManagerSuc = LocalFocusManager.current
    val keyboardControllerSuc = LocalSoftwareKeyboardController.current
    val controllerVioraSuc = LocalVioraKeyboardController.current
    val densitySuc = LocalDensity.current
    val isKeyboardVisibleSuc = (controllerVioraSuc?.visible == true) || WindowInsets.ime.getBottom(densitySuc) > 0
    val abrirSelectorMapa = {
        controllerVioraSuc?.cerrar()
        focusManagerSuc.clearFocus(force = true)
        mostrarSelectorMapa = true
    }

    // Al cambiar de sede o avanzar de paso, cerrar Viora para no heredar foco del expediente anterior.
    LaunchedEffect(state.sucursalSeleccionada?.id, state.esModoCreacion, state.pasoActual) {
        controllerVioraSuc?.cerrar()
        focusManagerSuc.clearFocus(force = true)
    }

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleSuc -> {
                controllerVioraSuc?.cerrar()
                keyboardControllerSuc?.hide()
                focusManagerSuc.clearFocus(force = true)
            }
            mostrarSelectorMapa -> mostrarSelectorMapa = false
            state.mostrarDialogoDescartar -> viewModel.seguirEditando()
            state.mostrarDialogoEliminar || state.mostrarDialogoLimite || state.mostrarDialogoEmisorIncompleto -> viewModel.cerrarDialogos()
            panelAbierto -> viewModel.solicitarCerrarPanel()
            else -> viewModel.solicitarVolver(onVolver)
        }
    }

    // ── Diálogos de alerta y confirmación ──
    if (state.mostrarDialogoEmisorIncompleto) {
        DialogoEmisorFiscalIncompleto(
            onIrAConfiguracionFiscal = {
                viewModel.cerrarDialogoEmisorIncompleto()
                onIrAConfiguracionFiscal()
            },
            onDismiss = { viewModel.cerrarDialogoEmisorIncompleto() }
        )
    }

    if (state.mostrarDialogoLimite) {
        DialogoLimitePlan(state.planNombre, state.maxSucursales) { viewModel.cerrarDialogos() }
    }

    if (state.mostrarDialogoEliminar && state.sucursalSeleccionada != null) {
        DialogoEliminarSedePasos(
            nombreSucursal = state.sucursalSeleccionada!!.nombre,
            colaboradores = state.colaboradoresAsignados,
            sedesDisponibles = state.sucursales.filter { it.id != state.sucursalSeleccionada!!.id && it.activa },
            pasoActual = state.pasoEliminarSede,
            opcionMacro = state.opcionMacroEliminarPersonal,
            subOpcionReubicar = state.subOpcionReubicar,
            sedeDestinoTodosId = state.sedeDestinoTodosId,
            mapaDestinoIndividual = state.mapaDestinoIndividual,
            planPermiteMultiSede = state.planPermiteMultiSede,
            onSeleccionarOpcionMacro = viewModel::seleccionarOpcionMacroEliminarPersonal,
            onSetSubOpcionReubicar = viewModel::setSubOpcionReubicar,
            onSetSedeDestinoTodos = viewModel::setSedeDestinoTodos,
            onSetSedeDestinoIndividual = viewModel::setSedeDestinoIndividual,
            onVolverPaso = viewModel::volverPasoEliminarSede,
            onConfirmarEliminar = viewModel::confirmarEliminar,
            onDismiss = viewModel::cerrarDialogos
        )
    }

    if (state.mostrarDialogoDescartar) {
        DialogoDescartarCambios({ viewModel.confirmarDescartar() }) { viewModel.seguirEditando() }
    }

    if (mostrarSelectorMapa) {
        AddressPickerDialog(
            onDismiss = { mostrarSelectorMapa = false },
            onAddressSelected = { address, lat, lng ->
                viewModel.onAddressSelected(address, lat, lng)
                mostrarSelectorMapa = false
            }
        )
    }

    // ── Pantalla de acceso restringido ──
    if (state.accesoRestringido) {
        PantallaAccesoRestringidoSucursales(
            mensaje = state.mensajeError
                ?: "Solo la sede principal puede gestionar el alta y baja de sucursales."
        )
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .despejarTecladoViora()
            .background(EstiloApple.fondoAgrupado),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 820.dp
        val factorDirectorio = 0.36f
        val factorExpediente = 0.64f

        Column(
            modifier = Modifier
                .widthIn(max = 1080.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ── 1. CABECERA ──
            BarraSuperiorSucursales(
                sedesOcupadas = state.sedesOcupadas,
                maxSucursales = state.maxSucursales,
                limiteNoConfigurado = state.limiteNoConfigurado,
                planPermiteMultiSede = state.planPermiteMultiSede,
                onVolver = {
                    if (panelAbierto) viewModel.solicitarCerrarPanel() else viewModel.solicitarVolver(onVolver)
                }
            )

            // ── 2. AVISO DE ÉXITO ──
            AnimatedVisibility(
                visible = avisoExito != null,
                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                    expandVertically(tween(180, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
            ) {
                AvisoApple(
                    icono = Icons.Default.Storefront,
                    colorIcono = EstiloApple.verde,
                    titulo = avisoExito.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    accionCerrar = { avisoExito = null }
                )
            }

            // ── 3. FILTRO POR ESTADO como texto (solo útil cuando el plan permite varias sedes o existen varias) ──
            if (state.planPermiteMultiSede || state.sucursales.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ElementoFiltroSucursales(
                        etiqueta = "Todas",
                        conteo = state.sucursales.size,
                        activo = state.filtroEstado == "TODAS",
                        onClick = { viewModel.setFiltroEstado("TODAS") }
                    )
                    ElementoFiltroSucursales(
                        etiqueta = "Operando",
                        conteo = state.sucursales.count { it.activa },
                        activo = state.filtroEstado == "OPERANDO",
                        onClick = { viewModel.setFiltroEstado("OPERANDO") }
                    )
                    ElementoFiltroSucursales(
                        etiqueta = "Mantenimiento",
                        conteo = state.sucursales.count { !it.activa },
                        activo = state.filtroEstado == "MANTENIMIENTO",
                        onClick = { viewModel.setFiltroEstado("MANTENIMIENTO") }
                    )
                }
            }

            // ── 4. PANELES DE TRABAJO ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Directorio de Sedes (36% del ancho, abraza la lista sin vacío inferior)
                    SucursalesDirectorioPanel(
                        state = state,
                        onSeleccionarSucursal = viewModel::solicitarSeleccionarSucursal,
                        onIniciarNuevaSucursal = viewModel::solicitarIniciarNuevaSucursal,
                        listState = listState,
                        isWide = true,
                        s = s,
                        modifier = Modifier.weight(factorDirectorio)
                    )

                    // Expediente de la Sede (64% del ancho)
                    Box(modifier = Modifier.weight(factorExpediente)) {
                        if (panelAbierto) {
                            SucursalFormularioPanel(
                                state = state,
                                onFieldChanged = viewModel::onFieldChanged,
                                onActivaChanged = viewModel::onActivaChanged,
                                onPagoSeleccionadoChanged = viewModel::onPagoSeleccionadoChanged,
                                onOpenMapPicker = abrirSelectorMapa,
                                onSiguientePaso = viewModel::avanzarPasoCreacion,
                                onPasoAnterior = viewModel::retrocederPasoCreacion,
                                onGuardar = viewModel::guardarSucursal,
                                onSolicitarEliminar = viewModel::solicitarEliminar,
                                onCerrarPanel = viewModel::solicitarCerrarPanel,
                                s = s,
                                onAddressSelected = viewModel::onAddressSelected
                            )
                        } else {
                            TarjetaApple {
                                EmptyDetailPlaceholder()
                            }
                        }
                    }
                }
            } else {
                // Layout vertical para pantallas estrechas
                Box(modifier = Modifier.fillMaxSize()) {
                    if (panelAbierto) {
                        SucursalFormularioPanel(
                            state = state,
                            onFieldChanged = viewModel::onFieldChanged,
                            onActivaChanged = viewModel::onActivaChanged,
                            onPagoSeleccionadoChanged = viewModel::onPagoSeleccionadoChanged,
                            onOpenMapPicker = abrirSelectorMapa,
                            onSiguientePaso = viewModel::avanzarPasoCreacion,
                            onPasoAnterior = viewModel::retrocederPasoCreacion,
                            onGuardar = viewModel::guardarSucursal,
                            onSolicitarEliminar = viewModel::solicitarEliminar,
                            onCerrarPanel = viewModel::solicitarCerrarPanel,
                            s = s,
                            onAddressSelected = viewModel::onAddressSelected
                        )
                    } else {
                        SucursalesDirectorioPanel(
                            state = state,
                            onSeleccionarSucursal = viewModel::solicitarSeleccionarSucursal,
                            onIniciarNuevaSucursal = viewModel::solicitarIniciarNuevaSucursal,
                            listState = listState,
                            isWide = false,
                            s = s,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        ConfettiAnimation(
            mostrar = dispararConfeti,
            onTerminado = { dispararConfeti = false },
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Barra superior de iOS: botón de volver circular, título grande con su línea
 * de apoyo y, a la derecha, la cuenta real de sedes del plan.
 *
 * @param sedesOcupadas Cuántas sedes existen y ocupan cupo (incluye mantenimiento).
 * @param maxSucursales Cupo máximo del plan.
 * @param limiteNoConfigurado true si BRIXO no configuró el tope.
 * @param onVolver Aviso al volver.
 */
@Composable
private fun BarraSuperiorSucursales(
    sedesOcupadas: Int,
    maxSucursales: Int,
    limiteNoConfigurado: Boolean,
    planPermiteMultiSede: Boolean,
    onVolver: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoTarjeta)
                .clickable { onVolver() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (planPermiteMultiSede) "Sedes y Sucursales" else "Mi sede",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (planPermiteMultiSede) {
                    "Administración de locales, direcciones físicas y series de facturación"
                } else {
                    "Dirección física y series de facturación de tu local"
                },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(EstiloApple.fondoPista)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Storefront,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (!planPermiteMultiSede && !limiteNoConfigurado && maxSucursales <= 1) {
                    if (sedesOcupadas == 1) "1 sede activa" else "$sedesOcupadas sede"
                } else {
                    "$sedesOcupadas de ${if (limiteNoConfigurado) "∞" else maxSucursales} sedes"
                },
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
        }
    }
}

/**
 * Filtro de sedes como texto tranquilo (R31): el activo va en tinta de
 * título con conteo en acento, el resto en gris; sin riel gris pesado.
 *
 * @param etiqueta Nombre corto del filtro.
 * @param conteo Cuántas sedes lo cumplen.
 * @param activo true si filtra ahora.
 * @param onClick Aviso al tocar.
 */
@Composable
private fun ElementoFiltroSucursales(
    etiqueta: String,
    conteo: Int,
    activo: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 13.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                color = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario
            ),
            maxLines = 1
        )
        if (conteo > 0) {
            Text(
                text = conteo.toString(),
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (activo) EstiloApple.acento else EstiloApple.textoSecundario.copy(alpha = 0.75f)
                )
            )
        }
    }
}

/**
 * Tarjeta blanca de iOS (negra carbón en modo oscuro) con borde de pelo:
 * el contenedor donde vive cada panel de trabajo.
 */
@Composable
private fun TarjetaApple(contenido: @Composable () -> Unit) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        contenido()
    }
}

/**
 * Pantalla de acceso restringido con el aspecto de iOS: una tarjeta centrada
 * que dice la causa real sin culpar a la persona.
 */
@Composable
private fun PantallaAccesoRestringidoSucursales(mensaje: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            border = androidx.compose.foundation.BorderStroke(0.5.dp, FDColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconoAjusteApple(
                    icono = Icons.Default.Storefront,
                    color = EstiloApple.ambar,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Acceso restringido",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = mensaje,
                    style = EstiloApple.auxiliar.copy(fontSize = 14.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}
