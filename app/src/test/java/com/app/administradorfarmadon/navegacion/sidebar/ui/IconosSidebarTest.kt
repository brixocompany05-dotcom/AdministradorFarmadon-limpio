package com.app.administradorfarmadon.navegacion.sidebar.ui

import compose.icons.FeatherIcons
import compose.icons.feathericons.*
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Contrato visual del menú lateral.
 *
 * BrixoPanel escribe nombres Material en `herramientas_plan.icono`
 * (fuente: MODULO_ICONOS + HerramientasPlanIcons del panel). Cada uno debe
 * resolver a su equivalente Feather: si alguno cae al círculo neutro, el menú
 * se ve "sin iconos" (incidencia reportada). Si el panel agrega un icono
 * nuevo, se agrega acá su caso antes que el cliente lo note.
 */
class IconosSidebarTest {

    @Test
    fun panel_ventas_resuelveCarrito() {
        assertSame(FeatherIcons.ShoppingCart, resolverIconoFeather("PointOfSale"))
    }

    @Test
    fun panel_inventario_resuelveCaja() {
        assertSame(FeatherIcons.Box, resolverIconoFeather("Inventory2"))
    }

    @Test
    fun panel_compras_resuelveCamion() {
        assertSame(FeatherIcons.Truck, resolverIconoFeather("LocalShipping"))
    }

    @Test
    fun panel_facturacion_resuelveDocumento() {
        assertSame(FeatherIcons.FileText, resolverIconoFeather("ReceiptLong"))
    }

    @Test
    fun panel_sucursales_resuelvePin() {
        assertSame(FeatherIcons.MapPin, resolverIconoFeather("Storefront"))
    }

    @Test
    fun panel_clientes_resuelveUsuarios() {
        assertSame(FeatherIcons.Users, resolverIconoFeather("Groups"))
    }

    @Test
    fun panel_reportes_resuelveGrafico() {
        assertSame(FeatherIcons.BarChart2, resolverIconoFeather("Assessment"))
    }

    @Test
    fun panel_soporte_resuelveAyuda() {
        assertSame(FeatherIcons.HelpCircle, resolverIconoFeather("SupportAgent"))
    }

    @Test
    fun panel_iconosFuturos_resuelven() {
        assertSame(FeatherIcons.PlusCircle, resolverIconoFeather("Medication"))
        assertSame(FeatherIcons.Maximize, resolverIconoFeather("QrCodeScanner"))
        assertSame(FeatherIcons.CreditCard, resolverIconoFeather("Payment"))
    }

    @Test
    fun legado_llaveFeather_sigueResolviendo() {
        assertSame(FeatherIcons.Box, resolverIconoFeather("box"))
        assertSame(FeatherIcons.ShoppingCart, resolverIconoFeather("cart"))
    }

    @Test
    fun sinIconoConModulo_usaModuloDeRespaldo() {
        assertSame(FeatherIcons.ShoppingCart, resolverIconoFeather("", "ventas"))
        assertSame(FeatherIcons.Box, resolverIconoFeather("desconocido", "inventario"))
    }

    @Test
    fun desconocidoTotal_circuloNeutro() {
        assertSame(FeatherIcons.Circle, resolverIconoFeather("zzz-desconocido", ""))
        assertSame(FeatherIcons.Circle, resolverIconoFeather("", ""))
    }
}
