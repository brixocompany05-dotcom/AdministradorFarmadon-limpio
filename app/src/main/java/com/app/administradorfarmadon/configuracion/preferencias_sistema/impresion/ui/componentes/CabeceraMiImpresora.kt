package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.*

/** Encabezado: quién es mi impresora + insignia LISTA (solo pinta). */
@Composable
fun EncabezadoMiImpresora(nombreMio: String, configurada: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(FDShapes.Small)
                .background(
                    if (configurada) FDColors.Primary.copy(alpha = 0.12f)
                    else FDColors.Surface
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Print,
                contentDescription = null,
                tint = if (configurada) FDColors.Primary else FDColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (configurada) "Mi impresora: $nombreMio" else "Mi impresora de esta caja",
                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                color = FDColors.TextPrimary
            )
            Text(
                if (configurada) "Asignada a esta caja para tickets y etiquetas."
                else "Toca Buscar y elige la impresora de esta caja.",
                style = FDType.Caption, color = FDColors.TextSecondary, lineHeight = 16.sp
            )
        }
        AnimatedVisibility(
            visible = configurada,
            enter = scaleIn() + fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                color = FDColors.Success.copy(alpha = 0.12f), shape = FDShapes.Full,
                border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.3f))
            ) {
                Text(
                    "ASIGNADA", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Success
                )
            }
        }
    }
}

/** Único ajuste: ancho del papel, sin tecnicismos (solo pinta). */
@Composable
fun SelectorPapel(anchoMm: Int, onAncho: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Papel:", style = FDType.Caption, color = FDColors.TextSecondary)
        listOf(80, 58).forEach { mm ->
            FilterChip(
                selected = anchoMm == mm,
                onClick = { onAncho(mm) },
                label = { Text("$mm mm") }
            )
        }
    }
}

/** Botón principal de búsqueda (solo pinta). */
@Composable
fun BotonBuscar(buscando: Boolean, habilitado: Boolean, onBuscar: () -> Unit) {
    Button(
        onClick = onBuscar,
        modifier = Modifier.fillMaxWidth(),
        enabled = habilitado
    ) {
        Icon(Icons.AutoMirrored.Filled.BluetoothSearching, null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (buscando) "Buscando…" else "Buscar impresora")
    }
}

/** Fila de progreso con salida (solo pinta). */
@Composable
fun FilaBuscando(onDetener: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FDColors.Primary
        )
        Text("Buscando cerca de esta caja…", style = FDType.Caption, color = FDColors.TextSecondary)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onDetener) { Text("Detener") }
    }
}
