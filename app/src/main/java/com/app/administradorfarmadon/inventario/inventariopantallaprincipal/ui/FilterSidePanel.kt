package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ProveedorFiltroInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.SortOption
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoTextoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaInterruptor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaValor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpciones
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillSeleccion
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo
import java.util.Locale

/**
 * Texto honesto del encabezado del panel de filtros.
 *
 * Dice cuántos productos pasan el filtro sobre la MISMA base con la que cuenta
 * la tabla: toda la sede cuando la foto ya llegó, o lo cargado por ahora
 * mientras viaja. Nunca afirma una sede completa que todavía no conoce.
 *
 * @param filtrados Cuántos pasan el filtro actual.
 * @param total Productos sobre los que se contó (sede completa o página cargada).
 * @param deTodaLaSede true si [total] ya es la sede completa.
 * @return Texto listo para mostrar, en lenguaje de persona.
 */
fun textoEncabezadoFiltros(filtrados: Int, total: Int, deTodaLaSede: Boolean): String = when {
    total <= 0 && deTodaLaSede -> "Nada en tu sede todavía"
    total <= 0 -> "Cargando tu sede…"
    deTodaLaSede -> "$filtrados de $total en tu sede"
    else -> "$filtrados de $total cargados por ahora"
}

/**
 * Texto del conteo que va debajo de cada opción con interruptor.
 *
 * Habla como la persona de la farmacia: "1 producto" y no "1 productos".
 *
 * @param conteo Cuántos productos cumplen la opción.
 * @return Texto listo para mostrar.
 */
fun textoConteoProductos(conteo: Int): String = when {
    conteo <= 0 -> "Ningún producto"
    conteo == 1 -> "1 producto"
    else -> "$conteo productos"
}

/**
 * Opciones de cada grupo de filtros.
 *
 * Son constantes (y no listas recreadas en cada dibujado) para que el
 * `remember` de los conteos no se invalide sin razón.
 */
private val OPCIONES_ESTADO_STOCK = listOf("Disponible", "Stock bajo", "Agotado")
private val OPCIONES_CONTROL_VENTA = listOf("Venta libre", "Con receta", "Controlado", "Refrigerado")
private val OPCIONES_VENCIMIENTO = listOf("Por vencer", "Vencido")

/**
 * Panel lateral de filtros del inventario, con el lenguaje visual de iOS.
 *
 * Muestra los filtros en tarjetas agrupadas (como Ajustes en iOS): cada grupo
 * lleva su título en mayúsculas y sus filas dentro de una tarjeta con borde
 * de pelo. Solo muestra secciones y opciones con producto real: nada
 * decorativo.
 *
 * Las ubicaciones, las categorías y los conteos de cada filtro se calculan
 * sobre toda la sede (foto+fresco): así los números de las píldoras coinciden
 * con las tarjetas de arriba y con la tabla, aunque el producto aún no esté en
 * la página cargada. Sin foto completa el panel avisa que los números todavía
 * son parciales, para no prometer de más.
 *
 * @param filterState Filtros activos que eligió la persona.
 * @param products Universo de la sede (foto+fresco), base de todos los conteos.
 * @param modifier Modificador del contenedor.
 * @param onClose Aviso para cerrar el panel.
 * @param onToggleEstadoStock Aviso al tocar un estado de stock o de vencimiento.
 * @param onToggleClasificacion Aviso al tocar un control de venta.
 * @param onToggleCategoria Aviso al tocar una categoría.
 * @param onToggleProveedor Aviso al marcar o desmarcar un proveedor.
 * @param onPrecioMaxChanged Aviso al cambiar el precio máximo.
 * @param onUbicacionChanged Aviso al elegir una ubicación.
 * @param onToggleSoloConLotes Aviso al pedir solo productos con lotes.
 * @param onToggleRequiereReceta Aviso al pedir solo productos con receta.
 * @param onToggleSoloRefrigerados Aviso al pedir solo refrigerados.
 * @param onToggleStockBajoMinimo Aviso al pedir solo stock bajo el mínimo.
 * @param onClearAll Aviso para limpiar todos los filtros.
 * @param ubicaciones Ubicaciones de toda la sede para el desplegable.
 * @param categorias Categorías de toda la sede para el filtro por categoría.
 * @param proveedores Proveedores reales de fichas y lotes de toda la sede.
 * @param opcionesCompletas false mientras la foto completa viaja (opciones parciales).
 * @param opcionOrden Orden vigente derivado de la fuente única, o null si el
 * orden viene de tocar la tabla (sin opción exacta): el panel lo dice, no miente.
 * @param onSortSelected Aviso al elegir otro orden.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSidePanel(
    filterState: InventarioFilterState,
    products: List<PharmProduct>,
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    onToggleEstadoStock: (String) -> Unit,
    onToggleClasificacion: (String) -> Unit,
    onToggleCategoria: (String) -> Unit,
    onToggleProveedor: (String) -> Unit,
    onPrecioMaxChanged: (Float) -> Unit,
    onUbicacionChanged: (String) -> Unit,
    onToggleSoloConLotes: () -> Unit,
    onToggleRequiereReceta: () -> Unit,
    onToggleSoloRefrigerados: () -> Unit,
    onToggleStockBajoMinimo: () -> Unit,
    onClearAll: () -> Unit,
    ubicaciones: List<String> = emptyList(),
    categorias: List<String> = emptyList(),
    proveedores: List<ProveedorFiltroInventario> = emptyList(),
    opcionesCompletas: Boolean = true,
    opcionOrden: SortOption? = SortOption.ALFABETICO_AZ,
    onSortSelected: (SortOption) -> Unit = {}
) {
    val conteoFiltrados = remember(products, filterState) {
        InventarioFilterLogic.applyFilters(products, filterState).size
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(EstiloApple.fondoAgrupado)
    ) {
        // ── CABECERA (iOS): título grande y "Listo" en azul ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Filtros",
                    style = EstiloApple.tituloGrande,
                    color = FDColors.TextPrimary
                )
                Text(
                    text = textoEncabezadoFiltros(conteoFiltrados, products.size, opcionesCompletas),
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                )
            }
            BotonTexto("Listo", onClose)
        }

        Text(
            text = if (opcionesCompletas) {
                "Los números de cada filtro son de todos los productos de tu sede."
            } else {
                "Cargando los productos de tu sede: por ahora los números son parciales."
            },
            style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp)
        )

        HorizontalDivider(color = EstiloApple.separador, thickness = 0.5.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            GrupoUbicacion(
                ubicaciones = ubicaciones,
                seleccionada = filterState.ubicacion,
                onSeleccionada = onUbicacionChanged
            )

            if (proveedores.isNotEmpty()) {
                GrupoProveedores(
                    proveedores = proveedores,
                    seleccionadas = filterState.proveedores,
                    productos = products,
                    onToggle = onToggleProveedor
                )
            }

            if (categorias.isNotEmpty()) {
                GrupoCategorias(
                    categorias = categorias,
                    productos = products,
                    seleccionadas = filterState.categorias,
                    onToggle = onToggleCategoria
                )
            }

            GrupoPills(
                titulo = "Estado de stock",
                opciones = OPCIONES_ESTADO_STOCK,
                productos = products,
                seleccionada = filterState.estadoStock,
                onToggle = onToggleEstadoStock,
                conteoDe = { opcion ->
                    when (opcion) {
                        "Disponible" -> products.count { InventarioFilterLogic.esDisponible(it) }
                        "Stock bajo" -> products.count { InventarioFilterLogic.esStockBajo(it) }
                        else -> products.count { InventarioFilterLogic.esAgotado(it) }
                    }
                }
            )

            GrupoPills(
                titulo = "Control de venta",
                opciones = OPCIONES_CONTROL_VENTA,
                productos = products,
                seleccionada = filterState.clasificacion,
                onToggle = onToggleClasificacion,
                conteoDe = { opcion ->
                    when (opcion) {
                        "Venta libre" -> products.count { InventarioFilterLogic.esVentaLibre(it) }
                        "Con receta" -> products.count { InventarioFilterLogic.esReceta(it) }
                        "Controlado" -> products.count { InventarioFilterLogic.esControlado(it) }
                        else -> products.count { InventarioFilterLogic.esRefrigerado(it) }
                    }
                },
                nota = if (opcionesCompletas) {
                    "Aparecen solo los que existen en tu sede."
                } else {
                    "Aparecen solo los que ya llegaron de tu sede."
                }
            )

            GrupoPills(
                titulo = "Vencimiento",
                opciones = OPCIONES_VENCIMIENTO,
                productos = products,
                seleccionada = filterState.estadoStock,
                onToggle = onToggleEstadoStock,
                conteoDe = { opcion ->
                    val hoy = HoraServidor.ahoraMs()
                    if (opcion == "Por vencer") {
                        products.count { InventarioFilterLogic.esPorVencer(it, hoy) }
                    } else {
                        products.count { InventarioFilterLogic.esVencido(it) }
                    }
                },
                nota = "«Por vencer» sale del aviso que definiste en cada ficha (90 días por defecto)."
            )

            GrupoPrecio(
                precioMax = filterState.precioMax,
                onPrecioMaxChanged = onPrecioMaxChanged
            )

            GrupoOpciones(
                productos = products,
                filterState = filterState,
                onToggleSoloConLotes = onToggleSoloConLotes,
                onToggleRequiereReceta = onToggleRequiereReceta,
                onToggleSoloRefrigerados = onToggleSoloRefrigerados,
                onToggleStockBajoMinimo = onToggleStockBajoMinimo
            )

            GrupoOrden(
                opcionOrden = opcionOrden,
                onSortSelected = onSortSelected
            )

            if (ubicaciones.isEmpty()) {
                Text(
                    text = if (opcionesCompletas) {
                        "Aún no hay ubicaciones cargadas. Crea productos con ubicación y aquí aparecerán para filtrar."
                    } else {
                        "Cargando las ubicaciones de tu sede…"
                    },
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextTertiary),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // ── PIE: limpiar filtros, como botón de texto de iOS ──
        val filtrosActivos = remember(filterState) {
            InventarioFilterLogic.contarFiltrosActivos(filterState)
        }
        if (filtrosActivos > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                BotonTexto("Limpiar filtros ($filtrosActivos)", onClearAll)
            }
        }
    }
}

/**
 * Grupo de proveedores con selección múltiple y conteos del universo de la sede.
 *
 * @param proveedores Opciones obtenidas de fichas y lotes.
 * @param seleccionadas Claves de proveedor activas en el filtro.
 * @param productos Productos base de los conteos.
 * @param onToggle Notifica la clave que se marca o desmarca.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrupoProveedores(
    proveedores: List<ProveedorFiltroInventario>,
    seleccionadas: Set<String>,
    productos: List<PharmProduct>,
    onToggle: (String) -> Unit
) {
    val conteos = remember(productos, proveedores) {
        proveedores.associate { opcion ->
            opcion.clave to productos.count { InventarioFilterLogic.coincideProveedor(it, opcion.clave) }
        }
    }
    val disponibles = proveedores.filter { (conteos[it.clave] ?: 0) > 0 }
    if (disponibles.isEmpty()) return

    TituloGrupo("Proveedor")
    TarjetaGrupo {
        FlowRow(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            disponibles.forEach { proveedor ->
                PillSeleccion(
                    etiqueta = proveedor.nombre,
                    conteo = conteos[proveedor.clave],
                    seleccionado = proveedor.clave in seleccionadas,
                    onClick = { onToggle(proveedor.clave) }
                )
            }
        }
    }
    NotaGrupo("Puedes marcar varios proveedores a la vez.")
}

/**
 * Grupo "Ubicación": una fila con el valor elegido y su menú de opciones.
 *
 * @param ubicaciones Ubicaciones de toda la sede.
 * @param seleccionada Ubicación vigente; vacía si no hay ninguna.
 * @param onSeleccionada Aviso con la ubicación elegida (vacía para limpiar).
 */
@Composable
private fun GrupoUbicacion(
    ubicaciones: List<String>,
    seleccionada: String,
    onSeleccionada: (String) -> Unit
) {
    var menuAbierto by remember { mutableStateOf(false) }
    TituloGrupo("Ubicación")
    TarjetaGrupo {
        Box {
            FilaValor(
                titulo = "",
                valor = if (seleccionada.isBlank()) "Todas las ubicaciones" else seleccionada,
                valorResaltado = seleccionada.isNotBlank()
            ) { menuAbierto = true }
            MenuOpciones(
                expanded = menuAbierto,
                onDismissRequest = { menuAbierto = false },
                opciones = ubicaciones,
                opcionVacia = "Todas las ubicaciones",
                seleccionado = seleccionada
            ) { opcion ->
                onSeleccionada(opcion)
                menuAbierto = false
            }
        }
    }
}

/**
 * Grupo "Categoría": se pueden marcar varias a la vez.
 *
 * @param categorias Categorías de toda la sede.
 * @param productos Universo de la sede, base de los conteos.
 * @param seleccionadas Categorías marcadas.
 * @param onToggle Aviso al marcar o desmarcar una categoría.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrupoCategorias(
    categorias: List<String>,
    productos: List<PharmProduct>,
    seleccionadas: Set<String>,
    onToggle: (String) -> Unit
) {
    val conteos = remember(productos, categorias) {
        categorias.associateWith { categoria ->
            productos.count { InventarioFilterLogic.categoriasDe(it).contains(categoria) }
        }
    }
    val conProductos = categorias.filter { (conteos[it] ?: 0) > 0 }
    if (conProductos.isEmpty()) return

    TituloGrupo("Categoría")
    TarjetaGrupo {
        FlowRow(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            conProductos.forEach { categoria ->
                PillSeleccion(
                    etiqueta = categoria,
                    conteo = conteos[categoria],
                    seleccionado = categoria in seleccionadas,
                    onClick = { onToggle(categoria) }
                )
            }
        }
    }
    NotaGrupo("Puedes marcar varias a la vez.")
}

/**
 * Grupo de opciones que se marcan como píldoras (estado, control, vencimiento).
 *
 * Solo aparecen las que tienen producto: nada decorativo.
 *
 * @param titulo Nombre del grupo.
 * @param opciones Opciones del grupo.
 * @param productos Universo de la sede, base de los conteos.
 * @param seleccionada Opciones ya marcadas.
 * @param onToggle Aviso al marcar o desmarcar.
 * @param conteoDe Cuántos productos cumple cada opción.
 * @param nota Explicación corta bajo el grupo (opcional).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrupoPills(
    titulo: String,
    opciones: List<String>,
    productos: List<PharmProduct>,
    seleccionada: Set<String>,
    onToggle: (String) -> Unit,
    conteoDe: (String) -> Int,
    nota: String? = null
) {
    val conteos = remember(productos, opciones) { opciones.associateWith(conteoDe) }
    val conProductos = opciones.filter { (conteos[it] ?: 0) > 0 }
    if (conProductos.isEmpty()) return

    TituloGrupo(titulo)
    TarjetaGrupo {
        FlowRow(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            conProductos.forEach { opcion ->
                PillSeleccion(
                    etiqueta = opcion,
                    conteo = conteos[opcion],
                    seleccionado = opcion in seleccionada,
                    onClick = { onToggle(opcion) }
                )
            }
        }
    }
    if (nota != null) NotaGrupo(nota)
}

/**
 * Grupo "Precio máximo": filtra por precio de compra y nunca inventa un número.
 *
 * @param precioMax Precio máximo vigente (Float.MAX_VALUE = sin límite).
 * @param onPrecioMaxChanged Aviso con el nuevo precio (o sin límite).
 */
@Composable
private fun GrupoPrecio(
    precioMax: Float,
    onPrecioMaxChanged: (Float) -> Unit
) {
    var texto by remember { mutableStateOf(precioComoTexto(precioMax)) }
    var ultimoEmitido by remember { mutableStateOf(Float.MAX_VALUE) }

    // Si el filtro se limpia desde afuera (botón "Limpiar filtros"), el campo
    // vuelve a quedar vacío: la pantalla no muestra un precio que ya no aplica.
    LaunchedEffect(precioMax) {
        if (precioMax != ultimoEmitido && precioMax >= Float.MAX_VALUE) {
            texto = ""
        }
    }

    TituloGrupo("Precio máximo")
    TarjetaGrupo {
        CampoTextoApple(
            texto = texto,
            onTextoCambiado = { nuevo ->
                val limpio = nuevo.replace(',', '.').filter { it.isDigit() || it == '.' }
                texto = limpio
                val valor = limpio.toFloatOrNull()
                val efectivo = if (valor == null || valor <= 0f) Float.MAX_VALUE else valor
                ultimoEmitido = efectivo
                onPrecioMaxChanged(efectivo)
            },
            moneda = MonedaHelper.simboloMoneda(),
            marcador = "Sin límite"
        )
    }
    NotaGrupo("Por precio de compra. Déjalo vacío para no poner límite.")
}

/**
 * Grupo "Opciones de inventario": interruptores con el conteo real.
 *
 * @param productos Universo de la sede, base de los conteos.
 * @param filterState Filtros activos.
 * @param onToggleSoloConLotes Aviso al pedir solo productos con lotes.
 * @param onToggleRequiereReceta Aviso al pedir solo productos con receta.
 * @param onToggleSoloRefrigerados Aviso al pedir solo refrigerados.
 * @param onToggleStockBajoMinimo Aviso al pedir solo stock bajo el mínimo.
 */
@Composable
private fun GrupoOpciones(
    productos: List<PharmProduct>,
    filterState: InventarioFilterState,
    onToggleSoloConLotes: () -> Unit,
    onToggleRequiereReceta: () -> Unit,
    onToggleSoloRefrigerados: () -> Unit,
    onToggleStockBajoMinimo: () -> Unit
) {
    val conteos = remember(productos) {
        mapOf(
            "soloConLotes" to productos.count { InventarioFilterLogic.esConLotes(it) },
            "requiereReceta" to productos.count { InventarioFilterLogic.esReceta(it) },
            "soloRefrigerados" to productos.count { InventarioFilterLogic.esRefrigerado(it) },
            "stockBajoMinimo" to productos.count { InventarioFilterLogic.esStockBajoMinimo(it) }
        )
    }
    if (conteos.values.none { it > 0 }) return

    TituloGrupo("Opciones de inventario")
    TarjetaGrupo {
        FilaInterruptor(
            etiqueta = "Solo con lotes",
            detalle = textoConteoProductos(conteos["soloConLotes"] ?: 0),
            activo = filterState.soloConLotes,
            onToggle = onToggleSoloConLotes
        )
        SeparadorFino()
        FilaInterruptor(
            etiqueta = "Solo con receta",
            detalle = textoConteoProductos(conteos["requiereReceta"] ?: 0),
            activo = filterState.requiereReceta,
            onToggle = onToggleRequiereReceta
        )
        SeparadorFino()
        FilaInterruptor(
            etiqueta = "Solo refrigerados",
            detalle = textoConteoProductos(conteos["soloRefrigerados"] ?: 0),
            activo = filterState.soloRefrigerados,
            onToggle = onToggleSoloRefrigerados
        )
        SeparadorFino()
        FilaInterruptor(
            etiqueta = "Stock bajo el mínimo",
            detalle = textoConteoProductos(conteos["stockBajoMinimo"] ?: 0),
            activo = filterState.stockBajoMinimo,
            onToggle = onToggleStockBajoMinimo
        )
    }
}

/**
 * Grupo "Ordenar": un solo selector con el orden vigente.
 *
 * @param opcionOrden Orden vigente, o null si el orden viene de tocar la tabla.
 * @param onSortSelected Aviso al elegir otro orden.
 */
@Composable
private fun GrupoOrden(
    opcionOrden: SortOption?,
    onSortSelected: (SortOption) -> Unit
) {
    var menuAbierto by remember { mutableStateOf(false) }
    TituloGrupo("Ordenar")
    TarjetaGrupo {
        Box {
            FilaValor(
                titulo = "",
                valor = opcionOrden?.label ?: "Orden de la tabla",
                valorResaltado = opcionOrden != null
            ) { menuAbierto = true }
            MenuOpciones(
                expanded = menuAbierto,
                onDismissRequest = { menuAbierto = false },
                opciones = listOf(
                    SortOption.FECHA_CREACION,
                    SortOption.FECHA_ANTIGUOS,
                    SortOption.ALFABETICO_AZ
                ).map { it.label },
                opcionVacia = null,
                seleccionado = opcionOrden?.label ?: ""
            ) { etiqueta ->
                val elegida = listOf(
                    SortOption.FECHA_CREACION,
                    SortOption.FECHA_ANTIGUOS,
                    SortOption.ALFABETICO_AZ
                ).firstOrNull { it.label == etiqueta }
                if (elegida != null) onSortSelected(elegida)
                menuAbierto = false
            }
        }
    }
    NotaGrupo(
        if (opcionOrden == null) {
            "Ordenaste tocando la tabla. Si quieres otro, elígelo aquí."
        } else {
            "Orden actual: ${opcionOrden.label}."
        }
    )
}

/**
 * Texto del campo de precio máximo.
 *
 * Sin límite = cadena vacía: el campo nunca inventa un número que la persona
 * no escribió.
 *
 * @param precioMax Precio máximo vigente (Float.MAX_VALUE = sin límite).
 * @return Texto del campo.
 */
fun precioComoTexto(precioMax: Float): String =
    if (precioMax >= Float.MAX_VALUE) "" else String.format(Locale.US, "%.2f", precioMax)
