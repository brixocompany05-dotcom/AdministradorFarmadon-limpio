package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BloqueTextoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DatoFilaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoDetalleApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupoTarjeta
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.ventas.compartido.ui.nombreProductoVisible
import java.util.Locale
import kotlin.math.abs

data class FilaResumenSucursalMerma(
    val sucursalNombre: String,
    val mermasConteo: Int,
    val unidadesTotal: Double,
    val perdidaTotal: Double
)

/**
 * Fila del desglose por tipo de ajuste.
 *
 * Una merma real (producto roto, dañado o vencido), una pérdida por extravío
 * y una corrección por conteo NO son lo mismo: se muestran por
 * separado para que la decisión del dueño no se base en un número mezclado.
 *
 * @param subtipo Código del tipo (MERMA, PERDIDA, ERROR_INVENTARIO, OTROS).
 * @param etiqueta Nombre humano del tipo.
 * @param conteo Cuántos registros hay de ese tipo.
 * @param unidades Unidades totales salidas de ese tipo.
 * @param costo Costo total (al costo real del lote) de ese tipo.
 */
data class FilaResumenSubtipoMerma(
    val subtipo: String,
    val etiqueta: String,
    val conteo: Int,
    val unidades: Double,
    val costo: Double
)

data class ItemMermaDetalle(
    val id: String = "",
    val numero: String = "",
    val sucursalId: String = "",
    val sucursalNombre: String = "",
    val productoNombre: String = "",
    val loteNumero: String = "",
    val fechaVencimientoLote: String = "",
    val cantidad: Double = 0.0,
    val costoTotal: Double = 0.0,
    val motivo: String = "",
    val subtipo: String = "MERMA",
    val usuarioNombre: String = "",
    val fechaLegible: String = ""
)

/**
 * Reporte de pérdidas y ajustes del producto, en lenguaje visual de iOS.
 *
 * Lectura de arriba hacia abajo:
 * 1. Titular con el periodo real y las tres cifras que importan.
 * 2. Desglose por tipo (merma, pérdida, error de conteo) y por sede.
 * 3. Detalle registro por registro: cada fila se abre con una ficha limpia
 *    que dice qué pasó, cuánto costó y quién lo hizo.
 *
 * @param periodoTexto Texto honesto con el conteo o la advertencia de parcial.
 * @param resumenSucursales Una fila por sede (vacía si no hay registros).
 * @param desgloseSubtipos Conteo, unidades y costo por tipo de ajuste.
 * @param itemsMermas Detalle por movimiento de salida.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelReporteMermas(
    periodoTexto: String = "MES ACTUAL",
    resumenSucursales: List<FilaResumenSucursalMerma> = emptyList(),
    desgloseSubtipos: List<FilaResumenSubtipoMerma> = emptyList(),
    itemsMermas: List<ItemMermaDetalle> = emptyList(),
    modifier: Modifier = Modifier
) {
    val simMoneda = try { MonedaHelper.simboloMoneda() } catch (_: Exception) { "—" }
    val totalMermas = resumenSucursales.sumOf { it.mermasConteo }
    val totalUnidades = resumenSucursales.sumOf { it.unidadesTotal }
    val totalPerdida = resumenSucursales.sumOf { it.perdidaTotal }

    var itemSeleccionado by remember { mutableStateOf<ItemMermaDetalle?>(null) }

    // Todo el reporte es una sola lista desplazable: en teléfono y tablet
    // horizontal ninguna tabla queda cortada y el detalle siempre se alcanza.
    // Columna de lectura: en tablet grande el reporte no se estira de lado a lado
    // (las cifras quedarían perdidas), se mantiene centrado como en iPad.
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1040.dp)
                .fillMaxHeight()
                .background(EstiloApple.fondoAgrupado)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item {
            CabeceraReporteMermas(
                periodoTexto = periodoTexto,
                totalMermas = totalMermas,
                totalUnidades = totalUnidades,
                totalPerdida = totalPerdida,
                simMoneda = simMoneda
            )
        }

        if (desgloseSubtipos.isNotEmpty()) {
            item { DesgloseSubtiposMermas(desgloseSubtipos, simMoneda) }
        }

        if (resumenSucursales.size > 1) {
            item { ResumenSucursalMermas(resumenSucursales, simMoneda) }
        }

        if (itemsMermas.isNotEmpty()) {
            item {
                TituloGrupoTarjeta("Detalle de registros")
            }
            items(itemsMermas, key = { it.id.ifBlank { it.numero } }) { item ->
                ItemDetalleMerma(
                    item = item,
                    simMoneda = simMoneda,
                    onClick = { itemSeleccionado = item }
                )
            }
        }
        }
    }

    itemSeleccionado?.let { item ->
        DetalleMermaPremium(
            item = item,
            simMoneda = simMoneda,
            mostrarSucursal = resumenSucursales.size > 1,
            onCerrar = { itemSeleccionado = null }
        )
    }
}

/**
 * Cabecera del reporte: titular, periodo real y las tres cifras que importan.
 *
 * @param periodoTexto Texto honesto con el conteo o la advertencia de parcial.
 * @param totalMermas Total de registros.
 * @param totalUnidades Total de unidades.
 * @param totalPerdida Costo total.
 * @param simMoneda Símbolo real de la moneda del negocio.
 */
@Composable
private fun CabeceraReporteMermas(
    periodoTexto: String,
    totalMermas: Int,
    totalUnidades: Double,
    totalPerdida: Double,
    simMoneda: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Pérdidas y ajustes",
                style = EstiloApple.tituloGrande,
                color = FDColors.TextPrimary
            )
            Text(
                text = "Bajas por merma, pérdidas por extravío y correcciones de conteo, cada una por separado.",
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
            Text(
                text = "Las mermas por devolución ya están incluidas en el costo de mercadería vendida; las de inventario son pérdida adicional.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            border = BorderStroke(0.5.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = periodoTexto,
                    style = EstiloApple.tituloGrupo
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CifraReporte(
                        titulo = "Registros",
                        valor = totalMermas.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    CifraReporte(
                        titulo = "Unidades",
                        valor = formatearUnidadesReporte(totalUnidades),
                        modifier = Modifier.weight(1f)
                    )
                    CifraReporte(
                        titulo = "Costo",
                        valor = "$simMoneda ${String.format(Locale.US, "%.2f", totalPerdida)}",
                        color = if (totalPerdida > 0.0) EstiloApple.rojo else FDColors.TextPrimary,
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        }
    }
}

/**
 * Cifra destacada del reporte.
 *
 * @param titulo Nombre de la cifra.
 * @param valor Valor mostrado.
 * @param color Color del valor.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun CifraReporte(
    titulo: String,
    valor: String,
    modifier: Modifier = Modifier,
    color: Color = FDColors.TextPrimary
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = titulo.uppercase(),
            style = EstiloApple.tituloColumna.copy(fontSize = 10.sp)
        )
        Text(
            text = valor,
            style = EstiloApple.cuerpo.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Totales por sede (registros, unidades y costo).
 *
 * @param resumenSucursales Filas por sede.
 * @param simMoneda Símbolo real de la moneda del negocio.
 */
@Composable
private fun ResumenSucursalMermas(
    resumenSucursales: List<FilaResumenSucursalMerma>,
    simMoneda: String
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Por sede",
                    style = EstiloApple.tituloGrupo
                )
            }

            LineaFina()

            if (resumenSucursales.isEmpty()) {
                Text(
                    text = "No hay registros de pérdidas, mermas o ajustes en el historial del producto.",
                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                resumenSucursales.forEachIndexed { index, fila ->
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = fila.sucursalNombre,
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Medium),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "$simMoneda ${String.format(Locale.US, "%.2f", fila.perdidaTotal)}",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                                color = if (fila.perdidaTotal > 0.0) EstiloApple.rojo else FDColors.TextPrimary,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "${fila.mermasConteo} registros · ${formatearUnidadesReporte(fila.unidadesTotal)} unidades",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                    if (index < resumenSucursales.lastIndex) {
                        LineaFina()
                    }
                }
            }
        }
    }
}

/**
 * Desglose por tipo: merma real, pérdida y corrección de conteo por separado.
 *
 * @param desgloseSubtipos Filas por subtipo.
 * @param simMoneda Símbolo real de la moneda del negocio.
 */
@Composable
private fun DesgloseSubtiposMermas(
    desgloseSubtipos: List<FilaResumenSubtipoMerma>,
    simMoneda: String
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Por tipo de ajuste",
                    style = EstiloApple.tituloGrupo
                )
            }

            LineaFina()

            desgloseSubtipos.forEachIndexed { index, fila ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(estiloSubtipoMerma(fila.subtipo).color.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = estiloSubtipoMerma(fila.subtipo).icono,
                            contentDescription = null,
                            tint = estiloSubtipoMerma(fila.subtipo).color,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = fila.etiqueta,
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Medium),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${fila.conteo} registros · ${formatearUnidadesReporte(fila.unidades)} unidades",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Text(
                        text = "$simMoneda ${String.format(Locale.US, "%.2f", fila.costo)}",
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                        color = if (fila.costo > 0.0) EstiloApple.rojo else FDColors.TextPrimary,
                        maxLines = 1
                    )
                }

                if (index < desgloseSubtipos.lastIndex) {
                    LineaFina()
                }
            }
        }
    }
}

/**
 * Fila de un registro de merma: se toca y abre la ficha del registro.
 *
 * @param item Registro real del kardex.
 * @param simMoneda Símbolo real de la moneda del negocio.
 * @param onClick Aviso al tocar la fila.
 */
@Composable
private fun ItemDetalleMerma(
    item: ItemMermaDetalle,
    simMoneda: String,
    onClick: () -> Unit
) {
    val estilo = estiloSubtipoMerma(item.subtipo)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(estilo.color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = estilo.icono,
                    contentDescription = null,
                    tint = estilo.color,
                    modifier = Modifier.size(17.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.numero} · ${estilo.etiquetaCorta}",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Lote ${item.loteNumero.ifBlank { "S/N" }} · ${formatearUnidadesReporte(item.cantidad)} und. · ${item.usuarioNombre.ifBlank { "Sistema" }}",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$simMoneda ${String.format(Locale.US, "%.2f", item.costoTotal)}",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                    color = if (item.costoTotal > 0.0) EstiloApple.rojo else FDColors.TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = item.fechaLegible,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Ficha premium del registro de merma: qué pasó, cuánto costó y quién lo hizo.
 *
 * @param item Registro real del kardex.
 * @param simMoneda Símbolo real de la moneda del negocio.
 * @param onCerrar Aviso al cerrar la ficha.
 */
@Composable
private fun DetalleMermaPremium(
    item: ItemMermaDetalle,
    simMoneda: String,
    mostrarSucursal: Boolean = false,
    onCerrar: () -> Unit
) {
    val estilo = estiloSubtipoMerma(item.subtipo)

    DialogoDetalleApple(
        icono = estilo.icono,
        colorIcono = estilo.color,
        titulo = "${item.numero} · ${estilo.etiquetaCorta}",
        subtitulo = "${item.productoNombre} · ${item.fechaLegible}",
        onCerrar = onCerrar
    ) {
        DatoFilaApple("Tipo de ajuste", etiquetaSubtipoMerma(item.subtipo), colorValor = estilo.color)
        LineaFina()
        DatoFilaApple("Cantidad", formatearUnidadesReporte(item.cantidad))
        LineaFina()
        DatoFilaApple("Costo", "$simMoneda ${String.format(Locale.US, "%.2f", item.costoTotal)}", colorValor = EstiloApple.rojo)
        LineaFina()
        DatoFilaApple("Lote", item.loteNumero.ifBlank { "Sin lote" })
        LineaFina()
        DatoFilaApple("Vencimiento del lote", item.fechaVencimientoLote.ifBlank { "—" })
        if (mostrarSucursal) {
            LineaFina()
            DatoFilaApple("Sucursal", item.sucursalNombre.ifBlank { "—" })
        }
        LineaFina()
        DatoFilaApple("Autor", item.usuarioNombre.ifBlank { "Sistema" })
        if (item.motivo.isNotBlank()) {
            LineaFina()
            BloqueTextoApple("Motivo declarado", item.motivo)
        }
    }
}

/**
 * Estilo visual de cada tipo de ajuste (icono, color y nombre corto).
 */
private data class EstiloSubtipoMerma(
    val icono: ImageVector,
    val color: Color,
    val etiquetaCorta: String
)

/**
 * Devuelve el estilo visual de un subtipo de merma.
 *
 * @param subtipo Código del subtipo.
 * @return Icono, color y etiqueta corta.
 */
private fun estiloSubtipoMerma(subtipo: String): EstiloSubtipoMerma = when (subtipo) {
    "MERMA" -> EstiloSubtipoMerma(Icons.Outlined.DeleteOutline, EstiloApple.rojo, "Merma")
    "PERDIDA" -> EstiloSubtipoMerma(Icons.Outlined.RemoveCircleOutline, EstiloApple.ambar, "Pérdida")
    "ERROR_INVENTARIO" -> EstiloSubtipoMerma(Icons.Outlined.ErrorOutline, EstiloApple.acento, "Error de conteo")
    else -> EstiloSubtipoMerma(Icons.Outlined.HelpOutline, FDColors.TextSecondary, "Otros ajustes")
}

/**
 * Reporte de pérdidas y ajustes listo para pintar (R3: puros datos reales).
 *
 * @param periodoTexto Encabezado honesto con el conteo real.
 * @param resumenSucursales Una fila por sede (vacía si no hay registros).
 * @param desgloseSubtipos Conteo, unidades y costo por tipo de ajuste.
 * @param itemsMermas Detalle por movimiento de salida.
 */
internal data class ReporteMermasUi(
    val periodoTexto: String,
    val resumenSucursales: List<FilaResumenSucursalMerma>,
    val desgloseSubtipos: List<FilaResumenSubtipoMerma>,
    val itemsMermas: List<ItemMermaDetalle>
)

/**
 * Arma el reporte desde los movimientos reales del MES (R3/R11).
 *
 * Filtra solo salidas por ajuste de los últimos 30 días —no "lo que quepa en
 * una página del Kardex"—, toma el vencimiento de cada lote desde la ficha
 * (nunca inventado) y la sede real de la sesión. Además separa el resumen por
 * subtipo (MERMA, PERDIDA, ERROR_INVENTARIO) para que una corrección de conteo
 * no se confunda con producto roto.
 *
 * @param movimientos Historial real del producto en el mes.
 * @param producto Ficha con los lotes y sus vencimientos.
 * @param sucursalNombre Sede real en sesión.
 * @param ventanaTruncada Verdadero si el tope de seguridad recortó el mes.
 * @return Reporte listo para pintar.
 */
internal fun construirReporteMermas(
    movimientos: List<MovimientoInventario>,
    producto: MoldeProductos,
    sucursalNombre: String,
    ventanaTruncada: Boolean = false
): ReporteMermasUi {
    val mermasMovs = movimientos.filter { it.tipo.contains("MERMA") || it.tipo.contains("SALIDA_AJUSTE") }
    val itemsMermas = mermasMovs.map { mov ->
        val vencimientoReal = producto.lotes.values
            .firstOrNull { it.numero.trim().equals(mov.loteNumero.trim(), ignoreCase = true) }
            ?.vencimiento?.ifBlank { "—" } ?: "—"
        ItemMermaDetalle(
            id = mov.id,
            numero = if (mov.referenciaNumero.isNotBlank()) mov.referenciaNumero else mov.id.take(8),
            productoNombre = nombreProductoVisible(
                producto.nombre,
                producto.presentaciones.firstOrNull()?.nombre.orEmpty()
            ),
            loteNumero = mov.loteNumero,
            fechaVencimientoLote = vencimientoReal,
            cantidad = abs(mov.cantidadTotal),
            costoTotal = mov.costoTotal,
            motivo = mov.referencia.ifBlank { mov.tipo },
            subtipo = subtipoMermaDesdeKardex(mov.tipo),
            usuarioNombre = mov.usuarioNombre,
            fechaLegible = mov.fecha
        )
    }
    val resumenSucursales = if (itemsMermas.isEmpty()) {
        emptyList()
    } else {
        listOf(
            FilaResumenSucursalMerma(
                sucursalNombre = sucursalNombre,
                mermasConteo = itemsMermas.size,
                unidadesTotal = itemsMermas.sumOf { it.cantidad },
                perdidaTotal = itemsMermas.sumOf { it.costoTotal }
            )
        )
    }
    val desgloseSubtipos = if (itemsMermas.isEmpty()) {
        emptyList()
    } else {
        construirDesgloseSubtipos(itemsMermas)
    }
    // El reporte declara su base real: el mes móvil, no "lo que cupo en una
    // página del Kardex". Si el tope de seguridad recortó, se dice (R3).
    val periodo = if (ventanaTruncada) {
        "ÚLTIMOS 30 DÍAS · PARCIAL · ${itemsMermas.size} REGISTROS"
    } else {
        "ÚLTIMOS 30 DÍAS · ${itemsMermas.size} REGISTROS"
    }
    return ReporteMermasUi(
        periodoTexto = periodo,
        resumenSucursales = resumenSucursales,
        desgloseSubtipos = desgloseSubtipos,
        itemsMermas = itemsMermas
    )
}

/**
 * Normaliza el tipo del kardex al subtipo real de la salida.
 *
 * @param tipoKardex Tipo guardado en el movimiento (MERMA, SALIDA_AJUSTE_...).
 * @return MERMA, PERDIDA, ERROR_INVENTARIO u OTROS.
 */
internal fun subtipoMermaDesdeKardex(tipoKardex: String): String {
    val tipo = tipoKardex.trim().uppercase()
    return when {
        tipo.contains("ERROR_INVENTARIO") -> "ERROR_INVENTARIO"
        tipo.contains("PERDIDA") || tipo.contains("PÉRDIDA") -> "PERDIDA"
        tipo.contains("MERMA") -> "MERMA"
        else -> "OTROS"
    }
}

/**
 * Nombre humano del subtipo de ajuste.
 *
 * @param subtipo Código del subtipo.
 * @return Etiqueta clara para la persona.
 */
internal fun etiquetaSubtipoMerma(subtipo: String): String = when (subtipo) {
    "MERMA" -> "Merma (roto, dañado o vencido)"
    "PERDIDA" -> "Pérdida o extravío"
    "ERROR_INVENTARIO" -> "Error de conteo"
    else -> "Otros ajustes"
}

/**
 * Agrupa el detalle por subtipo conservando un orden fijo.
 *
 * Los tres tipos conocidos se muestran siempre (aunque estén en cero) para
 * que el dueño vea el panorama completo; "Otros" solo aparece si existe.
 *
 * @param items Detalle real de las salidas.
 * @return Filas de desglose listas para pintar.
 */
internal fun construirDesgloseSubtipos(items: List<ItemMermaDetalle>): List<FilaResumenSubtipoMerma> {
    val orden = listOf("MERMA", "PERDIDA", "ERROR_INVENTARIO", "OTROS")
    return orden.mapNotNull { subtipo ->
        val delTipo = items.filter { it.subtipo == subtipo }
        if (subtipo == "OTROS" && delTipo.isEmpty()) {
            null
        } else {
            FilaResumenSubtipoMerma(
                subtipo = subtipo,
                etiqueta = etiquetaSubtipoMerma(subtipo),
                conteo = delTipo.size,
                unidades = delTipo.sumOf { it.cantidad },
                costo = delTipo.sumOf { it.costoTotal }
            )
        }
    }
}

/**
 * Formatea unidades sin decimales innecesarios.
 *
 * @param valor Unidades reales.
 * @return Texto listo para la tabla.
 */
internal fun formatearUnidadesReporte(valor: Double): String =
    if (valor % 1.0 == 0.0) "${valor.toLong()}" else String.format(Locale.US, "%.1f", valor)
