package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = s.inputMinH)
            .focusRequester(focusRequester),
        placeholder = {
            Text(
                "Escribe calle, avenida o referencia",
                color = colores.textoTerciario,
                style = TokensFarmadon.tipografia.cuerpoPequeno
            )
        },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                null,
                tint = colores.textoSecundario,
                modifier = Modifier.size(20.dp)
            )
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            keyboardType = KeyboardType.Text
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colores.textoPrincipal,
            unfocusedTextColor = colores.textoPrincipal,
            focusedBorderColor = colores.bordeEnfoque,
            unfocusedBorderColor = colores.bordeDefecto,
            focusedContainerColor = if (colores.esTemaClaro) colores.fondoBase else colores.cardBase,
            unfocusedContainerColor = if (colores.esTemaClaro) colores.fondoBase else colores.cardBase
        ),
        shape = RoundedCornerShape(14.dp),
        singleLine = true,
        textStyle = TokensFarmadon.tipografia.cuerpo.copy(fontSize = 14.5.sp)
    )
}
