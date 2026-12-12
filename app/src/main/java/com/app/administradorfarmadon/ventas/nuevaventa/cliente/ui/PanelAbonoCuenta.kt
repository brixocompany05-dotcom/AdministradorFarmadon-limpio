package com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Panel lateral del abono a la cuenta (patrón inspector iPadOS): nada de
 * diálogos flotantes en el flujo operativo. Se abre sobre el POS con la
 * cabecera y el pie fijos; el formulario rueda por dentro.
 */
@Composable
fun PanelAbonoCuenta(
    nombreCliente: String,
    numeroDocumento: String,
    saldoCentimos: Long,
    limiteCentimos: Long,
    proximoVencimientoMs: Long,
    metodosAbono: List<Pair<String, String>>,
    simboloMoneda: String,
    onCerrar: () -> Unit,
    onRegistrarAbono: suspend (montoCentimos: Long, metodoTipoId: String, metodoNombre: String) -> Result<Unit>
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 12.dp,
        modifier = Modifier
            .width(452.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cuenta del cliente",
                        style = EstiloApple.cuerpo.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1
                    )
                    Text(
                        text = "${nombreCliente.ifBlank { "Cliente" }} · $numeroDocumento",
                        style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onCerrar, modifier = Modifier.size(32.dp)) {
                    Icon(FeatherIcons.X, contentDescription = "Cerrar", tint = EstiloApple.textoSecundario)
                }
            }

            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                ContenidoRegistroAbono(
                    nombreCliente = nombreCliente,
                    numeroDocumento = numeroDocumento,
                    saldoCentimos = saldoCentimos,
                    limiteCentimos = limiteCentimos,
                    proximoVencimientoMs = proximoVencimientoMs,
                    metodosAbono = metodosAbono,
                    simboloMoneda = simboloMoneda,
                    onRegistrarAbono = onRegistrarAbono,
                    onRegistrado = onCerrar
                )
            }
        }
    }
}

/**
 * Formulario de abono compartido (panel POS y detalle en Cuentas por cobrar):
 * saldo sereno, monto, método y registro. Sin deuda no hay formulario:
 * nada que abonar, nada que registrar.
 */
@Composable
fun ContenidoRegistroAbono(
    nombreCliente: String,
    numeroDocumento: String,
    saldoCentimos: Long,
    limiteCentimos: Long,
    proximoVencimientoMs: Long,
    metodosAbono: List<Pair<String, String>>,
    simboloMoneda: String,
    onRegistrarAbono: suspend (montoCentimos: Long, metodoTipoId: String, metodoNombre: String) -> Result<Unit>,
    onRegistrado: () -> Unit = {}
) {
    val alcance = rememberCoroutineScope()
    var montoTexto by remember(numeroDocumento) { mutableStateOf("") }
    var metodoAbono by remember(numeroDocumento, metodosAbono) {
        mutableStateOf(
            metodosAbono.firstOrNull { it.first == "EFECTIVO" } ?: metodosAbono.firstOrNull()
        )
    }
    var procesando by remember { mutableStateOf(false) }
    var errorTexto by remember { mutableStateOf<String?>(null) }

    fun formatear(centimos: Long): String =
        "$simboloMoneda ${String.format(Locale.US, "%.2f", CuentaCorrienteReglas.montoDesdeCentimos(centimos))}"

    val montoAbonoCentimos = remember(montoTexto) {
        CuentaCorrienteReglas.centimosDesdeMonto(montoTexto.toDoubleOrNull() ?: 0.0)
    }
    val abonoValido = saldoCentimos > 0L && montoAbonoCentimos in 1..saldoCentimos && metodoAbono != null

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (saldoCentimos > 0L) "Debe hoy ${formatear(saldoCentimos)}" else "Sin deuda en esta sede",
                style = EstiloApple.cuerpo.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = EstiloApple.textoTitulo
            )
            val detalleSaldo = buildString {
                append("Límite ")
                append(if (limiteCentimos > 0L) formatear(limiteCentimos) else "sin tope")
                if (proximoVencimientoMs > 0L && saldoCentimos > 0L) {
                    val vence = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(proximoVencimientoMs))
                    append(" · Vence $vence")
                }
            }
            Text(
                text = detalleSaldo,
                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario)
            )
        }

        if (saldoCentimos <= 0L) {
            HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
            Text(
                text = "Esta cuenta está en cero: no hay nada que abonar.",
                style = EstiloApple.cuerpo.copy(color = EstiloApple.textoSecundario)
            )
        } else {
            val controllerVioraAbono = LocalVioraKeyboardController.current
            val focusManagerAbono = LocalFocusManager.current
            FDTextField(
                value = montoTexto,
                onValueChange = { nuevo ->
                    montoTexto = nuevo.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
                    errorTexto = null
                },
                label = "ABONO QUE PAGA HOY ($simboloMoneda)",
                placeholder = "0.00",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                alListo = {
                    controllerVioraAbono?.cerrar()
                    focusManagerAbono.clearFocus(force = true)
                },
                mostrarLimpiar = true,
                enabled = !procesando,
                modifier = Modifier.fillMaxWidth()
            )

            if (metodosAbono.size > 1) {
                Text(
                    text = "¿CÓMO PAGA?",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        color = EstiloApple.textoMuted
                    )
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    metodosAbono.forEach { (tipoId, nombre) ->
                        val seleccionado = metodoAbono?.first == tipoId
                        Surface(
                            onClick = { metodoAbono = tipoId to nombre },
                            enabled = !procesando,
                            shape = RoundedCornerShape(999.dp),
                            color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.10f) else EstiloApple.fondoPista,
                            border = BorderStroke(
                                0.5.dp,
                                if (seleccionado) EstiloApple.acento else EstiloApple.bordeTarjeta
                            )
                        ) {
                            Text(
                                text = nombre,
                                style = EstiloApple.auxiliar.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (seleccionado) EstiloApple.acento else EstiloApple.textoSecundario
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val metodo = metodoAbono ?: return@Button
                    procesando = true
                    errorTexto = null
                    alcance.launch {
                        val res = onRegistrarAbono(montoAbonoCentimos, metodo.first, metodo.second)
                        procesando = false
                        if (res.isSuccess) {
                            onRegistrado()
                        } else {
                            errorTexto = res.exceptionOrNull()?.message ?: "No se pudo registrar el abono."
                        }
                    }
                },
                enabled = abonoValido && !procesando,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EstiloApple.acento),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(
                    text = if (procesando) "Registrando…" else "Registrar abono",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, color = Color.White)
                )
            }
            Text(
                text = "El abono entra a la caja de este turno y al historial de la cuenta. El crédito del cliente solo lo ajusta el dueño en Configuración.",
                style = EstiloApple.auxiliar.copy(color = EstiloApple.textoMuted)
            )
        }

        if (errorTexto != null) {
            Text(
                text = errorTexto!!,
                style = EstiloApple.auxiliar.copy(fontWeight = FontWeight.SemiBold, color = EstiloApple.rojo)
            )
        }
    }
}
