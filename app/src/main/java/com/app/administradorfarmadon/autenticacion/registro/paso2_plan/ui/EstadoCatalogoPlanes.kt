package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises

/**
 * FALLO DE LECTURA: la causa real + camino de recuperación.
 * Jamás se disfraza de "no hay planes publicados".
 */
@Composable
fun ErrorLecturaCatalogo(mensaje: String, onReintentar: () -> Unit, s: MedidaAdaptativa) {
    Column(
        modifier = Modifier.padding(s.gapXXLarge).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.gapMedium)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .alpha(0.9f),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Warning,
                null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(36.dp)
            )
        }
        Text(
            "No pudimos leer el catálogo de planes",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            mensaje,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        BotonPastilla(
            texto = "Reintentar",
            onClick = onReintentar,
            principal = true,
            modifier = Modifier.heightIn(min = 44.dp)
        )
    }
}

/** Catálogo sano pero vacío para el país: verdad, sin inventar planes. */
@Composable
fun CatalogoVacio(paisNombre: String, s: MedidaAdaptativa) {
    Column(
        modifier = Modifier.padding(s.gapXXLarge).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(s.gapMedium)
    ) {
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Warning,
                null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(36.dp)
            )
        }
        val paisEtiqueta = if (paisNombre.isBlank()) "tu país"
        else CatalogoPaises.nombreLegible(paisNombre)
        Text(
            "Aún no hay planes publicados para $paisEtiqueta.\n" +
                "La central de BRIXO los habilitará pronto. Vuelve a intentarlo más tarde.",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium
            ),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
