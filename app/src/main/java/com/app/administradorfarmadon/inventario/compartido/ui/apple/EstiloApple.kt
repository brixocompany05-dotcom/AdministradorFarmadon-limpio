package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Lenguaje visual de la pantalla de Inventario: estilo iOS (Apple), no Material.
 *
 * Dueño único de colores, formas y tipografías de la pantalla (R25/F1). Lo
 * usan el panel de filtros, la barra superior, la cinta de métricas, la tabla
 * y el estado vacío: si mañana cambia la dirección visual, se cambia aquí y
 * todo el módulo acompaña, sin repetir valores por todos lados.
 *
 * Lo que cambia frente a Material:
 * - Fondo "agrupado" gris con tarjetas blancas encima (como Ajustes en iOS).
 * - Títulos de grupo en MAYÚSCULAS grises encima de cada tarjeta.
 * - Separadores de pelo, no líneas gruesas.
 * - Azul de acción de iOS para lo seleccionado, verde de iOS para los
 *   interruptores, gris de pista para botones y segmented control.
 * - Píldoras totalmente redondeadas y cápsulas donde Material usa rectángulos.
 * - Tipografía con tamaño de iOS (11-28sp) en vez de 9-12sp.
 */
object EstiloApple {

    /** Azul de acción de iOS (claro #007AFF / oscuro #0A84FF). */
    val acento: Color get() = if (FDColors.isDark) Color(0xFF0A84FF) else Color(0xFF007AFF)

    /** Verde del interruptor de iOS (claro #34C759 / oscuro #30D158). */
    val verdeInterruptor: Color get() = verde

    /** Verde de iOS: estado saludable (claro #34C759 / oscuro #30D158). */
    val verde: Color get() = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759)

    /** Ámbar de iOS: atención sin urgencia (claro #FF9500 / oscuro #FF9F0A). */
    val ambar: Color get() = if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)

    /** Rojo de iOS: riesgo real (claro #FF3B30 / oscuro #FF453A). */
    val rojo: Color get() = if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)

    /** Índigo de iOS (claro #5856D6 / oscuro #5E5CE6). */
    val indigo: Color get() = if (FDColors.isDark) Color(0xFF5E5CE6) else Color(0xFF5856D6)

    /** Púrpura de iOS (claro #AF52DE / oscuro #BF5AF2). */
    val purpura: Color get() = if (FDColors.isDark) Color(0xFFBF5AF2) else Color(0xFFAF52DE)

    /** Turquesa de iOS (claro #30B0C7 / oscuro #40C8E0). */
    val turquesa: Color get() = if (FDColors.isDark) Color(0xFF40C8E0) else Color(0xFF30B0C7)

    /** Gris grafito de iOS (claro #636366 / oscuro #8E8E93). */
    val grafito: Color get() = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF636366)

    /** Fondo "agrupado" de iOS: gris claro donde flotan las tarjetas. */
    val fondoAgrupado: Color get() = if (FDColors.isDark) Color(0xFF000000) else Color(0xFFF2F2F7)

    /** Tarjeta de grupo: blanca en claro, gris carbón en oscuro. */
    val fondoTarjeta: Color get() = if (FDColors.isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

    /** Fondo gris de pista: campos de búsqueda, botones suaves y segmented. */
    val fondoPista: Color get() = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)

    /** Borde fino de tarjeta: #2C2C2E en oscuro, #E2E8F0 en claro. */
    val bordeTarjeta: Color get() = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE2E8F0)

    /** Cabecera de panel iPadOS: #18181A en oscuro, #FAFAFC en claro. */
    val fondoCabeceraPanel: Color get() = if (FDColors.isDark) Color(0xFF18181A) else Color(0xFFFAFAFC)

    /** Lienzo interior de listas dentro del panel: #121214 en oscuro, #F8FAFC en claro. */
    val fondoLienzoInterior: Color get() = if (FDColors.isDark) Color(0xFF121214) else Color(0xFFF8FAFC)

    /** Superficie inset para métricas/detalles: #18181A en oscuro, #F8FAFC en claro. */
    val fondoSubbloque: Color get() = if (FDColors.isDark) Color(0xFF18181A) else Color(0xFFF8FAFC)

    /** Borde de subbloque inset: #262628 en oscuro, #EDF2F7 en claro. */
    val bordeSubbloque: Color get() = if (FDColors.isDark) Color(0xFF262628) else Color(0xFFEDF2F7)

    /** Color de texto de título de alto contraste: Blanco Perlado en oscuro, carbón #0F172A en claro. */
    val textoTitulo: Color get() = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)

    /** Color de texto secundario: #A1A1AA en oscuro, #64748B en claro. */
    val textoSecundario: Color get() = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF64748B)

    /** Color de texto atenuado (muted): #71717A en oscuro, #94A3B8 en claro. */
    val textoMuted: Color get() = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF94A3B8)

    /**
     * Píldora del segmento elegido en un control segmentado de iOS.
     *
     * En claro es blanca y flota sobre la pista gris. En oscuro **no** puede
     * ser blanca (una píldora blanca sobre negro AMOLED deslumbra) ni del mismo
     * gris que la pista (entonces no se vería qué está elegido): por eso es un
     * gris medio, el mismo que usa iOS en modo oscuro.
     */
    val segmentoActivo: Color get() = if (FDColors.isDark) Color(0xFF636366) else Color(0xFFFFFFFF)

    /**
     * Relleno "inset" de los campos de texto.
     *
     * Tiene que ser **distinto tanto del fondo de página como del de las
     * tarjetas**: si comparte valor con alguno de los dos, el campo se
     * desaparece y la persona no entiende dónde escribir. Por eso aquí no se
     * usa el gris del fondo agrupado (#F2F2F7 / #000000) sino el gris
     * "relleno secundario" de iOS.
     */
    val fondoCampo: Color get() = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE4E4E9)

    /** Separador de pelo de iOS. */
    val separador: Color get() = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFC6C6C8)

    /** Gris de los títulos de grupo y de los textos de valor. */
    val grisGrupo: Color get() = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6D6D72)

    /** Gris de los iconos y textos secundarios de iOS. */
    val grisIcono: Color get() = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF8E8E93)

    /** Radio de las tarjetas agrupadas. */
    val radioTarjeta = 16.dp

    /** Radio del panel continuo: la ficha completa que ocupa el lado derecho. */
    val radioPanel = 24.dp

    /** Radio de los recortes (zonas pintadas dentro del panel continuo). */
    val radioRecorte = 14.dp

    /**
     * Superficie del panel continuo: la base donde vive la ficha del proveedor.
     *
     * Es la MISMA superficie de las tarjetas agrupadas a propósito: cuando el
     * panel se apoya en una tarjeta, la persona lee una hoja, no un tablero de
     * cajas. Lo que separa las secciones son reglas de pelo, no bordes.
     */
    val fondoPanel: Color get() = fondoTarjeta

    /** Regla de pelo que separa las secciones dentro del panel continuo. */
    val reglaPanel: Color get() = separador

    /**
     * Sombra amplia y suave del panel continuo: lo despega del fondo sin
     * endurecer sus bordes (en modo oscuro la separación la hace el contraste).
     */
    val sombraPanel: Color get() = if (FDColors.isDark) Color(0x00000000) else Color(0x1A101828)

    /** Elevación del panel continuo: en oscuro no hace falta, el contraste basta. */
    val elevacionPanel: Dp get() = if (FDColors.isDark) 0.dp else 6.dp

    /** Parada alta del velo de acento de la cabecera del panel continuo. */
    val veloCabeceraAlto: Color get() = acento.copy(alpha = 0.14f)

    /** Parada baja del velo de cabecera: el acento se disuelve en el documento. */
    val veloCabeceraBajo: Color get() = acento.copy(alpha = 0f)

    /** Radio de las superficies de vidrio (barras flotantes). */
    val radioVidrio = 18.dp

    /**
     * Fondo de una superficie de "vidrio" de 2026: translúcida, para que la
     * página se intuzca por detrás y la barra parezca flotar sobre ella.
     */
    val fondoVidrio: Color
        get() = if (FDColors.isDark) Color(0xCC1C1C1E) else Color(0xD9FFFFFF)

    /** Borde luminoso del vidrio (el reflejo de la luz en el canto). */
    val bordeVidrio: Color
        get() = if (FDColors.isDark) Color(0x33FFFFFF) else Color(0x66FFFFFF)

    /** Fondo de la isla dinámica del POS: vidrio en claro, negro en oscuro (iPadOS). */
    val fondoIslaDinamica: Color get() = if (FDColors.isDark) Color(0xFF000000) else Color(0xFAFFFFFF)

    /** Borde fino de la isla dinámica sobre el contenido. */
    val bordeIslaDinamica: Color get() = if (FDColors.isDark) Color(0x33FFFFFF) else Color(0x14000000)

    /** Vidrio translúcido de la pestaña inactiva dentro de la isla expandida. */
    val vidrioIslaInactivo: Color get() = if (FDColors.isDark) Color(0x14FFFFFF) else Color(0x14000000)

    /** Texto principal de la isla dinámica: sigue al tema. */
    val textoIslaDinamica: Color get() = textoTitulo

    /** Texto sobre la píldora activa: siempre claro, en ambos modos. */
    val textoSobreAcentoIsla: Color get() = Color(0xFFFFFFFF)

    /** Sombra difusa de 2026: suave, amplia y con el color de la tinta. */
    val sombraSuave: Color
        get() = if (FDColors.isDark) Color(0x66000000) else Color(0x14101828)

    /** Radio de los campos de texto. */
    val radioCampo = 10.dp

    /** Superficie de vidrio principal del acceso (claro y oscuro). */
    val fondoTarjetaVidrioLogin: Color
        get() = if (FDColors.isDark) Color(0xE010131C) else Color(0xF5FFFFFF)

    /** Borde sutil de la tarjeta de vidrio del acceso. */
    val bordeTarjetaVidrioLogin: Color
        get() = if (FDColors.isDark) Color(0x1CFFFFFF) else Color(0xFFE2E8F0)

    /** Panel inset del teclado integrado en el acceso. */
    val fondoPanelTecladoLogin: Color
        get() = if (FDColors.isDark) Color(0xFF0A0D14) else Color(0xFFF3F4F8)

    /** Borde sutil del panel inset del teclado. */
    val bordePanelTecladoLogin: Color
        get() = if (FDColors.isDark) Color(0x14FFFFFF) else Color(0xFFE2E8F0)

    /** Relleno del campo de texto en reposo dentro del acceso. */
    val fondoCampoLogin: Color
        get() = if (FDColors.isDark) Color(0xFF1A1F2B) else Color(0xFFEAECEF)

    /** Relleno sutil del campo de texto activo dentro del acceso. */
    val fondoCampoLoginActivo: Color
        get() = if (FDColors.isDark) Color(0xFF0E2038) else Color(0xFFEBF4FF)

    /** Borde hairline del campo de texto en reposo dentro del acceso. */
    val bordeCampoLogin: Color
        get() = if (FDColors.isDark) Color(0x18FFFFFF) else Color(0xFFD5DCE6)

    /** Fondo de píldora rápida (ej. dominios de correo) en reposo. */
    val fondoPillLogin: Color
        get() = if (FDColors.isDark) Color(0xFF181D28) else Color(0xFFEDEFF4)

    /** Borde hairline de píldora rápida en reposo. */
    val bordePillLogin: Color
        get() = if (FDColors.isDark) Color(0x16FFFFFF) else Color(0xFFD5DCE6)

    /** Título grande de iOS (arriba a la izquierda). */
    val tituloGrande: TextStyle get() = FDType.Heading1.copy(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold
    )

    /** Título de sección de iOS. */
    val tituloSeccion: TextStyle get() = FDType.Heading2.copy(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold
    )

    /** Título de grupo en mayúsculas, como en Ajustes de iOS. */
    val tituloGrupo: TextStyle get() = FDType.Label.copy(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = grisGrupo
    )

    /** Etiqueta de columna de tabla de iOS (mayúsculas, gris). */
    val tituloColumna: TextStyle get() = FDType.Label.copy(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        color = grisGrupo
    )

    /** Cuerpo de iOS (17-15sp). */
    val cuerpo: TextStyle get() = FDType.Body.copy(fontSize = 15.sp, lineHeight = 20.sp)

    /** Cuerpo pequeño de iOS (13-14sp). */
    val cuerpoPequeno: TextStyle get() = FDType.Body.copy(fontSize = 13.sp, lineHeight = 17.sp)

    /** Texto auxiliar de iOS (13sp), para notas al pie de un grupo. */
    val auxiliar: TextStyle get() = FDType.Caption.copy(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp
    )

    /** Cifra grande de iOS para indicadores y métricas. */
    val cifra: TextStyle get() = FDType.Heading2.copy(
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    )
}
