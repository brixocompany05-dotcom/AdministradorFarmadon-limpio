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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.DialogoDetalleVenta
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaViewModel
import com.app.administradorfarmadon.analitica_reportes.modelo.PeriodoAnalitica
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.CabeceraAnaliticaReportes
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.DialogoSelectorMes
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.PestanaAnalitica
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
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
    val s = recordarMedidaAdaptativa()

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val periodoActivo by viewModel.periodoSeleccionado.collectAsStateWithLifecycle()
    val mesSeleccionado by viewModel.mesSeleccionado.collectAsStateWithLifecycle()
    val rangoPersonalizado by viewModel.rangoPersonalizado.collectAsStateWithLifecycle()
    val sucursalesDisponibles by viewModel.sucursalesDisponibles.collectAsStateWithLifecycle()
    val sedeSeleccionada by viewModel.sedeSeleccionada.collectAsStateWithLifecycle()
    val sedeOperativa by viewModel.sedeOperativa.collectAsStateWithLifecycle()
    val puedeVerMultisede by viewModel.puedeVerMultisede.collectAsStateWithLifecycle()
    val ventaDetalle by viewModel.ventaSeleccionada.collectAsStateWithLifecycle()
    val feedbackMsg by viewModel.mensajeFeedback.collectAsStateWithLifecycle()

    var subSeccionSeleccionada by rememberSaveable { mutableStateOf("RESUMEN") }
    var dialogoMesAbierto by remember { mutableStateOf(false) }
    var avisoFeedback by remember { mutableStateOf<String?>(null) }

    val textoPeriodo = when (periodoActivo) {
        PeriodoAnalitica.MES -> {
            if (mesSeleccionado != null) {
                val nombresMeses = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Set", "Oct", "Nov", "Dic")
                "Mes: ${nombresMeses.getOrElse(mesSeleccionado!!.second - 1) { "${mesSeleccionado!!.second}" }} ${mesSeleccionado!!.first}"
            } else "Mes Específico"
        }
        PeriodoAnalitica.PERSONALIZADO -> {
            if (rangoPersonalizado != null) {
                val sdf = SimpleDateFormat("dd/MM/yy", Locale.US).apply { timeZone = AnaliticaViewModel.TIMEZONE_LIMA }
                "${sdf.format(Date(rangoPersonalizado!!.first))} - ${sdf.format(Date(rangoPersonalizado!!.second))}"
            } else "Personalizado"
        }
        else -> periodoActivo.label
    }

    // Sede EN VISTA (una sola, jamás "TODAS"): ver no es operar.
    val nombreSedeActiva =
        sucursalesDisponibles.find { it.id == sedeSeleccionada }?.nombre ?: "Sede"
    // El selector SOLO existe si es real: plan multi + más de una creada.
    val mostrarSelectorSede = puedeVerMultisede && sucursalesDisponibles.size > 1
    // Viendo otra sede: se avisa para jamás confundirlo con operar ahí.
    val viendoOtraSede = sedeSeleccionada.isNotBlank() &&
        sedeOperativa.isNotBlank() && sedeSeleccionada != sedeOperativa
    val nombreSedeOperativa =
        sucursalesDisponibles.find { it.id == sedeOperativa }?.nombre ?: "tu sede"

    // El aviso informa y se va solo: no persigue ni tapa la pantalla.
    LaunchedEffect(feedbackMsg) {
        feedbackMsg?.let {
            avisoFeedback = it
            viewModel.limpiarFeedback()
            delay(4000)
            avisoFeedback = null
        }
    }

    BackHandler(enabled = true) {
        onVolver()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── 1. CABECERA iOS ──
            val fuentesFallidas = (uiState as? AnaliticaUiState.Exito)?.fuentesFallidas ?: emptyMap()
            CabeceraAnaliticaReportes(
                nombreSedeActiva = nombreSedeActiva,
                sedeSeleccionada = sedeSeleccionada,
                sucursalesDisponibles = sucursalesDisponibles,
                mostrarSelectorSede = mostrarSelectorSede,
                viendoOtraSede = viendoOtraSede,
                nombreSedeOperativa = nombreSedeOperativa,
                onSeleccionarSede = { viewModel.seleccionarSede(it) },
                subSeccionSeleccionada = subSeccionSeleccionada,
                onSeleccionarSubSeccion = { subSeccionSeleccionada = it },
                periodoActivo = periodoActivo,
                textoPeriodo = textoPeriodo,
                onSeleccionarPeriodo = { viewModel.seleccionarPeriodo(it) },
                onAbrirDialogoMes = { dialogoMesAbierto = true },
                fuentesFallidas = fuentesFallidas,
                onReintentar = { viewModel.recargar() }
            )

            // ── 2. AVISO DE LA OPERACIÓN ──
            AnimatedVisibility(
                visible = avisoFeedback != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(140)),
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                avisoFeedback?.let { mensaje ->
                    AvisoApple(
                        icono = Icons.Default.CheckCircle,
                        colorIcono = EstiloApple.verde,
                        titulo = mensaje
                    )
                }
            }

            // ── 3. BARRA DE ACTUALIZACIÓN (solo si hay algo nuevo) ──
            val exitoActual = uiState as? AnaliticaUiState.Exito
            if (exitoActual?.estaActualizando == true) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = EstiloApple.acento,
                    trackColor = EstiloApple.acento.copy(alpha = 0.12f)
                )
            }

            // ── 4. CONTENIDO DE LA SECCIÓN ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                val etiquetaPeriodoVigente = if (exitoActual != null && exitoActual.periodoEtiqueta.isNotBlank()) {
                    exitoActual.periodoEtiqueta
                } else {
                    textoPeriodo
                }

                val monedaSimbolo = exitoActual?.monedaSimbolo ?: "S/"

                PestanaAnalitica(
                    uiState = uiState,
                    periodo = etiquetaPeriodoVigente,
                    subSeccionSeleccionada = subSeccionSeleccionada,
                    onSeleccionarSubSeccion = { subSeccionSeleccionada = it },
                    sedeNombre = nombreSedeActiva,
                    s = s,
                    monedaSimbolo = monedaSimbolo,
                    onBuscarComprobante = { numero -> viewModel.buscarVentaParaDrillDown(numero) },
                    onVerDetalleVenta = { venta -> viewModel.seleccionarVenta(venta) },
                    onReintentar = { viewModel.recargar() },
                    onSeleccionarSede = { sedeId -> viewModel.seleccionarSede(sedeId) },
                    onSeleccionarFacturaCompra = { factura -> viewModel.seleccionarFacturaCompra(factura.id) },
                    onCerrarDetalleFacturaCompra = { viewModel.cerrarDetalleFacturaCompra() }
                )
            }
        }
    }

    // ── 5. DIÁLOGO SELECTOR DE MES (tarjeta flotante de iPadOS) ──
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

    // ── 6. DETALLE DE LA VENTA (auditoría en vivo) ──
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
