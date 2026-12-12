package com.app.administradorfarmadon.inventario.barridovencidos.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.barridovencidos.logica.BarridoVencidosCalculadora
import com.app.administradorfarmadon.inventario.barridovencidos.logica.BarridoVencidosUiState
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.DestinoBarrido
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.EstadoLineaBarrido
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.LineaBarridoVencido
import com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronLeft
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.Package
import compose.icons.feathericons.X
import java.util.Locale
import kotlin.math.floor

private val MOTIVOS_CUARENTENA_BARRIDO = listOf(
    "Control de calidad",
    "Revisión DIGEMID",
    "Envase observado"
)
// Las cuatro respuestas posibles del proveedor, en el orden en que se
// conversan en mostrador. Cada una se muestra con su explicación completa:
// no son chips intercambiables, son acuerdos distintos.
private val COMPENSACIONES_BARRIDO = listOf(
    CompensacionProveedor.NOTA_CREDITO,
    CompensacionProveedor.CANJE,
    CompensacionProveedor.REEMBOLSO,
    CompensacionProveedor.SIN_COMPENSACION
)

/**
 * Barrido de vencidos: una sola lista de lotes vencidos de la sede y un
 * panel lateral de destino. La lista no ejecuta nada por sí sola: confirma
 * una vez y aplica cada línea por las puertas canónicas actuales.
 */
@Composable
fun BarridoVencidosSheet(
    uiState: BarridoVencidosUiState,
    sucursalNombre: String,
    simboloMoneda: String,
    motivoBloqueo: String?,
    onToggleLinea: (String) -> Unit,
    onSeleccionarVisibles: () -> Unit,
    onFijarGrupoFiltro: (String?) -> Unit,
    onFijarDestino: (DestinoBarrido) -> Unit,
    onGuiaChange: (String) -> Unit,
    onActaChange: (String) -> Unit,
    onFijarCompensacion: (CompensacionProveedor) -> Unit,
    onFijarMotivoCuarentena: (String) -> Unit,
    onConfirmar: () -> Unit,
    onReintentar: () -> Unit,
    onCerrarResultado: () -> Unit,
    onExportar: () -> Unit,
    onVerLote: (String, String) -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mostrarDestino by remember { mutableStateOf(false) }
    // Al terminar una acción el teclado se recoge solo: el resultado se ve
    // completo, sin teclado tapando el pie de la pantalla.
    val focusManager = LocalFocusManager.current
    val tecladoViora = LocalVioraKeyboardController.current
    LaunchedEffect(uiState.mostrarResultado) {
        if (uiState.mostrarResultado) {
            mostrarDestino = false
            focusManager.clearFocus(force = true)
            tecladoViora?.cerrar()
        }
    }

    val totalValor = uiState.lineas.sumOf { it.valorTotal }
    val totalProductos = uiState.lineas.map { it.productoId }.distinct().size
    val textoLotes = if (uiState.lineas.size == 1) {
        "1 lote"
    } else {
        "${uiState.lineas.size} lotes"
    }
    val textoProductos = if (totalProductos == 1) {
        "1 producto"
    } else {
        "$totalProductos productos"
    }

    // Al abrirse el panel, el fondo se arrima a la izquierda (se comprime
    // al espacio libre) para que la lista se siga leyendo completa.
    val panelAbierto = mostrarDestino || uiState.mostrarResultado
    val desplazamientoFondo by animateDpAsState(
        targetValue = if (panelAbierto) 428.dp else 0.dp,
        animationSpec = tween(240)
    )
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(end = desplazamientoFondo),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1020.dp)
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 18.dp)
        ) {
            // Una sola fila de cabecera: flecha + título + bajada. Nada más arriba.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    onClick = { if (!uiState.aplicando) onCerrar() },
                    enabled = !uiState.aplicando,
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 1.dp,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = FeatherIcons.ChevronLeft,
                            contentDescription = "Volver a Inventario",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Barrido de vencidos",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 29.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = "$textoLotes · $textoProductos · " +
                            fmtMoneda(simboloMoneda, totalValor) + " al costo",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoSecundario,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            // Filtro por proveedor: una sola pastilla segmentada, sin chips de colores.
            Row(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(EstiloApple.fondoTarjeta)
                    .border(0.5.dp, EstiloApple.separador, RoundedCornerShape(50))
                    .padding(3.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                ChipFiltroBarrido(
                    etiqueta = "Todos ${uiState.lineas.size}",
                    seleccionado = uiState.grupoFiltro == null,
                    onClick = { onFijarGrupoFiltro(null) }
                )
                uiState.grupos.forEach { grupo ->
                    ChipFiltroBarrido(
                        etiqueta = "${grupo.proveedor} ${grupo.cantidadLotes}",
                        seleccionado = uiState.grupoFiltro == grupo.proveedor,
                        onClick = { onFijarGrupoFiltro(grupo.proveedor) }
                    )
                }
            }

            if (uiState.grupoFiltro != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    BotonTexto(
                        texto = "Seleccionar visibles",
                        onClick = onSeleccionarVisibles
                    )
                }
            }

            if (uiState.errorGeneral != null) {
                Text(
                    text = uiState.errorGeneral,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = EstiloApple.rojo,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // Lista única: una superficie, filas separadas por líneas de pelo.
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .then(
                        if (uiState.lineas.isEmpty()) {
                            Modifier.heightIn(min = 220.dp)
                        } else {
                            Modifier
                        }
                    )
                    .padding(top = 16.dp)
            ) {
                if (uiState.lineas.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = FeatherIcons.Package,
                                contentDescription = null,
                                tint = EstiloApple.textoMuted,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Ningún lote vencido con stock en esta sede.",
                                style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                                color = EstiloApple.textoSecundario,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp)
                    ) {
                        items(
                            items = uiState.lineasVisibles,
                            key = { it.idUnica }
                        ) { linea ->
                            FilaBarridoVencido(
                                linea = linea,
                                estaSeleccionada = linea.idUnica in uiState.seleccionados,
                                simboloMoneda = simboloMoneda,
                                onToggle = {
                                    if (!uiState.aplicando) onToggleLinea(linea.idUnica)
                                },
                                onVerLote = { onVerLote(linea.productoId, linea.loteNumero) }
                            )
                        }
                    }
                }
            }

            // Acción pegada abajo: una sola pastilla pequeña y centrada con
            // el total al lado del botón. Ni tarjeta a todo ancho ni fila
            // estirada de extremo a extremo: un grupo compacto en el pie.
            Spacer(modifier = Modifier.weight(1f))
            AnimatedVisibility(
                visible = !panelAbierto,
                enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 }
            ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = if (uiState.seleccionadas.isEmpty()) {
                                "Ningún lote seleccionado"
                            } else {
                                "${uiState.seleccionadas.size} ${if (uiState.seleccionadas.size == 1) "lote" else "lotes"} · " +
                                    "${fmtMoneda(simboloMoneda, uiState.valorSeleccionado)} al costo"
                            },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        BotonPastilla(
                            texto = "Elegir destino",
                            principal = true,
                            habilitado = uiState.seleccionadas.isNotEmpty() && !uiState.aplicando,
                            onClick = { mostrarDestino = true }
                        )
                    }
                }
            }
            }
        }
        }

        // Panel lateral de destino: la lista queda como contexto.
        AnimatedVisibility(
            visible = mostrarDestino && !uiState.mostrarResultado,
            enter = slideInHorizontally(tween(260)) { it } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            PanelDestinoBarrido(
                uiState = uiState,
                simboloMoneda = simboloMoneda,
                motivoBloqueo = motivoBloqueo,
                onFijarDestino = onFijarDestino,
                onGuiaChange = onGuiaChange,
                onActaChange = onActaChange,
                onFijarCompensacion = onFijarCompensacion,
                onFijarMotivoCuarentena = onFijarMotivoCuarentena,
                onCancelar = { mostrarDestino = false },
                onConfirmar = {
                    if (uiState.destino == DestinoBarrido.UNO_POR_UNO) {
                        uiState.seleccionadas.firstOrNull()?.let { primera ->
                            onVerLote(primera.productoId, primera.loteNumero)
                        }
                    } else {
                        onConfirmar()
                    }
                }
            )
        }

        // Resultado: el mismo panel se transforma en resumen.
        AnimatedVisibility(
            visible = uiState.mostrarResultado,
            enter = slideInHorizontally(tween(260)) { it } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(220)) { it } + fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            PanelResultadoBarrido(
                uiState = uiState,
                simboloMoneda = simboloMoneda,
                onReintentar = onReintentar,
                onCerrarResultado = onCerrarResultado,
                onExportar = onExportar,
                onCerrar = onCerrar
            )
        }
    }
}

@Composable
private fun ChipFiltroBarrido(
    etiqueta: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (seleccionado) EstiloApple.fondoPista else Color.Transparent,
        shape = RoundedCornerShape(50),
        modifier = Modifier.clip(RoundedCornerShape(50))
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 14.sp,
                fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal,
                fontFeatureSettings = "tnum"
            ),
            color = if (seleccionado) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun FilaBarridoVencido(
    linea: LineaBarridoVencido,
    estaSeleccionada: Boolean,
    simboloMoneda: String,
    onToggle: () -> Unit,
    onVerLote: () -> Unit
) {
    val aplicada = linea.estado == EstadoLineaBarrido.APLICADA
    val marcada = estaSeleccionada || aplicada
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !aplicada) { onToggle() }
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(27.dp)
                .clip(CircleShape)
                .background(
                    if (marcada) {
                        EstiloApple.textoTitulo
                    } else {
                        EstiloApple.fondoTarjeta
                    }
                )
                .border(
                    width = if (marcada) 0.dp else 1.5.dp,
                    color = EstiloApple.separador,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (marcada) {
                Icon(
                    imageVector = FeatherIcons.Check,
                    contentDescription = null,
                    tint = EstiloApple.fondoTarjeta,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = linea.productoNombre,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    "Lote ${linea.loteNumero}",
                    "venció ${linea.vencimiento}",
                    linea.proveedorEtiqueta,
                    "muestra".takeIf { linea.esMuestra }
                ).joinToString(" · "),
                style = EstiloApple.auxiliar.copy(
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = EstiloApple.textoSecundario,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            when (linea.estado) {
                EstadoLineaBarrido.APLICADA -> Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.verde)
                    )
                    Text(
                        text = "Aplicado",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = EstiloApple.textoSecundario
                    )
                }

                EstadoLineaBarrido.ERROR -> Text(
                    text = linea.errorLinea.orEmpty(),
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.rojo,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )

                EstadoLineaBarrido.PENDIENTE -> Unit
            }
        }
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.width(112.dp)
        ) {
            Text(
                text = fmtCantidad(linea.cantidadTotal, linea.empaque),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1
            )
            Text(
                text = fmtMoneda(simboloMoneda, linea.valorTotal),
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = EstiloApple.textoSecundario,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable { onVerLote() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.ChevronRight,
                contentDescription = "Ver lote",
                tint = EstiloApple.textoMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
    HorizontalDivider(
        color = EstiloApple.bordeTarjeta.copy(alpha = 0.65f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = 63.dp, end = 20.dp)
    )
}

@Composable
private fun PanelDestinoBarrido(
    uiState: BarridoVencidosUiState,
    simboloMoneda: String,
    motivoBloqueo: String?,
    onFijarDestino: (DestinoBarrido) -> Unit,
    onGuiaChange: (String) -> Unit,
    onActaChange: (String) -> Unit,
    onFijarCompensacion: (CompensacionProveedor) -> Unit,
    onFijarMotivoCuarentena: (String) -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    // El panel abre limpio: ningún aviso de campo se muestra antes de que la
    // persona intente confirmar. Al intentarlo, el error aparece pegado a su
    // campo (guía, acta o elección de compensación) y desaparece al corregir.
    var intentoConfirmacion by remember { mutableStateOf(false) }
    // Toda acción del panel recoge el teclado: confirmar, volver, cancelar
    // o tocar otra opción deja la pantalla libre para ver el resultado.
    // Viora es teclado propio: además de soltar el foco hay que cerrar su
    // sesión, porque la sesión genérica no se cierra sola al perder foco.
    val focusManager = LocalFocusManager.current
    val tecladoViora = LocalVioraKeyboardController.current
    val recogerTeclado: () -> Unit = {
        focusManager.clearFocus(force = true)
        tecladoViora?.cerrar()
    }
    LaunchedEffect(uiState.destino) {
        intentoConfirmacion = false
    }
    // Un paso a la vez: primero se elige el destino; recién al continuar
    // aparece su detalle (guía y compensación, acta o motivo). Nada de
    // mostrar todo junto en una sola pantalla.
    var enDetalle by remember { mutableStateOf(false) }
    val estadoScrollDetalle = rememberScrollState()
    LaunchedEffect(enDetalle) {
        estadoScrollDetalle.scrollTo(0)
    }
    val errorGuia = if (
        intentoConfirmacion &&
        uiState.destino == DestinoBarrido.DEVOLVER_PROVEEDOR &&
        uiState.guia.isBlank()
    ) {
        "Escribe la guía de remisión."
    } else {
        null
    }
    val errorActa = if (
        intentoConfirmacion &&
        uiState.destino == DestinoBarrido.DAR_DE_BAJA &&
        uiState.acta.isBlank()
    ) {
        "Escribe el acta o referencia de baja."
    } else {
        null
    }
    val errorCompensacion = if (
        intentoConfirmacion &&
        uiState.destino == DestinoBarrido.DEVOLVER_PROVEEDOR &&
        uiState.compensacion == null
    ) {
        "Elige cómo compensa el proveedor."
    } else {
        null
    }
    // Motivos que no son de un campo (un solo proveedor por devolución, lote
    // no elegible, compensación no disponible): también solo tras el intento.
    val errorEstructural = if (
        intentoConfirmacion &&
        errorGuia == null &&
        errorActa == null &&
        errorCompensacion == null
    ) {
        motivoBloqueo
    } else {
        null
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 404.dp)
            .padding(end = 14.dp, top = 14.dp, bottom = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 18.dp, top = 16.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (enDetalle) {
                            tituloDestinoBarrido(uiState.destino)
                        } else {
                            "Destino"
                        },
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = "Para ${uiState.seleccionadas.size} " +
                            if (uiState.seleccionadas.size == 1) "lote seleccionado" else "lotes seleccionados",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                        color = EstiloApple.textoSecundario,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                Surface(
                    onClick = {
                        recogerTeclado()
                        onCancelar()
                    },
                    enabled = !uiState.aplicando,
                    color = EstiloApple.fondoPista,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cerrar",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(estadoScrollDetalle)
                    .padding(start = 24.dp, end = 24.dp, bottom = 20.dp)
            ) {
              if (!enDetalle) {
                Text(
                    text = "¿Qué hacemos con estos lotes?",
                    style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                    color = EstiloApple.textoSecundario,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                OpcionDestinoBarrido(
                    titulo = "Devolver al proveedor",
                    detalle = "Sale con guía y queda el reclamo en la ficha.",
                    seleccionado = uiState.destino == DestinoBarrido.DEVOLVER_PROVEEDOR,
                    habilitado = !uiState.aplicando,
                    onClick = { onFijarDestino(DestinoBarrido.DEVOLVER_PROVEEDOR) }
                )
                OpcionDestinoBarrido(
                    titulo = "Dar de baja por vencido",
                    detalle = "Se registra como pérdida con su costo real.",
                    seleccionado = uiState.destino == DestinoBarrido.DAR_DE_BAJA,
                    habilitado = !uiState.aplicando,
                    onClick = { onFijarDestino(DestinoBarrido.DAR_DE_BAJA) }
                )
                OpcionDestinoBarrido(
                    titulo = "Dejar en cuarentena",
                    detalle = "Sigue bloqueado y pendiente de resolver.",
                    seleccionado = uiState.destino == DestinoBarrido.CUARENTENA,
                    habilitado = !uiState.aplicando,
                    onClick = { onFijarDestino(DestinoBarrido.CUARENTENA) }
                )
                OpcionDestinoBarrido(
                    titulo = "Revisar uno por uno",
                    detalle = "Estos lotes se resuelven desde su ficha.",
                    seleccionado = uiState.destino == DestinoBarrido.UNO_POR_UNO,
                    habilitado = !uiState.aplicando,
                    onClick = { onFijarDestino(DestinoBarrido.UNO_POR_UNO) }
                )
              } else {
                when (uiState.destino) {
                    DestinoBarrido.DEVOLVER_PROVEEDOR -> {
                        CampoTextoBarrido(
                            etiqueta = "Guía de remisión",
                            valor = uiState.guia,
                            onValorChange = onGuiaChange,
                            marcador = "Ej. G001-0457",
                            error = errorGuia,
                            habilitado = !uiState.aplicando
                        )
                        Text(
                            text = "¿Cómo compensa el proveedor?",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.textoTitulo,
                            modifier = Modifier.padding(top = 16.dp, bottom = 2.dp)
                        )
                        COMPENSACIONES_BARRIDO.forEach { compensacion ->
                            val motivoNoDisponible =
                                BarridoVencidosCalculadora.motivoCompensacionNoDisponiblePara(
                                    uiState.seleccionadas,
                                    compensacion
                                )
                            OpcionDestinoBarrido(
                                titulo = BarridoVencidosCalculadora.etiquetaCompensacion(
                                    compensacion
                                ),
                                detalle = motivoNoDisponible ?: compensacion.detalle,
                                seleccionado = uiState.compensacion == compensacion,
                                habilitado = !uiState.aplicando && motivoNoDisponible == null,
                                compacta = true,
                                onClick = {
                                    recogerTeclado()
                                    onFijarCompensacion(compensacion)
                                }
                            )
                        }
                        if (errorCompensacion != null) {
                            Text(
                                text = errorCompensacion,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = EstiloApple.rojo,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }

                    DestinoBarrido.DAR_DE_BAJA -> {
                        CampoTextoBarrido(
                            etiqueta = "Acta o referencia de baja",
                            valor = uiState.acta,
                            onValorChange = onActaChange,
                            marcador = "Ej. ACTA-2026-08",
                            error = errorActa,
                            habilitado = !uiState.aplicando
                        )
                    }

                    DestinoBarrido.CUARENTENA -> {
                        Text(
                            text = "Motivo de la cuarentena",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoSecundario,
                            modifier = Modifier.padding(top = 16.dp, bottom = 7.dp)
                        )
                        SegmentadoMiniBarrido(
                            opciones = MOTIVOS_CUARENTENA_BARRIDO,
                            seleccionado = MOTIVOS_CUARENTENA_BARRIDO.indexOf(uiState.motivoCuarentena)
                                .coerceAtLeast(0),
                            habilitado = !uiState.aplicando,
                            onSeleccionar = { idx ->
                                recogerTeclado()
                                onFijarMotivoCuarentena(MOTIVOS_CUARENTENA_BARRIDO[idx])
                            }
                        )
                    }

                    DestinoBarrido.UNO_POR_UNO -> Text(
                        text = "Se abrirá el primer lote en su ficha. Los demás quedan para revisar en orden.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                        color = EstiloApple.textoSecundario,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                }

                if (errorEstructural != null && uiState.destino != DestinoBarrido.UNO_POR_UNO) {
                    Text(
                        text = errorEstructural,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                        color = EstiloApple.textoSecundario,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
              }

                if (uiState.aplicando) {
                    val progreso = uiState.progreso
                    Column(modifier = Modifier.padding(top = 20.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(EstiloApple.fondoPista)
                        ) {
                            val fraccion = if (progreso != null && progreso.second > 0) {
                                progreso.first.toFloat() / progreso.second.toFloat()
                            } else {
                                0f
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraccion.coerceIn(0f, 1f))
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(EstiloApple.textoTitulo)
                            )
                        }
                        Text(
                            text = if (progreso != null) {
                                "Aplicando lote ${progreso.first} de ${progreso.second}…"
                            } else {
                                "Aplicando…"
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoSecundario,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${if (uiState.seleccionadas.size == 1) "1 lote" else "${uiState.seleccionadas.size} lotes"} · " +
                            fmtCantidad(uiState.unidadesSeleccionadas, ""),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoSecundario
                    )
                    Text(
                        text = fmtMoneda(simboloMoneda, uiState.valorSeleccionado),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoTitulo
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!enDetalle) {
                        BotonTexto(
                            texto = "Cancelar",
                            onClick = { if (!uiState.aplicando) onCancelar() },
                            color = EstiloApple.textoSecundario
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        BotonPastilla(
                            texto = "Continuar",
                            principal = true,
                            habilitado = !uiState.aplicando,
                            onClick = { enDetalle = true }
                        )
                    } else {
                        BotonTexto(
                            texto = "Atrás",
                            onClick = {
                                if (!uiState.aplicando) {
                                    recogerTeclado()
                                    enDetalle = false
                                }
                            },
                            color = EstiloApple.textoSecundario
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        BotonPastilla(
                            texto = textoConfirmarDestino(uiState.destino),
                            principal = true,
                            habilitado = !uiState.aplicando,
                            cargando = uiState.aplicando,
                            onClick = {
                                if (motivoBloqueo == null) {
                                    recogerTeclado()
                                    onConfirmar()
                                } else {
                                    // Recién al intentar confirmar aparecen los
                                    // avisos, cada uno pegado a lo que falta.
                                    intentoConfirmacion = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PanelResultadoBarrido(
    uiState: BarridoVencidosUiState,
    simboloMoneda: String,
    onReintentar: () -> Unit,
    onCerrarResultado: () -> Unit,
    onExportar: () -> Unit,
    onCerrar: () -> Unit
) {
    val aplicadas = uiState.lineas.filter { it.estado == EstadoLineaBarrido.APLICADA }
    val errores = uiState.lineas.count { it.estado == EstadoLineaBarrido.ERROR }
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 10.dp,
        modifier = Modifier
            .fillMaxHeight()
            .widthIn(max = 404.dp)
            .padding(end = 14.dp, top = 14.dp, bottom = 14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Barrido terminado",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    Text(
                        text = "El detalle queda en el Kardex de cada producto.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                        color = EstiloApple.textoSecundario,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                Surface(
                    onClick = onCerrar,
                    color = EstiloApple.fondoPista,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cerrar",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .padding(top = 18.dp)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.verde.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.Check,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(25.dp)
                )
            }

            Column(modifier = Modifier.padding(top = 14.dp)) {
                aplicadas
                    .groupBy { it.destinoAplicado }
                    .entries
                    .sortedBy { it.key?.ordinal ?: 99 }
                    .forEach { (destino, grupo) ->
                        FilaResumenResultado(
                            etiqueta = textoDestinoAplicado(destino),
                            valor = "${grupo.size} ${if (grupo.size == 1) "lote" else "lotes"} · " +
                                fmtMoneda(simboloMoneda, grupo.sumOf { it.valorTotal })
                        )
                    }
                if (uiState.destino == DestinoBarrido.DEVOLVER_PROVEEDOR && aplicadas.isNotEmpty()) {
                    FilaResumenResultado(
                        etiqueta = "Guía",
                        valor = uiState.guia.trim().uppercase()
                    )
                    FilaResumenResultado(
                        etiqueta = "Compensación",
                        valor = uiState.compensacion?.let {
                            BarridoVencidosCalculadora.etiquetaCompensacion(it)
                        } ?: "Sin elegir"
                    )
                }
                if (uiState.destino == DestinoBarrido.DAR_DE_BAJA && aplicadas.isNotEmpty()) {
                    FilaResumenResultado(
                        etiqueta = "Acta",
                        valor = uiState.acta.trim().uppercase()
                    )
                }
                if (errores > 0) {
                    FilaResumenResultado(
                        etiqueta = "Para revisar",
                        valor = "$errores ${if (errores == 1) "lote" else "lotes"}",
                        colorValor = EstiloApple.rojo
                    )
                }
                val enCuarentenaPrevias = uiState.lineas.count { linea ->
                    linea.estado == EstadoLineaBarrido.PENDIENTE && linea.cantidadBloqueada > 0.001
                }
                if (enCuarentenaPrevias > 0 && uiState.destino != DestinoBarrido.CUARENTENA) {
                    FilaResumenResultado(
                        etiqueta = "Ya estaban en cuarentena",
                        valor = "$enCuarentenaPrevias ${if (enCuarentenaPrevias == 1) "lote" else "lotes"}"
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BotonTexto(
                    texto = "Exportar lista",
                    onClick = onExportar,
                    color = EstiloApple.textoSecundario
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (errores > 0) {
                    BotonPastilla(
                        texto = "Reintentar pendientes",
                        destacado = true,
                        cargando = uiState.aplicando,
                        onClick = onReintentar
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                BotonPastilla(
                    texto = "Volver a la lista",
                    principal = true,
                    onClick = onCerrarResultado
                )
            }
        }
    }
}

@Composable
private fun FilaResumenResultado(
    etiqueta: String,
    valor: String,
    colorValor: androidx.compose.ui.graphics.Color = EstiloApple.textoTitulo
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
            color = EstiloApple.textoSecundario,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = colorValor
        )
    }
    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.65f), thickness = 0.5.dp)
}

@Composable
private fun OpcionDestinoBarrido(
    titulo: String,
    detalle: String,
    seleccionado: Boolean,
    habilitado: Boolean,
    compacta: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = habilitado) { onClick() }
            .padding(vertical = if (compacta) 9.dp else 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(23.dp)
                .clip(CircleShape)
                .border(
                    width = 1.6.dp,
                    color = when {
                        seleccionado -> EstiloApple.textoTitulo
                        habilitado -> EstiloApple.separador
                        else -> EstiloApple.bordeTarjeta
                    },
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (seleccionado) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.textoTitulo)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.5.sp,
                    fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (habilitado) EstiloApple.textoTitulo else EstiloApple.textoMuted
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                color = if (habilitado) EstiloApple.textoSecundario else EstiloApple.textoMuted,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.65f), thickness = 0.5.dp)
}

@Composable
private fun CampoTextoBarrido(
    etiqueta: String,
    valor: String,
    onValorChange: (String) -> Unit,
    marcador: String,
    error: String? = null,
    habilitado: Boolean = true
) {
    val focoCampo = remember { FocusRequester() }
    // Cuando el intento de confirmar deja este error visible, el campo
    // recibe el foco y sube sobre el teclado: la ayuda queda donde está el
    // problema, no en otro rincón del panel.
    LaunchedEffect(error) {
        if (error != null) {
            try {
                focoCampo.requestFocus()
            } catch (_: Exception) {
                // Sin foco disponible vuelve el texto de error bajo el campo.
            }
        }
    }
    Column(modifier = Modifier.padding(top = 14.dp)) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = EstiloApple.textoSecundario,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .visibleSobreTeclado(altoCampo = 56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(EstiloApple.fondoPista)
                .border(
                    0.5.dp,
                    if (error != null) EstiloApple.rojo.copy(alpha = 0.55f) else EstiloApple.bordeTarjeta,
                    RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            BasicTextFieldAutoAjustable(
                value = valor,
                onValueChange = onValorChange,
                enabled = habilitado,
                singleLine = true,
                textStyle = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    color = EstiloApple.textoTitulo,
                    fontFeatureSettings = "tnum"
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                decorationBox = { inner ->
                    if (valor.isEmpty()) {
                        Text(
                            text = marcador,
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
                            color = EstiloApple.textoMuted
                        )
                    }
                    inner()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focoCampo)
                    .vioraKeyboard(
                        idCampo = "barrido_${etiqueta.hashCode()}",
                        etiqueta = etiqueta,
                        valorActual = valor,
                        modo = ModoTecladoViora.ALFANUMERICO,
                        habilitado = habilitado,
                        placeholder = marcador,
                        alCambiarValor = onValorChange
                    )
            )
        }
        if (error != null) {
            Text(
                text = error,
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = EstiloApple.rojo,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun SegmentadoMiniBarrido(
    opciones: List<String>,
    seleccionado: Int,
    habilitado: Boolean = true,
    onSeleccionar: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(EstiloApple.fondoPista)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        opciones.forEachIndexed { idx, etiqueta ->
            val activo = idx == seleccionado
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (activo) EstiloApple.fondoTarjeta else EstiloApple.fondoPista)
                    .clickable(enabled = habilitado) { onSeleccionar(idx) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = etiqueta,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.5.sp,
                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = (
                        if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario
                        ).copy(alpha = if (habilitado) 1f else 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun tituloDestinoBarrido(destino: DestinoBarrido): String = when (destino) {
    DestinoBarrido.DEVOLVER_PROVEEDOR -> "Devolver al proveedor"
    DestinoBarrido.DAR_DE_BAJA -> "Dar de baja por vencido"
    DestinoBarrido.CUARENTENA -> "Dejar en cuarentena"
    DestinoBarrido.UNO_POR_UNO -> "Revisar uno por uno"
}

private fun textoConfirmarDestino(destino: DestinoBarrido): String = when (destino) {
    DestinoBarrido.DEVOLVER_PROVEEDOR -> "Confirmar devolución"
    DestinoBarrido.DAR_DE_BAJA -> "Confirmar baja"
    DestinoBarrido.CUARENTENA -> "Dejar en cuarentena"
    DestinoBarrido.UNO_POR_UNO -> "Abrir primero"
}

private fun textoDestinoAplicado(destino: DestinoBarrido?): String = when (destino) {
    DestinoBarrido.DEVOLVER_PROVEEDOR -> "Devueltos al proveedor"
    DestinoBarrido.DAR_DE_BAJA -> "Baja por vencido"
    DestinoBarrido.CUARENTENA -> "En cuarentena"
    DestinoBarrido.UNO_POR_UNO -> "Aplicados"
    null -> "Aplicados"
}

private fun fmtMoneda(simbolo: String, valor: Double): String =
    "$simbolo ${String.format(Locale.US, "%,.2f", valor)}"

private fun fmtCantidad(cantidad: Double, empaque: String): String {
    val numero = if (floor(cantidad) == cantidad) {
        cantidad.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", cantidad).trimEnd('0').trimEnd('.')
    }
    val unidad = empaque.trim()
    return if (unidad.isBlank()) numero else "$numero $unidad"
}
