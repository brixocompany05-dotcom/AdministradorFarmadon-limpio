package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.analitica_reportes.modelo.PeriodoAnalitica
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaOpcionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Selector de período con el aspecto de iOS: tarjeta flotante con dos opciones
 * claras y el visto bueno en la que está activa.
 *
 * Es una ventana flotante (como las de iPadOS): el contenido de atrás sigue
 * a la vista y se cierra tocando fuera, sin robarle la pantalla a la persona.
 *
 * @param periodoActivo Período vigente.
 * @param onSeleccionarPeriodo Aviso al elegir un período.
 * @param onAbrirDialogoMes Aviso para abrir el calendario de mes.
 * @param onDismiss Aviso al cerrar sin elegir nada.
 */
@Composable
fun SelectorPeriodoPro(
    periodoActivo: PeriodoAnalitica,
    onSeleccionarPeriodo: (PeriodoAnalitica) -> Unit,
    onAbrirDialogoMes: () -> Unit,
    onDismiss: () -> Unit
) {
    Popup(
        alignment = Alignment.Center,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 14.dp,
            modifier = Modifier.width(340.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {

                // ── Encabezado ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DateRange,
                        contentDescription = null,
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Período del reporte",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                LineaFina()

                // ── Opciones ──
                FilaOpcionApple(
                    icono = Icons.Default.CalendarToday,
                    titulo = "Últimos 7 días",
                    descripcion = "Predeterminado de análisis",
                    seleccionado = periodoActivo == PeriodoAnalitica.ULTIMOS_7_DIAS,
                    onClick = {
                        onSeleccionarPeriodo(PeriodoAnalitica.ULTIMOS_7_DIAS)
                        onDismiss()
                    }
                )

                LineaFina(modifier = Modifier.padding(start = 48.dp))

                FilaOpcionApple(
                    icono = Icons.Default.CalendarMonth,
                    titulo = "Seleccionar mes",
                    descripcion = "Elegir año y mes específico",
                    seleccionado = periodoActivo == PeriodoAnalitica.MES,
                    onClick = {
                        onDismiss()
                        onAbrirDialogoMes()
                    }
                )
            }
        }
    }
}
