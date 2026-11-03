package com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal
import kotlin.math.roundToInt

/**
 * Motivo predeterminado de entrada física no comercial.
 */
data class MotivoEntradaItem(
    val tipo: String,
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector
)

/**
 * Motivos oficiales de una entrada física sin factura.
 *
 * El "sobrante por conteo" ya no vive aquí: cuadrar el estante es su propia
 * tarea (Ajustar conteo) y tiene su propia pantalla (R25).
 */
internal val MOTIVOS_ENTRADA = listOf(
    MotivoEntradaItem(
        tipo = "INVENTARIO_INICIAL",
        titulo = "Inventario en anaquel",
        descripcion = "Stock físico existente en tienda",
        icono = Icons.Outlined.Inventory2
    ),
    MotivoEntradaItem(
        tipo = "MUESTRA",
        titulo = "Muestra médica",
        descripcion = "Muestra gratuita de laboratorio",
        icono = Icons.Outlined.Info
    ),
    MotivoEntradaItem(
        tipo = "DONACION",
        titulo = "Donación o regalo",
        descripcion = "Mercadería sin costo financiero",
        icono = Icons.Outlined.Star
    )
)

/**
 * Detecta si el número de lote escrito coincide con un lote ya valorizado o
 * comercial (tiene factura formal o costo registrado).
 */
internal fun obtenerLoteComercialConflicto(
    loteBase: String,
    lotesExistentes: Map<String, LoteProducto>
): LoteProducto? {
    val buscado = loteBase.trim().uppercase()
    if (buscado.isBlank()) return null
    return lotesExistentes.values.firstOrNull { lote ->
        lote.numero.trim().uppercase() == buscado && (
            (lote.nroFactura.isNotBlank() && ProductoParser.esFacturaFormal(lote.nroFactura)) ||
                lote.costoCompraUnitario > 0.0 ||
                lote.costoUltimoIngreso > 0.0
            )
    }
}

/**
 * Genera una sugerencia de lote no comercial garantizando que NO exista en [lotesExistentes].
 */
internal fun sugerirLoteNoComercialUnico(
    loteBase: String,
    lotesExistentes: Map<String, LoteProducto>
): String {
    val base = loteBase.trim().uppercase().ifBlank { "LOTE" }
    val existentesNorm = lotesExistentes.values.map { it.numero.trim().uppercase() }.toSet()
    val candidatos = sequence {
        yield("${base}-MUESTRA")
        yield("${base}-M")
        var i = 2
        while (true) {
            yield("${base}-M$i")
            i++
        }
    }
    return candidatos.first { it !in existentesNorm }
}

/**
 * Pantalla de registro de entrada de stock con diseño Apple iPadOS Form Sheet.
 *
 * Características clave de diseño:
 * - Tarjeta Form Sheet con ancho máximo contenido (560dp) perfectamente centrada.
 * - Inset Grouped cards de altura estándar (44dp por fila).
 * - Stepper nativo Apple dividido [ − | 1 | + ] para ajuste fino de unidades.
 * - Detalle adicional colapsable que no ocupa espacio vertical salvo petición expresa.
 * - Previsualización viva de stock en tiempo real y errores honestos con salida clara.
 *
 * @param producto Ficha viva del producto.
 * @param procesando Indicador de guardado en curso.
 * @param mensajeError Error de la operación si existiese.
 * @param reintentoDisponible Permite reintento seguro con huella única idempotente.
 * @param errorRequiereReabrir Causa que exige reabrir la tarea.
 * @param onRegistrarEntrada Callback canónico de guardado.
 * @param onReintentar Repetición segura del último intento.
 * @param onCorregir Limpieza del error para ajustar datos.
 * @param onCerrarRegistro Salida directa del panel.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun PanelEntradaStock(
    producto: MoldeProductos,
    procesando: Boolean,
    mensajeError: String?,
    reintentoDisponible: Boolean,
    errorRequiereReabrir: Boolean,
    onRegistrarEntrada: (lote: String, vencimiento: String, cantidad: Double, tipo: String, motivo: String, costo: Double) -> Unit,
    onReintentar: () -> Unit,
    onCorregir: () -> Unit,
    onCerrarRegistro: () -> Unit,
    onConfigurarAccionGuardar: ((puedeGuardar: Boolean, onGuardar: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var motivoSeleccionado by remember { mutableStateOf<MotivoEntradaItem?>(null) }
    var loteNumero by remember { mutableStateOf("") }
    var vencimiento by remember { mutableStateOf("") }
    var cantidadNum by remember { mutableDoubleStateOf(1.0) }
    var costoTexto by remember {
        mutableStateOf(
            if (producto.precioCompra > 0.0) String.format(java.util.Locale.US, "%.2f", producto.precioCompra) else ""
        )
    }
    var notasDetalle by remember { mutableStateOf("") }
    var observacionAbierta by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()

    val loteLimpio = loteNumero.trim().uppercase()
    val loteConflicto = remember(loteLimpio, producto.lotes) {
        obtenerLoteComercialConflicto(loteLimpio, producto.lotes)
    }
    val sugerenciaUnica = remember(loteConflicto, loteLimpio, producto.lotes) {
        if (loteConflicto != null) sugerirLoteNoComercialUnico(loteLimpio, producto.lotes) else ""
    }

    val loteExistenteNoComercial = remember(loteLimpio, producto.lotes, loteConflicto) {
        if (loteConflicto == null && loteLimpio.isNotBlank()) {
            producto.lotes.values.firstOrNull { it.numero.trim().uppercase() == loteLimpio }
        } else null
    }

    val fechaEsperadaLote = remember(loteExistenteNoComercial) {
        loteExistenteNoComercial?.vencimiento?.let { FechaVencimientoHelper.normalizar(it) } ?: ""
    }

    // Si el usuario escribe un lote que ya existe y aún no eligió vencimiento, se auto-completa con su fecha original
    LaunchedEffect(loteExistenteNoComercial) {
        if (loteExistenteNoComercial != null && vencimiento.isBlank() && fechaEsperadaLote.isNotBlank()) {
            vencimiento = fechaEsperadaLote
        }
    }

    val vencimientoNormalizado = remember(vencimiento) {
        FechaVencimientoHelper.normalizar(vencimiento.trim())
    }
    val diasVencimiento = remember(vencimientoNormalizado) {
        if (vencimientoNormalizado == null) null
        else FechaVencimientoHelper.diasHastaVencer(vencimientoNormalizado)
    }
    val vencimientoValido = remember(diasVencimiento) {
        diasVencimiento != null && diasVencimiento > 0
    }

    val fechaCoincideLoteExistente = remember(vencimientoNormalizado, fechaEsperadaLote) {
        if (fechaEsperadaLote.isBlank() || vencimientoNormalizado == null) true
        else vencimientoNormalizado == fechaEsperadaLote
    }

    val stockActual = producto.stockDisponibleFisico
    val empaqueNombre = (producto.empaque.ifBlank { producto.unidadBase }).ifBlank { "Unidades" }
    val subtituloProducto = listOfNotNull(
        producto.categoriaNombre.ifBlank { null },
        producto.codigo.ifBlank { null }
    ).joinToString(" · ")

    val puedeGuardar = motivoSeleccionado != null &&
        loteLimpio.isNotBlank() &&
        loteConflicto == null &&
        fechaCoincideLoteExistente &&
        vencimientoValido &&
        cantidadNum > 0.0 &&
        !procesando

    val ejecutarGuardado: () -> Unit = {
        motivoSeleccionado?.let { motivo ->
            val justificacion = if (notasDetalle.trim().isNotBlank()) {
                "${motivo.titulo}: ${notasDetalle.trim()}"
            } else {
                "${motivo.titulo} (Ingreso físico directo)"
            }
            val costoUnitarioFinal = costoTexto.toDoubleOrNull() ?: if (
                motivo.tipo == "INVENTARIO_INICIAL" && producto.precioCompra > 0.0
            ) {
                producto.precioCompra
            } else {
                0.0
            }
            onRegistrarEntrada(
                loteLimpio,
                vencimientoNormalizado ?: vencimiento.trim(),
                cantidadNum,
                motivo.tipo,
                justificacion,
                costoUnitarioFinal
            )
        }
    }

    LaunchedEffect(puedeGuardar, procesando, motivoSeleccionado, loteLimpio, vencimientoNormalizado, cantidadNum, costoTexto, notasDetalle) {
        onConfigurarAccionGuardar?.invoke(puedeGuardar && !procesando, ejecutarGuardado)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // RESUMEN DISCRETO DEL PRODUCTO
                Surface(
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.separador),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = producto.nombre,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtituloProducto.isNotBlank()) {
                                Text(
                                    text = subtituloProducto,
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EstiloApple.fondoCampo,
                            modifier = Modifier.padding(start = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "STOCK ACTUAL",
                                    style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextSecondary
                                )
                                Text(
                                    text = "${formatearCantidadDecimal(stockActual)} $empaqueNombre",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                // SECCIÓN 1: ORIGEN DE LA MERCADERÍA
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "ORIGEN DE LA MERCADERÍA",
                        style = EstiloApple.tituloGrupo
                    )

                    TarjetaGrupo {
                        FilaOrigenEntradaApple(
                            motivoSeleccionado = motivoSeleccionado,
                            onSeleccionar = { motivo ->
                                motivoSeleccionado = motivo
                                if (motivo.tipo == "INVENTARIO_INICIAL" && costoTexto.isBlank() && producto.precioCompra > 0.0) {
                                    costoTexto = String.format(java.util.Locale.US, "%.2f", producto.precioCompra)
                                }
                            }
                        )
                    }
                }

                // SECCIÓN 2: IDENTIFICACIÓN FÍSICA
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "IDENTIFICACIÓN FÍSICA",
                        style = EstiloApple.tituloGrupo
                    )

                    TarjetaGrupo {
                        FilaLoteFisicoApple(
                            loteNumero = loteNumero,
                            onLoteNumeroChange = { loteNumero = it },
                            esError = loteConflicto != null
                        )

                        SeparadorFino()

                        FilaVenceApple(
                            vencimiento = vencimiento,
                            onVencimientoChange = { vencimiento = it }
                        )
                    }

                    // Footnotes explicativos y validaciones de lote
                    if (vencimiento.isNotBlank()) {
                        val textoVencimiento = when {
                            !vencimientoValido -> "La fecha ya expiró o el formato no es válido."
                            diasVencimiento != null -> {
                                val meses = (diasVencimiento / 30.0).roundToInt().coerceAtLeast(1)
                                "Vence en aprox. $meses mes(es). Vigente."
                            }
                            else -> "Fecha válida."
                        }
                        Text(
                            text = textoVencimiento,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.5.sp,
                                color = if (!vencimientoValido) FDColors.Error else FDColors.Success
                            ),
                            modifier = Modifier.padding(start = 14.dp)
                        )
                    }

                    // Conflicto comercial
                    AnimatedVisibility(
                        visible = loteConflicto != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            color = FDColors.WarningSubtle,
                            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                            border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                        contentDescription = null,
                                        tint = FDColors.Warning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Ese lote ya tiene costo o factura",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FDColors.Warning
                                        )
                                    )
                                }
                                Text(
                                    text = "Para no alterar esa contabilidad, usa un identificador de lote distinto:",
                                    style = EstiloApple.auxiliar.copy(color = FDColors.TextPrimary)
                                )
                                if (sugerenciaUnica.isNotBlank()) {
                                    Surface(
                                        color = EstiloApple.acento.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { loteNumero = sugerenciaUnica }
                                    ) {
                                        Text(
                                            text = "Usar $sugerenciaUnica",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = EstiloApple.acento
                                            ),
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Diferencia de fecha con lote ya existente
                    if (loteConflicto == null && loteExistenteNoComercial != null && !fechaCoincideLoteExistente) {
                        Surface(
                            color = FDColors.WarningSubtle,
                            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                            border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "El lote ya está registrado con otra fecha",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FDColors.Warning
                                    )
                                )
                                Text(
                                    text = "El lote $loteLimpio figura con vencimiento $fechaEsperadaLote. En farmacia un lote conserva su fecha de caducidad única.",
                                    style = EstiloApple.auxiliar.copy(color = FDColors.TextPrimary)
                                )
                                Surface(
                                    color = EstiloApple.acento.copy(alpha = 0.10f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { vencimiento = fechaEsperadaLote }
                                ) {
                                    Text(
                                        text = "Usar $fechaEsperadaLote",
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EstiloApple.acento
                                        ),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    } else if (loteConflicto == null && loteExistenteNoComercial != null) {
                        Text(
                            text = "Lote existente (vence $fechaEsperadaLote). Se sumarán unidades.",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, color = FDColors.Success),
                            modifier = Modifier.padding(start = 14.dp)
                        )
                    }
                }

                // SECCIÓN 2: CANTIDAD Y COSTO
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CANTIDAD Y COSTO",
                        style = EstiloApple.tituloGrupo
                    )

                    TarjetaGrupo {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "Cantidad a ingresar",
                                    style = EstiloApple.cuerpo,
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "En ${empaqueNombre.lowercase()}",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            StepperEntradaApple(
                                cantidad = cantidadNum,
                                onCantidadCambio = { cantidadNum = it },
                                habilitado = !procesando
                            )
                        }

                        SeparadorFino()

                        val subtituloCosto = if (motivoSeleccionado?.tipo == "INVENTARIO_INICIAL") {
                            "Valor base de compra"
                        } else {
                            "Opcional / sin factura"
                        }
                        FilaCostoUnitarioApple(
                            costoTexto = costoTexto,
                            onCostoTextoChange = { costoTexto = it },
                            subtitulo = subtituloCosto
                        )
                    }
                }

                // SECCIÓN 3: OBSERVACIÓN COLAPSABLE (CERO ESPACIO)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "DETALLE ADICIONAL",
                        style = EstiloApple.tituloGrupo
                    )

                    TarjetaGrupo {
                        SeccionDetalleAdicionalApple(
                            nota = notasDetalle,
                            onNotaChange = { notasDetalle = it },
                            abierta = observacionAbierta,
                            onToggleAbierta = { observacionAbierta = !observacionAbierta }
                        )
                    }
                }

                // SECCIÓN 4: PREVISUALIZACIÓN DE IMPACTO EN STOCK
                TarjetaImpactoStockApple(
                    stockActual = stockActual,
                    cantidadIngresada = cantidadNum,
                    empaque = empaqueNombre
                )

                // Aviso de error con salidas honestas
                mensajeError?.let { err ->
                    AvisoErrorAjuste(
                        mensaje = err,
                        reintentoDisponible = reintentoDisponible,
                        errorRequiereReabrir = errorRequiereReabrir,
                        puedeElegirOtroLote = false,
                        procesando = procesando,
                        onReintentar = onReintentar,
                        onCorregir = onCorregir,
                        onElegirOtroLote = {},
                        onCerrar = onCerrarRegistro
                    )
                }

                Spacer(Modifier.height(32.dp))
            }
        }
    }
}
