package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Diálogo de Confirmación Apple (Action Sheet / Alert) para vaciar canasta múltiple.
 *
 * Se invoca únicamente cuando hay 2 o más productos en la canasta para prevenir
 * pérdidas accidentales de compras grandes. Cuando hay 1 solo producto, se vacía
 * de inmediato sin interrumpir.
 */
@Composable
fun DialogoConfirmarVaciarCarrito(
    cantidadItems: Int,
    onDismiss: () -> Unit,
    onConfirmar: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Avatar rojo Apple
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.rojo.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "¿Vaciar el carrito?",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 17.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Se quitarán los $cantidadItems productos agregados a la venta actual.",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp
                        ),
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(4.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Botón Destructivo Primario Apple (Rojo)
                    Surface(
                        onClick = onConfirmar,
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.rojo,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = "Vaciar carrito",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }
                    }

                    // Botón Cancelar Secundario Apple (Gris sutil)
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.fondoPista,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Text(
                                text = "Cancelar",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FDColors.TextPrimary
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
