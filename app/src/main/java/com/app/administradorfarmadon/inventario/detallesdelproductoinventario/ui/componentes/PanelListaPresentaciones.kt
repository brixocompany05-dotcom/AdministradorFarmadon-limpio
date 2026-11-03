package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupoTarjeta
import com.app.administradorfarmadon.inventario.compartido.ui.apple.obtenerIconoEmpaque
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
 * @param empaquesDisponibles Catálogo de envases compatibles.
 * @param unidadesDisponibles Catálogo de unidades compatibles.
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
    empaquesDisponibles: List<String>,
    unidadesDisponibles: List<String>,
    onAgregarPresentacion: (PresentacionProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── CABECERA DEL GRUPO ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TituloGrupoTarjeta("Formatos de venta")
                InsigniaCapsula(
                    texto = presentaciones.size.toString(),
                    color = EstiloApple.acento
                )
                Spacer(modifier = Modifier.weight(1f))
                if (costoUnitarioBase > 0.0) {
                    Text(
                        text = "Costo ref. ${MonedaHelper.formatearSimple(costoUnitarioBase)}",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            LineaFina()

            // ── LISTA DE FORMATOS ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                presentaciones.forEachIndexed { index, pres ->
                    val erroresFila = validacion.erroresPorId[pres.presentacionId] ?: emptyList()

                    FilaFormatoVenta(
                        pres = pres,
                        index = index,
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
                        LineaFina()
                    }
                }
            }

            // ── ACCIÓN PARA AÑADIR ──
            if (isPrivileged) {
                LineaFina()
                val esSellado = !product.permiteFraccionar
                if (esSellado) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Producto sellado de fábrica",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Solo se dispensa en su empaque original: no admite fraccionamiento.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                } else {
                    Box(modifier = Modifier.padding(14.dp)) {
                        BotonPastilla(
                            texto = "Añadir presentación",
                            onClick = {
                                val sugerenciaEmpaque = empaquesDisponibles.firstOrNull { it != empaqueBase } ?: "Fracción"
                                val sugerenciaUnidad = unidadesDisponibles.firstOrNull() ?: unitMaster
                                onAgregarPresentacion(
                                    PresentacionProducto(
                                        presentacionId = UUID.randomUUID().toString(),
                                        nombre = "",
                                        empaque = sugerenciaEmpaque,
                                        cantidad = 1.0,
                                        unidadMedida = sugerenciaUnidad,
                                        precioventa = 0.0
                                    )
                                )
                            },
                            icono = Icons.Default.Add,
                            destacado = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Fila de un formato de venta dentro de la lista agrupada.
 *
 * Muestra, de izquierda a derecha: el visto bueno de iOS (activo o no), el
 * nombre comercial, el tipo de formato, su contenido y el precio con su
 * margen. Si la fila tiene un error de validación, se dice con palabras y en
 * rojo, no solo con un color.
 *
 * @param pres Presentación a representar.
 * @param index Posición de la fila.
 * @param esActivo true si está abierta en el editor derecho.
 * @param cantMaster Cantidad del envase maestro.
 * @param empaqueBase Nombre del envase base.
 * @param unitMaster Unidad base del producto.
 * @param costoUnitarioBase Costo unitario de compra.
 * @param limiteContenido Límite del contenido.
 * @param productNombre Nombre del producto para resolver etiquetas por defecto.
 * @param errores Errores de validación sobre esta fila.
 * @param onClick Acción ejecutada al pulsar la fila.
 * @param modifier Modificador de Compose para personalización.
 */
@Composable
private fun FilaFormatoVenta(
    pres: PresentacionProducto,
    index: Int,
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
        precioVenta = pres.precioventa
    )
    val precio = pres.precioventa
    val costo = rentabilidad.costoProporcional
    val ganancia = rentabilidad.ganancia
    val margen = rentabilidad.margenPorcentual
    val esEnvaseCompleto = index == 0 || (pres.cantidad >= cantMaster && cantMaster > 1.0)
    val errorBloqueante = errores.firstOrNull { it.esBloqueante }

    val nombreLimpio = if (pres.nombre.isNotBlank() && !pres.nombre.equals(productNombre, ignoreCase = true)) {
        pres.nombre
    } else {
        if (pres.cantidad > 1 && pres.empaque.isNotBlank()) {
            "${pres.empaque} x ${formatearCantidadPresentacion(pres.cantidad)}"
        } else {
            pres.empaque.ifBlank { if (index == 0) "$empaqueBase Principal" else "Presentación #${index + 1}" }
        }
    }

    val tipoFormato = when {
        esEnvaseCompleto -> "ENVASE ORIGINAL"
        pres.cantidad == 1.0 -> "UNIDAD"
        else -> "FRACCIÓN ×${formatearCantidadPresentacion(pres.cantidad)}"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (esActivo) EstiloApple.acento.copy(alpha = 0.06f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Visto bueno de iOS: marca la fila abierta.
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        if (esActivo) EstiloApple.acento else EstiloApple.fondoPista,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (esActivo) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            val iconoEmp = obtenerIconoEmpaque(pres.empaque.ifBlank { empaqueBase })
            Text(
                text = "$iconoEmp  $nombreLimpio",
                style = EstiloApple.cuerpo.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = if (esActivo) EstiloApple.acento else FDColors.TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = if (precio > 0) {
                    MonedaHelper.formatearSimple(MonedaHelper.redondearMoneda(precio))
                } else "Sin precio",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (precio > 0) FDColors.TextPrimary else FDColors.TextTertiary
                ),
                maxLines = 1
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InsigniaCapsula(
                texto = tipoFormato,
                color = if (esEnvaseCompleto) EstiloApple.acento else FDColors.TextSecondary
            )
            Text(
                text = "${formatearCantidadPresentacion(pres.cantidad)} ${pres.unidadMedida.ifBlank { unitMaster }} · ${pres.empaque.ifBlank { empaqueBase }}",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (precio > 0 && costo > 0.0001) {
                Text(
                    text = "${String.format(Locale.US, "%.1f", margen)}% mrg",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (ganancia < 0) EstiloApple.rojo else EstiloApple.verde
                    ),
                    maxLines = 1
                )
            }
        }

        if (errores.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = if (errorBloqueante != null) EstiloApple.rojo else EstiloApple.ambar,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = errores.first().mensaje,
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (errorBloqueante != null) EstiloApple.rojo else EstiloApple.ambar
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
