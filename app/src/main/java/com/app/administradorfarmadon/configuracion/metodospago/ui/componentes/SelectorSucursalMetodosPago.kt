package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpcionesConClave

/**
 * Selector desplegable de sede para el módulo de Métodos de Pago, con el
 * aspecto de iOS: campo gris con la flecha del desplegable y menú con el
 * visto bueno a la derecha.
 *
 * @param sucursales Sedes visibles para esta persona.
 * @param sucursalConfiguradaId Sede que se está configurando.
 * @param onSeleccionar Aviso al cambiar de sede.
 */
@Composable
fun SelectorSucursal(
    sucursales: List<SucursalCatalogo>,
    sucursalConfiguradaId: String?,
    onSeleccionar: (String) -> Unit
) {
    if (sucursales.size <= 1) return

    var abierto by remember { mutableStateOf(false) }
    val nombreActual = sucursales.firstOrNull { it.id == sucursalConfiguradaId }?.nombre
        ?: SessionManager.sucursalNombre.ifBlank { "Sede" }

    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(EstiloApple.fondoPista)
                .clickable { abierto = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Storefront,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = nombreActual,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(16.dp)
            )
        }

        MenuOpcionesConClave(
            expanded = abierto,
            onDismissRequest = { abierto = false },
            opciones = sucursales.map { it.id to it.nombre },
            seleccionado = sucursalConfiguradaId.orEmpty(),
            onSeleccion = { id ->
                onSeleccionar(id)
                abierto = false
            }
        )
    }
}
