package com.app.administradorfarmadon.inventario.compartido.ui.producto.secciones

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraSeccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEntradaStudio
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorCatalogoPopoverPadreApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.FocosCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.TextoConCursorParpadeante
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.IdentificacionProductoUi

/**
 * Sección 01 compartida: identificación y presentación.
 *
 * Es la misma pieza para Crear Producto y Editar Producto. La única diferencia
 * permitida es la ayuda inteligente del nombre: si [IdentificacionProductoUi.ayudaIa]
 * es null, la sección simplemente no dibuja ese control. El layout, los textos,
 * los espacios y la categoría son idénticos en ambas pantallas.
 *
 * @param ui Datos ya resueltos por el adaptador de cada pantalla.
 * @param focos Referencias para llevar el campo activo a la vista.
 * @param campoActivo Campo que está recibiendo el teclado.
 * @param onCambiarCampoActivo Aviso al tocar un campo.
 * @param onCategoriaChange Aviso con la categoría elegida o creada.
 * @param busquedaCategoria Texto de búsqueda del selector de categoría.
 * @param onBusquedaCategoriaChange Aviso cuando cambia esa búsqueda.
 * @param onEjecutarAnalisisIa Acción de la ayuda; null si la pantalla no la ofrece.
 * @param selectorAbiertoId Selector que está abierto, si hay alguno.
 * @param onCambiarSelectorAbierto Aviso al abrir o cerrar un selector.
 * @param onCerrarSelectorSiEs Aviso para cerrar solo el selector indicado.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SeccionIdentificacionProductoApple(
    ui: IdentificacionProductoUi,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onCategoriaChange: (String) -> Unit,
    busquedaCategoria: String = "",
    onBusquedaCategoriaChange: (String) -> Unit = {},
    onEjecutarAnalisisIa: (() -> Unit)? = null,
    selectorAbiertoId: String? = null,
    onCambiarSelectorAbierto: (String?) -> Unit = {},
    onCerrarSelectorSiEs: (String) -> Unit = {},
    onLimpiarNombre: (() -> Unit)? = null,
    mostrarPopoverFlotante: Boolean = true,
    usarSelectorInline: Boolean = false,
    apilarEnVertical: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(focos.nombreVista),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CabeceraSeccionApple(
            numero = "01",
            titulo = "Identificación",
            etiqueta = "Campos obligatorios *",
            etiquetaComoTexto = true,
            etiquetaColor = FDColors.TextSecondary
        )

        @Composable
        fun CampoNombre(mod: Modifier) {
            CampoEntradaStudio(
                label = "Nombre Comercial en Catálogo *",
                subLabel = null,
                activo = campoActivo == CampoActivoCrearProducto.NOMBRE,
                error = ui.errorNombre,
                onClick = { onCambiarCampoActivo(CampoActivoCrearProducto.NOMBRE) },
                modifier = mod
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextoConCursorParpadeante(
                        texto = ui.nombre,
                        placeholder = ui.placeholderNombre,
                        activo = campoActivo == CampoActivoCrearProducto.NOMBRE,
                        onLimpiarTodo = onLimpiarNombre,
                        modifier = Modifier.weight(1f)
                    )
                    val ayuda = ui.ayudaIa
                    if (ayuda != null) {
                        when {
                            ayuda.clasificando -> {
                                CircularProgressIndicator(
                                    color = EstiloApple.acento,
                                    strokeWidth = 1.5.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            ayuda.puedeEjecutar && onEjecutarAnalisisIa != null -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EstiloApple.acento,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onEjecutarAnalisisIa() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = "Completar con IA",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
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
        fun CampoCategoria(mod: Modifier) {
            Column(
                modifier = mod.bringIntoViewRequester(focos.categoria),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectorCatalogoPopoverPadreApple(
                    label = "Categoría Oficial *",
                    subLabel = null,
                    valor = ui.categoriaNombre,
                    placeholder = "Seleccionar categoría",
                    titulo = "Categoría",
                    items = ui.categoriasDisponibles,
                    onSeleccionar = { cat ->
                        onCategoriaChange(cat)
                        onCambiarSelectorAbierto(null)
                    },
                    error = ui.errorCategoria,
                    permiteCrear = true,
                    textoCrear = "+ Crear nueva categoría",
                    onCrear = { cat ->
                        onCategoriaChange(cat)
                        onCambiarSelectorAbierto(null)
                    },
                    activo = if (usarSelectorInline) selectorAbiertoId == "categoria"
                    else campoActivo == CampoActivoCrearProducto.CATEGORIA,
                    busquedaExterna = busquedaCategoria,
                    onBusquedaExternaChange = onBusquedaCategoriaChange,
                    onClickCampo = {
                        if (usarSelectorInline) {
                            onCambiarSelectorAbierto(
                                if (selectorAbiertoId == "categoria") null else "categoria"
                            )
                        } else {
                            onCambiarCampoActivo(CampoActivoCrearProducto.CATEGORIA)
                        }
                    },
                    abiertoExterno = selectorAbiertoId == "categoria",
                    onAbrirChange = { nuevo ->
                        if (nuevo) onCambiarSelectorAbierto("categoria")
                        else onCerrarSelectorSiEs("categoria")
                    },
                    mostrarPopoverFlotante = if (usarSelectorInline) true else mostrarPopoverFlotante,
                    onLimpiar = { onCategoriaChange("") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (apilarEnVertical) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CampoNombre(Modifier.fillMaxWidth())
                CampoCategoria(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CampoNombre(Modifier.weight(1f))
                CampoCategoria(Modifier.weight(1f))
            }
        }

        // Aviso discreto si la ayuda no pudo completar el autocompletado (R19).
        // Se borra solo en cuanto la persona sigue escribiendo el nombre.
        ui.mensajeErrorAyudaIa?.let { mensaje ->
            Text(
                text = mensaje,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}
