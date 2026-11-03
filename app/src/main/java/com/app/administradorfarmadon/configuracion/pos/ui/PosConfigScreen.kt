package com.app.administradorfarmadon.configuracion.pos.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.DialogoAplicarTodasSedes
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.HeaderPosConfig
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.PanelEstadoYGuardado
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionCajaYEfectivo
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionComprobantesYReceta
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionDescuentos
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.SeccionDevoluciones
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.BannerMensaje
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Pantalla de Reglas de Ventas y Caja (POS) con el aspecto de iOS.
 *
 * Fondo gris agrupado (negro puro en modo oscuro, estilo AMOLED) y dos
 * columnas: a la izquierda el formulario por secciones, a la derecha el estado
 * de la sede y la acción de guardar. En teléfono se apilan.
 */
@Composable
fun PosConfigScreen(
    onBack: () -> Unit,
    viewModel: PosConfigViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        val isWide = maxWidth >= 880.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Encabezado principal con navegación y selector de sedes (R1)
            val sucursalesVisibles = if (uiState.puedeElegirSede) {
                uiState.sucursales
            } else {
                uiState.sucursales.filter { it.id == uiState.sucursalSeleccionadaId }
            }
            HeaderPosConfig(
                sucursales = sucursalesVisibles,
                sucursalSeleccionadaId = uiState.sucursalSeleccionadaId,
                onSeleccionarSucursal = { viewModel.seleccionarSucursal(it) },
                onBack = onBack
            )

            // Mensajes de confirmación o alerta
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
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = EstiloApple.acento, strokeWidth = 3.dp)
                        Text(
                            "Cargando reglas de caja...",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            } else {
                if (isWide) {
                    // Distribución Desktop/Tablet: 68% formulario amplio, 32% panel de estado.
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Columna Izquierda: Formulario Continuo Principal
                        Column(
                            modifier = Modifier
                                .weight(0.68f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            SeccionDescuentos(uiState, viewModel)
                            SeccionCajaYEfectivo(uiState, viewModel)
                            SeccionComprobantesYReceta(uiState, viewModel)
                            SeccionDevoluciones(uiState, viewModel)
                            Spacer(Modifier.size(16.dp))
                        }

                        // Columna Derecha: Panel de Estado y Guardado
                        Column(
                            modifier = Modifier
                                .weight(0.32f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            PanelEstadoYGuardado(
                                uiState = uiState,
                                onGuardar = { viewModel.guardarConfiguracion() },
                                onAplicarATodas = { viewModel.abrirDialogoAplicarTodas() }
                            )
                        }
                    }
                } else {
                    // Vista vertical compacta
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        SeccionDescuentos(uiState, viewModel)
                        SeccionCajaYEfectivo(uiState, viewModel)
                        SeccionComprobantesYReceta(uiState, viewModel)
                        SeccionDevoluciones(uiState, viewModel)
                        PanelEstadoYGuardado(
                            uiState = uiState,
                            onGuardar = { viewModel.guardarConfiguracion() },
                            onAplicarATodas = { viewModel.abrirDialogoAplicarTodas() }
                        )
                        Spacer(Modifier.size(16.dp))
                    }
                }

                // Diálogo de replicación entre sedes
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
