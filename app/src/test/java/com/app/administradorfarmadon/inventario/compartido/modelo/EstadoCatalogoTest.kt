package com.app.administradorfarmadon.inventario.compartido.modelo

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El esqueleto de carga solo se enciende cuando no hay nada que mostrar y la
 * espera sigue viva. Un vacío confirmado por la nube es un vacío real.
 */
class EstadoCatalogoTest {

    @Test
    fun `cargando muestra esqueleto`() {
        assertTrue(EstadoCatalogo.Cargando.muestraEsqueleto())
    }

    @Test
    fun `vacio que todavia sincroniza muestra esqueleto`() {
        assertTrue(EstadoCatalogo.Disponible(emptyList<String>(), sincronizando = true).muestraEsqueleto())
    }

    @Test
    fun `vacio confirmado no muestra esqueleto`() {
        assertFalse(EstadoCatalogo.Disponible(emptyList<String>(), sincronizando = false).muestraEsqueleto())
    }

    @Test
    fun `con datos no muestra esqueleto aunque sincronice`() {
        assertFalse(EstadoCatalogo.Disponible(listOf("Crema"), sincronizando = true).muestraEsqueleto())
    }

    @Test
    fun `sin acceso no muestra esqueleto eterno`() {
        assertFalse(EstadoCatalogo.SinAcceso("Sin permiso").muestraEsqueleto())
    }
}
