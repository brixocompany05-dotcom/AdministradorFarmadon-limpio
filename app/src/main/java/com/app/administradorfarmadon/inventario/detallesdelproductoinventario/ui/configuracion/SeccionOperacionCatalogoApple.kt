package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario

/**
 * Sección 4: Operación en Catálogo (Apple Inset Grouped).
 *
 * Controla la disponibilidad en mostrador (activo/pausado) con UISwitch y la
 * eliminación protegida con salvaguardas enterprise y diálogo de confirmación.
 */
@Composable
internal fun SeccionOperacionCatalogoApple(
    isActivo: Boolean,
    product: MoldeProductos,
    movements: List<MovimientoInventario>,
    isPrivileged: Boolean,
    onActivoChange: (Boolean) -> Unit,
    onEliminarProducto: (motivo: String, onComplete: (Result<Unit>) -> Unit) -> Unit,
    onEliminadoExito: () -> Unit,
    isGuardando: Boolean = false,
    modifier: Modifier = Modifier
) {
    var mostrarDialogoBaja by remember { mutableStateOf(false) }
    var motivoBaja by remember { mutableStateOf("") }
    var isProcesandoBaja by remember { mutableStateOf(false) }
    var mensajeErrorBaja by remember { mutableStateOf<String?>(null) }

    val totalLotes = product.lotes.size
    val totalUnidades = product.lotes.values.sumOf { it.cantidad + it.cantidadBloqueada }
    val tieneStock = totalUnidades > 0.01
    val tieneVentas = movements.any {
        it.tipo.uppercase().contains("VENTA") || it.tipo.uppercase().contains("DISPENSACION")
    }
    val bloqueadoPorEtiquetas = product.etiquetasImpresasPreviamente
    val bloqueado = tieneStock || tieneVentas || bloqueadoPorEtiquetas

    val uidActual = SessionManager.idCajera
    val emailActual = SessionManager.email
    val isCreator = (product.creadoPorUid.isNotBlank() && product.creadoPorUid == uidActual) ||
            (product.auditCreatedByEmail.isNotBlank() && product.auditCreatedByEmail.equals(emailActual, ignoreCase = true))
    val puedeBorrarPorRol = isPrivileged || isCreator || totalLotes == 0

    val mensajeExplicativo = when {
        bloqueadoPorEtiquetas -> "Tiene etiquetas físicas impresas en la tienda. No se puede borrar, usa pausar."
        tieneVentas -> "Inmutable · Registra ventas históricas. No se puede borrar, usa pausar."
        tieneStock -> "Tiene existencias en almacén (${formatearCant(totalUnidades)} unid). Da de baja el stock antes de eliminar."
        !puedeBorrarPorRol -> "Solo administradores o el creador de la ficha pueden eliminar este producto."
        else -> "Baja definitiva del catálogo (acción destructiva inauditable)."
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "OPERACIÓN EN CATÁLOGO",
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.5.sp, letterSpacing = 0.5.sp),
            color = EstiloApple.grisGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {

                // ── FILA 1: DISPONIBLE EN MOSTRADOR ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle verde Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.verde.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Disponible para venta en mostrador",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isActivo) "Activo · los cajeros pueden venderlo si hay existencias"
                            else "Pausado · guardado en inventario pero oculto en el POS",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    InterruptorApple(
                        activo = isActivo,
                        onToggle = { onActivoChange(!isActivo) }
                    )
                }

                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.35f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 58.dp)
                )

                // ── FILA 2: ELIMINACIÓN O RETIRO PROTEGIDO ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle rojo o gris Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (bloqueado) EstiloApple.fondoPista else EstiloApple.rojo.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = if (bloqueado) EstiloApple.grafito else EstiloApple.rojo,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Eliminar producto del inventario",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = if (bloqueado) FDColors.TextSecondary else EstiloApple.rojo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = mensajeExplicativo,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (bloqueado || !puedeBorrarPorRol) {
                        Surface(
                            color = EstiloApple.fondoPista,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Inmutable",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextTertiary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    } else {
                        BotonTexto(
                            texto = "Eliminar…",
                            color = EstiloApple.rojo,
                            onClick = { mostrarDialogoBaja = true }
                        )
                    }
                }
            }
        }
    }

    // Diálogo modal de confirmación Apple para eliminación definitiva
    if (mostrarDialogoBaja) {
        Dialog(onDismissRequest = { if (!isProcesandoBaja) mostrarDialogoBaja = false }) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "¿Eliminar producto definitivamente?",
                        style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp),
                        color = FDColors.TextPrimary
                    )

                    Text(
                        text = "Esta acción retirará «${product.nombre}» de forma permanente. Esta operación no se puede deshacer.",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )

                    Text(
                        text = "Motivo de la eliminación *",
                        style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.Medium),
                        color = FDColors.TextSecondary
                    )

                    CampoTextoApple(
                        texto = motivoBaja,
                        onTextoCambiado = { motivoBaja = it },
                        marcador = "Ej: Error de digitación, duplicado…"
                    )

                    if (mensajeErrorBaja != null) {
                        Text(
                            text = mensajeErrorBaja ?: "",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = EstiloApple.rojo
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotonTexto(
                            texto = "Cancelar",
                            onClick = { mostrarDialogoBaja = false }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        BotonPastilla(
                            texto = if (isProcesandoBaja) "Eliminando…" else "Confirmar baja",
                            colorFondo = EstiloApple.rojo,
                            colorTexto = Color.White,
                            onClick = {
                                if (motivoBaja.trim().length >= 4) {
                                    isProcesandoBaja = true
                                    mensajeErrorBaja = null
                                    onEliminarProducto(motivoBaja.trim()) { res ->
                                        isProcesandoBaja = false
                                        if (res.isSuccess) {
                                            mostrarDialogoBaja = false
                                            onEliminadoExito()
                                        } else {
                                            mensajeErrorBaja = TraductorErroresHumanos.traducir(res.exceptionOrNull(), "eliminar el producto").texto()
                                        }
                                    }
                                }
                            },
                            habilitado = motivoBaja.trim().length >= 4 && !isProcesandoBaja
                        )
                    }
                }
            }
        }
    }
}

private fun formatearCant(valor: Double): String {
    return if (valor % 1.0 == 0.0) valor.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
}
