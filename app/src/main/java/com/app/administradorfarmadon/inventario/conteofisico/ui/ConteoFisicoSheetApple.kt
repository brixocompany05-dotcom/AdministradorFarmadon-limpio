package com.app.administradorfarmadon.inventario.conteofisico.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.inventario.conteofisico.logica.ConteoFisicoUiState
import com.app.administradorfarmadon.inventario.conteofisico.logica.LineaConteoFisico
import com.app.administradorfarmadon.inventario.conteofisico.logica.ModoConteoFisico
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.Locale
import kotlin.math.abs

/**
 * Vista integrada estilo Apple iPadOS para sesiones de Toma de Conteo Físico masivo (R31, R33).
 *
 * Se renderiza dentro del área de Inventario (sin tapar la barra lateral izquierda) con
 * cabecera de navegación limpia, tarjeta de control unificada (modo + buscador) y
 * barra inferior de resumen y confirmación.
 */
@Composable
fun ConteoFisicoSheetApple(
    uiState: ConteoFisicoUiState,
    sucursalActualNombre: String,
    productosSede: List<PharmProduct>,
    onSeleccionarModo: (ModoConteoFisico) -> Unit,
    onSeleccionarFiltroGrupo: (String) -> Unit,
    onBusquedaChange: (String) -> Unit,
    onEscanearOAgregar: (PharmProduct, Boolean) -> Unit,
    onActualizarContado: (String, Double?) -> Unit,
    onActualizarVencimiento: (String, String) -> Unit = { _, _ -> },
    onSeleccionarLote: (String, String) -> Unit = { _, _ -> },
    onMarcarCuadra: (String) -> Unit,
    onQuitarLinea: (String) -> Unit,
    onMotivoChange: (String) -> Unit,
    onAplicarAjustes: () -> Unit,
    onCerrar: () -> Unit
) {
    val densidadActual = LocalDensity.current
    val densidadCompacta = remember(densidadActual) {
        Density(density = densidadActual.density * 0.95f, fontScale = densidadActual.fontScale)
    }

    val categorias = remember(productosSede) {
        productosSede.mapNotNull { it.category.trim().takeIf { c -> c.isNotBlank() } }.distinct().sorted()
    }
    val ubicaciones = remember(productosSede) {
        productosSede.mapNotNull { it.ubicacion.trim().takeIf { u -> u.isNotBlank() } }.distinct().sorted()
    }

    val sugerenciasBusqueda = remember(productosSede, uiState.busqueda, uiState.modo) {
        val q = uiState.busqueda.trim()
        if (q.isBlank() || uiState.modo != ModoConteoFisico.ESCANER_LIBRE) emptyList()
        else productosSede.filter {
            it.activo && (it.name.contains(q, ignoreCase = true) ||
                it.code.contains(q, ignoreCase = true) ||
                it.secondaryCodes.any { c -> c.contains(q, ignoreCase = true) })
        }.take(6)
    }

    val lineasFiltradas = remember(uiState.lineas, uiState.busqueda) {
        val q = uiState.busqueda.trim()
        if (q.isBlank()) uiState.lineas
        else uiState.lineas.filter { linea ->
            linea.producto.name.contains(q, ignoreCase = true) ||
                linea.producto.code.contains(q, ignoreCase = true) ||
                linea.producto.secondaryCodes.any { c -> c.contains(q, ignoreCase = true) }
        }
    }

    var limiteVisible by remember(uiState.modo, uiState.filtroSeleccionado, uiState.busqueda) {
        mutableIntStateOf(50)
    }

    val lineasMostradas = remember(lineasFiltradas, limiteVisible) {
        if (lineasFiltradas.size <= limiteVisible) lineasFiltradas
        else lineasFiltradas.take(limiteVisible)
    }

    val controllerTeclado = LocalVioraKeyboardController.current
    val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val tecladoVioraVisible = controllerTeclado?.visible == true && tecladoVioraHabilitado
    val tecladoVisible = tecladoVioraVisible || WindowInsets.ime.getBottom(densidadActual) > 0
    val sesionActivaId = controllerTeclado?.sesionActiva?.idCampo
    val editandoLineaConTeclado = tecladoVisible && sesionActivaId?.startsWith("conteo_cant_") == true
    val listaState = rememberLazyListState()

    CompositionLocalProvider(LocalDensity provides densidadCompacta) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(EstiloApple.fondoLienzoInterior)
        ) {
            // Cabecera limpia sin textos sueltos ni iconos azules
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(
                        top = if (tecladoVisible) 8.dp else 18.dp,
                        bottom = if (tecladoVisible) 6.dp else 10.dp
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .toqueApple(enabled = !uiState.aplicando, onClick = onCerrar)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver a Inventario",
                            tint = if (uiState.aplicando) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (uiState.aplicando) "Aplicando…" else "Inventario",
                            color = if (uiState.aplicando) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Text(
                        text = "Conteo físico",
                        color = EstiloApple.textoTitulo,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                BotonGuiaDirecta(tutorialId = "lote_ajustar_conteo")
            }

            // Buscador ovalado + botón único de Filtro
            var menuFiltroAbierto by remember { mutableStateOf(false) }
            var subMenuFiltro by remember { mutableStateOf<ModoConteoFisico?>(null) }

            val filtroActivoTexto = when (uiState.modo) {
                ModoConteoFisico.TODA_LA_SEDE -> null
                ModoConteoFisico.ESCANER_LIBRE -> "Solo escaneados"
                ModoConteoFisico.POR_CATEGORIA -> uiState.filtroSeleccionado.ifBlank { "Categoría" }
                ModoConteoFisico.POR_UBICACION -> uiState.filtroSeleccionado.ifBlank { "Estante" }
            }

            val ocultarBuscadorSecundario = editandoLineaConTeclado && uiState.busqueda.isEmpty()
            if (!ocultarBuscadorSecundario) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(top = 4.dp, bottom = if (tecladoVisible) 6.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BuscadorApple(
                        texto = uiState.busqueda,
                        onTextoCambiado = onBusquedaChange,
                        marcador = "Escanear código de barras o buscar producto para contar…",
                        onEnviar = {
                            val q = uiState.busqueda.trim()
                            val match = productosSede.firstOrNull {
                                it.activo && (it.code.equals(q, ignoreCase = true) ||
                                    it.secondaryCodes.any { c -> c.equals(q, ignoreCase = true) })
                            } ?: sugerenciasBusqueda.singleOrNull()
                            if (match != null) {
                                onEscanearOAgregar(match, true)
                                onBusquedaChange("")
                            }
                        },
                        forma = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    )

                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filtroActivoTexto != null) EstiloApple.acento.copy(alpha = 0.14f)
                                    else EstiloApple.fondoPista
                                )
                                .toqueApple {
                                    subMenuFiltro = null
                                    menuFiltroAbierto = true
                                }
                                .padding(horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Filtrar productos para contar",
                                tint = if (filtroActivoTexto != null) EstiloApple.acento else EstiloApple.textoTitulo,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = filtroActivoTexto ?: "Filtrar",
                                color = if (filtroActivoTexto != null) EstiloApple.acento else EstiloApple.textoTitulo,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (filtroActivoTexto != null) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Quitar filtro",
                                    tint = EstiloApple.acento,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            onSeleccionarModo(ModoConteoFisico.TODA_LA_SEDE)
                                        }
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuFiltroAbierto,
                            onDismissRequest = {
                                menuFiltroAbierto = false
                                subMenuFiltro = null
                            },
                            containerColor = EstiloApple.fondoTarjeta,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.widthIn(min = 230.dp, max = 300.dp).heightIn(max = 360.dp)
                        ) {
                            when (subMenuFiltro) {
                                null -> {
                                    Text(
                                        text = "¿Qué quieres contar?",
                                        color = EstiloApple.textoMuted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Por categoría", color = EstiloApple.textoTitulo, fontSize = 13.5.sp)
                                                Icon(
                                                    Icons.Rounded.ChevronRight,
                                                    contentDescription = null,
                                                    tint = EstiloApple.textoMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = { subMenuFiltro = ModoConteoFisico.POR_CATEGORIA }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("Por estante", color = EstiloApple.textoTitulo, fontSize = 13.5.sp)
                                                Icon(
                                                    Icons.Rounded.ChevronRight,
                                                    contentDescription = null,
                                                    tint = EstiloApple.textoMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        },
                                        onClick = { subMenuFiltro = ModoConteoFisico.POR_UBICACION }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Solo escaneados", color = EstiloApple.textoTitulo, fontSize = 13.5.sp) },
                                        onClick = {
                                            menuFiltroAbierto = false
                                            if (uiState.totalContadas == 0) {
                                                onSeleccionarModo(ModoConteoFisico.POR_CATEGORIA)
                                            }
                                            onSeleccionarModo(ModoConteoFisico.ESCANER_LIBRE)
                                        }
                                    )
                                    if (uiState.modo != ModoConteoFisico.TODA_LA_SEDE) {
                                        HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)
                                        DropdownMenuItem(
                                            text = { Text("Ver todo el inventario", color = EstiloApple.textoTitulo, fontSize = 13.5.sp) },
                                            onClick = {
                                                menuFiltroAbierto = false
                                                onSeleccionarModo(ModoConteoFisico.TODA_LA_SEDE)
                                            }
                                        )
                                    }
                                }
                                ModoConteoFisico.POR_CATEGORIA,
                                ModoConteoFisico.POR_UBICACION -> {
                                    val esCat = subMenuFiltro == ModoConteoFisico.POR_CATEGORIA
                                    val grupos = if (esCat) categorias else ubicaciones
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ChevronLeft,
                                                    contentDescription = null,
                                                    tint = EstiloApple.acento,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = if (esCat) "Categorías" else "Estantes",
                                                    color = EstiloApple.acento,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        },
                                        onClick = { subMenuFiltro = null }
                                    )
                                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)
                                    if (grupos.isEmpty()) {
                                        Text(
                                            text = if (esCat) "Sin categorías registradas" else "Sin estantes registrados",
                                            color = EstiloApple.textoMuted,
                                            fontSize = 12.5.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    } else {
                                        grupos.forEach { g ->
                                            val activo = uiState.modo == subMenuFiltro &&
                                                g.equals(uiState.filtroSeleccionado, ignoreCase = true)
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = g,
                                                        color = if (activo) EstiloApple.acento else EstiloApple.textoTitulo,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    val modoElegido = subMenuFiltro!!
                                                    menuFiltroAbierto = false
                                                    subMenuFiltro = null
                                                    onSeleccionarModo(modoElegido)
                                                    onSeleccionarFiltroGrupo(g)
                                                }
                                            )
                                        }
                                    }
                                }
                                else -> {}
                            }
                        }
                    }
                }

                if (sugerenciasBusqueda.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sugerenciasBusqueda.forEach { prod ->
                            Text(
                                text = "+ ${prod.name}",
                                color = EstiloApple.acento,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(EstiloApple.acento.copy(alpha = 0.12f))
                                    .toqueApple {
                                        onEscanearOAgregar(prod, uiState.modo == ModoConteoFisico.ESCANER_LIBRE)
                                        onBusquedaChange("")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
            }

            // Avisos
            uiState.errorGeneral?.let {
                BannerConteo(it, esError = true)
            }
            uiState.avisoExito?.let {
                BannerConteo(it, esError = false)
            }

            // ÚNICA TARJETA: Panel central de conteo
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 8.dp)
            ) {
                if (lineasMostradas.isEmpty()) {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    tint = EstiloApple.textoSecundario,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (uiState.busqueda.isNotBlank()) "Sin coincidencias" else "Sin productos para contar",
                                color = EstiloApple.textoTitulo,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (uiState.busqueda.isNotBlank()) {
                                    "No hay productos que coincidan con \"${uiState.busqueda.trim()}\"."
                                } else {
                                    "Escanea o busca un producto arriba, o toca Filtrar para elegir qué contar."
                                },
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.5.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    Surface(
                        color = EstiloApple.fondoTarjeta,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Cabecera limpia de columnas
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(EstiloApple.fondoPista.copy(alpha = 0.45f))
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "PRODUCTO",
                                    color = EstiloApple.textoMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1.4f)
                                )
                                Text(
                                    text = "RESULTADO",
                                    color = EstiloApple.textoMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.widthIn(min = 100.dp)
                                )
                                Text(
                                    text = "CONTADO",
                                    color = EstiloApple.textoMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.widthIn(min = 140.dp)
                                )
                            }
                            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)

                            LazyColumn(
                                state = listaState,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = PaddingValues(bottom = if (tecladoVisible) 56.dp else 12.dp)
                            ) {
                                itemsIndexed(lineasMostradas, key = { _, l -> l.producto.id }) { idx, linea ->
                                    if (idx > 0) {
                                        HorizontalDivider(
                                            color = EstiloApple.separador.copy(alpha = 0.75f),
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(horizontal = 18.dp)
                                        )
                                    }
                                    FilaConteoFisicoApple(
                                        linea = linea,
                                        bloqueado = uiState.aplicando,
                                        onActualizarContado = { onActualizarContado(linea.producto.id, it) },
                                        onActualizarVencimiento = { onActualizarVencimiento(linea.producto.id, it) },
                                        onSeleccionarLote = { onSeleccionarLote(linea.producto.id, it) },
                                        onMarcarCuadra = { onMarcarCuadra(linea.producto.id) },
                                        onQuitar = { onQuitarLinea(linea.producto.id) }
                                    )
                                }

                                if (lineasFiltradas.size > lineasMostradas.size) {
                                    item(key = "cargar_mas_conteo") {
                                        HorizontalDivider(
                                            color = EstiloApple.separador.copy(alpha = 0.75f),
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(horizontal = 18.dp)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 18.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Mostrando ${lineasMostradas.size} de ${lineasFiltradas.size} · Usa el buscador arriba para ir directo",
                                                color = EstiloApple.textoSecundario,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "Mostrar 50 más",
                                                color = EstiloApple.textoTitulo,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(EstiloApple.fondoPista)
                                                    .toqueApple { limiteVisible += 50 }
                                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pie abierto sobre el lienzo: visible cuando hay productos y no estamos
            // editando una cantidad de la lista (así el teclado Viora nunca aplasta las filas).
            if (uiState.lineas.isNotEmpty() && !editandoLineaConTeclado) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .visibleSobreTeclado(72.dp)
                        .padding(horizontal = 28.dp)
                        .padding(top = 8.dp, bottom = if (tecladoVisible) 10.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "${uiState.totalContadas} contados · ${uiState.totalCuadran} cuadran · ${uiState.totalSobrantes} sobrantes · ${uiState.totalFaltantes} faltantes",
                        color = EstiloApple.textoTitulo,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = EstiloApple.textoMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        BasicTextFieldAutoAjustable(
                            value = uiState.motivo,
                            onValueChange = onMotivoChange,
                            singleLine = true,
                            enabled = !uiState.aplicando,
                            textStyle = TextStyle(color = EstiloApple.textoSecundario, fontSize = 12.5.sp),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            modifier = Modifier
                                .fillMaxWidth()
                                .vioraKeyboard(
                                    idCampo = "conteo_motivo",
                                    etiqueta = "Motivo del conteo",
                                    valorActual = uiState.motivo,
                                    modo = ModoTecladoViora.ALFANUMERICO,
                                    habilitado = !uiState.aplicando,
                                    placeholder = "Motivo del conteo...",
                                    alCambiarValor = onMotivoChange
                                ),
                            decorationBox = { inner ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (uiState.motivo.isEmpty()) {
                                        Text("Motivo del conteo...", color = EstiloApple.textoMuted, fontSize = 12.5.sp)
                                    }
                                    inner()
                                }
                            }
                        )
                    }
                }

                val puedeAplicar = !uiState.aplicando && uiState.pendientesDeAplicar > 0
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (puedeAplicar) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.38f)
                        )
                        .toqueApple(enabled = puedeAplicar, onClick = onAplicarAjustes)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (uiState.aplicando) {
                        val prog = uiState.progresoAplicacion
                        val textoProg = if (prog != null && prog.second > 1) {
                            "Aplicando ${prog.first} de ${prog.second}…"
                        } else {
                            "Aplicando…"
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CargaApple(size = 14.dp, strokeWidth = 2.dp, color = Color.White)
                            Text(textoProg, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Text(
                            text = if (uiState.pendientesDeAplicar > 0) {
                                "Aplicar ajustes (${uiState.pendientesDeAplicar})"
                            } else {
                                "Sin diferencias"
                            },
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun FilaConteoFisicoApple(
    linea: LineaConteoFisico,
    bloqueado: Boolean,
    onActualizarContado: (Double?) -> Unit,
    onActualizarVencimiento: (String) -> Unit,
    onSeleccionarLote: (String) -> Unit,
    onMarcarCuadra: () -> Unit,
    onQuitar: () -> Unit
) {
    val fondoFila = when {
        linea.errorLinea != null -> EstiloApple.rojo.copy(alpha = 0.06f)
        !linea.aplicado && linea.tieneDiferencia && linea.diferencia > 0 -> EstiloApple.acento.copy(alpha = 0.05f)
        !linea.aplicado && linea.tieneDiferencia && linea.diferencia < 0 -> EstiloApple.rojo.copy(alpha = 0.05f)
        else -> Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .visibleSobreTeclado(72.dp)
            .background(fondoFila)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = linea.producto.name,
                    color = EstiloApple.textoTitulo,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val ubiTxt = if (linea.producto.ubicacion.isNotBlank()) " · ${linea.producto.ubicacion}" else ""
                Text(
                    text = "Sistema: ${fmtConteo(linea.stockSistema)} ${linea.producto.empaque.ifBlank { "und" }}$ubiTxt",
                    color = EstiloApple.textoSecundario,
                    fontSize = 12.sp
                )
            }

            // Estado sobrio en texto (sin semáforos de píldoras)
            val (textoEstado, colorEstado) = when {
                linea.aplicado -> "Ajustado" to EstiloApple.verde
                linea.contado == null -> "Sin contar" to EstiloApple.textoMuted
                !linea.tieneDiferencia -> "Cuadra" to EstiloApple.textoSecundario
                linea.diferencia > 0 -> "+${fmtConteo(linea.diferencia)} sobrante" to EstiloApple.acento
                else -> "${fmtConteo(linea.diferencia)} faltante" to EstiloApple.rojo
            }
            Text(
                text = textoEstado,
                color = colorEstado,
                fontSize = 12.5.sp,
                fontWeight = if (linea.tieneDiferencia || linea.aplicado) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.widthIn(min = 100.dp)
            )

            // Controles de conteo a la derecha: solo cápsula limpia [ − | cantidad | + ]
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val actual = linea.contado ?: linea.stockSistema
                val puedeRestar = !bloqueado && !linea.aplicado && actual > 0.0
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista.copy(alpha = if (puedeRestar) 1f else 0.45f))
                        .toqueApple(enabled = puedeRestar) { onActualizarContado((actual - 1.0).coerceAtLeast(0.0)) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Remove,
                        contentDescription = "Restar",
                        tint = if (puedeRestar) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }

                val textoContado = linea.contado?.let { fmtConteo(it) } ?: ""
                val actualizarDesdeTexto: (String) -> Unit = { raw ->
                    val limpio = raw.filter { it.isDigit() || it == '.' }
                    if (limpio.isEmpty()) onActualizarContado(0.0)
                    else limpio.toDoubleOrNull()?.let { onActualizarContado(it) }
                }
                val estadoContado = rememberTextoSincronizado(textoContado, actualizarDesdeTexto)
                BasicTextFieldAutoAjustable(
                    value = estadoContado.value,
                    onValueChange = { nuevo ->
                        val limpio = nuevo.text.filter { it.isDigit() || it == '.' }
                        val sel = androidx.compose.ui.text.TextRange(
                            nuevo.selection.start.coerceAtMost(limpio.length),
                            nuevo.selection.end.coerceAtMost(limpio.length)
                        )
                        estadoContado.onValueChange(nuevo.copy(text = limpio, selection = sel))
                    },
                    enabled = !bloqueado && !linea.aplicado,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(
                        color = EstiloApple.textoTitulo,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "tnum"
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    modifier = Modifier.vioraKeyboard(
                        idCampo = "conteo_cant_${linea.producto.id}",
                        etiqueta = "Contado · ${linea.producto.name}",
                        valorActual = estadoContado.value.text,
                        modo = ModoTecladoViora.NUMERICO_DECIMAL,
                        habilitado = !bloqueado && !linea.aplicado,
                        longitudMaxima = 8,
                        alCambiarValor = { estadoContado.onTextoDirecto(it) }
                    ),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .widthIn(min = 48.dp, max = 68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(EstiloApple.fondoPista)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            inner()
                        }
                    }
                )

                val puedeSumar = !bloqueado && !linea.aplicado
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista.copy(alpha = if (puedeSumar) 1f else 0.45f))
                        .toqueApple(enabled = puedeSumar) { onActualizarContado(actual + 1.0) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Sumar",
                        tint = if (puedeSumar) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        val mostrarLotes = !linea.aplicado && linea.tieneDiferencia && linea.lotesDisponibles.size > 1
        val mostrarVencimiento = !linea.aplicado && linea.tieneDiferencia && linea.diferencia > 0 && !linea.teniaVencimientoPrevio

        if (mostrarLotes || mostrarVencimiento) {
            Surface(
                color = EstiloApple.fondoSubbloque,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (mostrarLotes) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "¿De qué lote es?",
                                color = EstiloApple.textoSecundario,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            linea.lotesDisponibles.forEach { lote ->
                                val elegido = linea.loteConfirmado && lote.numero.equals(linea.loteObjetivo, ignoreCase = true)
                                val venceTxt = if (lote.vencimiento.isNotBlank()) " · ${lote.vencimiento}" else ""
                                Text(
                                    text = "${lote.numero}$venceTxt (${fmtConteo(lote.cantidad)})",
                                    color = if (elegido) Color.White else EstiloApple.textoTitulo,
                                    fontSize = 12.sp,
                                    fontWeight = if (elegido) FontWeight.SemiBold else FontWeight.Medium,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (elegido) EstiloApple.acento else EstiloApple.fondoPista)
                                        .toqueApple(enabled = !bloqueado) { onSeleccionarLote(lote.numero) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    if (mostrarVencimiento) {
                        SelectorVencimientoMesAnio(
                            valorActual = linea.vencimientoObjetivo,
                            habilitado = !bloqueado,
                            onSeleccionar = onActualizarVencimiento
                        )
                    }
                }
            }
        }

        linea.errorLinea?.let { err ->
            Text(text = err, color = EstiloApple.rojo, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Selector limpio de Mes / Año para vencimientos sin escribir a mano. */
@Composable
private fun SelectorVencimientoMesAnio(
    valorActual: String,
    habilitado: Boolean,
    onSeleccionar: (String) -> Unit
) {
    val partes = valorActual.split("/")
    val mesActual = partes.getOrNull(0)?.takeIf { it.length == 2 } ?: ""
    val anioActual = partes.getOrNull(1)?.takeIf { it.length == 4 } ?: ""

    val anioBase = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) }
    val meses = remember { (1..12).map { String.format(Locale.US, "%02d", it) } }
    val anios = remember(anioBase) { (anioBase..(anioBase + 6)).map { it.toString() } }

    var menuMes by remember { mutableStateOf(false) }
    var menuAnio by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Vencimiento:",
            color = EstiloApple.textoSecundario,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )

        Box {
            Text(
                text = mesActual.ifBlank { "Mes" },
                color = if (mesActual.isBlank()) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(EstiloApple.fondoTarjeta)
                    .toqueApple(enabled = habilitado) { menuMes = true }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
            DropdownMenu(
                expanded = menuMes,
                onDismissRequest = { menuMes = false },
                containerColor = EstiloApple.fondoTarjeta,
                modifier = Modifier.heightIn(max = 240.dp)
            ) {
                meses.forEach { m ->
                    DropdownMenuItem(
                        text = { Text(m, color = EstiloApple.textoTitulo, fontSize = 13.sp) },
                        onClick = {
                            menuMes = false
                            val a = anioActual.ifBlank { (anioBase + 1).toString() }
                            onSeleccionar("$m/$a")
                        }
                    )
                }
            }
        }

        Text(text = "/", color = EstiloApple.textoMuted, fontSize = 13.sp)

        Box {
            Text(
                text = anioActual.ifBlank { "Año" },
                color = if (anioActual.isBlank()) EstiloApple.textoMuted else EstiloApple.textoTitulo,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(EstiloApple.fondoTarjeta)
                    .toqueApple(enabled = habilitado) { menuAnio = true }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
            DropdownMenu(
                expanded = menuAnio,
                onDismissRequest = { menuAnio = false },
                containerColor = EstiloApple.fondoTarjeta,
                modifier = Modifier.heightIn(max = 240.dp)
            ) {
                anios.forEach { a ->
                    DropdownMenuItem(
                        text = { Text(a, color = EstiloApple.textoTitulo, fontSize = 13.sp) },
                        onClick = {
                            menuAnio = false
                            val m = mesActual.ifBlank { "12" }
                            onSeleccionar("$m/$a")
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabModoConteo(texto: String, activo: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .toqueApple(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = texto,
            color = if (activo) EstiloApple.acento else EstiloApple.textoSecundario,
            fontSize = 13.5.sp,
            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
        )
        Box(
            modifier = Modifier
                .width(if (activo) 22.dp else 0.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(if (activo) EstiloApple.acento else Color.Transparent)
        )
    }
}

@Composable
private fun BannerConteo(texto: String, esError: Boolean) {
    val color = if (esError) EstiloApple.rojo else EstiloApple.verde
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
    ) {
        Text(
            text = texto,
            color = color,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

private fun fmtConteo(v: Double): String =
    if (abs(v - v.toLong()) < 0.0001) v.toLong().toString() else String.format(Locale.US, "%.1f", v)
