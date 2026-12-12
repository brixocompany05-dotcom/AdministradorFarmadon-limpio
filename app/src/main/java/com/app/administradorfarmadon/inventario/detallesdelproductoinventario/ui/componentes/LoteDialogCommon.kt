@file:Suppress("DEPRECATION")

package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote

@Composable
internal fun EnterpriseSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
    activeColor: Color = EstiloApple.segmentoActivo
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoPista,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            options.forEachIndexed { index, title ->
                val isSelected = selectedIndex == index
                val usaCapsulaApple = activeColor == EstiloApple.segmentoActivo || activeColor == FDColors.Primary
                val fondoActivo = if (usaCapsulaApple) EstiloApple.segmentoActivo else activeColor
                val textoActivo = if (usaCapsulaApple) EstiloApple.textoTitulo else FDColors.PrimaryText
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) fondoActivo else Color.Transparent,
                    shadowElevation = if (isSelected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = enabled && !isSelected) { onSelect(index) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = title,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSelected) textoActivo else EstiloApple.textoSecundario
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EnterpriseInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    enabled: Boolean = true,
    isError: Boolean = false,
    errorMessage: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    focusRequester: FocusRequester = remember { FocusRequester() },
    accionTeclado: ImeAction = ImeAction.Next,
    alSiguiente: (() -> Unit)? = null,
    alListo: (() -> Unit)? = null,
    mostrarLimpiar: Boolean = true,
    modifier: Modifier = Modifier
) {
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current
    val estadoTexto = rememberTextoSincronizado(value, onValueChange)
    val textoVisible = estadoTexto.value.text
    var enfocado by remember { mutableStateOf(false) }

    val modoViora = when {
        label.contains("cantidad", ignoreCase = true) -> ModoTecladoViora.NUMERICO_ENTERO
        label.contains("monto", ignoreCase = true) ||
            label.contains("costo", ignoreCase = true) ||
            label.contains("importe", ignoreCase = true) -> ModoTecladoViora.NUMERICO_DECIMAL
        label.contains("lote", ignoreCase = true) ||
            label.contains("guía", ignoreCase = true) ||
            label.contains("guia", ignoreCase = true) ||
            label.contains("nota de", ignoreCase = true) -> ModoTecladoViora.CODIGO_DOCUMENTO
        else -> ModoTecladoViora.ALFANUMERICO
    }

    val cerrarTeclado = {
        controllerViora?.cerrar()
        focusManager.clearFocus(force = true)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .visibleSobreTeclado(if (singleLine) 76.dp else 104.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = if (isError) EstiloApple.rojo else FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Surface(
            color = EstiloApple.fondoCampo,
            shape = RoundedCornerShape(EstiloApple.radioCampo),
            border = when {
                isError -> BorderStroke(1.2.dp, EstiloApple.rojo)
                enfocado && enabled -> BorderStroke(1.5.dp, EstiloApple.acento)
                else -> null
            },
            modifier = Modifier
                .fillMaxWidth()
                .then(if (singleLine) Modifier.heightIn(min = 48.dp) else Modifier.heightIn(min = 76.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (singleLine) 12.dp else 10.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
                ) {
                    if (textoVisible.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                            color = FDColors.TextTertiary,
                            maxLines = if (singleLine) 1 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextFieldAutoAjustable(
                        value = estadoTexto.value,
                        onValueChange = { estadoTexto.onValueChange(it) },
                        enabled = enabled,
                        singleLine = singleLine,
                        minLines = minLines,
                        textStyle = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (enabled) FDColors.TextPrimary else FDColors.TextTertiary
                        ),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        keyboardOptions = KeyboardOptions(imeAction = accionTeclado),
                        keyboardActions = KeyboardActions(
                            onNext = { alSiguiente?.invoke() },
                            onDone = { alListo?.invoke() ?: cerrarTeclado() }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { enfocado = it.isFocused }
                            .vioraKeyboard(
                                idCampo = "lote_modal_${label.hashCode()}",
                                etiqueta = label,
                                valorActual = textoVisible,
                                modo = modoViora,
                                habilitado = enabled,
                                placeholder = placeholder,
                                alSiguiente = alSiguiente,
                                alListo = alListo ?: if (accionTeclado == ImeAction.Done && alSiguiente == null) cerrarTeclado else null,
                                cerrarAlListo = accionTeclado == ImeAction.Done && alSiguiente == null,
                                alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                            )
                    )
                }

                if (mostrarLimpiar && enabled && textoVisible.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .clickable { estadoTexto.onTextoDirecto("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar $label",
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        if (isError && errorMessage != null) {
            Text(
                text = errorMessage,
                color = EstiloApple.rojo,
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp)
            )
        }
    }
}

@Composable
internal fun EnterpriseReasonList(
    reasons: List<String>,
    selectedReason: String,
    onSelectReason: (String) -> Unit,
    enabled: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = FDColors.Surface,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            reasons.forEachIndexed { index, reason ->
                val isSelected = selectedReason == reason
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(enabled = enabled) { onSelectReason(reason) }
                        .background(if (isSelected) FDColors.Primary.copy(alpha = 0.08f) else Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = reason,
                        style = FDType.BodySmall.copy(
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) FDColors.TextPrimary else FDColors.TextSecondary
                        )
                    )
                }
                if (index < reasons.lastIndex) {
                    HorizontalDivider(
                        color = FDColors.Border.copy(alpha = 0.4f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun EnterpriseInfoRow(
    label: String,
    value: String,
    valueColor: Color = FDColors.TextPrimary,
    isMonospace: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextTertiary))
        Text(
            text = value,
            style = FDType.BodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = valueColor,
                fontFamily = if (isMonospace) FontFamily.Monospace else InterPremium
            )
        )
    }
}

@Composable
internal fun EnterpriseModalShell(
    title: String,
    icon: ImageVector,
    iconColor: Color,
    onDismiss: () -> Unit,
    isProcesando: Boolean,
    mensajeError: String?,
    minWidth: androidx.compose.ui.unit.Dp = 680.dp,
    maxWidth: androidx.compose.ui.unit.Dp = 860.dp,
    leftContent: @Composable ColumnScope.() -> Unit,
    rightContent: @Composable ColumnScope.() -> Unit,
    confirmButton: @Composable (() -> Unit)? = null,
    dismissButton: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = { if (!isProcesando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Regla "Bloquear Teclado": este diálogo tampoco abre el teclado si está activada.
        AplicarBloqueoTecladoVentana()
        ContenedorVentanaConTecladoViora {
            Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FDColors.Scrim.copy(alpha = 0.7f))
                .clickable(onClick = { if (!isProcesando) onDismiss() })
                .padding(horizontal = 40.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = minWidth, max = maxWidth)
                    .clickable(enabled = false) {},
                shape = RoundedCornerShape(14.dp),
                color = FDColors.SurfaceElevated,
                border = BorderStroke(1.dp, FDColors.Border),
                tonalElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Cabecera Enterprise
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(icon, null, tint = iconColor, modifier = Modifier.size(24.dp))
                            Text(
                                text = title,
                                style = FDType.Heading3.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            enabled = !isProcesando,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Outlined.Close, null, tint = FDColors.TextTertiary)
                        }
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

                    // Banner de Error Resiliente
                    if (mensajeError != null) {
                        Surface(
                            color = FDColors.Error.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, null, tint = FDColors.Error, modifier = Modifier.size(20.dp))
                                Text(mensajeError, style = FDType.Caption.copy(color = FDColors.Error, fontWeight = FontWeight.Bold))
                            }
                        }
                    }

                    // Layout 2 Columnas Tablet (Patrón 60/40)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // Columna Izquierda: Formulario Continuo (60%)
                        Column(
                            modifier = Modifier
                                .weight(1.5f)
                                .padding(end = 24.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            content = leftContent
                        )

                        // Divisor Vertical
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(1.dp)
                                .background(FDColors.Border.copy(alpha = 0.5f))
                        )

                        Column(
                            modifier = Modifier
                                .weight(1.0f)
                                .fillMaxHeight()
                                .background(FDColors.Glass)
                                .padding(24.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            content = rightContent
                        )
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

                    // Barra de Acciones Inferior
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dismissButton()
                        if (confirmButton != null) {
                            Spacer(Modifier.width(12.dp))
                            confirmButton()
                        }
                    }
                }
            }
        }
        }
    }
}

//

// ESTADO DEL FORMULARIO DE RESOLUCIÓN
// Agrupa todo el estado mutable de forma explícita y con nombres claros.


internal fun esFechaVencimientoValida(input: String): Boolean {
    val sep = '/'
    val parts = input.trim().split(sep)
    if (parts.size != 2) return false
    val mes = parts[0].toIntOrNull() ?: return false
    val anio = parts[1].toIntOrNull() ?: return false
    if (mes < 1 || mes > 12) return false
    val ahora = java.util.Calendar.getInstance()
    val anioActual = ahora.get(java.util.Calendar.YEAR)
    val mesActual = ahora.get(java.util.Calendar.MONTH) + 1
    return anio > anioActual || (anio == anioActual && mes >= mesActual)
}

internal data class DevolucionFormState(
    // Modalidad: 0 = Canje físico, 1 = Nota de crédito
    val modalidadIdx: Int = 0,
    // Cantidad: 0 = Todo el lote, 1 = Parcial
    val modoCantidadIdx: Int = 0,
    val cantidadStr: String = "",
    // Lote de reposición (solo canje): 0 = Mismo lote, 1 = Lote nuevo
    val tipoLoteIdx: Int = 0,
    val nuevoLoteNumero: String = "",
    val nuevoVencimiento: String = "",
    // Documentos
    val guiaCanjeStr: String = "",
    val guiaRetiroStr: String = "",
    val notaCreditoStr: String = "",
    // Motivo seleccionado
    val motivoSeleccionado: String = ""
) {
    val esCanjesFisico get() = modalidadIdx == 0
    val tipoAccion get() = if (esCanjesFisico) "CANJE_FISICO" else "NOTA_CREDITO"
    val esLoteNuevo get() = tipoLoteIdx == 1
    val esCantidadParcial get() = modoCantidadIdx == 1
}

// LÓGICA DE NEGOCIO —” FUNCIONES PURAS
// Sin estado, sin UI. Solo cálculos y reglas del formulario.


internal fun calcularCostoUnitario(lote: LoteProducto): Double = CostoRealLote.costoUnitario(lote)

internal fun motivosPorModalidad(esCanjesFisico: Boolean): List<String> =
    if (esCanjesFisico) listOf(
        "Mercadería dañada o rota",
        "Próximo a Vencer (Canje por Vencimiento)",
        "Defecto de Calidad / Falla de Fábrica"
    ) else listOf(
        "Mercadería No Solicitada / Error de Despacho",
        "Devolución Definitiva por Sobrestock",
        "Producto Defectuoso Sin Reposición Física",
        "Retiro sanitario"
    )


// COMPOSABLE PRINCIPAL —” SOLO ORQUESTA ESTADO Y SECCIONES


@Composable
internal fun SeccionLabel(texto: String, color: Color = FDColors.TextSecondary) {
    Text(
        text = texto,
        style = FDType.Label.copy(
            fontSize = 10.5.sp,
            color = color,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.5.sp
        )
    )
}

@Composable

internal fun EnterpriseOptionSelector(
    options: List<Pair<String, String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
    accentColor: Color = FDColors.Primary
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = FDColors.Surface,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            options.forEachIndexed { index, (titulo, descripcion) ->
                val isSelected = selectedIndex == index
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = enabled) { onSelect(index) }
                        .background(if (isSelected) accentColor.copy(alpha = 0.07f) else Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = titulo,
                            style = FDType.BodySmall.copy(
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) FDColors.TextPrimary else FDColors.TextSecondary
                            )
                        )
                        Text(
                            text = descripcion,
                            style = FDType.Caption.copy(
                                fontSize = 11.5.sp,
                                color = FDColors.TextTertiary,
                                fontWeight = FontWeight.Normal
                            )
                        )
                    }
                }
                if (index < options.lastIndex) {
                    HorizontalDivider(
                        color = FDColors.Border.copy(alpha = 0.4f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }
        }
    }
}
