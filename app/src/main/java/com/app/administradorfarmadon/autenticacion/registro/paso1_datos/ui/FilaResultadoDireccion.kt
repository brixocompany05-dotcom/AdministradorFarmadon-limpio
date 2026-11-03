package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import android.location.Address
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/** Una dirección encontrada: la principal arriba, el detalle abajo. */
@Composable
fun LazyItemScope.FilaResultadoDireccion(
    address: Address,
    query: String,
    onElegir: (Address) -> Unit
) {
    val colores = TokensFarmadon.colores
    val queryLower = query.lowercase()
    val addressLineLower = (address.getAddressLine(0) ?: "").lowercase()
    val isMzLt = queryLower.contains("mz") || queryLower.contains("lt") || addressLineLower.contains("mz") || addressLineLower.contains("lt")
    val esValida = address.thoroughfare != null || isMzLt

    val mainAddress = if (address.thoroughfare != null) {
        if (address.featureName != null && address.featureName != address.thoroughfare) {
            "${address.featureName}, ${address.thoroughfare}"
        } else {
            address.getAddressLine(0).split(",")[0]
        }
    } else {
        address.featureName ?: address.getAddressLine(0).split(",")[0]
    }

    val subAddress = listOfNotNull(
        address.subLocality,
        address.locality,
        address.subAdminArea
    ).distinct().joinToString(", ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onElegir(address)
            },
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
                    .background(
                        if (colores.esTemaClaro) colores.fondoBase else colores.textoPrincipal.copy(alpha = 0.06f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (esValida) Icons.Default.LocationOn else Icons.Default.Search,
                    null,
                    tint = colores.textoPrincipal,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mainAddress,
                    style = TokensFarmadon.tipografia.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                    color = colores.textoPrincipal
                )
                if (subAddress.isNotBlank()) {
                    Text(
                        text = subAddress,
                        style = TokensFarmadon.tipografia.cuerpoPequeno.copy(fontSize = 11.5.sp),
                        color = colores.textoSecundario
                    )
                }
            }
        }
    }
}
