package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.app.administradorfarmadon.autenticacion.login.ui.componentes.ExecutiveInput
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesUiState
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

@Composable
fun SucursalPaso1Datos(
    state: SucursalesUiState,
    onFieldChanged: (String, String) -> Unit,
    onSiguientePaso: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val controllerViora = LocalVioraKeyboardController.current

    val focusNombre = remember { FocusRequester() }
    val focusResponsable = remember { FocusRequester() }
    val focusTelefono = remember { FocusRequester() }

    val finalizarPaso = {
        controllerViora?.cerrar()
        focusManager.clearFocus(force = true)
        onSiguientePaso()
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(s.sm)
    ) {
        ExecutiveInput(
            s = s,
            label = "Nombre de la Sede",
            value = state.formNombre,
            icon = Icons.Default.Storefront,
            placeholder = "Nombre comercial de la sede",
            errorText = state.formErrores["nombre"],
            focusRequester = focusNombre,
            imeAction = ImeAction.Next,
            tecladoVioraId = "sucursal_paso1_nombre",
            alSiguienteTeclado = { focusResponsable.requestFocus() },
            onImeAction = { focusResponsable.requestFocus() },
            onClear = { onFieldChanged("nombre", "") },
            onValueChange = { onFieldChanged("nombre", it) }
        )

        ExecutiveInput(
            s = s,
            label = "Administrador responsable",
            value = state.formResponsable,
            icon = Icons.Default.Person,
            placeholder = "Nombre del encargado de la sede...",
            errorText = state.formErrores["responsable"],
            focusRequester = focusResponsable,
            imeAction = ImeAction.Next,
            tecladoVioraId = "sucursal_paso1_responsable",
            alSiguienteTeclado = { focusTelefono.requestFocus() },
            onImeAction = { focusTelefono.requestFocus() },
            onClear = { onFieldChanged("responsable", "") },
            onValueChange = { onFieldChanged("responsable", it) }
        )

        ExecutiveInput(
            s = s,
            label = "Teléfono de contacto",
            value = state.formTelefono,
            icon = Icons.Default.Phone,
            keyboardType = KeyboardType.Phone,
            placeholder = "987 654 321",
            errorText = state.formErrores["telefono"],
            focusRequester = focusTelefono,
            imeAction = ImeAction.Done,
            tecladoVioraId = "sucursal_paso1_telefono",
            cerrarTecladoAlListo = true,
            alListoTeclado = finalizarPaso,
            onImeAction = finalizarPaso,
            onClear = { onFieldChanged("telefono", "") },
            onValueChange = { nuevo ->
                onFieldChanged("telefono", nuevo.filter { it.isDigit() || it == '+' || it == ' ' })
            }
        )
    }
}
