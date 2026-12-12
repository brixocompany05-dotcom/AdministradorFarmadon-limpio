package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.logica.coincideBusquedaHumana
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Selector del proveedor para un pedido armado sin proveedor.
 *
 * Es el único paso que la persona da al final: elige a quién le compra todo el
 * carrito. No crea proveedores automáticamente: si no existe el que necesita,
 * ofrece abrir el formulario real de proveedor. El check de proveedor habitual
 * es opcional y viene apagado para respetar al producto que se quiere dejar sin
 * proveedor fijo.
 *
 * Se dibuja como una hoja de iOS: un solo panel blanco, buscador, lista plana
 * con separadores finos y las acciones siempre visibles al pie.
 *
 * @param proveedores Fichas del negocio; solo las activas se ofrecen.
 * @param simboloMoneda Símbolo vigente para el resumen del pedido (F3).
 * @param unidades Total de unidades del carrito.
 * @param productos Cantidad de líneas del carrito.
 * @param subtotal Subtotal estimado mostrado en el carrito.
 * @param guardando Si el movimiento está en curso.
 * @param error Causa real de un fallo anterior.
 * @param onConfirmar Proveedor elegido y si se guarda como habitual.
 * @param onCrearProveedor Abre el alta real sin cerrar este selector.
 * @param onDismiss Cierra el selector.
 */
@Composable
fun DialogoElegirProveedorPedido(
    proveedores: List<Proveedor>,
    simboloMoneda: String,
    unidades: Int,
    productos: Int,
    subtotal: Double,
    guardando: Boolean = false,
    error: String? = null,
    onConfirmar: (Proveedor, Boolean) -> Unit,
    onCrearProveedor: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var busqueda by rememberSaveable { mutableStateOf("") }
    var seleccionadoId by rememberSaveable { mutableStateOf<String?>(null) }
    var guardarComoHabitual by rememberSaveable { mutableStateOf(false) }

    val activos = remember(proveedores) {
        // Un "proveedor" llamado Sin Proveedor no es una contraparte real.
        proveedores.filter { it.activo && !esPlaceholderProveedor(it.nombre) }
    }
    val filtrados = remember(activos, busqueda) {
        if (busqueda.isBlank()) {
            activos
        } else {
            activos.filter { prov ->
                coincideBusquedaHumana(
                    texto = "${prov.nombre} ${prov.idFiscal} ${prov.contacto} ${prov.telefono}",
                    busqueda = busqueda
                )
            }
        }
    }
    val seleccionado = activos.firstOrNull { it.id == seleccionadoId }

    // Si la búsqueda deja fuera al elegido, se suelta: nunca se confirma un
    // proveedor que la persona ya no está viendo.
    LaunchedEffect(activos, filtrados, seleccionadoId) {
        val id = seleccionadoId ?: return@LaunchedEffect
        if (activos.none { it.id == id } || filtrados.none { it.id == id }) {
            seleccionadoId = null
        }
    }

    Dialog(
        onDismissRequest = { if (!guardando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.92f)
                    .heightIn(min = 460.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // ── Cabecera: una sola pregunta clara ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "¿A quién le compras este pedido?",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.3).sp
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Elige un proveedor una sola vez para todo el carrito. " +
                                    "El producto puede seguir sin proveedor habitual.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple(enabled = !guardando) { onDismiss() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    // ── Resumen del carrito en una sola nota suave ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(EstiloApple.acento.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$productos productos · $unidades unidades",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = EstiloApple.acento,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", subtotal)}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary
                        )
                    }

                    if (activos.size >= MINIMO_ITEMS_PARA_MOSTRAR_BUSCADOR || busqueda.isNotBlank()) {
                        BuscadorApple(
                            texto = busqueda,
                            onTextoCambiado = { busqueda = it },
                            marcador = "Buscar por nombre, RUC o contacto…",
                            onEnviar = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // ── Lista plana de proveedores: sin tarjeta dentro de tarjeta ──
                    if (filtrados.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = when {
                                    busqueda.isNotBlank() ->
                                        "No se encontró un proveedor activo con \"${busqueda.trim()}\"."
                                    activos.isEmpty() ->
                                        "Todavía no tienes proveedores registrados."
                                    else -> "No hay proveedores activos para elegir."
                                },
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Crea el proveedor real y sigue con el pedido sin perder el carrito.",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextTertiary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                            )
                            BotonPastilla(
                                texto = "Crear proveedor",
                                onClick = {
                                    // Al volver del alta, el nuevo proveedor debe
                                    // quedar a la vista para elegirlo.
                                    busqueda = ""
                                    onCrearProveedor()
                                },
                                habilitado = !guardando
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp)),
                            verticalArrangement = Arrangement.Top
                        ) {
                            items(filtrados, key = { it.id }) { prov ->
                                FilaProveedorParaPedido(
                                    proveedor = prov,
                                    seleccionado = prov.id == seleccionadoId,
                                    onClick = {
                                        if (!guardando) seleccionadoId = prov.id
                                    }
                                )
                                SeparadorFino()
                            }
                        }
                    }

                    // ── Proveedor habitual (opcional, apagado por defecto) ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoCampo)
                            .toqueApple(enabled = !guardando) {
                                guardarComoHabitual = !guardarComoHabitual
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Guardar como proveedor habitual",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Si lo dejas sin marcar, el pedido se hace igual y los productos " +
                                    "siguen sin proveedor fijo.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                        Switch(
                            checked = guardarComoHabitual,
                            onCheckedChange = { if (!guardando) guardarComoHabitual = it },
                            enabled = !guardando,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = EstiloApple.acento,
                                checkedBorderColor = Color.Transparent,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = FDColors.TextTertiary.copy(alpha = 0.35f),
                                uncheckedBorderColor = Color.Transparent
                            )
                        )
                    }

                    if (!error.isNullOrBlank()) {
                        NotaEnLineaApple(
                            icono = Icons.Default.Warning,
                            texto = error,
                            color = EstiloApple.rojo
                        )
                    }

                    // ── Acciones siempre visibles al pie ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BotonPastilla(
                            texto = "Cancelar",
                            onClick = onDismiss,
                            habilitado = !guardando,
                            modifier = Modifier.weight(1f)
                        )
                        BotonPastilla(
                            texto = "Usar este proveedor",
                            onClick = {
                                seleccionado?.let { onConfirmar(it, guardarComoHabitual) }
                            },
                            principal = true,
                            habilitado = seleccionado != null && productos > 0,
                            cargando = guardando,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
            }
            }
        }
    }
}

/**
 * Fila seleccionable de proveedor dentro del selector del pedido.
 *
 * @param proveedor Ficha a mostrar.
 * @param seleccionado Si es la opción marcada por la persona.
 * @param onClick Acción de selección.
 */
@Composable
private fun FilaProveedorParaPedido(
    proveedor: Proveedor,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val iniciales = proveedor.nombre.trim().take(2).uppercase().ifBlank { "··" }
    val detalle = buildList {
        if (proveedor.idFiscal.isNotBlank()) add("RUC ${proveedor.idFiscal}")
        if (proveedor.contacto.isNotBlank()) add(proveedor.contacto)
        if (proveedor.telefono.isNotBlank()) add(proveedor.telefono)
    }.joinToString(" · ").ifBlank { "Sin datos de contacto" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (seleccionado) EstiloApple.acento.copy(alpha = 0.06f) else Color.Transparent
            )
            .toqueApple(enabled = true, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = iniciales,
                style = EstiloApple.auxiliar.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (seleccionado) EstiloApple.acento else FDColors.TextSecondary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = proveedor.nombre.ifBlank { "Proveedor sin nombre" },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (seleccionado) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Elegido",
                tint = EstiloApple.acento,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
