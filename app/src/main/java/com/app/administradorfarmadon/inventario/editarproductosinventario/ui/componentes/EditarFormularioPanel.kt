package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.TarjetaVolteableMedica
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState

/**
 * Panel Izquierdo (60%): Formulario Continuo Enterprise para Edición de Producto.
 * Reflejo exacto 1 a 1 de Crear Producto (Ficha Técnica e Identidad del Producto).
 */
@Composable
fun EditarFormularioPanel(
    state: EditarProductoUiState,
    onNombreChange: (String) -> Unit,
    onPrincipioActivoChange: (String) -> Unit,
    onCategoriaChange: (String) -> Unit,
    onProveedorChange: (String, String) -> Unit = { _, _ -> },
    onEmpaqueChange: (String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onCodigoBarrasChange: (String) -> Unit,
    onOpenCamaraScanner: () -> Unit,
    onRequiereRecetaChange: (Boolean) -> Unit,
    onEsRefrigeradoChange: (Boolean) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val orig = state.originalProduct
    val esMedicamento = state.esMedicamento
    val s = recordarMedidaAdaptativa()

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
                    .padding(s.padCard),
                verticalArrangement = Arrangement.spacedBy(s.gapMedium)
            ) {
                FormSectionHeader(
                    title = "1. IDENTIFICACIÓN Y CLASIFICACIÓN",
                    description = if (esMedicamento) "Ficha de medicamento y categoría" else "Ficha general y categoría del artículo"
                )

                val labelNombre = if (state.hasStockOrHistory) {
                    if (esMedicamento) "Nombre Comercial del Medicamento 🔒" else "Nombre Comercial del Producto 🔒"
                } else {
                    if (esMedicamento) "Nombre Comercial del Medicamento *" else "Nombre Comercial del Producto *"
                }
                EditarTextFieldSimetrico(
                    label = labelNombre,
                    value = state.nombre,
                    onValueChange = onNombreChange,
                    placeholder = if (esMedicamento) "Ej. Amoxicilina 500mg, Paracetamol Forte..." else "Ej. Sprite, Champú Pantene, Pañales Huggies...",
                    leadingIcon = if (esMedicamento) Icons.Outlined.Medication else Icons.Outlined.ShoppingBag,
                    enabled = !state.hasStockOrHistory,
                    isError = state.fieldErrors.containsKey("nombre"),
                    errorMessage = state.fieldErrors["nombre"] ?: "",
                    isModified = orig != null && state.nombre.trim() != orig.nombre.trim()
                )

                EditarCampoCategoria(
                    value = state.categoriaNombre,
                    onValueChange = onCategoriaChange,
                    diccionario = state.categoriasDeLaFarmacia,
                    isError = state.fieldErrors.containsKey("categoria"),
                    errorMessage = state.fieldErrors["categoria"] ?: "",
                    isModified = orig != null && state.categoriaNombre.trim() != orig.categoriaNombre.trim(),
                    aviso = state.avisoCategoriaParecida,
                    modifier = Modifier.fillMaxWidth()
                )

                val opcionesProveedores = remember(state.proveedoresDisponibles) {
                    listOf("Ninguna (sin proveedor)") + state.proveedoresDisponibles.map { it.nombre }
                }
                EditarDropdownSimetrico(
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
                    leadingIcon = Icons.Outlined.LocalShipping,
                    isModified = orig != null && (state.proveedorId.trim() != orig.proveedorBaseId.trim() || state.proveedorNombre.trim() != orig.proveedorBaseNombre.trim())
                )
            }

            // ── 2. SECCIÓN: PRESENTACIÓN FÍSICA Y CÓDIGO ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(FDColors.SurfaceElevated, RoundedCornerShape(s.radiusInput))
                    .padding(s.padCard),
                verticalArrangement = Arrangement.spacedBy(s.gapMedium)
            ) {
                FormSectionHeader(
                    title = "2. PRESENTACIÓN FÍSICA Y CÓDIGO",
                    description = "Formato de envase oficial, contenido neto, unidad de medida estricta y código de barras"
                )

                // AVISO PROACTIVO DE PROTECCIÓN POR STOCK / KARDEX
                if (state.hasStockOrHistory) {
                    Surface(
                        color = FDColors.Primary.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(s.radiusInput),
                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(s.padCard),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = FDColors.Primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "PROTECCIÓN DE EXISTENCIAS FÍSICAS",
                                    style = FDType.Label.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary, fontSize = 11.sp)
                                )
                                val sustantivo = if (esMedicamento) "Este medicamento" else "Este producto"
                                val cantFmt = if (state.stockActualFisico % 1.0 == 0.0) state.stockActualFisico.toLong().toString() else String.format(java.util.Locale.US, "%.2f", state.stockActualFisico)
                                val empaqueNom = state.empaque.ifBlank { state.unidadMedida }.ifBlank { "unidades" }
                                val stockTxt = if (state.stockActualFisico > 0.001) "$cantFmt $empaqueNom en stock o " else ""
                                Text(
                                    text = "$sustantivo tiene ${stockTxt}movimientos en Kardex. Su identidad física y comercial (nombre, principio activo, envase, contenido y unidad) está bloqueada para preservar la historia del inventario. Puedes actualizar categoría, proveedor, código de barras, receta y refrigeración.",
                                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary)
                                )
                            }
                        }
                    }
                }

                // Sin atajos: la presentación se define en los selectores de abajo.
                // Si el producto ya tiene existencias físicas o movimientos, el envase
                // y la unidad están fijados y se muestran bloqueados (Skill prevencion-errores).
                if (state.hasStockOrHistory) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(FDColors.InputBackground.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "🔒 Nombre, principio activo, envase, contenido y unidad fijados por existencias físicas o historial en estante.",
                            style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextTertiary)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    EditarDropdownSimetrico(
                        label = if (state.hasStockOrHistory) "Tipo de Envase 🔒" else "Tipo de Envase *",
                        value = state.empaque,
                        onValueChange = onEmpaqueChange,
                        options = state.empaquesDisponibles,
                        placeholder = "Envase...",
                        leadingIcon = Icons.Outlined.Inventory2,
                        enabled = !state.hasStockOrHistory,
                        isModified = orig != null && state.empaque.trim() != orig.empaque.trim(),
                        modifier = Modifier.weight(1.1f)
                    )

                    EditarTextFieldSimetrico(
                        label = if (state.hasStockOrHistory) "Contenido 🔒" else "Contenido *",
                        value = state.cantidadContenido,
                        onValueChange = onCantidadContenidoChange,
                        placeholder = "500, 1.5, 400...",
                        keyboardType = KeyboardType.Decimal,
                        leadingIcon = Icons.Outlined.Straighten,
                        enabled = !state.hasStockOrHistory,
                        isError = state.fieldErrors.containsKey("cantidadContenido") || state.contenidoMenorQuePresentacion,
                        errorMessage = if (state.contenidoMenorQuePresentacion) {
                            "El contenido no puede ser menor a ${state.maxPresentacionSecundaria} unidades (presentación en Precios)."
                        } else {
                            state.fieldErrors["cantidadContenido"] ?: ""
                        },
                        isModified = orig != null && state.cantidadContenido.trim() != orig.contenido.trim(),
                        modifier = Modifier.weight(0.9f)
                    )

                    EditarDropdownSimetrico(
                        label = if (state.hasStockOrHistory) "Unidad 🔒" else "Unidad *",
                        value = state.unidadMedida,
                        onValueChange = onUnidadMedidaChange,
                        options = state.unidadesDisponibles,
                        placeholder = "Unidad...",
                        leadingIcon = Icons.Outlined.Speed,
                        enabled = !state.hasStockOrHistory,
                        isModified = orig != null && state.unidadMedida.trim() != orig.contenidoUnidad.trim(),
                        modifier = Modifier.weight(1f)
                    )
                }

                // AVISO EN VIVO DE COHERENCIA FISICA DE ENVASE Y UNIDAD (R3)
                if (!state.hasStockOrHistory && state.empaque.isNotBlank() && state.unidadMedida.isNotBlank()) {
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
                                modifier = Modifier.padding(s.padCard),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                EditarTextFieldSimetrico(
                    label = "Código de Barras (EAN-13 / Lector)",
                    value = state.codigoBarras,
                    onValueChange = onCodigoBarrasChange,
                    placeholder = "Pistolea o escanea con la cámara...",
                    leadingIcon = Icons.Outlined.QrCodeScanner,
                    trailingIcon = Icons.Outlined.PhotoCamera,
                    onTrailingIconClick = onOpenCamaraScanner,
                    isError = state.fieldErrors.containsKey("codigoBarras"),
                    errorMessage = state.fieldErrors["codigoBarras"] ?: "",
                    isModified = orig != null && state.codigoBarras.trim() != orig.codigo.trim()
                )

                state.productoExistenteDuplicado?.let { (_, dupNombre) ->
                    Surface(
                        color = FDColors.WarningSubtle,
                        shape = RoundedCornerShape(s.radiusInput),
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(s.padCard),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                    .padding(s.padCard),
                verticalArrangement = Arrangement.spacedBy(s.gapMedium)
            ) {
                FormSectionHeader(
                    title = "3. VENTA Y CUIDADO",
                    description = "Cómo se vende y, si es medicamento, sus cuidados"
                )

                val esIndivisible = CatalogoEmpaques.esEmpaqueIndivisible(state.empaque)
                EditarSelectorSegmentado(
                    label = if (esIndivisible) "Modalidad de Venta (Envase Indivisible)" else "Modalidad de Venta al Público",
                    opcionA = "Sellado (Envase completo)",
                    opcionB = if (esIndivisible) "No fraccionable (${state.empaque})" else "Fraccionable (Unidades sueltas)",
                    seleccionadoEsB = if (esIndivisible) false else state.permiteFraccionar,
                    onSeleccionChange = { deseaFraccionar ->
                        if (!esIndivisible) {
                            onPermiteFraccionarChange(deseaFraccionar)
                        }
                    },
                    isModified = orig != null && state.permiteFraccionar != orig.permiteFraccionar,
                    modifier = Modifier.fillMaxWidth()
                )

                // Una sola carta que voltea según los campos (misma que en Crear).
                TarjetaVolteableMedica(
                    esMedicamento = esMedicamento,
                    brillaIa = false
                )

                // Principio activo adentro de lo médico, no arriba.
                val labelPrincipio = if (state.hasStockOrHistory) "Principio Activo (Fórmula Genérica / DCI) 🔒" else "Principio Activo (Fórmula Genérica / DCI)"
                EditarTextFieldSimetrico(
                    label = labelPrincipio,
                    value = state.principioActivo,
                    onValueChange = onPrincipioActivoChange,
                    placeholder = "Principio activo del medicamento (DCI)",
                    leadingIcon = Icons.Outlined.Science,
                    enabled = !state.hasStockOrHistory,
                    isModified = orig != null && state.principioActivo.trim() != orig.principioActivo.trim()
                )

                // Al final: los campos de medicamento siempre visibles.
                // Es medicamento solo por sus campos; esconderlos sería una trampa.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(s.gapMedium)
                ) {
                    EditarSelectorSegmentado(
                        label = "Normativa Sanitaria",
                        opcionA = "Venta Libre",
                        opcionB = "Con Receta",
                        seleccionadoEsB = state.requiereReceta,
                        onSeleccionChange = onRequiereRecetaChange,
                        isModified = orig != null && state.requiereReceta != orig.requiereReceta,
                        modifier = Modifier.weight(1f)
                    )

                    EditarSelectorSegmentado(
                        label = "Conservación",
                        opcionA = "Temp. Ambiente",
                        opcionB = "Refrigerado",
                        seleccionadoEsB = state.esRefrigerado,
                        onSeleccionChange = onEsRefrigeradoChange,
                        isModified = orig != null && state.esRefrigerado != (orig.temperaturaAlmacenamiento.contains("REFRIG", ignoreCase = true)),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun FormSectionHeader(title: String, description: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = FDType.Heading3.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = FDColors.TextPrimary,
                letterSpacing = 0.5.sp
            )
        )
        Text(
            text = description,
            style = FDType.Caption.copy(
                fontSize = 11.5.sp,
                color = FDColors.TextSecondary
            )
        )
    }
}
