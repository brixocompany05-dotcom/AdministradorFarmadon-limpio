package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.datos.MoverCategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaMantenimientoCategoria
import kotlinx.coroutines.launch

/**
 * Mantenimiento del diccionario propio de categorías (una por farmacia).
 * Renombrar y unir mueven productos por todas las sedes, por tandas,
 * con progreso real. Nada se borra sin a dónde van sus productos.
 */
@Composable
fun DialogoMantenimientoCategorias(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val repoCategorias = remember { CategoriaRepository() }
    val repoMover = remember { MoverCategoriaRepository() }

    var diccionario by remember { mutableStateOf<List<CategoriaProducto>>(emptyList()) }
    var conteos by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var busqueda by remember { mutableStateOf("") }
    var objetivoRenombre by remember { mutableStateOf<CategoriaProducto?>(null) }
    var objetivoUnion by remember { mutableStateOf<CategoriaProducto?>(null) }
    var errorCarga by remember { mutableStateOf<String?>(null) }

    // Escucha viva del diccionario: al terminar una operación la lista se actualiza sola.
    LaunchedEffect(Unit) {
        try {
            repoCategorias.observarCategorias().collect { diccionario = it }
        } catch (e: Exception) {
            errorCarga = e.message ?: "No se pudo cargar el diccionario de categorías."
        }
    }

    // Conteos por categoría
    LaunchedEffect(diccionario) {
        if (diccionario.isEmpty()) {
            conteos = emptyMap()
            return@LaunchedEffect
        }
        val mapa = mutableMapOf<String, Int>()
        for (cat in diccionario) {
            try {
                mapa[cat.id] = repoMover.contarEnFarmacia(cat)
            } catch (_: Exception) {
            }
        }
        conteos = mapa
    }

    val filtradas = remember(busqueda, diccionario) {
        val q = CatalogoEmpaques.llaveCategoria(busqueda)
        if (q.isBlank()) diccionario
        else diccionario.filter { CatalogoEmpaques.llaveCategoria(it.nombre).contains(q) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier
                .widthIn(min = 520.dp, max = 580.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // ── 1. CABECERA EJECUTIVA ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FDColors.Primary.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.25f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Category,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "CATEGORÍAS DE TU FARMACIA",
                                style = FDType.Heading2.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = if (diccionario.isEmpty()) "Aún no hay categorías registradas" else "${diccionario.size} categoría(s) en tu diccionario",
                                style = FDType.Caption.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .padding(2.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = FDColors.Surface,
                            border = BorderStroke(0.5.dp, FDColors.Border),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = 0.5.dp)

                // ── 2. CAMPO DE BÚSQUEDA ──
                OutlinedTextField(
                    value = busqueda,
                    onValueChange = { busqueda = it },
                    placeholder = {
                        Text(
                            "Buscar categoría por nombre...",
                            style = FDType.Body.copy(fontSize = 13.sp, color = FDColors.TextTertiary)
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
                            IconButton(onClick = { busqueda = "" }) {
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
                        focusedContainerColor = FDColors.Surface,
                        unfocusedContainerColor = FDColors.Surface,
                        focusedBorderColor = FDColors.Primary,
                        unfocusedBorderColor = FDColors.Border,
                        focusedTextColor = FDColors.TextPrimary,
                        unfocusedTextColor = FDColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // ── 3. LISTADO DE CATEGORÍAS ──
                if (errorCarga != null) {
                    Text(
                        text = errorCarga!!,
                        style = FDType.Body.copy(fontSize = 12.5.sp),
                        color = FDColors.Error
                    )
                } else if (filtradas.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (busqueda.isBlank()) "Sin categorías en el diccionario todavía." else "No hay categorías que coincidan con \"$busqueda\".",
                            style = FDType.Body.copy(fontSize = 13.sp),
                            color = FDColors.TextTertiary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtradas, key = { it.id }) { cat ->
                            val conteo = conteos[cat.id]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FDColors.Surface,
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = FDColors.Primary.copy(alpha = 0.08f),
                                        border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.2f)),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Folder,
                                                contentDescription = null,
                                                tint = FDColors.Primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = cat.nombre,
                                            style = FDType.Body.copy(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = FDColors.SurfaceElevated,
                                            border = BorderStroke(0.5.dp, FDColors.Border)
                                        ) {
                                            Text(
                                                text = if (conteo == null) "… productos" else "$conteo productos",
                                                style = FDType.Caption.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    // Botones de Acción
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = { objetivoRenombre = cat },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, FDColors.Border),
                                            modifier = Modifier.heightIn(min = 34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = null,
                                                tint = FDColors.Primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Renombrar",
                                                style = FDType.Label.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = FDColors.Primary,
                                                modifier = Modifier.padding(start = 4.dp)
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = { objetivoUnion = cat },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, FDColors.Border),
                                            modifier = Modifier.heightIn(min = 34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.CallMerge,
                                                contentDescription = null,
                                                tint = FDColors.TextSecondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Unir",
                                                style = FDType.Label.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.padding(start = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 4. PIE DE DIÁLOGO ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FDBotonSecundario(
                        texto = "CERRAR",
                        onClick = onDismiss,
                        modifier = Modifier.widthIn(min = 130.dp)
                    )
                }
            }
        }
    }

    objetivoRenombre?.let { cat ->
        DialogoRenombrarCategoria(
            categoria = cat,
            diccionario = diccionario,
            onDismiss = { objetivoRenombre = null }
        )
    }
    objetivoUnion?.let { cat ->
        DialogoUnirCategoria(
            origen = cat,
            diccionario = diccionario,
            onDismiss = { objetivoUnion = null }
        )
    }
}

@Composable
private fun DialogoRenombrarCategoria(
    categoria: CategoriaProducto,
    diccionario: List<CategoriaProducto>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val repoMover = remember { MoverCategoriaRepository() }
    var nuevo by remember(categoria.id) { mutableStateOf(categoria.nombre) }
    var procesando by remember { mutableStateOf(false) }
    var avance by remember { mutableStateOf(0) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var exito by remember { mutableStateOf<String?>(null) }

    val plan = remember(nuevo, diccionario) {
        ReglaMantenimientoCategoria.planRenombre(categoria, nuevo, diccionario)
    }

    suspend fun ejecutar() {
        mensajeError = null
        exito = null
        procesando = true
        avance = 0
        try {
            when (val p = ReglaMantenimientoCategoria.planRenombre(categoria, nuevo, diccionario)) {
                is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado -> {
                    mensajeError = p.motivo
                }
                is ReglaMantenimientoCategoria.PlanRenombre.SoloTexto -> {
                    val r = repoMover.renombrarTexto(categoria, p.canonico) { avance = it.movidos }
                    exito = "Listo: ${r.movidos} productos ahora pertenecen a \"${p.canonico}\"."
                }
                is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente -> {
                    val r = repoMover.moverTodo(categoria, p.destino.id, p.destino.nombre) { avance = it.movidos }
                    exito = "Listo: ${r.movidos} productos pasaron a \"${p.destino.nombre}\"."
                }
                is ReglaMantenimientoCategoria.PlanRenombre.CrearYMover -> {
                    val destino = repoMover.asegurarDestino(p.llaveNueva, p.canonico)
                    val r = repoMover.moverTodo(categoria, destino.id, destino.nombre) { avance = it.movidos }
                    exito = "Listo: se creó \"${destino.nombre}\" con ${r.movidos} productos."
                }
            }
        } catch (e: Exception) {
            mensajeError = e.message ?: "No se pudo completar. Revisa tu conexión."
        } finally {
            procesando = false
        }
    }

    Dialog(onDismissRequest = { if (!procesando) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier
                .widthIn(min = 460.dp, max = 500.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "RENOMBRAR CATEGORÍA",
                    style = FDType.Heading2.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = FDColors.TextPrimary
                )

                Text(
                    text = "Nombre actual: \"${categoria.nombre}\"",
                    style = FDType.Body.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )

                OutlinedTextField(
                    value = nuevo,
                    onValueChange = { nuevo = it; mensajeError = null },
                    label = { Text("Nuevo nombre de categoría", style = FDType.Caption.copy(fontSize = 12.sp)) },
                    singleLine = true,
                    enabled = !procesando && exito == null,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = FDColors.Surface,
                        unfocusedContainerColor = FDColors.Surface,
                        focusedBorderColor = FDColors.Primary,
                        unfocusedBorderColor = FDColors.Border,
                        focusedTextColor = FDColors.TextPrimary,
                        unfocusedTextColor = FDColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                val avisoChoque = (plan as? ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente)?.destino
                if (avisoChoque != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FDColors.Warning.copy(alpha = 0.1f),
                        border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = FDColors.Warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "\"${avisoChoque.nombre}\" ya existe. Los productos se unirán a esa categoría.",
                                style = FDType.Caption.copy(fontSize = 12.sp, lineHeight = 15.sp),
                                color = FDColors.Warning
                            )
                        }
                    }
                }

                mensajeError?.let {
                    Text(
                        text = it,
                        style = FDType.Body.copy(fontSize = 12.5.sp),
                        color = FDColors.Error
                    )
                }

                exito?.let {
                    Text(
                        text = it,
                        style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Success
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FDBotonSecundario(
                        texto = if (exito == null) "CANCELAR" else "CERRAR",
                        onClick = onDismiss,
                        habilitado = !procesando,
                        modifier = Modifier.weight(1f)
                    )

                    if (exito == null) {
                        FDBotonPrimario(
                            texto = "GUARDAR",
                            onClick = { scope.launch { ejecutar() } },
                            habilitado = !procesando && plan !is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado,
                            cargando = procesando,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogoUnirCategoria(
    origen: CategoriaProducto,
    diccionario: List<CategoriaProducto>,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val repoMover = remember { MoverCategoriaRepository() }
    var busquedaDestino by remember(origen.id) { mutableStateOf("") }
    var destinoSel by remember(origen.id) { mutableStateOf<CategoriaProducto?>(null) }
    var procesando by remember { mutableStateOf(false) }
    var avance by remember { mutableStateOf(0) }
    var mensajeError by remember { mutableStateOf<String?>(null) }
    var exito by remember { mutableStateOf<String?>(null) }
    var conteoOrigen by remember(origen.id) { mutableStateOf<Int?>(null) }

    LaunchedEffect(origen.id) {
        try {
            conteoOrigen = repoMover.contarEnFarmacia(origen)
        } catch (_: Exception) {
        }
    }

    val candidatos = remember(busquedaDestino, diccionario) {
        ReglaMantenimientoCategoria.destinosParaUnir(origen, busquedaDestino, diccionario)
    }
    val errorUnion = remember(destinoSel) {
        destinoSel?.let { ReglaMantenimientoCategoria.validarUnion(origen, it) }
    }

    suspend fun ejecutar(destino: CategoriaProducto) {
        mensajeError = null
        exito = null
        procesando = true
        avance = 0
        try {
            val r = repoMover.moverTodo(origen, destino.id, destino.nombre) { avance = it.movidos }
            exito = "Listo: ${r.movidos} productos ahora pertenecen a \"${destino.nombre}\"."
        } catch (e: Exception) {
            mensajeError = e.message ?: "No se pudo completar. Revisa tu conexión."
        } finally {
            procesando = false
        }
    }

    Dialog(onDismissRequest = { if (!procesando) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier
                .widthIn(min = 460.dp, max = 500.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "FUSIONAR CATEGORÍA",
                    style = FDType.Heading2.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = FDColors.TextPrimary
                )

                Text(
                    text = "Los ${conteoOrigen?.toString() ?: "…"} productos de \"${origen.nombre}\" se trasladarán a la categoría de destino que elijas:",
                    style = FDType.Body.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                    color = FDColors.TextSecondary
                )

                OutlinedTextField(
                    value = busquedaDestino,
                    onValueChange = { busquedaDestino = it; destinoSel = null },
                    placeholder = { Text("Buscar categoría de destino...", style = FDType.Body.copy(fontSize = 13.sp, color = FDColors.TextTertiary)) },
                    singleLine = true,
                    enabled = !procesando && exito == null,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = FDColors.Surface,
                        unfocusedContainerColor = FDColors.Surface,
                        focusedBorderColor = FDColors.Primary,
                        unfocusedBorderColor = FDColors.Border,
                        focusedTextColor = FDColors.TextPrimary,
                        unfocusedTextColor = FDColors.TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (destinoSel == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidatos.take(5).forEach { cand ->
                            Surface(
                                onClick = { destinoSel = cand },
                                shape = RoundedCornerShape(10.dp),
                                color = FDColors.Surface,
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Folder,
                                        contentDescription = null,
                                        tint = FDColors.Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = cand.nombre,
                                        style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FDColors.Primary.copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Folder,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Destino seleccionado:",
                                        style = FDType.Caption.copy(fontSize = 11.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Text(
                                        text = destinoSel!!.nombre,
                                        style = FDType.Body.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                        color = FDColors.Primary
                                    )
                                }
                            }

                            IconButton(onClick = { destinoSel = null }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cambiar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                (mensajeError ?: errorUnion)?.let {
                    Text(it, style = FDType.Body.copy(fontSize = 12.5.sp), color = FDColors.Error)
                }

                exito?.let {
                    Text(it, style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold), color = FDColors.Success)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FDBotonSecundario(
                        texto = if (exito == null) "CANCELAR" else "CERRAR",
                        onClick = onDismiss,
                        habilitado = !procesando,
                        modifier = Modifier.weight(1f)
                    )

                    if (exito == null) {
                        FDBotonPrimario(
                            texto = "FUSIONAR",
                            onClick = { destinoSel?.let { scope.launch { ejecutar(it) } } },
                            habilitado = !procesando && destinoSel != null && errorUnion == null,
                            cargando = procesando,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
