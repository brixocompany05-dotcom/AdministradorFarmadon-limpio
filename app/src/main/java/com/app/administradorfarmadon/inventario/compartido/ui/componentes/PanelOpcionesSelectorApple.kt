package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoBusquedaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorPopoverApple
import java.text.Normalizer

/**
 * Altura cómoda a la que se coloca un selector abierto para que su panel crezca
 * hacia abajo y quede visible sin obligar a buscar entre el teclado y el borde.
 */
internal val POSICION_VERTICAL_SELECTOR = 220.dp

private val REGEX_MARCAS_ACENTO = Regex("\\p{Mn}+")
private val REGEX_ESPACIOS_MULTIPLES = Regex("\\s+")

/**
 * Normaliza un texto de catálogo para búsquedas y detección de duplicados sin distinguir
 * tildes, mayúsculas o espacios de más.
 */
internal fun normalizarClaveSelector(texto: String): String =
    Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
        .replace(REGEX_MARCAS_ACENTO, "")
        .lowercase()
        .replace(REGEX_ESPACIOS_MULTIPLES, " ")
        .trim()

/**
 * Colapsa espacios de más del texto escrito antes de crear una categoría o laboratorio nuevo.
 */
internal fun limpiarTextoNuevoSelector(texto: String): String =
    texto.trim().replace(REGEX_ESPACIOS_MULTIPLES, " ")

/**
 * Indica si [busqueda] coincide exactamente (ignorando tildes, mayúsculas y espacios repetidos)
 * con alguna opción ya disponible.
 */
internal fun existeCoincidenciaExactaSelector(
    opciones: List<String>,
    busqueda: String
): Boolean {
    val clave = normalizarClaveSelector(busqueda)
    if (clave.isBlank()) return false
    return opciones.any { normalizarClaveSelector(it) == clave }
}

/**
 * Filtra [opciones] según [busqueda] sin depender de tildes ni mayúsculas, priorizando
 * la coincidencia exacta cuando existe.
 */
internal fun filtrarOpcionesSelector(
    opciones: List<String>,
    busqueda: String
): List<String> {
    val distintas = opciones.distinct()
    val clave = normalizarClaveSelector(busqueda)
    if (clave.isBlank()) return distintas
    val filtradas = distintas.filter { normalizarClaveSelector(it).contains(clave) }
    val exacta = filtradas.firstOrNull { normalizarClaveSelector(it) == clave }
    return if (exacta != null) listOf(exacta) + filtradas.filter { it != exacta } else filtradas
}

/**
 * Contenido flotante de un selector, dibujado justo debajo de su campo.
 *
 * No ocupa espacio en el formulario. Soporta búsqueda instantánea en tiempo real,
 * creación directa en línea cuando el catálogo lo admite (ej. categoría o laboratorio),
 * o filtrado rápido por inicial en listas estáticas. El movimiento de entrada es breve y suave.
 *
 * @param opciones Valores disponibles.
 * @param seleccionada Valor actualmente elegido.
 * @param onSeleccionar Aviso al tocar una opción o crear una nueva.
 * @param modifier Modificador visual del panel.
 * @param permitirBuscar true para mostrar barra de búsqueda en vivo.
 * @param permitirCrear true para ofrecer "+ Crear …" cuando la búsqueda no existe aún.
 * @param placeholderBusqueda Placeholder del campo de búsqueda.
 * @param tituloCrear Título de la fila de alta rápida.
 * @param mensajeVacio Mensaje cuando la lista está vacía.
 * @param idCampoBusqueda Identificador único de sesión para el teclado iPadOS.
 * @param busquedaExterna Texto de búsqueda controlado por el padre, o null para estado local.
 * @param onBusquedaExternaChange Callback al cambiar la búsqueda controlada externamente.
 * @param onCerrar Callback opcional para cerrar el popover desde su propia cabecera.
 */
@Composable
fun PanelOpcionesSelectorApple(
    opciones: List<String>,
    seleccionada: String?,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier,
    permitirBuscar: Boolean = false,
    permitirCrear: Boolean = false,
    placeholderBusqueda: String = "Buscar…",
    tituloCrear: String = "Crear nuevo",
    mensajeVacio: String = "No hay opciones disponibles",
    idCampoBusqueda: String = "popover_busqueda_selector",
    busquedaExterna: String? = null,
    onBusquedaExternaChange: ((String) -> Unit)? = null,
    onCerrar: (() -> Unit)? = null
) {
    var visible by remember { mutableStateOf(false) }
    var letraSeleccionada by remember { mutableStateOf<Char?>(null) }
    var busquedaLocal by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { visible = true }

    val busquedaActual = busquedaExterna ?: busquedaLocal
    val actualizarBusqueda: (String) -> Unit = { nuevo ->
        if (onBusquedaExternaChange != null) onBusquedaExternaChange(nuevo)
        else busquedaLocal = nuevo
    }
    val limpiarBusqueda: () -> Unit = { actualizarBusqueda("") }
    val busquedaLimpia = remember(busquedaActual) { limpiarTextoNuevoSelector(busquedaActual) }

    val distintas = remember(opciones) { opciones.distinct() }
    val letras = remember(distintas) {
        distintas.mapNotNull { it.trim().firstOrNull()?.uppercaseChar() }.distinct().sorted()
    }
    val filtradas = remember(distintas, letraSeleccionada, busquedaLimpia, permitirBuscar) {
        if (permitirBuscar) {
            filtrarOpcionesSelector(distintas, busquedaLimpia)
        } else if (letraSeleccionada == null) {
            distintas
        } else {
            distintas.filter { it.trim().firstOrNull()?.uppercaseChar() == letraSeleccionada }
        }
    }
    val mostrarCrearNuevo = remember(permitirBuscar, permitirCrear, busquedaLimpia, distintas) {
        permitirBuscar &&
            permitirCrear &&
            busquedaLimpia.isNotBlank() &&
            !existeCoincidenciaExactaSelector(distintas, busquedaLimpia)
    }
    val estadoLista = rememberLazyListState()

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.985f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(100)) + scaleOut(targetScale = 0.985f, animationSpec = tween(120)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (permitirBuscar) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onCerrar != null && LocalVioraKeyboardController.current?.visible == true) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${filtradas.size} disponibles",
                                    color = EstiloApple.textoSecundario,
                                    fontSize = 11.5.sp
                                )
                                Text(
                                    text = "Cerrar",
                                    color = EstiloApple.acento,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onCerrar() }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        EstadoBusquedaPopoverApple(
                            busqueda = busquedaActual,
                            onLimpiar = limpiarBusqueda,
                            onBuscarChange = actualizarBusqueda,
                            placeholder = placeholderBusqueda,
                            idCampo = idCampoBusqueda
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f))
                } else if (distintas.size > 8) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FiltroLetraSelector(
                            texto = "Todas",
                            seleccionado = letraSeleccionada == null,
                            onClick = { letraSeleccionada = null }
                        )
                        letras.forEach { letra ->
                            FiltroLetraSelector(
                                texto = letra.toString(),
                                seleccionado = letraSeleccionada == letra,
                                onClick = { letraSeleccionada = letra }
                            )
                        }
                    }
                }

                if (mostrarCrearNuevo) {
                    Surface(
                        onClick = {
                            val valorNuevo = busquedaLimpia
                            limpiarBusqueda()
                            onSeleccionar(valorNuevo)
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = EstiloApple.acento.copy(alpha = 0.09f),
                        border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tituloCrear,
                                    color = EstiloApple.acento,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "\"$busquedaLimpia\"",
                                    color = EstiloApple.acento,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (filtradas.isEmpty()) {
                    if (!mostrarCrearNuevo) {
                        Text(
                            text = if (permitirBuscar && busquedaLimpia.isNotBlank()) {
                                "Sin coincidencias para \"$busquedaLimpia\""
                            } else {
                                mensajeVacio
                            },
                            color = EstiloApple.textoSecundario,
                            fontSize = 13.5.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        state = estadoLista,
                        modifier = Modifier.heightIn(
                            max = if (permitirBuscar || distintas.size > 8) 185.dp else 250.dp
                        )
                    ) {
                        itemsIndexed(filtradas) { indice, opcion ->
                            FilaPopoverApple(
                                texto = opcion,
                                seleccionado = opcion == seleccionada,
                                onClick = {
                                    limpiarBusqueda()
                                    onSeleccionar(opcion)
                                }
                            )
                            if (indice < filtradas.lastIndex) SeparadorPopoverApple()
                        }
                    }
                }
            }
        }
    }
}

/** Pastilla de letra para filtrar una lista larga sin abrir el teclado. */
@Composable
private fun FiltroLetraSelector(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = texto,
        color = if (seleccionado) Color.White else EstiloApple.acento,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (seleccionado) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    )
}
