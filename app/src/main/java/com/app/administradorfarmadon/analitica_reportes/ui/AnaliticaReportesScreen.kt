package com.app.administradorfarmadon.analitica_reportes.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.width
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.DialogoDetalleVenta
import com.app.administradorfarmadon.analitica_reportes.datos.ExportadorAnaliticaCsv
import com.app.administradorfarmadon.analitica_reportes.datos.TipoReporteAnalitica
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaViewModel
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.DialogoSelectorMes
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.SeccionReporteMensual
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.TableroAnaliticaUnico
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.VistaReporteMensualUnico
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * PANTALLA PRINCIPAL DE ANALÍTICA Y REPORTES, con el lenguaje visual de iOS.
 *
 * Fondo gris agrupado, cabecera con título grande y una barra de selectores
 * (sección, sede y período) que se abren en menús flotantes. Debajo, la
 * sección elegida: cada una es un tablero de tarjetas blancas con sus datos
 * reales, sin recargones ni cajas de Android.
 *
 * @param onVolver Aviso al cerrar el módulo.
 * @param modifier Modificador del contenedor.
 * @param viewModel ViewModel de analítica.
 */
@Composable
fun AnaliticaReportesScreen(
    onVolver: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AnaliticaViewModel = viewModel()
) {
    val context = LocalContext.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val periodoActivo by viewModel.periodoSeleccionado.collectAsStateWithLifecycle()
    val mesSeleccionado by viewModel.mesSeleccionado.collectAsStateWithLifecycle()
    val sucursalesDisponibles by viewModel.sucursalesDisponibles.collectAsStateWithLifecycle()
    val sedeSeleccionada by viewModel.sedeSeleccionada.collectAsStateWithLifecycle()
    val puedeVerMultisede by viewModel.puedeVerMultisede.collectAsStateWithLifecycle()
    val ventaDetalle by viewModel.ventaSeleccionada.collectAsStateWithLifecycle()
    val feedbackMsg by viewModel.mensajeFeedback.collectAsStateWithLifecycle()

    // Al volver a primer plano tras una pausa real, los agregados se
    // recalculan: vender en el POS no debe dejar los reportes viejos.
    val lifecycleOwnerAnalitica = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwnerAnalitica) {
        var estuvoEnPausa = false
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> estuvoEnPausa = true
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> if (estuvoEnPausa) {
                    estuvoEnPausa = false
                    viewModel.recargar()
                }
                else -> Unit
            }
        }
        lifecycleOwnerAnalitica.lifecycle.addObserver(observer)
        onDispose { lifecycleOwnerAnalitica.lifecycle.removeObserver(observer) }
    }

    var dialogoMesAbierto by remember { mutableStateOf(false) }
    var menuSedeAbierto by remember { mutableStateOf(false) }
    var enReportes by remember { mutableStateOf(false) }
    var seccionReporteInicial by remember { mutableStateOf<SeccionReporteMensual?>(null) }
    var avisoFeedback by remember { mutableStateOf<String?>(null) }

    val calHoy = remember { java.util.Calendar.getInstance(AnaliticaViewModel.TIMEZONE_LIMA) }
    val anioHoy = calHoy.get(java.util.Calendar.YEAR)
    val mesHoy = calHoy.get(java.util.Calendar.MONTH) + 1
    val anioActivo = mesSeleccionado?.first ?: anioHoy
    val mesActivo = mesSeleccionado?.second ?: mesHoy

    val nombresMeses = remember {
        listOf("Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre")
    }
    val textoPeriodo = "${nombresMeses.getOrElse(mesActivo - 1) { "$mesActivo" }} $anioActivo"

    val nombreSedeActiva =
        sucursalesDisponibles.find { it.id == sedeSeleccionada }?.nombre ?: "Sede"
    val mostrarSelectorSede = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
        .hayOtrasSedesOperativas(puedeVerMultisede, sucursalesDisponibles.size)

    LaunchedEffect(feedbackMsg) {
        feedbackMsg?.let {
            avisoFeedback = it
            viewModel.limpiarFeedback()
            delay(4000)
            avisoFeedback = null
        }
    }

    BackHandler(enabled = true) {
        when {
            ventaDetalle != null -> viewModel.cerrarDetalleVenta()
            dialogoMesAbierto -> dialogoMesAbierto = false
            enReportes -> enReportes = false
            else -> onVolver()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoLienzoInterior)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val esAncho = maxWidth >= 840.dp
        val exitoActual = uiState as? AnaliticaUiState.Exito

        Column(modifier = Modifier.fillMaxSize()) {
            // ── 1. BARRA SUPERIOR LIMPIA: ANALÍTICA | REPORTES + MES ACTUAL ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    TabSeccionAnalitica(
                        etiqueta = "Analítica",
                        activo = !enReportes,
                        onClick = { enReportes = false }
                    )
                    TabSeccionAnalitica(
                        etiqueta = "Reportes",
                        activo = enReportes,
                        onClick = {
                            seccionReporteInicial = null
                            enReportes = true
                        }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BotonGuiaDirecta(tutorialId = "analitica_reportes")

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple { dialogoMesAbierto = true }
                            .padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Elegir mes",
                            tint = EstiloApple.textoTitulo,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = textoPeriodo,
                            color = EstiloApple.textoTitulo,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    if (mostrarSelectorSede) {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .toqueApple { menuSedeAbierto = true }
                                    .padding(horizontal = 14.dp)
                            ) {
                                Icon(Icons.Rounded.Storefront, null, tint = EstiloApple.textoTitulo, modifier = Modifier.size(16.dp))
                                Text(nombreSedeActiva, color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                            DropdownMenu(
                                expanded = menuSedeAbierto,
                                onDismissRequest = { menuSedeAbierto = false },
                                containerColor = EstiloApple.fondoTarjeta,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                sucursalesDisponibles.forEach { s ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = s.nombre,
                                                color = if (s.id == sedeSeleccionada) EstiloApple.acento else EstiloApple.textoTitulo,
                                                fontWeight = if (s.id == sedeSeleccionada) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            menuSedeAbierto = false
                                            viewModel.seleccionarSede(s.id)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple(enabled = exitoActual?.estaActualizando != true) { viewModel.recargar() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (exitoActual?.estaActualizando == true) {
                            CargaApple(size = 16.dp, strokeWidth = 2.dp, color = EstiloApple.textoTitulo)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar", tint = EstiloApple.textoTitulo, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            // ── 2. AVISO DE LA OPERACIÓN ──
            AnimatedVisibility(
                visible = avisoFeedback != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                avisoFeedback?.let { mensaje ->
                    AvisoApple(
                        icono = Icons.Default.CheckCircle,
                        colorIcono = EstiloApple.verde,
                        titulo = mensaje
                    )
                }
            }

            // ── 3. TABLERO EJECUTIVO ÚNICO O REPORTE MENSUAL CONSOLIDADO ──
            if (enReportes && exitoActual != null) {
                VistaReporteMensualUnico(
                    estado = exitoActual,
                    periodoEtiqueta = textoPeriodo,
                    seccionInicial = seccionReporteInicial,
                    onExportarCsv = { seccion ->
                        val res = ExportadorAnaliticaCsv.exportarSeccionReporte(
                            context = context,
                            seccion = seccion,
                            estado = exitoActual,
                            sedeNombre = nombreSedeActiva,
                            periodoEtiqueta = textoPeriodo
                        )
                        res.onSuccess { archivo ->
                            avisoFeedback = "Reporte listo: $archivo"
                        }.onFailure { err ->
                            avisoFeedback = err.message ?: "No se pudo exportar el reporte"
                        }
                    },
                    onVerDetalleVenta = { venta -> viewModel.seleccionarVenta(venta) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                TableroAnaliticaUnico(
                    uiState = uiState,
                    monedaSimbolo = exitoActual?.monedaSimbolo ?: "S/",
                    esAncho = esAncho,
                    onReintentar = { viewModel.recargar() },
                    onAbrirReporte = { tipo ->
                        seccionReporteInicial = when (tipo) {
                            TipoReporteAnalitica.CIERRES_CAJA -> SeccionReporteMensual.CAJAS
                            TipoReporteAnalitica.VENTAS_COMPROBANTES -> SeccionReporteMensual.VENTAS
                            TipoReporteAnalitica.COMPRAS_PROVEEDORES -> SeccionReporteMensual.COMPRAS
                            TipoReporteAnalitica.FIADOS -> SeccionReporteMensual.FIADOS
                            else -> SeccionReporteMensual.RESUMEN
                        }
                        enReportes = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }

        // ── DETALLE DE VENTA EN MARCO DE TRABAJO (SIN TAPAR EL SIDEBAR) ──
        if (ventaDetalle != null) {
            val devolucionesActuales = (uiState as? AnaliticaUiState.Exito)?.listaDevoluciones ?: emptyList()
            val listaViva = (uiState as? AnaliticaUiState.Exito)?.listaVentas
            val ventaViva = ventaDetalle?.let { sel -> listaViva?.firstOrNull { it.id == sel.id } } ?: ventaDetalle!!
            val monedaSimbolo = (uiState as? AnaliticaUiState.Exito)?.monedaSimbolo ?: "S/"
            DialogoDetalleVenta(
                venta = ventaViva,
                devoluciones = devolucionesActuales,
                monedaSimbolo = monedaSimbolo,
                onCerrar = { viewModel.cerrarDetalleVenta() }
            )
        }
    }

    // ── 4. SELECTOR DE MES ESPECÍFICO ──
    if (dialogoMesAbierto) {
        DialogoSelectorMes(
            anioInicial = mesSeleccionado?.first ?: 0,
            mesInicial = mesSeleccionado?.second ?: 0,
            onDismiss = { dialogoMesAbierto = false },
            onConfirmar = { anio, mes ->
                viewModel.seleccionarMesEspecifico(anio, mes)
                dialogoMesAbierto = false
            }
        )
    }
}

@Composable
private fun TabSeccionAnalitica(
    etiqueta: String,
    activo: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .toqueApple(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = etiqueta,
            color = if (activo) EstiloApple.acento else EstiloApple.textoSecundario,
            fontSize = 15.sp,
            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
        )
        Box(
            modifier = Modifier
                .width(if (activo) 24.dp else 0.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(if (activo) EstiloApple.acento else Color.Transparent)
        )
    }
}
