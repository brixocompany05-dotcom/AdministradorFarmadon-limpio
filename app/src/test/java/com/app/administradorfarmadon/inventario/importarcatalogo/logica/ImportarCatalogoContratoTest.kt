package com.app.administradorfarmadon.inventario.importarcatalogo.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas puras de la importación: presentaciones, precios, códigos y estados.
 */
class ImportarCatalogoContratoTest {

    private fun producto(
        activo: Boolean = true,
        categoria: String = "Analgésicos"
    ) = ProductoImportable(
        id = "p-origen",
        nombre = "Paracetamol 500 mg",
        principioActivo = "Paracetamol",
        laboratorio = "Genfar",
        principiosActivos = emptyList(),
        concentracion = "500",
        concentracionUnidad = "mg",
        formaFarmaceutica = "Tableta",
        registroSanitario = "RS-1",
        codigoBarras = "111",
        tipoProducto = "MEDICAMENTO",
        categoriaNombre = categoria,
        categoriaId = "cat-1",
        empaque = "Caja",
        contenido = "100",
        contenidoUnidad = "Tab",
        requiereReceta = false,
        esRefrigerado = false,
        permiteFraccionar = true,
        clasificacionControl = "VENTA_LIBRE",
        condicionComercial = "COMERCIAL",
        presentaciones = listOf(
            PresentacionProducto(
                presentacionId = "caja",
                nombre = "Caja x 100 Tab",
                empaque = "Caja",
                cantidad = 100.0,
                unidadMedida = "Tab",
                precioventa = 25.0,
                codigoBarras = "111"
            ),
            PresentacionProducto(
                presentacionId = "unidad",
                nombre = "Unidad",
                empaque = "Unidad",
                cantidad = 1.0,
                unidadMedida = "Tab",
                precioventa = 0.5,
                codigoBarras = "222",
                codigosAnteriores = listOf("999")
            )
        ),
        presentacionPrincipalId = "caja",
        precioVenta = 25.0,
        stockMinimoBase = 5.0,
        diasAlertaVencimiento = 45,
        fefoAutomatico = false,
        unidadVisualInventario = "Caja",
        codigosSecundarios = listOf("333"),
        activo = activo
    )

    @Test
    fun `presentaciones conservan precio codigo y etiqueta vieja`() {
        val resultado = ImportarCatalogoContrato.presentaciones(producto())

        assertEquals("caja", resultado.principalId)
        assertEquals(25.0, resultado.precioVenta, 0.001)
        assertEquals(2, resultado.mapas.size)
        val unidad = resultado.mapas.first { it["presentacionId"] == "unidad" }
        assertEquals(0.5, (unidad["precioventa"] as Number).toDouble(), 0.001)
        assertEquals("222", unidad["codigoBarras"])
        assertEquals(listOf("999"), unidad["codigosAnteriores"])
    }

    @Test
    fun `producto de alta no lleva stock costo ni proveedor`() {
        val inventario = ImportarCatalogoContrato.productoInventario(producto(), "farmacia-1")

        assertEquals("farmacia-1", inventario.clienteId)
        assertEquals("Paracetamol 500 mg", inventario.nombre)
        assertEquals("COMERCIAL", inventario.condicionComercial)
        assertEquals("", inventario.proveedorId)
        assertEquals("", inventario.proveedorNombre)
    }

    @Test
    fun `estado distingue nuevo existente conflicto pausado e incompleto`() {
        val p = producto()
        val identidad = ImportarCatalogoContrato.claveIdentidad(p)

        assertEquals(
            EstadoProductoImportacion.NUEVO,
            ImportarCatalogoContrato.estado(p, identidad, emptyMap(), emptySet())
        )
        assertEquals(
            EstadoProductoImportacion.YA_EXISTE,
            ImportarCatalogoContrato.estado(p, identidad, emptyMap(), setOf(identidad))
        )
        assertEquals(
            EstadoProductoImportacion.CONFLICTO,
            ImportarCatalogoContrato.estado(
                p,
                identidad,
                mapOf("111" to "otra-identidad"),
                emptySet()
            )
        )
        assertEquals(
            EstadoProductoImportacion.PAUSADO,
            ImportarCatalogoContrato.estado(producto(activo = false), identidad, emptyMap(), emptySet())
        )
        assertEquals(
            EstadoProductoImportacion.INCOMPLETO,
            ImportarCatalogoContrato.estado(
                producto(categoria = ""),
                identidad,
                emptyMap(),
                emptySet()
            )
        )
    }

    @Test
    fun `codigos incluyen raiz presentaciones secundarios y etiquetas viejas`() {
        val codigos = ImportarCatalogoContrato.codigos(producto())

        assertTrue(codigos.contains("111"))
        assertTrue(codigos.contains("222"))
        assertTrue(codigos.contains("333"))
        assertTrue(codigos.contains("999"))
        assertEquals(codigos.distinct(), codigos)
    }

    @Test
    fun `importacion rechaza presentacion hija con unidad incompatible respecto a la raiz`() {
        val base = producto()
        val incompatible = base.copy(
            presentaciones = listOf(
                PresentacionProducto(
                    presentacionId = "caja",
                    nombre = "Caja x 100 Tab",
                    empaque = "Caja",
                    cantidad = 100.0,
                    unidadMedida = "Tab",
                    precioventa = 25.0,
                    codigoBarras = "111"
                ),
                PresentacionProducto(
                    presentacionId = "blister_mal",
                    nombre = "Blíster x 10 Und",
                    empaque = "Blíster",
                    cantidad = 10.0,
                    unidadMedida = "Und",
                    precioventa = 3.0,
                    presentacionPadreId = "caja"
                )
            )
        )

        val error = ImportarCatalogoContrato.errorPresentaciones(incompatible)
        assertTrue(error != null && error.contains("no corresponde al producto base"))
        assertEquals(
            EstadoProductoImportacion.INCOMPLETO,
            ImportarCatalogoContrato.estado(
                incompatible,
                ImportarCatalogoContrato.claveIdentidad(incompatible),
                emptyMap(),
                emptySet()
            )
        )
    }
}
