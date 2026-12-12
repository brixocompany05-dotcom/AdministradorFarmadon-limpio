package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.ColorInsigniaTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.IconoTutorial
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.BarChart2
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.FileText
import compose.icons.feathericons.HelpCircle
import compose.icons.feathericons.Key
import compose.icons.feathericons.Layers
import compose.icons.feathericons.Package
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Shield
import compose.icons.feathericons.ShoppingCart
import compose.icons.feathericons.Sliders
import compose.icons.feathericons.Truck
import compose.icons.feathericons.UserCheck
import compose.icons.feathericons.Users

/**
 * Traduce el ícono lógico del dominio a su trazo fino FeatherIcons (R31).
 */
fun IconoTutorial.aVector(): ImageVector = when (this) {
    IconoTutorial.SHOPPING_CART -> FeatherIcons.ShoppingCart
    IconoTutorial.KEY -> FeatherIcons.Key
    IconoTutorial.CREDIT_CARD -> FeatherIcons.CreditCard
    IconoTutorial.SLIDERS -> FeatherIcons.Sliders
    IconoTutorial.PACKAGE -> FeatherIcons.Package
    IconoTutorial.LAYERS -> FeatherIcons.Layers
    IconoTutorial.SHIELD -> FeatherIcons.Shield
    IconoTutorial.USERS -> FeatherIcons.Users
    IconoTutorial.TRUCK -> FeatherIcons.Truck
    IconoTutorial.BAR_CHART -> FeatherIcons.BarChart2
    IconoTutorial.USER_CHECK -> FeatherIcons.UserCheck
    IconoTutorial.HELP -> FeatherIcons.HelpCircle
    IconoTutorial.FILE_TEXT -> FeatherIcons.FileText
    IconoTutorial.REFRESH_CW -> FeatherIcons.RefreshCw
}

/**
 * Mantiene compatibilidad de API devolviendo el acento Apple sobrio.
 */
fun ColorInsigniaTutorial.aColorApple(): Color = EstiloApple.acento

/**
 * Contenedor Apple sobrio y serio (monocromo ejecutivo):
 * superficie neutra cuando está en reposo y acento discreto cuando está seleccionado.
 */
@Composable
fun InsigniaTutorialApple(
    icono: IconoTutorial,
    colorSemantico: ColorInsigniaTutorial,
    tamano: Dp = 36.dp,
    radio: Dp = 10.dp,
    activo: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fondo = if (activo) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista
    val borde = if (activo) EstiloApple.acento.copy(alpha = 0.45f) else EstiloApple.bordeTarjeta
    val tinta = if (activo) EstiloApple.acento else EstiloApple.textoSecundario

    Surface(
        shape = RoundedCornerShape(radio),
        color = fondo,
        border = BorderStroke(0.6.dp, borde),
        modifier = modifier.size(tamano)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icono.aVector(),
                contentDescription = null,
                tint = tinta,
                modifier = Modifier.size(tamano * 0.48f)
            )
        }
    }
}
