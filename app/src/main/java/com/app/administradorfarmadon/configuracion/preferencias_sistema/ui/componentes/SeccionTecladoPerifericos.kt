package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo

/**
 * Sección de preferencias de avisos sonoros de la terminal.
 *
 * El manejo del teclado físico y táctil es 100% automático en toda la aplicación
 * a través del detector Padre ([com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.datos.TecladoPrefs]),
 * por lo que no requiere interruptores manuales en esta pantalla.
 */
@Composable
fun SeccionTecladoPerifericos(modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        TituloGrupo("Sonidos de operación")
        TarjetaGrupo {
            FilaInterruptorPreferencia(
                titulo = "Sonidos del sistema",
                descripcion = "Emite avisos sonoros al confirmar ventas o alertas",
                icono = Icons.AutoMirrored.Filled.VolumeUp,
                colorIcono = EstiloApple.ambar,
                checked = UxPrefs.sonidosOperacion,
                onCheckedChange = { UxPrefs.sonidosOperacion = it }
            )
        }
    }
}
