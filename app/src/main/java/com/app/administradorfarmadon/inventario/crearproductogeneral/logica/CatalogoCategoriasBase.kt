package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

/**
 * Vocabulario base de categorías: una sola forma estable por familia.
 *
 * El problema que resuelve: la ayuda podía poner "Bebidas" a una gaseosa y
 * "Bebidas gaseosas" a la siguiente. Mismo tipo de producto, dos categorías
 * distintas, y el catálogo se llena de góndolas hermanas. Aquí cada familia
 * tiene UN nombre canónico y sus formas equivalentes; la ayuda elige de esta
 * lista y [ReglaCategoriaIa.canonica] devuelve siempre la misma.
 *
 * La farmacia manda: si ya tiene una categoría de esa familia (aunque se llame
 * distinto), se reutiliza esa y no se estrena otra. Esta lista es solo el punto
 * de partida para una farmacia nueva y la forma de reconocer equivalencias.
 */
object CatalogoCategoriasBase {

    /**
     * Familias base de una farmacia, con el nombre canónico que se propone.
     * Es la lista que viaja a la ayuda: fuera de aquí solo se inventa una
     * categoría si el producto de verdad no encaja en ninguna.
     */
    val FAMILIAS: List<String> = listOf(
        "Analgésicos",
        "Antiinflamatorios",
        "Antibióticos",
        "Antigripales",
        "Digestivos",
        "Vitaminas",
        "Cremas",
        "Cuidado personal",
        "Higiene bucal",
        "Bebés",
        "Diabetes",
        "Insumos médicos",
        "Gaseosas",
        "Bebidas",
        "Alimentos",
        "Limpieza",
        "Mascotas"
    )

    /**
     * Formas equivalentes de cada familia ("bebidas gaseosas" y "refrescos"
     * son la misma góndola que "Gaseosas"). La llave ya viene normalizada con
     * [CatalogoEmpaques.llaveCategoria], así tildes y mayúsculas no importan.
     */
    private val EQUIVALENTES: Map<String, String> = buildList {
        fun grupo(familia: String, vararg formas: String) {
            formas.forEach { forma -> add(CatalogoEmpaques.llaveCategoria(forma) to familia) }
        }
        grupo("Gaseosas", "gaseosas", "gaseosa", "bebidas gaseosas", "bebida gaseosa", "refrescos", "refresco", "soda")
        grupo("Bebidas", "bebidas", "bebida", "aguas", "agua", "jugos", "jugo", "rehidratantes")
        grupo("Analgésicos", "analgesicos", "calmantes")
        grupo("Antiinflamatorios", "antiinflamatorios", "desinflamantes")
        grupo("Antibióticos", "antibioticos")
        grupo("Antigripales", "antigripales", "gripe", "resfriados")
        grupo("Digestivos", "digestivos", "estomago", "gastricos")
        grupo("Vitaminas", "vitaminas", "suplementos", "multivitaminas")
        grupo("Cremas", "cremas", "crema", "pomadas", "pomada", "unguentos")
        grupo("Cuidado personal", "cuidado personal", "higiene personal", "aseo personal", "cuidado corporal")
        grupo("Higiene bucal", "higiene bucal", "dental", "pasta dental", "cepillo dental")
        grupo("Bebés", "bebes", "bebe", "panales", "pañales", "infantiles")
        grupo("Diabetes", "diabetes", "glucometros", "insulina")
        grupo("Insumos médicos", "insumos medicos", "material medico", "gasas", "algodon", "jeringas", "vendas")
        grupo("Alimentos", "alimentos", "lacteos", "snacks", "galletas", "abarrotes")
        grupo("Limpieza", "limpieza", "limpieza del hogar", "detergentes")
        grupo("Mascotas", "mascotas", "veterinario", "perros", "gatos")
    }.toMap()

    /**
     * Familia canónica de una categoría, si pertenece a una conocida.
     *
     * @param categoria Nombre escrito (de la ayuda o de la farmacia).
     * @return El nombre canónico de la familia, o "" si no es una de las base.
     */
    fun familiaDe(categoria: String): String {
        val clave = CatalogoEmpaques.llaveCategoria(categoria)
        if (clave.isBlank()) return ""
        EQUIVALENTES[clave]?.let { return it }
        return FAMILIAS.firstOrNull { CatalogoEmpaques.llaveCategoria(it) == clave }.orEmpty()
    }

    /**
     * Lista de familias en texto corrido, para el prompt de la ayuda.
     *
     * @return Nombres canónicos separados por " · ".
     */
    fun textoParaAyuda(): String = FAMILIAS.joinToString(" · ")
}
