package com.app.administradorfarmadon.configuracion.metodospago.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.configuracion.metodospago.logica.MetodosPagoUiState
import com.app.administradorfarmadon.configuracion.metodospago.logica.MetodosPagoViewModel
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.configuracion.metodospago.ui.componentes.EmptyTipoPlaceholder
import com.app.administradorfarmadon.configuracion.metodospago.ui.componentes.HeaderMetodosPago
import com.app.administradorfarmadon.configuracion.metodospago.ui.componentes.PanelDetalleTipo
import com.app.administradorfarmadon.configuracion.metodospago.ui.componentes.RielCanalesPagoVertical
import com.app.administradorfarmadon.configuracion.metodospago.ui.componentes.SelectorCanalesPagoHorizontal
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import kotlinx.coroutines.delay

/**
 * Pantalla de Métodos de Cobro y Pago con el aspecto de iOS.
 *
 * Fondo gris agrupado (negro puro en modo oscuro, estilo AMOLED), cabecera con
 * selector de sede, riel de canales de pago a la izquierda y la ficha del canal
 * elegido a la derecha. En teléfono el riel se vuelve una fila de píldoras.
 *
 * @param onBack Callback de navegación hacia atrás.
 * @param viewModel ViewModel de la pantalla.
 */
@Composable
fun MetodosPagoScreen(
    onBack: () -> Unit,
    viewModel: MetodosPagoViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val tecladoViora = LocalVioraKeyboardController.current

    // Al iniciar o cambiar de sucursal, se selecciona el primer tipo si no hay ninguno activo
    LaunchedEffect(state.sucursalConfiguradaId) {
        if (state.seleccionTipoId == null && TIPOS_PAGO_FIJOS.isNotEmpty()) {
            viewModel.seleccionarTipo(TIPOS_PAGO_FIJOS.first().id)
        }
    }

    LaunchedEffect(state.instancias.size) {
        if (state.seleccionTipoId == null && TIPOS_PAGO_FIJOS.isNotEmpty()) {
            viewModel.seleccionarTipo(TIPOS_PAGO_FIJOS.first().id)
        }
    }

    LaunchedEffect(state.mensajeExito) {
        if (state.mensajeExito != null) {
            delay(3500)
            viewModel.limpiarFeedback()
        }
    }

    BackHandler {
        if (tecladoViora?.visible == true) {
            tecladoViora.cerrar()
            focusManager.clearFocus(force = true)
        } else {
            onBack()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
            .despejarTecladoViora(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 820.dp

        Column(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            HeaderMetodosPago(
                sucursales = state.sucursalesVisibles,
                sucursalConfiguradaId = state.sucursalConfiguradaId,
                totalActivas = state.totalActivas,
                onSeleccionarSucursal = { viewModel.seleccionarSucursal(it) },
                onBack = onBack
            )

            state.errorCarga?.let { err ->
                BannerErrorServidor(
                    mensaje = err,
                    onReintentar = { viewModel.reintentarCarga() }
                )
            }

            if (isWide) {
                MetodosPagoContenidoEscritorio(
                    state = state,
                    focusManager = focusManager,
                    keyboard = keyboard,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                MetodosPagoContenidoCompacto(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Banner de error visible honesto para contingencias de conexión o servidor (R3 / R19).
 */
@Composable
private fun BannerErrorServidor(
    mensaje: String,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.rojo.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = EstiloApple.rojo,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = mensaje,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        BotonTexto(
            texto = "Reintentar",
            onClick = onReintentar,
            color = EstiloApple.rojo
        )
    }
}

/**
 * Distribución de dos columnas para dispositivos de pantalla ancha (R23).
 */
@Composable
private fun MetodosPagoContenidoEscritorio(
    state: MetodosPagoUiState,
    focusManager: FocusManager,
    keyboard: SoftwareKeyboardController?,
    viewModel: MetodosPagoViewModel,
    modifier: Modifier = Modifier
) {
    val tipoSeleccionado = state.tipoSeleccionado
    val tecladoViora = LocalVioraKeyboardController.current

    // Las hojas abrazan su contenido: sin fillMaxHeight quedaron vacíos
    // pálidos de alto completo bajo fichas cortas (p. ej. Efectivo).
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .weight(0.36f)
        ) {
            RielCanalesPagoVertical(
                tipos = TIPOS_PAGO_FIJOS,
                tipoSeleccionadoId = tipoSeleccionado?.id,
                instancias = state.instancias,
                cargando = state.cargando,
                onSeleccionarTipo = { tipoId ->
                    focusManager.clearFocus()
                    keyboard?.hide()
                    tecladoViora?.cerrar()
                    viewModel.seleccionarTipo(tipoId)
                }
            )
        }

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            modifier = Modifier
                .weight(0.64f)
        ) {
            if (tipoSeleccionado == null) {
                EmptyTipoPlaceholder()
            } else {
                PanelDetalleTipo(
                    tipo = tipoSeleccionado,
                    cuentaActual = state.cuentaActual,
                    formularioDatos = state.formularioDatos,
                    hayCambiosFormulario = state.hayCambiosFormulario,
                    tipoUnicoActivo = state.cuentaActual?.activa == true,
                    procesandoId = state.procesandoId,
                    mensajeError = state.mensajeError,
                    mensajeExito = state.mensajeExito,
                    onFormularioDatoChanged = viewModel::onFormularioDatoChanged,
                    onGuardarFormulario = viewModel::guardarFormularioActual,
                    onToggleUnico = { activo -> viewModel.setTipoUnicoActivo(tipoSeleccionado.id, activo) }
                )
            }
        }
    }
}

/**
 * Distribución vertical para dispositivos compactos / teléfonos (R23).
 */
@Composable
private fun MetodosPagoContenidoCompacto(
    state: MetodosPagoUiState,
    viewModel: MetodosPagoViewModel,
    modifier: Modifier = Modifier
) {
    val tipoSeleccionado = state.tipoSeleccionado
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val tecladoViora = LocalVioraKeyboardController.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SelectorCanalesPagoHorizontal(
            tipos = TIPOS_PAGO_FIJOS,
            tipoSeleccionadoId = tipoSeleccionado?.id,
            onSeleccionarTipo = {
                focusManager.clearFocus()
                keyboard?.hide()
                tecladoViora?.cerrar()
                viewModel.seleccionarTipo(it)
            }
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (tipoSeleccionado != null) {
                PanelDetalleTipo(
                    tipo = tipoSeleccionado,
                    cuentaActual = state.cuentaActual,
                    formularioDatos = state.formularioDatos,
                    hayCambiosFormulario = state.hayCambiosFormulario,
                    tipoUnicoActivo = state.cuentaActual?.activa == true,
                    procesandoId = state.procesandoId,
                    mensajeError = state.mensajeError,
                    mensajeExito = state.mensajeExito,
                    onFormularioDatoChanged = viewModel::onFormularioDatoChanged,
                    onGuardarFormulario = viewModel::guardarFormularioActual,
                    onToggleUnico = { activo -> viewModel.setTipoUnicoActivo(tipoSeleccionado.id, activo) }
                )
            } else {
                EmptyTipoPlaceholder()
            }
        }
    }
}
