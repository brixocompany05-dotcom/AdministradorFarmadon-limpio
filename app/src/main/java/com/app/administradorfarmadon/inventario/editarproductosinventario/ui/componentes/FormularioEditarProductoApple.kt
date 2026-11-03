package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.MenuCatalogoApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorCatalogoDesplegableApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorCondicionComercialApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorCondicionVentaApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorFormaFarmaceuticaApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.SelectorPrincipioActivoPopoverApple
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState

/**
 * Fila Inset Grouped estilo Apple Settings / Contacts para edición de producto.
 */
@Composable
fun FilaCeldaEditarApple(
    etiqueta: String,
    modifier: Modifier = Modifier,
    requerido: Boolean = false,
    anchoEtiqueta: Dp = 120.dp,
    contenido: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (requerido) "$etiqueta *" else etiqueta,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = FDColors.TextSecondary
            ),
            modifier = Modifier.width(anchoEtiqueta)
        )
        contenido()
    }
}

/**
 * Campo de texto limpio integrado en la celda blanca de Apple para edición.
 */
@Composable
fun CampoTextoCeldaEditarApple(
    valor: String,
    onValorChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    isMonospace: Boolean = false,
    isError: Boolean = false,
    enabled: Boolean = true,
    maxLength: Int? = null
) {
    BasicTextField(
        value = valor,
        onValueChange = { nuevo ->
            if (maxLength == null || nuevo.length <= maxLength) {
                onValorChange(nuevo)
            }
        },
        enabled = enabled,
        singleLine = true,
        textStyle = EstiloApple.cuerpo.copy(
            fontSize = 14.5.sp,
            color = when {
                !enabled -> FDColors.TextTertiary
                isError -> EstiloApple.rojo
                else -> FDColors.TextPrimary
            },
            fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default
        ),
        cursorBrush = SolidColor(EstiloApple.acento),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
            autoCorrectEnabled = false
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction?.invoke() },
            onDone = { onImeAction?.invoke() },
            onSearch = { onImeAction?.invoke() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .visibleSobreTeclado(24.dp),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (valor.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                color = FDColors.TextTertiary.copy(alpha = 0.65f),
                                fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
                if (trailingContent != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    trailingContent()
                }
            }
        }
    )
}

/**
 * Separador sutil de pelo de 0.5dp con sangría izquierda de 16dp.
 */
@Composable
fun SeparadorCeldaEditarApple() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = EstiloApple.separador.copy(alpha = 0.35f),
        modifier = Modifier.padding(start = 16.dp)
    )
}

/**
 * ── SECCIÓN 1: IDENTIFICACIÓN Y CATEGORÍA (EDICIÓN) ──
 */
@Composable
fun SeccionIdentificacionEditarApple(
    state: EditarProductoUiState,
    onNombreChange: (String) -> Unit,
    onLaboratorioChange: (String) -> Unit = {},
    onCategoriaChange: (String) -> Unit,
    onProveedorChange: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val esMedicamento = state.esMedicamento
    val focusManager = LocalFocusManager.current
    var mostrarPopoverCategoria by remember { mutableStateOf(false) }
    var mostrarMenuProveedor by remember { mutableStateOf(false) }
    var menuLaboratorioAbierto by remember { mutableStateOf(false) }
    // En esta pantalla el teclado es el del sistema (sus campos son de texto
    // normal), así que la búsqueda del popover se escribe aquí mismo.
    var busquedaCategoria by remember { mutableStateOf("") }

    // Catálogo de laboratorios globales proyectado a lista de nombres para el menú canónico
    val laboratoriosString: EstadoCatalogo<String> = remember(state.estadoLaboratoriosGlobales) {
        when (val est = state.estadoLaboratoriosGlobales) {
            is EstadoCatalogo.Cargando -> EstadoCatalogo.Cargando
            is EstadoCatalogo.SinAcceso -> EstadoCatalogo.SinAcceso(est.mensaje)
            is EstadoCatalogo.Disponible -> EstadoCatalogo.Disponible(
                items = est.items.map { it.nombre },
                sincronizando = est.sincronizando
            )
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "IDENTIFICACIÓN Y CLASIFICACIÓN",
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        TarjetaGrupo {
            // ── FILA 1: NOMBRE COMERCIAL ──
            FilaCeldaEditarApple(
                etiqueta = if (esMedicamento) "Medicamento" else "Nombre",
                requerido = true
            ) {
                CampoTextoCeldaEditarApple(
                    valor = state.nombre,
                    onValorChange = onNombreChange,
                    placeholder = "Ej. Amoxicilina 500mg, Panadol, Coca Cola…",
                    isError = state.fieldErrors.containsKey("nombre"),
                    imeAction = ImeAction.Next,
                    onImeAction = { focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) }
                )
            }
            state.fieldErrors["nombre"]?.let { error ->
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.Error,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                )
            }

            SeparadorCeldaEditarApple()

            // ── FILA 1b: LABORATORIO / FABRICANTE (CON CATÁLOGO GLOBAL Y ESCRITURA DIRECTA) ──
            Box(modifier = Modifier.fillMaxWidth()) {
                FilaCeldaEditarApple(
                    etiqueta = "Laboratorio",
                    requerido = esMedicamento
                ) {
                    CampoTextoCeldaEditarApple(
                        valor = state.laboratorio,
                        onValorChange = onLaboratorioChange,
                        placeholder = if (esMedicamento) "Ej. Genfar, Medifarma (obligatorio)" else "Ej. Genfar, Medifarma (opcional)",
                        isError = state.fieldErrors.containsKey("laboratorio"),
                        trailingContent = {
                            IconButton(
                                onClick = { menuLaboratorioAbierto = true },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDropDown,
                                    contentDescription = "Elegir del catálogo de laboratorios",
                                    tint = EstiloApple.acento
                                )
                            }
                        }
                    )
                }

                MenuCatalogoApple(
                    abierto = menuLaboratorioAbierto,
                    onCerrar = { menuLaboratorioAbierto = false },
                    titulo = "Laboratorios globales",
                    estado = laboratoriosString,
                    mensajeVacio = "No hay laboratorios en el catálogo.",
                    valorSeleccionado = state.laboratorio,
                    onSeleccionar = { elegido ->
                        onLaboratorioChange(elegido)
                        menuLaboratorioAbierto = false
                    }
                )
            }
            state.fieldErrors["laboratorio"]?.let { error ->
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.Error,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                )
            }

            SeparadorCeldaEditarApple()

            // ── FILA 2: CATEGORÍA (CON POPOVER DE IDENTIDAD CANÓNICA Y AVISO DE PARECIDO) ──
            Box(modifier = Modifier.fillMaxWidth()) {
                FilaCeldaEditarApple(etiqueta = "Categoría", requerido = true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { mostrarPopoverCategoria = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.categoriaNombre.ifBlank { "Seleccionar categoría…" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                color = if (state.categoriaNombre.isNotBlank()) EstiloApple.acento else FDColors.TextTertiary.copy(alpha = 0.65f),
                                fontWeight = if (state.categoriaNombre.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Elegir categoría",
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                SelectorCategoriaPopoverApple(
                    abierto = mostrarPopoverCategoria,
                    onCerrar = { mostrarPopoverCategoria = false },
                    categoriaSeleccionada = state.categoriaNombre,
                    estado = state.estadoCategoriasParaSelector,
                    onSeleccionar = onCategoriaChange,
                    busqueda = busquedaCategoria,
                    onLimpiarBusqueda = { busquedaCategoria = "" },
                    onBuscarChange = { busquedaCategoria = it }
                )
            }
            if (state.avisoCategoriaParecida != null) {
                NotaInformativaApple(
                    icono = Icons.Outlined.WarningAmber,
                    titulo = "Categoría parecida",
                    texto = state.avisoCategoriaParecida,
                    colorIcono = EstiloApple.ambar,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            state.fieldErrors["categoria"]?.let { error ->
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.Error,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                )
            }

            SeparadorCeldaEditarApple()

            // ── FILA 3: PROVEEDOR ──
            Box(modifier = Modifier.fillMaxWidth()) {
                FilaCeldaEditarApple(etiqueta = "Proveedor") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { mostrarMenuProveedor = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = state.proveedorNombre.ifBlank { "Ninguno (opcional)" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                color = if (state.proveedorNombre.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.65f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Elegir proveedor",
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = mostrarMenuProveedor,
                    onDismissRequest = { mostrarMenuProveedor = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Ninguno (sin proveedor)") },
                        onClick = {
                            onProveedorChange("", "")
                            mostrarMenuProveedor = false
                        }
                    )
                    state.proveedoresDisponibles.forEach { prov ->
                        DropdownMenuItem(
                            text = { Text(prov.nombre) },
                            onClick = {
                                onProveedorChange(prov.id, prov.nombre)
                                mostrarMenuProveedor = false
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * ── SECCIÓN 2: PRESENTACIÓN Y CÓDIGO (EDICIÓN CON PROTECCIÓN DE STOCK) ──
 */
@Composable
fun SeccionPresentacionFisicaEditarApple(
    state: EditarProductoUiState,
    onEmpaqueChange: (String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onCodigoBarrasChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bloqueado = state.hasStockOrHistory

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "PRESENTACIÓN Y CÓDIGO",
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        TarjetaGrupo {
            // Si la presentación física está protegida por existencias o ventas en Kardex:
            if (bloqueado) {
                NotaInformativaApple(
                    icono = Icons.Filled.Lock,
                    titulo = "Presentación física protegida",
                    texto = "Este producto tiene ${state.stockDocFisico.toInt().coerceAtLeast(0)} unidades en stock o movimientos en Kardex. Su envase, contenido y unidad se mantienen fijos para proteger la historia de inventario.",
                    colorIcono = EstiloApple.acento,
                    modifier = Modifier.padding(14.dp)
                )

                SeparadorCeldaEditarApple()

                FilaCeldaEditarApple(etiqueta = "Presentación") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EstiloApple.fondoPista,
                            modifier = Modifier.heightIn(min = 34.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (state.empaque.isNotBlank()) {
                                    Text(
                                        text = obtenerIconoEmpaque(state.empaque),
                                        fontSize = 13.5.sp
                                    )
                                }
                                Text(
                                    text = "${state.empaque} x ${state.cantidadContenido} ${state.unidadMedida}".trim(),
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.TextSecondary
                                    )
                                )
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Fijo por stock",
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                // Presentación editable fluida en un solo renglón (Componente Padre R25) filtrada por compatibilidad clínica
                FilaCeldaEditarApple(etiqueta = "Presentación", requerido = true) {
                    FilaPresentacionFisicaApple(
                        empaque = state.empaque,
                        cantidad = state.cantidadContenido,
                        unidad = state.unidadMedida,
                        empaquesDisponibles = state.empaquesCompatiblesFicha,
                        unidadesDisponibles = state.unidadesContenidoCompatiblesFicha,
                        onEmpaqueYUnidadChange = { emp, uniSugerida ->
                            onEmpaqueChange(emp)
                            onUnidadMedidaChange(uniSugerida)
                        },
                        onCantidadChange = onCantidadContenidoChange,
                        onUnidadChange = onUnidadMedidaChange
                    )
                }
                val errorPresentacion = state.fieldErrors["presentacion"]
                    ?: state.fieldErrors["empaque"]
                    ?: state.fieldErrors["cantidadContenido"]
                    ?: state.fieldErrors["unidadMedida"]
                if (errorPresentacion != null) {
                    Text(
                        text = errorPresentacion,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.Error,
                        modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 6.dp)
                    )
                }
            }

            SeparadorCeldaEditarApple()

            // ── FILA 2: CÓDIGO DE BARRAS ──
            FilaCeldaEditarApple(etiqueta = "Código") {
                CampoTextoCeldaEditarApple(
                    valor = state.codigoBarras,
                    onValorChange = onCodigoBarrasChange,
                    placeholder = "Escanear con pistola o ingresar el código",
                    isMonospace = true,
                    isError = state.fieldErrors.containsKey("codigoBarras")
                )
            }
            state.fieldErrors["codigoBarras"]?.let { error ->
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.Error,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                )
            }
        }
    }
}

/**
 * ── SECCIÓN 3: POLÍTICAS DE VENTA Y CUIDADOS SANITARIOS (EDICIÓN) ──
 */
@Composable
fun SeccionVentaCuidadoEditarApple(
    state: EditarProductoUiState,
    onPrincipioActivoChange: (String) -> Unit,
    onLimpiarPrincipioActivoPrincipal: () -> Unit = {},
    onPrincipioActivoGlobalSelected: (PrincipioActivoGlobal) -> Unit,
    onAgregarPrincipioActivo: (PrincipioActivoGlobal) -> Unit,
    onQuitarPrincipioAdicional: (Int) -> Unit,
    onConcentracionAdicionalChange: (Int, String) -> Unit,
    onConcentracionAdicionalValorChange: (Int, String) -> Unit = { _, _ -> },
    onConcentracionAdicionalUnidadChange: (Int, String) -> Unit = { _, _ -> },
    onCrearPrincipioActivoGlobal: (String, Boolean, Boolean) -> Unit,
    onConcentracionFarmaceuticaChange: (String) -> Unit,
    onConcentracionDosisValorChange: (String) -> Unit = {},
    onConcentracionDosisUnidadChange: (String) -> Unit = {},
    onFormaFarmaceuticaChange: (String) -> Unit,
    onRegistroSanitarioChange: (String) -> Unit,
    onCondicionComercialChange: (String) -> Unit,
    onCondicionVentaChange: (CondicionVenta) -> Unit = {},
    onRequiereRecetaChange: (Boolean) -> Unit,
    onEsRefrigeradoChange: (Boolean) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var mostrarPopoverPrincipio by remember { mutableStateOf(false) }
    var agregandoPrincipio by remember { mutableStateOf(false) }
    // En esta pantalla el teclado es el del sistema (sus campos son de texto
    // normal), así que la búsqueda del popover se escribe aquí mismo.
    var busquedaPrincipio by remember { mutableStateOf("") }
    // Solo se ofrece fraccionar si la presentación física realmente lo permite (R13, R25)
    val puedeFraccionar = state.permiteFraccionarFicha

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "POLÍTICAS Y CUIDADOS",
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        TarjetaGrupo {
            // ── FILA 1: VENTA FRACCIONABLE ──
            if (puedeFraccionar) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Venta fraccionada",
                            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (state.permiteFraccionar) "Habilita venta por unidad o blíster suelto." else "Solo se expende en envase original completo.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                        )
                    }
                    SelectorBooleanoSegmentadoApple(
                        activo = state.permiteFraccionar,
                        onToggle = onPermiteFraccionarChange,
                        etiquetaFalso = "Envase completo",
                        etiquetaVerdadero = "Permite fraccionar",
                        modifier = Modifier.widthIn(min = 230.dp, max = 280.dp)
                    )
                }

                SeparadorCeldaEditarApple()
            }

            // ── FILA PRINCIPIO ACTIVO: PUERTA AUTOMÁTICA SIEMPRE VISIBLE (R13, R25) ──
            // Define si el producto es o no un medicamento, permitiendo convertir
            // un producto general a medicamento o limpiar a general sin bloqueos.
            Box(modifier = Modifier.fillMaxWidth()) {
                FilaCeldaEditarApple(
                    etiqueta = "Principio activo",
                    requerido = state.esMedicamento
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                agregandoPrincipio = false
                                mostrarPopoverPrincipio = true
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.principioActivo.ifBlank { "Solo si es medicamento / Elegir del catálogo" },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.5.sp,
                                    color = if (state.principioActivo.isNotBlank()) EstiloApple.acento else FDColors.TextTertiary.copy(alpha = 0.65f),
                                    fontWeight = if (state.principioActivo.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!state.esMedicamento) {
                                Text(
                                    text = "Opcional (define si es medicamento)",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = FDColors.TextTertiary)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.principioActivo.isNotBlank()) {
                                IconButton(
                                    onClick = onLimpiarPrincipioActivoPrincipal,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpiar principio activo",
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Elegir principio activo",
                                tint = EstiloApple.grisIcono,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                SelectorPrincipioActivoPopoverApple(
                    abierto = mostrarPopoverPrincipio,
                    onCerrar = { mostrarPopoverPrincipio = false },
                    estado = state.estadoPrincipiosActivosGlobales,
                    seleccionado = if (agregandoPrincipio) "" else state.principioActivo,
                    onSeleccionar = { principio ->
                        if (agregandoPrincipio) {
                            onAgregarPrincipioActivo(principio)
                        } else {
                            onPrincipioActivoGlobalSelected(principio)
                        }
                    },
                    onCrear = { nombre, requiereRevision ->
                        onCrearPrincipioActivoGlobal(nombre, agregandoPrincipio, requiereRevision)
                    },
                    busqueda = busquedaPrincipio,
                    onLimpiarBusqueda = { busquedaPrincipio = "" },
                    onBuscarChange = { busquedaPrincipio = it },
                    creando = state.creandoPrincipioActivoGlobal,
                    error = state.errorPrincipioActivoGlobal
                )
            }
            state.fieldErrors["principioActivo"]?.let { error ->
                Text(
                    text = error,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.Error,
                    modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                )
            }

            SeparadorCeldaEditarApple()

            // ── BLOQUE DE MEDICAMENTO (SOLO SE EXPANDE CUANDO TIENE PRINCIPIO ACTIVO) ──
            if (state.esMedicamento) {
                // Fila Concentración: Valor numérico + Selector de Unidad canónica filtrada por forma farmacéutica
                val (dosisVal, dosisUni) = CatalogoFarmaceutico.separarDosis(state.concentracionFarmaceutica)
                val unidadesConcentracion = remember(state.formaFarmaceutica) {
                    EstadoCatalogo.Disponible(
                        items = state.unidadesConcentracionDisponibles,
                        sincronizando = false
                    )
                }

                FilaCeldaEditarApple(etiqueta = "Concentración", requerido = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CampoTextoCeldaEditarApple(
                            valor = dosisVal,
                            onValorChange = onConcentracionDosisValorChange,
                            placeholder = "Ej. 500",
                            keyboardType = KeyboardType.Number,
                            isError = state.fieldErrors.containsKey("concentracionFarmaceutica"),
                            modifier = Modifier.weight(1f)
                        )
                        SelectorCatalogoDesplegableApple(
                            valor = dosisUni,
                            placeholder = "Unidad",
                            titulo = "Unidades de concentración",
                            estado = unidadesConcentracion,
                            mensajeVacio = "El catálogo de unidades está vacío.",
                            error = state.fieldErrors["concentracionFarmaceutica"],
                            onSeleccionar = onConcentracionDosisUnidadChange,
                            modifier = Modifier.width(125.dp)
                        )
                    }
                }
                state.fieldErrors["concentracionFarmaceutica"]?.let { error ->
                    Text(
                        text = error,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.Error,
                        modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                    )
                }

                SeparadorCeldaEditarApple()

                // Principios adicionales: cada uno con valor numérico de dosis y selector de unidad
                state.principiosActivosAdicionales.forEachIndexed { index, principio ->
                    val (dosisAdiVal, dosisAdiUni) = CatalogoFarmaceutico.separarDosis(principio.concentracion)
                    FilaCeldaEditarApple(etiqueta = principio.nombre, anchoEtiqueta = 140.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CampoTextoCeldaEditarApple(
                                valor = dosisAdiVal,
                                onValorChange = { onConcentracionAdicionalValorChange(index, it) },
                                placeholder = "Ej. 125",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(1f)
                            )
                            SelectorCatalogoDesplegableApple(
                                valor = dosisAdiUni,
                                placeholder = "Unidad",
                                titulo = "Unidades de concentración",
                                estado = unidadesConcentracion,
                                mensajeVacio = "El catálogo de unidades está vacío.",
                                onSeleccionar = { onConcentracionAdicionalUnidadChange(index, it) },
                                modifier = Modifier.width(120.dp)
                            )
                            IconButton(
                                onClick = { onQuitarPrincipioAdicional(index) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Quitar ${principio.nombre}",
                                    tint = FDColors.TextTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    SeparadorCeldaEditarApple()
                }

                state.fieldErrors["principiosAdicionales"]?.let { error ->
                    Text(
                        text = error,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.Error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                FilaCeldaEditarApple(etiqueta = "") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                agregandoPrincipio = true
                                mostrarPopoverPrincipio = true
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Agregar otro principio activo",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.acento
                        )
                    }
                }

                SeparadorCeldaEditarApple()

                FilaCeldaEditarApple(etiqueta = "Forma farmacéutica", requerido = true) {
                    SelectorFormaFarmaceuticaApple(
                        formaFarmaceutica = state.formaFarmaceutica,
                        error = state.fieldErrors["formaFarmaceutica"],
                        onSeleccionar = onFormaFarmaceuticaChange
                    )
                }
                state.fieldErrors["formaFarmaceutica"]?.let { error ->
                    Text(
                        text = error,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.Error,
                        modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                    )
                }

                SeparadorCeldaEditarApple()

                FilaCeldaEditarApple(etiqueta = "Registro sanitario (${state.registroSanitario.length}/60)", requerido = true) {
                    CampoTextoCeldaEditarApple(
                        valor = state.registroSanitario,
                        onValorChange = onRegistroSanitarioChange,
                        placeholder = "Ej. EE-01234 (obligatorio en medicamentos)",
                        isError = state.fieldErrors.containsKey("registroSanitario"),
                        maxLength = 60
                    )
                }
                state.fieldErrors["registroSanitario"]?.let { error ->
                    Text(
                        text = error,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.Error,
                        modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
                    )
                }

                SeparadorCeldaEditarApple()

                SelectorCondicionComercialApple(
                    condicionComercial = state.condicionComercial,
                    error = state.fieldErrors["condicionComercial"],
                    onSeleccionar = onCondicionComercialChange,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                SeparadorCeldaEditarApple()

                // Condición de venta canónica (CondicionVenta - SSOT R25)
                SelectorCondicionVentaApple(
                    condicion = CondicionVenta.desdeClave(state.clasificacionControl),
                    error = state.fieldErrors["condicionVenta"],
                    resaltadoIa = false,
                    onSeleccionar = onCondicionVentaChange,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )

                SeparadorCeldaEditarApple()

                // Refrigerado / Cadena de Frío
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Almacenamiento térmico",
                            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (state.esRefrigerado) "Requiere conservación estricta en refrigerador (2°C - 8°C)." else "Conservación a temperatura ambiente.",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = FDColors.TextSecondary)
                        )
                    }
                    SelectorBooleanoSegmentadoApple(
                        activo = state.esRefrigerado,
                        onToggle = onEsRefrigeradoChange,
                        etiquetaFalso = "Temp. ambiente",
                        etiquetaVerdadero = "Refrigerado (2-8°C)",
                        modifier = Modifier.widthIn(min = 230.dp, max = 290.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Artículo clasificado como producto general (sin cuidados médicos). Si es medicamento, selecciona su principio activo arriba.",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary)
                    )
                }
            }
        }
    }
}
