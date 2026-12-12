package com.app.administradorfarmadon.inventario.crearproductogeneral

import com.app.administradorfarmadon.inventario.compartido.logica.CrearContrato
import org.junit.Assert.*
import org.junit.Test

/**
 * Padre del nacimiento: ficha, auditoría y kardex con la misma forma y valores,
 * y una presentación que nace del propio contenido (nunca de una copia).
 */
class CrearContratoTest {

    /**
     * Paquete con los valores por defecto de una caja de 100 tabletas.
     *
     * Los parámetros existen para probar otras presentaciones sin duplicar la
     * llamada completa.
     */
    private fun paquete(
        empaque: String = "Caja",
        contenido: String = "100",
        contenidoUnidad: String = "Tab",
        concentracion: String = "500mg",
        unidadBase: String = "Tab",
        condicionComercial: String = "GENERICO",
        importacion: CrearContrato.ConfiguracionImportacion? = null
    ) = CrearContrato.paqueteCreacion(
        productoId = "p1",
        clienteId = "f1",
        sucursalId = "s1",
        nombre = "Paracetamol",
        slug = "paracetamol",
        principioActivo = "Paracetamol",
        codLimpio = "FMD-1",
        tipoProductoMapeado = "MEDICAMENTO",
        tipoProductoCrudo = "MEDICAMENTO",
        catId = "c1",
        catFinal = "Analgésicos",
        etiquetas = listOf("Analgésicos"),
        proveedorId = "",
        proveedorNombre = "",
        empaque = empaque,
        contenido = contenido,
        contenidoUnidad = contenidoUnidad,
        concentracion = concentracion,
        requiereReceta = false,
        esRefrigerado = false,
        temperatura = "AMBIENTE",
        clasificacionControl = "VENTA_LIBRE",
        condicionComercial = condicionComercial,
        permiteFraccionar = true,
        unidadBase = unidadBase,
        busquedaIndice = "paracetamol 100tab",
        busquedaTokens = listOf("paracetamol"),
        identidadClave = "k1",
        identidadFuzzy = listOf("f1"),
        actorUid = "u1",
        actorEmail = "a@f.pe",
        usuarioNombre = "Ana",
        usuarioEmail = "a@f.pe",
        ahoraMs = 1L,
        importacion = importacion
    )

    @Suppress("UNCHECKED_CAST")
    private fun presentacionDe(p: CrearContrato.PaqueteCreacion): Map<String, Any> =
        (p.ficha["presentaciones"] as List<Map<String, Any>>).first()

    @Test
    fun `tres ramas con llaves fijas`() {
        val p = paquete()
        assertEquals(CrearContrato.LLAVES_FICHA, p.ficha.keys.toList())
        assertEquals(CrearContrato.LLAVES_AUDITORIA, p.auditoria.keys.toList())
        assertEquals(CrearContrato.LLAVES_KARDEX, p.kardex.keys.toList())
    }

    @Test
    fun `valores compartidos identicos en las ramas`() {
        val p = paquete()
        assertEquals("p1", p.ficha["id"])
        assertEquals("p1", p.auditoria["productoId"])
        assertEquals("p1", p.kardex["productoId"])
        assertEquals("Paracetamol", p.ficha["nombre"])
        assertEquals("Paracetamol", p.kardex["productoNombre"])
        assertEquals("Analgésicos", p.ficha["categoriaNombre"])
        assertEquals("Analgésicos", p.auditoria["categoriaNombre"])
        assertEquals("FMD-1", p.ficha["codigoBarras"])
        assertEquals("creacion_p1", p.kardex["id"])
        assertEquals("CREACION_PRODUCTO", p.kardex["tipo"])
        assertEquals(0.0, p.ficha["stock"])
        assertEquals("ACTIVO", p.ficha["estado"])
        // La ficha nace con la misma forma que escribe Editar.
        assertEquals("u1", p.ficha["actualizadoPor"])
        // Dosis real y espejo del envase viven separados.
        assertEquals("500", p.ficha["concentracion"])
        assertEquals("mg", p.ficha["concentracionUnidad"])
        assertEquals("100 Tab", p.ficha["medidaConcentracion"])
    }

    @Test
    fun `la condicion comercial viaja a la ficha`() {
        assertEquals("GENERICO", paquete().ficha["condicionComercial"])
        assertEquals("COMERCIAL", paquete(condicionComercial = "COMERCIAL").ficha["condicionComercial"])
    }

    @Test
    fun `la dosis combinada se guarda con barra`() {
        val p = paquete(concentracion = "500 + 125 mg")
        assertEquals("500/125", p.ficha["concentracion"])
        assertEquals("mg", p.ficha["concentracionUnidad"])
        assertEquals("100 Tab", p.ficha["medidaConcentracion"])
    }

    @Test
    fun `presentacion de tabletas conserva cantidad y unidad del formulario`() {
        val pres = presentacionDe(paquete())
        assertEquals(100.0, pres["cantidad"])
        assertEquals("Tab", pres["unidadMedida"])
        assertEquals("Caja x 100 Tab", pres["nombre"])
    }

    /**
     * El caso que rompía la venta: un jarabe de 1.5 L nace con el nombre que ve
     * la persona y con la cantidad en la unidad base que leen venta, Precios y
     * Recepción (1500 ml), no con 1.5 ml ni 0.001 envases.
     */
    @Test
    fun `presentacion liquida lleva nombre humano y cantidad en unidad base`() {
        val p = paquete(
            empaque = "Frasco",
            contenido = "1.5",
            contenidoUnidad = "L",
            concentracion = "1.5 L",
            unidadBase = "ml"
        )
        val pres = presentacionDe(p)
        assertEquals(1500.0, pres["cantidad"])
        assertEquals("ml", pres["unidadMedida"])
        assertEquals("Frasco x 1.5 L", pres["nombre"])
        assertEquals("ml", p.ficha["unidadBase"])
    }

    /** Un medicamento de 500 mg nace como 0.5 g, no como 500 cajas por venta. */
    @Test
    fun `presentacion en miligramos se guarda en gramos`() {
        val pres = presentacionDe(paquete(contenido = "500", contenidoUnidad = "mg", unidadBase = "g"))
        assertEquals(0.5, pres["cantidad"])
        assertEquals("g", pres["unidadMedida"])
        assertEquals("Caja x 500 mg", pres["nombre"])
    }

    @Test
    fun `contenido de una sola unidad no repite el por uno`() {
        val pres = presentacionDe(paquete(empaque = "Frasco", contenido = "1", contenidoUnidad = "L"))
        assertEquals(1000.0, pres["cantidad"])
        assertEquals("ml", pres["unidadMedida"])
        assertEquals("Frasco (L)", pres["nombre"])
    }

    @Test
    fun `contenido invalido no crea presentacion`() {
        assertThrows(IllegalArgumentException::class.java) {
            CrearContrato.presentacionNacimiento("Caja", "mucho", "Tab")
        }
        assertThrows(IllegalArgumentException::class.java) {
            CrearContrato.presentacionNacimiento("Caja", "0", "Tab")
        }
    }

    @Test
    fun `importacion copia presentaciones y precios pero nace sin stock ni lotes`() {
        val importacion = CrearContrato.ConfiguracionImportacion(
            sedeOrigenId = "s-origen",
            sedeOrigenNombre = "Sede Principal",
            productoOrigenId = "p-origen",
            presentacionPrincipalId = "pres-caja",
            presentaciones = listOf(
                mapOf(
                    "presentacionId" to "pres-caja",
                    "nombre" to "Caja x 100 Tab",
                    "empaque" to "Caja",
                    "cantidad" to 100.0,
                    "unidadMedida" to "Tab",
                    "codigoBarras" to "111",
                    "precioventa" to 25.0
                ),
                mapOf(
                    "presentacionId" to "pres-unidad",
                    "nombre" to "Unidad",
                    "empaque" to "Unidad",
                    "cantidad" to 1.0,
                    "unidadMedida" to "Tab",
                    "codigoBarras" to "222",
                    "precioventa" to 0.5
                )
            ),
            precioVenta = 25.0,
            stockMinimoBase = 5.0,
            codigosSecundarios = listOf("333"),
            diasAlertaVencimiento = 45,
            fefoAutomatico = false,
            unidadVisualInventario = "Caja"
        )

        val p = paquete(importacion = importacion)

        assertEquals("pres-caja", p.ficha["presentacionPrincipalId"])
        assertEquals(25.0, p.ficha["precioVenta"])
        assertEquals(0.0, p.ficha["stock"])
        assertEquals(0.0, p.ficha["stockTotal"])
        assertEquals(5.0, p.ficha["stockMinimoBase"])
        assertEquals(45, p.ficha["diasAlertaVencimiento"])
        assertEquals(false, p.ficha["fefoAutomatico"])
        assertEquals(listOf("333"), p.ficha["codigosSecundarios"])
        assertEquals(2, (p.ficha["presentaciones"] as List<*>).size)
        assertEquals("IMPORTACION_PRODUCTO", p.auditoria["evento"])
        assertEquals("s-origen", p.auditoria["sedeOrigenId"])
        assertEquals("IMPORTACION_CATALOGO", p.kardex["origen"])
        assertEquals(0.0, p.kardex["cantidad"])
        assertFalse("La importación no debe arrastrar lotes", p.ficha.containsKey("lotes"))
    }
}
