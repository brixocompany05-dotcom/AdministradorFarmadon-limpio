package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaMantenimientoCategoria
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.DialogoAppleConfirmacion
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.EstadoProgresoOperacion

/**
 * Modos de acción disponibles en el espacio de trabajo de categoría.
 */
enum class ModoAccionCategoria {
    RENOMBRAR,
    FUSIONAR
}

/**
 * Aviso humano cuando el catálogo de categorías no carga.
 *
 * Pasa la falla técnica por el dueño único de avisos ([TraductorErroresHumanos]):
 * la persona lee causa simple + siguiente paso, jamás texto crudo en inglés.
 */
fun avisoFalloDiccionario(error: Throwable?): String {
    return TraductorErroresHumanos.traducir(error, "cargar tu diccionario de categorías").texto()
}

/**
 * Texto de la insignia de conteo de una categoría.
 * Preservado para consistencia y pruebas unitarias.
 */
fun textoConteoCategoria(conteo: Int?, fallo: Boolean): String {
    if (fallo) return "No se pudo contar"
    if (conteo == null) return "… productos"
    return if (conteo == 1) "1 producto" else "$conteo productos"
}

/**
 * Pantalla completa dedicada al Organizador de Categorías de la farmacia.
 *
 * Ocupa el 100% del área de la tablet sin ventanas emergentes (diálogos) que achiquen o
 * compriman el diseño:
 * - Barra superior completa con botón de regreso visible ("Volver al inventario").
 * - Columna Maestra (Izquierda, 380dp): Buscador amplio y listado vertical limpio de categorías.
 *   Fila dedicada exclusivamente al nombre, con tipografía grande (15sp), sin iconos de carpeta,
 *   sin chips de conteo ni botones ruidosos.
 * - Lienzo de Trabajo (Derecha, flexible): Área espaciosa con cabecera de categoría activa,
 *   selector de modo ergonómico (Renombrar / Fusionar), campos grandes y legibles, detección
 *   en vivo de colisiones y botón de acción cómodo.
 *
 * @param onVolver Regreso a la pantalla principal de inventario.
 * @param categorias Diccionario de categorías en vivo (dueño: el ViewModel).
 * @param errorCarga Causa en palabras simples si el diccionario no cargó.
 * @param operacion Progreso de la renombrada/fusión en curso o recién cerrada.
 * @param categoriasEnMemoria Lista de categorías de los productos en pantalla para auto-descubrimiento.
 * @param onAbrir Arranca la escucha del diccionario y el auto-descubrimiento.
 * @param onCerrar Apaga la escucha del diccionario al salir.
 * @param onRenombrar Pide al ViewModel renombrar (o unificar) la categoría.
 * @param onFusionar Pide al ViewModel mover los productos a la categoría receptora.
 * @param onContarProductos Cuenta los vinculados de una categoría en toda la farmacia.
 * @param onReintentarOperacion Repite la última operación que falló.
 * @param onCerrarOperacion Cierra la ventana de progreso.
 */
@Composable
fun PantallaMantenimientoCategorias(
    onVolver: () -> Unit,
    categorias: List<CategoriaProducto> = emptyList(),
    errorCarga: String? = null,
    operacion: EstadoProgresoOperacion? = null,
    categoriasEnMemoria: List<String> = emptyList(),
    onAbrir: (categoriasEnMemoria: List<String>) -> Unit = {},
    onCerrar: () -> Unit = {},
    onRenombrar: (origen: CategoriaProducto, nuevoNombre: String) -> Unit = { _, _ -> },
    onFusionar: (origen: CategoriaProducto, destino: CategoriaProducto) -> Unit = { _, _ -> },
    onContarProductos: suspend (CategoriaProducto) -> Int = { 0 },
    onReintentarOperacion: () -> Unit = {},
    onCerrarOperacion: () -> Unit = {}
) {
    BackHandler(onBack = onVolver)

    var busqueda by remember { mutableStateOf("") }
    var categoriaSeleccionada by remember { mutableStateOf<CategoriaProducto?>(null) }

    // La escucha del diccionario y la ejecución viven en el ViewModel: girar la
    // tablet ya no corta nada y, al volver, la pantalla pinta el mismo estado.
    LaunchedEffect(Unit) { onAbrir(categoriasEnMemoria) }
    DisposableEffect(Unit) { onDispose { onCerrar() } }

    val filtradas = remember(busqueda, categorias) {
        val q = CatalogoEmpaques.llaveCategoria(busqueda)
        if (q.isBlank()) categorias
        else categorias.filter { CatalogoEmpaques.llaveCategoria(it.nombre).contains(q) }
    }

    // La selección sigue al diccionario vivo: si la categoría abierta cambia de
    // nombre o desaparece (fusión), se muestra su versión vigente o la primera.
    LaunchedEffect(categorias) {
        categoriaSeleccionada = categorias.firstOrNull { it.id == categoriaSeleccionada?.id }
            ?: categorias.firstOrNull()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FDColors.Background)
    ) {
        // ── 1. BARRA SUPERIOR A PANTALLA COMPLETA ──
        BarraSuperiorOrganizador(
            totalCategorias = categorias.size,
            onVolver = onVolver
        )

        // ── 2. CUERPO ADAPTATIVO (MÓVIL / TABLET / ESCRITORIO) ──
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(
                    horizontal = 20.dp,
                    vertical = 16.dp
                )
        ) {
            val esPantallaEstrecha = maxWidth < 720.dp
            if (esPantallaEstrecha) {
                if (categoriaSeleccionada == null) {
                    PanelMaestroCategorias(
                        categorias = filtradas,
                        categoriaSeleccionada = null,
                        busqueda = busqueda,
                        onBusquedaChange = { busqueda = it },
                        onSeleccionarCategoria = { categoriaSeleccionada = it },
                        errorCarga = errorCarga,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        TextButton(
                            onClick = { categoriaSeleccionada = null },
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                tint = FDColors.Primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ver todas las categorías",
                                style = FDType.Body.copy(color = FDColors.Primary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            )
                        }
                        PanelLienzoTrabajo(
                            categoria = categoriaSeleccionada,
                            diccionario = categorias,
                            operacion = operacion,
                            onCategoriaActualizada = { nuevaSel ->
                                categoriaSeleccionada = nuevaSel
                            },
                            onRenombrar = onRenombrar,
                            onFusionar = onFusionar,
                            onContarProductos = onContarProductos,
                            onReintentarOperacion = onReintentarOperacion,
                            onCerrarOperacion = onCerrarOperacion,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Panel Izquierdo: Lista Maestra de Categorías
                    PanelMaestroCategorias(
                        categorias = filtradas,
                        categoriaSeleccionada = categoriaSeleccionada,
                        busqueda = busqueda,
                        onBusquedaChange = { busqueda = it },
                        onSeleccionarCategoria = { categoriaSeleccionada = it },
                        errorCarga = errorCarga,
                        modifier = Modifier
                            .widthIn(min = 320.dp, max = 380.dp)
                            .fillMaxHeight()
                    )

                    // Panel Derecho: Lienzo de Trabajo Activo
                    PanelLienzoTrabajo(
                        categoria = categoriaSeleccionada,
                        diccionario = categorias,
                        operacion = operacion,
                        onCategoriaActualizada = { nuevaSel ->
                            categoriaSeleccionada = nuevaSel
                        },
                        onRenombrar = onRenombrar,
                        onFusionar = onFusionar,
                        onContarProductos = onContarProductos,
                        onReintentarOperacion = onReintentarOperacion,
                        onCerrarOperacion = onCerrarOperacion,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

/**
 * Barra superior empresarial de ancho completo para la pantalla de categorías.
 */
@Composable
private fun BarraSuperiorOrganizador(
    totalCategorias: Int,
    onVolver: () -> Unit
) {
    Surface(
        color = FDColors.Surface,
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Botón de regreso visible y accesible
                IconButton(
                    onClick = onVolver,
                    modifier = Modifier.size(42.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FDColors.SurfaceElevated,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver al inventario",
                                tint = FDColors.TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Ícono distintivo
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FDColors.Primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.3f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Category,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Título y descripción amplia
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ORGANIZADOR DE CATEGORÍAS",
                            style = FDType.Heading1.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = FDColors.TextPrimary
                        )
                        if (totalCategorias > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = FDColors.Primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "$totalCategorias categorías",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.Primary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "Edita nombres de categoría o fusiona duplicados con actualización inmediata en todas tus sucursales",
                        style = FDType.Body.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }

            // Botón de salida cómodo a la derecha
            FDBotonSecundario(
                texto = "Volver al inventario",
                onClick = onVolver,
                modifier = Modifier.height(44.dp)
            )
        }
    }
}

/**
 * Panel Maestro (Izquierda): Lista espaciosa de categorías con buscador de 48dp.
 *
 * Sin icono de carpeta, sin chips de conteo ni botones ruidosos. Fila dedicada 100% al nombre.
 */
@Composable
private fun PanelMaestroCategorias(
    categorias: List<CategoriaProducto>,
    categoriaSeleccionada: CategoriaProducto?,
    busqueda: String,
    onBusquedaChange: (String) -> Unit,
    onSeleccionarCategoria: (CategoriaProducto) -> Unit,
    errorCarga: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = FDColors.Surface,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Título de la sección izquierda
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "CATÁLOGO DE CATEGORÍAS",
                    style = FDType.Caption.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = "${categorias.size} en lista",
                    style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextTertiary
                )
            }

            // Buscador amplio
            OutlinedTextField(
                value = busqueda,
                onValueChange = onBusquedaChange,
                placeholder = {
                    Text(
                        "Buscar categoría...",
                        style = FDType.Body.copy(fontSize = 14.sp, color = FDColors.TextTertiary)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (busqueda.isNotEmpty()) {
                        IconButton(onClick = { onBusquedaChange("") }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Limpiar",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = FDColors.SurfaceElevated,
                    unfocusedContainerColor = FDColors.SurfaceElevated,
                    focusedBorderColor = FDColors.Primary,
                    unfocusedBorderColor = FDColors.Border,
                    focusedTextColor = FDColors.TextPrimary,
                    unfocusedTextColor = FDColors.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            )

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

            // Lista de categorías
            if (errorCarga != null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = errorCarga,
                        style = FDType.Body.copy(fontSize = 13.sp),
                        color = FDColors.Error,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (categorias.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = if (busqueda.isBlank()) "No hay categorías registradas" else "No se encontraron coincidencias para \"$busqueda\"",
                            style = FDType.Body.copy(fontSize = 13.5.sp),
                            color = FDColors.TextTertiary,
                            textAlign = TextAlign.Center
                        )
                        if (busqueda.isNotBlank()) {
                            TextButton(onClick = { onBusquedaChange("") }) {
                                Text(
                                    text = "Limpiar filtro",
                                    style = FDType.Caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Primary
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categorias, key = { it.id }) { cat ->
                        val estaSeleccionada = cat.id == categoriaSeleccionada?.id
                        Surface(
                            onClick = { onSeleccionarCategoria(cat) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (estaSeleccionada) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SurfaceElevated,
                            border = BorderStroke(
                                if (estaSeleccionada) 1.5.dp else 0.5.dp,
                                if (estaSeleccionada) FDColors.Primary else FDColors.Border
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = cat.nombre,
                                    style = FDType.Body.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = if (estaSeleccionada) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (estaSeleccionada) FDColors.Primary else FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                if (estaSeleccionada) {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = FDColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Panel de Lienzo de Trabajo (Derecha): Ocupa todo el espacio flexible disponible
 * con máxima legibilidad y confort táctil.
 */
@Composable
private fun PanelLienzoTrabajo(
    categoria: CategoriaProducto?,
    diccionario: List<CategoriaProducto>,
    operacion: EstadoProgresoOperacion?,
    onCategoriaActualizada: (CategoriaProducto) -> Unit,
    onRenombrar: (CategoriaProducto, String) -> Unit,
    onFusionar: (CategoriaProducto, CategoriaProducto) -> Unit,
    onContarProductos: suspend (CategoriaProducto) -> Int,
    onReintentarOperacion: () -> Unit,
    onCerrarOperacion: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = FDColors.Surface,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier
    ) {
        if (categoria == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = FDColors.Primary.copy(alpha = 0.08f),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Category,
                                contentDescription = null,
                                tint = FDColors.Primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Text(
                        text = "Selecciona una categoría",
                        style = FDType.Heading1.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Toca cualquier categoría en la lista de la izquierda para editar su nombre o trasladar sus productos a otra categoría.",
                        style = FDType.Body.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Surface
        }

        var modoAccion by remember(categoria.id) { mutableStateOf(ModoAccionCategoria.RENOMBRAR) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // ── CABECERA DEL LIENZO DE TRABAJO ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "CATEGORÍA SELECCIONADA",
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = FDColors.Primary
                    )
                    Text(
                        text = categoria.nombre,
                        style = FDType.Heading1.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary
                    )
                }

                // Selector ergonómico de modo (Renombrar / Fusionar)
                SelectorModoPildora(
                    modoActual = modoAccion,
                    onModoChange = { modoAccion = it }
                )
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)

            // ── ÁREA DE TRABAJO DINÁMICA CON TRANSICIÓN SUAVE ──
            AnimatedContent(
                targetState = modoAccion,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                },
                label = "transicionModoOrganizador",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { modo ->
                when (modo) {
                    ModoAccionCategoria.RENOMBRAR -> {
                        LienzoRenombrarCategoria(
                            categoria = categoria,
                            diccionario = diccionario,
                            operacion = operacion,
                            onRenombrar = onRenombrar,
                            onReintentarOperacion = onReintentarOperacion,
                            onCerrarOperacion = onCerrarOperacion,
                            onRenombradoExitoso = onCategoriaActualizada,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    ModoAccionCategoria.FUSIONAR -> {
                        LienzoFusionarCategoria(
                            categoria = categoria,
                            diccionario = diccionario,
                            operacion = operacion,
                            onFusionar = onFusionar,
                            onContarProductos = onContarProductos,
                            onReintentarOperacion = onReintentarOperacion,
                            onCerrarOperacion = onCerrarOperacion,
                            onFusionExitosa = onCategoriaActualizada,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Píldoras ergonómicas para alternar entre Renombrar y Fusionar.
 */
@Composable
private fun SelectorModoPildora(
    modoActual: ModoAccionCategoria,
    onModoChange: (ModoAccionCategoria) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FDColors.SurfaceElevated,
        border = BorderStroke(1.dp, FDColors.Border)
    ) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val esRenombrar = modoActual == ModoAccionCategoria.RENOMBRAR
            Surface(
                onClick = { onModoChange(ModoAccionCategoria.RENOMBRAR) },
                shape = RoundedCornerShape(9.dp),
                color = if (esRenombrar) FDColors.Primary.copy(alpha = 0.15f) else FDColors.SurfaceElevated,
                border = if (esRenombrar) BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.4f)) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        tint = if (esRenombrar) FDColors.Primary else FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Renombrar",
                        style = FDType.Body.copy(
                            fontSize = 13.sp,
                            fontWeight = if (esRenombrar) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (esRenombrar) FDColors.Primary else FDColors.TextSecondary
                    )
                }
            }

            val esFusionar = modoActual == ModoAccionCategoria.FUSIONAR
            Surface(
                onClick = { onModoChange(ModoAccionCategoria.FUSIONAR) },
                shape = RoundedCornerShape(9.dp),
                color = if (esFusionar) FDColors.Primary.copy(alpha = 0.15f) else FDColors.SurfaceElevated,
                border = if (esFusionar) BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.4f)) else null
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.CallMerge,
                        contentDescription = null,
                        tint = if (esFusionar) FDColors.Primary else FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Fusionar",
                        style = FDType.Body.copy(
                            fontSize = 13.sp,
                            fontWeight = if (esFusionar) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (esFusionar) FDColors.Primary else FDColors.TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Lienzo espacioso para renombrar categoría.
 */
@Composable
private fun LienzoRenombrarCategoria(
    categoria: CategoriaProducto,
    diccionario: List<CategoriaProducto>,
    operacion: EstadoProgresoOperacion?,
    onRenombrar: (CategoriaProducto, String) -> Unit,
    onReintentarOperacion: () -> Unit,
    onCerrarOperacion: () -> Unit,
    onRenombradoExitoso: (CategoriaProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    var nuevoNombre by remember(categoria.id) { mutableStateOf(categoria.nombre) }
    var confirmandoRenombre by remember { mutableStateOf(false) }

    val plan = remember(nuevoNombre, diccionario, categoria.id) {
        ReglaMantenimientoCategoria.planRenombre(categoria, nuevoNombre, diccionario)
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Tarjeta informativa transparente y profesional
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "¿Cómo funciona el cambio de nombre de categoría?",
                        style = FDType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "• Actualización en cascada: El nuevo nombre se sincroniza en todos los productos asociados en todas las sucursales.",
                        style = FDType.Body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "• Inventario y dinero blindados: Existencias físicas, lotes FEFO, fechas de vencimiento, costos y precios permanecen 100% intactos.",
                        style = FDType.Body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "• Operación 100% segura: Si se interrumpe la conexión, ningún dato se modifica. Si el nombre ya existe en otra categoría, el sistema te ofrecerá unificarlas automáticamente.",
                        style = FDType.Body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        // Campo de entrada grande y legible con controles ergonómicos
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Nuevo nombre para la categoría:",
                style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            OutlinedTextField(
                value = nuevoNombre,
                onValueChange = {
                    nuevoNombre = it
                },
                placeholder = {
                    Text(
                        "Ej: Analgésicos y Antiinflamatorios",
                        style = FDType.Body.copy(fontSize = 15.sp, color = FDColors.TextTertiary)
                    )
                },
                trailingIcon = {
                    if (nuevoNombre != categoria.nombre && operacion?.enCurso != true) {
                        IconButton(
                            onClick = { nuevoNombre = categoria.nombre },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Restablecer nombre original",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                enabled = operacion?.enCurso != true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        val enCurso = operacion?.enCurso == true
                        val nombreLimpio = CatalogoEmpaques.limpiarCategoria(nuevoNombre)
                        val puede = !enCurso &&
                                nombreLimpio.isNotBlank() &&
                                nombreLimpio != categoria.nombre &&
                                plan !is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado
                        if (puede) confirmandoRenombre = true
                    }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = FDColors.SurfaceElevated,
                    unfocusedContainerColor = FDColors.SurfaceElevated,
                    focusedBorderColor = FDColors.Primary,
                    unfocusedBorderColor = FDColors.Border,
                    focusedTextColor = FDColors.TextPrimary,
                    unfocusedTextColor = FDColors.TextPrimary
                ),
                textStyle = FDType.Body.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Medium),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            )
        }

        // Tarjeta visual comparativa antes / después
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "NOMBRE ACTUAL",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        text = categoria.nombre,
                        style = FDType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .size(18.dp)
                )

                val nombreCanonicoCatalogo = when (val p = plan) {
                    is ReglaMantenimientoCategoria.PlanRenombre.SoloTexto -> p.canonico
                    is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente -> p.destino.nombre
                    is ReglaMantenimientoCategoria.PlanRenombre.CrearYMover -> p.canonico
                    else -> CatalogoEmpaques.limpiarCategoria(nuevoNombre).ifBlank { nuevoNombre.trim() }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "NUEVO NOMBRE EN CATÁLOGO",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Primary
                    )
                    Text(
                        text = if (nuevoNombre.trim().isNotBlank()) nombreCanonicoCatalogo else "Escribe un nombre...",
                        style = FDType.Body.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (nuevoNombre.trim().isNotBlank() && nombreCanonicoCatalogo != categoria.nombre) FDColors.Primary else FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Análisis en tiempo real del nombre ingresado
        if (nuevoNombre.trim().isNotEmpty() && nuevoNombre.trim() != categoria.nombre) {
            when (plan) {
                is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FDColors.Error.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Warning, contentDescription = null, tint = FDColors.Error, modifier = Modifier.size(18.dp))
                            Text(plan.motivo, style = FDType.Body.copy(fontSize = 13.sp), color = FDColors.Error)
                        }
                    }
                }
                is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FDColors.Warning.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                            Text(
                                "Ya existe una categoría llamada \"${plan.destino.nombre}\". Al guardar se unificarán todos los productos en esa categoría receptora.",
                                style = FDType.Body.copy(fontSize = 13.sp),
                                color = FDColors.Warning
                            )
                        }
                    }
                }
                is ReglaMantenimientoCategoria.PlanRenombre.SoloTexto -> {
                    Text(
                        "Se actualizará el nombre en el catálogo y en todos los productos asociados.",
                        style = FDType.Body.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
                is ReglaMantenimientoCategoria.PlanRenombre.CrearYMover -> {
                    Text(
                        "Se creará la nueva categoría y se trasladarán todos los productos vinculados.",
                        style = FDType.Body.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Diálogo preventivo de confirmación antes de la ejecución atómica
        if (confirmandoRenombre) {
            val nombreDestino = when (val p = plan) {
                is ReglaMantenimientoCategoria.PlanRenombre.SoloTexto -> p.canonico
                is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente -> p.destino.nombre
                is ReglaMantenimientoCategoria.PlanRenombre.CrearYMover -> p.canonico
                else -> nuevoNombre.trim()
            }
            val esUnionImplicita = plan is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente

            DialogoAppleConfirmacion(
                titulo = if (esUnionImplicita) "¿Unificar en \"$nombreDestino\"?" else "¿Cambiar nombre de categoría?",
                mensaje = if (esUnionImplicita) {
                    "Ya existe una categoría llamada \"$nombreDestino\". Todos los productos registrados en \"${categoria.nombre}\" se fusionarán en ella en todas las sucursales."
                } else {
                    "Se actualizará el nombre de \"${categoria.nombre}\" a \"$nombreDestino\" en todos sus productos asociados en todas las sucursales."
                },
                detalleAdicional = "La operación se procesará de manera segura (todo o nada). No se afectarán costos, precios, lotes ni existencias.",
                textoConfirmar = if (esUnionImplicita) "Fusionar y unificar" else "Cambiar nombre",
                textoCancelar = "Cancelar",
                esDestructivo = false,
                icono = if (esUnionImplicita) Icons.AutoMirrored.Outlined.CallMerge else Icons.Outlined.Edit,
                onConfirmar = {
                    confirmandoRenombre = false
                    onRenombrar(categoria, nuevoNombre)
                },
                onCancelar = { confirmandoRenombre = false }
            )
        }

        // Diálogo modal empresarial de progreso en vivo todo-o-nada
        operacion?.let { ep ->
            DialogoProgresoOperacionCategoria(
                estado = ep,
                onCerrar = {
                    val exito = ep.exitoMensaje != null
                    val res = ep.resultado
                    onCerrarOperacion()
                    if (exito && res != null) {
                        onRenombradoExitoso(res)
                    }
                },
                onReintentar = if (ep.errorMensaje != null) onReintentarOperacion else null
            )
        }

        // Botón principal de guardado
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            val enCurso = operacion?.enCurso == true
            val nombreLimpio = CatalogoEmpaques.limpiarCategoria(nuevoNombre)
            val puedeGuardar = !enCurso &&
                    nombreLimpio.isNotBlank() &&
                    nombreLimpio != categoria.nombre &&
                    plan !is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado

            FDBotonPrimario(
                texto = if (enCurso) "Guardando..." else "Guardar nombre",
                onClick = { confirmandoRenombre = true },
                habilitado = puedeGuardar,
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 180.dp)
            )
        }
    }
}

/**
 * Lienzo espacioso para fusionar categoría.
 */
@Composable
private fun LienzoFusionarCategoria(
    categoria: CategoriaProducto,
    diccionario: List<CategoriaProducto>,
    operacion: EstadoProgresoOperacion?,
    onFusionar: (CategoriaProducto, CategoriaProducto) -> Unit,
    onContarProductos: suspend (CategoriaProducto) -> Int,
    onReintentarOperacion: () -> Unit,
    onCerrarOperacion: () -> Unit,
    onFusionExitosa: (CategoriaProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    var busquedaDestino by remember(categoria.id) { mutableStateOf("") }
    var destinoSel by remember(categoria.id) { mutableStateOf<CategoriaProducto?>(null) }
    var conteoOrigen by remember(categoria.id) { mutableStateOf<Int?>(null) }
    var conteoDestino by remember(destinoSel?.id) { mutableStateOf<Int?>(null) }
    var confirmandoFusion by remember { mutableStateOf(false) }

    // Conteos reales de la operación: si la red falla, la persona ve la causa
    // y reintenta. Nunca se fusiona a ciegas con un conteo desconocido (F6:
    // un fallo jamás se disfraza de "Contando..." eterno).
    var errorConteoOrigen by remember(categoria.id) { mutableStateOf<String?>(null) }
    var errorConteoDestino by remember(categoria.id) { mutableStateOf<String?>(null) }
    var intentoConteoOrigen by remember(categoria.id) { mutableStateOf(0) }
    var intentoConteoDestino by remember(categoria.id) { mutableStateOf(0) }

    LaunchedEffect(categoria.id, intentoConteoOrigen) {
        errorConteoOrigen = null
        conteoOrigen = null
        try {
            conteoOrigen = onContarProductos(categoria)
        } catch (e: Exception) {
            errorConteoOrigen = TraductorErroresHumanos.traducir(
                e, "contar los productos de la categoría"
            ).texto()
        }
    }

    LaunchedEffect(destinoSel?.id, intentoConteoDestino) {
        val dest = destinoSel
        if (dest == null) {
            conteoDestino = null
            errorConteoDestino = null
            return@LaunchedEffect
        }
        errorConteoDestino = null
        conteoDestino = null
        try {
            conteoDestino = onContarProductos(dest)
        } catch (e: Exception) {
            errorConteoDestino = TraductorErroresHumanos.traducir(
                e, "contar los productos de la categoría"
            ).texto()
        }
    }

    val candidatos = remember(busquedaDestino, diccionario, categoria.id) {
        ReglaMantenimientoCategoria.destinosParaUnir(categoria, busquedaDestino, diccionario)
    }

    val errorUnion = remember(destinoSel, categoria.id) {
        destinoSel?.let { ReglaMantenimientoCategoria.validarUnion(categoria, it) }
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Tarjeta informativa transparente y profesional
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.CallMerge,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "¿Qué sucede exactamente al fusionar esta categoría?",
                        style = FDType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "• Traslado total de productos: Los ${conteoOrigen?.let { "$it productos" } ?: "productos"} de \"${categoria.nombre}\" pasan a la categoría receptora conservando existencias, costos, lotes y precios.",
                        style = FDType.Body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "• La categoría antigua se elimina del catálogo: Al quedar con 0 productos, \"${categoria.nombre}\" se retira definitivamente para no dejar categorías vacías ni nombres fantasma.",
                        style = FDType.Body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "• Operación 100% segura: Si ocurre algún corte de conexión, ningún dato se modifica y la categoría antigua no se elimina. Tu catálogo nunca queda partido.",
                        style = FDType.Body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        val noHayOtrasCategorias = remember(diccionario, categoria.id) {
            diccionario.none { it.id != categoria.id }
        }

        if (noHayOtrasCategorias) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = FDColors.SurfaceElevated,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Se requieren al menos 2 categorías para realizar una fusión. Actualmente \"${categoria.nombre}\" es la única categoría registrada en tu catálogo. Si deseas modificar su nombre, utiliza la opción Renombrar.",
                        style = FDType.Body.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        // Falla del conteo: se dice y se reintenta. Sin el número real no se
        // fusiona (nunca a ciegas). Vive fuera de la tarjeta de destino para
        // que se vea aunque todavía no se haya elegido destino.
        val errorConteo = errorConteoOrigen ?: errorConteoDestino
        if (errorConteo != null) {
            Surface(
                color = FDColors.Error.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = errorConteo,
                        style = FDType.Body.copy(fontSize = 13.sp),
                        color = FDColors.Error
                    )
                    FDBotonSecundario(
                        texto = "Volver a contar",
                        onClick = {
                            if (errorConteoOrigen != null) intentoConteoOrigen++
                            if (errorConteoDestino != null) intentoConteoDestino++
                        },
                        modifier = Modifier.height(40.dp)
                    )
                }
            }
        }

        if (!noHayOtrasCategorias) {
            // Selección de categoría receptora
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Selecciona la categoría de destino (receptora):",
                    style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )

                if (destinoSel == null) {
                    OutlinedTextField(
                        value = busquedaDestino,
                        onValueChange = { busquedaDestino = it },
                        placeholder = {
                            Text(
                                "Buscar categoría receptora...",
                                style = FDType.Body.copy(fontSize = 14.sp, color = FDColors.TextTertiary)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (busquedaDestino.isNotEmpty()) {
                                IconButton(
                                    onClick = { busquedaDestino = "" },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpiar búsqueda",
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        enabled = operacion?.enCurso != true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = FDColors.SurfaceElevated,
                            unfocusedContainerColor = FDColors.SurfaceElevated,
                            focusedBorderColor = FDColors.Primary,
                            unfocusedBorderColor = FDColors.Border,
                            focusedTextColor = FDColors.TextPrimary,
                            unfocusedTextColor = FDColors.TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    )

                    // Contenedor scrollable dedicado para candidatas
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FDColors.SurfaceElevated.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 280.dp)
                    ) {
                        if (candidatos.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (busquedaDestino.isBlank()) "No hay otras categorías disponibles como destino" else "No se encontraron coincidencias para \"$busquedaDestino\"",
                                        style = FDType.Body.copy(fontSize = 13.5.sp),
                                        color = FDColors.TextTertiary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (busquedaDestino.isNotBlank()) {
                                        TextButton(onClick = { busquedaDestino = "" }) {
                                            Text(
                                                text = "Limpiar búsqueda",
                                                style = FDType.Caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                                                color = FDColors.Primary
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(candidatos, key = { it.id }) { cand ->
                                    Surface(
                                        onClick = { destinoSel = cand },
                                        shape = RoundedCornerShape(10.dp),
                                        color = FDColors.Surface,
                                        border = BorderStroke(0.5.dp, FDColors.Border),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = cand.nombre,
                                                style = FDType.Body.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                                                color = FDColors.TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Elegir como destino",
                                                    style = FDType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                                    color = FDColors.Primary
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = null,
                                                    tint = FDColors.Primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Tarjeta de destino seleccionado con balance y ecuación de impacto
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FDColors.Primary.copy(alpha = 0.08f),
                        border = BorderStroke(1.5.dp, FDColors.Primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = FDColors.Primary.copy(alpha = 0.15f),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.CallMerge,
                                                contentDescription = null,
                                                tint = FDColors.Primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "CATEGORÍA RECEPTORA DESTINO",
                                            style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.Primary
                                        )
                                        Text(
                                            text = destinoSel!!.nombre,
                                            style = FDType.Heading2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                }
                                if (operacion?.enCurso != true) {
                                    TextButton(onClick = { destinoSel = null }) {
                                        Text(
                                            text = "Cambiar destino",
                                            style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.Primary
                                        )
                                    }
                                }
                            }

                            // Ecuación de impacto y balance numérico
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = FDColors.SurfaceElevated,
                                border = BorderStroke(0.5.dp, FDColors.Border)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceAround
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Origen a trasladar", style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextSecondary)
                                        Text(
                                            text = conteoOrigen?.let { "$it productos" } ?: "Contando...",
                                            style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                    Text("+", style = FDType.Heading2.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Destino actual", style = FDType.Caption.copy(fontSize = 11.sp), color = FDColors.TextSecondary)
                                        Text(
                                            text = conteoDestino?.let { "$it productos" } ?: "Contando...",
                                            style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextPrimary
                                        )
                                    }
                                    Text("=", style = FDType.Heading2.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = FDColors.Primary)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Total resultante", style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.Primary)
                                        val totalCalc = if (conteoOrigen != null && conteoDestino != null) {
                                            "${conteoOrigen!! + conteoDestino!!} productos"
                                        } else {
                                            "Calculando..."
                                        }
                                        Text(
                                            text = totalCalc,
                                            style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.Primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Error de validación
        errorUnion?.let {
            Text(it, style = FDType.Body.copy(fontSize = 13.sp), color = FDColors.Error)
        }

        Spacer(modifier = Modifier.weight(1f))

        // Diálogo preventivo de confirmación antes de la fusión
        if (confirmandoFusion && destinoSel != null) {
            val totalDetalle = if (conteoOrigen != null && conteoDestino != null) {
                " y la categoría receptora pasará a tener ${conteoOrigen!! + conteoDestino!!} productos en total"
            } else ""
            val textoOrigen = if (conteoOrigen != null) "los $conteoOrigen productos registrados" else "todos los productos registrados"

            DialogoAppleConfirmacion(
                titulo = "¿Fusionar categoría \"${categoria.nombre}\"?",
                mensaje = "Se trasladarán $textoOrigen en \"${categoria.nombre}\" a \"${destinoSel!!.nombre}\"$totalDetalle en todas las sucursales.",
                detalleAdicional = "Al finalizar la operación, la categoría origen \"${categoria.nombre}\" se eliminará definitivamente del catálogo para no dejar registros vacíos.",
                textoConfirmar = "Fusionar y trasladar",
                textoCancelar = "Cancelar",
                esDestructivo = false,
                icono = Icons.AutoMirrored.Outlined.CallMerge,
                onConfirmar = {
                    confirmandoFusion = false
                    val dest = destinoSel
                    if (dest != null) onFusionar(categoria, dest)
                },
                onCancelar = { confirmandoFusion = false }
            )
        }

        // Diálogo modal empresarial de progreso en vivo todo-o-nada
        operacion?.let { ep ->
            DialogoProgresoOperacionCategoria(
                estado = ep,
                onCerrar = {
                    val exito = ep.exitoMensaje != null
                    val destFinal = ep.resultado
                    onCerrarOperacion()
                    if (exito && destFinal != null) {
                        destinoSel = null
                        onFusionExitosa(destFinal)
                    }
                },
                onReintentar = if (ep.errorMensaje != null) onReintentarOperacion else null
            )
        }

        // Botón principal de fusión
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            val enCurso = operacion?.enCurso == true
            // Solo se fusiona con el conteo real: sin saber cuántos productos
            // se mueven, la operación se hace a ciegas.
            val puedeFusionar = !enCurso &&
                destinoSel != null &&
                errorUnion == null &&
                conteoOrigen != null &&
                conteoDestino != null &&
                errorConteoOrigen == null &&
                errorConteoDestino == null

            FDBotonPrimario(
                texto = if (enCurso) "Fusionando..." else "Fusionar productos",
                onClick = { confirmandoFusion = true },
                habilitado = puedeFusionar,
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 190.dp)
            )
        }
    }
}

/**
 * Texto legible que describe el avance numérico de productos procesados.
 *
 * @param hechos Productos actualizados hasta el momento.
 * @param total Total de productos vinculados.
 * @return Texto formateado honesto ("Van N de M productos" o "Moviendo productos…").
 */
internal fun textoProgresoMovimiento(hechos: Int, total: Int): String =
    if (total > 0) "Van $hechos de $total productos" else "Moviendo productos…"
