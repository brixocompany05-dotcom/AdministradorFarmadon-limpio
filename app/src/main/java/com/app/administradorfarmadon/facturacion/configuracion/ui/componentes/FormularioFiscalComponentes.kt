package com.app.administradorfarmadon.facturacion.configuracion.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigUiState
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel

@Composable
fun FDCampoEntradaSerio(
    valor: String,
    onValorCambio: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    iconoInicio: ImageVector? = null,
    iconoFin: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    habilitado: Boolean = true,
    esError: Boolean = false,
    textoAyuda: String? = null,
    textoError: String? = null
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = etiqueta,
            style = FDType.Label.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            ),
            color = if (esError) FDColors.Error else FDColors.TextSecondary
        )

        OutlinedTextField(
            value = valor,
            onValueChange = onValorCambio,
            placeholder = {
                if (placeholder.isNotBlank()) {
                    Text(
                        text = placeholder,
                        style = FDType.BodySmall.copy(fontSize = 12.5.sp),
                        color = FDColors.TextTertiary
                    )
                }
            },
            leadingIcon = iconoInicio?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        tint = if (valor.isNotBlank()) FDColors.Primary else FDColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            trailingIcon = iconoFin,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            singleLine = true,
            enabled = habilitado,
            isError = esError,
            textStyle = FDType.Body.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = FDColors.TextPrimary
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (esError) FDColors.Error else FDColors.Primary,
                unfocusedBorderColor = if (esError) FDColors.Error else FDColors.Border,
                focusedContainerColor = FDColors.Background,
                unfocusedContainerColor = FDColors.Background,
                disabledContainerColor = FDColors.Background.copy(alpha = 0.5f),
                focusedTextColor = FDColors.TextPrimary,
                unfocusedTextColor = FDColors.TextPrimary,
                disabledTextColor = FDColors.TextTertiary
            ),
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 42.dp)
        )

        val msj = textoError ?: textoAyuda
        if (!msj.isNullOrBlank()) {
            Text(
                text = msj,
                style = FDType.Caption.copy(fontSize = 10.5.sp),
                color = if (esError) FDColors.Error else FDColors.TextTertiary
            )
        }
    }
}

@Composable
fun SelectorModoBoton(
    titulo: String,
    subtitulo: String,
    seleccionado: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (seleccionado) FDColors.Primary else FDColors.Border
    val bgColor = if (seleccionado) FDColors.PrimarySubtle else FDColors.Background

    Surface(
        onClick = { if (enabled) onClick() },
        color = bgColor,
        shape = RoundedCornerShape(0.dp),
        border = BorderStroke(if (seleccionado) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(FDSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
            ) {
                RadioButton(
                    selected = seleccionado,
                    onClick = { if (enabled) onClick() },
                    enabled = enabled,
                    colors = RadioButtonDefaults.colors(selectedColor = FDColors.Primary)
                )
                Text(
                    text = titulo,
                    style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold),
                    color = if (seleccionado) FDColors.Primary else FDColors.TextPrimary
                )
            }
            Text(
                text = subtitulo,
                style = FDType.Caption.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.padding(start = 32.dp)
            )
        }
    }
}

@Composable
fun FilaRequisitoItem(cumplido: Boolean, texto: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FDSpacing.xs)
    ) {
        Icon(
            imageVector = if (cumplido) Icons.Default.Check else Icons.Default.Close,
            contentDescription = null,
            tint = if (cumplido) FDColors.Success else FDColors.Error,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = texto,
            style = FDType.Caption,
            color = if (cumplido) FDColors.TextSecondary else FDColors.Error
        )
    }
}

@Composable
fun PanelEstadoFiscal(
    state: FacturacionConfigUiState,
    viewModel: FacturacionConfigViewModel,
    onIrAAuditoria: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(FDSpacing.lg)
    ) {
        Text(
            text = "ESTADO DEL EMISOR FISCAL",
            style = FDType.Label.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextSecondary
        )

        // Indicador semáforo según estado derivado
        val badgeColor = when {
            state.estaCompleta -> FDColors.Success
            state.verificadoOk -> FDColors.Primary
            state.ultimoError.isNotBlank() -> FDColors.Error
            else -> FDColors.Warning
        }

        val badgeTexto = when {
            state.estaCompleta -> "CONFIGURACIÓN COMPLETA Y VERIFICADA"
            state.verificadoOk -> "CONEXIÓN VERIFICADA"
            state.ultimoError.isNotBlank() -> "ERROR EN CONEXIÓN FISCAL"
            else -> "CONFIGURACIÓN PENDIENTE"
        }

        Surface(
            color = badgeColor.copy(alpha = 0.12f),
            shape = RoundedCornerShape(0.dp),
            border = BorderStroke(1.dp, badgeColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(FDSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = badgeTexto,
                    style = FDType.Label.copy(fontWeight = FontWeight.Black),
                    color = badgeColor
                )
            }
        }

        // Explicación de estado
        if (state.estaCompleta) {
            Text(
                text = "El emisor fiscal cuenta con credenciales válidas y verificadas ante el servidor de APISUNAT. Las cajas registradoras están autorizadas para emitir comprobantes de pago.",
                style = FDType.BodySmall,
                color = FDColors.TextSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)) {
                Text(
                    text = "Requisitos pendientes para operar:",
                    style = FDType.BodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                if (state.formRuc.trim().length != 11) {
                    FilaRequisitoItem(cumplido = false, texto = "RUC de 11 dígitos válido")
                }
                if (state.formRazonSocial.isBlank()) {
                    FilaRequisitoItem(cumplido = false, texto = "Razón Social registrada")
                }
                if (state.formDireccionFiscal.isBlank()) {
                    FilaRequisitoItem(cumplido = false, texto = "Dirección Fiscal")
                }
                if (state.formPersonaId.isBlank() || state.formPersonaToken.isBlank()) {
                    FilaRequisitoItem(cumplido = false, texto = "Credenciales Persona ID y Token de APISUNAT")
                }
                if (!state.verificadoOk) {
                    FilaRequisitoItem(cumplido = false, texto = "Ping de conexión exitoso con APISUNAT")
                }
            }
        }

        // Último error reportado por APISUNAT
        if (state.ultimoError.isNotBlank()) {
            Surface(
                color = FDColors.Error.copy(alpha = 0.08f),
                shape = RoundedCornerShape(0.dp),
                border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(FDSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "DETALLE DE RESPUESTA DEL PROVEEDOR:",
                        style = FDType.Caption.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.Error
                    )
                    Text(
                        text = state.ultimoError,
                        style = FDType.BodySmall,
                        color = FDColors.TextPrimary
                    )
                }
            }
        }

        // ── ÚLTIMA AUDITORÍA REGISTRADA ──
        if (state.historial.isNotEmpty()) {
            val ultimo = state.historial.first()
            Surface(
                color = FDColors.Background,
                shape = RoundedCornerShape(0.dp),
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(FDSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ÚLTIMA AUDITORÍA FISCAL",
                            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = FDColors.TextTertiary
                        )
                        Text(
                            text = ultimo.fechaLegible.ifBlank { "Reciente" },
                            style = FDType.Caption.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary
                        )
                    }

                    Text(
                        text = "Por: ${ultimo.usuarioNombre.ifBlank { "Administrador" }} (${ultimo.usuarioEmail})",
                        style = FDType.BodySmall.copy(fontWeight = FontWeight.Medium),
                        color = FDColors.TextPrimary
                    )

                    Text(
                        text = if (ultimo.verificadoOk) "• Resultado: Conexión validada exitosamente" else "• Resultado: Rechazado por APISUNAT",
                        style = FDType.Caption,
                        color = if (ultimo.verificadoOk) FDColors.Success else FDColors.Error
                    )

                    if (onIrAAuditoria != null) {
                        OutlinedButton(
                            onClick = onIrAAuditoria,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            shape = RoundedCornerShape(0.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver pestaña Auditoría (${state.historial.size})", style = FDType.Caption.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Botón primario de guardado y verificación en vivo
        FDBotonPrimario(
            texto = if (state.guardando) "VERIFICANDO CON APISUNAT..." else "GUARDAR Y VERIFICAR CONEXIÓN",
            onClick = { viewModel.guardarYVerificar() },
            icono = Icons.Default.CloudSync,
            habilitado = state.puedeEditar && !state.guardando,
            cargando = state.guardando,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        )

        if (!state.puedeEditar) {
            Text(
                text = "Botón inhabilitado: se requieren privilegios de Administrador en la Sede Principal.",
                style = FDType.Caption,
                color = FDColors.TextTertiary
            )
        }
    }
}

/**
 * Modal inquebrantable de bloqueo visual durante el guardado y verificación con APISUNAT.
 * Evita toques en pantalla, salidas o retrocesos mientras la operación transaccional se completa.
 */
@Composable
fun DialogBloqueoGuardando(visible: Boolean) {
    if (!visible) return
    Dialog(
        onDismissRequest = { /* Bloqueo estricto */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = FDShapes.Large,
            color = FDColors.Surface,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(FDSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
            ) {
                CircularProgressIndicator(
                    color = FDColors.Primary,
                    modifier = Modifier.size(44.dp),
                    strokeWidth = 3.dp
                )
                Text(
                    text = "Verificando con APISUNAT y Guardando",
                    style = FDType.Heading2.copy(fontWeight = FontWeight.Bold, fontFamily = InterPremium),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "1. Conectando con el servidor oficial de APISUNAT...\n2. Validando Token y vigencia de contribuyente...\n3. Registrando acta inmutable en Firebase.",
                    style = FDType.BodySmall,
                    color = FDColors.TextSecondary,
                    textAlign = TextAlign.Start
                )
                Surface(
                    color = FDColors.Warning.copy(alpha = 0.12f),
                    shape = FDShapes.Small,
                    border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Por favor, espere. No cierre la app ni toque volver.",
                        style = FDType.Caption.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.Warning,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
