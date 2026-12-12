package com.app.administradorfarmadon.configuracion.usuarios.logica

import com.app.administradorfarmadon.modulos.domain.ModuloResuelto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la matriz profesional de permisos por rol.
 *
 * Verifican que el punto de partida de cada rol sea el acordado y que un rol
 * personalizado conserve todas las herramientas para que el dueño ajuste.
 */
class PresetPermisosRolTest {

    private val plan = listOf(
        modulo("ventas", "Punto de Venta (POS)"),
        modulo("inventario", "Inventario y Stock"),
        modulo("compras", "Compras y Proveedores"),
        modulo("facturacion", "Facturación Electrónica"),
        modulo("sucursales", "Sucursales y Sedes"),
        modulo("clientes_crm", "CRM y Fidelización"),
        modulo("reportes", "Analítica y Reportes"),
        modulo("soporte", "Soporte al Cliente")
    )

    @Test
    fun `cajero solo opera mostrador inventario clientes y soporte`() {
        val permisos = PresetPermisosRol.permisosPara("Cajero", plan)

        assertTrue(permisos.getValue("ventas"))
        assertTrue(permisos.getValue("inventario"))
        assertTrue(permisos.getValue("clientes_crm"))
        assertTrue(permisos.getValue("soporte"))
        assertFalse(permisos.getValue("compras"))
        assertFalse(permisos.getValue("facturacion"))
        assertFalse(permisos.getValue("sucursales"))
        assertFalse(permisos.getValue("reportes"))
    }

    @Test
    fun `supervisor suma compras y reportes pero no facturacion ni sedes`() {
        val permisos = PresetPermisosRol.permisosPara("Supervisor", plan)

        assertTrue(permisos.getValue("compras"))
        assertTrue(permisos.getValue("reportes"))
        assertFalse(permisos.getValue("facturacion"))
        assertFalse(permisos.getValue("sucursales"))
    }

    @Test
    fun `administrador opera todo menos la estructura de sedes`() {
        val permisos = PresetPermisosRol.permisosPara("Administrador", plan)

        assertTrue(permisos.getValue("facturacion"))
        assertTrue(permisos.getValue("compras"))
        assertTrue(permisos.getValue("reportes"))
        assertFalse(permisos.getValue("sucursales"))
    }

    @Test
    fun `dueno conserva todas las herramientas del plan`() {
        val permisos = PresetPermisosRol.permisosPara("Dueño", plan)

        assertEquals(plan.size, permisos.size)
        assertTrue(permisos.values.all { it })
    }

    @Test
    fun `rol personalizado no pierde herramientas por defecto`() {
        val permisos = PresetPermisosRol.permisosPara("Almacén nocturno", plan)

        assertNull(PresetPermisosRol.recomendadosPara("Almacén nocturno"))
        assertEquals(plan.size, permisos.size)
        assertTrue(permisos.values.all { it })
    }

    @Test
    fun `farmaceutico con acento reconoce su preset`() {
        val permisos = PresetPermisosRol.permisosPara("Farmacéutico", plan)

        assertTrue(permisos.getValue("ventas"))
        assertTrue(permisos.getValue("inventario"))
        assertFalse(permisos.getValue("facturacion"))
    }

    @Test
    fun `supervisor solo recibe operar dinero como permiso especial`() {
        val permisos = PresetPermisosRol.permisosEspecialesPara("Supervisor")

        assertEquals(6, permisos.size)
        assertTrue(permisos.getValue("operar_dinero"))
        assertFalse(permisos.getValue("gestionar_personal"))
        assertFalse(permisos.getValue("gestionar_sedes"))
        assertFalse(permisos.getValue("configurar_pos"))
        assertFalse(permisos.getValue("configurar_pagos"))
        assertFalse(permisos.getValue("configurar_facturacion"))
    }

    @Test
    fun `administrador recibe toda la configuracion y el dinero`() {
        val permisos = PresetPermisosRol.permisosEspecialesPara("Administrador")

        assertEquals(6, permisos.size)
        assertTrue(permisos.values.all { it })
    }

    @Test
    fun `cajero no recibe permisos especiales`() {
        val permisos = PresetPermisosRol.permisosEspecialesPara("Cajero")

        assertEquals(6, permisos.size)
        assertTrue(permisos.values.none { it })
    }

    @Test
    fun `dueno recibe todos los permisos especiales`() {
        val permisos = PresetPermisosRol.permisosEspecialesPara("Dueño")

        assertEquals(6, permisos.size)
        assertTrue(permisos.values.all { it })
    }

    @Test
    fun `plan antiguo con nombres en vez de codigos tambien aplica la matriz`() {
        val planPorNombre = listOf(
            modulo("legacy_ventas", "Punto de Venta (POS)"),
            modulo("legacy_inventario", "Inventario y Stock"),
            modulo("legacy_compras", "Compras y Proveedores"),
            modulo("legacy_facturacion", "Facturación Electrónica"),
            modulo("legacy_sucursales", "Sucursales y Sedes"),
            modulo("legacy_clientes", "CRM y Fidelización"),
            modulo("legacy_reportes", "Analítica y Reportes"),
            modulo("legacy_soporte", "Soporte al Cliente")
        )

        val permisos = PresetPermisosRol.permisosPara("Cajera", planPorNombre)

        assertTrue(permisos["legacy_ventas"] == true)
        assertTrue(permisos["legacy_inventario"] == true)
        assertFalse(permisos["legacy_compras"] == true)
        assertFalse(permisos["legacy_facturacion"] == true)
    }

    private fun modulo(codigo: String, nombre: String) = ModuloResuelto(
        modulo = codigo,
        nombre = nombre,
        categoria = "OPERACION",
        orden = 0,
        icono = ""
    )
}
