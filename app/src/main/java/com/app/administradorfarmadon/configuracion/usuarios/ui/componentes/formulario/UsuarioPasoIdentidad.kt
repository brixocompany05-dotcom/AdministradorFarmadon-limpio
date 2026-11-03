package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.ui.componentes.ExecutiveInput
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpciones

/**
 * Pestaña 1 del Formulario: IDENTIDAD (datos personales y contacto del
 * colaborador), con el aspecto de iOS.
 *
 * @param state Estado canónico del módulo.
 * @param onFieldChanged Aviso de cambio en un campo.
 * @param onDominioSeleccionado Aviso con el dominio elegido para el correo.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun UsuarioPasoIdentidad(
    state: UsuariosUiState,
    onFieldChanged: (String, String) -> Unit,
    onDominioSeleccionado: (String) -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    var menuDominioExpandido by remember { mutableStateOf(false) }
    val dominios = listOf("@gmail.com", "@outlook.com", "@hotmail.com", "@yahoo.com")

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Guía de la sección
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Badge,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Verificamos identidad con DNI y correo único en todo el ecosistema.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
        }

        // Nombre
        ExecutiveInput(
            s = s,
            label = "Nombre completo",
            value = state.formNombre,
            icon = Icons.Default.Person,
            placeholder = "Nombre y apellidos",
            errorText = state.formErrores["nombre"],
            onValueChange = { onFieldChanged("nombre", it) }
        )

        // DNI y Teléfono en fila
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.weight(1f)) {
                ExecutiveInput(
                    s = s,
                    label = "DNI / Documento",
                    value = state.formDni,
                    icon = Icons.Default.Badge,
                    placeholder = "8 a 12 dígitos",
                    keyboardType = KeyboardType.Number,
                    errorText = state.formErrores["dni"],
                    onValueChange = { onFieldChanged("dni", it) }
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                ExecutiveInput(
                    s = s,
                    label = "Teléfono móvil",
                    value = state.formTelefono,
                    icon = Icons.Default.Phone,
                    placeholder = "9 dígitos",
                    keyboardType = KeyboardType.Phone,
                    errorText = state.formErrores["telefono"],
                    onValueChange = { onFieldChanged("telefono", it) }
                )
            }
        }

        // Correo electrónico con selector rápido de dominios
        ExecutiveInput(
            s = s,
            label = "Correo electrónico (único para acceso)",
            value = state.formEmail,
            icon = Icons.Default.Email,
            placeholder = "correo del colaborador",
            keyboardType = KeyboardType.Email,
            errorText = state.formErrores["email"],
            readOnly = !state.esModoCreacion,
            onValueChange = { onFieldChanged("email", it) },
            trailing = {
                Box {
                    BotonTexto(
                        texto = "@",
                        onClick = { menuDominioExpandido = true }
                    )
                    MenuOpciones(
                        expanded = menuDominioExpandido,
                        onDismissRequest = { menuDominioExpandido = false },
                        opciones = dominios,
                        opcionVacia = null,
                        seleccionado = "",
                        onSeleccion = { dominio ->
                            onDominioSeleccionado(dominio)
                            menuDominioExpandido = false
                        }
                    )
                }
            }
        )

        if (!state.esModoCreacion) {
            Text(
                text = "El correo de acceso no se edita aquí: es la identidad con la que el colaborador entra al sistema. Para recuperar la clave usa «Restablecer acceso» en la pestaña Seguridad.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}
