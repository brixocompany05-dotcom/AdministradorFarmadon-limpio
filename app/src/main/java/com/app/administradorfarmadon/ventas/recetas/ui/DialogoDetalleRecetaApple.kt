package com.app.administradorfarmadon.ventas.recetas.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import compose.icons.FeatherIcons
import compose.icons.feathericons.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.recetas.modelo.RegistroRecetaMedica
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel inspector lateral del detalle de una receta (patrón iPadOS): se abre
 * a la derecha de la lista sin taparla del todo, con cabecera y pie fijos y
 * el contenido rodando por dentro. Nada de diálogo flotante centrado.
 */
@Composable
fun PanelDetalleRecetaApple(
    receta: RegistroRecetaMedica,
    onDismiss: () -> Unit
) {
    val fechaHoraTexto = remember(receta.fechaMs) {
        if (receta.fechaMs > 0) {
            SimpleDateFormat("dd/MM/yyyy · hh:mm a", Locale.US).format(Date(receta.fechaMs))
        } else receta.diaClave
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier
            .width(452.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(22.dp)
        ) {
            // Cabecera fija del panel
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Receta ${receta.numeroReceta.ifBlank { "S/N" }}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = EstiloApple.fondoPista,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Text(
                                text = if (receta.esRetenida) "RETENIDA" else "A LA VISTA",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoSecundario
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Comprobante: ${receta.numeroVenta.ifBlank { "Venta POS" }} · $fechaHoraTexto",
                        style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario),
                        maxLines = 1
                    )
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(FeatherIcons.X, contentDescription = "Cerrar", tint = EstiloApple.textoSecundario)
                }
            }

            Spacer(Modifier.height(18.dp))

            // Contenido desplazable
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Bloque Medicamento
                SeccionDetalleApple(
                    titulo = "MEDICAMENTO Y DISPENSACIÓN"
                ) {
                    CampoDetalleApple("Producto", receta.productoNombre)
                    CampoDetalleApple("Presentación", receta.presentacionNombre.ifBlank { "Unidad" })
                    CampoDetalleApple("Cantidad Dispensada", "${receta.cantidad} unidades")
                    CampoDetalleApple("Lotes y Vencimiento", receta.lotesTexto.ifBlank { "Sin lote registrado" })
                }

                // Bloque Prescriptor
                SeccionDetalleApple(
                    titulo = "MÉDICO PRESCRIPTOR"
                ) {
                    CampoDetalleApple("Médico", receta.medicoNombre.ifBlank { "No especificado" })
                    CampoDetalleApple("CMP / Matrícula", receta.medicoColegiatura.ifBlank { "No especificado" })
                    CampoDetalleApple("Fecha de Emisión", receta.fechaReceta.ifBlank { "No registrada" })
                }

                // Bloque Paciente
                SeccionDetalleApple(
                    titulo = "PACIENTE"
                ) {
                    CampoDetalleApple("Nombre Completo", receta.pacienteNombre.ifBlank { "Cliente General" })
                    CampoDetalleApple("Documento de Identidad", receta.pacienteDocumento.ifBlank { "Sin documento" })
                }

                // Bloque Trazabilidad Interna
                SeccionDetalleApple(
                    titulo = "TRAZABILIDAD DE DISPENSACIÓN"
                ) {
                    CampoDetalleApple("Dispensado por", receta.cajeroNombre.ifBlank { "Usuario POS" })
                    CampoDetalleApple("Fecha y Hora de Venta", fechaHoraTexto)
                    if (receta.observaciones.isNotBlank()) {
                        CampoDetalleApple("Observaciones", receta.observaciones)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Pie fijo del panel
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EstiloApple.acento),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Cerrar", style = EstiloApple.auxiliar.copy(fontWeight = FontWeight.Bold, color = Color.White))
                }
            }
        }
    }
}

@Composable
private fun SeccionDetalleApple(
    titulo: String,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = EstiloApple.fondoSubbloque,
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = titulo,
                style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoSecundario)
            )
            HorizontalDivider(color = EstiloApple.bordeSubbloque, thickness = 0.5.dp)
            contenido()
        }
    }
}

@Composable
private fun CampoDetalleApple(label: String, valor: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = EstiloApple.auxiliar.copy(color = EstiloApple.textoSecundario))
        Text(
            text = valor,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.textoTitulo)
        )
    }
}
