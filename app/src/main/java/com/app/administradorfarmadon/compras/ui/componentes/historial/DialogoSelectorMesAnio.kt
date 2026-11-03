package com.app.administradorfarmadon.compras.ui.componentes.historial

import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.ANIO_MINIMO_HISTORIAL
import com.app.administradorfarmadon.compras.logica.mesAnioDisponible
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoMesAnioComprasPadre
import java.util.Calendar

/**
 * Selector de mes del Historial de Pedidos y Cuentas por Pagar.
 *
 * Delega en la clase Padre canónica [DialogoMesAnioComprasPadre] (SSOT R25),
 * ofreciendo navegación rápida de año y selección de mes en 1 solo toque.
 *
 * @param anioInicial Año ya consultado por la pantalla.
 * @param mesInicial Mes ya consultado (0 = Enero .. 11 = Diciembre).
 * @param onMesSeleccionado Se invoca en el mismo toque con (año, mes 0..11).
 * @param onDismissRequest Cierre sin cambiar de mes.
 */
@Composable
fun DialogoSelectorMesAnio(
    anioInicial: Int,
    mesInicial: Int,
    onMesSeleccionado: (anio: Int, mes: Int) -> Unit,
    onDismissRequest: () -> Unit
) {
    val calAhora = Calendar.getInstance(ZonaComercial.horaria()).apply {
        timeInMillis = HoraServidor.ahoraMs()
    }
    val anioAhora = calAhora.get(Calendar.YEAR)
    val mesAhora = calAhora.get(Calendar.MONTH) // 0..11

    val (anioDisponible, mesDisponible) = mesAnioDisponible(anioInicial, mesInicial, anioAhora, mesAhora)

    DialogoMesAnioComprasPadre(
        anioInicial = anioDisponible,
        mesInicial = mesDisponible + 1,
        titulo = "Consultar un mes",
        subtitulo = "Toca un mes y el historial se consulta al instante",
        permitirMesesPasados = true,
        permitirMesesFuturos = false,
        anioMinimo = ANIO_MINIMO_HISTORIAL,
        anioMaximo = anioAhora,
        mostrarBotonMesActual = true,
        onMesSeleccionado = { anio, mes1Indexed ->
            onMesSeleccionado(anio, mes1Indexed - 1)
        },
        onDismissRequest = onDismissRequest
    )
}
