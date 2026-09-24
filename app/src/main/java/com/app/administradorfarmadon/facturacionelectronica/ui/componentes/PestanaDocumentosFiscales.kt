package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PestanaDocumentos(
    state: FacturacionDocumentosUiState,
    viewModel: FacturacionDocumentosViewModel,
    isWide: Boolean
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
    ) {
        // Buscador Principal
        OutlinedTextField(
            value = state.busquedaTexto,
            onValueChange = { viewModel.setBusquedaTexto(it) },
            placeholder = { Text("Buscar por número, cliente o serie...", fontSize = 12.5.sp, color = FDColors.TextTertiary) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = FDColors.TextTertiary, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (state.busquedaTexto.isNotBlank()) {
                    IconButton(onClick = { viewModel.setBusquedaTexto("") }) {
                        Icon(Icons.Default.Close, null, tint = FDColors.TextTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            textStyle = FDType.Body.copy(fontSize = 13.sp, color = FDColors.TextPrimary),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = FDColors.Primary,
                unfocusedBorderColor = FDColors.Border,
                focusedContainerColor = FDColors.Background,
                unfocusedContainerColor = FDColors.Background
            ),
            shape = RoundedCornerShape(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 42.dp)
        )

        // Chips de Filtro por Estado
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm),
            modifier = Modifier.fillMaxWidth()
        ) {
            val estados = listOf(
                "TODOS" to "Todos (${state.totalDocumentos})",
                "PENDIENTE" to "🟡 En cola (${state.totalSoloPendientes})",
                FacturacionDocumento.ESTADO_ENVIADO to "⏳ En trámite (${state.totalEnviados})",
                "ATENCION" to "🔴 Requieren atención (${state.totalRequierenAtencion})",
                FacturacionDocumento.ESTADO_ACEPTADO to "🟢 Aceptadas (${state.totalAceptados})",
                FacturacionDocumento.ESTADO_ANULADO to "⚪ Anuladas (${state.totalAnulados})"
            )

            items(estados) { (est, label) ->
                val seleccionado = state.filtroEstado == est
                FilterChip(
                    selected = seleccionado,
                    onClick = { viewModel.setFiltroEstado(est) },
                    label = { Text(label, style = FDType.Label.copy(fontWeight = FontWeight.Bold)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FDColors.PrimarySubtle,
                        selectedLabelColor = FDColors.Primary
                    )
                )
            }
        }

        // Cuerpo: Lista (60%) + Detalle (40%) si pantalla ancha
        val listaFiltrada = state.documentosFiltrados
        if (state.cargando && state.documentos.isEmpty()) {
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                    ) {
                        CircularProgressIndicator(color = FDColors.Primary, modifier = Modifier.size(36.dp))
                        Text(
                            text = "Sincronizando bandeja fiscal con el servidor...",
                            style = FDType.BodySmall,
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }
        } else if (listaFiltrada.isEmpty()) {
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ReceiptLong,
                            null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (state.documentos.isEmpty()) "No hay documentos fiscales emitidos aún" else "No hay documentos con los filtros seleccionados",
                            style = FDType.Heading3,
                            color = FDColors.TextSecondary
                        )
                        Text(
                            text = if (state.documentos.isEmpty()) "Cada venta registrada en el POS aparecerá automáticamente en esta bandeja fiscal." else "Prueba cambiando o limpiando los filtros de búsqueda.",
                            style = FDType.BodySmall,
                            color = FDColors.TextTertiary
                        )
                    }
                }
            }
        } else if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.lg)
            ) {
                // Lista izquierda (35%)
                LazyColumn(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                ) {
                    items(listaFiltrada) { doc ->
                        TarjetaDocumentoItem(
                            doc = doc,
                            seleccionado = doc.id == state.documentoSeleccionado?.id,
                            onClick = { viewModel.seleccionarDocumento(doc) }
                        )
                    }

                    if (state.documentos.size < state.totalDocumentos && !state.finDeLista) {
                        item {
                            Surface(
                                color = FDColors.Surface,
                                shape = FDShapes.Medium,
                                border = BorderStroke(1.dp, FDColors.Border),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Mostrando ${state.documentos.size} de ${state.totalDocumentos} comprobantes",
                                        style = FDType.Caption,
                                        color = FDColors.TextSecondary
                                    )
                                    TextButton(
                                        onClick = { viewModel.cargarMas() },
                                        enabled = !state.cargandoMas
                                    ) {
                                        if (state.cargandoMas) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = FDColors.Primary)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Cargando...", style = FDType.Label.copy(fontSize = 11.sp), color = FDColors.Primary)
                                        } else {
                                            Text("CARGAR MÁS (+50)", style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = FDColors.Primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Detalle derecho (65%)
                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Large,
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight()
                ) {
                    PanelDetalleDocumento(
                        doc = state.documentoSeleccionado,
                        state = state,
                        onEnviar = { docAEnviar ->
                            viewModel.solicitarConfirmacionEnvio(docAEnviar)
                        },
                        onCerrar = { viewModel.cerrarDetalle() }
                    )
                }
            }
        } else {
            // Pantalla compacta: lista vertical simple
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
            ) {
                items(listaFiltrada) { doc ->
                    TarjetaDocumentoItem(
                        doc = doc,
                        seleccionado = doc.id == state.documentoSeleccionado?.id,
                        onClick = { viewModel.seleccionarDocumento(doc) }
                    )
                }

                if (state.documentos.size < state.totalDocumentos && !state.finDeLista) {
                    item {
                        Surface(
                            color = FDColors.Surface,
                            shape = FDShapes.Medium,
                            border = BorderStroke(1.dp, FDColors.Border),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Mostrando ${state.documentos.size} de ${state.totalDocumentos} comprobantes",
                                    style = FDType.Caption,
                                    color = FDColors.TextSecondary
                                )
                                TextButton(
                                    onClick = { viewModel.cargarMas() },
                                    enabled = !state.cargandoMas
                                ) {
                                    if (state.cargandoMas) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = FDColors.Primary)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cargando...", style = FDType.Label.copy(fontSize = 11.sp), color = FDColors.Primary)
                                    } else {
                                        Text("CARGAR MÁS (+50)", style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp), color = FDColors.Primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TarjetaDocumentoItem(
    doc: FacturacionDocumento,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (seleccionado) FDColors.Primary else FDColors.Border
    val bgColor = if (seleccionado) FDColors.PrimarySubtle.copy(alpha = 0.3f) else FDColors.Surface

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = FDShapes.Medium,
        border = BorderStroke(if (seleccionado) 2.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(FDSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            // Icono por tipo
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(FDShapes.Small)
                    .background(FDColors.Background),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (doc.tipo) {
                        "FACTURA" -> Icons.Default.Receipt
                        "NOTA_CREDITO" -> Icons.Default.RemoveCircleOutline
                        "COMUNICACION_BAJA" -> Icons.Default.Cancel
                        else -> Icons.Default.Description
                    },
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Datos principales
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = doc.numeroCompleto.ifBlank { "${doc.serie}-${doc.correlativo}" },
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "• ${doc.tipo}",
                        style = FDType.Caption,
                        color = FDColors.TextSecondary
                    )
                }
                Text(
                    text = "${doc.clienteNombre.ifBlank { "Cliente Ocasional" }} (${doc.clienteNumeroDoc.ifBlank { "S/D" }})",
                    style = FDType.Caption,
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val fechaFormateada = if (doc.fechaMs > 0L) {
                    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(doc.fechaMs))
                } else ""
                if (fechaFormateada.isNotBlank()) {
                    Text(
                        text = fechaFormateada,
                        style = FDType.Caption.copy(fontSize = 10.sp),
                        color = FDColors.TextTertiary
                    )
                }
            }

            // Monto y Estado
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "S/ ${String.format(Locale.US, "%.2f", doc.total)}",
                    style = FDType.Body.copy(fontWeight = FontWeight.Black),
                    color = FDColors.TextPrimary
                )

                BadgeEstadoDoc(estado = doc.estadoEnvio, numeroQuemado = doc.numeroQuemado)
            }
        }
    }
}

@Composable
fun BadgeEstadoDoc(estado: String, numeroQuemado: Boolean = false) {
    val (color, label) = when {
        numeroQuemado || estado == FacturacionDocumento.ESTADO_RECHAZADO -> FDColors.Error to "🔴 RECHAZADO"
        estado == FacturacionDocumento.ESTADO_ACEPTADO -> FDColors.Success to "🟢 ACEPTADO"
        estado == FacturacionDocumento.ESTADO_ENVIADO -> FDColors.Info to "⏳ EN TRÁMITE"
        estado == FacturacionDocumento.ESTADO_ANULADO -> FDColors.TextTertiary to "⚪ ANULADO"
        else -> FDColors.Warning to "🟡 EN COLA"
    }

    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = label,
            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}


