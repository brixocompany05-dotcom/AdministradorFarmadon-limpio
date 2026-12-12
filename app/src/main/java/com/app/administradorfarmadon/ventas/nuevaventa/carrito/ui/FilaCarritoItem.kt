package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import com.app.administradorfarmadon.compartido.ui.teclado.clicRepetibleAlMantener
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.EnlaceEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.GloboAlertaFlotante
import java.util.Locale

/**
 * Ítem del carrito de Nueva Venta: línea profesional, cómoda y moderna (Apple).
 *
 * Jerarquía de lectura para mostrador en solo 2 filas:
 * - Fila A — TÍTULO: nombre del producto (lo que el cliente pidió) y, junto a
 *   él, la cápsula de presentación comercial ("Caja x 20 Tab"); cuando el
 *   producto vende en más de una presentación, la cápsula abre el menú de
 *   formatos. A la derecha, el SUBTOTAL de la línea.
 * - Fila B — DETALLE Y ACCIÓN: el sello de receta como bandera al inicio,
 *   luego la trazabilidad discreta (lote, vencimiento, estante); a la derecha
 *   el disponible pegado al stepper táctil (o el estado de agotado con su
 *   acción). El quitar vive FUERA de la tarjeta, centrado con la línea.
 *
 * La preferencia de densidad compacta aprieta espacio y tipografía sin tocar
 * el área táctil de los botones.
 */
@Composable
fun FilaCarritoItem(
    item: ItemVenta,
    disponibilidad: DisponibilidadItemCarrito,
    simbolo: String,
    alertaFlotante: String? = null,
    alertaTimestamp: Long = 0L,
    presentacionesDisponibles: List<PresentacionProducto> = emptyList(),
    lotesDisponibles: List<LoteProducto> = emptyList(),
    onCambiarLote: ((String) -> Unit)? = null,
    onSumar: () -> Unit,
    onRestar: () -> Unit,
    onClickCantidad: () -> Unit,
    onSolicitarCambiarPresentacion: () -> Unit,
    onCambiarPresentacionDirecta: ((String) -> Unit)? = null,
    onVerEquivalentes: (() -> Unit)? = null,
    onEliminar: () -> Unit,
    onDismissAlerta: () -> Unit = {}
) {
    var menuPresentacionesExpandido by remember { mutableStateOf(false) }
    var menuLotesExpandido by remember { mutableStateOf(false) }

    // Preferencia personal "vista compacta": filas más apretadas y texto más
    // chico para ritmo alto de mostrador. Área táctil intacta.
    val compacta = UxPrefs.vistaCompactaCarrito
    val espacioEntreSecciones = if (compacta) 4.dp else 6.dp
    val fuenteTitulo = if (compacta) 12.5.sp else 16.sp
    val fuenteSubtotal = if (compacta) 14.sp else 16.sp
    val tamanoStepper = if (compacta) 28.dp else 32.dp

    // Contenido de formato: la presentación comercial con la que se vende.
    val textoFormato = item.presentacionNombre.ifBlank { item.empaque }.trim()

    // Estante discreto: solo lo que exista de verdad; nunca un texto relleno.
    // El lote va en su propia línea completa (abajo), nunca truncado aquí.
    val contenidoTraza = buildString {
        val estanteLimpio = item.ubicacionAnaquel
            .replace(Regex("^(anaquel:?|estante:?|pasillo:?)\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
        if (estanteLimpio.isNotBlank()) append("Estante $estanteLimpio")
    }.ifBlank { null }

    // La cápsula junto al nombre abre el menú de formatos solo cuando el
    // producto vende en más de una presentación vendible.
    val presentacionesVendibles = remember(presentacionesDisponibles) {
        presentacionesDisponibles.filter { !it.esSoloConteo }
    }
    val selectorActivo = presentacionesVendibles.size > 1 && onCambiarPresentacionDirecta != null

    // Lote de dispensación cambiable solo cuando hay más de un lote vivo.
    val selectorLoteActivo = lotesDisponibles.size > 1 && onCambiarLote != null

    // Vencimiento próximo (≤90 días): aviso ámbar sin bloquear la venta.
    val venceProximo = remember(item.loteVencimientoSugerido) {
        FechaVencimientoHelper.diasHastaVencer(item.loteVencimientoSugerido)
            ?.takeIf { it >= 1 && it <= 90 }
    }

    // Contenido compartido de la cápsula de presentación (clickeable o estática).
    val capsulaPresentacion: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = textoFormato,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 170.dp)
            )
            if (selectorActivo) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Cambiar presentación",
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 1.dp,
            modifier = Modifier
                .padding(end = 40.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (compacta) 7.dp else 9.dp),
                verticalArrangement = Arrangement.spacedBy(espacioEntreSecciones)
            ) {
                // ── Fila A — Título + presentación + Subtotal + Quitar ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.nombreProducto,
                            style = EstiloApple.cuerpo.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = fuenteTitulo
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (textoFormato.isNotBlank()) {
                            Box {
                                // Sin píldora recuadrada: texto plano junto al
                                // nombre; solo es tocable si cambia presentación.
                                if (selectorActivo) {
                                    Box(
                                        Modifier
                                            .clip(CircleShape)
                                            .clickable { menuPresentacionesExpandido = true }
                                    ) {
                                        capsulaPresentacion()
                                    }
                                } else {
                                    capsulaPresentacion()
                                }

                                if (selectorActivo) {
                                    DropdownMenu(
                                        expanded = menuPresentacionesExpandido,
                                        onDismissRequest = { menuPresentacionesExpandido = false },
                                        modifier = Modifier
                                            .background(EstiloApple.fondoTarjeta)
                                            .widthIn(min = 230.dp, max = 290.dp)
                                    ) {
                                        Text(
                                            text = "FORMATO DE VENTA",
                                            style = EstiloApple.auxiliar.copy(
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp,
                                                color = EstiloApple.textoMuted
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                        HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)

                                        presentacionesVendibles.forEach { pres ->
                                            val esActiva = pres.presentacionId == item.presentacionId
                                            DropdownMenuItem(
                                                text = {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = pres.nombre,
                                                                style = EstiloApple.cuerpo.copy(
                                                                    fontSize = 12.5.sp,
                                                                    fontWeight = if (esActiva) FontWeight.Bold else FontWeight.SemiBold
                                                                ),
                                                                color = if (esActiva) EstiloApple.acento else EstiloApple.textoTitulo,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (pres.cantidad > 0) {
                                                                Text(
                                                                    text = "${pres.cantidad.toInt()} ${pres.unidadMedida}",
                                                                    style = EstiloApple.cuerpo.copy(fontSize = 10.5.sp),
                                                                    color = EstiloApple.textoSecundario
                                                                )
                                                            }
                                                        }
                                                        Spacer(Modifier.width(8.dp))
                                                        Column(horizontalAlignment = Alignment.End) {
                                                            Text(
                                                                text = "$simbolo ${String.format(Locale.US, "%.2f", pres.precioventa)}",
                                                                style = EstiloApple.cuerpo.copy(
                                                                    fontSize = 12.5.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                ),
                                                                color = if (esActiva) EstiloApple.acento else EstiloApple.textoTitulo
                                                            )
                                                            if (esActiva) {
                                                                Text(
                                                                    text = "✓ Activo",
                                                                    style = EstiloApple.cuerpo.copy(
                                                                        fontSize = 10.sp,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = EstiloApple.acento
                                                                    )
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    menuPresentacionesExpandido = false
                                                    if (pres.presentacionId != item.presentacionId) {
                                                        onCambiarPresentacionDirecta.invoke(pres.presentacionId)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = fuenteSubtotal,
                            fontWeight = FontWeight.Black
                        ),
                        color = EstiloApple.textoTitulo,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }

                // ── Fila B — Detalle (traza + receta) y acción según disponibilidad ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Sello de receta al inicio de la fila: bandera de estado del
                    // ítem, antes de la trazabilidad discreta.
                    if (item.requiereReceta) {
                        val verificada = item.recetaVerificada
                        val dr = item.datosReceta
                        val textoPill = when {
                            dr != null && dr.medicoColegiatura.isNotBlank() -> "CMP ${dr.medicoColegiatura} ✓"
                            dr != null && dr.numeroReceta.isNotBlank() -> "${dr.numeroReceta} ✓"
                            dr != null -> if (dr.esRetenida) "Rx Retenida ✓" else "Rx Registrada ✓"
                            verificada -> "A la vista ✓"
                            else -> "Receta"
                        }
                        // Bandera solo indicadora, neutra en todos los estados
                        // (skills 21/22): la única puerta de verificación de
                        // receta es el botón Cobrar (decisión aprobada).
                        Surface(
                            color = EstiloApple.fondoPista,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Text(
                                text = textoPill,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoSecundario
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    // Trazabilidad: estante discreto y lote completo en su
                    // línea (tocable si hay más de un lote vivo); el aviso de
                    // vencimiento próximo va ámbar, sin bloquear.
                    if (contenidoTraza != null || item.loteSugerido.isNotBlank() ||
                        (onVerEquivalentes != null && disponibilidad !is DisponibilidadItemCarrito.ProductoAgotado)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (contenidoTraza != null) {
                                Text(
                                    text = contenidoTraza,
                                    style = EstiloApple.cuerpo.copy(fontSize = 12.5.sp),
                                    color = EstiloApple.textoSecundario,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (item.loteSugerido.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box {
                                        val textoLote = "Lote ${item.loteSugerido.trim()}"
                                        if (selectorLoteActivo) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable { menuLotesExpandido = true },
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = textoLote,
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = EstiloApple.textoTitulo,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowDown,
                                                    contentDescription = "Cambiar lote de dispensación",
                                                    tint = EstiloApple.textoSecundario,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = textoLote,
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = EstiloApple.textoTitulo,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        if (selectorLoteActivo) {
                                            DropdownMenu(
                                                expanded = menuLotesExpandido,
                                                onDismissRequest = { menuLotesExpandido = false },
                                                modifier = Modifier
                                                    .background(EstiloApple.fondoTarjeta)
                                                    .widthIn(min = 230.dp, max = 290.dp)
                                            ) {
                                                Text(
                                                    text = "LOTE DE DISPENSACIÓN",
                                                    style = EstiloApple.auxiliar.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        letterSpacing = 0.5.sp,
                                                        color = EstiloApple.textoMuted
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                                HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)

                                                lotesDisponibles.forEach { lote ->
                                                    val esAsignado = lote.numero.equals(item.loteSugerido, ignoreCase = true)
                                                    val cantTexto = if (lote.cantidad == lote.cantidad.toInt().toDouble()) {
                                                        lote.cantidad.toInt().toString()
                                                    } else {
                                                        String.format(Locale.US, "%.1f", lote.cantidad)
                                                    }
                                                    DropdownMenuItem(
                                                        text = {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Column(modifier = Modifier.weight(1f)) {
                                                                    Text(
                                                                        text = lote.numero,
                                                                        style = EstiloApple.cuerpo.copy(
                                                                            fontSize = 12.5.sp,
                                                                            fontWeight = if (esAsignado) FontWeight.Bold else FontWeight.SemiBold
                                                                        ),
                                                                        color = if (esAsignado) EstiloApple.acento else EstiloApple.textoTitulo,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    Text(
                                                                        text = "Vence ${lote.vencimiento.ifBlank { "S/F" }} · $cantTexto ${item.empaque.ifBlank { "unidades" }}",
                                                                        style = EstiloApple.cuerpo.copy(fontSize = 10.5.sp),
                                                                        color = EstiloApple.textoSecundario
                                                                    )
                                                                }
                                                                if (esAsignado) {
                                                                    Spacer(Modifier.width(8.dp))
                                                                    Text(
                                                                        text = "✓ Sale primero",
                                                                        style = EstiloApple.cuerpo.copy(
                                                                            fontSize = 10.sp,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = EstiloApple.acento
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        onClick = {
                                                            menuLotesExpandido = false
                                                            if (!esAsignado) onCambiarLote?.invoke(lote.numero)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (venceProximo != null) {
                                        Text(
                                            text = "Vence ${item.loteVencimientoSugerido}",
                                            style = EstiloApple.cuerpo.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = EstiloApple.ambar
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (onVerEquivalentes != null && disponibilidad !is DisponibilidadItemCarrito.ProductoAgotado) {
                                EnlaceEquivalentesPos(onClick = onVerEquivalentes)
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    when (disponibilidad) {
                        is DisponibilidadItemCarrito.PresentacionAgotada -> {
                            Surface(
                                color = EstiloApple.fondoPista,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Text(
                                    text = "Sin stock",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.textoSecundario,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedButton(
                                onClick = onSolicitarCambiarPresentacion,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.4f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = EstiloApple.acento),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Cambiar presentación",
                                    style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = "—",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black
                                ),
                                color = EstiloApple.textoMuted
                            )
                        }

                        is DisponibilidadItemCarrito.ProductoAgotado -> {
                            Surface(
                                color = EstiloApple.fondoPista,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Text(
                                    text = "Agotado en farmacia",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.textoSecundario,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            if (onVerEquivalentes != null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                EnlaceEquivalentesPos(onClick = onVerEquivalentes)
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            OutlinedButton(
                                onClick = onEliminar,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.35f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = EstiloApple.rojo),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    "Retirar",
                                    style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        is DisponibilidadItemCarrito.Disponible -> {
                            val maxStock = disponibilidad.stockDisponible
                            val puedeSumar = item.cantidad < maxStock

                            // Traza de unidad pegada al stepper (singular/plural correcto)
                            val unidadBase = item.empaque.ifBlank { "unidad" }.lowercase()
                            val unidadDisp = if (maxStock == 1) {
                                unidadBase
                            } else {
                                FormatoCantidadInventario.pluralizarUnidad(unidadBase).lowercase()
                            }
                            val trazaUnidad = when {
                                maxStock != Int.MAX_VALUE && UxPrefs.mostrarStockBuscador ->
                                    if (maxStock == 1) "Disponible: 1 $unidadDisp" else "Disponibles: $maxStock $unidadDisp"
                                item.cantidad > 1 -> "($simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)} c/u)"
                                else -> ""
                            }
                            if (trazaUnidad.isNotBlank()) {
                                Text(
                                    text = trazaUnidad,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 12.sp,
                                        color = EstiloApple.textoSecundario,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            // Stepper Táctil Apple en Cápsula Ovalada: ( − | Cantidad | + )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EstiloApple.fondoPista
                            ) {
                                Row(
                                    modifier = Modifier.padding(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Botón Menos [ − ]: un toque resta uno; al
                                    // mantener, repite de corrido hasta soltar.
                                    Surface(
                                        shape = CircleShape,
                                        color = EstiloApple.fondoTarjeta,
                                        shadowElevation = 1.dp,
                                        modifier = Modifier
                                            .size(tamanoStepper)
                                            .clip(CircleShape)
                                            .clicRepetibleAlMantener(onClick = onRestar)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Remove,
                                                contentDescription = "Disminuir",
                                                tint = EstiloApple.textoTitulo,
                                                modifier = Modifier.size(if (compacta) 14.dp else 18.dp)
                                            )
                                        }
                                    }

                                    // Cantidad numérica táctil (tocar abre modal para cantidades grandes)
                                    Surface(
                                        onClick = onClickCantidad,
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .height(tamanoStepper)
                                            .widthIn(min = if (compacta) 34.dp else 42.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        ) {
                                            Text(
                                                text = "${item.cantidad}",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = if (compacta) 13.5.sp else 16.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = EstiloApple.textoTitulo
                                            )
                                        }
                                    }

                                    // Botón Más [ + ]: un toque suma uno; al
                                    // mantener, repite de corrido hasta soltar.
                                    Surface(
                                        shape = CircleShape,
                                        color = if (puedeSumar) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
                                        shadowElevation = if (puedeSumar) 1.dp else 0.dp,
                                        modifier = Modifier
                                            .size(tamanoStepper)
                                            .clip(CircleShape)
                                            .clicRepetibleAlMantener(
                                                habilitado = puedeSumar,
                                                onClick = onSumar
                                            )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Aumentar",
                                                tint = if (puedeSumar) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                                                modifier = Modifier.size(if (compacta) 14.dp else 18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quitar fuera de la tarjeta: centrado verticalmente con el ítem, en
        // el canal derecho, para que se entienda a qué línea pertenece.
        IconButton(
            onClick = onEliminar,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Quitar del carrito",
                modifier = Modifier.size(18.dp),
                tint = EstiloApple.textoSecundario
            )
        }

        if (alertaFlotante != null) {
            GloboAlertaFlotante(
                mensaje = alertaFlotante,
                timestamp = alertaTimestamp,
                onDismiss = onDismissAlerta,
                alignment = Alignment.BottomStart,
                offset = IntOffset(x = 16, y = 4)
            )
        }
    }
}
