package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrecioCompartido
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import java.util.Locale
import java.util.UUID

/**
 * Panel izquierdo: lista de formatos de venta (presentaciones) del producto.
 *
 * Es una lista agrupada de iOS: una sola tarjeta blanca con las filas
 * separadas por líneas de pelo. La fila activa se marca con el visto bueno
 * azul (como elegir una opción en Ajustes) y su nombre pasa a azul.
 *
 * @param presentaciones Lista de presentaciones configuradas.
 * @param selectedIndex Índice de la presentación actualmente abierta en el editor derecho.
 * @param onSelectIndex Callback para cambiar de presentación activa.
 * @param costoUnitarioBase Costo unitario base del producto.
 * @param limiteContenido Límite del contenido maestro.
 * @param cantMaster Cantidad física contenida en el envase maestro.
 * @param empaqueBase Nombre del envase base.
 * @param unitMaster Unidad de medida base.
 * @param product Ficha del producto.
 * @param validacion Resultado de la validación comercial.
 * @param isPrivileged Indica si el usuario puede añadir o editar presentaciones.
 * @param puedeAgregarPresentacion false mientras una presentación nueva esté a medio crear.
 * @param onAgregarPresentacion Callback para añadir una nueva presentación.
 * @param modifier Modificador de Compose para el contenedor.
 */
@Composable
internal fun PanelListaPresentaciones(
    presentaciones: List<PresentacionProducto>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    costoUnitarioBase: Double,
    limiteContenido: Double,
    cantMaster: Double,
    empaqueBase: String,
    unitMaster: String,
    product: MoldeProductos,
    validacion: PreciosYFraccionamientoValidator.ResultadoValidacion,
    isPrivileged: Boolean,
    puedeAgregarPresentacion: Boolean,
    onAgregarPresentacion: () -> Unit,
    puedeCrearPresentacionEnProducto: Boolean = true,
    modifier: Modifier = Modifier
) {
    val esSellado = !product.permiteFraccionar
    val textoBotonAgregar = "Nueva"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cómo se vende",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.textoTitulo
                )
                val conteoTxt = if (presentaciones.size == 1) "1 presentación" else "${presentaciones.size} presentaciones"
                Text(
                    text = conteoTxt,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoSecundario
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                presentaciones.forEachIndexed { index, pres ->
                    val erroresFila = validacion.erroresPorId[pres.presentacionId] ?: emptyList()
                    val esBaseFila = if (product.presentacionPrincipalId.isNotBlank()) {
                        pres.presentacionId == product.presentacionPrincipalId
                    } else {
                        index == 0
                    }
                    FilaFormatoVenta(
                        pres = pres,
                        index = index,
                        esBaseFila = esBaseFila,
                        esActivo = index == selectedIndex,
                        cantMaster = cantMaster,
                        empaqueBase = empaqueBase,
                        unitMaster = unitMaster,
                        costoUnitarioBase = costoUnitarioBase,
                        limiteContenido = limiteContenido,
                        productNombre = product.nombre,
                        errores = erroresFila,
                        onClick = { onSelectIndex(index) }
                    )
                    if (index < presentaciones.lastIndex) {
                        androidx.compose.material3.HorizontalDivider(
                            color = EstiloApple.bordeTarjeta,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }

            if (isPrivileged && puedeCrearPresentacionEnProducto && puedeAgregarPresentacion) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.acento.copy(alpha = 0.11f))
                        .clickable { onAgregarPresentacion() }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Agregar presentación",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento
                    )
                }
            }
        }
    }
}

/**
 * Fila de un formato de venta dentro de la lista agrupada.
 *
 * Muestra, de izquierda a derecha: el nombre comercial, el tipo de formato,
 * su contenido y el precio con su margen. Si la fila tiene un error de
 * validación, se dice con palabras y en rojo, no solo con un color.
 */
@Composable
private fun FilaFormatoVenta(
    pres: PresentacionProducto,
    index: Int,
    esBaseFila: Boolean,
    esActivo: Boolean,
    cantMaster: Double,
    empaqueBase: String,
    unitMaster: String,
    costoUnitarioBase: Double,
    limiteContenido: Double,
    productNombre: String,
    errores: List<PreciosYFraccionamientoValidator.ErrorFila>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rentabilidad = PreciosYFraccionamientoValidator.calcularRentabilidad(
        costoBaseUnitario = costoUnitarioBase,
        limiteContenidoMaestro = limiteContenido,
        cantidad = pres.cantidad,
        precioVenta = pres.precioventa,
        unidadCantidad = pres.unidadMedida,
        unidadMaestra = unitMaster
    )
    val precio = pres.precioventa
    val costo = rentabilidad.costoProporcional
    val ganancia = rentabilidad.ganancia
    val margen = rentabilidad.margenPorcentual
    val incompleta = pres.cantidad <= 0.0 ||
        pres.empaque.isBlank() ||
        pres.unidadMedida.isBlank()
    val sinEmpezar = pres.nombre.isBlank() &&
        pres.empaque.isBlank() &&
        pres.cantidad <= 0.0 &&
        pres.unidadMedida.isBlank() &&
        pres.precioventa <= 0.0
    val errorBloqueante = errores.firstOrNull { it.esBloqueante }
    val errorMostrado = errorBloqueante ?: errores.firstOrNull()

    val nombreLimpio = if (pres.nombre.isNotBlank() && !pres.nombre.equals(productNombre, ignoreCase = true)) {
        pres.nombre
    } else {
        if (pres.cantidad > 1 && pres.empaque.isNotBlank()) {
            "${pres.empaque} x ${formatearCantidadPresentacion(pres.cantidad)}"
        } else {
            pres.empaque.ifBlank { if (index == 0) "$empaqueBase principal" else "Presentación #${index + 1}" }
        }
    }

    val esBase = esBaseFila
    val colorMargen = when {
        ganancia < 0 -> EstiloApple.rojo
        ganancia >= 0 && margen <= 0.01 -> EstiloApple.textoSecundario
        else -> EstiloApple.verde
    }
    val fraccionBarra = if (!pres.esSoloConteo && precio > 0 && costo > 0.0001) {
        (margen / 100.0).toFloat().coerceIn(0.08f, 1f)
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (esActivo) EstiloApple.fondoPista.copy(alpha = 0.7f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(
                        when {
                            errorBloqueante != null -> EstiloApple.rojo
                            esActivo -> EstiloApple.acento
                            else -> EstiloApple.bordeTarjeta
                        }
                    )
            )
            // Nombre + etiquetas sutiles + subtítulo corto
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = nombreLimpio,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (esBase && !incompleta) {
                        Text(
                            text = "Principal",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.textoSecundario
                        )
                    }
                }

                val subtituloTexto = when {
                    incompleta -> "Completa envase, cantidad y unidad"
                    costo > 0.0001 && precio > 0.0 -> {
                        val prefijo = if (margen > 0.01) "+" else ""
                        "${formatearCantidadPresentacion(pres.cantidad)} ${pres.unidadMedida.ifBlank { unitMaster }} · $prefijo${String.format(Locale.US, "%.1f", margen)}%"
                    }
                    else -> "${formatearCantidadPresentacion(pres.cantidad)} ${pres.unidadMedida.ifBlank { unitMaster }}"
                }
                Text(
                    text = subtituloTexto,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Derecha: precio limpio sin caja gris
            Text(
                text = when {
                    precio > 0 -> MonedaHelper.formatearSimple(MonedaHelper.redondearMoneda(precio))
                    else -> "Sin precio"
                },
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = if (precio > 0) FontWeight.SemiBold else FontWeight.Normal,
                    fontFeatureSettings = "tnum"
                ),
                color = if (precio > 0) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                maxLines = 1
            )
        }
    }
}
