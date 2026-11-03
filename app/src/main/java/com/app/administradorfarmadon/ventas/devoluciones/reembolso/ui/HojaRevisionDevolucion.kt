package com.app.administradorfarmadon.ventas.devoluciones.reembolso.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import com.app.administradorfarmadon.ventas.devoluciones.logica.ResumenRevision

/**
 * Hoja de revisión previa estilo Apple iPadOS antes de confirmar una devolución o cambio (prevención).
 * Tipografía InterPremium, botones ergonómicos en pastilla y confirmación segura.
 */
@Composable
fun HojaRevisionDevolucion(
    resumen: ResumenRevision?,
    ocupado: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    POSSideSheet(
        visible = resumen != null,
        onClose = onCancelar,
        cerrable = !ocupado,
        titulo = resumen?.titulo.orEmpty(),
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                resumen?.lineas?.forEach { linea ->
                    if (linea.valor.isBlank()) return@forEach
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = linea.etiqueta,
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                            modifier = Modifier.weight(0.9f)
                        )
                        Text(
                            text = linea.valor,
                            fontFamily = InterPremium,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
            }
        },
        acciones = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onCancelar,
                    enabled = !ocupado,
                    shape = CircleShape,
                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Cancelar",
                            fontFamily = InterPremium,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        )
                    }
                }

                Surface(
                    onClick = onConfirmar,
                    enabled = !ocupado,
                    shape = CircleShape,
                    color = Color(0xFF0071E3),
                    modifier = Modifier.weight(1.3f).height(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = resumen?.textoBotonSi.orEmpty(),
                            fontFamily = InterPremium,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    )
}
