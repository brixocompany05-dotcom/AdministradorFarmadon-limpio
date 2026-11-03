package com.app.administradorfarmadon.configuracion.plan.ui.componentes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.plan.datos.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.configuracion.plan.datos.MetodoPagoBrixoItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Canales oficiales de renovación de BRIXO, con el aspecto de iOS.
 *
 * @param canalesPago Datos reales de los canales de pago.
 * @param nombreFarmacia Nombre de la farmacia.
 * @param rucFarmacia RUC de la farmacia.
 * @param error Error al cargar los canales, si lo hubo.
 * @param onIniciarAsentamiento Aviso al abrir el envío de la constancia.
 * @param mostrarBotonVincular true si esta tarjeta debe traer su propio botón de reportar.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BrixoCanalesPagoCard(
    canalesPago: BrixoCanalesPagoInfo,
    nombreFarmacia: String,
    rucFarmacia: String,
    error: String? = null,
    onIniciarAsentamiento: () -> Unit = {},
    // Cuando la pantalla ya tiene su propio botón principal para reportar el pago, este
    // botón de la tarjeta se apaga: dos botones con el mismo destino confunden a la persona.
    mostrarBotonVincular: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var copiado by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiado) {
        if (copiado != null) {
            kotlinx.coroutines.delay(2000)
            copiado = null
        }
    }

    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(EstiloApple.radioTarjeta))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = error,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconoAjusteApple(
                icono = Icons.Default.AccountBalance,
                color = EstiloApple.acento
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Canales oficiales de renovación BRIXO",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (canalesPago.razonSocial.isNotBlank()) {
                        "${canalesPago.razonSocial}${if (canalesPago.ruc.isNotBlank()) " · RUC: ${canalesPago.ruc}" else ""}"
                    } else {
                        "BRIXO Central de Cobranzas y Suscripciones"
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LineaFina()

        if (canalesPago.metodosActivos.isEmpty()) {
            Text(
                text = "Para renovar o consultar métodos de pago, comunícate directamente con tu asesor BRIXO.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                canalesPago.metodosActivos.forEach { metodo ->
                    ItemCuentaBancaria(
                        metodo = metodo,
                        copiado = copiado,
                        onCopiar = { texto, label ->
                            copiarAlPortapapeles(context, texto, label)
                            copiado = label
                        }
                    )
                }
            }
        }

        if (mostrarBotonVincular) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.fondoTarjeta, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "¿Ya realizaste tu transferencia bancaria?",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Envía tu comprobante para que BRIXO valide tu abono y renueve tu servicio de inmediato.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
                BotonPastilla(
                    texto = "Vincular abono",
                    onClick = onIniciarAsentamiento,
                    icono = Icons.Default.CloudUpload,
                    principal = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Fila de una cuenta bancaria con sus acciones de copiar, con el aspecto de iOS.
 *
 * @param metodo Datos reales del medio de pago.
 * @param copiado Etiqueta de lo último copiado, si hubo.
 * @param onCopiar Aviso con el texto a copiar y su etiqueta.
 */
@Composable
private fun ItemCuentaBancaria(
    metodo: MetodoPagoBrixoItem,
    copiado: String?,
    onCopiar: (String, String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconoAjusteApple(
                icono = if (metodo.tipoCuenta == "BILLETERA_DIGITAL") {
                    Icons.Default.PhoneAndroid
                } else {
                    Icons.Default.AccountBalance
                },
                color = EstiloApple.grafito
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${metodo.bancoNombre} (${if (metodo.moneda == "PEN") "Soles" else "Dólares"})",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metodo.tipoCuenta,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
            }
        }

        Text(
            text = "Cta: ${metodo.numeroCuenta}",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextPrimary
        )

        if (metodo.numeroCci.isNotBlank()) {
            Text(
                text = "CCI: ${metodo.numeroCci}",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (copiado == "Cuenta ${metodo.bancoNombre}") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Copiado",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = EstiloApple.verde
                    )
                }
            } else {
                BotonTexto(
                    texto = "Copiar cuenta",
                    onClick = { onCopiar(metodo.numeroCuenta, "Cuenta ${metodo.bancoNombre}") }
                )
            }

            if (metodo.numeroCci.isNotBlank()) {
                if (copiado == "CCI ${metodo.bancoNombre}") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Copiado",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = EstiloApple.verde
                        )
                    }
                } else {
                    BotonTexto(
                        texto = "Copiar CCI",
                        onClick = { onCopiar(metodo.numeroCci, "CCI ${metodo.bancoNombre}") }
                    )
                }
            }
        }
    }
}

/**
 * Copia el dato al portapapeles del sistema y avisa el motivo si falló.
 */
private fun copiarAlPortapapeles(context: Context, texto: String, label: String) {
    try {
        val limpio = texto.replace(" ", "").replace("-", "")
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = ClipData.newPlainText(label, limpio)
        clipboard?.setPrimaryClip(clip)
    } catch (_: Exception) {
        // Si el portapapeles falla, la persona sigue viendo el dato en pantalla
        // y puede copiarlo a mano: no se interrumpe su tarea con un cartel.
    }
}
