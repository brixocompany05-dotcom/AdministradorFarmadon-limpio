package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.ui.componentes.ExecutiveInput
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Pestaña 3 del Formulario: SEGURIDAD (clave inicial, restablecimiento y
 * baja de personal), con el aspecto de iOS.
 *
 * La baja solo se ofrece en fichas activas de otros: nunca en recontratación
 * (ya está dada de baja) ni en la propia cuenta (nadie se da de baja a sí mismo).
 *
 * @param state Estado canónico del módulo.
 * @param esPropioFormulario true si es la cuenta con la que se entró.
 * @param onFieldChanged Aviso de cambio en un campo.
 * @param onEnviarRestablecimiento Aviso al enviar el correo de restablecimiento.
 * @param onSolicitarEliminar Aviso al pedir la baja.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun UsuarioPasoSeguridad(
    state: UsuariosUiState,
    esPropioFormulario: Boolean,
    onFieldChanged: (String, String) -> Unit,
    onEnviarRestablecimiento: () -> Unit,
    onSolicitarEliminar: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (state.esModoCreacion) {
            ExecutiveInput(
                s = s,
                label = "Contraseña inicial",
                value = state.formPassword,
                icon = Icons.Default.Lock,
                isPassword = true,
                placeholder = "Mínimo 6 caracteres",
                errorText = state.formErrores["password"],
                onValueChange = { onFieldChanged("password", it) }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Se creará el acceso con esta clave. El usuario podrá cambiarla luego.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // Restablecer contraseña
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                border = BorderStroke(0.5.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Restablecer contraseña",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "Enviamos un correo para que cree una nueva clave.",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    BotonPastilla(
                        texto = "Enviar",
                        onClick = onEnviarRestablecimiento,
                        principal = true
                    )
                }
            }

            if (state.usuarioSeleccionado?.dadoDeBaja != true && !esPropioFormulario) {
                LineaFina()

                // Zona sensible: dar de baja
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Zona sensible",
                        style = EstiloApple.tituloGrupo.copy(color = EstiloApple.rojo)
                    )
                    BotonTexto(
                        texto = "Dar de baja a este colaborador",
                        onClick = onSolicitarEliminar,
                        color = EstiloApple.rojo
                    )
                    Text(
                        text = "Se conserva el historial y podrá recontratarse. No borra el acceso de forma irreversible.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary
                    )
                }
            }
        }
    }
}
