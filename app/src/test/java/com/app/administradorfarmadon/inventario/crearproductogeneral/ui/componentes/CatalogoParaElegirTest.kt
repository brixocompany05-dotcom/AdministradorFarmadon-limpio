package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del catálogo que dibuja el panel derecho.
 *
 * El criterio que se protege aquí es la honestidad del panel: si la nube no
 * entregó la lista, el panel no puede vestirse de "catálogo vacío" (R28/F6);
 * y lo que la persona escribe tiene que filtrar los valores reales, sin
 * inventar ninguno.
 */
class CatalogoParaElegirTest {

    /** Crea un catálogo de prueba con los valores dados. */
    private fun catalogo(
        valores: List<String>,
        busqueda: String = "",
        estado: EstadoCatalogo<String> = EstadoCatalogo.Disponible(valores, sincronizando = false)
    ) = CatalogoParaElegir(
        titulo = "Categoría",
        textoNuevo = "+ Crear nueva categoría",
        estado = estado,
        valorElegido = "",
        busqueda = busqueda,
        busquedaActiva = busqueda.isNotBlank(),
        textoCrear = null,
        onBuscar = {},
        onElegir = {},
        onCrear = {},
        onActivarBusqueda = {},
        onCerrar = {}
    )

    @Test
    fun `el panel toma los valores reales del catalogo`() {
        assertEquals(listOf("Antibióticos", "Analgésicos"), catalogo(listOf("Antibióticos", "Analgésicos")).valores)
    }

    @Test
    fun `la busqueda filtra los valores reales sin inventar ninguno`() {
        val panel = catalogo(listOf("Antibióticos", "Analgésicos", "Antiinflamatorios"), busqueda = "anti")
        assertEquals(listOf("Antibióticos", "Antiinflamatorios"), panel.valoresFiltrados)
    }

    @Test
    fun `la busqueda no distingue mayusculas`() {
        val panel = catalogo(listOf("Antibióticos"), busqueda = "ANTIB")
        assertEquals(listOf("Antibióticos"), panel.valoresFiltrados)
    }

    @Test
    fun `un catalogo sin acceso no inventa una lista`() {
        val causa = "Tu sesión venció. Vuelve a iniciar sesión."
        val panel = catalogo(emptyList(), estado = EstadoCatalogo.SinAcceso(causa))
        assertTrue(panel.valores.isEmpty())
        val sinAcceso = panel.estado as EstadoCatalogo.SinAcceso
        assertEquals(causa, sinAcceso.mensaje)
    }

    @Test
    fun `un catalogo que aun no contesta no se disfraza de vacio confirmado`() {
        val panel = catalogo(emptyList(), estado = EstadoCatalogo.Cargando)
        assertTrue(panel.estado.muestraEsqueleto())
    }

    @Test
    fun `un catalogo vacio confirmado es un vacio de verdad`() {
        val panel = catalogo(emptyList())
        assertFalse(panel.estado.muestraEsqueleto())
        assertTrue(panel.valores.isEmpty())
    }
}
