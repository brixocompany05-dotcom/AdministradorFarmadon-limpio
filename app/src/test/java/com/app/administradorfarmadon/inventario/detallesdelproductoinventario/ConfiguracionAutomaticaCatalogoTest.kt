package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ConfiguracionAutomaticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProveedorHabitualProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del barrido del catálogo.
 *
 * Regla: solo se revisa lo que está activo, con el ajuste encendido y con la
 * fecha vencida; el proveedor sale de la ficha o de lotes que coinciden.
 */
class ConfiguracionAutomaticaCatalogoTest {

    private fun producto(
        activo: Boolean = true,
        auto: Boolean = true,
        proximaRevisionMs: Long = 0L,
        proveedorBaseId: String = "",
        proveedoresDeLotes: List<String> = emptyList()
    ): MoldeProductos = MoldeProductos().apply {
        this.activo = activo
        this.configuracionAutomatica = auto
        this.proximaRevisionAutomaticaMs = proximaRevisionMs
        this.proveedorBaseId = proveedorBaseId
        this.lotes = proveedoresDeLotes.mapIndexed { indice, proveedorId ->
            "L$indice" to LoteProducto(
                numero = "L$indice",
                cantidad = 1.0,
                vencimiento = "12/2028",
                proveedorId = proveedorId
            )
        }.toMap()
    }

    @Test
    fun `revisa solo lo que ya vencio y esta activo con ajuste encendido`() {
        val ahora = 1_700_000_000_000L

        assertTrue(ConfiguracionAutomaticaProducto.debeRevisarse(producto(), ahora))
        assertFalse(
            ConfiguracionAutomaticaProducto.debeRevisarse(
                producto(proximaRevisionMs = ahora + 1_000L),
                ahora
            )
        )
        assertFalse(ConfiguracionAutomaticaProducto.debeRevisarse(producto(activo = false), ahora))
        assertFalse(ConfiguracionAutomaticaProducto.debeRevisarse(producto(auto = false), ahora))
    }

    @Test
    fun `el proveedor de la ficha manda sobre los lotes`() {
        val ficha = producto(
            proveedorBaseId = "PROV-FICHA",
            proveedoresDeLotes = listOf("PROV-LOTE")
        )

        assertEquals("PROV-FICHA", ProveedorHabitualProducto.resolver(ficha))
    }

    @Test
    fun `sin proveedor base usa el de los lotes solo si todos coinciden`() {
        val coinciden = producto(proveedoresDeLotes = listOf("PROV-A", "PROV-A"))
        val mezclados = producto(proveedoresDeLotes = listOf("PROV-A", "PROV-B"))

        assertEquals("PROV-A", ProveedorHabitualProducto.resolver(coinciden))
        assertEquals("", ProveedorHabitualProducto.resolver(mezclados))
    }

    @Test
    fun `sin proveedor ni lotes no inventa un proveedor`() {
        assertEquals("", ProveedorHabitualProducto.resolver(producto()))
    }
}
