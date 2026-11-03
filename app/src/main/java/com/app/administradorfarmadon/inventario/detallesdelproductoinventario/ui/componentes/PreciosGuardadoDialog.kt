package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDLottieFeedback
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Aviso de guardado de la política de precios, con la tarjetas de iOS.
 *
 * Tres estados con palabras claras y una sola acción principal:
 * - Guardando: se explica qué se está sincronizando.
 * - Éxito: se confirma que la política quedó actualizada.
 * - Error: se dice la causa real y se ofrecen dos salidas claras.
 *
 * @param estadoGuardado Estado actual del guardado.
 * @param mensajeError Causa real del fallo, ya traducida a palabras simples.
 * @param productoNombre Nombre del producto, para confirmar en el éxito.
 * @param presentacionesCount Cuántas presentaciones se sincronizan.
 * @param onDismiss Cierra el aviso sin hacer nada más.
 * @param onReintentar Reintenta el guardado con la misma identidad.
 * @param onVerFresco Recarga el precio real del servidor (cuando hubo choque).
 * @param modifier Modificador del contenedor.
 */
@Composable
internal fun PreciosGuardadoDialog(
    estadoGuardado: EstadoGuardadoPrecios,
    mensajeError: String,
    productoNombre: String,
    presentacionesCount: Int,
    onDismiss: () -> Unit,
    onReintentar: () -> Unit,
    onVerFresco: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (estadoGuardado == EstadoGuardadoPrecios.INACTIVO) return

    Dialog(
        onDismissRequest = {
            if (estadoGuardado == EstadoGuardadoPrecios.ERROR) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = estadoGuardado == EstadoGuardadoPrecios.ERROR,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 12.dp,
            modifier = modifier.width(360.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (estadoGuardado) {
                    EstadoGuardadoPrecios.GUARDANDO -> {
                        FDLottieFeedback(
                            resId = R.raw.anim_guardando,
                            isLoop = true,
                            size = 96.dp
                        )
                        Text(
                            text = "Guardando precios…",
                            style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                            color = FDColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Sincronizando $presentacionesCount presentaciones en la nube.",
                            style = EstiloApple.cuerpoPequeno,
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    EstadoGuardadoPrecios.EXITO -> {
                        FDLottieFeedback(
                            resId = R.raw.anim_exito,
                            isLoop = false,
                            size = 96.dp
                        )
                        Text(
                            text = "Precios guardados",
                            style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                            color = EstiloApple.verde,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "La política comercial de «$productoNombre» está actualizada.",
                            style = EstiloApple.cuerpoPequeno,
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    EstadoGuardadoPrecios.ERROR -> {
                        FDLottieFeedback(
                            resId = R.raw.anim_error,
                            isLoop = false,
                            size = 96.dp
                        )
                        Text(
                            text = "No se pudo guardar",
                            style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                            color = EstiloApple.rojo,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = mensajeError.ifBlank { "Ocurrió un error inesperado al sincronizar con el servidor." },
                            style = EstiloApple.cuerpoPequeno,
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )

                        val esConflictoVigencia = mensajeError.contains("ya no es vigente", ignoreCase = true) ||
                            mensajeError.contains("mientras editabas", ignoreCase = true)

                        if (esConflictoVigencia && onVerFresco != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BotonPastilla(
                                    texto = "Seguir editando",
                                    onClick = { onDismiss() },
                                    modifier = Modifier.weight(1f)
                                )
                                BotonPastilla(
                                    texto = "Ver precio fresco",
                                    onClick = { onVerFresco() },
                                    principal = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BotonPastilla(
                                    texto = "Cerrar",
                                    onClick = { onDismiss() },
                                    modifier = Modifier.weight(1f)
                                )
                                BotonPastilla(
                                    texto = "Reintentar",
                                    onClick = { onReintentar() },
                                    principal = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    EstadoGuardadoPrecios.INACTIVO -> Unit
                }
            }
        }
    }
}
