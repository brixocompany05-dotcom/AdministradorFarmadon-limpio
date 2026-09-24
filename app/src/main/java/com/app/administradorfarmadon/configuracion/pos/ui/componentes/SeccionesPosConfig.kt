package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDCampoTexto
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.platform.LocalLocale

@Composable
fun HeaderPosConfig(
    sucursales: List<SucursalCatalogo>,
    sucursalSeleccionadaId: String,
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
                    "Reglas de Ventas y Caja",
                    style = FDType.Heading2.copy(fontFamily = InterPremium, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    "Límites de descuentos, manejo de dinero en efectivo y comprobantes de atención",
                    style = FDType.Caption.copy(fontFamily = InterPremium),
                    color = FDColors.TextSecondary
                )
            }
        }

        // Selector de Sede/Local
        if (sucursales.size > 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.xs)
            ) {
                Text("Sede:", style = FDType.Caption, color = FDColors.TextSecondary)
                Spacer(Modifier.width(2.dp))
                sucursales.forEach { sede ->
                    val esSel = sede.id == sucursalSeleccionadaId
                    Surface(
                        onClick = { onSeleccionarSucursal(sede.id) },
                        shape = FDShapes.Medium,
                        color = if (esSel) FDColors.Primary.copy(alpha = 0.12f) else FDColors.Surface,
                        border = BorderStroke(
                            1.dp,
                            if (esSel) FDColors.Primary else FDColors.Border
                        )
                    ) {
                        Text(
                            text = sede.nombre,
                            style = FDType.Label.copy(
                                fontWeight = if (esSel) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            ),
                            color = if (esSel) FDColors.Primary else FDColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SeccionDescuentos(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.Default.Percent,
        titulo = "Descuentos en Mostrador",
        descripcion = "Límites máximos de descuento que puede otorgar la persona de caja directamente al vender."
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            FDCampoTexto(
                valor = state.maxPctStr,
                onValorCambio = { viewModel.onMaxPctChange(it) },
                etiqueta = "Descuento máximo (%)",
                placeholder = "0",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                textoAyuda = "Porcentaje máximo por venta"
            )

            FDCampoTexto(
                valor = state.maxMontoStr,
                onValorCambio = { viewModel.onMaxMontoChange(it) },
                etiqueta = "Monto máximo en descuento (S/)",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                textoAyuda = "Límite en soles por venta"
            )
        }
    }
}

@Composable
fun SeccionCajaYEfectivo(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.Default.PointOfSale,
        titulo = "Control de Dinero y Caja",
        descripcion = "Normas para el retiro de efectivo, entrega de vuelto y modalidad de cierre de turno."
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            FDCampoTexto(
                valor = state.retiroMaxStr,
                onValorCambio = { viewModel.onRetiroMaxChange(it) },
                etiqueta = "Retiro máximo de caja (S/)",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                textoAyuda = "Tope por cada salida manual de dinero"
            )

            FDCampoTexto(
                valor = state.vueltoMaxStr,
                onValorCambio = { viewModel.onVueltoMaxChange(it) },
                etiqueta = "Vuelto máximo permitido (S/)",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                textoAyuda = "Límite de cambio en efectivo"
            )
        }

        Spacer(Modifier.height(FDSpacing.xs))

        // Opción 1: Arqueo a ciegas
        TarjetaSwitchInteractiva(
            titulo = "Cierre de caja a ciegas (Arqueo transparente)",
            descripcion = "La persona de caja declara el dinero en físico que contó sin ver la suma que calculó el sistema.",
            checked = state.entregaCiegaTurno,
            onCheckedChange = { viewModel.onEntregaCiegaTurnoChange(it) }
        )

        Spacer(Modifier.height(FDSpacing.xs))

        // Opción 2: Redondeo a S/ 0.10 en efectivo
        TarjetaSwitchInteractiva(
            titulo = "Redondear el total al cobrar en efectivo (a S/ 0.10)",
            descripcion = "Cuando la venta se paga en efectivo, el total se ajusta al múltiplo de S/ 0.10 más cercano (ej. 12.37 → 12.40). El ticket muestra el ajuste. Si se paga 100% con Yape o tarjeta, no se redondea.",
            checked = state.redondearEfectivo,
            onCheckedChange = { viewModel.onRedondearEfectivoChange(it) }
        )

        // Topes avanzados: colapsados para no estorbar a la botica simple.
        var topesAbiertos by remember { mutableStateOf(false) }
        TextButton(onClick = { topesAbiertos = !topesAbiertos }) {
            Text(
                if (topesAbiertos) "Ocultar topes avanzados" else "Topes avanzados (opcional)",
                style = FDType.Label.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary)
            )
        }
        if (topesAbiertos) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
            ) {
                FDCampoTexto(
                    valor = state.ingresoMaxStr,
                    onValorCambio = { viewModel.onIngresoMaxChange(it) },
                    etiqueta = "Ingreso máximo (S/)",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Tope por ingreso manual"
                )
                FDCampoTexto(
                    valor = state.ajusteMaxStr,
                    onValorCambio = { viewModel.onAjusteMaxChange(it) },
                    etiqueta = "Ajuste máximo (S/)",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Tope por ajuste de cierre"
                )
            }
            Spacer(Modifier.height(FDSpacing.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
            ) {
                FDCampoTexto(
                    valor = state.retiroMaxDiarioStr,
                    onValorCambio = { viewModel.onRetiroMaxDiarioChange(it) },
                    etiqueta = "Retiros por turno (S/)",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Acumulado máximo por turno"
                )
                FDCampoTexto(
                    valor = state.fondoMaxStr,
                    onValorCambio = { viewModel.onFondoMaxChange(it) },
                    etiqueta = "Fondo inicial máximo (S/)",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    textoAyuda = "Tope al abrir turno"
                )
            }
        }
    }
}

@Composable
fun SeccionComprobantesYReceta(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.Default.ReceiptLong,
        titulo = "Comprobantes y Recetas Médicas",
        descripcion = "Opciones de impresión del ticket de venta y validación de medicamentos controlados."
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            FDCampoTexto(
                valor = state.copiasTicketStr,
                onValorCambio = { viewModel.onCopiasTicketChange(it) },
                etiqueta = "Copias de ticket",
                placeholder = "1",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(160.dp),
                textoAyuda = "De 1 a 5 copias impresas"
            )

            FDCampoTexto(
                valor = state.pieTicket,
                onValorCambio = { viewModel.onPieTicketChange(it) },
                etiqueta = "Mensaje al pie del ticket",
                placeholder = "Texto impreso al final",
                modifier = Modifier.weight(1f),
                textoAyuda = "Texto impreso al final del comprobante"
            )
        }

        Spacer(Modifier.height(FDSpacing.xs))

        TarjetaSwitchInteractiva(
            titulo = "Abrir cajón de dinero al cobrar en efectivo",
            descripcion = "Si la venta se paga en efectivo (aunque sea en parte), la impresora abre el cajón al terminar el ticket. Reimprimir un ticket nunca abre el cajón.",
            checked = state.abrirCajonConEfectivo,
            onCheckedChange = { viewModel.onAbrirCajonConEfectivoChange(it) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            FDCampoTexto(
                valor = state.montoMinDocStr,
                onValorCambio = { viewModel.onMontoMinDocChange(it) },
                etiqueta = "Monto para solicitar DNI o RUC (S/)",
                placeholder = "700.00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                textoAyuda = "Desde este total de compra se exige ingresar los datos del cliente"
            )
        }

        Surface(
            color = FDColors.InputBackground,
            shape = FDShapes.Medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = FDSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
            ) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    "Mínimo legal obligado por SUNAT: S/ 700.00. Puedes mantener este monto o elevarlo según tu política interna.",
                    style = FDType.Caption,
                    color = FDColors.TextSecondary
                )
            }
        }

        Spacer(Modifier.height(FDSpacing.xs))

        // Opción: Receta médica
        TarjetaSwitchInteractiva(
            titulo = "Validar receta médica para productos de venta controlada",
            descripcion = "Solicita confirmación a la persona de caja antes de cobrar medicamentos que requieren receta médica.",
            checked = state.exigirConfirmacionReceta,
            onCheckedChange = { viewModel.onExigirConfirmacionRecetaChange(it) }
        )
    }
}

@Composable
fun SeccionDevoluciones(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    TarjetaContenedorSeccion(
        icono = Icons.AutoMirrored.Filled.AssignmentReturn,
        titulo = "Devoluciones",
        descripcion = "Plazo permitido para realizar devoluciones o cambios tras la compra."
    ) {
        FDCampoTexto(
            valor = state.plazoDevolucionDiasStr,
            onValorCambio = { viewModel.onPlazoDevolucionDiasChange(it) },
            etiqueta = "Plazo para aceptar devoluciones (días)",
            placeholder = "0",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(320.dp),
            textoAyuda = "0 = sin límite · Ej.: 7 acepta solo los últimos 7 días"
        )
    }
}


/**
 * Panel de Estado y Guardado enfocado y limpio.
 */
@Composable
fun PanelEstadoYGuardado(
    uiState: PosConfigUiState,
    onGuardar: () -> Unit,
    onAplicarATodas: (() -> Unit)? = null
) {
    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Large,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(FDSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
            ) {
                Icon(
                    Icons.Default.Store,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        "Estado de la Sede",
                        style = FDType.Heading3.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        uiState.sucursalSeleccionadaNombre,
                        style = FDType.Caption,
                        color = FDColors.TextSecondary
                    )
                }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f))

            // Estado de las reglas en esta sede
            if (uiState.existeEnServidor && !uiState.esBorrador) {
                Surface(
                    color = FDColors.Success.copy(alpha = 0.08f),
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(FDSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(FDColors.Success.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = FDColors.Success,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            val fecha = if (uiState.actualizadoEnMs > 0L) {
                                SimpleDateFormat("dd/MM/yyyy HH:mm", LocalLocale.current.platformLocale).format(Date(uiState.actualizadoEnMs))
                            } else "Reciente"
                            Text(
                                "Reglas activas y guardadas",
                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, color = FDColors.Success)
                            )
                            Text(
                                "Guardado por ${uiState.actualizadoPorNombre} el $fecha",
                                style = FDType.Caption,
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
            } else {
                Surface(
                    color = FDColors.Warning.copy(alpha = 0.08f),
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(FDSpacing.md),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(FDColors.Warning.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = FDColors.Warning,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Cambios sin guardar",
                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, color = FDColors.Warning)
                            )
                            Text(
                                "Para activar estos límites en esta sede, presiona 'Guardar reglas de esta sede'.",
                                style = FDType.Caption,
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(FDSpacing.xs))

            FDBotonPrimario(
                texto = if (uiState.guardando) "Guardando..." else "Guardar reglas de esta sede",
                icono = Icons.Default.Save,
                onClick = onGuardar,
                habilitado = !uiState.guardando && !uiState.aplicandoATodas,
                modifier = Modifier.fillMaxWidth()
            )

            if (onAplicarATodas != null && uiState.sucursales.size > 1) {
                OutlinedButton(
                    onClick = onAplicarATodas,
                    enabled = !uiState.guardando && !uiState.aplicandoATodas,
                    shape = FDShapes.Small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Icon(
                        Icons.Default.CopyAll,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (uiState.aplicandoATodas) "Aplicando..." else "Aplicar a todas las sedes",
                        style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.Primary
                    )
                }
            }
        }
    }
}
