package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoCatalogoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EsqueletoListaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoBusquedaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PopoverApple
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadPrincipioActivo
import kotlinx.coroutines.delay

/**
 * Selector Apple del catálogo global de principios activos.
 *
 * Busca en el catálogo compartido, elige un nombre canónico y, si no existe,
 * ofrece crearlo para alimentar el catálogo de todas las farmacias. No es un
 * campo de texto libre: el nombre que se elige es el que queda guardado.
 *
 * No tiene teclado propio: en Farmadon hay una sola tecla, la del panel
 * derecho. Lo que la persona escribe ahí llega aquí como [busqueda] y filtra
 * la lista; este popover solo la presenta.
 *
 * @param abierto true si el popover se está mostrando.
 * @param onCerrar Aviso al cerrarlo.
 * @param estado Estado del catálogo global (cargando, disponible o sin acceso).
 * @param seleccionado Nombre actualmente elegido en la ficha.
 * @param onSeleccionar Aviso con el nombre canónico elegido.
 * @param onCrear Aviso para crear un nombre nuevo en el catálogo.
 * @param busqueda Texto que la persona escribe en el teclado de la pantalla.
 * @param onLimpiarBusqueda Aviso para vaciar la búsqueda.
 * @param onBuscarChange Aviso con el texto nuevo cuando esta pantalla puede
 *        escribirlo; null cuando el buscador lo maneja el panel derecho.
 * @param creando true mientras se alimenta el catálogo global.
 * @param error Causa real si el alta global falló.
 * @param modifier Modificador del popover.
 */
@Composable
fun SelectorPrincipioActivoPopoverApple(
    abierto: Boolean,
    onCerrar: () -> Unit,
    estado: EstadoCatalogo<PrincipioActivoGlobal>,
    seleccionado: String = "",
    principiosSeleccionados: Set<String> = emptySet(),
    onSeleccionar: (PrincipioActivoGlobal) -> Unit,
    onCrear: (String, Boolean) -> Unit,
    busqueda: String,
    onLimpiarBusqueda: () -> Unit,
    onBuscarChange: ((String) -> Unit)? = null,
    creando: Boolean,
    error: String?,
    mostrarPopoverFlotante: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!abierto || !mostrarPopoverFlotante) return

    // Al terminar de crear exitosamente en el catálogo global, cierra el popover y limpia la búsqueda
    var estabaCreando by remember { mutableStateOf(false) }
    LaunchedEffect(creando, error) {
        if (estabaCreando && !creando && error == null) {
            onLimpiarBusqueda()
            onCerrar()
        }
        estabaCreando = creando
    }

    val limpia = busqueda.trim()
    val items = (estado as? EstadoCatalogo.Disponible)?.items.orEmpty()
    val resolucion = remember(limpia, items) { IdentidadPrincipioActivo.resolver(limpia, items) }
    val candidatoExistente: PrincipioActivoGlobal? = (resolucion as? IdentidadPrincipioActivo.Resolucion.Existente)?.principio
    val canonico = when (resolucion) {
        is IdentidadPrincipioActivo.Resolucion.Nuevo -> resolucion.canonico
        is IdentidadPrincipioActivo.Resolucion.Similar -> resolucion.canonico
        is IdentidadPrincipioActivo.Resolucion.Existente -> IdentidadPrincipioActivo.canonizar(resolucion.principio.nombre)
        else -> null
    }
    val filtrados: List<PrincipioActivoGlobal> = if (limpia.isBlank()) {
        items
    } else {
        val claveFiltro = canonico?.clave ?: IdentidadPrincipioActivo.canonizar(limpia).clave
        val base = items.filter {
            it.id == candidatoExistente?.id ||
                it.nombre.contains(limpia, ignoreCase = true) ||
                (claveFiltro.isNotBlank() && (it.nombreNormalizado.contains(claveFiltro) || claveFiltro.contains(it.nombreNormalizado)))
        }
        if (candidatoExistente != null) {
            listOf(candidatoExistente) + base.filter { it.id != candidatoExistente.id }
        } else {
            base
        }
    }
    val cargando = estado.muestraEsqueleto()
    val sinAcceso = estado as? EstadoCatalogo.SinAcceso

    // 🍎 Cero shimmer infinito: el esqueleto solo aparece como animación transitoria para
    // obtener datos (máximo 1.8 segundos). Si la persona ya escribe o la red tarda, el
    // esqueleto se apaga para que jamás se quede infinito bloqueando la pantalla.
    var cargandoTransitorio by remember(abierto, cargando) { mutableStateOf(cargando) }
    LaunchedEffect(abierto, cargando) {
        if (abierto && cargando) {
            delay(1800)
            cargandoTransitorio = false
        }
    }
    val debeMostrarEsqueleto = cargandoTransitorio && limpia.isBlank()

    PopoverApple(
        abierto = abierto,
        onCerrar = onCerrar,
        ancho = 360.dp,
        desplazamientoY = 8.dp,
        dismissOnClickOutside = true,
        focusable = true,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Buscador integrado para pantallas donde no hay panel derecho (ej. Edición de Producto)
            if (onBuscarChange != null) {
                EstadoBusquedaPopoverApple(
                    busqueda = busqueda,
                    onLimpiar = onLimpiarBusqueda,
                    onBuscarChange = onBuscarChange
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "PRINCIPIOS ACTIVOS",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                    )
                    if (limpia.isNotEmpty()) {
                        Text(
                            text = "Filtro: \"$limpia\"",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = EstiloApple.acento),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when {
                sinAcceso != null -> AvisoCatalogoApple(
                    texto = sinAcceso.mensaje,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )

                debeMostrarEsqueleto -> EsqueletoListaApple(
                    filas = 4,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )

                else -> {
                    // Manejo completo de IdentidadPrincipioActivo.Resolucion
                    when (resolucion) {
                        is IdentidadPrincipioActivo.Resolucion.Invalido -> {
                            Text(
                                text = resolucion.mensaje,
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }

                        is IdentidadPrincipioActivo.Resolucion.Similar -> {
                            Text(
                                text = "Ya existe \"${resolucion.candidato.nombre}\". ¿Es el mismo principio?",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.ambar,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                            BotonPastilla(
                                texto = "Usar \"${resolucion.candidato.nombre}\"",
                                onClick = {
                                    onSeleccionar(resolucion.candidato)
                                    onLimpiarBusqueda()
                                    onCerrar()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp)
                            )
                            BotonPastilla(
                                texto = "Es distinto, crear \"${resolucion.canonico.nombre}\"",
                                onClick = { onCrear(limpia, true) },
                                habilitado = !creando,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp)
                            )
                        }

                        is IdentidadPrincipioActivo.Resolucion.Nuevo -> {
                            if (limpia.isNotBlank()) {
                                val componentes = resolucion.canonico.componentes
                                val texto = if (componentes.size > 1) {
                                    "Crear ${componentes.size} principios: ${componentes.joinToString(" + ")}"
                                } else {
                                    "Crear \"${resolucion.canonico.nombre}\" en el catálogo"
                                }
                                BotonPastilla(
                                    texto = texto,
                                    onClick = { onCrear(limpia, false) },
                                    principal = true,
                                    habilitado = !creando,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                )
                            }
                        }

                        is IdentidadPrincipioActivo.Resolucion.Existente -> Unit
                    }

                    if (creando) {
                        Text(
                            text = "Creando en el catálogo global…",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }

                    if (error != null) {
                        Text(
                            text = error,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.Error,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        filtrados.forEach { item ->
                            val elegido = item.nombre.equals(seleccionado, ignoreCase = true) ||
                                principiosSeleccionados.any { it.equals(item.nombre, ignoreCase = true) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSeleccionar(item)
                                        onLimpiarBusqueda()
                                        onCerrar()
                                    }
                                    .background(
                                        if (elegido) EstiloApple.acento.copy(alpha = 0.07f) else Color.Transparent
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = item.nombre,
                                    style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                                    color = if (elegido) EstiloApple.acento else FDColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (elegido) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = EstiloApple.acento,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        if (filtrados.isEmpty() && limpia.isBlank()) {
                            Text(
                                text = "Todavía no hay principios activos. Escribe uno para crearlo.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = FDColors.TextTertiary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
