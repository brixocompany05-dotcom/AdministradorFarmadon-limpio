package com.app.administradorfarmadon.configuracion.plan.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.plan.logica.PlanFacturacionViewModel
import com.app.administradorfarmadon.configuracion.plan.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

@Composable
fun GestionPlanScreen(
    onVolver: () -> Unit,
    viewModel: PlanFacturacionViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
        val colores = TokensFarmadon.colores
        val s = recordarMedidaAdaptativa()

        var rootY by remember { mutableFloatStateOf(0f) }
        var seccionSeleccionada by remember { mutableIntStateOf(0) }
        var ySeleccionada by remember { mutableFloatStateOf(0f) }
        var yDetalle by remember { mutableFloatStateOf(0f) }

        val yAnimada by animateFloatAsState(
            targetValue = ySeleccionada,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
            label = "CableY"
        )

        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val density = LocalDensity.current
        val isKeyboardVisible = WindowInsets.ime.getBottom(density) > 0

        BackHandler(enabled = true) {
            if (isKeyboardVisible) {
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
            } else {
                onVolver()
            }
        }

        val nombreFarmacia = SessionManager.farmaciaNombre.ifBlank { "Mi Farmacia" }
        val rucFarmacia = SessionManager.farmaciaRuc

        // Modal catálogo de planes y upgrade
        if (uiState.mostrarModalPlanes) {
            CatalogoPlanesModal(
                planes = uiState.catalogoPlanes,
                planActualNombre = uiState.planInfo.planNombre,
                whatsappCobranzas = uiState.canalesPago.whatsappCobranzas,
                nombreFarmacia = nombreFarmacia,
                rucFarmacia = rucFarmacia,
                catalogoError = uiState.catalogoError,
                onDismiss = { viewModel.cerrarModalPlanes() }
            )
        }

        // Modal de constancia digital de pago
        uiState.pagoSeleccionado?.let { pago ->
            ConstanciaPagoDialog(
                pago = pago,
                monedaSimbolo = uiState.planInfo.monedaSimbolo,
                nombreFarmacia = nombreFarmacia,
                rucFarmacia = rucFarmacia,
                emisorRazonSocial = uiState.canalesPago.razonSocial,
                emisorRuc = uiState.canalesPago.ruc,
                onDismiss = { viewModel.seleccionarPagoParaDetalle(null) }
            )
        }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .onGloballyPositioned { coords -> rootY = coords.positionInRoot().y }
        ) {
            val anchoBox = maxWidth.value
            val gapCol = s.gapColumnas(anchoBox)
            val anchoRiel = s.anchoRiel(anchoBox)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = s.padScreenH, vertical = s.padScreenV),
                verticalArrangement = Arrangement.spacedBy(s.gapMedium)
            ) {
                PlanEncabezado(onVolver = onVolver, s = s)

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(gapCol)
                ) {
                    PlanRielSecciones(
                        seccionSeleccionada = seccionSeleccionada,
                        onSeleccionarSeccion = { seccionSeleccionada = it },
                        onPosicionSeleccionada = { ySeleccionada = it },
                        rootY = rootY,
                        modifier = Modifier
                            .width(anchoRiel * 0.82f)
                            .fillMaxHeight(),
                        s = s
                    )

                    Box(modifier = Modifier.width(gapCol).fillMaxHeight()) {
                        VinculoElectricoBrixo(
                            yInicio = yAnimada,
                            yFin = yDetalle,
                            colorBase = EstiloApple.separador,
                            colorEnergia = EstiloApple.acento,
                            s = s
                        )
                    }

                    PlanContenidoDetalle(
                        seccionSeleccionada = seccionSeleccionada,
                        uiState = uiState,
                        nombreFarmacia = nombreFarmacia,
                        rucFarmacia = rucFarmacia,
                        onExplorarPlanes = { viewModel.abrirModalPlanes() },
                        onSeleccionarPago = { viewModel.seleccionarPagoParaDetalle(it) },
                        onAtenderGuia = { viewModel.marcarGuiaAtendida() },
                        onPosicionDetalle = { yDetalle = it },
                        rootY = rootY,
                        modifier = Modifier.weight(1f),
                        s = s
                    )
                }
            }
        }
}
