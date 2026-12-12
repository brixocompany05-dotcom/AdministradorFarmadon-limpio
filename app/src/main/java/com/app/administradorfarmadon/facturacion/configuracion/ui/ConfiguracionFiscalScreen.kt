package com.app.administradorfarmadon.facturacion.configuracion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.BarraAccionEstadoFiscal
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.DialogBloqueoGuardando
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.FormularioEmisorContenido
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.PanelEstadoFiscal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BarraFichaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoAccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Lock

/**
 * Pantalla autónoma histórica para la configuración del emisor fiscal y credenciales de APISUNAT.
 */
@Deprecated(
    message = "Usar FacturacionElectronicaScreen (pestaña Emisor Fiscal). ContenidoConfiguracionFiscal es el componente activo embebido.",
    level = DeprecationLevel.WARNING
)
@Composable
fun ConfiguracionFiscalScreen(
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    onIrAAuditoria: (() -> Unit)? = null,
    viewModel: FacturacionConfigViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = state.guardando || controllerViora?.visible == true) {
        if (!state.guardando && controllerViora?.visible == true) {
            controllerViora.cerrar()
            focusManager.clearFocus(force = true)
        }
        // Bloquea salida durante la verificación OSE/APISUNAT.
    }

    DialogBloqueoGuardando(visible = state.guardando)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        BarraFichaApple(
            titulo = "Emisor fiscal",
            subtitulo = "Identidad tributaria y credenciales APISUNAT",
            onVolver = onVolver,
            bloqueado = state.guardando,
            accionSuperior = {
                BotonGuiaDirecta(tutorialId = "config_apisunat")
            }
        )
        LineaFina()

        ContenidoConfiguracionFiscal(
            isWide = true,
            modifier = Modifier.fillMaxSize(),
            onIrAAuditoria = onIrAAuditoria,
            viewModel = viewModel
        )
    }
}

/**
 * Contenido canónico de configuración del emisor fiscal bajo estándar 2026+ (Apple HIG + M3E).
 */
@Composable
fun ContenidoConfiguracionFiscal(
    isWide: Boolean,
    modifier: Modifier = Modifier,
    onIrAAuditoria: (() -> Unit)? = null,
    onIrASoporte: (() -> Unit)? = null,
    viewModel: FacturacionConfigViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    if (state.confirmarCambioRucPendiente) {
        DialogoAccionApple(
            icono = FeatherIcons.AlertTriangle,
            colorIcono = EstiloApple.ambar,
            titulo = "Confirmar cambio de RUC",
            mensaje = "Esta farmacia ya tenía el RUC ${state.emisor?.ruc.orEmpty()} verificado. Cambiar al RUC ${state.formRuc} solo aplica a futuros envíos; tus comprobantes ya emitidos conservarán su historial intacto.",
            onCerrar = { viewModel.cancelarCambioRuc() },
            textoPrincipal = "Confirmar y verificar",
            onPrincipal = { viewModel.confirmarCambioRucYGuardar() },
            textoSecundario = "Cancelar",
            onSecundario = { viewModel.cancelarCambioRuc() }
        )
    }

    if (state.cargando && state.formRuc.isBlank()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(EstiloApple.fondoAgrupado)
                .padding(vertical = 60.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CargaApple(
                    size = 34.dp,
                    strokeWidth = 3.dp,
                    color = EstiloApple.acento
                )
                Text(
                    "Sincronizando el emisor fiscal…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = FDColors.TextSecondary
                )
            }
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .despejarTecladoViora(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1080.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(top = 6.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.puedeEditar) {
                AvisoApple(
                    icono = FeatherIcons.Lock,
                    colorIcono = EstiloApple.ambar,
                    titulo = "Acceso de solo lectura",
                    texto = "Solo el dueño o administrador general tiene permiso para configurar el emisor fiscal de esta sede."
                )
            }

            state.mensajeExito?.let { exito ->
                AvisoApple(
                    icono = FeatherIcons.CheckCircle,
                    colorIcono = EstiloApple.verde,
                    titulo = exito,
                    accionCerrar = { viewModel.limpiarMensajes() }
                )
            }

            state.mensajeError?.let { error ->
                AvisoApple(
                    icono = FeatherIcons.AlertCircle,
                    colorIcono = EstiloApple.rojo,
                    titulo = error,
                    accionCerrar = { viewModel.limpiarMensajes() }
                )
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                        ) {
                            FormularioEmisorContenido(
                                state = state,
                                viewModel = viewModel,
                                onSolicitarAyudaBrixo = onIrASoporte
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight(),
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                PanelEstadoFiscal(
                                    state = state,
                                    viewModel = viewModel,
                                    onIrAAuditoria = onIrAAuditoria,
                                    onIrASoporte = onIrASoporte
                                )
                            }

                            BarraAccionEstadoFiscal(state = state, viewModel = viewModel)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        FormularioEmisorContenido(
                            state = state,
                            viewModel = viewModel,
                            onSolicitarAyudaBrixo = onIrASoporte
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Column {
                            PanelEstadoFiscal(
                                state = state,
                                viewModel = viewModel,
                                onIrAAuditoria = onIrAAuditoria,
                                onIrASoporte = onIrASoporte
                            )
                            BarraAccionEstadoFiscal(state = state, viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}
