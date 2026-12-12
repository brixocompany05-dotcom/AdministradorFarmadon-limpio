package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Motivos auditables de una anulación de ingreso no comercial.
 *
 * Se eligen con un toque: la persona no tiene que escribir ni pelear con el
 * teclado, y el motivo queda claro para la auditoría.
 */
private val MOTIVOS_ANULACION = listOf(
    "Carga duplicada",
    "Error de digitación",
    "Mercadería no recibida",
    "Lote creado por error"
)

/**
 * Bloque de Gestión: Anulación de Ingreso (Reversión Administrativa).
 *
 * Cumple estrictamente con las reglas de negocio reales del servidor ([IngresoDirectoHandler]):
 * 1. Si el lote registra ventas ([LoteProducto.ventasRegistradas] > 0), está bloqueado legalmente
 *    para evitar dejar comprobantes fiscales o recetas huérfanas.
 * 2. Si el lote pertenece a una factura comercial formal ([ProductoParser.esFacturaFormal]),
 *    no se puede anular directamente en la ficha del producto: debe anularse la factura o
 *    emitirse nota de crédito en Cuentas por Pagar.
 * 3. Si el lote tiene unidades en cuarentena ([LoteProducto.cantidadBloqueada] > 0), deben
 *    liberarse o descartarse antes de anular la entrada.
 * 4. Únicamente si el lote cumple todas las condiciones sanitarias y fiscales se habilita
 *    la acción destructiva con confirmación y motivo auditado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TarjetaGestionAnulacion(
    lote: LoteProducto,
    producto: MoldeProductos,
    empaqueStr: String,
    confirmando: Boolean,
    motivo: String,
    onMotivoChange: (String) -> Unit,
    procesando: Boolean,
    error: String?,
    onIniciarConfirmacion: () -> Unit,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val yaVendio = lote.ventasRegistradas > 0.001
    val esFacturaFormal = ProductoParser.esFacturaFormal(lote.nroFactura)
    val tieneCuarentena = lote.cantidadBloqueada > 0.001
    val totalUnidades = lote.cantidad + lote.cantidadBloqueada

    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── Cabecera limpia y neutral ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val iconoCabecera = when {
                        yaVendio -> Icons.Outlined.Lock
                        esFacturaFormal -> Icons.AutoMirrored.Outlined.ReceiptLong
                        tieneCuarentena -> Icons.Outlined.Shield
                        else -> Icons.Outlined.Delete
                    }
                    val tintCabecera = when {
                        yaVendio || esFacturaFormal -> FDColors.TextTertiary
                        tieneCuarentena -> EstiloApple.ambar
                        else -> EstiloApple.rojo
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconoCabecera,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = tintCabecera
                        )
                    }
                    Column {
                        Text(
                            text = "Anulación de ingreso",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary
                        )
                        val subtitulo = when {
                            yaVendio -> "Protegido por ventas fiscales"
                            esFacturaFormal -> "Lote de factura comercial registrada"
                            tieneCuarentena -> "Unidades retenidas en cuarentena"
                            else -> "Reversión por carga errónea o duplicada"
                        }
                        Text(
                            text = subtitulo,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            // ── Estados honestos de negocio (Verdad visible R3, R18) ──
            when {
                // Caso 1: Lote con ventas registradas
                yaVendio -> AvisoAnulacion(
                    titulo = "Lote bloqueado por auditoría de ventas",
                    detalle = "Tiene ventas registradas (${FormatoCantidadInventario.formatear(lote.ventasRegistradas, producto)}). No es anulable."
                )

                // Caso 2: Lote originado por factura comercial formal
                esFacturaFormal -> AvisoAnulacion(
                    titulo = "Factura comercial formal (${lote.nroFactura})",
                    detalle = "Lote vinculado a factura formal. Anula la factura o emite una nota de crédito en Compras."
                )

                // Caso 3: Lote con unidades en cuarentena
                tieneCuarentena -> AvisoAnulacion(
                    titulo = "Unidades bloqueadas en cuarentena",
                    detalle = "Tiene ${FormatoCantidadInventario.formatear(lote.cantidadBloqueada, producto)} en cuarentena. Liberar antes de anular."
                )

                // Caso 4: Anulable (sin confirmación activa)
                !confirmando -> BotonPastilla(
                    texto = "Anular ingreso de este lote",
                    onClick = onIniciarConfirmacion,
                    icono = Icons.Outlined.Delete,
                    colorTexto = EstiloApple.rojo,
                    colorFondo = EstiloApple.rojo.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                )

                // Caso 5: Modo confirmación activa
                else -> {
                    val puedeConfirmar = !procesando && motivo.trim().length >= 5
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = EstiloApple.rojo.copy(alpha = 0.06f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Esta anulación retira el lote del sistema",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.rojo
                                )
                                Text(
                                    text = "Se eliminará el lote ${lote.numero.uppercase()} y se darán de baja sus " +
                                        "${FormatoCantidadInventario.formatear(totalUnidades, producto)} en auditoría. No se puede deshacer.",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }

                        Text(
                            text = "MOTIVO DE LA ANULACIÓN",
                            style = EstiloApple.tituloColumna.copy(fontSize = 11.sp, color = EstiloApple.textoMuted)
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MOTIVOS_ANULACION.forEach { opcion ->
                                val activo = motivo == opcion
                                Surface(
                                    color = if (activo) EstiloApple.rojo.copy(alpha = 0.12f)
                                    else EstiloApple.fondoPista,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(
                                        width = if (activo) 1.2.dp else 0.5.dp,
                                        color = if (activo) EstiloApple.rojo.copy(alpha = 0.45f)
                                        else EstiloApple.separador
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(enabled = !procesando) { onMotivoChange(opcion) }
                                ) {
                                    Text(
                                        text = opcion,
                                        style = EstiloApple.auxiliar.copy(
                                            fontSize = 12.sp,
                                            fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (activo) EstiloApple.rojo else FDColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        if (error != null) {
                            Text(
                                text = error,
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = EstiloApple.rojo
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BotonPastilla(
                                texto = "Cancelar",
                                onClick = onCancelar,
                                habilitado = !procesando,
                                modifier = Modifier.weight(1f)
                            )
                            BotonPastilla(
                                texto = "Confirmar anulación",
                                onClick = onConfirmar,
                                colorFondo = EstiloApple.rojo,
                                colorTexto = Color.White,
                                cargando = procesando,
                                habilitado = puedeConfirmar,
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Aviso neutral de por qué un lote no se puede anular.
 *
 * @param titulo Causa principal en palabras simples.
 * @param detalle Explicación y siguiente paso.
 */
@Composable
private fun AvisoAnulacion(titulo: String, detalle: String) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary
            )
            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}
