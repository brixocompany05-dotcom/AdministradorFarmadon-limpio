package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.rememberCampoTextoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraAccionLoteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.BloqueoContrato
import compose.icons.FeatherIcons
import compose.icons.feathericons.CheckCircle
import kotlinx.coroutines.delay
import java.util.Locale

/** Motivos cerrados para corregir el costo: un toque, sin pelear con el teclado. */
private val MOTIVOS_CORRECCION_COSTO = listOf(
    "Error de digitación",
    "Precio mal cargado",
    "Verificación en factura"
)

/**
 * Panel lateral para corregir el costo unitario de un lote.
 *
 * Vive como panel deslizable sobre el detalle del lote: una sola columna,
 * el monto con teclado Viora numérico, el motivo en píldoras de un toque y
 * el resumen del costo a un lado del formulario. Nada se guarda hasta
 * confirmar con todo válido; al guardar celebra y vuelve solo al detalle.
 *
 * @param producto Ficha viva del producto.
 * @param lote Lote que se está mirando.
 * @param procesando Verdadero mientras se guarda.
 * @param onVolver Vuelve al detalle del lote.
 * @param onConfirmar Guarda el costo nuevo con su motivo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PanelCorregirCostoLote(
    producto: MoldeProductos,
    lote: LoteProducto,
    procesando: Boolean,
    onVolver: () -> Unit,
    onConfirmar: (nuevoCosto: Double, motivo: String, alTerminar: (Result<Unit>) -> Unit) -> Unit
) {
    val costoActual = when {
        lote.costoCompraUnitario > 0.0 -> lote.costoCompraUnitario
        lote.costoUltimoIngreso > 0.0 -> lote.costoUltimoIngreso
        else -> 0.0
    }
    val totalUnidades = lote.cantidad + lote.cantidadBloqueada

    var texto by remember(lote.claveIdentidad) {
        mutableStateOf(if (costoActual > 0.0) String.format(Locale.US, "%.2f", costoActual) else "")
    }
    var motivo by remember(lote.claveIdentidad) { mutableStateOf("") }
    var errorLocal by remember(lote.claveIdentidad) { mutableStateOf<String?>(null) }
    var exito by remember(lote.claveIdentidad) { mutableStateOf(false) }

    val campo = rememberCampoTextoViora(
        idCampo = "panel_lote_costo",
        valorActual = texto
    )
    val nuevoCosto = texto.replace(',', '.').toDoubleOrNull()
    val errorValidacion = when {
        nuevoCosto == null -> "Escribe el costo nuevo."
        else -> BloqueoContrato.validarCostoCorreccion(nuevoCosto, costoActual)
    }
    val puedeConfirmar = !procesando && !exito && nuevoCosto != null && errorValidacion == null && motivo.isNotBlank()
    val costoDestino = nuevoCosto ?: costoActual

    LaunchedEffect(exito) {
        if (exito) {
            delay(1100)
            onVolver()
        }
    }

    val subtitulo = buildString {
        append(producto.nombre)
        append(" · Lote ")
        append(lote.numero.ifBlank { "sin número" })
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CabeceraAccionLoteApple(
            titulo = "Corregir costo",
            subtitulo = subtitulo,
            procesando = procesando || exito,
            tutorialId = "lote_corregir_costo",
            onVolver = onVolver
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (exito) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = FeatherIcons.CheckCircle,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "Costo corregido",
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoTitulo
                            )
                            Text(
                                text = "El nuevo costo quedó registrado en el Kardex.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Nuevo costo unitario",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo
                        )
                        Text(
                            text = "Queda en el Kardex",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.textoSecundario
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        BasicTextField(
                            value = campo.value,
                            onValueChange = { nuevo ->
                                val filtrado = nuevo.text.filter { it.isDigit() || it == '.' || it == ',' }
                                    .replace(',', '.')
                                campo.onValueChange(nuevo.copy(text = filtrado))
                                texto = filtrado
                            },
                            enabled = !procesando,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoTitulo
                            ),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            modifier = Modifier
                                .fillMaxWidth()
                                .visibleSobreTeclado(90.dp)
                                .vioraKeyboard(
                                    idCampo = "panel_lote_costo",
                                    etiqueta = "Nuevo costo unitario",
                                    valorActual = texto,
                                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                    habilitado = !procesando,
                                    alCambiarValor = { txt ->
                                        texto = txt.filter { it.isDigit() || it == '.' || it == ',' }
                                            .replace(',', '.')
                                    }
                                ),
                            decorationBox = { inner ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if (texto.isEmpty()) {
                                        Text(
                                            text = "Ej.: 5.00",
                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 16.sp),
                                            color = EstiloApple.textoMuted
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                    }

                    Text(
                        text = "Motivo de la corrección",
                        style = EstiloApple.tituloSeccion.copy(
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = EstiloApple.textoTitulo
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MOTIVOS_CORRECCION_COSTO.forEach { opcion ->
                            val seleccionado = motivo == opcion
                            Surface(
                                color = if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable(enabled = !procesando) { motivo = opcion }
                            ) {
                                Text(
                                    text = opcion,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = if (seleccionado) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (seleccionado) Color.White else EstiloApple.textoSecundario,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    val textoError = errorLocal ?: if (texto.isNotBlank()) errorValidacion else null
                    if (textoError != null) {
                        Text(
                            text = textoError,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.rojo
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Costo en este lote",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                FilaCostoResumen(
                    etiqueta = "Registrado ahora",
                    valor = if (costoActual > 0.0) MonedaHelper.formatearSimple(costoActual) else "Sin costo"
                )
                SeparadorFino()
                FilaCostoResumen(
                    etiqueta = "Quedará",
                    valor = nuevoCosto?.let { MonedaHelper.formatearSimple(it) } ?: "—"
                )
                SeparadorFino()
                FilaCostoResumen(
                    etiqueta = "Valor del lote",
                    valor = MonedaHelper.formatearSimple(costoDestino * totalUnidades)
                )
                Text(
                    text = "El costo anterior queda en el Kardex con tu motivo.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = EstiloApple.textoSecundario
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            BotonPastilla(
                texto = "Corregir costo",
                onClick = {
                    if (nuevoCosto == null) return@BotonPastilla
                    errorLocal = null
                    onConfirmar(nuevoCosto, motivo) { res ->
                        if (res.isSuccess) {
                            exito = true
                        } else {
                            errorLocal = res.exceptionOrNull()?.message
                                ?: "No se pudo corregir el costo."
                        }
                    }
                },
                destacado = true,
                cargando = procesando,
                habilitado = puedeConfirmar,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(modifier = Modifier.size(0.dp))
    }
}

@Composable
private fun FilaCostoResumen(etiqueta: String, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
            color = EstiloApple.textoSecundario
        )
        Spacer(modifier = Modifier.size(12.dp))
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = EstiloApple.textoTitulo,
            maxLines = 1
        )
    }
}
