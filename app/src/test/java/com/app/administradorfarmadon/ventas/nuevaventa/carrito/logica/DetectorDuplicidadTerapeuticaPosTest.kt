package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ProductoBase
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectorDuplicidadTerapeuticaPosTest {

    private fun crearProducto(
        id: String,
        nombre: String,
        principioLegacy: String = "",
        principiosActivos: List<PrincipioActivoProducto> = emptyList()
    ): MoldeProductos {
        return MoldeProductos(
            productoBase = ProductoBase(
                indice = id,
                nombre = nombre,
                principioActivo = principioLegacy,
                principiosActivos = principiosActivos
            )
        )
    }

    private fun itemCarrito(id: String, nombre: String, presentacionId: String = "p1"): ItemVenta {
        return ItemVenta(
            productoId = id,
            nombreProducto = nombre,
            presentacionId = presentacionId,
            presentacionNombre = "Caja",
            cantidad = 1,
            precioUnitario = 8.0,
            subtotal = 8.0
        )
    }

    @Test
    fun detectaDuplicidadEntreAntigripalCombinadoYParacetamolMono() {
        val panadol = crearProducto(
            id = "prod_panadol",
            nombre = "Panadol antigripal",
            principiosActivos = listOf(
                PrincipioActivoProducto(nombre = "Paracetamol", concentracion = "500 mg"),
                PrincipioActivoProducto(nombre = "Clorfenamina", concentracion = "2 mg")
            )
        )
        val paracetamol = crearProducto(
            id = "prod_parac",
            nombre = "Paracetamol 500 mg",
            principioLegacy = "Paracetamol 500 mg"
        )

        val (_, ingredientes) = DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
            formulasActuales = emptyMap(),
            ingredientesActuales = emptyMap(),
            productos = listOf(panadol, paracetamol)
        )

        val state = NuevaVentaUiState(
            carrito = listOf(
                itemCarrito("prod_panadol", "Panadol antigripal"),
                itemCarrito("prod_parac", "Paracetamol 500 mg")
            ),
            ingredientesPorProducto = ingredientes
        )

        assertEquals(1, state.alertasDuplicidadTerapeutica.size)
        val alerta = state.alertasDuplicidadTerapeutica.first()
        assertEquals("paracetamol", alerta.ingredienteClave)
        assertEquals(listOf("Panadol antigripal", "Paracetamol 500 mg"), alerta.productosInvolucrados)
    }

    @Test
    fun normalizaAcentosYMayusculasYSeEliminaAlRetirarUnProducto() {
        val p1 = crearProducto(
            id = "prod_1",
            nombre = "Ácido Acetilsalicílico Genfar",
            principioLegacy = "Ácido Acetilsalicílico 100 mg"
        )
        val p2 = crearProducto(
            id = "prod_2",
            nombre = "Aspirina Protect",
            principioLegacy = "acido acetilsalicilico"
        )

        val (_, ingredientes) = DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
            formulasActuales = emptyMap(),
            ingredientesActuales = emptyMap(),
            productos = listOf(p1, p2)
        )

        val stateConChoque = NuevaVentaUiState(
            carrito = listOf(
                itemCarrito("prod_1", "Ácido Acetilsalicílico Genfar"),
                itemCarrito("prod_2", "Aspirina Protect")
            ),
            ingredientesPorProducto = ingredientes
        )
        assertEquals(1, stateConChoque.alertasDuplicidadTerapeutica.size)

        val stateTrasQuitar = stateConChoque.copy(
            carrito = listOf(itemCarrito("prod_1", "Ácido Acetilsalicílico Genfar"))
        )
        assertTrue(stateTrasQuitar.alertasDuplicidadTerapeutica.isEmpty())
    }

    @Test
    fun noDisparaFalsaAlarmaConMismoProductoEnDosPresentacionesNiConProductosSinPrincipioActivo() {
        val parac = crearProducto(
            id = "prod_parac",
            nombre = "Paracetamol 500 mg",
            principioLegacy = "Paracetamol"
        )
        val alcohol = crearProducto(id = "prod_alc", nombre = "Alcohol en gel 500 ml")
        val amox = crearProducto(
            id = "prod_amox",
            nombre = "Amoxicilina 500 mg",
            principioLegacy = "Amoxicilina"
        )

        val (_, ingredientes) = DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
            formulasActuales = emptyMap(),
            ingredientesActuales = emptyMap(),
            productos = listOf(parac, alcohol, amox)
        )

        val state = NuevaVentaUiState(
            carrito = listOf(
                itemCarrito("prod_parac", "Paracetamol 500 mg", presentacionId = "caja"),
                itemCarrito("prod_parac", "Paracetamol 500 mg", presentacionId = "blister"),
                itemCarrito("prod_alc", "Alcohol en gel 500 ml"),
                itemCarrito("prod_amox", "Amoxicilina 500 mg")
            ),
            ingredientesPorProducto = ingredientes
        )

        assertTrue(state.alertasDuplicidadTerapeutica.isEmpty())
        assertTrue(BuscadorEquivalentesPos.extraerIngredientesActivos(alcohol).isEmpty())
    }

    @Test
    fun detectarMultiplesPrincipiosActivosRepetidosEnElMismoCarrito() {
        val comp1 = crearProducto(
            id = "c1",
            nombre = "Antigripal Forte",
            principiosActivos = listOf(
                PrincipioActivoProducto(nombre = "Paracetamol"),
                PrincipioActivoProducto(nombre = "Ibuprofeno")
            )
        )
        val par = crearProducto(id = "p1", nombre = "Paracetamol", principioLegacy = "Paracetamol")
        val ibu = crearProducto(id = "i1", nombre = "Ibuprofeno", principioLegacy = "Ibuprofeno")

        val (_, ingredientes) = DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
            formulasActuales = emptyMap(),
            ingredientesActuales = emptyMap(),
            productos = listOf(comp1, par, ibu)
        )

        val alertas = DetectorDuplicidadTerapeuticaPos.detectar(
            carrito = listOf(
                itemCarrito("c1", "Antigripal Forte"),
                itemCarrito("p1", "Paracetamol"),
                itemCarrito("i1", "Ibuprofeno")
            ),
            ingredientesPorProducto = ingredientes
        )

        assertEquals(2, alertas.size)
        assertEquals(setOf("paracetamol", "ibuprofeno"), alertas.map { it.ingredienteClave }.toSet())
    }

    @Test
    fun detectaDuplicidadAunqueLaDosisEsteEscritaDentroDelNombreDelPrincipioActivo() {
        val conDosisEnNombre = crearProducto(
            id = "p_dosis",
            nombre = "Antigripal Plus",
            principiosActivos = listOf(
                PrincipioActivoProducto(nombre = "Paracetamol 500 mg + Cafeina 30 mg")
            )
        )
        val limpio = crearProducto(
            id = "p_limpio",
            nombre = "Paracetamol 500 mg",
            principiosActivos = listOf(PrincipioActivoProducto(nombre = "Paracetamol", concentracion = "500 mg"))
        )

        val (_, ingredientes) = DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
            formulasActuales = emptyMap(),
            ingredientesActuales = emptyMap(),
            productos = listOf(conDosisEnNombre, limpio)
        )

        val alertas = DetectorDuplicidadTerapeuticaPos.detectar(
            carrito = listOf(
                itemCarrito("p_dosis", "Antigripal Plus"),
                itemCarrito("p_limpio", "Paracetamol 500 mg")
            ),
            ingredientesPorProducto = ingredientes
        )

        assertEquals(1, alertas.size)
        assertEquals("paracetamol", alertas.first().ingredienteClave)
    }
}
