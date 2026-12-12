package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.OutlinedCajaTextoAutoAjustable
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/** Buscador del diálogo: escribe, el diálogo busca en el mapa. */
@Composable
fun CampoBusquedaDireccion(
    query: String,
    onQuery: (String) -> Unit,
    focusRequester: FocusRequester,
    s: MedidaAdaptativa
) {
    val colores = TokensFarmadon.colores
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current
    val estadoTexto = rememberTextoSincronizado(query, onQuery)
    val cerrarTeclado = {
        controllerViora?.cerrar()
        focusManager.clearFocus(force = true)
    }
    OutlinedCajaTextoAutoAjustable(
        value = estadoTexto.value,
        onValueChange = { estadoTexto.onValueChange(it) },
        modifier = Modifier
            .fillMaxWidth()
            .visibleSobreTeclado(s.inputMinH + 16.dp),
        campoModifier = Modifier
            .focusRequester(focusRequester)
            .vioraKeyboard(
                idCampo = "registro_buscar_direccion",
                etiqueta = "Buscar dirección",
                valorActual = estadoTexto.value.text,
                modo = ModoTecladoViora.ALFANUMERICO,
                placeholder = "Calle, avenida o referencia",
                cerrarAlListo = true,
                alListo = cerrarTeclado,
                alCambiarValor = { estadoTexto.onTextoDirecto(it) }
            ),
        placeholder = "Escribe calle, avenida o referencia",
        iconoInicio = {
            Icon(
                Icons.Default.Search,
                null,
                tint = colores.textoSecundario,
                modifier = Modifier.size(20.dp)
            )
        },
        iconoFin = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { estadoTexto.onTextoDirecto("") }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Limpiar búsqueda",
                        tint = colores.textoTerciario,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else null,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onDone = { cerrarTeclado() }
        ),
        textStyle = TokensFarmadon.tipografia.cuerpo.copy(
            fontSize = 14.5.sp,
            color = colores.textoPrincipal
        ),
        placeholderStyle = TokensFarmadon.tipografia.cuerpoPequeno,
        placeholderColor = colores.textoTerciario,
        cursorColor = colores.textoPrincipal,
        containerColor = if (colores.esTemaClaro) colores.fondoBase else colores.cardBase,
        focusedBorderColor = colores.bordeEnfoque,
        unfocusedBorderColor = colores.bordeDefecto,
        shape = RoundedCornerShape(14.dp),
        minHeight = s.inputMinH,
        singleLine = true
    )
}
