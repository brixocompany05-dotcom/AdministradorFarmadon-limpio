package com.app.administradorfarmadon.clientes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.logica.ClientesViewModel
import com.app.administradorfarmadon.clientes.ui.componentes.PanelFichaCliente
import com.app.administradorfarmadon.clientes.ui.componentes.PanelListaClientes
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.compartido.ui.FDSearchField
import com.app.administradorfarmadon.ventas.compartido.ui.POSEstadoBar
import kotlinx.coroutines.delay

/**
 * PANTALLA PRINCIPAL DEL DIRECTORIO DE CLIENTES (R1/R3/R8/R12).
 * Arquitectura Enterprise: Lista de Clientes (55%) + Ficha & Historial de Compras (45%).
 */
@Composable
fun ClientesScreen(
    onVolver: () -> Unit = {},
    viewModel: ClientesViewModel = viewModel()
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
        val simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }

        // Solo el éxito se autolimpia; el error queda hasta cierre manual (R3).
        LaunchedEffect(uiState.mensajeExito) {
            if (uiState.mensajeExito != null) {
                delay(4000)
                viewModel.limpiarMensajes()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── CABECERA PRINCIPAL (CONSULTA INFORMATIVA) ──
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text("Directorio de Clientes", style = FDType.Heading2.copy(fontWeight = FontWeight.Black, fontSize = 18.sp))
                            Text("Consulta de clientes e historial de compras registrado desde Punto de Venta (POS)", style = FDType.Caption, color = FDColors.TextSecondary)
                        }
                    }

                    FDSearchField(
                        busqueda = uiState.filtroTexto,
                        onBusquedaChange = { viewModel.setFiltroTexto(it) },
                        placeholder = "Buscar por nombre, DNI, RUC o teléfono...",
                        modifier = Modifier.width(380.dp)
                    )
                }
            }

            // ── SPLIT VIEW: DIRECTORIO (55%) | FICHA & HISTORIAL (45%) ──
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                PanelListaClientes(
                    uiState = uiState,
                    onSeleccionarCliente = { viewModel.seleccionarCliente(it) },
                    modifier = Modifier.weight(0.55f)
                )

                PanelFichaCliente(
                    uiState = uiState,
                    simboloMoneda = simboloMoneda,
                    modifier = Modifier.weight(0.45f)
                )
            }

            // Franja de Estado única (Fase 11): un solo lugar para saber qué pasó.
            when {
                uiState.error != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.PELIGRO,
                        mensaje = uiState.error ?: "",
                        onCerrar = { viewModel.limpiarMensajes() }
                    )
                }
                uiState.mensajeExito != null -> {
                    POSEstadoBar(
                        tipo = TipoEstadoFarmadon.EXITO,
                        mensaje = uiState.mensajeExito ?: ""
                    )
                }
            }
        }
    }
}
