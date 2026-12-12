package com.app.administradorfarmadon.inventario.importarcatalogo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SFSymbols
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.FiltroCatalogoImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ImportarCatalogoUiState
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ImportarCatalogoViewModel
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.PasoImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.PreviewImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ProductoImportacionPreview
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ProgresoImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.SedeCatalogoResumen
import kotlinx.coroutines.delay

/**
 * Asistente para traer a esta sede solo los productos que todavía NO existen.
 *
 * Copia fichas, presentaciones, precios, códigos y configuración comercial.
 * El stock y los lotes no se copian: la sede destino nace en cero y la
 * mercadería se ingresa manualmente.
 *
 * Diseño iPad horizontal (R31): cabecera con pasos 1·2·3, contenido en dos
 * columnas —riel de resumen a la izquierda y lista a la derecha— y una sola
 * acción principal por paso. Sin párrafos explicativos: el estado se ve en
 * números tabulares y píldoras.
 *
 * @param onClose Cierra el asistente sin importar.
 * @param onImported Aviso para refrescar el inventario y cerrar.
 * @param viewModel Estado y acciones del asistente.
 */
@Composable
fun ImportarCatalogoScreen(
    onClose: () -> Unit,
    onImported: () -> Unit,
    viewModel: ImportarCatalogoViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.reiniciar() }

    val solicitarCierre = {
        when {
            state.importando -> viewModel.detenerImportacion()
            state.paso == PasoImportacion.RESULTADO &&
                (state.resultado?.creados ?: 0) > 0 -> onImported()
            else -> onClose()
        }
    }
    BackHandler { solicitarCierre() }

    ProveedorTecladoVioraSiFalta {
    // Hoja flotante con velo: el sidebar e inventario quedan detrás del velo
    // y el asistente se lee como una sola ventana propia (orden profesional).
    // La X sigue cerrando; el velo no cierra para no perder el trabajo.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.32f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .padding(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 16.dp
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CabeceraImportacion(estado = state, onClose = solicitarCierre)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(EstiloApple.separador.copy(alpha = 0.5f))
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = state.paso,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        val avanza = targetState.ordinal >= initialState.ordinal
                        val direccion = if (avanza) 1 else -1
                        (
                            fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(
                                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                                ) { ancho -> (ancho / 12) * direccion }
                            ).togetherWith(
                            fadeOut(tween(140, easing = FastOutSlowInEasing)) +
                                slideOutHorizontally(
                                    animationSpec = tween(140, easing = FastOutSlowInEasing)
                                ) { ancho -> (-ancho / 12) * direccion }
                        )
                    },
                    label = "pasoImportacion"
                ) { paso ->
                    when (paso) {
                        PasoImportacion.ORIGEN -> PasoOrigen(
                            estado = state,
                            onElegirYRevisar = { sede -> viewModel.seleccionarSede(sede); viewModel.previsualizar() },
                            onReintentar = viewModel::cargarSedes
                        )
                        PasoImportacion.PREVIEW -> PasoPreview(
                            estado = state,
                            onAlternar = viewModel::alternarSeleccion,
                            onConfirmar = viewModel::irAConfirmar,
                            onVolver = viewModel::volverAOrigen,
                            onReintentar = viewModel::previsualizar
                        )
                        PasoImportacion.RESUMEN -> PasoResumen(
                            estado = state,
                            onImportar = viewModel::importar,
                            onVolver = viewModel::volverAPreview
                        )
                        PasoImportacion.IMPORTANDO -> PasoImportando(
                            progreso = state.progreso,
                            deteniendo = state.deteniendo,
                            onDetener = viewModel::detenerImportacion
                        )
                        PasoImportacion.RESULTADO -> PasoResultado(
                            estado = state,
                            onVerInventario = onImported,
                            onCerrar = onClose
                        )
                    }
                }
            }
        }
        }
    }
    }
}

/**
 * Cabecera del asistente: icono en cuadrado redondeado, título claro, pasos
 * 1·2·3 y cerrar silencioso.
 *
 * La persona sabe de un vistazo dónde está y qué sigue, sin leer párrafos.
 * La X vive en su propio círculo de pista y no compite con la acción principal.
 *
 * @param estado Estado único para marcar el paso activo.
 * @param onClose Cerrar o detener según el paso.
 */
@Composable
private fun CabeceraImportacion(
    estado: ImportarCatalogoUiState,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(2.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Traer catálogo",
                style = EstiloApple.tituloSeccion.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                text = "De otra sede a esta sede · El stock empieza en 0",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
        }
        BotonGuiaDirecta(tutorialId = "crear_producto_normal")
        Spacer(Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable { onClose() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SFSymbols.Xmark,
                contentDescription = if (estado.importando) "Detener importación" else "Cerrar",
                tint = FDColors.TextPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Paso 1 — elegir la sede que presta el catálogo (iPad, dos columnas).
 *
 * Columna izquierda: la guía de pasos. Columna derecha: lista de sedes;
 * un toque elige la sede y pasa directo a la vista previa.
 *
 * @param estado Estado único.
 * @param onElegirYRevisar Sede tocada: la elige y va a la vista previa.
 * @param onReintentar Recargar sedes.
 */
@Composable
private fun PasoOrigen(
    estado: ImportarCatalogoUiState,
    onElegirYRevisar: (SedeCatalogoResumen) -> Unit,
    onReintentar: () -> Unit
) {
    var consultaSede by rememberSaveable { mutableStateOf("") }
    val sedesVisibles = remember(estado.sedes, consultaSede) {
        if (consultaSede.isBlank()) estado.sedes
        else estado.sedes.filter { it.nombre.contains(consultaSede, ignoreCase = true) }
    }
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        GuiaPasos(
            estado = estado,
            modifier = Modifier.width(300.dp)
        )
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Text(
                text = "SEDE",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                color = FDColors.TextTertiary
            )
            if (estado.sedes.size > 5) {
                Spacer(Modifier.height(10.dp))
                BuscadorApple(
                    texto = consultaSede,
                    onTextoCambiado = { consultaSede = it },
                    marcador = "Buscar sede…",
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    estado.cargando -> CargaVisible(texto = "Cargando sedes…")
                    estado.error != null -> AvisoErrorImportacion(
                        mensaje = estado.error,
                        onReintentar = onReintentar
                    )
                    estado.sedes.isEmpty() -> VacioImportacion(
                        titulo = "No hay otra sede con productos",
                        detalle = "Crea productos en otra sede y vuelve aquí para traerlos en un solo paso."
                    )
                    sedesVisibles.isEmpty() -> VacioImportacion(
                        titulo = "Sin resultados",
                        detalle = "Prueba otro nombre de sede.",
                        accion = {
                            BotonPastilla(
                                texto = "Limpiar búsqueda",
                                onClick = { consultaSede = "" },
                                principal = true
                            )
                        }
                    )
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            flingBehavior = recuerdoFlingAppleSuave()
                        ) {
                            items(sedesVisibles, key = { it.id }) { sede ->
                                SedeFila(
                                    sede = sede,
                                    seleccionada = estado.sedeSeleccionada?.id == sede.id,
                                    onSeleccionar = { onElegirYRevisar(sede) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Panel izquierdo fijo: la guía de los 3 pasos en cada etapa.
 *
 * 1 Elige la sede · 2 Elige los productos (individual o todos; los que
 * ya tienes aquí no aparecen) · 3 Confirma y listo. El paso activo va en
 * acento y los completados con check. Nada más en este panel.
 *
 * @param estado Estado único con el paso y la sede elegida.
 * @param modifier Ancho del panel.
 */
@Composable
private fun GuiaPasos(
    estado: ImportarCatalogoUiState,
    modifier: Modifier = Modifier
) {
    val activo = when (estado.paso) {
        PasoImportacion.ORIGEN -> 0
        PasoImportacion.PREVIEW -> 1
        PasoImportacion.RESUMEN, PasoImportacion.IMPORTANDO, PasoImportacion.RESULTADO -> 2
    }
    val total = 3
    Column(
        modifier = modifier
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "CÓMO FUNCIONA",
            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
            color = FDColors.TextTertiary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        repeat(total) { indice ->
            PasoGuia(
                numero = indice + 1,
                titulo = listOf("Elige la sede", "Elige los productos", "Confirma y listo")[indice],
                sub = when (indice) {
                    0 -> "De dónde quieres copiar los productos"
                    1 -> {
                        val sede = estado.sedeSeleccionada
                        val preview = estado.preview
                        if (sede != null && preview != null) {
                            "De ${sede.nombre} · ${preview.items.size} disponibles"
                        } else {
                            "Individual o todos · Los que ya tienes aquí no aparecen"
                        }
                    }
                    else -> "Revisa el resumen y presiona Traer"
                },
                activo = indice == activo,
                completado = indice < activo
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "El stock empieza en 0 y se ingresa después.",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextSecondary
        )
    }
}

/**
 * Un paso de la guía izquierda: número, título y qué hacer.
 *
 * El activo lleva acento; el completado lleva check.
 *
 * @param numero Número del paso.
 * @param titulo Qué hacer.
 * @param sub Cómo se hace.
 * @param activo true si es el paso visible.
 * @param completado true si ya se pasó.
 */
@Composable
private fun PasoGuia(
    numero: Int,
    titulo: String,
    sub: String,
    activo: Boolean,
    completado: Boolean
) {
    val letra by animateColorAsState(
        targetValue = when {
            activo -> EstiloApple.grafito
            completado -> EstiloApple.acento.copy(alpha = 0.14f)
            else -> EstiloApple.fondoPista
        },
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioNoBouncy
        ),
        label = "pasoGuiaLetra"
    )
    val escala by animateFloatAsState(
        targetValue = if (activo) 1.08f else 1f,
        animationSpec = spring(
            stiffness = Spring.StiffnessMedium,
            dampingRatio = Spring.DampingRatioNoBouncy
        ),
        label = "pasoGuiaEscala"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    activo -> EstiloApple.acento.copy(alpha = 0.06f)
                    completado -> Color.Transparent
                    else -> Color.Transparent
                }
            )
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .scale(escala)
                    .clip(CircleShape)
                    .background(letra),
                contentAlignment = Alignment.Center
            ) {
                if (completado) {
                    Icon(
                        imageVector = SFSymbols.Checkmark,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(15.dp)
                    )
                } else {
                    Text(
                        text = numero.toString(),
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (activo) Color.White else FDColors.TextSecondary
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = if (activo) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = sub,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

/**
 * Fila de sede iOS: cuadro redondeado de icono, nombre y conteo tabular.
 *
 * Un toque elige la fila; la elegida lleva borde de acento y check sólido.
 * Las sedes sin productos se ven atenuadas y no responden.
 *
 * @param sede Sede de la fila.
 * @param seleccionada true si es la elegida.
 * @param onSeleccionar Toque de la fila.
 */
@Composable
private fun SedeFila(
    sede: SedeCatalogoResumen,
    seleccionada: Boolean,
    onSeleccionar: () -> Unit
) {
    val habilitada = sede.totalProductos > 0
    val fondo by animateColorAsState(
        targetValue = if (seleccionada) EstiloApple.acento.copy(alpha = 0.05f) else Color.Transparent,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "sedeFilaFondo"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(fondo)
            .clickable(enabled = habilitada) { onSeleccionar() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sede.nombre,
                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = if (habilitada) FDColors.TextPrimary else FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            if (seleccionada) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.acento),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = SFSymbols.Checkmark,
                        contentDescription = "Sede elegida",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            } else if (habilitada) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .border(1.dp, EstiloApple.separador, CircleShape)
                )
            }
        }
    }
}

/**
 * Paso 2 — revisar y elegir productos (iPad, dos columnas).
 *
 * Izquierda: la guía de pasos. Derecha: solo el buscador y la lista
 * de productos con check. La acción principal va al resumen: "Revisar y confirmar".
 *
 * @param estado Estado único.
 * @param onAlternar Marca o desmarca un producto.
 * @param onConfirmar Va al resumen de confirmación.
 * @param onVolver Vuelve a elegir sede.
 * @param onReintentar Recargar la vista previa.
 */
@Composable
private fun PasoPreview(
    estado: ImportarCatalogoUiState,
    onAlternar: (String) -> Unit,
    onConfirmar: () -> Unit,
    onVolver: () -> Unit,
    onReintentar: () -> Unit
) {
    val preview = estado.preview

    if (estado.cargando) {
        // La carga nunca se ve vacía: el riel conserva la sede elegida y la
        // columna derecha muestra el anillo Apple con texto mientras prepara.
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            GuiaPasos(
                estado = estado,
                modifier = Modifier.width(300.dp)
            )
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CargaApple(size = 18.dp)
                    Text(
                        text = "Preparando productos de ${estado.sedeSeleccionada?.nombre ?: "la sede elegida"}…",
                        style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary
                    )
                }
                Spacer(Modifier.height(12.dp))
                SkeletonListaPreview()
                Spacer(Modifier.height(12.dp))
            }
        }
        return
    }
    if (preview == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AvisoErrorImportacion(
                mensaje = estado.error ?: "No pudimos preparar la vista previa.",
                onReintentar = onReintentar
            )
            Spacer(Modifier.height(12.dp))
            BotonPastilla(texto = "Volver", onClick = onVolver)
        }
        return
    }

    var consulta by rememberSaveable { mutableStateOf("") }
    val focusBuscador = remember { FocusRequester() }
    val visibles = remember(preview.items, consulta) {
        FiltroCatalogoImportacion.filtrar(preview.items, consulta, null)
    }
    val seleccionados = estado.seleccionados

    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        GuiaPasos(
            estado = estado,
            modifier = Modifier.width(300.dp)
        )
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (preview.items.size > 6 || consulta.isNotBlank()) {
                BuscadorApple(
                    texto = consulta,
                    onTextoCambiado = { consulta = it },
                    marcador = "Buscar producto, código o categoría…",
                    focusRequester = focusBuscador,
                    altoMin = 46.dp,
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                )
                Spacer(Modifier.height(16.dp))
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (preview.items.isEmpty()) {
                    VacioImportacion(
                        titulo = "No hay productos nuevos que traer",
                        detalle = "Esta sede ya tiene todo el catálogo de ${preview.sedeOrigenNombre}."
                    )
                } else if (visibles.isEmpty()) {
                    VacioImportacion(
                        titulo = "Sin resultados",
                        detalle = "Prueba otro nombre, código o categoría.",
                        accion = {
                            BotonPastilla(
                                texto = "Limpiar búsqueda",
                                onClick = { consulta = "" },
                                principal = true
                            )
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        flingBehavior = recuerdoFlingAppleSuave()
                    ) {
                        items(visibles, key = { it.origenId }) { item ->
                            ProductoFila(
                                item = item,
                                seleccionado = item.origenId in seleccionados,
                                onToggle = { onAlternar(item.origenId) }
                            )
                        }
                    }
                }
            }
            PieTraer(
                seleccionados = seleccionados.size,
                habilitado = seleccionados.isNotEmpty() && !estado.importando,
                onConfirmar = onConfirmar,
                onVolver = onVolver
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * Paso 3 — resumen de confirmación (iPad, dos columnas).
 *
 * Izquierda: la guía de pasos. Derecha: el resumen completo de lo que
 * se va a traer y la acción principal "Traer N productos".
 *
 * @param estado Estado único.
 * @param onImportar Ejecuta la importación.
 * @param onVolver Vuelve a la lista manteniendo la selección.
 */
@Composable
private fun PasoResumen(
    estado: ImportarCatalogoUiState,
    onImportar: () -> Unit,
    onVolver: () -> Unit
) {
    val preview = estado.preview
    if (preview == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "No hay selección para confirmar.",
                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Spacer(Modifier.height(14.dp))
            BotonPastilla(texto = "Volver", onClick = onVolver)
        }
        return
    }
    val elegidos = preview.items.filter { it.origenId in estado.seleccionados }

    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        GuiaPasos(
            estado = estado,
            modifier = Modifier.width(300.dp)
        )
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Text(
                text = "Revisa antes de traer",
                style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary
            )
            Text(
                text = "De ${preview.sedeOrigenNombre} a esta sede",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(EstiloApple.radioPanel))
                    .background(EstiloApple.fondoTarjeta)
                    .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(EstiloApple.radioPanel))
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                FilaResumen(etiqueta = "Traes de", valor = preview.sedeOrigenNombre)
                LineaResumen()
                FilaResumen(etiqueta = "Quedan en", valor = "Esta sede")
                LineaResumen()
                FilaResumen(etiqueta = "Productos a traer", valor = elegidos.size.toString(), grande = true)
                LineaResumen()
                FilaResumen(etiqueta = "Stock inicial", valor = "0")
                if (preview.conflictos > 0) {
                    LineaResumen()
                    FilaResumen(
                        etiqueta = "No se pueden traer",
                        valor = preview.conflictos.toString(),
                        color = EstiloApple.ambar
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            if (elegidos.isNotEmpty()) {
                Text(
                    text = "PRODUCTOS",
                    style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp),
                    color = FDColors.TextTertiary
                )
                Spacer(Modifier.height(8.dp))
                elegidos.take(5).forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp)
                    ) {
                        Text(
                            text = item.nombre,
                            style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (item.precioVenta > 0.0) MonedaHelper.formatearSimple(item.precioVenta) else "Sin precio",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(EstiloApple.separador.copy(alpha = 0.5f))
                    )
                }
                if (elegidos.size > 5) {
                    Text(
                        text = "+${elegidos.size - 5} más",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(EstiloApple.separador.copy(alpha = 0.5f))
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                AccionVolver(onClick = onVolver)
                Spacer(Modifier.weight(1f))
                BotonPastilla(
                    texto = if (elegidos.size == 1) "Traer 1 producto" else "Traer ${elegidos.size} productos",
                    onClick = onImportar,
                    principal = true,
                    habilitado = elegidos.isNotEmpty() && !estado.importando
                )
            }
        }
    }
}

/**
 * Una fila del ticket de resumen con valor tabular a la derecha.
 *
 * @param etiqueta Nombre de la fila.
 * @param valor Dato confirmado.
 * @param grande true para la cifra que decide (productos a traer).
 * @param color Color del valor (ámbar solo si alerta).
 */
@Composable
private fun FilaResumen(
    etiqueta: String,
    valor: String,
    grande: Boolean = false,
    color: Color = FDColors.TextPrimary
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = if (grande) 20.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Línea fina que separa las filas del ticket.
 */
@Composable
private fun LineaResumen() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(0.5.dp)
            .background(EstiloApple.separador.copy(alpha = 0.5f))
    )
}

/**
 * Acción de texto (Todos, Ninguno, Elegir visibles).
 *
 * Se ve distinta de la píldora de categoría y del botón principal.
 *
 * @param texto Lo que dice.
 * @param enfatizado true en acento, false en neutro.
 * @param onClick Toque.
 */
@Composable
private fun AccionTexto(texto: String, enfatizado: Boolean, onClick: () -> Unit) {
    Text(
        text = texto,
        style = EstiloApple.auxiliar.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
        color = if (enfatizado) EstiloApple.acento else FDColors.TextSecondary,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

/**
 * Volver con flecha atrás, pegado a la izquierda.
 *
 * Una sola flecha y la palabra: nada más.
 *
 * @param onClick Aviso al tocar.
 */
@Composable
private fun AccionVolver(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 6.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            tint = FDColors.TextSecondary,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = "Volver",
            style = EstiloApple.auxiliar.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextSecondary
        )
    }
}

/**
 * Pie con raya divisora: "Volver" a la izquierda y la acción a la derecha.
 *
 * Sin tarjeta elevada ni sombra: una línea fina separa productos del pie.
 *
 * @param seleccionados Cantidad elegida.
 * @param habilitado true si puede avanzar.
 * @param onConfirmar Ir al resumen.
 * @param onVolver Cambiar sede.
 */
@Composable
private fun PieTraer(
    seleccionados: Int,
    habilitado: Boolean,
    onConfirmar: () -> Unit,
    onVolver: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(EstiloApple.separador.copy(alpha = 0.5f))
        )
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccionVolver(onClick = onVolver)
            Spacer(Modifier.weight(1f))
            BotonPastilla(
                texto = "Revisar y confirmar",
                onClick = onConfirmar,
                principal = true,
                habilitado = habilitado
            )
        }
    }
}

/**
 * Fila de producto iOS: check, nombre corto, detalle y precio.
 *
 * Una sola línea de nombre y una de detalle: sin texto de más.
 * Se toca la fila y queda elegida.
 *
 * @param item Producto de la fila.
 * @param seleccionado true si se trae.
 * @param onToggle Toque de la fila.
 */
@Composable
private fun ProductoFila(
    item: ProductoImportacionPreview,
    seleccionado: Boolean,
    onToggle: () -> Unit
) {
    val fondo by animateColorAsState(
        targetValue = if (seleccionado) EstiloApple.acento.copy(alpha = 0.04f) else Color.Transparent,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "filaImportacionFondo"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(fondo)
            .clickable { onToggle() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.nombre,
                        style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metaProducto(item),
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (item.precioVenta > 0.0) {
                        MonedaHelper.formatearSimple(item.precioVenta)
                    } else {
                        "Sin precio"
                    },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (seleccionado) EstiloApple.acento else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (seleccionado) EstiloApple.acento else EstiloApple.separador,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = seleccionado,
                        enter = scaleIn(tween(160, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(160, easing = FastOutSlowInEasing)),
                        exit = scaleOut(tween(120, easing = FastOutSlowInEasing)) +
                            fadeOut(tween(120, easing = FastOutSlowInEasing))
                    ) {
                        Icon(
                            imageVector = SFSymbols.Checkmark,
                            contentDescription = "Seleccionado",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }

/**
 * Meta secundaria de la tarjeta en una línea corta.
 *
 * @param item Producto de la tarjeta.
 * @return "Presentación · Código".
 */
private fun metaProducto(item: ProductoImportacionPreview): String {
    return listOf(item.presentacion, item.codigo)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
}

/**
 * Paso 3 — trayendo productos: progreso determinado y conteos con píldoras.
 *
 * La barra es fina con el acento; los conteos son InsigniaCapsula.
 * Detener es texto rojo, no un segundo botón principal.
 *
 * @param progreso Avance real.
 * @param deteniendo true si se pidió detener.
 * @param onDetener Pedir la parada segura.
 */
@Composable
private fun PasoImportando(
    progreso: ProgresoImportacion?,
    deteniendo: Boolean,
    onDetener: () -> Unit
) {
    val hechos = progreso?.hechos ?: 0
    val total = progreso?.total ?: 0
    val fraccion = if (total > 0) (hechos.toFloat() / total).coerceIn(0f, 1f) else 0f
    val fraccionAnimada by animateFloatAsState(
        targetValue = fraccion,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "progresoImportacion"
    )
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(EstiloApple.acento.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SFSymbols.ShippingBox,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Trayendo $hechos de $total productos…",
            style = EstiloApple.tituloSeccion.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = FDColors.TextPrimary
        )
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(EstiloApple.fondoPista)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraccionAnimada)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(EstiloApple.acento)
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InsigniaCapsula(
                texto = "${progreso?.creados ?: 0} creados",
                color = EstiloApple.verde
            )
            InsigniaCapsula(
                texto = "${progreso?.omitidos ?: 0} omitidos",
                color = FDColors.TextSecondary
            )
            if ((progreso?.fallidos ?: 0) > 0) {
                InsigniaCapsula(
                    texto = "${progreso?.fallidos} con error",
                    color = EstiloApple.rojo
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (deteniendo) {
                "Deteniendo al terminar el producto actual…"
            } else {
                "Puedes detener sin dejar ninguna ficha a medias."
            },
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (deteniendo) "Deteniendo…" else "Detener",
            style = EstiloApple.auxiliar.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = if (deteniendo) FDColors.TextTertiary else EstiloApple.rojo,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(
                    enabled = !deteniendo,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDetener() }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

/**
 * Paso 3 — resultado: check en círculo, título y píldoras de conteo.
 *
 * Éxito limpio se cierra solo al inventario (R33); con errores o pausa,
 * la persona decide con una sola acción principal.
 *
 * @param estado Estado único.
 * @param onVerInventario Ir al inventario.
 * @param onCerrar Cerrar el asistente.
 */
@Composable
private fun PasoResultado(
    estado: ImportarCatalogoUiState,
    onVerInventario: () -> Unit,
    onCerrar: () -> Unit
) {
    val resultado = estado.resultado
    val autoCerrar = resultado != null &&
        resultado.creados > 0 &&
        resultado.fallidos == 0 &&
        !resultado.detenido
    LaunchedEffect(autoCerrar) {
        if (autoCerrar) {
            delay(2200)
            onVerInventario()
        }
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val hayError = (resultado?.fallidos ?: 0) > 0
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                scaleIn(tween(220, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(120))
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        if (hayError) EstiloApple.ambar.copy(alpha = 0.12f)
                        else EstiloApple.verde.copy(alpha = 0.12f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hayError) SFSymbols.ExclamationmarkTriangle else SFSymbols.Checkmark,
                    contentDescription = null,
                    tint = if (hayError) EstiloApple.ambar else EstiloApple.verde,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = when {
                resultado?.detenido == true -> {
                    val creados = resultado.creados
                    if (creados == 1) "1 producto creado antes de detenerte"
                    else "$creados productos creados antes de detenerte"
                }
                (resultado?.creados ?: 0) == 1 -> "1 producto creado"
                (resultado?.creados ?: 0) > 1 -> "${resultado?.creados} productos creados"
                else -> "No se crearon productos nuevos"
            },
            style = EstiloApple.tituloSeccion.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextPrimary
        )
        if (resultado?.detenido == true) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "No quedó ninguna ficha a medias.",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InsigniaCapsula(
                texto = "${resultado?.omitidos ?: 0} omitidos",
                color = FDColors.TextSecondary
            )
            InsigniaCapsula(
                texto = "${resultado?.fallidos ?: 0} con error",
                color = if ((resultado?.fallidos ?: 0) > 0) EstiloApple.rojo else FDColors.TextSecondary
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "El stock queda en 0 y se ingresa manualmente.",
            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
            color = FDColors.TextTertiary
        )
        if (!resultado?.detallesFallos.isNullOrEmpty() || !resultado?.detallesOmitidos.isNullOrEmpty()) {
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(EstiloApple.radioRecorte))
                    .background(EstiloApple.fondoTarjeta)
                    .border(0.5.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(EstiloApple.radioRecorte))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                resultado?.detallesFallos?.take(5)?.forEach { detalle ->
                    Text(
                        text = detalle,
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = EstiloApple.rojo,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                resultado?.detallesOmitidos?.take(5)?.forEach { detalle ->
                    Text(
                        text = detalle,
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (autoCerrar) {
            Text(
                text = "Volviendo al inventario…",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextTertiary
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonPastilla(
                    texto = "Ver inventario",
                    onClick = onVerInventario,
                    principal = true
                )
                BotonPastilla(texto = "Cerrar", onClick = {
                    if ((resultado?.creados ?: 0) > 0) onVerInventario() else onCerrar()
                })
            }
        }
    }
}

/**
 * Carga real y visible: anillo Apple del sistema con texto en gerundio.
 *
 * Nada de bloques fingidos: mientras se leen las sedes, el anillo gira
 * y el texto dice qué está pasando.
 *
 * @param texto Qué está cargando ("Cargando sedes…").
 */
@Composable
private fun CargaVisible(texto: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CargaApple(size = 28.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary
        )
        Text(
            text = "Un momento, por favor",
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
    }
}

/**
 * Esqueleto de carga de la lista de productos (columna derecha).
 *
 * Bloques blancos visibles sobre el lienzo gris, con el mismo alto que la
 * fila real para que no "salte" la pantalla al llegar los datos.
 */
@Composable
private fun SkeletonListaPreview() {
    val pulso = pulsoSkeleton()
    Column(
        modifier = Modifier.fillMaxSize().alpha(pulso),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EstiloApple.fondoTarjeta)
        )
        repeat(6) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .clip(RoundedCornerShape(EstiloApple.radioRecorte))
                    .background(EstiloApple.fondoTarjeta)
            )
        }
    }
}

/**
 * Pulso suave de los esqueletos de carga.
 *
 * @return Alfa animado entre 0,45 y 0,85.
 */
@Composable
private fun pulsoSkeleton(): Float {
    val transicion = rememberInfiniteTransition(label = "pulsoSkeleton")
    val pulso by transicion.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsoSkeletonAlpha"
    )
    return pulso
}

/**
 * Error real con causa y siguiente paso, sin disfrazar.
 *
 * @param mensaje Causa en palabras simples.
 * @param onReintentar Reintento visible.
 */
@Composable
private fun AvisoErrorImportacion(mensaje: String, onReintentar: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(EstiloApple.ambar.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SFSymbols.ExclamationmarkTriangle,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = mensaje,
            style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
            color = FDColors.TextPrimary
        )
        Spacer(Modifier.height(14.dp))
        BotonPastilla(texto = "Reintentar", onClick = onReintentar, principal = true)
    }
}

/**
 * Vacío honesto de la lista con acción opcional.
 *
 * @param titulo Título corto.
 * @param detalle Ayuda breve.
 * @param accion Acción opcional (limpiar filtros o búsqueda).
 */
@Composable
private fun VacioImportacion(
    titulo: String,
    detalle: String,
    accion: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxSize(),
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
                imageVector = Icons.Outlined.Inventory2,
                contentDescription = null,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = detalle,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
        if (accion != null) {
            Spacer(Modifier.height(12.dp))
            accion()
        }
    }
}



