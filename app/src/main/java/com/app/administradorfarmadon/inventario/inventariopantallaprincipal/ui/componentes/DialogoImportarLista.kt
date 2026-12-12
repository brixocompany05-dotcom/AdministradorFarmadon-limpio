package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import com.app.administradorfarmadon.compartido.ui.texto.rememberEstiloCampoAutoAjustable
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CampoImportacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FilaImportacionLista
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ImportacionListaContrato
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaSeleccionPresentacion
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.CampoFormularioImportacion
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ImportarListaViewModel
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PasoImportarLista
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Search
import compose.icons.feathericons.Trash2
import compose.icons.feathericons.UploadCloud
import compose.icons.feathericons.X
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Proveedor de posición que SIEMPRE abre el popup debajo del campo tocado:
 * jamás se voltea hacia arriba (a diferencia del menú Material por
 * defecto). Si no cabe, el contenido recorta su alto y scrollea adentro.
 */
private class ProveedorPopupDebajo(private val densidad: Density) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val hueco = with(densidad) { 6.dp.roundToPx() }
        return IntOffset(
            x = anchorBounds.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y = anchorBounds.bottom + hueco
        )
    }
}

/**
 * Pantalla completa «Importar productos», maestro-detalle en tablet:
 * a la izquierda la tabla de productos del archivo (checkbox de inclusión
 * y estado por fila); al tocar uno, a la derecha su ficha editable con
 * todos los datos, los avisos de lo que requiere atención (ej. código en
 * notación científica, con su botón «Usar …») y el interruptor «Incluir
 * en esta importación». Los selectores nacen debajo de su campo, sin
 * empujar jamás el formulario. Nada se crea hasta confirmar.
 *
 * @param productos Productos actuales de la sede (para no repetir los que ya existen).
 * @param viewModel Dueño del archivo, la interpretación, la edición y la creación.
 * @param onCerrar Cierra la pantalla sin insistir.
 */
@Composable
fun DialogoImportarLista(
    productos: List<PharmProduct>,
    viewModel: ImportarListaViewModel,
    onCerrar: () -> Unit
) {
    val estado by viewModel.uiState.collectAsStateWithLifecycle()
    val sedeDestino = remember { SessionManager.sucursalNombre }

    fun cerrar() {
        if (estado.terminado && estado.conProblema == 0) {
            viewModel.reiniciar()
        } else {
            // Cerrar a mitad no pierde el trabajo: el borrador queda
            // guardado y se retoma desde el aviso en Inventario.
            viewModel.prepararReintento()
            viewModel.guardarBorradorAhora()
        }
        onCerrar()
    }

    val lanzadorArchivo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onArchivoElegido(
                uri = uri,
                nombresExistentes = productos.map { it.name }.toSet(),
                codigosExistentes = productos.map { it.code }.filter { it.isNotBlank() }.toSet()
            )
        }
    }

    Dialog(
        onDismissRequest = { if (!estado.importando) cerrar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                EncabezadoImportacion(
                    subtitulo = when {
                        estado.terminado -> "Así quedó tu importación"
                        estado.paso == PasoImportarLista.REVISION ->
                            if (sedeDestino.isBlank()) {
                                "Así quedarán tus productos"
                            } else {
                                "Así quedarán en $sedeDestino"
                            }
                        else -> "Elige el Excel o CSV de tu cliente"
                    },
                    puedeCerrar = !estado.importando,
                    onCerrar = { cerrar() }
                )

                when {
                    estado.terminado -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .widthIn(max = 640.dp)
                                    .padding(top = 56.dp)
                            ) {
                                ExitoAnimadoImportacion()
                                var textosVisibles by remember { mutableStateOf(false) }
                                LaunchedEffect(Unit) {
                                    delay(350)
                                    textosVisibles = true
                                }
                                AnimatedVisibility(
                                    visible = textosVisibles,
                                    enter = fadeIn(animationSpec = tween(500)) +
                                        slideInVertically(animationSpec = tween(500)) { it / 3 }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (estado.conProblema > 0) {
                                                "Se importó con observaciones"
                                            } else {
                                                "¡Listo!"
                                            },
                                            style = EstiloApple.tituloSeccion.copy(
                                                fontSize = 24.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.TextPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        val resumenFinal = buildList {
                                            if (estado.creados == 1) {
                                                add("Se creó 1 producto")
                                            } else if (estado.creados > 1) {
                                                add("Se crearon ${estado.creados} productos")
                                            }
                                            if (estado.conProblema == 1) {
                                                add("1 tuvo problema")
                                            } else if (estado.conProblema > 1) {
                                                add("${estado.conProblema} tuvieron problema")
                                            }
                                            if (estado.yaExistian == 1) {
                                                add("1 ya existía y no se duplicó")
                                            } else if (estado.yaExistian > 1) {
                                                add("${estado.yaExistian} ya existían y no se duplicaron")
                                            }
                                        }.joinToString(" · ").ifBlank { "Sin cambios" }
                                        Text(
                                            text = resumenFinal,
                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.5.sp),
                                            color = FDColors.TextSecondary,
                                            textAlign = TextAlign.Center,
                                            maxLines = 3
                                        )
                                    }
                                }
                                if (estado.problemas.isNotEmpty()) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        estado.problemas.take(8).forEach { problema ->
                                            Text(
                                                text = "· $problema",
                                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                                color = FDColors.Error,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                BotonImportar(
                                    texto = "Listo",
                                    primario = true,
                                    habilitado = true,
                                    modifier = Modifier.widthIn(min = 260.dp)
                                ) { cerrar() }
                            }
                        }
                    }

                    estado.paso == PasoImportarLista.ARCHIVO -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .padding(top = 40.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = EstiloApple.acento.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.22f)),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clickable(enabled = !estado.cargandoArchivo) {
                                            lanzadorArchivo.launch(arrayOf("*/*"))
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(59.dp)
                                                .clip(CircleShape)
                                                .background(EstiloApple.acento),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (estado.cargandoArchivo) {
                                                CargaApple(size = 28.dp, strokeWidth = 2.5.dp, color = Color.White)
                                            } else {
                                                Icon(
                                                    imageVector = FeatherIcons.UploadCloud,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(27.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = if (estado.cargandoArchivo) {
                                                "Leyendo tu archivo…"
                                            } else {
                                                "Elegir archivo Excel o CSV"
                                            },
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = FDColors.TextPrimary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Desde el dispositivo, Drive o Descargas.\nLlega por WhatsApp y lo eliges aquí.",
                                            style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                                            color = FDColors.TextSecondary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 40.dp)
                                        )
                                    }
                                }
                                val mensajeError = estado.errorArchivo
                                if (mensajeError != null) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = FDColors.Error.copy(alpha = 0.10f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = mensajeError,
                                            style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                                            color = FDColors.Error,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Se lee tal como lo usa tu cliente. En la siguiente pantalla verás sus productos y podrás corregirlos antes de crear nada.",
                                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                    }

                    else -> { // REVISION maestro-detalle
                        val notas = buildList {
                            val gruposMultiples = estado.filas
                                .filter { it.valida && it.numeroLinea !in estado.excluidas }
                                .groupBy { fila ->
                                    com.app.administradorfarmadon.inventario
                                        .crearproductogeneral.logica.ImportacionListaContrato
                                        .normalizarClave(fila.nombre) + "|" +
                                        com.app.administradorfarmadon.inventario
                                            .crearproductogeneral.logica.ImportacionListaContrato
                                            .normalizarClave(fila.principioActivo)
                                }.values.count { it.size > 1 }
                            if (gruposMultiples > 0) {
                                add(
                                    if (gruposMultiples == 1) {
                                        "1 producto trae varias presentaciones: entrará como una sola ficha con todas"
                                    } else {
                                        "$gruposMultiples productos traen varias presentaciones: entrarán como una sola ficha con todas"
                                    }
                                )
                            }
                            if (estado.archivoTruncado) {
                                add("Archivo muy grande: se leyeron las primeras 20,000 filas; el resto no entró")
                            }
                            if (estado.archivoMultiHoja) {
                                add("Este Excel trae varias hojas: solo se leyó la primera")
                            }
                            if (estado.interpretadoConIa) {
                                add("Interpretado con ayuda de IA: revisa que las filas se vean bien")
                            }
                            val columnasSinUsar = estado.encabezados.filterIndexed { indice, encabezado ->
                                encabezado.isNotBlank() &&
                                    estado.mapeo.getOrElse(indice) { CampoImportacion.NO_USAR } ==
                                    CampoImportacion.NO_USAR
                            }
                            if (columnasSinUsar.isNotEmpty()) {
                                add("No usaremos: ${columnasSinUsar.joinToString(", ")}")
                            }
                        }
                        if (notas.isNotEmpty()) {
                            Text(
                                text = notas.joinToString("\n"),
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp)
                            )
                        }

                        val seleccionada = estado.filas.firstOrNull {
                            it.numeroLinea == estado.seleccionadoLinea
                        } ?: estado.filas.firstOrNull()
                        // Opciones de los selectores, deduplicadas por su
                        // llave canónica: nunca variantes duplicadas.
                        val categoriasDisponibles = remember(productos, estado.filas) {
                            deduplicarOpciones(
                                valores = productos.flatMap { producto ->
                                    listOf(producto.category) + producto.categories
                                } + estado.filas.map { it.categoriaNombre },
                                clave = { CatalogoEmpaques.llaveCategoria(it) }
                            )
                        }
                        val laboratoriosDisponibles = remember(productos, estado.filas) {
                            deduplicarOpciones(
                                valores = productos.map { it.laboratorio } +
                                    estado.filas.map { it.laboratorio },
                                clave = {
                                    com.app.administradorfarmadon.inventario
                                        .crearproductogeneral.logica.ImportacionListaContrato
                                        .normalizarClave(it)
                                }
                            )
                        }
                        val principiosDisponibles = remember(productos, estado.filas) {
                            deduplicarOpciones(
                                valores = productos.flatMap { producto ->
                                    producto.principiosActivos.map { it.nombre }
                                } + estado.filas.map { it.principioActivo },
                                clave = { ImportacionListaContrato.normalizarClave(it) }
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                        ) {
                            // ── Izquierda: tabla de productos ──
                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                EncabezadoTablaImportacion()
                                HorizontalDivider(
                                    color = EstiloApple.bordeTarjeta,
                                    thickness = 0.5.dp
                                )
                                LazyColumn(modifier = Modifier.fillMaxSize()) {
                                    items(estado.filas, key = { it.numeroLinea }) { fila ->
                                        FilaTablaImportacion(
                                            fila = fila,
                                            incluida = fila.numeroLinea !in estado.excluidas,
                                            seleccionada = fila.numeroLinea == seleccionada?.numeroLinea,
                                            onSeleccionar = {
                                                viewModel.seleccionarFila(fila.numeroLinea)
                                            },
                                            onAlternarInclusion = {
                                                viewModel.establecerIncluida(
                                                    fila.numeroLinea,
                                                    fila.numeroLinea in estado.excluidas
                                                )
                                            }
                                        )
                                        HorizontalDivider(
                                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                                            thickness = 0.5.dp,
                                            modifier = Modifier.padding(start = 42.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(24.dp))
                            Box(
                                modifier = Modifier
                                    .width(0.5.dp)
                                    .fillMaxHeight()
                                    .background(EstiloApple.bordeTarjeta.copy(alpha = 0.7f))
                            )
                            Spacer(modifier = Modifier.width(24.dp))
                            // ── Derecha: ficha editable del producto tocado ──
                            Column(
                                modifier = Modifier
                                    .width(365.dp)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(start = 4.dp, top = 14.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                if (seleccionada != null) {
                                    FormularioProductoImportado(
                                        fila = seleccionada,
                                        categoriasDisponibles = categoriasDisponibles,
                                        principiosDisponibles = principiosDisponibles,
                                        laboratoriosDisponibles = laboratoriosDisponibles,
                                        incluida = seleccionada.numeroLinea !in estado.excluidas,
                                        onCampo = { campo, valor ->
                                            viewModel.actualizarCampo(
                                                seleccionada.numeroLinea, campo, valor
                                            )
                                        },
                                        onInclusion = { incluida ->
                                            viewModel.establecerIncluida(
                                                seleccionada.numeroLinea, incluida
                                            )
                                        },
                                        onQuitar = { viewModel.quitarFila(seleccionada.numeroLinea) }
                                    )
                                } else {
                                    Text(
                                        text = "Tu archivo no trajo productos.",
                                        style = EstiloApple.auxiliar.copy(fontSize = 14.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }

                        if (estado.importando) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(EstiloApple.fondoPista)
                                ) {
                                    val fraccion = if (estado.total > 0) {
                                        estado.hechos.toFloat() / estado.total
                                    } else {
                                        0f
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraccion)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(EstiloApple.acento)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "${estado.hechos} de ${estado.total}" +
                                        (estado.estimadoSegundosRestantes?.takeIf { it > 0 }?.let { seg ->
                                            if (seg >= 60) {
                                                " · quedan ~${seg / 60} min"
                                            } else {
                                                " · quedan ~$seg s"
                                            }
                                        } ?: ""),
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                        HorizontalDivider(
                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f),
                            thickness = 0.5.dp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val resumen = (if (estado.totalFilasDatos > 0) {
                                "${estado.totalFilasDatos} en el archivo · "
                            } else {
                                ""
                            }) + "${estado.productosListos} " +
                                if (estado.productosListos == 1) "producto listo" else "productos listos" +
                                " · ${estado.productosAtencion} " +
                                if (estado.productosAtencion == 1) "requiere atención" else "requieren atención" +
                                " · ${estado.productosOmitidos} " +
                                if (estado.productosOmitidos == 1) "omitido" else "omitidos"
                            Text(
                                text = resumen,
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!estado.importando) {
                                Text(
                                    text = "Descartar",
                                    color = FDColors.TextTertiary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clickable {
                                            viewModel.descartarBorrador()
                                            cerrar()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            // Sin botón de interrupción: una vez que empieza,
                            // la importación corre hasta terminar (cada
                            // producto entra atómico o queda marcado con su
                            // problema). Cancelar solo existe antes de importar.
                            if (!estado.importando) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.Transparent,
                                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .clickable { cerrar() }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    ) {
                                        Text(
                                            text = "Cancelar",
                                            color = FDColors.TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            BotonImportar(
                                texto = if (estado.productosListos == 1) {
                                    "Importar 1 producto"
                                } else {
                                    "Importar ${estado.productosListos} productos"
                                },
                                primario = true,
                                habilitado = estado.productosListos > 0 && !estado.importando,
                                modifier = Modifier.widthIn(min = 220.dp)
                            ) { viewModel.confirmarCreacion() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EncabezadoImportacion(
    subtitulo: String,
    puedeCerrar: Boolean,
    onCerrar: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(EstiloApple.acento, EstiloApple.acento.copy(alpha = 0.82f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.UploadCloud,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Importar productos",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
            Text(
                text = subtitulo,
                style = EstiloApple.auxiliar.copy(fontSize = 13.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable(enabled = puedeCerrar) { onCerrar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.X,
                contentDescription = "Cerrar",
                tint = FDColors.TextPrimary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun EncabezadoTablaImportacion() {
    val estiloTitulo = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(modifier = Modifier.width(34.dp))
        Text(
            text = "PRODUCTO",
            style = estiloTitulo,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(1.5f)
        )
        Text(
            text = "CÓDIGO",
            style = estiloTitulo,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(1.05f)
        )
        Text(
            text = "PRECIO",
            style = estiloTitulo,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.75f)
        )
        Text(
            text = "CATEGORÍA",
            style = estiloTitulo,
            color = FDColors.TextTertiary,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        )
        Text(
            text = "ESTADO",
            style = estiloTitulo,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(1.15f)
        )
    }
}

@Composable
private fun FilaTablaImportacion(
    fila: FilaImportacionLista,
    incluida: Boolean,
    seleccionada: Boolean,
    onSeleccionar: () -> Unit,
    onAlternarInclusion: () -> Unit
) {
    val estiloCelda = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp)
    val (etiquetaEstado, colorEstado, colorPunto) = estadoDeFila(fila, incluida)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (seleccionada) EstiloApple.acento.copy(alpha = 0.08f) else Color.Transparent)
            .clickable { onSeleccionar() }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clickable { onAlternarInclusion() },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (incluida) EstiloApple.acento else Color.Transparent)
                    .then(
                        if (!incluida) {
                            Modifier.border(
                                1.dp,
                                EstiloApple.bordeTarjeta,
                                RoundedCornerShape(6.dp)
                            )
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (incluida) {
                    Icon(
                        imageVector = FeatherIcons.Check,
                        contentDescription = "Incluida en la importación",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1.5f)) {
            Text(
                text = fila.nombre.ifBlank { "Fila ${fila.numeroLinea} sin nombre" },
                style = estiloCelda.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = if (incluida) FDColors.TextPrimary else FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (fila.empaque != "Unidad" || fila.contenido != "1" || fila.unidad != "Und") {
                Text(
                    text = "${fila.empaque} × ${fila.contenido} ${fila.unidad}",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }
        }
        Text(
            text = fila.codigoBarras.ifBlank { "—" },
            style = estiloCelda.copy(fontFeatureSettings = "tnum"),
            color = if (fila.codigoSugerido.isNotBlank()) FDColors.Error else FDColors.TextSecondary,
            fontWeight = if (fila.codigoSugerido.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.weight(1.05f)
        )
        Box(modifier = Modifier.weight(0.75f), contentAlignment = Alignment.CenterEnd) {
            val precioTexto = fila.precioVenta?.let { String.format(Locale.US, "S/ %.2f", it) }
            when {
                fila.precioCrudo.isNotBlank() && fila.precioVenta == null -> {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "S/ ${fila.precioCrudo.trim()}",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.Error,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                precioTexto != null -> Text(
                    text = precioTexto,
                    style = estiloCelda.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    textAlign = TextAlign.End
                )
                else -> Text(
                    text = "—",
                    style = estiloCelda,
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }
        }
        Text(
            text = fila.categoriaNombre.ifBlank { "General" },
            style = estiloCelda,
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1.15f)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colorPunto)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = etiquetaEstado,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorEstado,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun estadoDeFila(
    fila: FilaImportacionLista,
    incluida: Boolean
): Triple<String, Color, Color> {
    if (!incluida) {
        return Triple("Omitida", FDColors.TextTertiary, FDColors.TextTertiary)
    }
    if (fila.valida) {
        return Triple("Lista", FDColors.TextPrimary, EstiloApple.verde)
    }
    val corta = when {
        fila.motivo.contains("notación", ignoreCase = true) -> "Notación científica"
        fila.motivo.contains("precio", ignoreCase = true) -> "Precio inválido"
        fila.motivo.contains("vencimiento", ignoreCase = true) -> "Vencido"
        fila.motivo.contains("Ya existe") -> "Ya existe"
        fila.motivo.contains("Repetido") -> "Repetida"
        fila.motivo.contains("número, no un producto") -> "Nombre inválido"
        fila.motivo.contains("código", ignoreCase = true) -> "Código"
        fila.motivo.contains("cantidad", ignoreCase = true) -> "Cantidad"
        fila.motivo.contains("total", ignoreCase = true) -> "Total"
        fila.motivo.contains("unidad", ignoreCase = true) -> "Unidad"
        fila.motivo.contains("envase", ignoreCase = true) -> "Envase"
        fila.motivo.contains("Sin nombre") -> "Sin nombre"
        else -> "Revisar"
    }
    return Triple(corta, FDColors.Error, FDColors.Error)
}

/** Deduplica opciones por su llave canónica y las ordena por ella. */
private fun deduplicarOpciones(valores: List<String>, clave: (String) -> String): List<String> {
    val porClave = linkedMapOf<String, String>()
    valores.forEach { valor ->
        val limpio = valor.trim().replace(Regex("\\s+"), " ")
        if (limpio.isNotBlank()) {
            porClave.putIfAbsent(clave(limpio), limpio)
        }
    }
    return porClave.values.sortedBy { clave(it) }
}

@Composable
private fun FormularioProductoImportado(
    fila: FilaImportacionLista,
    categoriasDisponibles: List<String>,
    principiosDisponibles: List<String>,
    laboratoriosDisponibles: List<String>,
    incluida: Boolean,
    onCampo: (CampoFormularioImportacion, String) -> Unit,
    onInclusion: (Boolean) -> Unit,
    onQuitar: () -> Unit
) {
    val focoNombre = remember { FocusRequester() }
    val focoCodigo = remember { FocusRequester() }
    val focoPrecio = remember { FocusRequester() }
    val focoCantidad = remember { FocusRequester() }
    val focoLaboratorio = remember { FocusRequester() }
    val focoStockCantidad = remember { FocusRequester() }
    val focoStockCosto = remember { FocusRequester() }
    val focoStockLote = remember { FocusRequester() }
    val focoStockVencimiento = remember { FocusRequester() }
    val focoDisparadorCategoria = remember { FocusRequester() }
    val focoDisparadorPrincipio = remember { FocusRequester() }
    val ambito = rememberCoroutineScope()

    Text(
        text = fila.nombre.ifBlank { "Fila ${fila.numeroLinea} sin nombre" },
        style = EstiloApple.cuerpoPequeno.copy(
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        ),
        color = FDColors.TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    val (etiquetaEstado, _, colorPunto) = estadoDeFila(fila, incluida)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(colorPunto)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (incluida && fila.valida) {
                "Lista para importar"
            } else if (!incluida) {
                "Omitida en esta importación"
            } else {
                fila.motivo
            },
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (incluida && fila.valida) FDColors.TextSecondary else FDColors.Error,
            maxLines = 2
        )
    }

    if (fila.valida && fila.avisoStock.isNotBlank()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.ambar)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = fila.avisoStock,
                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 2
            )
        }
    }

    if (fila.codigoSugerido.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = FDColors.Error.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Excel: ${fila.codigoBarras}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = FDColors.Error,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Usar ${fila.codigoSugerido}",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.acento,
                    maxLines = 1,
                    modifier = Modifier
                        .clickable {
                            onCampo(CampoFormularioImportacion.CODIGO, fila.codigoSugerido)
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }

    TituloSeccionFormulario("Identidad")
    CampoTextoImportacion(
        etiqueta = "Producto",
        valor = fila.nombre,
        idCampo = "importar-${fila.numeroLinea}-nombre",
        modo = ModoTecladoViora.ALFANUMERICO,
        focusRequester = focoNombre,
        alSiguiente = { runCatching { focoDisparadorCategoria.requestFocus() } },
        onValor = { onCampo(CampoFormularioImportacion.NOMBRE, it) }
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        DisparadorSelectorImportacion(
            etiqueta = "Categoría",
            valor = fila.categoriaNombre,
            placeholder = "Elegir categoría",
            opciones = categoriasDisponibles,
            actual = fila.categoriaNombre,
            claveDedup = { CatalogoEmpaques.llaveCategoria(it) },
            limpiarAlCrear = { CatalogoEmpaques.limpiarCategoria(it) },
            focusRequester = focoDisparadorCategoria,
            alSiguienteBusqueda = { runCatching { focoCodigo.requestFocus() } },
            onElegir = { opcion ->
                onCampo(
                    CampoFormularioImportacion.CATEGORIA,
                    CatalogoEmpaques.limpiarCategoria(opcion)
                )
            },
            modifier = Modifier.weight(1f)
        )
        CampoTextoImportacion(
            etiqueta = "Código de barras",
            valor = fila.codigoBarras,
            idCampo = "importar-${fila.numeroLinea}-codigo",
            modo = ModoTecladoViora.CODIGO_DOCUMENTO,
            focusRequester = focoCodigo,
            alSiguiente = { runCatching { focoDisparadorPrincipio.requestFocus() } },
            esProblema = fila.codigoSugerido.isNotBlank(),
            onValor = { onCampo(CampoFormularioImportacion.CODIGO, it) },
            modifier = Modifier.weight(1f)
        )
    }

    TituloSeccionFormulario("Fórmula y uso clínico")
    DisparadorSelectorImportacion(
        etiqueta = "Principio activo",
        valor = fila.principioActivo,
        placeholder = "Elegir principio activo",
        opciones = principiosDisponibles,
        actual = fila.principioActivo,
        claveDedup = { ImportacionListaContrato.normalizarClave(it) },
        limpiarAlCrear = { it.trim().replace(Regex("\\s+"), " ") },
        focusRequester = focoDisparadorPrincipio,
        alSiguienteBusqueda = { runCatching { focoLaboratorio.requestFocus() } },
        onElegir = { opcion ->
            onCampo(CampoFormularioImportacion.PRINCIPIO_ACTIVO, opcion)
        }
    )
    DisparadorSelectorImportacion(
        etiqueta = "Laboratorio",
        valor = fila.laboratorio,
        placeholder = "Elegir laboratorio",
        opciones = laboratoriosDisponibles,
        actual = fila.laboratorio,
        claveDedup = { ImportacionListaContrato.normalizarClave(it) },
        limpiarAlCrear = { it.trim().replace(Regex("\\s+"), " ") },
        focusRequester = focoLaboratorio,
        alSiguienteBusqueda = { runCatching { focoCantidad.requestFocus() } },
        onElegir = { opcion ->
            onCampo(CampoFormularioImportacion.LABORATORIO, opcion)
        }
    )

    TituloSeccionFormulario("Presentación")
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoPista,
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1.25f)) {
                SelectorInternoImportacion(
                    valor = fila.empaque,
                    descripcion = "Elegir envase",
                    opciones = CatalogoEmpaques.EMPAQUES_VALIDOS,
                    actual = fila.empaque,
                    onElegir = { onCampo(CampoFormularioImportacion.EMPAQUE, it) }
                )
            }
            Box(
                Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(EstiloApple.bordeTarjeta)
            )
            Box(
                modifier = Modifier.width(76.dp),
                contentAlignment = Alignment.Center
            ) {
                CampoCantidadInterno(
                    valor = fila.contenido,
                    focusRequester = focoCantidad,
                    alSiguiente = { runCatching { focoPrecio.requestFocus() } },
                    onValor = { onCampo(CampoFormularioImportacion.CONTENIDO, it) }
                )
            }
            Box(
                Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(EstiloApple.bordeTarjeta)
            )
            Box(modifier = Modifier.weight(1f)) {
                SelectorInternoImportacion(
                    valor = fila.unidad,
                    descripcion = "Elegir unidad",
                    opciones = ReglaSeleccionPresentacion.unidadesCompatibles(
                        empaque = fila.empaque,
                        esMedicamento = fila.principioActivo.isNotBlank(),
                        formaFarmaceutica = ""
                    ),
                    actual = fila.unidad,
                    onElegir = { onCampo(CampoFormularioImportacion.UNIDAD, it) }
                )
            }
        }
    }

    CampoTextoImportacion(
        etiqueta = "Precio de venta",
        valor = fila.precioCrudo,
        idCampo = "importar-${fila.numeroLinea}-precio",
        modo = ModoTecladoViora.NUMERICO_DECIMAL,
        focusRequester = focoPrecio,
        alSiguiente = { runCatching { focoStockCantidad.requestFocus() } },
        prefijo = "S/",
        onValor = { onCampo(CampoFormularioImportacion.PRECIO, it) }
    )

    TituloSeccionFormulario("Stock inicial")
    Text(
        text = "Solo entra si trae cantidad, lote y vencimiento (MM/AAAA).",
        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
        color = FDColors.TextTertiary
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CampoTextoImportacion(
            etiqueta = "Cantidad en stock",
            valor = fila.cantidadStockCruda,
            idCampo = "importar-${fila.numeroLinea}-stock-cantidad",
            modo = ModoTecladoViora.NUMERICO_DECIMAL,
            focusRequester = focoStockCantidad,
            alSiguiente = { runCatching { focoStockCosto.requestFocus() } },
            onValor = { onCampo(CampoFormularioImportacion.STOCK_CANTIDAD, it) },
            modifier = Modifier.weight(1f)
        )
        CampoTextoImportacion(
            etiqueta = "Costo",
            valor = fila.costoCrudo,
            idCampo = "importar-${fila.numeroLinea}-stock-costo",
            modo = ModoTecladoViora.NUMERICO_DECIMAL,
            focusRequester = focoStockCosto,
            alSiguiente = { runCatching { focoStockLote.requestFocus() } },
            prefijo = "S/",
            onValor = { onCampo(CampoFormularioImportacion.STOCK_COSTO, it) },
            modifier = Modifier.weight(1f)
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CampoTextoImportacion(
            etiqueta = "Lote",
            valor = fila.lote,
            idCampo = "importar-${fila.numeroLinea}-stock-lote",
            modo = ModoTecladoViora.ALFANUMERICO,
            focusRequester = focoStockLote,
            alSiguiente = { runCatching { focoStockVencimiento.requestFocus() } },
            onValor = { onCampo(CampoFormularioImportacion.STOCK_LOTE, it) },
            modifier = Modifier.weight(1f)
        )
        CampoTextoImportacion(
            etiqueta = "Vencimiento",
            valor = fila.vencimiento,
            idCampo = "importar-${fila.numeroLinea}-stock-vencimiento",
            modo = ModoTecladoViora.ALFANUMERICO,
            focusRequester = focoStockVencimiento,
            esUltimo = true,
            onValor = { onCampo(CampoFormularioImportacion.STOCK_VENCIMIENTO, it) },
            modifier = Modifier.weight(1f)
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp)
    ) {
        Text(
            text = "Incluir en esta importación",
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = incluida,
            onCheckedChange = onInclusion,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = EstiloApple.acento
            )
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable { onQuitar() }
            .padding(vertical = 4.dp)
    ) {
        Icon(
            imageVector = FeatherIcons.Trash2,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Quitar de la lista",
            color = FDColors.TextTertiary,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TituloSeccionFormulario(texto: String) {
    Text(
        text = texto.uppercase(Locale.ROOT),
        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
        color = FDColors.TextTertiary,
        modifier = Modifier.padding(top = 2.dp)
    )
}

/**
 * Selector que nace DEBAJO de su campo, siempre: al tocarlo pide subir el
 * formulario hasta dejar el campo arriba y despliega el panel anclado a
 * su borde inferior (jamás encima, jamás empujando el contenido).
 */
@Composable
private fun SelectorInternoImportacion(
    valor: String,
    descripcion: String,
    opciones: List<String>,
    actual: String,
    onElegir: (String) -> Unit
) {
    var menuAbierto by remember { mutableStateOf(false) }
    var anchoPx by remember { mutableStateOf(0) }
    var altoPx by remember { mutableStateOf(0) }
    var fondoDp by remember { mutableStateOf(0f) }
    val densidad = LocalDensity.current
    val configuracion = LocalConfiguration.current
    val traerCampo = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val ambitoSelector = rememberCoroutineScope()
    Box(
        modifier = Modifier
            .onGloballyPositioned { coordenadas ->
                val limites = coordenadas.boundsInWindow()
                anchoPx = limites.width.toInt()
                altoPx = limites.height.toInt()
                fondoDp = with(densidad) { limites.bottom.toDp().value }
            }
            .bringIntoViewRequester(traerCampo)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    if (!menuAbierto) {
                        // El formulario sube solo hasta dejar este campo
                        // arriba; el menú nace debajo de él, sin empujar nada.
                        val pantallaAltoPx = with(densidad) {
                            configuracion.screenHeightDp.dp.roundToPx()
                        }
                        ambitoSelector.launch {
                            runCatching {
                                traerCampo.bringIntoView(
                                    Rect(
                                        0f,
                                        0f,
                                        anchoPx.toFloat(),
                                        (altoPx + pantallaAltoPx).toFloat()
                                    )
                                )
                            }
                        }
                    }
                    menuAbierto = !menuAbierto
                }
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            TextoAjustableImportacion(
                texto = valor,
                estiloBase = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    color = FDColors.TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = FeatherIcons.ChevronDown,
                contentDescription = descripcion,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(16.dp)
            )
        }
        if (menuAbierto) {
            val altoMaximo = (configuracion.screenHeightDp - fondoDp - 90f)
                .coerceIn(150f, 320f).dp
            Popup(
                popupPositionProvider = ProveedorPopupDebajo(densidad),
                properties = PopupProperties(focusable = true),
                onDismissRequest = { menuAbierto = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .width(with(densidad) { anchoPx.toDp() })
                        .heightIn(max = altoMaximo)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 6.dp)
                    ) {
                        opciones.forEach { opcion ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        menuAbierto = false
                                        onElegir(opcion)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                if (opcion == actual) {
                                    Icon(
                                        imageVector = FeatherIcons.Check,
                                        contentDescription = null,
                                        tint = EstiloApple.acento,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                TextoAjustableImportacion(
                                    texto = opcion,
                                    estiloBase = EstiloApple.cuerpo.copy(
                                        fontSize = 14.5.sp,
                                        color = FDColors.TextPrimary
                                    ),
                                    modifier = Modifier.weight(1f)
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
 * Piso legible de todo campo de texto de esta importación: la fuente puede
 * reducirse para que el texto quepa, pero jamás por debajo de este tamaño.
 */
private const val TAMANO_MINIMO_LEGIBLE_SP = 12f

/**
 * Texto de un campo con el algoritmo de legibilidad: reduce la fuente solo
 * hasta el piso legible según el ancho real. Nada de párrafos: el campo
 * jamás crece ni la letra baja de ese piso; si el texto aún no cabe en
 * una línea, se corta limpio con «…» (como todo desplegable profesional).
 */
@Composable
private fun TextoAjustableImportacion(
    texto: String,
    estiloBase: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1
) {
    var anchoDisponiblePx by remember { mutableIntStateOf(0) }
    val estiloAjustado = rememberEstiloCampoAutoAjustable(
        texto = texto,
        estiloBase = estiloBase,
        anchoDisponiblePx = anchoDisponiblePx,
        tamanoMinimoSp = TAMANO_MINIMO_LEGIBLE_SP
    )
    Text(
        text = texto,
        style = estiloAjustado,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.onSizeChanged { anchoDisponiblePx = it.width }
    )
}

/**
 * Selector buscable con crear (categoría / principio activo, como en el
 * alta): el panel nace debajo del campo, nunca encima ni empujando.
 */
@Composable
private fun DisparadorSelectorImportacion(
    etiqueta: String,
    valor: String,
    placeholder: String,
    opciones: List<String>,
    actual: String,
    claveDedup: (String) -> String,
    limpiarAlCrear: (String) -> String,
    focusRequester: FocusRequester,
    alSiguienteBusqueda: () -> Unit,
    onElegir: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var abierto by remember { mutableStateOf(false) }
    var anchoPx by remember { mutableStateOf(0) }
    var altoPx by remember { mutableStateOf(0) }
    var fondoDp by remember { mutableStateOf(0f) }
    var busqueda by remember { mutableStateOf("") }
    val focoBusqueda = remember { FocusRequester() }
    val densidad = LocalDensity.current
    val configuracion = LocalConfiguration.current
    val traerCampo = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val ambitoSelector = rememberCoroutineScope()

    LaunchedEffect(abierto) {
        if (abierto) runCatching { focoBusqueda.requestFocus() }
    }

    Column(
        modifier = modifier
            .onGloballyPositioned { coordenadas ->
                val limites = coordenadas.boundsInWindow()
                anchoPx = limites.width.toInt()
                altoPx = limites.height.toInt()
                fondoDp = with(densidad) { limites.bottom.toDp().value }
            }
            .bringIntoViewRequester(traerCampo),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = FDColors.TextSecondary,
            maxLines = 1
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoPista,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .focusRequester(focusRequester)
                .clickable {
                    if (!abierto) {
                        val pantallaAltoPx = with(densidad) {
                            configuracion.screenHeightDp.dp.roundToPx()
                        }
                        ambitoSelector.launch {
                            runCatching {
                                traerCampo.bringIntoView(
                                    Rect(
                                        0f,
                                        0f,
                                        anchoPx.toFloat(),
                                        (altoPx + pantallaAltoPx).toFloat()
                                    )
                                )
                            }
                        }
                    }
                    abierto = !abierto
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextoAjustableImportacion(
                    texto = valor.ifBlank { placeholder },
                    estiloBase = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        color = if (valor.isBlank()) FDColors.TextTertiary else FDColors.TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = "Elegir $etiqueta",
                    tint = FDColors.TextTertiary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (abierto) {
            val tecladoPreferido by UxPrefs.tecladoVioraEnPantallaFlow.collectAsStateWithLifecycle()
            val campoBusqueda = rememberTextoSincronizado(busqueda) { busqueda = it }
            val filtradas = opciones.filter { opcion ->
                busqueda.isBlank() || opcion.contains(busqueda.trim(), ignoreCase = true)
            }
            val textoCrear = busqueda.trim().takeIf { textoBuscado ->
                textoBuscado.isNotBlank() && opciones.none { opcion ->
                    claveDedup(opcion) == claveDedup(textoBuscado)
                }
            }
            val altoMaximo = (configuracion.screenHeightDp - fondoDp - 90f)
                .coerceIn(170f, 340f).dp
            Popup(
                popupPositionProvider = ProveedorPopupDebajo(densidad),
                properties = PopupProperties(focusable = true),
                onDismissRequest = { abierto = false }
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        // Ancho mínimo cómodo: en campos angostos (ej.
                        // Categoría junto a Código) el menú no hereda lo
                        // angosto del campo; el ancla lo desplaza si hace falta.
                        .width(maxOf(with(densidad) { anchoPx.toDp() }, 320.dp))
                        .heightIn(max = altoMaximo)
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Search,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicTextFieldAutoAjustable(
                                value = campoBusqueda.value,
                                onValueChange = { campoBusqueda.onValueChange(it) },
                                textStyle = EstiloApple.cuerpo.copy(
                                    fontSize = 14.5.sp,
                                    color = FDColors.TextPrimary
                                ),
                                singleLine = true,
                                tamanoMinimoSp = TAMANO_MINIMO_LEGIBLE_SP,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { alSiguienteBusqueda() }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(focoBusqueda)
                                    .vioraKeyboard(
                                        idCampo = "importar-buscar-${etiqueta.hashCode()}",
                                        etiqueta = "Buscar $etiqueta",
                                        valorActual = busqueda,
                                        modo = ModoTecladoViora.ALFANUMERICO,
                                        habilitado = tecladoPreferido,
                                        alSiguiente = alSiguienteBusqueda,
                                        alCambiarValor = { busqueda = it }
                                    )
                            )
                        }
                        HorizontalDivider(
                            color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 14.dp)
                        )
                        Column(
                            modifier = Modifier
                                .heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            filtradas.forEach { opcion ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            abierto = false
                                            busqueda = ""
                                            onElegir(opcion)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                ) {
                                    if (opcion.equals(actual, ignoreCase = true)) {
                                        Icon(
                                            imageVector = FeatherIcons.Check,
                                            contentDescription = null,
                                            tint = EstiloApple.acento,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    TextoAjustableImportacion(
                                        texto = opcion,
                                        estiloBase = EstiloApple.cuerpo.copy(
                                            fontSize = 14.5.sp,
                                            color = FDColors.TextPrimary
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (textoCrear != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            abierto = false
                                            val nuevo = limpiarAlCrear(busqueda)
                                            busqueda = ""
                                            onElegir(nuevo)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.Plus,
                                        contentDescription = null,
                                        tint = EstiloApple.acento,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextoAjustableImportacion(
                                        texto = "Crear «${limpiarAlCrear(textoCrear)}»",
                                        estiloBase = EstiloApple.cuerpo.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EstiloApple.acento
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (filtradas.isEmpty() && textoCrear == null) {
                                Text(
                                    text = "Sin coincidencias.",
                                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                    color = FDColors.TextTertiary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CampoCantidadInterno(
    valor: String,
    focusRequester: FocusRequester,
    alSiguiente: () -> Unit,
    onValor: (String) -> Unit
) {
    val tecladoPreferido by UxPrefs.tecladoVioraEnPantallaFlow.collectAsStateWithLifecycle()
    val campo = rememberTextoSincronizado(valor) { onValor(it) }
    BasicTextFieldAutoAjustable(
        value = campo.value,
        onValueChange = { campo.onValueChange(it) },
        textStyle = EstiloApple.cuerpo.copy(
            fontSize = 14.5.sp,
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        ),
        singleLine = true,
        tamanoMinimoSp = TAMANO_MINIMO_LEGIBLE_SP,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(onNext = { alSiguiente() }),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .vioraKeyboard(
                idCampo = "importar-cantidad",
                etiqueta = "Cantidad del envase",
                valorActual = valor,
                modo = ModoTecladoViora.NUMERICO_DECIMAL,
                habilitado = tecladoPreferido,
                alSiguiente = alSiguiente,
                alCambiarValor = onValor
            )
    )
}

@Composable
private fun CampoTextoImportacion(
    etiqueta: String,
    valor: String,
    idCampo: String,
    modo: ModoTecladoViora,
    focusRequester: FocusRequester? = null,
    alSiguiente: (() -> Unit)? = null,
    esUltimo: Boolean = false,
    esProblema: Boolean = false,
    prefijo: String? = null,
    onValor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // El teclado sigue la preferencia de la terminal: Viora solo si la
    // persona lo pidió en Configuración; si no, el teclado del sistema.
    val tecladoPreferido by UxPrefs.tecladoVioraEnPantallaFlow.collectAsStateWithLifecycle()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val campo = rememberTextoSincronizado(valor) { onValor(it) }
    // Campo de una sola línea, alto uniforme: el algoritmo compartido
    // reduce la letra solo hasta el piso legible (12 sp) y, si el texto es
    // más largo que la caja, se desplaza dentro del campo al editar.
    // La caja nunca crece ni la letra se vuelve ilegible.
    Column(
        modifier = modifier.visibleSobreTeclado(84.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
            color = FDColors.TextSecondary,
            maxLines = 1
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoPista,
            border = if (esProblema) {
                BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.55f))
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (prefijo != null) {
                    Text(
                        text = prefijo,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            color = FDColors.TextTertiary
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                BasicTextFieldAutoAjustable(
                    value = campo.value,
                    onValueChange = { campo.onValueChange(it) },
                    textStyle = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        color = FDColors.TextPrimary
                    ),
                    singleLine = true,
                    tamanoMinimoSp = TAMANO_MINIMO_LEGIBLE_SP,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = modo.aKeyboardType(),
                        imeAction = if (esUltimo) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { alSiguiente?.invoke() },
                        onDone = { focusManager.clearFocus() }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (focusRequester != null) Modifier.focusRequester(focusRequester)
                            else Modifier
                        )
                        .vioraKeyboard(
                            idCampo = idCampo,
                            etiqueta = etiqueta,
                            valorActual = valor,
                            modo = modo,
                            habilitado = tecladoPreferido,
                            alListo = { focusManager.clearFocus() },
                            alSiguiente = alSiguiente,
                            cerrarAlListo = esUltimo,
                            alCambiarValor = onValor
                        )
                )
            }
        }
    }
}

private fun ModoTecladoViora.aKeyboardType(): KeyboardType = when (this) {
    ModoTecladoViora.NUMERICO_DECIMAL -> KeyboardType.Decimal
    ModoTecladoViora.NUMERICO_ENTERO -> KeyboardType.Number
    ModoTecladoViora.CODIGO_DOCUMENTO -> KeyboardType.Ascii
    ModoTecladoViora.CREDENCIALES -> KeyboardType.Password
    ModoTecladoViora.ALFANUMERICO -> KeyboardType.Text
}

/**
 * Éxito animado de la importación: el círculo entra con resorte, el check
 * se traza trazo a trazo y un anillo suave se expande y desvanece. Nada de
 * listas de filas: el resumen va en el titular que entra después.
 */
@Composable
private fun ExitoAnimadoImportacion() {
    val avance = remember { Animatable(0f) }
    val anillo = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        avance.animateTo(
            1f,
            spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
        )
        anillo.animateTo(1f, tween(700))
    }
    Box(
        modifier = Modifier.size(112.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size((84f + 44f * anillo.value).dp)
                .clip(CircleShape)
                .border(
                    2.dp,
                    EstiloApple.acento.copy(alpha = 0.35f * (1f - anillo.value)),
                    CircleShape
                )
        )
        Canvas(
            modifier = Modifier
                .size(84.dp)
                .graphicsLayer {
                    val escala = 0.7f + 0.3f * avance.value.coerceAtMost(1.15f)
                    scaleX = escala
                    scaleY = escala
                }
        ) {
            drawCircle(color = EstiloApple.acento, radius = size.minDimension / 2f)
            val grosor = 7.dp.toPx()
            val x0 = size.width * 0.30f
            val y0 = size.height * 0.52f
            val x1 = size.width * 0.44f
            val y1 = size.height * 0.66f
            val x2 = size.width * 0.70f
            val y2 = size.height * 0.34f
            val p = avance.value.coerceIn(0f, 1f)
            if (p <= 0.45f) {
                val t = p / 0.45f
                drawLine(
                    color = Color.White,
                    start = Offset(x0, y0),
                    end = Offset(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t),
                    strokeWidth = grosor,
                    cap = StrokeCap.Round
                )
            } else {
                drawLine(
                    color = Color.White,
                    start = Offset(x0, y0),
                    end = Offset(x1, y1),
                    strokeWidth = grosor,
                    cap = StrokeCap.Round
                )
                val t = (p - 0.45f) / 0.55f
                drawLine(
                    color = Color.White,
                    start = Offset(x1, y1),
                    end = Offset(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t),
                    strokeWidth = grosor,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun BotonImportar(
    texto: String,
    primario: Boolean,
    habilitado: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    if (primario) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = EstiloApple.acento,
            shadowElevation = 0.dp,
            modifier = modifier
                .height(50.dp)
                .clickable(enabled = habilitado) { onClick() }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 28.dp)
            ) {
                Text(
                    text = texto,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    } else {
        Box(
            modifier = modifier
                .height(50.dp)
                .clickable(enabled = habilitado) { onClick() },
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = texto,
                color = FDColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}
