package com.app.administradorfarmadon.configuracion.pos.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.configuracion.pos.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * PANTALLA DE REGLAS DE VENTAS Y CAJA (POS).
 *
 * Diseño ultra-limpio, cómodo y profesional:
 * - Formulario amplio y enfocado sin duplicación de datos redundantes.
 * - Panel lateral de estado y guardado directo.
 * - Menos tecnicismos y lenguaje administrativo frío.
 */
@Composable
fun PosConfigScreen(
    onBack: () -> Unit,
    viewModel: PosConfigViewModel = viewModel()
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.85f,
            fontScale = currentDensity.fontScale * 0.85f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val uiState by viewModel.uiState.collectAsState()

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(FDColors.Background)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
        ) {
        val isWide = maxWidth >= 880.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FDSpacing.xl, vertical = FDSpacing.lg)
        ) {
            // Encabezado principal con navegación y selector de sedes
            // R1: sin puerta multi solo existe la sede propia — las demás ni se ofrecen.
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

            Spacer(Modifier.height(FDSpacing.md))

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

            Spacer(Modifier.height(FDSpacing.sm))

            if (uiState.cargando) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 3.dp)
                        Text(
                            "Cargando reglas de caja...",
                            style = FDType.Body,
                            color = FDColors.TextSecondary
                        )
                    }
                }
            } else {
                if (isWide) {
                    // Distribución Desktop/Tablet: 68% Formulario amplio, 32% Panel de Estado y Guardado
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                    ) {
                        // Columna Izquierda: Formulario Continuo Principal
                        Column(
                            modifier = Modifier
                                .weight(0.68f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(end = FDSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(FDSpacing.lg)
                        ) {
                            SeccionDescuentos(uiState, viewModel)
                            SeccionCajaYEfectivo(uiState, viewModel)
                            SeccionComprobantesYReceta(uiState, viewModel)
                            SeccionDevoluciones(uiState, viewModel)
                            Spacer(Modifier.height(FDSpacing.xxl))
                        }

                        // Columna Derecha: Panel de Estado y Guardado (Sin texto redundante)
                        Column(
                            modifier = Modifier
                                .weight(0.32f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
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
                        verticalArrangement = Arrangement.spacedBy(FDSpacing.lg)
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
                        Spacer(Modifier.height(FDSpacing.xxl))
                    }
                }

                // Diálogo de replicación entre sedes
                if (uiState.mostrarDialogoAplicarTodas) {
                    AlertDialog(
                        onDismissRequest = { viewModel.cerrarDialogoAplicarTodas() },
                        title = {
                            Text(
                                "¿Aplicar reglas a todas las sedes?",
                                style = FDType.Heading2.copy(fontWeight = FontWeight.Bold)
                            )
                        },
                        text = {
                            Text(
                                "Las políticas de descuentos, retiro de dinero, caja a ciegas y comprobantes configuradas en esta pantalla se guardarán y activarán para todas las sedes de la farmacia. ¿Deseas continuar?",
                                style = FDType.Body,
                                color = FDColors.TextSecondary
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = { viewModel.aplicarATodasLasSedes() },
                                shape = FDShapes.Small,
                                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
                            ) {
                                Text(
                                    "Aplicar a todas las sedes",
                                    style = FDType.Label.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        },
                        dismissButton = {
                            OutlinedButton(
                                onClick = { viewModel.cerrarDialogoAplicarTodas() },
                                shape = FDShapes.Small
                            ) {
                                Text("Cancelar", color = FDColors.TextSecondary)
                            }
                        }
                    )
                }
            }
        }
    }
}
}
