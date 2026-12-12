package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.JerarquiaEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto

/**
 * Opciones reales para crear una presentación desde «Precios y Presentaciones».
 *
 * La pantalla no inventa listas: usa la misma forma farmacéutica que la ficha
 * del producto y conserva siempre el envase y la unidad que ya tienen las
 * presentaciones históricas. Así una ficha vieja se puede corregir sin que su
 * dato deje de estar visible, pero una presentación nueva nace vacía y solo se
 * completa cuando la persona escribe o elige algo.
 */
object OpcionesPresentacionPrecios {

    /**
     * Catálogo depurado para los selectores de la pestaña.
     *
     * @property empaques Envases compatibles con la forma, más los que ya usan
     *         las presentaciones existentes.
     * @property unidades Unidades compatibles con la forma, más las que ya usan
     *         las presentaciones existentes.
     */
    data class Opciones(
        val empaques: List<String>,
        val unidades: List<String>
    )

    /**
     * Construye las listas de la pestaña sin perder los datos históricos.
     *
     * @param tipoProducto Tipo guardado en la ficha ("MEDICAMENTO" o "GENERAL").
     * @param principioActivo Principio activo de la ficha.
     * @param formaFarmaceutica Forma clínica declarada.
     * @param empaqueBase Envase maestro del producto.
     * @param unidadBase Unidad maestra del producto.
     * @param presentaciones Presentaciones que ya existen en la ficha.
     * @return Envases y unidades disponibles para editar y para el alta.
     */
    fun calcular(
        tipoProducto: String,
        principioActivo: String,
        formaFarmaceutica: String,
        empaqueBase: String,
        unidadBase: String,
        presentaciones: List<PresentacionProducto>
    ): Opciones {
        val esMedicamento = esMedicamento(tipoProducto, principioActivo)
        val unidadesBase = unidadesPermitidasParaProducto(
            tipoProducto = tipoProducto,
            principioActivo = principioActivo,
            formaFarmaceutica = formaFarmaceutica,
            empaqueBase = empaqueBase,
            unidadBase = unidadBase
        )
        val empaquesForma = if (esMedicamento) {
            CatalogoFarmaceutico.obtenerEmpaquesPorForma(
                formaFarmaceutica,
                CatalogoEmpaques.EMPAQUES_VALIDOS
            )
        } else {
            CatalogoEmpaques.EMPAQUES_VALIDOS
        }
        val empBaseCanon = CatalogoEmpaques.normalizarEmpaque(empaqueBase)
        val uBaseCanon = CatalogoEmpaques.normalizarUnidad(unidadBase)
        val empaquesBase = empaquesForma.filter { emp ->
            val subCompatible = empBaseCanon.isBlank() ||
                JerarquiaEmpaques.permiteSubenvase(
                    empaqueRaiz = empBaseCanon,
                    empaqueHijo = emp,
                    unidadRaiz = uBaseCanon,
                    formaFarmaceutica = formaFarmaceutica
                )
            val unidadCompatible = uBaseCanon.isBlank() ||
                unidadesBase.any { u -> CatalogoEmpaques.combinaEnvaseYUnidad(emp, u) }
            subCompatible && unidadCompatible
        }.ifEmpty { empaquesForma }
        return Opciones(
            empaques = combinar(
                base = empaquesBase,
                extras = listOf(empaqueBase) + presentaciones.map { it.empaque }
            ),
            unidades = combinar(
                base = unidadesBase,
                extras = listOf(unidadBase) + presentaciones.map { it.unidadMedida }
            )
        )
    }

    /**
     * Unidades permitidas para crear subpresentaciones del producto sin mezclar
     * dimensiones físicas (líquido, peso o pieza discreta).
     *
     * @param tipoProducto Tipo guardado en la ficha ("MEDICAMENTO" o "GENERAL").
     * @param principioActivo Principio activo declarado.
     * @param formaFarmaceutica Forma farmacéutica clínica.
     * @param empaqueBase Envase maestro del producto.
     * @param unidadBase Unidad maestra del producto.
     * @return Unidades coherentes con el producto base y su forma farmacéutica.
     */
    fun unidadesPermitidasParaProducto(
        tipoProducto: String,
        principioActivo: String,
        formaFarmaceutica: String,
        empaqueBase: String,
        unidadBase: String
    ): List<String> {
        val esMedicamento = esMedicamento(tipoProducto, principioActivo)
        val unidadesForma = if (esMedicamento) {
            CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(
                formaFarmaceutica,
                CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS
            )
        } else {
            CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS
        }
        val uBaseCanon = CatalogoEmpaques.normalizarUnidad(unidadBase)
        if (uBaseCanon.isBlank()) return unidadesForma
        val filtradas = unidadesForma.filter { u ->
            JerarquiaEmpaques.unidadCompatibleConRaiz(
                unidadRaiz = uBaseCanon,
                unidadHija = u,
                empaqueRaiz = empaqueBase,
                formaFarmaceutica = formaFarmaceutica
            )
        }
        return filtradas.ifEmpty { listOf(uBaseCanon) }
    }

    /**
     * Dice si la ficha debe tratarse como medicamento para filtrar el catálogo.
     *
     * Es la misma regla que usa Editar Producto: el tipo guardado manda y, si
     * una ficha vieja no lo trae, el principio activo confirma la condición.
     *
     * @param tipoProducto Tipo guardado en la ficha.
     * @param principioActivo Principio activo declarado.
     * @return true si corresponde aplicar la forma farmacéutica.
     */
    fun esMedicamento(tipoProducto: String, principioActivo: String): Boolean =
        tipoProducto.trim().equals("MEDICAMENTO", ignoreCase = true) ||
            principioActivo.isNotBlank()

    /**
     * Une la lista canónica con los datos históricos sin duplicar por mayúsculas.
     *
     * @param base Opciones que permite la forma o el catálogo general.
     * @param extras Envases o unidades que ya existen en la ficha.
     * @return Lista limpia, con la opción canónica primero.
     */
    private fun combinar(base: List<String>, extras: List<String>): List<String> {
        val vistos = mutableSetOf<String>()
        return (base + extras)
            .map { it.trim() }
            .filter { it.isNotBlank() && vistos.add(it.lowercase()) }
    }
}
