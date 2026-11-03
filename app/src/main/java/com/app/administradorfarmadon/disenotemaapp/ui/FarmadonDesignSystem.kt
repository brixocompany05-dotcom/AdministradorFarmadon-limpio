package com.app.administradorfarmadon.disenotemaapp.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.ColoresClarosFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.ColoresOscurosFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarTheme

// 
// FARMADON DESIGN SYSTEM —” Enterprise SaaS Tablet 2026
// Paleta comercial, armónica y de alto contraste (Light & Dark)
// 

object FDColors {
    val isDark: Boolean get() = SidebarTheme.isDark
    private val paleta get() = PadreDisenoFarmadon.resolverColores(isDark)

    // ── Fondos ──────────────────────────────────
    val Background: Color      get() = paleta.fondoBase
    val Surface: Color         get() = paleta.cardBase
    val SurfaceElevated: Color get() = paleta.cardElevada
    val SurfaceHover: Color    get() = paleta.cardHover
    val Glass: Color           get() = paleta.cristal

    // ── Acento Comercial ────────────────────────
    val Primary: Color         get() = paleta.botonPrimarioFondo
    val PrimaryText: Color     get() = paleta.botonPrimarioTexto
    val PrimaryHover: Color    get() = if (isDark) paleta.cardHover else paleta.botonSecundarioBorde
    val PrimarySubtle: Color   get() = paleta.botonPrimarioFondo.copy(alpha = if (isDark) 0.12f else 0.06f)

    // ── Inputs y Controles (Alto Contraste) ──────
    val InputBackground: Color get() = paleta.inputFondo
    val InputBorder: Color     get() = paleta.inputBorde
    val InputPlaceholder: Color get() = paleta.inputPlaceholder
    val InputText: Color        get() = paleta.inputTexto

    // ── Estados Semánticos Sobrios ──────────────
    val Success: Color         get() = paleta.estadoExito
    val SuccessSubtle: Color   get() = paleta.exitoSutil
    val Warning: Color         get() = paleta.estadoAlerta
    val WarningSubtle: Color   get() = paleta.alertaSutil
    val Error: Color           get() = paleta.estadoPeligro
    val ErrorSubtle: Color     get() = paleta.peligroSutil
    val Health: Color          get() = Success
    val HealthSubtle: Color    get() = SuccessSubtle
    val Info: Color            get() = TextPrimary
    val InfoSubtle: Color      get() = PrimarySubtle

    // ── Textos de Alto Contraste ────────────────
    val TextPrimary: Color     get() = paleta.textoPrincipal
    val TextSecondary: Color   get() = paleta.textoSecundario
    val TextTertiary: Color    get() = paleta.textoTerciario
    val TextDisabled: Color    get() = paleta.textoTerciario.copy(alpha = 0.65f)
    val PearlWhite: Color      get() = PadreDisenoFarmadon.blancoPerlado

    // ── Bordes y Líneas ──────────────────────────
    val Border: Color          get() = paleta.bordeSutil
    val BorderStrong: Color    get() = paleta.bordeDefecto
    val BorderFocus: Color     get() = paleta.bordeEnfoque
    val BorderError: Color     get() = Error
    val BorderSuccess: Color   get() = Success

    // ── Overlays ────────────────────────────────
    val Overlay: Color         get() = paleta.fondoOverlay
    val Scrim: Color           get() = paleta.velo

    // ── Resaltado IA (decisión del dueño) ─────────
    // Campos rellenados por la IA: borde degradado moderno + tinta suave.
    // Lo manual queda normal; lo de la IA se distingue de un vistazo, sin botones.
    val IaDesde: Color         get() = Color(0xFF007AFF)
    val IaHasta: Color         get() = Color(0xFF5AC8FA)
}

// ──── FORMAS ────────────────────────────────────────────────────

object FDShapes {
    val XSmall  = RoundedCornerShape(8.dp)
    val Small   = RoundedCornerShape(10.dp)
    val Medium  = RoundedCornerShape(14.dp)
    val Large   = RoundedCornerShape(20.dp)
    val XLarge  = RoundedCornerShape(28.dp)
    val Full    = RoundedCornerShape(50)
}

// ──── TIPOGRAFÍA DINÁMICA DE ALTO CONTRASTE ────────────────────

object FDType {
    val Display: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Bold,     fontSize = 32.sp,
        lineHeight = 40.sp,  letterSpacing = (-0.5).sp,
        color = FDColors.TextPrimary
    )

    val Heading1: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold, fontSize = 24.sp,
        lineHeight = 32.sp,  letterSpacing = (-0.3).sp,
        color = FDColors.TextPrimary
    )

    val Heading2: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold, fontSize = 20.sp,
        lineHeight = 28.sp,
        color = FDColors.TextPrimary
    )

    val Heading3: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Medium,   fontSize = 15.sp,
        lineHeight = 20.sp,
        color = FDColors.TextPrimary
    )

    val Body: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Normal,   fontSize = 13.sp,
        lineHeight = 18.sp,
        color = FDColors.TextPrimary
    )

    val BodySmall: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Normal,   fontSize = 11.sp,
        lineHeight = 16.sp,
        color = FDColors.TextSecondary
    )

    val Caption: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Medium,   fontSize = 11.sp,
        lineHeight = 16.sp,  letterSpacing = 0.3.sp,
        color = FDColors.TextTertiary
    )

    val Label: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold, fontSize = 11.sp,
        lineHeight = 16.sp,  letterSpacing = 0.8.sp,
        color = FDColors.TextTertiary
    )

    val Numeric: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
        lineHeight = 24.sp,
        color = FDColors.TextPrimary
    )

    val NumericLg: TextStyle get() = TextStyle(
        fontFamily = InterPremium,
        fontWeight = FontWeight.Bold,     fontSize = 28.sp,
        lineHeight = 34.sp,
        color = FDColors.TextPrimary
    )
}

// ──── ESPACIADO ────────────────────────────────────────────────

object FDSpacing {
    val xs      = 4.dp
    val sm      = 8.dp
    val md      = 10.dp
    val lg      = 12.dp
    val xl      = 16.dp
    val xxl     = 24.dp
    val xxxl    = 32.dp
    val screenH = 12.dp
    val screenV = 8.dp
}

// ──── TAMAÑOS ──────────────────────────────────────────────────

object FDSizes {
    val inputHeight       = 48.dp
    val buttonHeight      = 44.dp
    val buttonHeightSm    = 36.dp
    val buttonHeightLg    = 52.dp

    val iconSm   = 18.dp
    val iconMd   = 22.dp
    val iconLg   = 28.dp
    val iconXl   = 36.dp

    val touchMin = 48.dp

    val cardPadding     = 24.dp
    val cardPaddingSm   = 16.dp
    val contentMaxWidth = 900.dp

    val sheetHandleW    = 48.dp
    val sheetHandleH    = 4.dp
    val sheetRadius     = 28.dp
}

// ──── ELEVACIÓN ────────────────────────────────────────────────

object FDElevation {
    val CardDefault  = 2.dp
    val CardHover    = 4.dp
    val Dropdown     = 8.dp
    val Dialog       = 16.dp
    val BottomSheet  = 12.dp
}
