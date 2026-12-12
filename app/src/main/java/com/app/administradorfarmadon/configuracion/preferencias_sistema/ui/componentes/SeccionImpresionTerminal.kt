package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.TarjetaMiImpresora
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupo

/**
 * Sección de impresión: impresión automática de tickets y vinculación de impresora Bluetooth.
 */
@Composable
fun SeccionImpresionTerminal(modifier: Modifier = Modifier) {
    val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()

    Column(modifier = modifier) {
        TituloGrupo("Impresión de comprobantes")

        TarjetaGrupo {
            FilaInterruptorPreferencia(
                titulo = "Impresión automática de ticket",
                descripcion = "Imprime el comprobante directamente al finalizar el cobro",
                icono = Icons.Default.Receipt,
                colorIcono = EstiloApple.textoSecundario,
                checked = estadoImpresora.impresionAutomatica,
                onCheckedChange = { ImpresionPrefs.impresionAutomatica = it }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        TituloGrupo("Impresora de esta caja")

        TarjetaMiImpresora()
    }
}
