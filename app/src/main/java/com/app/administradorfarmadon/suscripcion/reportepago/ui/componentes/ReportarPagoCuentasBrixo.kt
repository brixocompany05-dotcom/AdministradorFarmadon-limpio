package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DatoFilaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.MetodoPagoBrixoItem

/**
 * Cuentas oficiales de BRIXO donde la farmacia debe pagar, con el aspecto de
 * Ajustes de iOS.
 *
 * Sin cuentas muestra un aviso honesto con el siguiente paso; con cuentas
 * presenta un visor compacto (píldoras + detalle del elegido) que ocupa lo mismo
 * con 2 o con 20 métodos, en teléfono, tablet y escritorio.
 *
 * @param canalesPago canales publicados por BRIXO para el país de la farmacia.
 * @param onUsarBanco recibe el banco que la persona confirma haber usado desde la ficha.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoCuentasBrixo(
    canalesPago: BrixoCanalesPagoInfo,
    bancoSeleccionado: String = "",
    onSeleccionarBanco: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (canalesPago.metodosActivos.isEmpty()) {
        CuentasVacias(
            canalesPago = canalesPago,
            modifier = modifier
        )
    } else {
        CuentasVisorMetodos(
            metodos = canalesPago.metodosActivos,
            bancoSeleccionado = bancoSeleccionado,
            onSeleccionarBanco = onSeleccionarBanco,
            modifier = modifier
        )
    }
}

/**
 * Aviso honesto cuando BRIXO aún no publicó cuentas para el país.
 *
 * Explica qué pasa y qué hacer (WhatsApp o asesor), no un hueco muerto.
 *
 * @param canalesPago canales (vacíos) con los datos de contacto de cobranzas.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
private fun CuentasVacias(
    canalesPago: BrixoCanalesPagoInfo,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Aún no hay cuentas para tu país",
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary
        )
        Text(
            text = if (canalesPago.whatsappCobranzas.isNotBlank()) {
                "BRIXO todavía no publicó las cuentas donde depositar en tu país. " +
                    "Escríbeles por WhatsApp para que las activen."
            } else {
                "BRIXO todavía no publicó las cuentas donde depositar en tu país. " +
                    "Contacta a tu asesor para que las activen."
            },
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary
        )
    }
}

/**
 * Visor compacto de métodos de pago: píldoras para elegir y detalle del elegido.
 *
 * Ocupa lo mismo con 2 o con 20 métodos: la lista larga se vuelve una fila de
 * píldoras y una sola ficha legible. La selección arranca en el primer método
 * porque esto es un visor (qué miro), no una decisión; la decisión de qué banco
 * se usó vive en el selector del formulario, que arranca en blanco.
 *
 * @param metodos métodos activos publicados por BRIXO (nunca vacío aquí).
 * @param onUsarBanco recibe el banco confirmado desde la ficha del elegido.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
private fun CuentasVisorMetodos(
    metodos: List<MetodoPagoBrixoItem>,
    bancoSeleccionado: String,
    onSeleccionarBanco: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var indiceSeleccionado by remember(metodos, bancoSeleccionado) {
        mutableStateOf(
            metodos.indexOfFirst { it.bancoNombre.equals(bancoSeleccionado, ignoreCase = true) }
                .coerceAtLeast(0)
        )
    }
    val elegido = metodos.getOrElse(indiceSeleccionado) { metodos.first() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (metodos.size > 1) {
            SelectorMetodosChips(
                metodos = metodos,
                indiceSeleccionado = indiceSeleccionado,
                onElegir = { i ->
                    indiceSeleccionado = i
                    onSeleccionarBanco(metodos[i].bancoNombre)
                }
            )
        }
        DetalleMetodoPago(metodo = elegido)
    }
}

/**
 * Fila deslizable de píldoras con los bancos disponibles.
 *
 * La píldora elegida se pinta de azul de iOS; las demás quedan grises. Una
 * sola línea de alto fijo en teléfono, tablet y escritorio.
 *
 * @param metodos métodos a mostrar como píldoras.
 * @param indiceSeleccionado posición de la píldora marcada.
 * @param onElegir recibe la posición tocada por la persona.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
private fun SelectorMetodosChips(
    metodos: List<MetodoPagoBrixoItem>,
    indiceSeleccionado: Int,
    onElegir: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(metodos.size) { i ->
            val metodo = metodos[i]
            val elegido = i == indiceSeleccionado
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (elegido) EstiloApple.fondoPista else EstiloApple.fondoTarjeta)
                    .border(
                        BorderStroke(
                            0.5.dp,
                            if (elegido) EstiloApple.acento.copy(alpha = 0.45f) else FDColors.Border
                        ),
                        RoundedCornerShape(50)
                    )
                    .clickable { onElegir(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = metodo.bancoNombre.ifBlank { "Cuenta ${i + 1}" },
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = if (elegido) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (elegido) FDColors.TextPrimary else FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Ficha con los datos del método elegido: banco, cuenta, CCI y titular.
 *
 * Cada dato copiable lleva su botón; si un dato viene vacío se muestra un guion
 * y su botón se apaga (jamás se copia un vacío). Titular y CCI solo aparecen si
 * existen.
 *
 * @param metodo método elegido en las píldoras.
 * @param onUsarBanco recibe el banco cuando la persona confirma "Usé este banco".
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
private fun DetalleMetodoPago(
    metodo: MetodoPagoBrixoItem,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val tipoHumano = metodo.tipoCuenta
            .replace("_", " ")
            .lowercase()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        val subtitulo = tipoHumano
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = metodo.bancoNombre.ifBlank { "Cuenta BRIXO" },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            if (subtitulo.isNotBlank()) {
                Text(
                    text = "· $subtitulo",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1
                )
            }
        }

        FilaDatoCopiable(
            etiqueta = "Cuenta",
            valor = metodo.numeroCuenta
        )
        if (metodo.numeroCci.isNotBlank()) {
            FilaDatoCopiable(
                etiqueta = "CCI",
                valor = metodo.numeroCci
            )
        }
        if (metodo.titular.isNotBlank()) {
            FilaDatoCopiable(
                etiqueta = "Titular",
                valor = metodo.titular,
                conCopiar = false
            )
        }
    }
}

/**
 * Fila de un dato con su botón de copiar.
 *
 * Copia el valor limpio (sin espacios ni guiones) y confirma con un aviso
 * corto en la propia fila. Sin valor muestra un guion y el botón se apaga:
 * nunca se copia un vacío.
 *
 * @param etiqueta nombre corto del dato (Cuenta, CCI, Titular).
 * @param valor dato a mostrar y copiar.
 * @param conCopiar si muestra el botón (el titular es solo lectura).
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
private fun FilaDatoCopiable(
    etiqueta: String,
    valor: String,
    conCopiar: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hayValor = valor.isNotBlank()
    val puedeCopiar = conCopiar && hayValor
    var copiado by remember { mutableStateOf(false) }

    LaunchedEffect(copiado) {
        if (copiado) {
            kotlinx.coroutines.delay(2000)
            copiado = false
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.tituloGrupo.copy(fontSize = 9.sp),
            color = FDColors.TextSecondary,
            modifier = Modifier.width(48.dp)
        )
        Text(
            text = if (hayValor) valor else "—",
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (hayValor) FDColors.TextPrimary else FDColors.TextTertiary,
            modifier = Modifier.weight(1f)
        )
        if (conCopiar) {
            if (copiado) {
                Text(
                    text = "Copiado",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = EstiloApple.verde
                )
            } else {
                BotonTexto(
                    texto = "Copiar",
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val limpio = valor.replace(" ", "").replace("-", "")
                        clipboard?.setPrimaryClip(ClipData.newPlainText(etiqueta, limpio))
                        copiado = true
                    },
                    color = if (puedeCopiar) FDColors.TextSecondary else FDColors.TextTertiary
                )
            }
        }
    }
}
