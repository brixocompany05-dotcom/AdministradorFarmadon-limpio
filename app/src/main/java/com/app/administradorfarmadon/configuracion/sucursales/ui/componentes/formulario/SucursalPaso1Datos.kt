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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.app.administradorfarmadon.autenticacion.login.ui.componentes.ExecutiveInput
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
    val keyboardController = LocalSoftwareKeyboardController.current

    val focusNombre = remember { FocusRequester() }
    val focusResponsable = remember { FocusRequester() }
    val focusTelefono = remember { FocusRequester() }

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
            onImeAction = { focusResponsable.requestFocus() },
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
            onImeAction = { focusTelefono.requestFocus() },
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
            onImeAction = {
                keyboardController?.hide()
                focusManager.clearFocus()
                if (state.formNombre.isNotBlank() && state.formTelefono.isNotBlank() && state.formResponsable.isNotBlank()) {
                    onSiguientePaso()
                }
            },
            onValueChange = { onFieldChanged("telefono", it) }
        )
    }
}
