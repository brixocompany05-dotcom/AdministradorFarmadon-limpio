package com.app.administradorfarmadon.configuracion.metodospago.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.configuracion.metodospago.logica.MetodosPagoViewModel
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.configuracion.metodospago.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import kotlinx.coroutines.delay

/**
 * PANTALLA DE MÉTODOS DE COBRO Y PAGO (ENTERPRISE).
 *
 * Diseño serio, ejecutivo y profesional para administradores de farmacia:
 * - Cabecera estructurada con navegación y selector de sede.
 * - Riel izquierdo con canales de pago y badges de presencia.
 * - Panel derecho para la configuración directa de cuentas y switches de POS/Efectivo.
 */
@Composable
fun MetodosPagoScreen(
    onBack: () -> Unit,
    viewModel: MetodosPagoViewModel = viewModel()
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.85f,
            fontScale = currentDensity.fontScale * 0.85f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current

        val tipoSeleccionado = TIPOS_PAGO_FIJOS.firstOrNull { it.id == viewModel.seleccionTipoId }
    val instanciasTipo = viewModel.instancias.filter { it.tipoId == tipoSeleccionado?.id }

    // Al iniciar o cambiar de sucursal, se selecciona el primer tipo si no hay ninguno activo
    LaunchedEffect(viewModel.sucursalConfiguradaId) {
        if (viewModel.seleccionTipoId == null && TIPOS_PAGO_FIJOS.isNotEmpty()) {
            viewModel.seleccionarTipo(TIPOS_PAGO_FIJOS.first().id)
        }
    }

    LaunchedEffect(viewModel.instancias.size) {
        if (viewModel.seleccionTipoId == null && TIPOS_PAGO_FIJOS.isNotEmpty()) {
            viewModel.seleccionarTipo(TIPOS_PAGO_FIJOS.first().id)
        }
    }

    LaunchedEffect(viewModel.mensajeExito) {
        if (viewModel.mensajeExito != null) {
            delay(3500)
            viewModel.limpiarFeedback()
        }
    }

    BackHandler {
        onBack()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(FDColors.Background)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        val isWide = maxWidth >= 880.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FDSpacing.xl, vertical = FDSpacing.lg)
        ) {
            // ── Cabecera Principal ──
            // R1: sin puerta multi solo existe la sede propia — las demás ni se ofrecen.
            val sucursalesVisibles = if (viewModel.puedeConfigurarMultisede) {
                viewModel.sucursales
            } else {
                viewModel.sucursales.filter { it.id == viewModel.sucursalConfiguradaId }
            }
            HeaderMetodosPago(
                sucursales = sucursalesVisibles,
                sucursalConfiguradaId = viewModel.sucursalConfiguradaId,
                totalActivas = viewModel.instancias.count { it.activa },
                onSeleccionarSucursal = { viewModel.seleccionarSucursal(it) },
                onBack = onBack
            )

            Spacer(Modifier.height(FDSpacing.md))

            // Banner de error de carga en servidor
            if (viewModel.errorCarga != null) {
                Surface(
                    color = FDColors.Error.copy(alpha = 0.08f),
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = FDSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        Icon(
                            Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = FDColors.Error,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = viewModel.errorCarga ?: "",
                            style = FDType.Body.copy(fontSize = 13.sp, color = FDColors.Error),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.reintentarCarga() }) {
                            Text(
                                "Reintentar",
                                style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                                color = FDColors.Error
                            )
                        }
                    }
                }
                Spacer(Modifier.height(FDSpacing.sm))
            }

            // ── Área de Trabajo: Riel Izquierdo (Canales) + Panel Derecho (Detalle) ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                ) {
                    // Columna Izquierda: Riel de Canales de Pago (34%)
                    Column(
                        modifier = Modifier
                            .weight(0.34f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                    ) {
                        Surface(
                            color = FDColors.Surface,
                            shape = FDShapes.Large,
                            border = BorderStroke(1.dp, FDColors.Border),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier.padding(FDSpacing.lg),
                                verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
                            ) {
                                Text(
                                    text = "CANALES DE PAGO",
                                    style = FDType.Label.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = FDColors.TextSecondary
                                )

                                if (viewModel.cargando) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 3.dp)
                                    }
                                } else {
                                    LazyColumn(
                                        state = rememberLazyListState(),
                                        verticalArrangement = Arrangement.spacedBy(FDSpacing.xs),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(TIPOS_PAGO_FIJOS, key = { it.id }) { tipo ->
                                            FilaTipoRiel(
                                                tipo = tipo,
                                                totalInstancias = viewModel.instancias.count { it.tipoId == tipo.id },
                                                activasInstancias = viewModel.instancias.count { it.tipoId == tipo.id && it.activa },
                                                seleccionado = tipo.id == tipoSeleccionado?.id,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    keyboard?.hide()
                                                    viewModel.seleccionarTipo(tipo.id)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Columna Derecha: Configuración de la Cuenta Seleccionada (66%)
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Large,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier
                            .weight(0.66f)
                            .fillMaxHeight()
                    ) {
                        if (tipoSeleccionado == null) {
                            EmptyTipoPlaceholder()
                        } else {
                            PanelDetalleTipo(
                                tipo = tipoSeleccionado,
                                instancias = instanciasTipo,
                                esUnico = tipoSeleccionado.unica,
                                tipoUnicoActivo = instanciasTipo.firstOrNull()?.activa == true,
                                procesandoId = viewModel.procesandoId,
                                mensajeError = viewModel.mensajeError,
                                mensajeExito = viewModel.mensajeExito,
                                onAgregar = { datos -> viewModel.agregarInstancia(tipoSeleccionado.id, datos) },
                                onGuardarDatos = { id, datos -> viewModel.guardarDatosInstancia(id, datos) },
                                onSetActiva = { id, activa -> viewModel.setInstanciaActiva(id, activa) },
                                onToggleUnico = { activo -> viewModel.setTipoUnicoActivo(tipoSeleccionado.id, activo) }
                            )
                        }
                    }
                }
            } else {
                // Layout vertical para pantallas estrechas
                Column(
                    modifier = Modifier
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.lg)
                ) {
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Large,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(FDSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                        ) {
                            Text(
                                text = "CANALES DE PAGO",
                                style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                color = FDColors.TextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                            ) {
                                TIPOS_PAGO_FIJOS.forEach { tipo ->
                                    val sel = tipo.id == tipoSeleccionado?.id
                                    Surface(
                                        onClick = { viewModel.seleccionarTipo(tipo.id) },
                                        shape = FDShapes.Medium,
                                        color = if (sel) FDColors.Primary.copy(alpha = 0.12f) else FDColors.InputBackground,
                                        border = BorderStroke(1.dp, if (sel) FDColors.Primary else FDColors.Border)
                                    ) {
                                        Text(
                                            text = tipo.nombre,
                                            style = FDType.Label.copy(fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium),
                                            color = if (sel) FDColors.Primary else FDColors.TextPrimary,
                                            modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Large,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        if (tipoSeleccionado != null) {
                            PanelDetalleTipo(
                                tipo = tipoSeleccionado,
                                instancias = instanciasTipo,
                                esUnico = tipoSeleccionado.unica,
                                tipoUnicoActivo = instanciasTipo.firstOrNull()?.activa == true,
                                procesandoId = viewModel.procesandoId,
                                mensajeError = viewModel.mensajeError,
                                mensajeExito = viewModel.mensajeExito,
                                onAgregar = { datos -> viewModel.agregarInstancia(tipoSeleccionado.id, datos) },
                                onGuardarDatos = { id, datos -> viewModel.guardarDatosInstancia(id, datos) },
                                onSetActiva = { id, activa -> viewModel.setInstanciaActiva(id, activa) },
                                onToggleUnico = { activo -> viewModel.setTipoUnicoActivo(tipoSeleccionado.id, activo) }
                            )
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun HeaderMetodosPago(
    sucursales: List<SucursalCatalogo>,
    sucursalConfiguradaId: String?,
    totalActivas: Int,
    onSeleccionarSucursal: (String) -> Unit,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = FDColors.Surface,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = FDColors.TextPrimary
                    )
                }
            }

            Column {
                Text(
                    "Métodos de Cobro y Pago",
                    style = FDType.Heading2.copy(fontFamily = InterPremium, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    "Configura las cuentas bancarias, billeteras digitales y canales de pago habilitados para tu farmacia",
                    style = FDType.Caption.copy(fontFamily = InterPremium),
                    color = FDColors.TextSecondary
                )
            }
        }

        // Selector de Sede y Resumen de Canales
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            SelectorSucursal(
                sucursales = sucursales,
                sucursalConfiguradaId = sucursalConfiguradaId,
                onSeleccionar = onSeleccionarSucursal
            )

            Surface(
                color = FDColors.Success.copy(alpha = 0.10f),
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = FDColors.Success,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$totalActivas activos",
                        style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.Success
                    )
                }
            }
        }
    }
}
