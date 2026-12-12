package com.app.administradorfarmadon.compras.ui.componentes.proveedores

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Representación inmutable y precalculada de un proveedor para la tabla del directorio
 * Apple Editorial, evitando formateos durante la composición y el desplazamiento (`12-cerebro-diseno` §R34).
 */
data class ItemProveedorUi(
    val id: String,
    val nombreLimpio: String,
    val asesorTexto: String,
    val rucTexto: String,
    val condicionTexto: String,
    val catalogoTexto: String,
    val porPagarTexto: String,
    val tieneDeuda: Boolean,
    val saldoAFavorMontoTexto: String,
    val saldoAFavorSubTexto: String,
    val tieneSaldoAFavor: Boolean,
    val saldoAFavorTexto: String?,
    val estadoTexto: String,
    val esActivo: Boolean
)

/**
 * Mapea una entidad [Proveedor] a [ItemProveedorUi] de forma pura y estática.
 *
 * @param proveedor Entidad de proveedor leída de Firestore.
 * @param cantidadProductos Cantidad de productos del inventario afiliados por ID.
 * @param deudaPendiente Deuda pendiente total calculada a partir de facturas vigentes.
 * @param simboloMoneda Símbolo de moneda configurado por el negocio (F3).
 */
fun mapearItemProveedorUi(
    proveedor: Proveedor,
    cantidadProductos: Int = 0,
    deudaPendiente: Double = 0.0,
    simboloMoneda: String = "",
    mostrarSedesCompartidas: Boolean = false
): ItemProveedorUi {
    val prefijoMoneda = if (simboloMoneda.isNotBlank()) "$simboloMoneda " else ""
    val nombreLimpio = formatearNombreProveedorDirectorio(proveedor.nombre)
    val deuda = deudaPendiente.coerceAtLeast(0.0)
    val saldoAFavor = proveedor.saldoAFavor.coerceAtLeast(0.0)
    val tieneSaldoAFavor = saldoAFavor > 0.01

    val asesorBase = proveedor.contacto.trim().ifBlank {
        if (mostrarSedesCompartidas && proveedor.sedesCompartidas > 1) "${proveedor.sedesCompartidas} sedes" else "Sin asesor"
    }
    val saldoAFavorMontoTexto = "$prefijoMoneda${String.format(Locale.US, "%,.2f", saldoAFavor)}"
    val saldoAFavorSubTexto = if (tieneSaldoAFavor) "Disponible" else "Sin saldo"
    val saldoAFavorTexto = if (tieneSaldoAFavor) {
        "A favor $saldoAFavorMontoTexto"
    } else null

    val rucTexto = proveedor.idFiscal.trim().ifBlank { "Sin RUC" }
    val condicionTexto = if (proveedor.montoMinimoPedido > 0.01) {
        "Mín. $prefijoMoneda${String.format(Locale.US, "%,.2f", proveedor.montoMinimoPedido)}"
    } else {
        "Despacho libre"
    }
    val catalogoTexto = if (cantidadProductos == 1) "1 producto" else "$cantidadProductos productos"
    val porPagarTexto = "$prefijoMoneda${String.format(Locale.US, "%,.2f", deuda)}"

    return ItemProveedorUi(
        id = proveedor.id,
        nombreLimpio = nombreLimpio,
        asesorTexto = asesorBase,
        rucTexto = rucTexto,
        condicionTexto = condicionTexto,
        catalogoTexto = catalogoTexto,
        porPagarTexto = porPagarTexto,
        tieneDeuda = deuda > 0.01,
        saldoAFavorMontoTexto = saldoAFavorMontoTexto,
        saldoAFavorSubTexto = saldoAFavorSubTexto,
        tieneSaldoAFavor = tieneSaldoAFavor,
        saldoAFavorTexto = saldoAFavorTexto,
        estadoTexto = if (proveedor.activo) "Activo" else "Archivado",
        esActivo = proveedor.activo
    )
}

/**
 * Encabezado tipográfico espacioso de la tabla del directorio de proveedores
 * en 4 columnas claras para tablet horizontal (`PROVEEDOR`, `CONDICIÓN Y CATÁLOGO`,
 * `SALDO A FAVOR`, `POR PAGAR` y espacio de navegación).
 */
@Composable
internal fun CabeceraTablaProveedoresApple(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "PROVEEDOR",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(2.2f),
            maxLines = 1
        )
        Text(
            text = "CONDICIÓN Y CATÁLOGO",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            modifier = Modifier.weight(1.4f),
            maxLines = 1
        )
        Text(
            text = "SALDO A FAVOR",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.1f),
            maxLines = 1
        )
        Text(
            text = "POR PAGAR",
            style = EstiloApple.tituloColumna,
            color = FDColors.TextTertiary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.1f),
            maxLines = 1
        )
        Box(modifier = Modifier.width(24.dp))
    }
}

/**
 * Fila espaciosa estilo Apple Editorial para tablet horizontal:
 * muestra Identidad, Condición/Catálogo, Saldo a favor y Por pagar en columnas limpias.
 */
@Composable
fun FilaTablaProveedorApple(
    item: ItemProveedorUi,
    onAbrir: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toqueApple(enabled = true, onClick = onAbrir)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(
            modifier = Modifier.weight(2.2f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextoAutoAjustadoApple(
                texto = item.nombreLimpio,
                tamanoMax = 15.5.sp,
                tamanoMin = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = FDColors.TextPrimary
            )
            Text(
                text = "${item.rucTexto} · ${item.asesorTexto}",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier.weight(1.4f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.condicionTexto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.catalogoTexto,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier.weight(1.1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.saldoAFavorMontoTexto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (item.tieneSaldoAFavor) EstiloApple.verde else FDColors.TextTertiary,
                textAlign = TextAlign.End,
                maxLines = 1
            )
            Text(
                text = item.saldoAFavorSubTexto,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = if (item.tieneSaldoAFavor) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (item.tieneSaldoAFavor) EstiloApple.verde else FDColors.TextTertiary,
                maxLines = 1
            )
        }

        Column(
            modifier = Modifier.weight(1.1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.porPagarTexto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (item.tieneDeuda) EstiloApple.rojo else FDColors.TextPrimary,
                textAlign = TextAlign.End,
                maxLines = 1
            )
            Text(
                text = item.estadoTexto,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (item.esActivo) EstiloApple.verde else FDColors.TextTertiary,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier.width(24.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Icon(
                imageVector = FeatherIcons.ChevronRight,
                contentDescription = "Abrir proveedor",
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Formatea nombres en MAYÚSCULAS cerradas a Title Case elegante, conservando siglas comerciales.
 */
internal fun formatearNombreProveedorDirectorio(nombre: String): String {
    val limpio = nombre.trim()
    if (limpio.isEmpty()) return "Proveedor sin nombre"
    val siglas = setOf("SAC", "SRL", "SA", "EIRL", "PRD", "S.A.C.", "S.R.L.")
    return limpio
        .split(Regex("\\s+"))
        .joinToString(" ") { palabra ->
            val mayus = palabra.uppercase(Locale.ROOT)
            if (mayus in siglas || (palabra.length <= 3 && palabra == mayus)) {
                mayus
            } else {
                palabra.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
}
