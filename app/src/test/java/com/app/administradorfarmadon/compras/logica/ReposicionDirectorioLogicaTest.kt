package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la búsqueda del directorio de reposición y de la verdad del
 * carrito cuando un producto cambió de proveedor o desapareció del inventario.
 *
 * Regla de negocio: la búsqueda debe encontrar proveedores (nombre, RUC,
 * contacto, teléfono) y productos; el carrito debe mostrar todo lo que se
 * enviará y nunca dejar líneas huérfanas sin salida.
 */
class ReposicionDirectorioLogicaTest {

    private fun producto(
        id: String,
        nombre: String,
        proveedorId: String,
        categoria: String = "Analgésico",
        codigo: String = "COD-$id"
    ): PharmProduct = PharmProduct(
        id = id,
        name = nombre,
        presentation = "Caja",
        code = codigo,
        category = categoria,
        stock = 10,
        minStock = 2,
        expiryDate = "2027-01-01",
        status = "Disponible",
        purchasePrice = 5.0,
        proveedor = "Proveedor $proveedorId",
        proveedorId = proveedorId
    )

    private val alfa = Proveedor(
        id = "p1",
        nombre = "Droguería Alfa",
        idFiscal = "20100000001",
        contacto = "Juan Pérez",
        telefono = "999111222"
    )
    private val beta = Proveedor(
        id = "p2",
        nombre = "Laboratorio Beta",
        idFiscal = "20200000002"
    )

    private fun grupos(): Map<String, List<PharmProduct>> = mapOf(
        "p1" to listOf(
            producto("a1", "Paracetamol 500 mg", "p1"),
            producto("a2", "Ibuprofeno 400 mg", "p1")
        ),
        "p2" to listOf(
            producto("b1", "Amoxicilina 500 mg", "p2", categoria = "Antibiótico")
        ),
        "Sin Proveedor" to listOf(
            producto("c1", "Suero oral", "", categoria = "Hidratación")
        )
    )

    @Test
    fun `buscar por nombre de proveedor conserva su capitulo completo`() {
        val visibles = filtrarGruposDirectorio(grupos(), "alfa", listOf(alfa, beta))

        assertEquals(listOf("p1"), visibles.keys.toList())
        assertEquals(2, visibles["p1"]?.size)
    }

    @Test
    fun `la busqueda ignora tildes y mayusculas`() {
        val visibles = filtrarGruposDirectorio(grupos(), "DROGUERIA alfa", listOf(alfa, beta))

        assertEquals(listOf("p1"), visibles.keys.toList())
    }

    @Test
    fun `la busqueda encuentra por palabras en cualquier orden`() {
        val proveedor = filtrarGruposDirectorio(grupos(), "alfa drogueria", listOf(alfa, beta))
        assertEquals(listOf("p1"), proveedor.keys.toList())

        val producto = filtrarGruposDirectorio(grupos(), "500 paracetamol", listOf(alfa, beta))
        assertEquals(listOf("a1"), producto["p1"]?.map { it.id })
    }

    @Test
    fun `buscar por RUC encuentra al proveedor`() {
        val visibles = filtrarGruposDirectorio(grupos(), "20200000002", listOf(alfa, beta))

        assertEquals(listOf("p2"), visibles.keys.toList())
        assertEquals("b1", visibles["p2"]?.first()?.id)
    }

    @Test
    fun `buscar por contacto del proveedor encuentra su capitulo`() {
        val visibles = filtrarGruposDirectorio(grupos(), "juan pérez", listOf(alfa, beta))

        assertEquals(listOf("p1"), visibles.keys.toList())
    }

    @Test
    fun `buscar por producto recorta el capitulo a las coincidencias`() {
        val visibles = filtrarGruposDirectorio(grupos(), "ibuprofeno", listOf(alfa, beta))

        assertEquals(listOf("p1"), visibles.keys.toList())
        assertEquals(listOf("a2"), visibles["p1"]?.map { it.id })
    }

    @Test
    fun `buscar por categoria encuentra el producto aunque el proveedor no coincida`() {
        val visibles = filtrarGruposDirectorio(grupos(), "antibiótico", listOf(alfa, beta))

        assertEquals(listOf("p2"), visibles.keys.toList())
        assertEquals(listOf("b1"), visibles["p2"]?.map { it.id })
    }

    @Test
    fun `un texto sin coincidencias devuelve un mapa vacio`() {
        val visibles = filtrarGruposDirectorio(grupos(), "no-existe-xyz", listOf(alfa, beta))

        assertTrue(visibles.isEmpty())
    }

    @Test
    fun `busqueda en blanco devuelve el directorio intacto`() {
        val original = grupos()
        val visibles = filtrarGruposDirectorio(original, "   ", listOf(alfa, beta))

        assertEquals(original, visibles)
    }

    @Test
    fun `el grupo sin proveedor se puede encontrar por su nombre`() {
        val visibles = filtrarGruposDirectorio(grupos(), "sin proveedor", listOf(alfa, beta))

        assertEquals(listOf("Sin Proveedor"), visibles.keys.toList())
    }

    @Test
    fun `el carrito incluye un producto que hoy pertenece a otro proveedor`() {
        val catalogoProveedor = listOf(producto("a1", "Paracetamol", "p1"))
        val catalogoGlobal = catalogoProveedor + listOf(producto("b1", "Amoxicilina", "p2"))
        val carro = mapOf("a1" to 2, "b1" to 3)

        val productos = productosDelCarrito(catalogoProveedor, catalogoGlobal, carro)

        assertEquals(listOf("a1", "b1"), productos.map { it.id })
    }

    @Test
    fun `el carrito no duplica ni inventa productos sin cantidad`() {
        val catalogoProveedor = listOf(producto("a1", "Paracetamol", "p1"))
        val catalogoGlobal = catalogoProveedor + listOf(producto("b1", "Amoxicilina", "p2"))

        val productos = productosDelCarrito(
            catalogoProveedor = catalogoProveedor,
            catalogoGlobal = catalogoGlobal,
            carro = mapOf("a1" to 1, "b1" to 0)
        )

        assertEquals(listOf("a1"), productos.map { it.id })
    }

    @Test
    fun `detecta lineas que ya no existen en el inventario`() {
        val catalogoGlobal = listOf(producto("a1", "Paracetamol", "p1"))
        val carro = mapOf("a1" to 2, "fantasma" to 4)

        val huerfanos = idsFueraDeInventario(carro, catalogoGlobal)

        assertEquals(listOf("fantasma"), huerfanos)
    }

    @Test
    fun `sin inventario cargado no se declaran huerfanos`() {
        val huerfanos = idsFueraDeInventario(mapOf("a1" to 1), emptyList())

        assertTrue(huerfanos.isEmpty())
    }
}
