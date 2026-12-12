package com.app.administradorfarmadon.inventario.traslados.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.traslados.logica.TabTraslados
import com.app.administradorfarmadon.inventario.traslados.logica.TrasladosUiState
import com.app.administradorfarmadon.inventario.traslados.modelo.EstadoTraslado
import com.app.administradorfarmadon.inventario.traslados.ui.componentes.PanelEnviarTraslado
import com.app.administradorfarmadon.inventario.traslados.ui.componentes.PanelListaTraslados
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.ChevronLeft

/**
 * Pantalla modal completa Apple HIG + M3E 2026+ para gestionar traslados de
 * mercadería entre sucursales de la misma farmacia (R31, R33).
 */
@Composable
fun TrasladosSheetApple(
    uiState: TrasladosUiState,
    sucursalActualId: String,
    sucursalActualNombre: String,
    sucursales: List<Sucursal>,
    productosOrigen: List<PharmProduct>,
    onSeleccionarTab: (TabTraslados) -> Unit,
    onSeleccionarDestino: (String, String) -> Unit,
    onBusquedaChange: (String) -> Unit,
    onAgregarProducto: (PharmProduct) -> Unit,
    onCambiarLoteLinea: (Int, String) -> Unit,
    onCambiarCantidadLinea: (Int, Double) -> Unit,
    onAgregarOtroLote: (Int) -> Unit = {},
    onQuitarLinea: (Int) -> Unit,
    onNotaChange: (String) -> Unit,
    onEnviarTraslado: () -> Unit,
    onConfirmarRecepcion: (String) -> Unit,
    onAnularTraslado: (String, Boolean) -> Unit = { _, _ -> },
    onCerrar: () -> Unit
) {
    val otrasSedes = remember(sucursales, sucursalActualId) {
        sucursales.filter { it.id != sucursalActualId && it.activa }
    }

    // Solo precarga destino cuando hay una única sede posible; con 2+ sedes la
    // persona elige activamente para evitar envíos por error (04 / R33).
    LaunchedEffect(otrasSedes, uiState.sucursalDestinoId) {
        if (uiState.sucursalDestinoId.isBlank() && otrasSedes.size == 1) {
            val unica = otrasSedes.first()
            onSeleccionarDestino(unica.id, unica.nombre)
        }
    }

    val porRecibir = remember(uiState.traslados, sucursalActualId) {
        uiState.traslados.filter {
            it.estado == EstadoTraslado.EN_TRANSITO && it.sucursalDestinoId == sucursalActualId
        }
    }
    // Sin pendientes no hay nada que recibir: la pestaña Recibir ni aparece
    // y, si se estaba mirando, la vista vuelve sola a Trasladar.
    LaunchedEffect(porRecibir.size, uiState.tab) {
        if (uiState.tab == TabTraslados.POR_RECIBIR && porRecibir.isEmpty()) {
            onSeleccionarTab(TabTraslados.ENVIAR)
        }
    }
    val procesando = uiState.enviando || uiState.recibiendoId != null || uiState.anulandoId != null
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = true) {
        when {
            controllerViora?.visible == true -> {
                controllerViora.cerrar()
                focusManager.clearFocus(force = true)
            }
            !procesando -> onCerrar()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
            .despejarTecladoViora()
    ) {
        CabeceraTrasladosModerna(
            tabActual = uiState.tab,
            porRecibirCount = porRecibir.size,
            procesando = procesando,
            onSeleccionarTab = onSeleccionarTab,
            onCerrar = onCerrar
        )

        AnimatedVisibility(
            visible = uiState.errorMensaje != null || uiState.avisoExito != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val esError = uiState.errorMensaje != null
            val textoAviso = uiState.errorMensaje ?: uiState.avisoExito.orEmpty()
            if (textoAviso.isNotBlank()) {
                AvisoEstadoTraslado(texto = textoAviso, esError = esError)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (uiState.tab) {
                TabTraslados.ENVIAR -> PanelEnviarTraslado(
                    uiState = uiState,
                    sucursalActualNombre = sucursalActualNombre,
                    otrasSedes = otrasSedes,
                    productosOrigen = productosOrigen,
                    onSeleccionarDestino = onSeleccionarDestino,
                    onBusquedaChange = onBusquedaChange,
                    onAgregarProducto = onAgregarProducto,
                    onCambiarLoteLinea = onCambiarLoteLinea,
                    onCambiarCantidadLinea = onCambiarCantidadLinea,
                    onAgregarOtroLote = onAgregarOtroLote,
                    onQuitarLinea = onQuitarLinea,
                    onNotaChange = onNotaChange,
                    onEnviarTraslado = onEnviarTraslado
                )

                TabTraslados.POR_RECIBIR -> PanelListaTraslados(
                    traslados = porRecibir,
                    cargando = uiState.cargandoLista,
                    sucursalActualId = sucursalActualId,
                    mensajeVacio = "No tienes traslados pendientes por confirmar en esta sede.",
                    esHistorial = false,
                    recibiendoId = uiState.recibiendoId,
                    anulandoId = uiState.anulandoId,
                    onConfirmarRecepcion = onConfirmarRecepcion,
                    onAnularTraslado = null
                )

                TabTraslados.HISTORIAL -> PanelListaTraslados(
                    traslados = uiState.traslados,
                    cargando = uiState.cargandoLista,
                    sucursalActualId = sucursalActualId,
                    mensajeVacio = "Aún no hay traslados registrados para esta sede.",
                    esHistorial = true,
                    recibiendoId = uiState.recibiendoId,
                    anulandoId = uiState.anulandoId,
                    onConfirmarRecepcion = null,
                    onAnularTraslado = onAnularTraslado
                )
            }
        }
    }
}

@Composable
private fun CabeceraTrasladosModerna(
    tabActual: TabTraslados,
    porRecibirCount: Int,
    procesando: Boolean,
    onSeleccionarTab: (TabTraslados) -> Unit,
    onCerrar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = CircleShape,
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !procesando, onClick = onCerrar)
                    .bounceClick()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = FeatherIcons.ChevronLeft,
                        contentDescription = "Volver a Inventario",
                        tint = if (procesando) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = "Traslados entre sedes",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Mueve existencias por lote exacto entre tus sucursales",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        // Solo Trasladar por defecto: Recibir aparece únicamente como
        // pendiente real (con su conteo) y el historial no estorba aquí.
        val opciones = buildList {
            add(TabTraslados.ENVIAR to "Trasladar")
            if (porRecibirCount > 0) {
                add(TabTraslados.POR_RECIBIR to "Recibir ($porRecibirCount)")
            }
        }
        if (opciones.size > 1) {
            SelectorSegmentadoApple(
                opciones = opciones,
                seleccionado = tabActual,
                onSeleccionar = onSeleccionarTab,
                modifier = Modifier.widthIn(min = 320.dp, max = 420.dp)
            )
        }
    }
}

@Composable
private fun AvisoEstadoTraslado(
    texto: String,
    esError: Boolean
) {
    val color = if (esError) EstiloApple.rojo else EstiloApple.verde
    val icono = if (esError) FeatherIcons.AlertCircle else FeatherIcons.CheckCircle
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = EstiloApple.textoTitulo
            )
        }
    }
}
