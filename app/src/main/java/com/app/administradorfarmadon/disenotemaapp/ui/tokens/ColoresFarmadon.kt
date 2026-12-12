package com.app.administradorfarmadon.disenotemaapp.ui.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Sistema de Colores Comercial y Armónico de Farmadon (Enterprise 2026).
 *
 * REGLAS FUNDAMENTALES:
 * 1. CERO AZUL CHILLÓN: No se usan azules saturados ni colores fluorescentes.
 * 2. ARMONÍA Y ALTO CONTRASTE: Tonalidades grafito, platino, carbón y obsidiana con
 *    estados semánticos sobrios (esmeralda, ámbar, carmesí).
 * 3. CONTROL TOTAL POR TEMA: Cada elemento (pantalla, card, texto, botón, sidebar,
 *    divisor y estados) tiene su token exacto tanto para Tema Claro como Oscuro.
 */
@Immutable
data class ColoresFarmadon(
    // ── 1. Pantallas y Fondos ────────────────────────────────────────────
    val fondoBase: Color,
    val fondoSidebar: Color,
    val fondoModal: Color,
    val fondoOverlay: Color,

    // ── 2. Cards y Superficies ──────────────────────────────────────────
    val cardBase: Color,
    val cardElevada: Color,
    val cardHover: Color,
    val cardBorde: Color,

    // ── 3. Controles e Inputs (Legibilidad) ──────────────────────────────
    val inputFondo: Color,
    val inputFondoFoco: Color,
    val inputBorde: Color,
    val inputTexto: Color,
    val inputPlaceholder: Color,

    // ── 4. Jerarquía de Textos ──────────────────────────────────────────
    val textoPrincipal: Color,
    val textoSecundario: Color,
    val textoTerciario: Color,
    val textoInvertido: Color,

    // ── 4. Botones y Controles ──────────────────────────────────────────
    val botonPrimarioFondo: Color,
    val botonPrimarioTexto: Color,
    val botonSecundarioFondo: Color,
    val botonSecundarioBorde: Color,
    val botonSecundarioTexto: Color,
    val botonGhostTexto: Color,

    // ── 5. Sidebar y Navegación ────────────────────────────────────────
    val sidebarFondo: Color,
    val sidebarBorde: Color,
    val sidebarItemActivoFondo: Color,
    val sidebarItemActivoTexto: Color,
    val sidebarItemActivoIcono: Color,
    val sidebarItemInactivoTexto: Color,
    val sidebarItemInactivoIcono: Color,

    // ── 6. Bordes y Divisores ──────────────────────────────────────────
    val bordeSutil: Color,
    val bordeDefecto: Color,
    val bordeEnfoque: Color,
    val divisor: Color,

    // ── 7. Estados Comerciales Sobrios (Sin estridencias) ────────────────
    val estadoExito: Color,
    val exitoSutil: Color,
    val estadoAlerta: Color,
    val alertaSutil: Color,
    val estadoPeligro: Color,
    val peligroSutil: Color,
    val estadoNeutral: Color,
    val neutroSutil: Color,

    // ── 8. Efectos y Transparencias ────────────────────────────────────
    val cristal: Color,
    val velo: Color,
    val esTemaClaro: Boolean
) {
    // Aliases para compatibilidad con código existente
    val superficieDefecto: Color get() = cardBase
    val superficieElevada: Color get() = cardElevada
}

/**
 * Tono oficial Blanco Perlado AMOLED (Enterprise 2026).
 * Diseñado específicamente para pantallas OLED/AMOLED:
 * Ofrece un acabado perlado nítido, cristalino y elegante ([Color(0xFFF8FAFC)]),
 * eliminando el encandilamiento, la fatiga visual y el efecto halo sobre fondos negros puros.
 */
val BlancoPerladoAmoled: Color = Color(0xFFF8FAFC)

/** Paleta Comercial Modo Oscuro (Negro AMOLED Puro · Blanco Perlado AMOLED · Alto Contraste) */
val ColoresOscurosFarmadon = ColoresFarmadon(
    // Fondos (Negro AMOLED Puro 100%)
    fondoBase = Color(0xFF000000),
    fondoSidebar = Color(0xFF000000),
    fondoModal = Color(0xFF000000),
    fondoOverlay = Color(0xE6000000),

    // Cards y Superficies (Negro AMOLED Puro - Cero Gris, Cero Mate)
    cardBase = Color(0xFF000000),
    cardElevada = Color(0xFF000000),
    cardHover = Color(0xFF000000),
    cardBorde = Color(0xFF262626),

    // Inputs y Controles (Negro AMOLED Puro)
    inputFondo = Color(0xFF000000),
    inputFondoFoco = Color(0xFF000000),
    inputBorde = Color(0xFF2E2E2E),
    inputTexto = BlancoPerladoAmoled,
    inputPlaceholder = Color(0xFF71717A),

    // Textos (Blanco Perlado AMOLED · Confort Óptico Superior)
    textoPrincipal = BlancoPerladoAmoled,
    textoSecundario = Color(0xFFA1A1AA),
    textoTerciario = Color(0xFF71717A),
    textoInvertido = Color(0xFF000000),

    // Botones (Primario Blanco Perlado AMOLED, Secundario Negro AMOLED Puro con Borde Fino)
    botonPrimarioFondo = BlancoPerladoAmoled,
    botonPrimarioTexto = Color(0xFF000000),
    botonSecundarioFondo = Color(0xFF000000),
    botonSecundarioBorde = Color(0xFF2E2E2E),
    botonSecundarioTexto = BlancoPerladoAmoled,
    botonGhostTexto = Color(0xFFA1A1AA),

    // Sidebar (Negro AMOLED Puro)
    sidebarFondo = Color(0xFF000000),
    sidebarBorde = Color(0xFF1F1F1F),
    sidebarItemActivoFondo = Color(0xFF000000),
    sidebarItemActivoTexto = BlancoPerladoAmoled,
    sidebarItemActivoIcono = BlancoPerladoAmoled,
    sidebarItemInactivoTexto = Color(0xFF8E8E93),
    sidebarItemInactivoIcono = Color(0xFF7C7C80),

    // Bordes y Divisores (Finos y Neutros de Alto Contraste)
    bordeSutil = Color(0xFF1C1C1E),
    bordeDefecto = Color(0xFF262626),
    bordeEnfoque = Color(0xFF404040),
    divisor = Color(0xFF1F1F1F),

    // Estados
    estadoExito = Color(0xFF10B981),
    exitoSutil = Color(0x1A10B981),
    estadoAlerta = Color(0xFFF59E0B),
    alertaSutil = Color(0x1AF59E0B),
    estadoPeligro = Color(0xFFEF4444),
    peligroSutil = Color(0x1AEF4444),
    estadoNeutral = Color(0xFF71717A),
    neutroSutil = Color(0x1A71717A),

    // Efectos
    cristal = Color(0x0AFFFFFF),
    velo = Color(0xE6000000),
    esTemaClaro = false
)

/** Paleta Comercial Modo Claro (Blanco Perlado AMOLED · Enterprise Suave) */
val ColoresClarosFarmadon = ColoresFarmadon(
    // Fondos (Blanco Perlado AMOLED Lindo y Confortable)
    fondoBase = Color(0xFFF2F2F7), // Gris agrupado iOS: mismo tono tras la barra de estado y los paneles
    fondoSidebar = Color(0xFFFFFFFF),
    fondoModal = Color(0xFFFFFFFF),
    fondoOverlay = Color(0xB3000000), // Negro 70% para enfoque total

    // Cards: blancas con borde capilar sobre fondo Blanco Perlado AMOLED
    cardBase = Color(0xFFFFFFFF),
    cardElevada = BlancoPerladoAmoled, // Sub-secciones en blanco perlado
    cardHover = Color(0xFFF1F5F9),
    cardBorde = Color(0xFFE2E8F0), // Borde capilar suave

    // Inputs
    inputFondo = Color(0xFFFFFFFF), // Blanco puro para inputs
    inputFondoFoco = BlancoPerladoAmoled,
    inputBorde = Color(0xFFCBD5E1),
    inputTexto = Color(0xFF0F172A),
    inputPlaceholder = Color(0xFF8A94A6),

    // Textos
    textoPrincipal = Color(0xFF0F172A), // Negro Profundo para máxima nitidez
    textoSecundario = Color(0xFF334155),
    textoTerciario = Color(0xFF475569),
    textoInvertido = BlancoPerladoAmoled,

    // Botones
    botonPrimarioFondo = Color(0xFF000000), // Negro Puro para máxima autoridad
    botonPrimarioTexto = BlancoPerladoAmoled, // Blanco Perlado AMOLED
    botonSecundarioFondo = BlancoPerladoAmoled, // Botón secundario perlado suave
    botonSecundarioBorde = Color(0xFFE2E8F0),
    botonSecundarioTexto = Color(0xFF000000),
    botonGhostTexto = Color(0xFF48484A),

    // Sidebar
    sidebarFondo = Color(0xFFFFFFFF),
    sidebarBorde = Color(0xFFE2E8F0),
    sidebarItemActivoFondo = BlancoPerladoAmoled,
    sidebarItemActivoTexto = Color(0xFF000000),
    sidebarItemActivoIcono = Color(0xFF000000),
    sidebarItemInactivoTexto = Color(0xFF64748B),
    sidebarItemInactivoIcono = Color(0xFF64748B),

    // Bordes y Divisores (capilares)
    bordeSutil = Color(0xFFE2E8F0),
    bordeDefecto = Color(0xFFCBD5E1),
    bordeEnfoque = Color(0xFF000000),
    divisor = Color(0xFFE2E8F0),

    // Estados
    estadoExito = Color(0xFF059669),
    exitoSutil = Color(0xFFECFDF5),
    estadoAlerta = Color(0xFFD97706),
    alertaSutil = Color(0xFFFFFBEB),
    estadoPeligro = Color(0xFFDC2626),
    peligroSutil = Color(0xFFFEF2F2),
    estadoNeutral = Color(0xFF64748B),
    neutroSutil = BlancoPerladoAmoled,

    // Efectos
    cristal = Color(0x0F000000),
    velo = Color(0xB3FFFFFF),
    esTemaClaro = true
)

val LocalColoresFarmadon = staticCompositionLocalOf { ColoresOscurosFarmadon }
