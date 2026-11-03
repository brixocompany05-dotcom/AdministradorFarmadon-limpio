package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/** Sin match en el mapa: se guarda el texto y el pin se ajusta después. */
@Composable
fun ContenidoSinResultados(
    query: String,
    onUsarTexto: (String) -> Unit
) {
    val colores = TokensFarmadon.colores
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            "No encontramos esa dirección exacta en el mapa",
            style = TokensFarmadon.tipografia.cuerpoPequeno,
            color = colores.textoTerciario,
            textAlign = TextAlign.Center
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUsarTexto(query.trim()) },
            color = colores.cardElevada,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, colores.cardBorde)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(colores.textoPrincipal.copy(alpha = 0.08f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.CheckCircle, null, tint = colores.textoPrincipal, modifier = Modifier.size(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Usar \"${query.trim().take(36)}\" tal cual",
                        style = TokensFarmadon.tipografia.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                        color = colores.textoPrincipal
                    )
                    Text(
                        text = "Se guardará tu texto y podrás ajustar el pin en el mapa",
                        style = TokensFarmadon.tipografia.cuerpoPequeno.copy(fontSize = 11.5.sp),
                        color = colores.textoSecundario
                    )
                }
            }
        }
    }
}
