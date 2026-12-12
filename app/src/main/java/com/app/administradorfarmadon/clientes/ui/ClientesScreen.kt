package com.app.administradorfarmadon.clientes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.logica.ClientesViewModel
import com.app.administradorfarmadon.clientes.logica.SeccionCrm
import com.app.administradorfarmadon.clientes.ui.componentes.DialogoFormularioClienteApple
import com.app.administradorfarmadon.clientes.ui.componentes.PanelBienvenidaDirectorioCrm
import com.app.administradorfarmadon.clientes.ui.componentes.PanelClientesFrecuentes
import com.app.administradorfarmadon.clientes.ui.componentes.PanelFichaCliente
import com.app.administradorfarmadon.clientes.ui.componentes.PanelListaClientes
import com.app.administradorfarmadon.clientes.ui.componentes.PanelPorAvisarHoyTab
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.MessageCircle
import compose.icons.feathericons.Settings
import compose.icons.feathericons.TrendingUp
import compose.icons.feathericons.UserPlus
import compose.icons.feathericons.Users
import kotlinx.coroutines.delay

/**
 * Módulo **CRM y Fidelización** claro, completo y accionable para farmacia (2026+ Apple HIG + M3E).
 *
 * Tres vistas simples en la barra superior:
 * 1. **Clientes:** Crea/edita clientes (WhatsApp, notas), consulta su saldo de puntos e historial.
 * 2. **Clientes frecuentes:** Quién compra más, total gastado y qué producto suele llevar.
 * 3. **Por avisar hoy:** Lista diaria lista para enviar recordatorios por WhatsApp.
 */
@Composable
fun ClientesScreen(
    onVolver: () -> Unit = {},
    onAbrirConfigPuntos: () -> Unit = {},
    viewModel: ClientesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }

    BackHandler(enabled = uiState.clienteSeleccionado != null) {
        viewModel.seleccionarCliente(null)
    }

    LaunchedEffect(uiState.mensajeExito) {
        if (uiState.mensajeExito != null) {
            delay(4000)
            viewModel.limpiarMensajes()
        }
    }

    ProveedorTecladoVioraSiFalta(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars),
        despejarTeclado = true
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1. CABECERA EJECUTIVA + ACCIONES CLARAS ──
            Surface(
                color = EstiloApple.fondoCabeceraPanel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                EstiloApple.acento.copy(alpha = 0.16f),
                                                EstiloApple.acento.copy(alpha = 0.08f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = FeatherIcons.Users,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "CRM y Fidelización",
                                    color = EstiloApple.textoTitulo,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Directorio de clientes, frecuentes y seguimiento por WhatsApp",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 12.5.sp,
                                    maxLines = 2
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Acción principal: Nuevo cliente
                            Surface(
                                onClick = { viewModel.abrirNuevoCliente() },
                                shape = CircleShape,
                                color = EstiloApple.acento
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(36.dp)
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.UserPlus,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Nuevo cliente",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            // Acceso discreto de configuración (aparte de la operación diaria)
                            Surface(
                                onClick = onAbrirConfigPuntos,
                                shape = CircleShape,
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Box(
                                    modifier = Modifier.size(36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.Settings,
                                        contentDescription = "Configuración del programa de puntos",
                                        tint = EstiloApple.textoSecundario,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            BotonGuiaDirecta(tutorialId = "clientes_crm")
                        }
                    }

                    // ── 2. PESTAÑAS CLARAS DE NAVEGACIÓN ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val totalDir = uiState.totalClientesServidor.coerceAtLeast(uiState.clientes.size)
                        PestanaCrm(
                            icono = FeatherIcons.Users,
                            etiqueta = "Clientes",
                            conteo = totalDir,
                            activa = uiState.seccionActiva == SeccionCrm.DIRECTORIO,
                            onClick = { viewModel.cambiarSeccion(SeccionCrm.DIRECTORIO) }
                        )
                        PestanaCrm(
                            icono = FeatherIcons.TrendingUp,
                            etiqueta = "Clientes frecuentes",
                            conteo = uiState.clientesFrecuentes.size,
                            activa = uiState.seccionActiva == SeccionCrm.FRECUENTES,
                            onClick = { viewModel.cambiarSeccion(SeccionCrm.FRECUENTES) }
                        )
                        PestanaCrm(
                            icono = FeatherIcons.MessageCircle,
                            etiqueta = "Por avisar hoy",
                            conteo = uiState.avisosVisibles.size,
                            destacarConteo = uiState.avisosVisibles.isNotEmpty(),
                            activa = uiState.seccionActiva == SeccionCrm.AVISOS,
                            onClick = { viewModel.cambiarSeccion(SeccionCrm.AVISOS) }
                        )
                    }

                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = EstiloApple.bordeTarjeta
                    )
                }
            }

            // ── 3. AVISOS OPERATIVOS ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = uiState.error != null,
                    enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    uiState.error?.let { mensaje ->
                        AvisoApple(
                            icono = FeatherIcons.AlertCircle,
                            colorIcono = EstiloApple.rojo,
                            titulo = mensaje,
                            accionCerrar = { viewModel.limpiarMensajes() },
                            modifier = Modifier.padding(top = 10.dp)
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
                            icono = FeatherIcons.CheckCircle,
                            colorIcono = EstiloApple.verde,
                            titulo = mensaje,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            }

            // ── 4. CUERPO SEGÚN PESTAÑA ACTIVA ──
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                val esTabletHorizontal = maxWidth >= 820.dp

                when (uiState.seccionActiva) {
                    SeccionCrm.DIRECTORIO -> {
                        if (esTabletHorizontal) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                PanelListaClientes(
                                    uiState = uiState,
                                    onSeleccionarCliente = { viewModel.seleccionarCliente(it) },
                                    onBuscar = { viewModel.setFiltroTexto(it) },
                                    onFiltroTipo = { viewModel.setFiltroTipoDocumento(it) },
                                    onNuevoCliente = { viewModel.abrirNuevoCliente() },
                                    modifier = Modifier
                                        .weight(0.41f)
                                        .fillMaxHeight()
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(0.59f)
                                        .fillMaxHeight()
                                ) {
                                    if (uiState.clienteSeleccionado != null) {
                                        PanelFichaCliente(
                                            uiState = uiState,
                                            simboloMoneda = simboloMoneda,
                                            mostrarVolver = false,
                                            onVolver = { viewModel.seleccionarCliente(null) },
                                            onEditarCliente = { viewModel.abrirEditarCliente(it) },
                                            onAvisoError = { viewModel.mostrarAvisoOperativo(it) },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        PanelBienvenidaDirectorioCrm(
                                            uiState = uiState,
                                            onNuevoCliente = { viewModel.abrirNuevoCliente() },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        } else {
                            if (uiState.clienteSeleccionado != null) {
                                PanelFichaCliente(
                                    uiState = uiState,
                                    simboloMoneda = simboloMoneda,
                                    mostrarVolver = true,
                                    onVolver = { viewModel.seleccionarCliente(null) },
                                    onEditarCliente = { viewModel.abrirEditarCliente(it) },
                                    onAvisoError = { viewModel.mostrarAvisoOperativo(it) },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            } else {
                                PanelListaClientes(
                                    uiState = uiState,
                                    onSeleccionarCliente = { viewModel.seleccionarCliente(it) },
                                    onBuscar = { viewModel.setFiltroTexto(it) },
                                    onFiltroTipo = { viewModel.setFiltroTipoDocumento(it) },
                                    onNuevoCliente = { viewModel.abrirNuevoCliente() },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }

                    SeccionCrm.FRECUENTES -> {
                        PanelClientesFrecuentes(
                            uiState = uiState,
                            simboloMoneda = simboloMoneda,
                            onAbrirFichaPorDocumento = { doc -> viewModel.abrirClientePorDocumento(doc) },
                            onAgregarTelefonoPorDocumento = { doc, nom ->
                                viewModel.abrirEditarClientePorDocumento(doc, nom)
                            },
                            onAvisoError = { viewModel.mostrarAvisoOperativo(it) },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 18.dp)
                        )
                    }

                    SeccionCrm.AVISOS -> {
                        PanelPorAvisarHoyTab(
                            uiState = uiState,
                            onMarcarAvisado = viewModel::marcarAvisado,
                            onRecargar = viewModel::recargarAvisos,
                            onAbrirClientePorDocumento = { doc -> viewModel.abrirClientePorDocumento(doc) },
                            onAgregarTelefonoPorDocumento = { doc, nom ->
                                viewModel.abrirEditarClientePorDocumento(doc, nom)
                            },
                            onAvisoError = { viewModel.mostrarAvisoOperativo(it) },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 18.dp)
                        )
                    }
                }
            }
        }

        // ── 5. MODAL LIMPIO CON TECLADO VIORA ──
        DialogoFormularioClienteApple(
            visible = uiState.mostrarFormularioCliente,
            clienteInicial = uiState.clienteEnEdicion,
            guardando = uiState.guardandoCliente,
            errorMensaje = uiState.errorFormularioCliente,
            onCerrar = { viewModel.cerrarFormularioCliente() },
            onGuardar = { tipo, num, nom, tel, dir, notas ->
                viewModel.guardarCliente(tipo, num, nom, tel, dir, notas)
            }
        )
    }
}

@Composable
private fun PestanaCrm(
    icono: ImageVector,
    etiqueta: String,
    conteo: Int,
    activa: Boolean,
    destacarConteo: Boolean = false,
    onClick: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (activa) EstiloApple.fondoTarjeta else Color.Transparent,
        animationSpec = tween(150, easing = FastOutSlowInEasing),
        label = "fondo_tab_crm"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = fondo,
        border = if (activa) BorderStroke(0.5.dp, EstiloApple.bordeTarjeta) else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = if (activa) EstiloApple.acento else EstiloApple.textoSecundario,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = etiqueta,
                color = if (activa) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                fontSize = 13.sp,
                fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium
            )
            Text(
                text = conteo.toString(),
                color = when {
                    destacarConteo -> EstiloApple.ambar
                    activa -> EstiloApple.acento
                    else -> EstiloApple.textoMuted
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        if (destacarConteo) EstiloApple.ambar.copy(alpha = 0.14f)
                        else EstiloApple.fondoPista
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}
