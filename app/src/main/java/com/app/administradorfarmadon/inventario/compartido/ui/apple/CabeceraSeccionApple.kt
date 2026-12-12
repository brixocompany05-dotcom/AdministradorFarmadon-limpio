package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Cabecera editorial única de las secciones de la ficha.
 *
 * Es la misma pieza para Crear Producto y Editar Producto: número en pastilla
 * azul, título en negrita, etiqueta opcional y línea Retina fina. Así las dos
 * pantallas hablan el mismo idioma visual y no hay una versión “parecida” en
 * cada formulario.
 *
 * @param numero Número de la sección (01, 02...).
 * @param titulo Título humano de la sección.
 * @param etiqueta Texto corto a la derecha (por ejemplo, "Regulado Sanitario").
 * @param modifier Modificador del contenedor.
 */
@Composable
fun CabeceraSeccionApple(
    numero: String,
    titulo: String,
    etiqueta: String? = null,
    modifier: Modifier = Modifier,
    etiquetaComoTexto: Boolean = false,
    etiquetaColor: Color? = null,
    numeroFondo: Color? = null,
    numeroColor: Color? = null
) {
    val esOscuro = FDColors.isDark
    val fondoBadge = numeroFondo ?: if (esOscuro) Color(0x2E0A84FF) else Color(0x18007AFF)
    val colorBadge = numeroColor ?: if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val colorEtiqueta = etiquetaColor ?: if (esOscuro) Color(0xFF0A84FF) else Color(0xFF007AFF)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = fondoBadge
                ) {
                    Text(
                        text = numero,
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorBadge
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = titulo,
                    style = FDType.Heading3.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = FDColors.TextPrimary
                )
            }

            if (etiqueta != null) {
                if (etiquetaComoTexto) {
                    Text(
                        text = etiqueta,
                        style = FDType.Caption.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorEtiqueta
                        )
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (esOscuro) Color(0x220A84FF) else Color(0x14007AFF)
                    ) {
                        Text(
                            text = etiqueta,
                            style = FDType.Caption.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colorEtiqueta
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = if (esOscuro) Color(0x22FFFFFF) else Color(0x0F000000)
        )
    }
}
