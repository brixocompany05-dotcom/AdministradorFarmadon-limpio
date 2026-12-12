package com.app.administradorfarmadon.disenotemaapp.ui.tokens

import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.R

/**
 * Familia premium de Farmadon (Inter variable).
 * En API 26+ aplica ejes `wght` reales (400/500/600/700) sobre `inter_variable.ttf`
 * para que SemiBold y Bold se dibujen con su grosor real en toda la app.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val InterPremium: FontFamily = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    FontFamily(
        Font(
            resId = R.font.inter_variable,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400))
        ),
        Font(
            resId = R.font.inter_variable,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500))
        ),
        Font(
            resId = R.font.inter_variable,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600))
        ),
        Font(
            resId = R.font.inter_variable,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700))
        )
    )
} else {
    FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold)
    )
}

/**
 * Escala Tipográfica Técnica de Farmadon.
 * Optimizada para legibilidad en tablet a distancia de brazo.
 */
@Immutable
data class TipografiaFarmadon(
    val visual: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp
    ),
    val titulo1: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp
    ),
    val titulo2: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    val titulo3: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    val cuerpo: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    val cuerpoPequeno: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    val etiqueta: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.8.sp
    ),
    val leyenda: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.3.sp
    ),
    val numerica: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    val numericaGrande: TextStyle = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    )
)

val LocalTipografiaFarmadon = staticCompositionLocalOf { TipografiaFarmadon() }
