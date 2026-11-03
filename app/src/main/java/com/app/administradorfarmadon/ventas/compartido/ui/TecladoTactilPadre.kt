package com.app.administradorfarmadon.ventas.compartido.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * TECLADO TÁCTIL PADRE REUTILIZABLE (R18, R22, R25).
 *
 * Componente canónico centralizado para entrada de texto en terminales y tablets táctiles.
 * Evita la apertura invasiva del teclado de sistema Android (IME) que empuja o tapa
 * los resultados en pantalla.
 *
 * Puede ser utilizado por cualquier submódulo del sistema (Devoluciones, POS, Inventario, etc.).
 *
 * @param onCaracter Emite el carácter seleccionado para concatenar al texto destino.
 * @param onBorrar Emite el evento de retroceso para eliminar el último carácter.
 * @param onLimpiar Limpia por completo el texto destino.
 * @param onOcultar Oculta el panel del teclado táctil.
 */
@Composable
fun TecladoTactilPadre(
    onCaracter: (String) -> Unit,
    onBorrar: () -> Unit,
    onLimpiar: () -> Unit,
    onOcultar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fondoContenedor = if (FDColors.isDark) Color(0xFF151518) else Color(0xFFE5E5EA)
    val fondoTeclaNormal = if (FDColors.isDark) Color(0xFF26262D) else Color.White
    val fondoTeclaEspecial = if (FDColors.isDark) Color(0xFF1E1E24) else Color(0xFFD1D1D6)
    val colorBordeTecla = if (FDColors.isDark) Color(0xFF33333C) else Color(0xFFD4D4D8)
    val colorTexto = if (FDColors.isDark) Color.White else Color(0xFF111113)
    val colorTextoEspecial = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF55555C)

    val fila1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    val fila2 = listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P")
    val fila3 = listOf("A", "S", "D", "F", "G", "H", "J", "K", "L", "Ñ")
    val fila4 = listOf("Z", "X", "C", "V", "B", "N", "M")

    Surface(
        color = fondoContenedor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2A2A32) else Color(0xFFD1D1D6)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // FILA 1: NÚMEROS 1 AL 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fila1.forEach { char ->
                    TeclaPadreBoton(
                        texto = char,
                        fondo = fondoTeclaNormal,
                        colorBorde = colorBordeTecla,
                        colorTexto = colorTexto,
                        modifier = Modifier.weight(1f),
                        onClick = { onCaracter(char) }
                    )
                }
            }

            // FILA 2: QWERTYUIOP
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fila2.forEach { char ->
                    TeclaPadreBoton(
                        texto = char,
                        fondo = fondoTeclaNormal,
                        colorBorde = colorBordeTecla,
                        colorTexto = colorTexto,
                        modifier = Modifier.weight(1f),
                        onClick = { onCaracter(char) }
                    )
                }
            }

            // FILA 3: ASDFGHJKLÑ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fila3.forEach { char ->
                    TeclaPadreBoton(
                        texto = char,
                        fondo = fondoTeclaNormal,
                        colorBorde = colorBordeTecla,
                        colorTexto = colorTexto,
                        modifier = Modifier.weight(1f),
                        onClick = { onCaracter(char) }
                    )
                }
            }

            // FILA 4: ZXCVBNM + BORRAR ⌫
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fila4.forEach { char ->
                    TeclaPadreBoton(
                        texto = char,
                        fondo = fondoTeclaNormal,
                        colorBorde = colorBordeTecla,
                        colorTexto = colorTexto,
                        modifier = Modifier.weight(1f),
                        onClick = { onCaracter(char) }
                    )
                }

                // Tecla Borrar (Retroceso) con ancho extendido (1.5x)
                TeclaPadreBoton(
                    texto = "⌫",
                    fondo = fondoTeclaEspecial,
                    colorBorde = colorBordeTecla,
                    colorTexto = colorTexto,
                    fontSize = 18.sp,
                    modifier = Modifier.weight(1.5f),
                    onClick = onBorrar
                )
            }

            // FILA 5: LIMPIAR + ESPACIO + OCULTAR
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Botón Limpiar Todo
                TeclaPadreBoton(
                    texto = "Limpiar",
                    fondo = fondoTeclaEspecial,
                    colorBorde = colorBordeTecla,
                    colorTexto = colorTextoEspecial,
                    fontSize = 12.5.sp,
                    modifier = Modifier.width(82.dp),
                    onClick = onLimpiar
                )

                // Barra Espaciadora Central
                TeclaPadreBoton(
                    texto = "ESPACIO",
                    fondo = fondoTeclaNormal,
                    colorBorde = colorBordeTecla,
                    colorTexto = colorTextoEspecial,
                    fontSize = 12.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f),
                    onClick = { onCaracter(" ") }
                )

                // Botón Ocultar Teclado
                TeclaPadreBoton(
                    texto = "▾ Ocultar",
                    fondo = fondoTeclaEspecial,
                    colorBorde = colorBordeTecla,
                    colorTexto = colorTextoEspecial,
                    fontSize = 12.5.sp,
                    modifier = Modifier.width(88.dp),
                    onClick = onOcultar
                )
            }
        }
    }
}

/**
 * Componente individual de tecla táctil.
 */
@Composable
private fun TeclaPadreBoton(
    texto: String,
    fondo: Color,
    colorBorde: Color,
    colorTexto: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    letterSpacing: androidx.compose.ui.unit.TextUnit = 0.sp
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = fondo,
        border = BorderStroke(0.5.dp, colorBorde),
        shadowElevation = 1.dp,
        modifier = modifier.height(46.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = texto,
                fontFamily = InterPremium,
                fontSize = fontSize,
                fontWeight = FontWeight.SemiBold,
                color = colorTexto,
                letterSpacing = letterSpacing
            )
        }
    }
}
