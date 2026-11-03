package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.fondoRegistro
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Pantalla de éxito del registro, con el aspecto de iOS.
 *
 * @param onNavigateToLogin vuelve al login con el correo escrito.
 * @param email correo con el que se registró.
 * @param s medidas adaptativas del tema.
 * @param esCorreccion true si el flujo fue una corrección de expediente.
 */
@Composable
fun ExitoRegistroScreen(
    onNavigateToLogin: (String) -> Unit,
    email: String,
    s: MedidaAdaptativa,
    esCorreccion: Boolean = false
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .fondoRegistro(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(s.padScreenH),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(EstiloApple.verde.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(38.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (esCorreccion) "¡Corrección enviada!" else "¡Solicitud recibida!",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.verde
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    if (esCorreccion) "Expediente actualizado" else "Bienvenido a Viora",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = FDColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
            }

            Text(
                text = if (esCorreccion) {
                    "Tus correcciones fueron enviadas con éxito a Brixo. La central revisará los cambios y te notificaremos cuando tu cuenta esté aprobada."
                } else {
                    "Tu solicitud fue enviada correctamente. BRIXO la revisará y te avisaremos cuando esté aprobada."
                },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = FDColors.TextSecondary,
                textAlign = TextAlign.Center
            )

            BotonPastilla(
                texto = "Volver al login",
                onClick = { onNavigateToLogin(email) },
                principal = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            )
        }
    }
}
