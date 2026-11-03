package com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida
import java.util.Locale

/**
 * Diálogo Apple para resolver el conflicto al reanudar una venta en pausa
 * cuando el carrito actual ya contiene productos agregados.
 *
 * Ofrece dos caminos transparentes:
 * 1. Añadir los productos de la pausa al carrito actual (fusión).
 * 2. Descartar el carrito actual y cargar la pausa.
 */
@Composable
fun DialogoConflictoReanudacion(
    ventaSuspendida: VentaSuspendida,
    itemsCarritoActual: Int,
    totalCarritoActual: Double,
    simboloMoneda: String,
    estaProcesando: Boolean = false,
    onDismiss: () -> Unit,
    onVaciarYReanudar: () -> Unit,
    onAnadirACarrito: () -> Unit
) {
    Dialog(
        onDismissRequest = { if (!estaProcesando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 24.dp,
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cabecera Apple con icono ámbar y botón cerrar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.ambar.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reanudar Venta en Pausa",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = "Ya tienes productos en el mostrador actual",
                            style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                            color = EstiloApple.textoSecundario
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        enabled = !estaProcesando,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Resumen comparativo en Inset Card
                Surface(
                    color = EstiloApple.fondoPista.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Carrito actual",
                                style = EstiloApple.cuerpo.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.textoSecundario
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "$itemsCarritoActual productos",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                "$simboloMoneda ${String.format(Locale.US, "%.2f", totalCarritoActual)}",
                                style = EstiloApple.cuerpo.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.acento
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(38.dp)
                                .background(EstiloApple.bordeTarjeta)
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "Venta en espera",
                                style = EstiloApple.cuerpo.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.textoSecundario
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${ventaSuspendida.items.size} productos",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                "$simboloMoneda ${String.format(Locale.US, "%.2f", ventaSuspendida.total)}",
                                style = EstiloApple.cuerpo.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = EstiloApple.acento
                            )
                        }
                    }
                }

                Text(
                    text = "¿Cómo deseas continuar con esta venta?",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.textoTitulo
                )

                // Opción 1: Añadir al carrito actual
                Surface(
                    onClick = { if (!estaProcesando) onAnadirACarrito() },
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.4f)),
                    enabled = !estaProcesando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.acento.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddShoppingCart,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Añadir a la venta actual",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                                color = if (estaProcesando) EstiloApple.textoMuted else EstiloApple.acento
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Une los productos de la venta pausada sumándolos al mostrador actual.",
                                style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                }

                // Opción 2: Descartar el carrito actual y reanudar
                Surface(
                    onClick = { if (!estaProcesando) onVaciarYReanudar() },
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    enabled = !estaProcesando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.rojo.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = EstiloApple.rojo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Descartar carrito actual y reanudar",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                                color = if (estaProcesando) EstiloApple.textoMuted else EstiloApple.rojo
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Borra los $itemsCarritoActual productos de ahora y carga únicamente la venta pausada.",
                                style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                }

                // Botón Volver
                TextButton(
                    onClick = onDismiss,
                    enabled = !estaProcesando,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Text(
                        "Volver sin cambios",
                        style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.textoSecundario
                    )
                }
            }
        }
    }
}
