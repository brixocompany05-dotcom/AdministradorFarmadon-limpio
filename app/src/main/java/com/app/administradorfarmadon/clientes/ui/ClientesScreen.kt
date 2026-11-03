package com.app.administradorfarmadon.clientes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.logica.ClientesViewModel
import com.app.administradorfarmadon.clientes.ui.componentes.PanelFichaCliente
import com.app.administradorfarmadon.clientes.ui.componentes.PanelListaClientes
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BarraFichaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import kotlinx.coroutines.delay

/**
 * DIRECTORIO DE CLIENTES con el lenguaje visual de iOS.
 *
 * Dos mitades que se leen de un vistazo: a la izquierda, la lista de clientes
 * con buscador y filtro por documento; a la derecha, la ficha del cliente con
 * sus cifras reales y su historial de compras. Las dos son tarjetas blancas
 * sobre el fondo gris agrupado y miden lo mismo, así que nada queda estirado
 * ni apretado.
 *
 * Es un módulo de **solo consulta**: la única puerta para registrar clientes
 * es el punto de venta (Ventas). Aquí no se crea ni se edita nada.
 *
 * @param onVolver Aviso al cerrar el módulo (reservado para el acceso
 * embebido: el directorio es una sección de primer nivel).
 * @param viewModel ViewModel del directorio.
 */
@Composable
fun ClientesScreen(
    onVolver: () -> Unit = {},
    viewModel: ClientesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }

    // Solo el éxito se autolimpia; el error queda hasta que se cierre (R3).
    LaunchedEffect(uiState.mensajeExito) {
        if (uiState.mensajeExito != null) {
            delay(4000)
            viewModel.limpiarMensajes()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val isWide = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize()) {

            // ── 1. CABECERA iOS ──
            BarraFichaApple(
                titulo = "Directorio de clientes",
                subtitulo = "Clientes que te compraron, con su historial de esta sede",
                onVolver = { onVolver() },
                // El directorio es una sección de primer nivel: la navegación la
                // da el menú lateral, no hace falta una flecha de vuelta.
                mostrarVolver = false
            )

            // ── 2. AVISOS ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = uiState.error != null,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    uiState.error?.let { mensaje ->
                        AvisoApple(
                            icono = Icons.Default.ErrorOutline,
                            colorIcono = EstiloApple.rojo,
                            titulo = mensaje,
                            accionCerrar = { viewModel.limpiarMensajes() }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = uiState.mensajeExito != null,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    uiState.mensajeExito?.let { mensaje ->
                        AvisoApple(
                            icono = Icons.Default.CheckCircle,
                            colorIcono = EstiloApple.verde,
                            titulo = mensaje
                        )
                    }
                }
            }

            // ── 3. CUERPO: DIRECTORIO + FICHA ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PanelListaClientes(
                        uiState = uiState,
                        onSeleccionarCliente = { viewModel.seleccionarCliente(it) },
                        onBuscar = { viewModel.setFiltroTexto(it) },
                        onFiltroTipo = { viewModel.setFiltroTipoDocumento(it) },
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    )

                    PanelFichaCliente(
                        uiState = uiState,
                        simboloMoneda = simboloMoneda,
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // En pantalla angosta se muestra una cosa a la vez: el
                // directorio o la ficha del cliente, nunca las dos apretadas.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                ) {
                    if (uiState.clienteSeleccionado != null) {
                        PanelFichaCliente(
                            uiState = uiState,
                            simboloMoneda = simboloMoneda,
                            mostrarVolver = true,
                            onVolver = { viewModel.seleccionarCliente(null) }
                        )
                    } else {
                        PanelListaClientes(
                            uiState = uiState,
                            onSeleccionarCliente = { viewModel.seleccionarCliente(it) },
                            onBuscar = { viewModel.setFiltroTexto(it) },
                            onFiltroTipo = { viewModel.setFiltroTipoDocumento(it) }
                        )
                    }
                }
            }
        }
    }
}
