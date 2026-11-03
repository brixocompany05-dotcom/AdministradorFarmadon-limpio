package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes.IslaDinamicaTipoProductoApple
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EstadoGuardadoEdicion

/**
 * 🍏 CABECERA MODAL DE EDICIÓN ESTILO APPLE IPADOS (IDÉNTICA A CREAR PRODUCTO).
 *
 * Características:
 * - Botón "Cancelar" en pastilla ergonómica suave a la izquierda.
 * - Isla Dinámica centralizada para alternar entre 'Producto General' y 'Ficha Médica'.
 * - Botón "Guardar cambios" en pastilla azul Apple con icono de check a la derecha.
 *
 * @param onCerrar Solicita salir de la ficha.
 * @param estado Estado actual de la edición.
 * @param mostrarGuardar true cuando la acción principal se ubica en la cabecera.
 * @param onGuardar Solicita guardar los cambios.
 * @param onCambiarModoMedicamento Alterna el modo del producto.
 */
@Composable
fun CabeceraEditarProductoApple(
    onCerrar: () -> Unit,
    estado: EditarProductoUiState,
    mostrarGuardar: Boolean,
    onGuardar: () -> Unit,
    onCambiarModoMedicamento: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val guardando = estado.estadoGuardado == EstadoGuardadoEdicion.GUARDANDO
    val botonHabilitado = !guardando

    Surface(
        color = EstiloApple.fondoTarjeta,
        shadowElevation = 0.5.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Botón Cancelar píldora suave iPadOS
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EstiloApple.fondoAgrupado,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(enabled = !guardando) { onCerrar() }
                    .semantics { contentDescription = "Cancelar y salir" }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Cancelar",
                        style = FDType.Body.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = FDColors.TextPrimary
                        )
                    )
                }
            }

            // Centro: Selector de tipo de ficha estilo Isla Dinámica (Apple Dynamic Island)
            IslaDinamicaTipoProductoApple(
                esMedicamento = estado.esMedicamento,
                onCambiarModo = onCambiarModoMedicamento
            )

            // Botón Guardar Apple
            if (mostrarGuardar) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (botonHabilitado) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.5f),
                    shadowElevation = if (botonHabilitado) 3.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = botonHabilitado) { onGuardar() }
                        .bounceClick()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (guardando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = if (guardando) "Guardando..." else "Guardar cambios",
                            style = FDType.Body.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(80.dp))
            }
        }
    }
}
