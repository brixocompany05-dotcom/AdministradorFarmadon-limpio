package com.app.administradorfarmadon.configuracion.pos.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.BannerMensaje
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.CategoriaReglaPos
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.DialogoAplicarTodasSedes
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.HeaderPosConfig
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.PanelEstadoYGuardado
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.RielSeccionesPosVertical
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionCajaYEfectivo
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionComprobantesYReceta
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionDescuentos
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionDevoluciones
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SelectorSeccionesPosHorizontal
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Herramienta visual y táctil de Reglas de caja (R31 / R32 / R33).
 *
 * En lugar de un formulario largo lleno de campos numéricos confusos, muestra
 * 4 áreas simples a la izquierda (o píldoras arriba en pantallas estrechas) y
 * controles directos en el panel derecho, abrazando siempre su contenido real.
 */
@Composable
fun PosConfigScreen(
    onBack: () -> Unit,
    viewModel: PosConfigViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var categoriaActiva by remember { mutableStateOf(CategoriaReglaPos.COBROS) }
    val focusManager = LocalFocusManager.current
    val tecladoViora = LocalVioraKeyboardController.current
    val tecladoVioraVisible = tecladoViora?.visible == true

    BackHandler {
        if (tecladoVioraVisible) {
            tecladoViora?.cerrar()
            focusManager.clearFocus(force = true)
        } else {
            onBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
            .despejarTecladoViora(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 820.dp

        Column(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .padding(
                    horizontal = 24.dp,
                    vertical = if (tecladoVioraVisible) 10.dp else 20.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (tecladoVioraVisible) 10.dp else 18.dp)
        ) {
            val puedeElegirVarias = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                .hayOtrasSedesOperativas(uiState.puedeElegirSede, uiState.sucursales.count { it.activa })
            val sucursalesVisibles = if (puedeElegirVarias) {
                uiState.sucursales
            } else {
                uiState.sucursales.filter { it.id == uiState.sucursalSeleccionadaId }
            }
            AnimatedVisibility(
                visible = !tecladoVioraVisible,
                enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                exit = fadeOut(tween(110)) + shrinkVertically(tween(130))
            ) {
                HeaderPosConfig(
                    sucursales = sucursalesVisibles,
                    sucursalSeleccionadaId = uiState.sucursalSeleccionadaId,
                    onSeleccionarSucursal = { viewModel.seleccionarSucursal(it) },
                    onBack = onBack
                )
            }

            AnimatedVisibility(visible = uiState.mensajeExito != null) {
                uiState.mensajeExito?.let {
                    BannerMensaje(
                        mensaje = it,
                        esError = false,
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
            }
            AnimatedVisibility(visible = uiState.error != null) {
                uiState.error?.let {
                    BannerMensaje(
                        mensaje = it,
                        esError = true,
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
            }

            if (uiState.cargando) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                            color = EstiloApple.acento,
                            strokeWidth = 2.6.dp,
                            size = 26.dp
                        )
                        Text(
                            "Cargando reglas de caja…",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            } else {
                val contenidoCategoria: @Composable () -> Unit = {
                    when (categoriaActiva) {
                        CategoriaReglaPos.COBROS -> SeccionCajaYEfectivo(uiState, viewModel)
                        CategoriaReglaPos.DESCUENTOS -> SeccionDescuentos(uiState, viewModel)
                        CategoriaReglaPos.TICKETS -> SeccionComprobantesYReceta(uiState, viewModel)
                        CategoriaReglaPos.DEVOLUCIONES -> SeccionDevoluciones(uiState, viewModel)
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.35f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            RielSeccionesPosVertical(
                                seleccionada = categoriaActiva,
                                state = uiState,
                                onSeleccionar = { categoriaActiva = it }
                            )
                            PanelEstadoYGuardado(
                                uiState = uiState,
                                onGuardar = { viewModel.guardarConfiguracion() },
                                onAplicarATodas = { viewModel.abrirDialogoAplicarTodas() }
                            )
                        }

                        Surface(
                            color = EstiloApple.fondoTarjeta,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.5.dp, FDColors.Border),
                            modifier = Modifier.weight(0.65f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(20.dp)
                            ) {
                                contenidoCategoria()
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SelectorSeccionesPosHorizontal(
                            seleccionada = categoriaActiva,
                            onSeleccionar = { categoriaActiva = it }
                        )
                        Surface(
                            color = EstiloApple.fondoTarjeta,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.5.dp, FDColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                contenidoCategoria()
                            }
                        }
                        PanelEstadoYGuardado(
                            uiState = uiState,
                            onGuardar = { viewModel.guardarConfiguracion() },
                            onAplicarATodas = { viewModel.abrirDialogoAplicarTodas() }
                        )
                    }
                }

                if (uiState.mostrarDialogoAplicarTodas) {
                    DialogoAplicarTodasSedes(
                        onConfirmar = { viewModel.aplicarATodasLasSedes() },
                        onDescartar = { viewModel.cerrarDialogoAplicarTodas() }
                    )
                }
            }
        }
    }
}
