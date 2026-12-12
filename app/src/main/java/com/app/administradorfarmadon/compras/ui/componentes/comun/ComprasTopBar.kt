package com.app.administradorfarmadon.compras.ui.componentes.comun

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import compose.icons.FeatherIcons
import compose.icons.feathericons.WifiOff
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
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta

/**
 * Barra superior del módulo de compras con el aspecto de iOS.
 *
 * Responsabilidad única:
 * - Control segmentado de iOS con las cuatro secciones del módulo
 *   (Pedidos, Historial, Proveedores, Facturas).
 * - Aviso de conexión con la tarjeta de iOS: solo aparece cuando la escucha
 *   falla de verdad y conserva su acción para reintentar. La confirmación del
 *   pedido vive en el panel de reposición y en el aviso flotante que se retira
 *   solo; aquí no queda ningún cartel fijo (R22 / R32).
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
 * @param medidaAdaptativa Medidas adaptativas de la pantalla.
 * @param onTabSeleccionada Aviso con la sección elegida.
 * @param onReintentarEscuchas Acción para volver a escuchar al servidor.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun ComprasTopBar(
    tabSeleccionada: String,
    pestanasOcultas: Boolean,
    errorEscucha: String?,
    medidaAdaptativa: MedidaAdaptativa,
    onTabSeleccionada: (String) -> Unit,
    onReintentarEscuchas: () -> Unit,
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
                icono = FeatherIcons.WifiOff,
                colorIcono = EstiloApple.rojo,
                titulo = "No se pudo actualizar",
                texto = motivo,
                accionTexto = "Reintentar",
                onAccion = onReintentarEscuchas,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Secciones del módulo con el control segmentado flotante de iPadOS.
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

    val tutorialActualId = when (tabSeleccionada) {
        "REPOSICION" -> "compras_hacer_pedido"
        "HISTORIAL" -> "compras_historial_ordenes"
        "PROVEEDORES" -> "compras_crear_proveedor"
        "CUENTAS" -> "compras_facturas_pagar"
        else -> "compras_hacer_pedido"
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = EstiloApple.fondoPista,
            shape = CircleShape,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                secciones.forEach { (clave, etiqueta) ->
                    val activo = clave == tabSeleccionada
                    val colorTexto by animateColorAsState(
                        targetValue = if (activo) EstiloApple.textoTitulo else EstiloApple.textoSecundario,
                        animationSpec = tween(150),
                        label = "colorTextoTab"
                    )
                    Surface(
                        color = if (activo) EstiloApple.segmentoActivo else Color.Transparent,
                        shape = RoundedCornerShape(15.dp),
                        shadowElevation = if (activo) 1.dp else 0.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(15.dp))
                            .bounceClick()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTabSeleccionada(clave) }
                    ) {
                        Text(
                            text = etiqueta,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.5.sp,
                                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                                letterSpacing = (-0.1).sp
                            ),
                            color = colorTexto,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        if (tabSeleccionada != "REPOSICION") {
            BotonGuiaDirecta(tutorialId = tutorialActualId)
        }
    }
}
