package com.app.administradorfarmadon.facturacion.configuracion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.BarraAccionEstadoFiscal
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.DialogBloqueoGuardando
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.FormularioEmisorContenido
import com.app.administradorfarmadon.facturacion.configuracion.ui.componentes.PanelEstadoFiscal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BarraFichaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Pantalla autónoma histórica para la configuración del emisor fiscal y credenciales de APISUNAT.
 *
 * NOTA ARQUITECTURAL (R4, R6 - Saneamiento de pantalla zombi):
 * Esta pantalla autónoma es un contenedor legacy. En la arquitectura actual de producción,
 * la navegación canónica se realiza hacia `FacturacionElectronicaScreen`, la cual embebe
 * directamente a [ContenidoConfiguracionFiscal] en la pestaña "Emisor Fiscal".
 * Se mantiene anotada como `@Deprecated` por compatibilidad si existiesen accesos directos
 * antiguos, recomendando utilizar la pantalla consolidada de Facturación Electrónica.
 *
 * @param onVolver Callback de retorno a la pantalla previa.
 * @param modifier Modificador de diseño Compose.
 * @param onIrAAuditoria Callback opcional para navegar a la auditoría.
 * @param viewModel ViewModel de configuración fiscal inyectado.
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

    // ── BLINDAJE ANTI-SALIDA ACCIDENTAL: PROHIBIDO RETROCEDER MIENTRAS SE GUARDA ──
    BackHandler(enabled = state.guardando) {
        // Bloqueo estricto del botón físico o gesto atrás de Android mientras corre la verificación
    }

    DialogBloqueoGuardando(visible = state.guardando)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        BarraFichaApple(
            titulo = "Emisor fiscal",
            subtitulo = "Identidad tributaria y credenciales APISUNAT",
            onVolver = onVolver,
            bloqueado = state.guardando
        )
        LineaFina()

        ContenidoConfiguracionFiscal(
            isWide = true,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            onIrAAuditoria = onIrAAuditoria,
            viewModel = viewModel
        )
    }
}

/**
 * Componente activo y reutilizable de configuración del emisor fiscal.
 *
 * COMPONENTE CANÓNICO ACTIVO (R4, R6):
 * Este composable es el componente activo en producción, embebido directamente en la pestaña
 * "Emisor Fiscal" dentro de [FacturacionElectronicaScreen].
 * Ofrece diseño adaptativo responsive:
 * - En pantallas anchas (isWide = true): formulario a la izquierda y estado a la derecha.
 * - En dispositivos compacto: formulario y estado apilados verticalmente con scroll continuo.
 *
 * @param isWide Determina si la presentación es en dos columnas paralelas.
 * @param modifier Modificador de diseño Compose.
 * @param onIrAAuditoria Callback opcional para transferir el foco a la pestaña de auditoría.
 * @param viewModel ViewModel de configuración fiscal inyectado.
 */
@Composable
fun ContenidoConfiguracionFiscal(
    isWide: Boolean,
    modifier: Modifier = Modifier,
    onIrAAuditoria: (() -> Unit)? = null,
    viewModel: FacturacionConfigViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    if (state.cargando && state.formRuc.isBlank()) {
        Box(
            modifier = modifier.fillMaxSize().padding(vertical = 60.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = EstiloApple.acento,
                    modifier = Modifier.size(34.dp),
                    strokeWidth = 3.dp
                )
                Text(
                    "Sincronizando el emisor fiscal…",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                    color = com.app.administradorfarmadon.disenotemaapp.ui.FDColors.TextSecondary
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── AVISOS (iOS) ──
        if (!state.puedeEditar) {
            AvisoApple(
                icono = Icons.Default.Lock,
                colorIcono = EstiloApple.ambar,
                titulo = "Acceso de solo lectura",
                texto = if (!state.esAdmin) {
                    "Solo el dueño o administrador general tiene permiso para configurar el emisor fiscal."
                } else {
                    "La configuración fiscal solo puede modificarse desde la sede principal de la farmacia."
                }
            )
        }

        state.mensajeExito?.let { exito ->
            AvisoApple(
                icono = Icons.Default.CheckCircle,
                colorIcono = EstiloApple.verde,
                titulo = exito,
                accionCerrar = { viewModel.limpiarMensajes() }
            )
        }

        state.mensajeError?.let { error ->
            AvisoApple(
                icono = Icons.Default.ErrorOutline,
                colorIcono = EstiloApple.rojo,
                titulo = error,
                accionCerrar = { viewModel.limpiarMensajes() }
            )
        }

        // ── CUERPO PRINCIPAL: DOS PANELES IGUALES (formulario y estado) ──
        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Panel izquierdo: la ficha del emisor
                Surface(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(scrollState)
                        ) {
                            FormularioEmisorContenido(state = state, viewModel = viewModel)
                        }
                    }
                }

                // Panel derecho: el estado y la acción (misma altura que la ficha)
                Surface(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            PanelEstadoFiscal(state = state, viewModel = viewModel, onIrAAuditoria = onIrAAuditoria)
                        }

                        BarraAccionEstadoFiscal(state = state, viewModel = viewModel)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    FormularioEmisorContenido(state = state, viewModel = viewModel)
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    Column {
                        PanelEstadoFiscal(state = state, viewModel = viewModel, onIrAAuditoria = onIrAAuditoria)
                        BarraAccionEstadoFiscal(state = state, viewModel = viewModel)
                    }
                }
            }
        }
    }
}
