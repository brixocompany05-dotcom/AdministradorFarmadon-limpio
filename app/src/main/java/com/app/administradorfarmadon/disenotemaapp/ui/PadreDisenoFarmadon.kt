package com.app.administradorfarmadon.disenotemaapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.BlancoPerladoAmoled
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.ColoresClarosFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.ColoresFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.ColoresOscurosFarmadon
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.LocalColoresFarmadon

/**
 * Clase Padre Canónica de Diseño y Tema para toda la aplicación Farmadon.
 *
 * Implementa estrictamente el Modelo Padre-Hijos (Single Source of Truth - R25 de AGENTS.md):
 * 1. SSOT de Zoom (Escala Visual):
 *    - Gobierna la escala global fijada exactamente al 100% ([FACTOR_ZOOM_GLOBAL] = 1.00f).
 *    - Cualquier cambio en este Padre alcanza en cascada a cada pantalla, diálogo, tarjeta,
 *      texto y componente del sistema sin dejar huérfanos ni copias locales.
 *
 * 2. SSOT de Colores (Paletas Corporativas):
 *    - Centraliza las paletas inmutables para Tema Oscuro ([coloresOscuros]) y Tema Claro ([coloresClaros]).
 *    - Resuelve determinísticamente la paleta vigente mediante [resolverColores].
 *    - Todos los componentes del sistema ([FDColors], [SidebarTheme], [TokensFarmadon], [FarmadonAppTheme])
 *      derivan de forma directa y sincronizada de este único Padre.
 */
object PadreDisenoFarmadon {

    /**
     * Local para verificar si la escala canónica del Padre ya fue aplicada en la jerarquía actual.
     * Previene matemáticamente cualquier sobre-escalado accidental (ej. 1.00 * 1.00 = 1.00f)
     * garantizando que toda la aplicación permanezca exactamente a la escala canónica sin excepciones.
     */
    val LocalTemaPadreAplicado = staticCompositionLocalOf { false }

    /**
     * Factor de escala global inmutable de la aplicación.
     * Fijado de forma estricta al 100% (1.00f, +5% respecto al valor previo de 0.95f).
     */
    const val FACTOR_ZOOM_GLOBAL: Float = 1.00f

    /**
     * Propiedad de acceso al factor de zoom global.
     * Permite a los consumidores consultar la escala oficial autorizada por el Padre.
     */
    val factorZoom: Float
        get() = FACTOR_ZOOM_GLOBAL

    /**
     * Paleta oficial canónica para Modo Oscuro (Negro AMOLED Puro 100% · Cero Gris, Cero Mate · Alto Contraste).
     */
    val coloresOscuros: ColoresFarmadon = ColoresOscurosFarmadon

    /**
     * Paleta oficial canónica para Modo Claro (Blanco Perlado AMOLED · Enterprise Suave).
     */
    val coloresClaros: ColoresFarmadon = ColoresClarosFarmadon

    /**
     * Tono oficial canónico Blanco Perlado AMOLED ([BlancoPerladoAmoled]).
     * Ofrece confort óptico de grado quirúrgico sin encandilamiento ni halo sobre negro absoluto.
     */
    val blancoPerlado: Color = BlancoPerladoAmoled

    /**
     * Resuelve la paleta de colores canónica correspondiente según el modo visual seleccionado.
     *
     * @param esTemaOscuro Indica si se debe resolver la paleta para modo oscuro (true) o claro (false).
     * @return Instancia inmutable de [ColoresFarmadon] autorizada por el Padre.
     */
    fun resolverColores(esTemaOscuro: Boolean): ColoresFarmadon =
        if (esTemaOscuro) coloresOscuros else coloresClaros

    /**
     * Proporciona acceso reactivo a los colores inyectados en la composición actual.
     */
    val colores: ColoresFarmadon
        @Composable
        @ReadOnlyComposable
        get() = LocalColoresFarmadon.current

    /**
     * Construye una nueva instancia de [Density] aplicando la escala canónica del Padre (100%),
     * preservando el escalado de fuente del usuario ([Density.fontScale]) para accesibilidad visual.
     *
     * @param densidadBase Densidad física nativa del dispositivo.
     * @param factor Escala a aplicar, por defecto [factorZoom] (1.00f).
     * @return [Density] configurada con la escala del Padre.
     */
    fun crearDensidadEscalada(
        densidadBase: Density,
        factor: Float = factorZoom
    ): Density = Density(
        density = densidadBase.density * factor,
        fontScale = densidadBase.fontScale
    )
}
