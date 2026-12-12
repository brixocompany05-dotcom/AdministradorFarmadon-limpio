package com.app.administradorfarmadon.configuracion.plan.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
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
        val controllerViora = LocalVioraKeyboardController.current
        val density = LocalDensity.current
        val isKeyboardVisible = (controllerViora?.visible == true) || WindowInsets.ime.getBottom(density) > 0

        BackHandler(enabled = true) {
            if (isKeyboardVisible) {
                controllerViora?.cerrar()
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
                .despejarTecladoViora(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 820.dp

            Column(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                PlanEncabezado(onVolver = onVolver, s = s)

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        PlanRielSecciones(
                            seccionSeleccionada = seccionSeleccionada,
                            onSeleccionarSeccion = { seccionSeleccionada = it },
                            onPosicionSeleccionada = { ySeleccionada = it },
                            rootY = rootY,
                            modifier = Modifier.weight(0.32f),
                            s = s
                        )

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
                            modifier = Modifier.weight(0.68f),
                            s = s
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        PlanRielSecciones(
                            seccionSeleccionada = seccionSeleccionada,
                            onSeleccionarSeccion = { seccionSeleccionada = it },
                            onPosicionSeleccionada = { ySeleccionada = it },
                            rootY = rootY,
                            modifier = Modifier.fillMaxWidth(),
                            s = s
                        )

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
                            modifier = Modifier.fillMaxWidth(),
                            s = s
                        )
                    }
                }
            }
        }
}
