package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DialogoModificarCantidad(
    item: ItemVenta,
    stockMaximo: Int? = null,
    simboloMoneda: String,
    onDismiss: () -> Unit,
    onConfirmar: (Int) -> Unit
) {
    var cantidadTexto by remember { mutableStateOf("${item.cantidad}") }
    val focusRequester = remember { FocusRequester() }
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current
    val cantNum = cantidadTexto.trim().toIntOrNull() ?: 0
    val excedeMax = stockMaximo != null && cantNum > stockMaximo
    val cantidadValida = cantNum > 0 && !excedeMax
    val confirmarDesdeTeclado = {
        controllerViora?.cerrar()
        focusManager.clearFocus(force = true)
        if (cantidadValida) onConfirmar(cantNum)
    }

    LaunchedEffect(Unit) {
        delay(100)
        try { focusRequester.requestFocus() } catch (_: Exception) {}
    }

    POSSideSheet(
        visible = true,
        onClose = onDismiss,
        titulo = "Modificar Cantidad",
        subtitulo = "${item.nombreProducto} (${item.presentacionNombre})",
        ancho = 560.dp,
        acciones = {
            BotonPastilla(
                texto = "Cancelar",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            BotonPastilla(
                texto = "Aceptar",
                onClick = {
                    if (cantidadValida) onConfirmar(cantNum)
                },
                principal = true,
                habilitado = cantidadValida,
                modifier = Modifier.weight(1.3f)
            )
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    color = EstiloApple.fondoCampo,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Precio unitario:", style = FDType.Caption, color = FDColors.TextSecondary)
                        Text("$simboloMoneda ${String.format(Locale.US, "%.2f", item.precioUnitario)}", style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold))
                    }
                }

                FDTextField(
                    value = cantidadTexto,
                    onValueChange = { if (it.all { c -> c.isDigit() }) cantidadTexto = it },
                    label = "Cantidad",
                    placeholder = "1",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    focusRequester = focusRequester,
                    alListo = confirmarDesdeTeclado,
                    mostrarLimpiar = true,
                    modifier = Modifier
                        .onKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown && (keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)) {
                                if (cantidadValida) {
                                    onConfirmar(cantNum)
                                    true
                                } else false
                            } else false
                        }
                )

                if (stockMaximo != null) {
                    Text(
                        text = if (excedeMax) "Supera el stock disponible ($stockMaximo unidades)" else "Stock disponible: $stockMaximo unidades",
                        style = FDType.Caption.copy(
                            color = if (excedeMax) FDColors.Error else FDColors.TextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    )
}
