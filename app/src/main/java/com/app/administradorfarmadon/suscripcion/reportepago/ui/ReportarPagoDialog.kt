package com.app.administradorfarmadon.suscripcion.reportepago.ui

import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.datos.TecladoPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ComprobanteCompartidoData
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoViewModel
import com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes.*
import kotlinx.coroutines.delay

/**
 * Hoja de reporte y subsanación de pago a BRIXO, con el aspecto de iOS.
 *
 * Orquesta la presentación delegando el estado en [ReportarPagoViewModel] (UDF / SSOT)
 * y los bloques visuales en componentes modulares independientes.
 * Si un envío falla, la vista vuelve arriba sola para mostrar el error.
 * El scroll está coordinado con el teclado para que escribir no lo haga saltar.
 * La hoja sigue el tema de la app: clara de día, negra carbón de noche.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportarPagoDialog(
    dataCompartida: ComprobanteCompartidoData?,
    onDismiss: () -> Unit,
    viewModel: ReportarPagoViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Cuando el envío sale bien, el cuadro se cierra solo tras una despedida breve: la persona
    // ve "listo, tu pago quedó en revisión" y vuelve a su pantalla sin tener que tocar nada más
    // para salir de algo que ya terminó. Antes quedaba frente al mismo formulario.
    LaunchedEffect(uiState.listoParaCerrar) {
        if (uiState.listoParaCerrar) {
            delay(1600)
            onDismiss()
        }
    }

    // Al abrir, si cambió la persona se descarta el borrador ajeno.
    LaunchedEffect(Unit) {
        viewModel.prepararApertura()
    }

    LaunchedEffect(dataCompartida) {
        viewModel.inicializarConDataCompartida(dataCompartida)
    }

    // El cuadro comparte cerebro con la pantalla: al cerrarse se limpia el
    // intento para que reabrirlo muestre un estado fresco, nunca el envío viejo.
    DisposableEffect(Unit) {
        onDispose { viewModel.reiniciarAlCerrar() }
    }

    Dialog(
        onDismissRequest = { if (!uiState.isLoading) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Los insets se manejan a mano (barras + teclado): la decoración no
            // debe consumirlos también, o moverían el contenido dos veces.
            decorFitsSystemWindows = false
        )
    ) {
        AplicarBloqueoTecladoVentana()
        VentanaDialogoSinRedimensionTeclado()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 660.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ReportarPagoCabecera(
                            uiState = uiState,
                            onDismiss = onDismiss
                        )

                        LineaFina()

                        val scrollContenido = rememberScrollState()

                        // Cada envío fallido vuelve arriba solo: el error vive arriba del
                        // formulario y el botón abajo; sin esto, tocar ENVIAR con campos
                        // vacíos parecía no hacer nada.
                        LaunchedEffect(uiState.intentosFallidosEnvio) {
                            if (uiState.intentosFallidosEnvio > 0) {
                                scrollContenido.animateScrollTo(0)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(scrollContenido)
                                // Teclado y scroll coordinados en un solo gesto: sin esto, cada
                                // letra peleaba con el re-medido del diálogo y se veía subir-bajar.
                                .imeNestedScroll(),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (uiState.mostrarExitoAprobacion) {
                                ReportarPagoAprobado(
                                    onEntendido = viewModel::onExitoAprobacionVisto
                                )
                            } else if (uiState.esEnRevision) {
                                ReportarPagoEnRevision(uiState = uiState)
                            } else {
                                ReportarPagoFormulario(
                                    uiState = uiState,
                                    onRecargarDatos = viewModel::recargarDatos,
                                    onLimpiarError = viewModel::onLimpiarError,
                                    onBancoSeleccionado = viewModel::onBancoSeleccionado,
                                    onNumeroOperacionCambiado = viewModel::onNumeroOperacionCambiado,
                                    onNotaAclaratoriaCambiada = viewModel::onNotaAclaratoriaCambiada
                                )
                            }
                        }

                        ReportarPagoAccionesInferior(
                            uiState = uiState,
                            onDismiss = onDismiss,
                            onEnviar = viewModel::enviarPago
                        )
                    }

                    if (uiState.isLoading) {
                        ReportarPagoOverlayCarga()
                    }
                }
            }
        }
    }
}

/**
 * Ventana del diálogo sin redimensionado por teclado.
 *
 * El diálogo ya aparta el contenido del teclado a mano (insets). Si además la
 * ventana se achicara sola, habría dos conductores moviendo lo mismo y el
 * scroll saltaría al escribir. Con modo "no achicar", los insets mandan solos
 * y el teclado con el scroll se mueven coordinados. Con la preferencia de
 * pistola activa no se toca nada (ese modo manda). La ventana del diálogo se
 * destruye al cerrarse, así que no hay nada que restaurar.
 */
@Composable
private fun VentanaDialogoSinRedimensionTeclado() {
    val bloquear by TecladoPrefs.bloquearTecladoFlow.collectAsState()
    val view = LocalView.current
    DisposableEffect(bloquear, view) {
        if (!bloquear) {
            view.ventanaDelDialogo()?.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            )
        }
        onDispose { }
    }
}

/**
 * Ventana del diálogo dueño de una vista, sin salirse a la principal.
 *
 * Sube por los padres hasta el proveedor del diálogo. Si no lo encuentra
 * devuelve null a propósito: jamás se toca la ventana de la app desde acá.
 *
 * @return Ventana del diálogo, o null si no se encontró.
 */
private tailrec fun View.ventanaDelDialogo(): Window? {
    if (this is DialogWindowProvider) return window
    val padre = parent
    if (padre is View) return padre.ventanaDelDialogo()
    return null
}
