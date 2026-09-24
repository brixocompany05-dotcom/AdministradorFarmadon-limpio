package com.app.administradorfarmadon.analitica_reportes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.DialogoDetalleVenta
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaViewModel
import com.app.administradorfarmadon.analitica_reportes.modelo.PeriodoAnalitica
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.CabeceraAnaliticaReportes
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.DialogoSelectorMes
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.PestanaAnalitica
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * PANTALLA PRINCIPAL DE ANALÍTICA — Enterprise SaaS 2026.
 *
 * Arquitectura mínima y limpia conectada al ViewModel real (R4/R8/R12).
 */
@Composable
fun AnaliticaReportesScreen(
    onVolver: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: AnaliticaViewModel = viewModel()
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.85f,
            fontScale = currentDensity.fontScale * 0.85f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val s = recordarMedidaAdaptativa()

    val uiState by viewModel.uiState.collectAsState()
    val periodoActivo by viewModel.periodoSeleccionado.collectAsState()
    val mesSeleccionado by viewModel.mesSeleccionado.collectAsState()
    val rangoPersonalizado by viewModel.rangoPersonalizado.collectAsState()
    val sucursalesDisponibles by viewModel.sucursalesDisponibles.collectAsState()
    val sedeSeleccionada by viewModel.sedeSeleccionada.collectAsState()
    val sedeOperativa by viewModel.sedeOperativa.collectAsState()
    val puedeVerMultisede by viewModel.puedeVerMultisede.collectAsState()
    val ventaDetalle by viewModel.ventaSeleccionada.collectAsState()
    val feedbackMsg by viewModel.mensajeFeedback.collectAsState()

    var subSeccionSeleccionada by rememberSaveable { mutableStateOf("RESUMEN") }
    var dialogoMesAbierto by remember { mutableStateOf(false) }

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

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMsg) {
        feedbackMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.limpiarFeedback()
        }
    }

    BackHandler(enabled = true) {
        onVolver()
    }

    Scaffold(
        containerColor = FDColors.Background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // ── 1. CABECERA CON SELECTORES ───────────────────────────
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

            HorizontalDivider(
                color = FDColors.Border.copy(alpha = 0.3f),
                thickness = s.separatorH
            )

            val exitoActual = uiState as? AnaliticaUiState.Exito
            if (exitoActual?.estaActualizando == true) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = FDColors.Primary,
                    trackColor = FDColors.Primary.copy(alpha = 0.12f)
                )
            }

            // ── 2. WORKSPACE PRINCIPAL ESPACIOSO Y DE ALTA DENSIDAD ─────────────
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(FDColors.Background)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                val etiquetaPeriodoVigente = if (uiState is AnaliticaUiState.Exito && (uiState as AnaliticaUiState.Exito).periodoEtiqueta.isNotBlank()) {
                    (uiState as AnaliticaUiState.Exito).periodoEtiqueta
                } else textoPeriodo

                PestanaAnalitica(
                    uiState = uiState,
                    periodo = etiquetaPeriodoVigente,
                    subSeccionSeleccionada = subSeccionSeleccionada,
                    onSeleccionarSubSeccion = { subSeccionSeleccionada = it },
                    sedeNombre = nombreSedeActiva,
                    s = s,
                    onBuscarComprobante = { numero -> viewModel.buscarVentaParaDrillDown(numero) },
                    onVerDetalleVenta = { venta -> viewModel.seleccionarVenta(venta) },
                    onReintentar = { viewModel.recargar() },
                    onSeleccionarSede = { sedeId -> viewModel.seleccionarSede(sedeId) }
                )
            }
        }
    }

    // ── 3. DIÁLOGOS SELECTORES DE FECHA ────────────────────────────────────────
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

    // ── 4. MODAL DE AUDITORÍA / DRILL-DOWN DE VENTA EN VIVO ───────────────────
    if (ventaDetalle != null) {
        val devolucionesActuales = (uiState as? AnaliticaUiState.Exito)?.listaDevoluciones ?: emptyList()
        val listaViva = (uiState as? AnaliticaUiState.Exito)?.listaVentas
        val ventaViva = ventaDetalle?.let { sel -> listaViva?.firstOrNull { it.id == sel.id } } ?: ventaDetalle!!
        DialogoDetalleVenta(
            venta = ventaViva,
            devoluciones = devolucionesActuales,
            onCerrar = { viewModel.cerrarDetalleVenta() }
        )
    }
}
}
