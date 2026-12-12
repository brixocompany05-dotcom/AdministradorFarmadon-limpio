package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Output
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.ReglasSalidaMuestra
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoInsetApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Panel de entrega de una muestra (R14, R22, R29).
 *
 * Una muestra no se vende: sale gratis y queda registrada. El panel está
 * pensado para tres toques: elegir a dónde va, ajustar cuántas salen (nace en
 * 1) y tocar **Entregar**. El nombre del profesional solo se pide cuando el
 * destino es un profesional de salud.
 *
 * @param producto Ficha del producto (da el formato de cantidad y el valor de referencia).
 * @param lote Lote de muestra que se entrega.
 * @param procesando Verdadero mientras el servidor confirma.
 * @param error Mensaje devuelto por la operación, si falló.
 * @param onCerrar Cierre del panel.
 * @param onEntregar Entrega confirmada con cantidad, destino y destinatario.
 */
@Composable
internal fun PanelEntregaMuestra(
    producto: MoldeProductos,
    lote: LoteProducto,
    procesando: Boolean,
    error: String?,
    onCerrar: () -> Unit,
    onEntregar: (cantidad: Double, destino: String, destinatario: String) -> Unit
) {
    val disponible = lote.cantidad.coerceAtLeast(0.0)
    var destino by remember(lote.numero) { mutableStateOf(ReglasSalidaMuestra.USO_INTERNO) }
    var destinatario by remember(lote.numero) { mutableStateOf("") }
    var cantidad by remember(lote.numero, disponible) {
        mutableStateOf(if (disponible >= 1.0) 1.0 else disponible)
    }

    val esProfesional = destino == ReglasSalidaMuestra.PROFESIONAL
    val nombreValido = !esProfesional || destinatario.trim().length >= 3
    val puedeEntregar = !procesando && cantidad > 0.001 && cantidad <= disponible + 0.001 && nombreValido
    val valorReferencial = ReglasSalidaMuestra.valorReferencial(cantidad, producto.precioCompra)

    Dialog(
        onDismissRequest = { if (!procesando) onCerrar() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── Cabecera ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.acento.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Output,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Entregar muestra",
                                style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "${producto.nombre} · lote ${lote.numero.uppercase()}",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(30.dp)
                            .clickable(enabled = !procesando) { onCerrar() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cerrar",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "No se cobra. Queda en el Kardex con tu nombre, la cantidad y el destino.",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )

                // ── Destino ──
                Text(
                    text = "¿A DÓNDE VA?",
                    style = EstiloApple.tituloColumna.copy(fontSize = 11.sp, color = EstiloApple.textoMuted)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReglasSalidaMuestra.destinos.forEach { opcion ->
                        val activo = destino == opcion.tipo
                        Surface(
                            color = if (activo) EstiloApple.acento.copy(alpha = 0.08f) else EstiloApple.fondoSubbloque,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (activo) 1.2.dp else 0.5.dp,
                                color = if (activo) EstiloApple.acento.copy(alpha = 0.45f) else EstiloApple.bordeSubbloque
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = !procesando) { destino = opcion.tipo }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (activo) EstiloApple.acento else Color.Transparent)
                                        .then(
                                            if (activo) Modifier else Modifier
                                                .background(EstiloApple.fondoPista, CircleShape)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (activo) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = opcion.titulo,
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                    Text(
                                        text = opcion.detalle,
                                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // ── Cantidad ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cuántas salen",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PasoMuestra(
                            icono = Icons.Default.Remove,
                            habilitado = !procesando && cantidad > 1.001,
                            descripcion = "Quitar una"
                        ) {
                            cantidad = (cantidad - 1.0).coerceAtLeast(1.0)
                        }
                        Text(
                            text = FormatoCantidadInventario.formatear(cantidad, producto),
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                        PasoMuestra(
                            icono = Icons.Default.Add,
                            habilitado = !procesando && cantidad < disponible - 0.001,
                            descripcion = "Agregar una"
                        ) {
                            cantidad = (cantidad + 1.0).coerceAtMost(disponible)
                        }
                        if (disponible > 1.0) {
                            Surface(
                                color = if (cantidad >= disponible - 0.001) EstiloApple.acento.copy(alpha = 0.12f)
                                else EstiloApple.fondoPista,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !procesando) { cantidad = disponible }
                            ) {
                                Text(
                                    text = "Todo",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (cantidad >= disponible - 0.001) EstiloApple.acento
                                        else FDColors.TextSecondary
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                if (esProfesional) {
                    CampoInsetApple(
                        valor = destinatario,
                        onValorChange = { destinatario = it },
                        placeholder = "Nombre del profesional que la recibe",
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // ── Valor de referencia ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Valor referencial",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = FDColors.TextSecondary
                        )
                        Text(
                            text = "Solo control. No se cobra.",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                            color = EstiloApple.textoMuted
                        )
                    }
                    Text(
                        text = MonedaHelper.formatear(valorReferencial),
                        style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary
                    )
                }

                if (!error.isNullOrBlank()) {
                    Text(
                        text = error,
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.Error
                    )
                }

                // ── Acciones ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotonPastilla(
                        texto = "Cancelar",
                        onClick = onCerrar,
                        habilitado = !procesando
                    )
                    Spacer(Modifier.width(8.dp))
                    BotonPastilla(
                        texto = "Entregar ${FormatoCantidadInventario.formatear(cantidad, producto)}",
                        onClick = { onEntregar(cantidad, destino, destinatario.trim()) },
                        principal = true,
                        habilitado = puedeEntregar,
                        cargando = procesando
                    )
                }
            }
        }
        }
    }
}

/**
 * Botón redondo de cantidad del panel de muestra.
 *
 * @param icono Ícono de sumar o restar.
 * @param habilitado Verdadero si la cantidad puede cambiar.
 * @param descripcion Texto accesible del botón.
 * @param onClick Cambio de cantidad.
 */
@Composable
private fun PasoMuestra(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    habilitado: Boolean,
    descripcion: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (habilitado) EstiloApple.fondoPista else EstiloApple.fondoPista.copy(alpha = 0.4f),
        shape = CircleShape,
        modifier = Modifier
            .size(34.dp)
            .clickable(enabled = habilitado, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icono,
                contentDescription = descripcion,
                tint = if (habilitado) FDColors.TextPrimary else FDColors.TextDisabled,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
