package com.app.administradorfarmadon.compras.ui.componentes.comun

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Barra superior del módulo de compras con el aspecto de iOS.
 *
 * Responsabilidad única:
 * - Control segmentado de iOS con las cuatro secciones del módulo
 *   (Pedidos, Historial, Proveedores, Facturas).
 * - Avisos de estado (sin conexión al servidor y pedido confirmado) con la
 *   tarjeta de iOS: icono en círculo, texto y una sola acción con nombre.
 *
 * Sin título grande ni subtítulo: la barra de secciones ya dice dónde estás y
 * cada panel identifica su propio contenido. Un encabezado que repite el nombre
 * de la sección solo roba altura y hace que la pantalla se lea como móvil.
 *
 * Aquí **no hay pestañas dentro de pestañas**: las cuatro secciones son
 * destinos y ninguna abre otro listado de botones. Lo que cuelgue de una
 * sección (por ejemplo la ficha de un proveedor) se resuelve en la pantalla,
 * no con un segundo nivel de pestañas.
 *
 * @param tabSeleccionada Clave de la sección activa.
 * @param pestanasOcultas true cuando una ficha abierta ocupa toda la pantalla.
 * @param errorEscucha Motivo real del fallo de escucha, si lo hay.
 * @param envioExitosoNumeroOrden Número de orden del pedido confirmado, si lo hay.
 * @param envioExitosoProveedor Proveedor del pedido confirmado.
 * @param unidadesExitoEnvio Unidades del pedido confirmado.
 * @param envioExitosoEstado Estado del pedido confirmado.
 * @param medidaAdaptativa Medidas adaptativas de la pantalla.
 * @param onTabSeleccionada Aviso con la sección elegida.
 * @param onReintentarEscuchas Acción para volver a escuchar al servidor.
 * @param onConsumirEnvioExitoso Acción para cerrar el aviso de pedido confirmado.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun ComprasTopBar(
    tabSeleccionada: String,
    pestanasOcultas: Boolean,
    errorEscucha: String?,
    envioExitosoNumeroOrden: String?,
    envioExitosoProveedor: String?,
    unidadesExitoEnvio: Int,
    envioExitosoEstado: String?,
    medidaAdaptativa: MedidaAdaptativa,
    onTabSeleccionada: (String) -> Unit,
    onReintentarEscuchas: () -> Unit,
    onConsumirEnvioExitoso: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = medidaAdaptativa

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = s.padScreenH)
            .padding(top = s.sm, bottom = s.sm),
        verticalArrangement = Arrangement.spacedBy(s.sm)
    ) {
        if (!pestanasOcultas) {
            SeccionesComprasApple(
                tabSeleccionada = tabSeleccionada,
                onTabSeleccionada = onTabSeleccionada
            )
        }

        errorEscucha?.let { motivo ->
            AvisoApple(
                icono = Icons.Filled.WifiOff,
                colorIcono = EstiloApple.rojo,
                titulo = "No se pudo actualizar",
                texto = motivo,
                accionTexto = "Reintentar",
                onAccion = onReintentarEscuchas,
                modifier = Modifier.fillMaxWidth()
            )
        }

        envioExitosoNumeroOrden?.let { numeroOrden ->
            AvisoApple(
                icono = Icons.Filled.CheckCircle,
                colorIcono = EstiloApple.verde,
                titulo = "¡Pedido confirmado! Orden $numeroOrden",
                texto = "Proveedor: ${envioExitosoProveedor.orEmpty().ifBlank { "proveedor no confirmado" }}" +
                    " · $unidadesExitoEnvio unidades" +
                    " · Estado: ${envioExitosoEstado.orEmpty().ifBlank { "estado no confirmado" }}",
                accionTexto = "Entendido",
                onAccion = onConsumirEnvioExitoso,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Secciones del módulo con el control segmentado de iOS.
 *
 * Píldoras compactas fijas con forma completa de píldora (999dp) y contraste
 * adaptativo tanto en tema claro como oscuro, coincidiendo exactamente con el mockup.
 *
 * @param tabSeleccionada Clave de la sección activa.
 * @param onTabSeleccionada Aviso con la sección elegida.
 * @param modifier Modificador externo opcional.
 */
@Composable
private fun SeccionesComprasApple(
    tabSeleccionada: String,
    onTabSeleccionada: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val secciones = remember {
        listOf(
            "REPOSICION" to "Pedidos",
            "HISTORIAL" to "Historial",
            "PROVEEDORES" to "Proveedores",
            "CUENTAS" to "Facturas"
        )
    }

    val colorPista = if (FDColors.isDark) Color(0xFF1E1E20) else Color(0xFFE2E8F0)
    val colorBordePista = if (FDColors.isDark) Color(0xFF2E2E32) else Color(0xFFCBD5E1)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = colorPista,
            border = BorderStroke(1.dp, colorBordePista)
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                secciones.forEach { (clave, etiqueta) ->
                    val activo = clave == tabSeleccionada
                    val fondoPildora by animateColorAsState(
                        targetValue = when {
                            activo && FDColors.isDark -> Color(0xFF323236)
                            activo -> Color.White
                            else -> Color.Transparent
                        },
                        animationSpec = tween(150),
                        label = "fondoPildoraTab"
                    )
                    val colorTexto = when {
                        activo && FDColors.isDark -> Color(0xFFF8FAFC)
                        activo -> Color(0xFF0F172A)
                        FDColors.isDark -> Color(0xFF8E8E93)
                        else -> Color(0xFF64748B)
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTabSeleccionada(clave) },
                        shape = RoundedCornerShape(999.dp),
                        color = fondoPildora,
                        shadowElevation = if (activo && !FDColors.isDark) 1.dp else 0.dp
                    ) {
                        Text(
                            text = etiqueta,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.5.sp,
                                fontWeight = if (activo) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = colorTexto,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}
