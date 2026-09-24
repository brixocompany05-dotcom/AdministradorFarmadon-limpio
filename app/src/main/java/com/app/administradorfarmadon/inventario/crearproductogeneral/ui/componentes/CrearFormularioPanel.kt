package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaAplicacionIa

/**
 * Panel Izquierdo (60%): Formulario Continuo Enterprise para Crear Producto.
 * Soporta corrección ortográfica estricta sin palabras extra y lector de cámara instantáneo.
 */
@Composable
fun CrearFormularioPanel(
    state: CrearProductoUiState,
    onNombreChange: (String) -> Unit,
    onEjecutarAnalisisIa: () -> Unit,
    onAplicarNombreCorregido: () -> Unit,
    onAbrirCamaraScanner: () -> Unit,
    onCategoriaChange: (String) -> Unit,
    onProveedorChange: (String, String) -> Unit = { _, _ -> },
    onPrincipioActivoChange: (String) -> Unit,
    onEmpaqueChange: (String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onCodigoBarrasChange: (String) -> Unit,
    onRequiereRecetaChange: (Boolean) -> Unit,
    onEsRefrigeradoChange: (Boolean) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val esMedicamento = state.esMedicamento
    val s = recordarMedidaAdaptativa()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // Campos que rellenó la IA: se pintan con brillo degradado.
    // Lo que la persona escribe a mano vuelve a normal, sin botones.
    val brilloIa = state.camposRellenadosIa
    fun brilla(campo: String) = brilloIa.contains(campo)

    // Comodidad: al terminar el análisis (éxito o aviso) se baja el teclado
    // para que la persona vea lo rellenado. No dispara nada, solo muestra.
    LaunchedEffect(state.clasificandoIa) {
        if (!state.clasificandoIa) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(s.radiusCard)),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        color = FDColors.Surface,
        shape = RoundedCornerShape(s.radiusCard),
        border = BorderStroke(s.borderWidth, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(s.padCardLarge)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.ime),
            verticalArrangement = Arrangement.spacedBy(s.gapLarge)
        ) {
            // ── 1. SECCIÓN: IDENTIFICACIÓN Y CLASIFICACIÓN ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FDColors.SurfaceElevated, RoundedCornerShape(s.radiusInput))
                    .padding(s.lg),
                verticalArrangement = Arrangement.spacedBy(s.lg)
            ) {
                FormSectionHeader(
                    title = "1. IDENTIFICACIÓN Y CLASIFICACIÓN",
                    description = if (esMedicamento) "Información farmacológica y categoría" else "Información general y categoría del artículo"
                )

                // Campo Principal: Nombre del Producto
                Column(verticalArrangement = Arrangement.spacedBy(s.xs)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(s.textLabel.value.dp * 1.1f),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (esMedicamento) "NOMBRE DEL MEDICAMENTO *" else "NOMBRE DEL PRODUCTO *",
                            style = FDType.Label.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (state.errores.containsKey("nombre")) FDColors.Error else FDColors.TextSecondary
                            )
                        )

                        when {
                            state.usuarioModificoManualmente -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(s.xs)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = FDColors.Warning,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Edición manual",
                                        style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.Warning, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                            state.sugerenciaIaAplicada && !state.clasificandoIa -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(s.xs)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = FDColors.Success,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (esMedicamento) "Medicamento detectado" else "Artículo retail detectado",
                                        style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.Success, fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }

                    CrearTextFieldSimetrico(
                        value = state.nombre,
                        onValueChange = onNombreChange,
                        placeholder = "Escribe el nombre: Ej. Amoxicilina 500mg, Panadol, Coca Cola 1.5L...",
                        leadingIcon = if (esMedicamento) Icons.Outlined.Medication else Icons.Outlined.ShoppingBag,
                        isError = state.errores.containsKey("nombre"),
                        errorMessage = state.errores["nombre"] ?: "",
                        imeAction = ImeAction.Done,
                        onImeAction = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        },
                        trailingContent = {
                            if (state.clasificandoIa) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(FDColors.Primary.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = FDColors.Primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                val activo = state.nombre.trim().length >= 2
                                Surface(
                                    color = if (activo) FDColors.Primary else FDColors.InputBackground,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (activo) FDColors.Primary else FDColors.InputBorder
                                    ),
                                    modifier = Modifier
                                    .bounceClick()
                                    .clickable {
                                        if (activo) {
                                            onEjecutarAnalisisIa()
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Search,
                                            contentDescription = "Buscar y autocompletar",
                                            tint = if (activo) FDColors.PrimaryText else FDColors.TextTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )

                    // Micro-guía humana explicativa (Limpia y sobria, sin emojis).
                    // Mientras piensa dice BUSCANDO y la lupa está muerta:
                    // se habilita sola al tener resultado, sea éxito o no.
                    Text(
                        text = if (state.clasificandoIa) "Buscando en la IA… espera el resultado."
                        else "Toca la lupa para autocompletar categoría, principio activo, empaque y condiciones de venta. Lo rellenado por la IA brilla en morado: revísalo antes de guardar.",
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            color = if (state.clasificandoIa) FDColors.Primary else FDColors.TextSecondary,
                            fontWeight = if (state.clasificandoIa) FontWeight.Bold else FontWeight.Normal
                        ),
                        modifier = Modifier.padding(start = 2.dp, top = 2.dp)
                    )

                    // Aviso no bloqueante si la IA falló o tardó: no toca nada, la persona sigue a mano.
                    if (state.mensajeErrorIa != null) {
                        Surface(
                            color = FDColors.Warning.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(s.radiusChip),
                            border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.mensajeErrorIa ?: "",
                                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextPrimary),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Chip de Corrección Ortográfica Estricta (Solo si la IA corrigió el tipeo exacto)
                    if (state.nombreSugeridoCorregido.isNotBlank()) {
                        Surface(
                            color = FDColors.Primary.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(s.radiusChip),
                            border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(s.xs),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Spellcheck,
                                        contentDescription = null,
                                        tint = FDColors.Primary,
                                        modifier = Modifier.size(s.iconSmall)
                                    )
                                    Text(
                                        text = "¿Corregir ortografía a: \"${state.nombreSugeridoCorregido}\"?",
                                        style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextPrimary)
                                    )
                                }

                                TextButton(
                                    onClick = onAplicarNombreCorregido,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text(
                                        text = "✓ Aplicar corrección",
                                        style = FDType.Label.copy(fontSize = 11.sp, color = FDColors.Primary, fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }

                CrearCampoCategoria(
                    value = state.categoriaNombre,
                    onValueChange = onCategoriaChange,
                    diccionario = state.categoriasDeLaFarmacia,
                    isError = state.errores.containsKey("categoria"),
                    errorMessage = state.errores["categoria"] ?: "",
                    aviso = state.avisoCategoriaParecida,
                    resaltadoIa = brilla(ReglaAplicacionIa.CAMPO_CATEGORIA),
                    modifier = Modifier.fillMaxWidth()
                )

                val opcionesProveedores = remember(state.proveedoresDisponibles) {
                    listOf("Ninguna (sin proveedor)") + state.proveedoresDisponibles.map { it.nombre }
                }
                CrearDropdownSimetrico(
                    label = "Proveedor habitual (Opcional)",
                    value = state.proveedorNombre.ifBlank { "Ninguna (sin proveedor)" },
                    onValueChange = { seleccion ->
                        if (seleccion == "Ninguna (sin proveedor)") {
                            onProveedorChange("", "")
                        } else {
                            val prov = state.proveedoresDisponibles.firstOrNull { it.nombre.equals(seleccion, ignoreCase = true) }
                            if (prov != null) {
                                onProveedorChange(prov.id, prov.nombre)
                            } else {
                                onProveedorChange("", seleccion)
                            }
                        }
                    },
                    options = opcionesProveedores,
                    placeholder = "Seleccionar proveedor habitual...",
                    leadingIcon = Icons.Outlined.LocalShipping
                )
            }

            // ── 2. SECCIÓN: PRESENTACIÓN FÍSICA Y CÓDIGO ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FDColors.SurfaceElevated, RoundedCornerShape(s.radiusInput))
                    .padding(s.lg),
                verticalArrangement = Arrangement.spacedBy(s.lg)
            ) {
                FormSectionHeader(
                    title = "2. PRESENTACIÓN FÍSICA Y CÓDIGO",
                    description = "Envase oficial, cantidad/contenido, unidad de medida estricta y código de barras"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.md)
                ) {
                    CrearDropdownSimetrico(
                        label = "Tipo de Envase *",
                        value = state.empaque,
                        onValueChange = onEmpaqueChange,
                        options = state.empaquesDisponibles,
                        placeholder = "Envase...",
                        leadingIcon = Icons.Outlined.Inventory2,
                        isError = state.errores.containsKey("empaque"),
                        errorMessage = state.errores["empaque"] ?: "",
                        resaltadoIa = brilla(ReglaAplicacionIa.CAMPO_EMPAQUE),
                        modifier = Modifier.weight(1.1f)
                    )

                    CrearTextFieldSimetrico(
                        label = "Contenido *",
                        value = state.cantidadContenido,
                        onValueChange = onCantidadContenidoChange,
                        placeholder = "500, 1.5, 400...",
                        keyboardType = KeyboardType.Decimal,
                        leadingIcon = Icons.Outlined.Straighten,
                        isError = state.errores.containsKey("cantidadContenido"),
                        errorMessage = state.errores["cantidadContenido"] ?: "",
                        resaltadoIa = brilla(ReglaAplicacionIa.CAMPO_CANTIDAD),
                        modifier = Modifier.weight(0.9f)
                    )

                    CrearDropdownSimetrico(
                        label = "Unidad *",
                        value = state.unidadMedida,
                        onValueChange = onUnidadMedidaChange,
                        options = state.unidadesDisponibles,
                        placeholder = "Unidad...",
                        leadingIcon = Icons.Outlined.Speed,
                        isError = state.errores.containsKey("unidadMedida"),
                        errorMessage = state.errores["unidadMedida"] ?: "",
                        resaltadoIa = brilla(ReglaAplicacionIa.CAMPO_UNIDAD),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Aviso de coherencia en vivo (R3): si empaque y unidad no combinan, decirlo YA
                if (state.empaque.isNotBlank() && state.unidadMedida.isNotBlank()) {
                    val familia = CatalogoEmpaques.detectarFamiliaFisica(state.empaque, state.unidadMedida)
                    val empOk = familia.empaquesCompatibles.any { it.equals(state.empaque, ignoreCase = true) }
                    val uniOk = familia.unidadesCompatibles.any { it.equals(state.unidadMedida, ignoreCase = true) }
                    if (!empOk || !uniOk) {
                        Surface(
                            color = FDColors.ErrorSubtle,
                            shape = RoundedCornerShape(s.radiusInput),
                            border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(s.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(s.xs)
                            ) {
                                val sugerenciasEmpaques = familia.empaquesCompatibles.take(3).joinToString(", ")
                                Text(
                                    text = "Envase '${state.empaque}' y unidad '${state.unidadMedida}' no combinan. Para ${state.unidadMedida} usa: $sugerenciasEmpaques",
                                    style = FDType.Caption.copy(color = FDColors.Error, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }

                // Campo de Código de Barras con botón de Cámara
                CrearTextFieldSimetrico(
                    label = "Código de Barras (EAN-13 / Lector)",
                    value = state.codigoBarras,
                    onValueChange = onCodigoBarrasChange,
                    placeholder = "Pistolea o escanea con la cámara...",
                    leadingIcon = Icons.Outlined.QrCodeScanner,
                    trailingIcon = Icons.Outlined.QrCodeScanner,
                    onTrailingIconClick = onAbrirCamaraScanner,
                    isError = state.errores.containsKey("codigoBarras"),
                    errorMessage = state.errores["codigoBarras"] ?: "",
                    helpText = "Si no lo escribes, el sistema creará un código único (ej. FMD-123456). Podrás imprimir su etiqueta y el escáner lo encontrará."
                )

                state.productoExistenteDuplicado?.let { (_, dupNombre) ->
                    Surface(
                        color = FDColors.WarningSubtle,
                        shape = RoundedCornerShape(s.radiusInput),
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(s.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(s.sm)
                        ) {
                            Icon(Icons.Outlined.Inventory2, null, tint = FDColors.Warning, modifier = Modifier.size(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "PRODUCTO YA REGISTRADO EN INVENTARIO",
                                    style = FDType.Caption.copy(fontWeight = FontWeight.Bold, color = FDColors.Warning, fontSize = 10.5.sp)
                                )
                                Text(
                                    text = "Este código ya pertenece a \"$dupNombre\". Si deseas reabastecerlo, ingresa stock en su ficha del inventario.",
                                    style = FDType.BodySmall.copy(color = FDColors.TextPrimary, fontSize = 12.sp)
                                )
                            }
                        }
                    }
                }
            }

            // ── 3. VENTA Y CUIDADO ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FDColors.SurfaceElevated, RoundedCornerShape(s.radiusInput))
                    .padding(s.lg),
                verticalArrangement = Arrangement.spacedBy(s.md)
            ) {
                FormSectionHeader(
                    title = "3. VENTA Y CUIDADO",
                    description = "Cómo se vende y, si es medicamento, sus cuidados"
                )

                val esIndivisible = CatalogoEmpaques.esEmpaqueIndivisible(state.empaque)
                CrearSelectorSegmentado(
                    label = if (esIndivisible) "Modalidad de Venta (Envase Indivisible)" else "Modalidad de Venta al Público",
                    opcionA = "Sellado (Envase completo)",
                    opcionB = if (esIndivisible) "No fraccionable (${state.empaque})" else "Fraccionable (Unidades sueltas)",
                    seleccionadoEsB = if (esIndivisible) false else state.permiteFraccionar,
                    onSeleccionChange = { deseaFraccionar ->
                        if (!esIndivisible) {
                            onPermiteFraccionarChange(deseaFraccionar)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Una sola carta que voltea según los campos: sin preguntas,
                // sin No/Sí. Si es médico, aquí adentro está todo lo suyo.
                TarjetaVolteableMedica(
                    esMedicamento = esMedicamento,
                    brillaIa = brilla(ReglaAplicacionIa.CAMPO_RECETA) ||
                        brilla(ReglaAplicacionIa.CAMPO_REFRI) ||
                        brilla(ReglaAplicacionIa.CAMPO_PRINCIPIO)
                )

                // Principio activo adentro de lo médico, no arriba.
                CrearTextFieldSimetrico(
                    label = "Principio Activo (Fórmula Genérica / DCI)",
                    value = state.principioActivo,
                    onValueChange = onPrincipioActivoChange,
                    placeholder = "Ej. Amoxicilina Trihidrato, Paracetamol, Ibuprofeno",
                    leadingIcon = Icons.Outlined.Science,
                    resaltadoIa = brilla(ReglaAplicacionIa.CAMPO_PRINCIPIO)
                )

                // Normativa y conservación, siempre visibles: si el producto es
                // medicamento lo dirán sus campos; esconderlos sería una trampa.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.md)
                ) {
                    CrearSelectorSegmentado(
                        label = "Normativa Sanitaria",
                        opcionA = "Venta Libre",
                        opcionB = "Con Receta",
                        seleccionadoEsB = state.requiereReceta,
                        onSeleccionChange = onRequiereRecetaChange,
                        resaltadoIa = brilla(ReglaAplicacionIa.CAMPO_RECETA),
                        modifier = Modifier.weight(1f)
                    )

                    CrearSelectorSegmentado(
                        label = "Conservación",
                        opcionA = "Temp. Ambiente",
                        opcionB = "Refrigerado",
                        seleccionadoEsB = state.esRefrigerado,
                        onSeleccionChange = onEsRefrigeradoChange,
                        resaltadoIa = brilla(ReglaAplicacionIa.CAMPO_REFRI),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Una sola carta que voltea según los campos del producto.
 * Sin preguntas, sin No/Sí: de un lado producto común, del otro médico.
 * Reutilizada por Editar para no duplicar.
 */
@Composable
fun TarjetaVolteableMedica(
    esMedicamento: Boolean,
    brillaIa: Boolean,
    modifier: Modifier = Modifier
) {
    val rotacion by animateFloatAsState(
        targetValue = if (esMedicamento) 180f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "VolteoMedica"
    )
    val densidad = LocalDensity.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = rotacion
                    cameraDistance = 12f * densidad.density
                }
        ) {
            if (rotacion <= 90f) {
                CaraVolteable(
                    esMedicamento = false,
                    brillaIa = brillaIa && !esMedicamento
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationY = 180f }
                ) {
                    CaraVolteable(
                        esMedicamento = true,
                        brillaIa = brillaIa && esMedicamento
                    )
                }
            }
        }
    }
}

@Composable
private fun CaraVolteable(
    esMedicamento: Boolean,
    brillaIa: Boolean
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (brillaIa) FDColors.IaDesde.copy(alpha = 0.08f) else FDColors.Surface,
        border = if (brillaIa) BorderStroke(
            2.dp,
            Brush.horizontalGradient(listOf(FDColors.IaDesde, FDColors.IaHasta))
        ) else BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (esMedicamento) Icons.Outlined.Medication else Icons.Outlined.ShoppingBag,
                contentDescription = null,
                tint = if (brillaIa) FDColors.IaDesde else FDColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (esMedicamento) "PRODUCTO MÉDICO" else "PRODUCTO COMÚN",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (brillaIa) FDColors.IaDesde else FDColors.TextPrimary
                    )
                )
                Text(
                    text = if (brillaIa) "Puesto por la IA, revísalo" else "Se define por sus campos",
                    style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextTertiary)
                )
            }
        }
    }
}
