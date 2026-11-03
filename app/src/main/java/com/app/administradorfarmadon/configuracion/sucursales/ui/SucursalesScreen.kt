package com.app.administradorfarmadon.configuracion.sucursales.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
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
    val densitySuc = LocalDensity.current
    val isKeyboardVisibleSuc = WindowInsets.ime.getBottom(densitySuc) > 0

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleSuc -> {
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
            .imePadding()
            .background(EstiloApple.fondoAgrupado)
    ) {
        val isWide = maxWidth >= 880.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 1. CABECERA ──
            BarraSuperiorSucursales(
                sedesActivas = state.sedesActivas,
                maxSucursales = state.maxSucursales,
                limiteNoConfigurado = state.limiteNoConfigurado,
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

            // ── 3. FILTRO POR ESTADO ──
            SegmentoAppleControl(
                segmentos = listOf(
                    SegmentoApple(
                        clave = "TODAS",
                        etiqueta = "Todas",
                        conteo = state.sucursales.size
                    ),
                    SegmentoApple(
                        clave = "OPERANDO",
                        etiqueta = "Operando",
                        conteo = state.sucursales.count { it.activa }
                    ),
                    SegmentoApple(
                        clave = "MANTENIMIENTO",
                        etiqueta = "Mantenimiento",
                        conteo = state.sucursales.count { !it.activa }
                    )
                ),
                seleccionado = state.filtroEstado,
                onSeleccion = { viewModel.setFiltroEstado(it) },
                modifier = Modifier.fillMaxWidth()
            )

            // ── 4. PANELES DE TRABAJO ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Directorio de Sedes (35% del ancho)
                    SucursalesDirectorioPanel(
                        state = state,
                        onSeleccionarSucursal = viewModel::solicitarSeleccionarSucursal,
                        onIniciarNuevaSucursal = viewModel::solicitarIniciarNuevaSucursal,
                        listState = listState,
                        isWide = true,
                        s = s,
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                    )

                    // Expediente de la Sede (65% del ancho)
                    Box(modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight()) {
                        if (panelAbierto) {
                            SucursalFormularioPanel(
                                state = state,
                                onFieldChanged = viewModel::onFieldChanged,
                                onActivaChanged = viewModel::onActivaChanged,
                                onPagoSeleccionadoChanged = viewModel::onPagoSeleccionadoChanged,
                                onOpenMapPicker = { mostrarSelectorMapa = true },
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
                            onOpenMapPicker = { mostrarSelectorMapa = true },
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
 * @param sedesActivas Cuántas sedes están operando.
 * @param maxSucursales Cupo máximo del plan.
 * @param limiteNoConfigurado true si BRIXO no configuró el tope.
 * @param onVolver Aviso al volver.
 */
@Composable
private fun BarraSuperiorSucursales(
    sedesActivas: Int,
    maxSucursales: Int,
    limiteNoConfigurado: Boolean,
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
                .background(EstiloApple.fondoPista)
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
                text = "Sedes y Sucursales",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Administración de locales, direcciones físicas y series de facturación",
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
                text = "$sedesActivas de ${if (limiteNoConfigurado) "∞" else maxSucursales} sedes",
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
 * Tarjeta blanca de iOS (negra carbón en modo oscuro) con borde de pelo:
 * el contenedor donde vive cada panel de trabajo.
 */
@Composable
private fun TarjetaApple(contenido: @Composable () -> Unit) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier
            .fillMaxSize()
            .border(
                width = 0.5.dp,
                color = FDColors.Border,
                shape = RoundedCornerShape(EstiloApple.radioTarjeta)
            )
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
