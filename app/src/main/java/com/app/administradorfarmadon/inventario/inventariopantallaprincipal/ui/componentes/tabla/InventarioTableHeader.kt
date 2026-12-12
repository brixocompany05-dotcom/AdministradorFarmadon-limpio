package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioSortColumn
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioSortDirection
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.SaaSBackground

/**
 * Encabezado de la tabla de inventario: PRODUCTO | STOCK | MÍN. | VENCE
 *
 * Con tipografía pura de iOS: etiquetas en mayúsculas grises y chevron de texto en la
 * columna por la que se está ordenando (Cero íconos pesados de Material).
 */
@Composable
fun InventarioTableHeader(
    cols: InventoryColumns,
    s: MedidaAdaptativa,
    onToggleSort: (InventarioSortColumn) -> Unit,
    modifier: Modifier = Modifier,
    columnaOrden: InventarioSortColumn? = null,
    direccionOrden: InventarioSortDirection? = null
) {
    val horizontalPad = 24.dp

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoTarjeta)
                .padding(horizontal = horizontalPad, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EncabezadoColumna(
                titulo = "Producto",
                modifier = Modifier
                    .weight(1f)
                    .clickable { onToggleSort(InventarioSortColumn.PRODUCTO) },
                esColumnaOrden = columnaOrden == InventarioSortColumn.PRODUCTO,
                direccion = direccionOrden
            )
            if (cols.mostrarCodigo) {
                ColumnaFija(titulo = "Código", ancho = cols.codigo)
            }
            if (cols.mostrarPrecio) {
                ColumnaFija(titulo = "Precio", ancho = cols.precio)
            }
            ColumnaFija(titulo = "Stock", ancho = cols.stock)
            if (cols.mostrarMinimo) {
                Box(
                    modifier = Modifier.width(cols.min),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Mínimo",
                        style = EstiloApple.tituloColumna,
                        maxLines = 1
                    )
                }
            }
            if (cols.mostrarVence) {
                EncabezadoColumna(
                    titulo = "Vence",
                    modifier = Modifier
                        .width(cols.vence)
                        .clickable { onToggleSort(InventarioSortColumn.VENCE) },
                    esColumnaOrden = columnaOrden == InventarioSortColumn.VENCE,
                    direccion = direccionOrden,
                    centrado = true
                )
            }
        }
        HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)
    }
}

/**
 * Etiqueta de columna de la tabla, con el chevron de texto cuando es la que
 * está ordenando.
 *
 * @param titulo Texto de la columna.
 * @param modifier Modificador del contenedor.
 * @param esColumnaOrden true si es la columna por la que se ordena.
 * @param direccion Sentido del orden vigente.
 * @param centrado true si el texto va centrado.
 */
@Composable
private fun EncabezadoColumna(
    titulo: String,
    modifier: Modifier = Modifier,
    esColumnaOrden: Boolean = false,
    direccion: InventarioSortDirection? = null,
    centrado: Boolean = false
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centrado) Arrangement.Center else Arrangement.Start
    ) {
        Text(
            text = titulo,
            style = EstiloApple.tituloColumna,
            maxLines = 1
        )
        if (esColumnaOrden && !titulo.equals("Producto", ignoreCase = true)) {
            Text(
                text = if (direccion == InventarioSortDirection.DESC) " ↓" else " ↑",
                style = EstiloApple.tituloColumna.copy(
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.acento
                ),
                modifier = Modifier.padding(start = 2.dp)
            )
        }
    }
}

/**
 * Etiqueta de columna de ancho fijo (sin orden).
 *
 * @param titulo Texto de la columna.
 * @param ancho Ancho fijo de la columna.
 */
@Composable
private fun ColumnaFija(titulo: String, ancho: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier.width(ancho),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = titulo,
            style = EstiloApple.tituloColumna,
            maxLines = 1
        )
    }
}
