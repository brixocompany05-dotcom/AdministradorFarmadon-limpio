package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla

/**
 * Panel de acciones cuando la impresora de la caja ya está configurada (ancho, liberación, prueba).
 */
@Composable
fun PanelImpresoraConfigurada(
    anchoMm: Int,
    probando: Boolean,
    tieneProblemaConexion: Boolean,
    onCambiarAncho: (Int) -> Unit,
    onPedirLiberar: () -> Unit,
    onCambiarImpresora: () -> Unit,
    onProbarConexion: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SelectorPapel(anchoMm, onAncho = onCambiarAncho)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPastilla(
                texto = "Dejar de usar",
                onClick = onPedirLiberar,
                modifier = Modifier.weight(1f)
            )
            BotonPastilla(
                texto = "Buscar otra",
                onClick = onCambiarImpresora,
                modifier = Modifier.weight(1f)
            )
        }

        // Probar o reconectar conexión: habla por Bluetooth y verifica la respuesta real
        if (tieneProblemaConexion) {
            BotonPastilla(
                texto = if (probando) "Reconectando…" else "Reconectar impresora",
                onClick = onProbarConexion,
                principal = true,
                cargando = probando,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            BotonPastilla(
                texto = if (probando) "Comprobando…" else "Probar conexión",
                onClick = onProbarConexion,
                principal = true,
                cargando = probando,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
