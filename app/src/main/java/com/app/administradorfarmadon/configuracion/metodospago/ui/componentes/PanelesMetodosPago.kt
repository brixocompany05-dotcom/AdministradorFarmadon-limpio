package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.CampoTipoPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TipoPagoFijo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDCampoTexto
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * Fila interactiva para la columna izquierda de canales de pago.
 */
@Composable
fun FilaTipoRiel(
    tipo: TipoPagoFijo,
    totalInstancias: Int,
    activasInstancias: Int,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val fondo = if (seleccionado) tipo.colorMarca.copy(alpha = 0.08f) else FDColors.Surface
    val borde = if (seleccionado) tipo.colorMarca else FDColors.Border.copy(alpha = 0.6f)

    Surface(
        onClick = onClick,
        shape = FDShapes.Medium,
        color = fondo,
        border = BorderStroke(1.dp, borde),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = FDSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tipo.colorMarca.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    tipo.icono,
                    contentDescription = null,
                    tint = tipo.colorMarca,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    tipo.nombre,
                    style = FDType.Body.copy(
                        fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val textoEstado = if (tipo.unica) {
                    if (activasInstancias > 0) "Habilitado en mostrador" else "Desactivado"
                } else if (totalInstancias > 0) {
                    "$totalInstancias cuenta(s) registrada(s)"
                } else {
                    "Sin datos configurados"
                }

                Text(
                    textoEstado,
                    style = FDType.Caption,
                    color = if (tipo.unica && activasInstancias > 0) FDColors.Success else FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (activasInstancias > 0 || totalInstancias > 0) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (activasInstancias > 0) FDColors.Success else FDColors.Border)
                )
            }
        }
    }
}

/**
 * Panel derecho con los detalles del canal de pago seleccionado.
 */
@Composable
fun PanelDetalleTipo(
    tipo: TipoPagoFijo,
    instancias: List<InstanciaPago>,
    esUnico: Boolean,
    tipoUnicoActivo: Boolean,
    procesandoId: String?,
    mensajeError: String?,
    mensajeExito: String?,
    onAgregar: (Map<String, String>) -> Unit,
    onGuardarDatos: (String, Map<String, String>) -> Unit,
    onSetActiva: (String, Boolean) -> Unit,
    onToggleUnico: (Boolean) -> Unit
) {
    val scrollState = rememberScrollState()
    val cuentaActual = instancias.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(FDSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(FDSpacing.lg)
    ) {
        // Cabecera del canal
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(tipo.colorMarca.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    tipo.icono,
                    contentDescription = null,
                    tint = tipo.colorMarca,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    tipo.nombre,
                    style = FDType.Heading2.copy(
                        fontFamily = InterPremium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    tipo.descripcion,
                    style = FDType.Caption.copy(fontFamily = InterPremium),
                    color = FDColors.TextSecondary
                )
            }
        }

        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

        // Banners de feedback de error o éxito
        mensajeError?.let {
            Surface(
                color = FDColors.Error.copy(alpha = 0.08f),
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(FDSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                ) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = FDColors.Error, modifier = Modifier.size(18.dp))
                    Text(
                        it,
                        style = FDType.Body.copy(fontSize = 13.sp, color = FDColors.Error),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        mensajeExito?.let {
            Surface(
                color = FDColors.Success.copy(alpha = 0.08f),
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(FDSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = FDColors.Success, modifier = Modifier.size(18.dp))
                    Text(
                        it,
                        style = FDType.Body.copy(fontSize = 13.sp, color = FDColors.Success),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Tarjeta explicativa del canal
        Surface(
            color = tipo.colorMarca.copy(alpha = 0.04f),
            shape = FDShapes.Medium,
            border = BorderStroke(1.dp, tipo.colorMarca.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (esUnico) {
                    "Este medio de pago funciona directamente en el mostrador. Al activarlo, el personal de caja podrá registrar pagos usando este canal."
                } else {
                    "Registra los datos oficiales de cobro (número de teléfono, CCI o titular) para que el personal de caja valide las transferencias de los clientes en esta sede."
                },
                modifier = Modifier.padding(FDSpacing.md),
                style = FDType.Caption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = FDColors.TextSecondary
            )
        }

        if (esUnico) {
            PanelTipoUnico(
                tipo = tipo,
                activo = tipoUnicoActivo,
                procesando = procesandoId != null,
                onToggle = onToggleUnico
            )
        } else {
            FormularioCampos(
                tipo = tipo,
                valoresIniciales = cuentaActual?.datos ?: emptyMap(),
                procesando = if (cuentaActual != null) procesandoId == "datos-${cuentaActual.id}" else procesandoId == "nueva-${tipo.id}",
                onGuardar = { datos ->
                    if (cuentaActual != null) {
                        onGuardarDatos(cuentaActual.id, datos)
                    } else {
                        onAgregar(datos)
                    }
                }
            )
        }
    }
}

/**
 * Formulario para ingresar datos de cuentas (Yape, Plin, BCP, BBVA, Interbank, etc.).
 */
@Composable
fun FormularioCampos(
    tipo: TipoPagoFijo,
    valoresIniciales: Map<String, String>,
    procesando: Boolean,
    onGuardar: (Map<String, String>) -> Unit
) {
    val campos = tipo.campos
    val estadoValores = remember(tipo.id, valoresIniciales) {
        mutableStateOf(valoresIniciales.toMutableMap())
    }
    val valores = estadoValores.value
    val hayCambios = valores != valoresIniciales

    Surface(
        color = FDColors.InputBackground,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(FDSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Text(
                if (valoresIniciales.isEmpty()) "Datos de Cobro · ${tipo.nombre}" else "Editar Datos · ${tipo.nombre}",
                style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )

            if (campos.isEmpty()) {
                Text(
                    "Este tipo de pago funciona por referencia y no requiere datos adicionales obligatorios.",
                    style = FDType.Caption,
                    color = FDColors.TextSecondary
                )
            } else {
                val columnas = if (campos.size == 1) listOf(campos) else campos.chunked(2)
                columnas.forEach { fila ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        fila.forEach { campo ->
                            Box(modifier = Modifier.weight(1f)) {
                                FDCampoTexto(
                                    valor = valores[campo.id] ?: "",
                                    onValorCambio = { nuevo ->
                                        val limpio = if (campo.esNumerico) nuevo.filter { it.isDigit() || it == ' ' || it == '-' } else nuevo
                                        estadoValores.value = estadoValores.value.toMutableMap().apply {
                                            this[campo.id] = limpio
                                        }
                                    },
                                    etiqueta = campo.etiqueta,
                                    placeholder = campo.placeholder,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (campo.esNumerico) KeyboardType.Number else KeyboardType.Text
                                    ),
                                    habilitado = !procesando,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(FDSpacing.xs))

            FDBotonPrimario(
                texto = if (procesando) "Guardando..." else "Guardar configuración de pago",
                icono = Icons.Default.Save,
                onClick = { onGuardar(valores.toMap()) },
                habilitado = !procesando && hayCambios,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Panel para canales únicos como Efectivo o Tarjeta POS.
 */
@Composable
fun PanelTipoUnico(
    tipo: TipoPagoFijo,
    activo: Boolean,
    procesando: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        onClick = { if (!procesando) onToggle(!activo) },
        shape = FDShapes.Medium,
        color = if (activo) tipo.colorMarca.copy(alpha = 0.04f) else FDColors.InputBackground,
        border = BorderStroke(
            1.dp,
            if (activo) tipo.colorMarca.copy(alpha = 0.35f) else FDColors.Border.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(FDSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = FDSpacing.md),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (activo) "Habilitado en esta sede" else "Desactivado en esta sede",
                    style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                    color = if (activo) FDColors.Success else FDColors.TextPrimary
                )
                Text(
                    text = if (activo) {
                        "Disponible para cobrar ventas y registrar pagos en mostrador."
                    } else {
                        "No aparecerá como opción de cobro en la caja hasta que lo actives."
                    },
                    style = FDType.Caption,
                    color = FDColors.TextSecondary
                )
            }

            Switch(
                checked = activo,
                onCheckedChange = onToggle,
                enabled = !procesando,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = tipo.colorMarca,
                    checkedTrackColor = tipo.colorMarca.copy(alpha = 0.3f)
                )
            )
        }
    }
}

/**
 * Estado vacío cuando no hay ningún tipo seleccionado.
 */
@Composable
fun EmptyTipoPlaceholder() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(FDColors.Primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Payments,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                "Selecciona un canal de pago",
                style = FDType.Heading3.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                color = FDColors.TextPrimary
            )
            Text(
                "Elige una opción del menú izquierdo para configurar sus datos de cobro.",
                style = FDType.Caption,
                color = FDColors.TextSecondary
            )
        }
    }
}
