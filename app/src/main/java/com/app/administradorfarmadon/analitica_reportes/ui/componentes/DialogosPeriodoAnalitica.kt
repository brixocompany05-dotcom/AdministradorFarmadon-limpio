package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorMesFlotanteApple
import java.util.Calendar

/**
 * Selector de mes para los reportes analíticos.
 *
 * Antes era un diálogo de pantalla completa; ahora es una tarjeta flotante
 * de iPadOS: el contenido de detrás sigue a la vista y se cierra tocando
 * fuera, sin robarle la pantalla a la persona.
 *
 * @param anioInicial Año precargado o 0 para año vigente.
 * @param mesInicial Mes precargado (1..12).
 * @param onDismiss Acción al cancelar o cerrar el selector.
 * @param onConfirmar Callback que entrega el año y mes seleccionados.
 */
@Composable
fun DialogoSelectorMes(
    anioInicial: Int,
    mesInicial: Int, // 1..12
    onDismiss: () -> Unit,
    onConfirmar: (anio: Int, mes: Int) -> Unit
) {
    val hoyLima = remember {
        Calendar.getInstance(ZonaComercial.horaria()).apply {
            timeInMillis = HoraServidor.ahoraMs()
        }
    }
    val anioMax = hoyLima.get(Calendar.YEAR)
    val mesMax = hoyLima.get(Calendar.MONTH) + 1

    val anioIni = (if (anioInicial > 0) anioInicial else anioMax).coerceAtMost(anioMax)
    val mesIni = (if (mesInicial in 1..12) mesInicial else mesMax)
        .let { m -> if (anioIni == anioMax && m > mesMax) mesMax else m }

    Popup(
        alignment = Alignment.Center,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        SelectorMesFlotanteApple(
            anioInicial = anioIni,
            mesInicial = mesIni,
            permitirMesesPasados = true,
            permitirMesesFuturos = false,
            anioMinimo = (anioMax - 5).coerceAtLeast(anioMax - 5),
            anioMaximo = anioMax,
            onMesSeleccionado = { anio, mes ->
                onConfirmar(anio, mes)
                onDismiss()
            }
        )
    }
}
