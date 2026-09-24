package com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemChecklistApertura

/**
 * Barra mínima del checklist: una sola línea sobria con lo que falta.
 * Seria y sin colores: un punto, un texto, un "Ver".
 */
@Composable
fun ChecklistAperturaBarra(
    pendientes: List<ItemChecklistApertura>,
    onVer: () -> Unit
) {
    if (pendientes.isEmpty()) return
    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .clickable { onVer() }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(FDColors.TextSecondary)
            )
            Text(
                text = if (pendientes.size == 1) "Te falta 1 para cobrar" else "Te faltan ${pendientes.size} para cobrar",
                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                color = FDColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Ver",
                style = FDType.Caption.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary)
            )
        }
    }
}

/**
 * Lámina flotante del checklist: tapa los paneles con un velo y muestra SOLO
 * lo que falta para operar, un punto por check, sin colores revueltos. Al
 * recogerse (X, velo, botón o atrás) los paneles reaparecen intactos.
 */
@Composable
fun ChecklistAperturaOverlay(
    pendientes: List<ItemChecklistApertura>,
    onRecoger: () -> Unit,
    onNavigate: ((String) -> Unit)? = null
) {
    if (pendientes.isEmpty()) return
    BackHandler(onBack = onRecoger)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FDColors.Surface.copy(alpha = 0.85f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onRecoger() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = FDColors.Surface,
            shape = FDShapes.Large,
            border = BorderStroke(1.dp, FDColors.Border),
            shadowElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(20.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { }
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Para cobrar te falta",
                        style = FDType.Heading3.copy(fontWeight = FontWeight.Black, fontSize = 16.sp),
                        color = FDColors.TextPrimary
                    )
                    TextButton(onClick = onRecoger) {
                        Text("Recoger", style = FDType.Caption.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary))
                    }
                }
                pendientes.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(FDColors.TextSecondary)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.titulo,
                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp, color = FDColors.TextPrimary)
                            )
                            Text(
                                item.detalle,
                                style = FDType.Caption.copy(fontSize = 11.5.sp, color = FDColors.TextSecondary)
                            )
                        }
                        if (item.rutaNavegacion != null && item.textoAccion != null && onNavigate != null) {
                            Button(
                                onClick = { onNavigate(item.rutaNavegacion) },
                                shape = FDShapes.Small,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FDColors.Primary,
                                    contentColor = FDColors.PrimaryText
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    item.textoAccion,
                                    style = FDType.Caption.copy(fontWeight = FontWeight.Bold, color = FDColors.PrimaryText)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
