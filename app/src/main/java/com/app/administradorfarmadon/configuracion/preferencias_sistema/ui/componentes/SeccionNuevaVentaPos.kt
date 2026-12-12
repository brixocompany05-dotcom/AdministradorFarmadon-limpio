package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.outlined.DensitySmall
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo

/**
 * Sección de preferencias del módulo Nueva Venta (POS).
 *
 * Agrupa en UNA tarjeta las preferencias personales del mostrador, para que
 * la persona que cobra no tenga que buscar entre páginas de otros módulos.
 * Cada interruptor se aplica y guarda al instante (R29: lo que varía entre
 * personas vive editable, no impuesto).
 */
@Composable
fun SeccionNuevaVentaPos(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        TituloGrupo("Nueva Venta")

        TarjetaGrupo {
            FilaInterruptorPreferencia(
                titulo = "Pulso del día",
                descripcion = "Ventas y neto de hoy en Nueva Venta. Al tocar la franja te lleva a Ventas del Día.",
                icono = Icons.Outlined.Storefront,
                colorIcono = EstiloApple.textoSecundario,
                checked = UxPrefs.pulsoDiaPos,
                onCheckedChange = { UxPrefs.pulsoDiaPos = it }
            )
            SeparadorDeFila()
            FilaInterruptorPreferencia(
                titulo = "Sonidos del POS",
                descripcion = "Avisos sonoros al confirmar ventas y al alertar en el mostrador.",
                icono = Icons.AutoMirrored.Filled.VolumeUp,
                colorIcono = EstiloApple.textoSecundario,
                checked = UxPrefs.sonidosOperacion,
                onCheckedChange = { UxPrefs.sonidosOperacion = it }
            )
            SeparadorDeFila()
            FilaInterruptorPreferencia(
                titulo = "Vista compacta del carrito",
                descripcion = "Filas más apretadas y texto más chico para ver más productos sin scroll en ritmo alto. Los botones siguen siendo táctiles.",
                icono = Icons.Outlined.DensitySmall,
                colorIcono = EstiloApple.textoSecundario,
                checked = UxPrefs.vistaCompactaCarrito,
                onCheckedChange = { UxPrefs.vistaCompactaCarrito = it }
            )
            SeparadorDeFila()
            FilaInterruptorPreferencia(
                titulo = "Existencias en el buscador",
                descripcion = "Muestra el stock disponible en cada fila de la búsqueda y del carrito.",
                icono = Icons.Outlined.Inventory2,
                colorIcono = EstiloApple.textoSecundario,
                checked = UxPrefs.mostrarStockBuscador,
                onCheckedChange = { UxPrefs.mostrarStockBuscador = it }
            )
            SeparadorDeFila()
            FilaInterruptorPreferencia(
                titulo = "Enfocar buscador al abrir",
                descripcion = "Al entrar a Nueva Venta el buscador queda listo para escribir o escanear, sin tocar nada.",
                icono = Icons.Outlined.Search,
                colorIcono = EstiloApple.textoSecundario,
                checked = UxPrefs.focoAlBuscadorPos,
                onCheckedChange = { UxPrefs.focoAlBuscadorPos = it }
            )
            SeparadorDeFila()
            FilaInterruptorPreferencia(
                titulo = "Mantener resultados tras agregar",
                descripcion = "Al sumar un producto del buscador, la lista no se cierra: ideal para atender a quien pide varios productos a la vez.",
                icono = Icons.AutoMirrored.Outlined.List,
                colorIcono = EstiloApple.textoSecundario,
                checked = UxPrefs.mantenerResultadosTrasAgregar,
                onCheckedChange = { UxPrefs.mantenerResultadosTrasAgregar = it }
            )
        }
    }
}

/**
 * Pelo de separación entre filas (inset alineado al borde del texto, como
 * las listas agrupadas de iOS): da estructura sin añadir ruido visual.
 */
@Composable
private fun SeparadorDeFila() {
    HorizontalDivider(
        color = EstiloApple.bordeTarjeta.copy(alpha = 0.7f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = 58.dp)
    )
}
