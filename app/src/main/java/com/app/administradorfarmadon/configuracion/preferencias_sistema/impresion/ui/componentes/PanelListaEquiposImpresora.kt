package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager.DispositivoBt
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Panel que lista los equipos Bluetooth encontrados con su estado, aviso si no hay equipos y acciones.
 */
@Composable
fun PanelListaEquiposImpresora(
    buscando: Boolean,
    equipos: List<DispositivoBt>,
    procesandoMac: String?,
    esAdmin: Boolean,
    duenaDe: (String) -> String?,
    onDetenerBusqueda: () -> Unit,
    onUsar: (String) -> Unit,
    onLiberarAdmin: (String) -> Unit,
    onAbrirAjustesBluetooth: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(visible = buscando) {
            FilaBuscando(onDetener = onDetenerBusqueda)
        }

        if (equipos.isEmpty() && !buscando) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "No encontramos ninguna cerca.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
                Text(
                    text = "1) Encendida con papel · 2) Luz azul parpadeando · 3) A menos de 3 metros · 4) Emparejada en Ajustes Bluetooth.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    lineHeight = 17.sp
                )
                BotonTexto(texto = "Abrir Ajustes Bluetooth", onClick = onAbrirAjustesBluetooth)
            }
        }

        equipos.forEach { d ->
            FilaEquipo(
                equipo = d,
                duenaDesc = duenaDe(d.mac),
                enProceso = procesandoMac == d.mac,
                bloqueado = procesandoMac != null,
                esAdmin = esAdmin,
                onUsar = { onUsar(d.mac) },
                onLiberarAdmin = { onLiberarAdmin(d.mac) }
            )
        }
    }
}
