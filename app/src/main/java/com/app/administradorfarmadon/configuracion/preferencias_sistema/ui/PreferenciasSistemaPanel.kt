package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.EncabezadoPreferenciasTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.PiePreferenciasTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionIdentidadTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionImpresionTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionInterfazTerminal
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes.SeccionTecladoPerifericos
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarPrefs

/**
 * Hoja de Preferencias de la Terminal con el aspecto de iOS.
 *
 * Es una hoja blanca flotante sobre el fondo oscurecido, con el título arriba
 * a la izquierda, la X de cierre a la derecha y los ajustes agrupados en
 * tarjetas con borde de pelo. Todo se guarda solo: el botón "Listo" solo
 * cierra la hoja.
 *
 * @param isVisible true si la hoja está abierta.
 * @param onDismiss Aviso al cerrar la hoja.
 */
@Composable
fun PreferenciasSistemaPanel(
    isVisible: Boolean,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        ImpresionPrefs.init(context)
        UxPrefs.init(context)
        SidebarPrefs.init(context)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AplicarBloqueoTecladoVentana()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 480.dp, max = 560.dp)
                    .fillMaxHeight(0.88f)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(modifier = Modifier.fillMaxSize()) {

                    // ── Cabecera ──
                    EncabezadoPreferenciasTerminal(onCerrar = onDismiss)

                    LineaFina()

                    // ── Ajustes ──
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        SeccionIdentidadTerminal()
                        SeccionInterfazTerminal()
                        SeccionTecladoPerifericos()
                        SeccionImpresionTerminal()
                    }

                    LineaFina()

                    // ── Pie ──
                    PiePreferenciasTerminal(onCerrar = onDismiss)
                }
            }
        }
    }
}
