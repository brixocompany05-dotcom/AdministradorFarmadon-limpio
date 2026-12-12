package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.EstadoProyeccionLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProyeccionLote
import java.util.Locale

/**
 * Resumen Visual del Control de Lotes y Caducidad estilo iPadOS.
 *
 * Muestra el estado de cada lote mediante una línea de tiempo limpia:
 * fecha de vencimiento, existencia física, margen seguro de meses y
 * ausencia de riesgo sin barras artificiales de descarga o batería.
 */
@Composable
fun ResumenLotesAnalitica(
    lotes: List<ProyeccionLote>,
    producto: MoldeProductos,
    simbolo: String,
    onVerLote: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lenguaje = remember(producto) { LenguajeProducto(producto) }
    val totalRiesgo = lotes.sumOf { it.dineroEnRiesgo }
    val hayRiesgo = totalRiesgo > 0.01
    val hayVencido = lotes.any { it.estado == EstadoProyeccionLote.VENCE_HOY_O_VENCIDO }
    val totalEstante = lotes.sumOf { it.stockVendible.coerceAtLeast(0.0) }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Lotes en el estante",
                        style = EstiloApple.tituloSeccion.copy(fontSize = 15.sp),
                        color = EstiloApple.textoTitulo
                    )
                    InsigniaCapsula(
                        texto = "${lotes.size} ${if (lotes.size == 1) "lote" else "lotes"}",
                        color = EstiloApple.textoSecundario
                    )
                }
                InsigniaCapsula(
                    texto = if (hayRiesgo) {
                        "$simbolo ${String.format(Locale.US, "%.2f", totalRiesgo)} en riesgo"
                    } else {
                        "Sin riesgo"
                    },
                    color = when {
                        hayVencido -> EstiloApple.rojo
                        hayRiesgo -> EstiloApple.ambar
                        else -> EstiloApple.verde
                    },
                    colorTexto = EstiloApple.textoTitulo
                )
            }

            LineaFina()

            if (lotes.isEmpty()) {
                Text(
                    text = "Este producto no tiene lotes activos para pronosticar.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                lotes.forEachIndexed { index, lote ->
                    val fraccionEstante = if (totalEstante > 0.001) {
                        (lote.stockVendible.coerceAtLeast(0.0) / totalEstante).toFloat()
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    FilaResumenLote(
                        lote = lote,
                        lenguaje = lenguaje,
                        simbolo = simbolo,
                        fraccionEstante = fraccionEstante,
                        onVerLote = onVerLote
                    )
                    if (index < lotes.lastIndex) LineaFina()
                }
            }
        }
    }
}

@Composable
private fun FilaResumenLote(
    lote: ProyeccionLote,
    lenguaje: LenguajeProducto,
    simbolo: String,
    fraccionEstante: Float,
    onVerLote: (String) -> Unit
) {
    val stockTexto = lenguaje.formatear(lote.stockVendible)
    val estaVencido = lote.estado == EstadoProyeccionLote.VENCE_HOY_O_VENCIDO
    val esSeguro = lote.dineroEnRiesgo <= 0.01 && !estaVencido
    val puedeAbrir = lote.numeroLote.isNotBlank()
    val vidaTexto = when {
        estaVencido -> "Vencido"
        lote.diasRestantes == null -> "Sin fecha"
        else -> "Le quedan ${textoVencimientoHumano(lote)}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (puedeAbrir) {
                    Modifier.clickable { onVerLote(lote.numeroLote) }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "LOTE ${lote.numeroLote.ifBlank { "S/N" }} · $stockTexto",
                    style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                    color = EstiloApple.textoTitulo
                )
                Text(
                    text = vidaTexto,
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = EstiloApple.textoSecundario
                )
            }

            // El estado verde se dice UNA vez en la cabecera de la sección.
            // Repetirlo en cada lote convierte la sección en un muro de texto
            // igual (R33) y multiplica el mismo verde (R31). Solo se muestra
            // la cápsula cuando hay algo que alertar.
            if (!esSeguro) {
                InsigniaCapsula(
                    texto = if (estaVencido) {
                        "Vencido"
                    } else {
                        "$simbolo ${String.format(Locale.US, "%.2f", lote.dineroEnRiesgo)} en riesgo"
                    },
                    color = if (estaVencido) EstiloApple.rojo else EstiloApple.ambar,
                    colorTexto = EstiloApple.textoTitulo
                )
            }

            if (puedeAbrir) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Abrir lote ${lote.numeroLote}",
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Reparto visual del estante: cada lote muestra qué parte del stock
        // vendible ocupa. La vida útil sigue visible como texto arriba.
        BarraAporteEstante(lote = lote, fraccionEstante = fraccionEstante)
    }
}

/**
 * Reparto visual del estante: el relleno es la parte del stock vendible que
 * aporta este lote. La vida útil (fecha y meses restantes) se lee como texto
 * arriba; así la barra responde a una sola pregunta y no mezcla tiempo con
 * cantidad.
 */
@Composable
private fun BarraAporteEstante(lote: ProyeccionLote, fraccionEstante: Float) {
    val fraccion = fraccionEstante.coerceIn(0f, 1f)
    val porcentaje = String.format(Locale.US, "%.0f", fraccion * 100)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(999.dp))
                    .background(EstiloApple.fondoPista)
            )
            if (fraccion > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraccion)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(EstiloApple.acento)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$porcentaje% del estante",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.textoSecundario
                )
            )
            Text(
                text = "Vence ${lote.vencimiento}",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.textoMuted
                )
            )
        }
    }
}
