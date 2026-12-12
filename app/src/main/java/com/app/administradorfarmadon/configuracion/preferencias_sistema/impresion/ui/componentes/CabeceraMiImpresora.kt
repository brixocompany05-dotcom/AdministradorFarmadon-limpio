package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.PrintDisabled
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EstadoConexionImpresora
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl

/**
 * Encabezado: quién es la impresora activa de la caja y su estado real desde el Padre.
 */
@Composable
fun EncabezadoMiImpresora(
    nombreMio: String,
    configurada: Boolean,
    estadoConexion: EstadoConexionImpresora = EstadoConexionImpresora.SIN_IMPRESORA,
    detalleEstado: String = ""
) {
    val hayProblema = configurada && estadoConexion != EstadoConexionImpresora.CONECTADA
    val colorIcono = when {
        !configurada -> EstiloApple.grafito
        hayProblema -> EstiloApple.ambar
        else -> EstiloApple.verde
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconoAjusteApple(
            icono = if (hayProblema) Icons.Default.PrintDisabled else Icons.Default.Print,
            color = colorIcono
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                when {
                    !configurada -> "Impresora de esta caja"
                    hayProblema -> "Conexión interrumpida: $nombreMio"
                    else -> "Impresora activa: $nombreMio"
                },
                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                detalleEstado.ifBlank {
                    if (configurada) "Toda impresión de tickets y etiquetas sale por esta conexión."
                    else "Conecta tu impresora por Bluetooth para detectarla automáticamente o toca Buscar."
                },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = if (hayProblema) EstiloApple.ambar else FDColors.TextSecondary,
                lineHeight = 17.sp
            )
        }

        BotonGuiaDirecta(tutorialId = "impresora_termica")
    }
}

/** Único ajuste: ancho del papel, sin tecnicismos (solo pinta). */
@Composable
fun SelectorPapel(anchoMm: Int, onAncho: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Papel",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary
        )
        SegmentoAppleControl(
            segmentos = listOf(
                SegmentoApple(clave = "80", etiqueta = "80 mm"),
                SegmentoApple(clave = "58", etiqueta = "58 mm")
            ),
            seleccionado = anchoMm.toString(),
            onSeleccion = { onAncho(it.toInt()) },
            compacta = true
        )
    }
}

/** Botón principal de búsqueda (solo pinta). */
@Composable
fun BotonBuscar(buscando: Boolean, habilitado: Boolean, onBuscar: () -> Unit) {
    BotonPastilla(
        texto = if (buscando) "Buscando…" else "Buscar impresora",
        onClick = onBuscar,
        icono = Icons.AutoMirrored.Filled.BluetoothSearching,
        principal = true,
        habilitado = habilitado,
        cargando = buscando,
        modifier = Modifier.fillMaxWidth()
    )
}

/** Fila de progreso con salida (solo pinta). */
@Composable
fun FilaBuscando(onDetener: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
            size = 14.dp,
            strokeWidth = 2.dp,
            color = EstiloApple.acento
        )
        Text(
            text = "Buscando cerca de esta caja…",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary
        )
        Spacer(modifier = Modifier.weight(1f))
        BotonTexto(texto = "Detener", onClick = onDetener)
    }
}
