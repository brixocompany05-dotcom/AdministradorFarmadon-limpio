package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.configuracion.usuarios.logica.PendienteGuardado
import com.app.administradorfarmadon.configuracion.usuarios.logica.PestanasUsuarioFormulario
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Cartel de error del formulario de personal con el aspecto de iOS.
 *
 * Muestra el error general (falla de guardado, suspensión, baja o envío) justo
 * donde está la acción, porque el cartel del directorio no se ve con el panel
 * abierto. Informa con calma y se cierra con "Entendido"; si la causa sigue,
 * reaparece al reintentar. No persigue ni bloquea (13-cerebro-ux).
 *
 * @param mensaje Error a mostrar, con su causa y siguiente paso.
 * @param onDescartar Avisa que la persona ya lo vio.
 * @param s Medidas adaptativas de la app.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun BannerErrorFormulario(
    mensaje: String,
    onDescartar: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.rojo.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = EstiloApple.rojo,
            modifier = Modifier.size(18.dp)
        )
        androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
        Text(
            text = mensaje,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        BotonTexto(
            texto = "Entendido",
            onClick = onDescartar,
            color = EstiloApple.rojo
        )
    }
}

/**
 * Guía viva sin conexión para el formulario de personal.
 *
 * Se muestra sola mientras no hay salida real y desaparece sola cuando vuelve
 * la señal, antes de que la persona apriete guardar. A propósito no se ve como
 * el cartel de error (12-cerebro-diseno): esto es una guía preventiva, no una
 * falla; por eso no tiene botón de descarte.
 *
 * @param s Medidas adaptativas de la app.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun GuiaSinConexionUsuarios(
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.WifiOff,
            contentDescription = null,
            tint = EstiloApple.grisIcono,
            modifier = Modifier.size(18.dp)
        )
        androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
        Text(
            text = NetworkHealthMonitor.mensajePersonalEnVivoSinConexion(),
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}
