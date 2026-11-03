package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo

/**
 * 🧩 COMPONENTE PADRE DE CATEGORÍA APPLE (SSOT - R25)
 *
 * Popover moderno, limpio y profesional sin iconos Android genéricos.
 * Muestra los valores reales del catálogo y permite crear al vuelo una
 * categoría nueva.
 *
 * No tiene teclado propio: en Farmadon hay una sola tecla, la del panel
 * derecho. Lo que la persona escribe ahí llega aquí como [busqueda] y filtra
 * la lista; este popover solo la presenta.
 *
 * @param abierto true si el popover se está mostrando.
 * @param onCerrar Aviso al cerrarlo.
 * @param categoriaSeleccionada Categoría elegida hoy en la ficha.
 * @param estado Estado del catálogo de categorías.
 * @param onSeleccionar Aviso con la categoría elegida.
 * @param busqueda Texto que la persona escribe en el teclado de la pantalla.
 * @param onLimpiarBusqueda Aviso para vaciar la búsqueda.
 * @param onBuscarChange Aviso con el texto nuevo cuando esta pantalla puede
 *        escribirlo; null cuando el buscador lo maneja el panel derecho.
 * @param modifier Modificador del popover.
 * @param ancho Ancho del popover.
 * @param desplazamientoY Separación respecto a la fila que lo abre.
 */
@Composable
fun SelectorCategoriaPopoverApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    categoriaSeleccionada: String,
    estado: EstadoCatalogo<CategoriaProducto>,
    onSeleccionar: (String) -> Unit,
    busqueda: String,
    onLimpiarBusqueda: () -> Unit,
    onBuscarChange: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    ancho: Dp = 360.dp,
    desplazamientoY: Dp = 48.dp
) {
    if (!abierto) return

    val busquedaLimpia = busqueda.trim()
    val categorias = (estado as? EstadoCatalogo.Disponible)?.items.orEmpty()
    val cargando = estado.muestraEsqueleto()
    val sinAcceso = estado as? EstadoCatalogo.SinAcceso
    val actualizando = (estado as? EstadoCatalogo.Disponible)
        ?.let { it.sincronizando && it.items.isNotEmpty() } == true

    val resolucion = remember(busquedaLimpia, categorias) {
        if (busquedaLimpia.isBlank() || categorias.isEmpty()) null
        else IdentidadCategoria.resolver(busquedaLimpia, categorias)
    }

    val existeExacta = remember(busquedaLimpia, categorias, resolucion) {
        if (busquedaLimpia.isBlank()) true
        else resolucion is IdentidadCategoria.Resolucion.Existente ||
            categorias.any { it.nombre.equals(busquedaLimpia, ignoreCase = true) }
    }

    val categoriasFiltradas = remember(busquedaLimpia, categorias, resolucion) {
        if (busquedaLimpia.isBlank()) {
            categorias
        } else {
            val claveBusqueda = IdentidadCategoria.clave(busquedaLimpia)
            val exacta = (resolucion as? IdentidadCategoria.Resolucion.Existente)?.categoria
            val parecida = (resolucion as? IdentidadCategoria.Resolucion.Parecida)?.categoria
            val base = categorias.filter {
                it.nombre.contains(busquedaLimpia, ignoreCase = true) ||
                    (claveBusqueda.isNotBlank() && IdentidadCategoria.clave(it.nombre).contains(claveBusqueda)) ||
                    it.id == exacta?.id ||
                    it.id == parecida?.id
            }
            if (exacta != null) {
                listOf(exacta) + base.filter { it.id != exacta.id }
            } else {
                base
            }
        }
    }

    PopoverApple(
        abierto = abierto,
        onCerrar = onCerrar,
        ancho = ancho,
        desplazamientoY = desplazamientoY,
        alineacion = Alignment.TopStart,
        dismissOnClickOutside = true,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── 1. CABECERA: TÍTULO Y BUSCADOR INTEGRADO CON ESTILO APPLE ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Categoría",
                        style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = when {
                            cargando -> "Sincronizando…"
                            sinAcceso != null -> "Sin acceso"
                            else -> "${categoriasFiltradas.size} disponibles"
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                    )
                }

                EstadoBusquedaPopoverApple(
                    busqueda = busquedaLimpia,
                    onLimpiar = onLimpiarBusqueda,
                    onBuscarChange = onBuscarChange
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.35f))

            // ── 2. LISTA FLUIDA DE CATEGORÍAS (SIN ICONOS, TIPOGRAFÍA PURA) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                // Opción rápida para crear categoría nueva si no coincide exactamente ni canónicamente
                if (busquedaLimpia.isNotBlank() && !existeExacta) {
                    Surface(
                        onClick = {
                            onSeleccionar(busquedaLimpia)
                            onCerrar()
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = EstiloApple.acento.copy(alpha = 0.08f),
                        border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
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
                                    text = "Crear nueva categoría",
                                    style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, color = EstiloApple.acento, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "\"$busquedaLimpia\"",
                                    style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.acento),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when {
                    sinAcceso != null -> {
                        AvisoCatalogoApple(
                            texto = sinAcceso.mensaje,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    cargando -> {
                        AvisoEsperaApple(
                            cargando = true,
                            texto = "Sin conexión. La lista se actualizará sola.",
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        EsqueletoListaApple(filas = 5)
                    }

                    else -> {
                        if (actualizando) {
                            Text(
                                text = "Actualizando…",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                            )
                        }
                        if (categoriasFiltradas.isEmpty() && busquedaLimpia.isBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "No hay categorías registradas aún.",
                                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                                )
                                Text(
                                    text = "Escribe el nombre y se creará al guardar.",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.TextTertiary),
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            categoriasFiltradas.forEach { cat ->
                                val esSeleccionada = cat.nombre.equals(categoriaSeleccionada.trim(), ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSeleccionar(cat.nombre)
                                            onCerrar()
                                        }
                                        .background(if (esSeleccionada) EstiloApple.acento.copy(alpha = 0.06f) else Color.Transparent)
                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = cat.nombre,
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = if (esSeleccionada) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (esSeleccionada) EstiloApple.acento else FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (esSeleccionada) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Seleccionada",
                                            tint = EstiloApple.acento,
                                            modifier = Modifier.size(16.dp)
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
}
