package com.app.administradorfarmadon.compras.saldoafavor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.ChevronUp
import compose.icons.feathericons.CreditCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.saldoafavor.SaldoAFavorLiquidacion
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.CreditoDisponibleNota
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import java.util.Locale

/**
 * Recuerda con calma que el proveedor nos debe dinero y ofrece aplicarlo como
 * descuento en esta factura, con la liquidación en vivo (total − saldo = a pagar).
 *
 * Usa una sola pieza de color suave (sin borde ni tarjeta dentro de tarjeta) para
 * que se lea como una nota del sistema y no como otro formulario.
 *
 * @param liquidacion Cálculo canónico del saldo a favor de esta factura.
 * @param usar Indica si la persona decidió aplicarlo.
 * @param onUsarChange Aviso al activar o desactivar el descuento.
 * @param simboloMoneda Símbolo del contrato del negocio (F3).
 * @param soloLectura Cuando es true el interruptor no responde.
 * @param modifier Modificador externo.
 */
@Composable
fun SaldoAFavorBanner(
    liquidacion: SaldoAFavorLiquidacion,
    usar: Boolean,
    onUsarChange: (Boolean) -> Unit,
    simboloMoneda: String,
    soloLectura: Boolean = false,
    /** Verdadero cuando la entrega ya tiene un comprobante formal donde aplicarlo. */
    aplicable: Boolean = true,
    /** Verdadero cuando la persona activó el descuento pero aún falta escribir el N° de comprobante. */
    esperandoComprobante: Boolean = false,
    /** Explicación honesta de por qué todavía no se puede aplicar. */
    motivoNoAplicable: String = "",
    /** Notas y devoluciones que formaron el saldo; se muestran sin secretos. */
    creditos: List<CreditoDisponibleNota> = emptyList(),
    /** Monto que se paga hoy; si es nulo, se usa el neto de la factura. */
    montoAPagar: Double? = null,
    modifier: Modifier = Modifier
) {
    if (liquidacion.disponible <= 0.01) return
    var verDetalle by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.fondoPista)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = FeatherIcons.CreditCard,
                contentDescription = null,
                tint = if (usar && esperandoComprobante) EstiloApple.ambar else FDColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Este proveedor tiene $simboloMoneda " +
                        String.format(Locale.US, "%.2f", liquidacion.disponible) + " a favor",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = when {
                        usar && esperandoComprobante && motivoNoAplicable.isNotBlank() -> motivoNoAplicable
                        !aplicable && motivoNoAplicable.isNotBlank() -> motivoNoAplicable
                        else -> "Es dinero que nos debe. Puedes usarlo como descuento en esta factura."
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
            val saldoActivo = usar && (aplicable || esperandoComprobante)
            InterruptorApple(
                activo = saldoActivo,
                enabled = !soloLectura && (aplicable || esperandoComprobante),
                onToggle = {
                    if (!soloLectura && (aplicable || esperandoComprobante)) onUsarChange(!saldoActivo)
                }
            )
        }

        // El detalle está disponible SIEMPRE, incluso con el interruptor
        // apagado: la persona decide con la historia a la vista, no a ciegas.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { verDetalle = !verDetalle }
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (verDetalle) {
                    "Ocultar el detalle"
                } else {
                    "Ver de dónde viene este saldo"
                },
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextSecondary
            )
            Icon(
                imageVector = if (verDetalle) {
                    FeatherIcons.ChevronUp
                } else {
                    FeatherIcons.ChevronDown
                },
                contentDescription = null,
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        if (verDetalle) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 190.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (creditos.isEmpty()) {
                    Text(
                        text = "Crédito anterior registrado por administración. " +
                            "No tiene una nota de origen disponible.",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                        color = FDColors.TextSecondary
                    )
                } else {
                    creditos.forEach { credito ->
                        DetalleCreditoFila(
                            credito = credito,
                            simboloMoneda = simboloMoneda
                        )
                    }
                }
                Text(
                    text = if (!aplicable) {
                        "El saldo queda intacto hasta que registres el comprobante."
                    } else {
                        "Solo se descuenta si activas el interruptor y guardas la recepción."
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                    color = FDColors.TextTertiary
                )
            }
        }

        if (usar && aplicable) {
            SeparadorFino()
            FilaBanner(
                etiqueta = "Total de la factura",
                valor = "$simboloMoneda " + String.format(Locale.US, "%.2f", liquidacion.totalFactura),
                colorValor = FDColors.TextPrimary
            )
            FilaBanner(
                etiqueta = "Saldo a favor aplicado",
                valor = "− $simboloMoneda " + String.format(Locale.US, "%.2f", liquidacion.aplicado),
                colorValor = EstiloApple.verde
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total a pagar",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "$simboloMoneda " + String.format(
                        Locale.US,
                        "%.2f",
                        montoAPagar ?: liquidacion.netoAPagar
                    ),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = FDColors.TextPrimary
                )
            }
            Text(
                text = "Se aplica al guardar la recepción. Si sales sin guardar, el saldo queda intacto.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}

/**
 * Fila del detalle: qué nota formó el saldo, de qué factura, cuándo y quién.
 *
 * Muestra el monto original y lo ya usado o ajustado para que nadie tenga que
 * adivinar por qué la nota dice un número y el saldo disponible dice otro.
 *
 * @param credito Nota o crédito disponible con su origen.
 * @param simboloMoneda Símbolo del contrato del negocio.
 */
@Composable
private fun DetalleCreditoFila(
    credito: CreditoDisponibleNota,
    simboloMoneda: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = credito.numeroDocumento.ifBlank { "Nota de crédito" },
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Text(
                text = "$simboloMoneda " +
                    String.format(Locale.US, "%.2f", credito.montoDisponible),
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = EstiloApple.verde,
                maxLines = 1
            )
        }

        val origen = buildList {
            if (credito.facturaOrigen.isNotBlank()) add("Factura ${credito.facturaOrigen}")
            if (credito.fechaLegible.isNotBlank()) add(credito.fechaLegible)
            if (credito.usuarioNombre.isNotBlank()) add(credito.usuarioNombre)
        }.joinToString(" · ")
        if (origen.isNotBlank()) {
            Text(
                text = origen,
                style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                color = FDColors.TextTertiary
            )
        }

        val ajustado = credito.montoOriginal - credito.montoDisponible
        if (ajustado > 0.001) {
            Text(
                text = "Nota original $simboloMoneda " +
                    String.format(Locale.US, "%.2f", credito.montoOriginal) +
                    " · ya usado o ajustado $simboloMoneda " +
                    String.format(Locale.US, "%.2f", ajustado),
                style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

/**
 * Fila clave-valor de la liquidación del saldo a favor.
 *
 * @param etiqueta Concepto que se explica.
 * @param valor Monto ya formateado con su símbolo.
 * @param colorValor Color del monto según su papel (neutro o ahorro).
 */
@Composable
private fun FilaBanner(etiqueta: String, valor: String, colorValor: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colorValor
        )
    }
}
