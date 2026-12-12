package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Árbol físico de envases (R25).
 *
 * Fija la coherencia entre la caja, el blíster, la tableta y la unidad de
 * conteo: la raíz manda el stock, cada hijo declara su padre y la unidad
 * suelta solo aparece cuando el envase real puede abrirse.
 */
class JerarquiaEmpaquesTest {

    private fun producto(
        empaque: String,
        contenido: String,
        unidad: String,
        presentaciones: List<PresentacionProducto> = emptyList(),
        permiteFraccionar: Boolean = true,
        forma: String = "",
        principalId: String = presentaciones.firstOrNull()?.presentacionId.orEmpty()
    ): MoldeProductos = MoldeProductos().apply {
        this.empaque = empaque
        this.contenido = contenido
        this.contenidoUnidad = unidad
        this.presentaciones = presentaciones.toMutableList()
        this.permiteFraccionar = permiteFraccionar
        this.formaFarmaceutica = forma
        this.presentacionPrincipalId = principalId
    }

    private fun presentacion(
        id: String,
        empaque: String,
        cantidad: Double,
        unidad: String = "Tab",
        precio: Double = 10.0,
        padreId: String = "",
        soloConteo: Boolean = false
    ): PresentacionProducto = PresentacionProducto(
        presentacionId = id,
        nombre = "$empaque x ${cantidad.toInt()} $unidad",
        empaque = empaque,
        cantidad = cantidad,
        unidadMedida = unidad,
        precioventa = precio,
        presentacionPadreId = padreId,
        esSoloConteo = soloConteo
    )

    @Test
    fun `caja blister y tableta forman el arbol correcto`() {
        val caja = presentacion("CAJA", "Caja", 100.0)
        val blister = presentacion("BLISTER", "Blíster", 10.0, padreId = caja.presentacionId)
        val producto = producto(
            empaque = "Caja",
            contenido = "100",
            unidad = "Tab",
            presentaciones = listOf(caja, blister),
            forma = "TABLETA"
        )

        val jerarquia = JerarquiaEmpaques.resolver(producto)
        assertTrue(jerarquia.errores.toString(), jerarquia.esValida)
        assertEquals(caja.presentacionId, jerarquia.raizId)
        assertEquals(listOf("Caja", "Blíster"), jerarquia.niveles.map { it.presentacion.empaque })
        assertEquals(blister.presentacionId, jerarquia.padreUnidadBaseId)
        assertTrue(jerarquia.puedeMostrarUnidadBase)

        val lenguaje = LenguajeProducto(producto)
        assertEquals(
            listOf("Caja", "Blíster", "Tableta"),
            lenguaje.presentaciones.map { it.nombreCorto }
        )
        assertEquals(listOf(0, 1, 2), lenguaje.presentaciones.map { it.nivel })
        assertEquals("MASTER", lenguaje.presentaciones[1].padreId)
        assertEquals(blister.presentacionId, lenguaje.presentaciones[2].padreId)

        val captura = CapturaPresentaciones.de(lenguaje)
            .conCantidad(0, 1.0)
            .conCantidad(1, 2.0)
            .conCantidad(2, 3.0)
        assertEquals(1.23, captura.totalCajas, 0.0001)
        assertEquals("1 caja + 2 blísteres + 3 tabletas", captura.textoCaptura())
    }

    @Test
    fun `un blister que no divide la caja se bloquea`() {
        val caja = presentacion("CAJA", "Caja", 10.0)
        val blister = presentacion("BLISTER", "Blíster", 6.0, padreId = caja.presentacionId)
        val producto = producto(
            empaque = "Caja",
            contenido = "10",
            unidad = "Tab",
            presentaciones = listOf(caja, blister),
            forma = "TABLETA"
        )

        val jerarquia = JerarquiaEmpaques.resolver(producto)
        assertFalse(jerarquia.esValida)
        assertTrue(
            jerarquia.errores.toString(),
            jerarquia.errores.any { it.mensaje.contains("no divide exacto") }
        )
    }

    @Test
    fun `precios rechaza presentaciones sin venta aunque producto sellado cuente unidad suelta`() {
        val caja = presentacion("CAJA", "Caja", 100.0, precio = 10.0)
        val blister = presentacion(
            id = "BLISTER",
            empaque = "Blíster",
            cantidad = 10.0,
            precio = 0.0,
            padreId = caja.presentacionId,
            soloConteo = true
        )
        val producto = producto(
            empaque = "Caja",
            contenido = "100",
            unidad = "Tab",
            presentaciones = listOf(caja, blister),
            permiteFraccionar = false,
            forma = "TABLETA"
        )

        val lenguaje = LenguajeProducto(producto)
        assertEquals(
            listOf("Caja", "Blíster", "Tableta"),
            lenguaje.presentaciones.map { it.nombreCorto }
        )
        assertTrue(lenguaje.presentaciones[1].esSoloConteo)
        assertTrue(lenguaje.presentaciones[2].esSoloConteo)

        val validacion = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(caja, blister),
            costoBaseUnitario = 5.0,
            limiteContenidoMaestro = 100.0,
            permiteFraccionar = false,
            formaFarmaceutica = "TABLETA",
            empaqueMaestro = "Caja",
            unidadMaestra = "Tab",
            presentacionPrincipalId = caja.presentacionId
        )
        assertFalse(validacion.esValidoParaGuardar)

        val validacionSelladoSoloBase = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(caja),
            costoBaseUnitario = 5.0,
            limiteContenidoMaestro = 100.0,
            permiteFraccionar = false,
            formaFarmaceutica = "TABLETA",
            empaqueMaestro = "Caja",
            unidadMaestra = "Tab",
            presentacionPrincipalId = caja.presentacionId
        )
        assertTrue(validacionSelladoSoloBase.erroresPorId.toString(), validacionSelladoSoloBase.esValidoParaGuardar)
    }

    @Test
    fun `ficha vieja con frasco dentro de botella conserva su fila`() {
        val frasco = presentacion(
            id = "FRASCO",
            empaque = "Frasco",
            cantidad = 100.0,
            unidad = "ml",
            precio = 12.0
        )
        val producto = producto(
            empaque = "Botella",
            contenido = "500",
            unidad = "ml",
            presentaciones = listOf(frasco),
            principalId = ""
        )

        val jerarquia = JerarquiaEmpaques.resolver(producto)
        assertEquals(JerarquiaEmpaques.ID_RAIZ_PRODUCTO, jerarquia.raizId)
        assertEquals(listOf("Frasco"), jerarquia.niveles.map { it.presentacion.empaque })
        assertEquals(JerarquiaEmpaques.ID_RAIZ_PRODUCTO, jerarquia.niveles.first().padreId)

        val lenguaje = LenguajeProducto(producto)
        assertEquals(listOf("Botella", "Frasco"), lenguaje.presentaciones.map { it.nombreCorto })
    }

    @Test
    fun `un envase indivisible no inventa una unidad suelta`() {
        val producto = producto(
            empaque = "Sobre",
            contenido = "10",
            unidad = "Tab",
            forma = ""
        )

        val lenguaje = LenguajeProducto(producto)
        assertEquals(listOf("Sobre"), lenguaje.presentaciones.map { it.nombreCorto })
    }

    @Test
    fun `en la cadena de tres niveles toda secundaria cuelga de la raiz`() {
        val caja = presentacion("CAJA", "Caja", 100.0)
        val blister = presentacion("BLISTER", "Blíster", 50.0, padreId = caja.presentacionId)
        val tira = presentacion("TIRA", "Tira", 10.0, padreId = caja.presentacionId)

        val sugerido = JerarquiaEmpaques.padreSugerido(
            todas = listOf(caja, blister, tira),
            candidata = tira,
            raizId = caja.presentacionId
        )
        assertEquals(caja.presentacionId, sugerido)
    }

    @Test
    fun `tubo efervescente con tabletas permite contar tableta solo conteo`() {
        val tubo = presentacion("TUBO", "Tubo", 10.0, unidad = "Tab", precio = 18.0)
        val producto = producto(
            empaque = "Tubo",
            contenido = "10",
            unidad = "Tab",
            presentaciones = listOf(tubo),
            permiteFraccionar = false,
            forma = "EFERVESCENTE"
        )

        val lenguaje = LenguajeProducto(producto)
        assertEquals(listOf("Tubo", "Tableta"), lenguaje.presentaciones.map { it.nombreCorto })
        assertTrue(lenguaje.presentaciones[1].esSoloConteo)
    }

    @Test
    fun `tubo de crema en gramos no genera fila de unidad suelta`() {
        val tubo = presentacion("TUBO", "Tubo", 30.0, unidad = "g", precio = 15.0)
        val producto = producto(
            empaque = "Tubo",
            contenido = "30",
            unidad = "g",
            presentaciones = listOf(tubo),
            permiteFraccionar = false,
            forma = "CREMA"
        )

        val lenguaje = LenguajeProducto(producto)
        assertEquals(listOf("Tubo"), lenguaje.presentaciones.map { it.nombreCorto })
        assertTrue(lenguaje.admiteFraccionDeEnvase)
    }

    @Test
    fun `caja de 24 tabletas ofrece divisores dinamicos exactos y solo blister como interno`() {
        assertEquals(listOf(12, 8, 6, 4, 3, 2), JerarquiaEmpaques.divisoresExactos(24.0))
        assertEquals(
            listOf("Blíster"),
            JerarquiaEmpaques.envasesInternosPermitidos("Caja", "Tab")
        )
        assertEquals(
            listOf("Blíster"),
            JerarquiaEmpaques.envasesInternosPermitidos("Caja", "Cáp")
        )
    }

    @Test
    fun `caja de 10 unidades con forma ampolla muestra hoja ampolla`() {
        val caja = presentacion("CAJA", "Caja", 10.0, unidad = "Und", precio = 30.0)
        val productoAmpolla = producto(
            empaque = "Caja",
            contenido = "10",
            unidad = "Und",
            presentaciones = listOf(caja),
            forma = "AMPOLLA"
        )
        val lenguajeAmpolla = LenguajeProducto(productoAmpolla)
        assertEquals(listOf("Caja", "Ampolla"), lenguajeAmpolla.presentaciones.map { it.nombreCorto })

        val productoGeneral = producto(
            empaque = "Caja",
            contenido = "10",
            unidad = "Und",
            presentaciones = listOf(caja),
            forma = ""
        )
        val lenguajeGeneral = LenguajeProducto(productoGeneral)
        assertEquals(listOf("Caja", "Unidad"), lenguajeGeneral.presentaciones.map { it.nombreCorto })
    }

    @Test
    fun `sobre en gramos y frasco en gotas o dosis no generan unidad suelta`() {
        val sobre = producto(empaque = "Sobre", contenido = "10", unidad = "g", forma = "POLVO")
        assertEquals(listOf("Sobre"), LenguajeProducto(sobre).presentaciones.map { it.nombreCorto })
        assertTrue(JerarquiaEmpaques.envasesInternosPermitidos("Sobre", "g").isEmpty())

        val gotas = producto(empaque = "Frasco", contenido = "100", unidad = "Got", forma = "GOTAS")
        assertEquals(listOf("Frasco"), LenguajeProducto(gotas).presentaciones.map { it.nombreCorto })

        val spray = producto(empaque = "Frasco", contenido = "200", unidad = "Dosis", forma = "SPRAY")
        assertEquals(listOf("Frasco"), LenguajeProducto(spray).presentaciones.map { it.nombreCorto })
    }

    @Test
    fun `botella en litros y caja de seis botellas sobre liquido son validas`() {
        val botella = presentacion("BOTELLA", "Botella", 1500.0, unidad = "ml", precio = 20.0)
        val caja6 = presentacion("CAJA6", "Caja", 6.0, unidad = "Botella", precio = 110.0, padreId = "BOTELLA")
        val producto = producto(
            empaque = "Botella",
            contenido = "1.5",
            unidad = "L",
            presentaciones = listOf(botella, caja6),
            permiteFraccionar = false,
            forma = "JARABE"
        )

        val jerarquia = JerarquiaEmpaques.resolver(producto)
        assertTrue(jerarquia.errores.toString(), jerarquia.esValida)
        assertEquals(botella.presentacionId, jerarquia.raizId)
    }

    @Test
    fun `ficha historica con dos presentaciones no se bloquea y separa conteo de venta`() {
        val caja = presentacion("CAJA", "Caja", 100.0, precio = 50.0)
        val mediaCaja = presentacion("MEDIA", "Paquete", 50.0, precio = 26.0, padreId = caja.presentacionId)
        val blister = presentacion("BLISTER", "Blíster", 10.0, precio = 6.0, padreId = caja.presentacionId)

        val sinElegir = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(caja, mediaCaja, blister),
            costoBaseUnitario = 30.0,
            limiteContenidoMaestro = 100.0,
            formaFarmaceutica = "TABLETA",
            idsPresentacionesGuardadas = setOf("CAJA", "MEDIA", "BLISTER"),
            empaqueMaestro = "Caja",
            unidadMaestra = "Tab",
            presentacionPrincipalId = "CAJA",
            presentacionConteoId = ""
        )
        assertTrue(sinElegir.erroresPorId.toString(), sinElegir.esValidoParaGuardar)

        val producto = producto(
            empaque = "Caja",
            contenido = "100",
            unidad = "Tab",
            presentaciones = listOf(caja, mediaCaja, blister),
            forma = "TABLETA"
        ).apply {
            presentacionConteoId = "BLISTER"
        }

        val lenguaje = LenguajeProducto(producto)
        assertEquals(
            listOf("Caja", "Blíster", "Tableta"),
            lenguaje.presentaciones.map { it.nombreCorto }
        )
        assertEquals(
            "1 caja + 6 blísteres",
            FormatoCantidadInventario.formatear(1.6, producto)
        )
    }

    @Test
    fun `caja dentro de caja o unidad como interno se bloquean en presentaciones nuevas`() {
        val caja = presentacion("CAJA", "Caja", 100.0, precio = 50.0)
        val subCaja = presentacion("SUBCAJA", "Caja", 10.0, precio = 6.0, padreId = "CAJA")
        val resCaja = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(caja, subCaja),
            costoBaseUnitario = 30.0,
            limiteContenidoMaestro = 100.0,
            empaqueMaestro = "Caja",
            unidadMaestra = "Tab",
            presentacionPrincipalId = "CAJA"
        )
        assertFalse(resCaja.esValidoParaGuardar)

        val unidadInterna = presentacion("UND_INT", "Unidad", 10.0, unidad = "Und", precio = 6.0, padreId = "CAJA")
        val cajaUnd = presentacion("CAJA_U", "Caja", 100.0, unidad = "Und", precio = 50.0)
        val resUnidad = PreciosYFraccionamientoValidator.validar(
            presentaciones = listOf(cajaUnd, unidadInterna),
            costoBaseUnitario = 30.0,
            limiteContenidoMaestro = 100.0,
            empaqueMaestro = "Caja",
            unidadMaestra = "Und",
            presentacionPrincipalId = "CAJA_U"
        )
        assertFalse(resUnidad.esValidoParaGuardar)
    }

    @Test
    fun `normalizar padres migra una ficha vieja sin cambiar la raiz`() {
        val caja = presentacion("CAJA", "Caja", 100.0)
        val blister = presentacion("BLISTER", "Blíster", 10.0)
        val normalizadas = JerarquiaEmpaques.normalizarPadres(
            presentaciones = listOf(caja, blister),
            contenidoMaestro = 100.0,
            unidadMaestra = "Tab",
            empaqueMaestro = "Caja",
            raizId = caja.presentacionId,
            formaFarmaceutica = "TABLETA",
            permiteFraccionar = true
        )

        assertEquals("", normalizadas.first { it.presentacionId == caja.presentacionId }.presentacionPadreId)
        assertEquals(
            caja.presentacionId,
            normalizadas.first { it.presentacionId == blister.presentacionId }.presentacionPadreId
        )
    }

    @Test
    fun `caja de sobres y pares solo ofrece paquete y bolsa como internos`() {
        assertEquals(
            listOf("Paquete", "Bolsa"),
            JerarquiaEmpaques.envasesInternosPermitidos("Caja", "Sob")
        )
        assertEquals(
            listOf("Paquete", "Bolsa"),
            JerarquiaEmpaques.envasesInternosPermitidos("Caja", "Par")
        )
    }

    @Test
    fun `caja de 120 incluye el divisor 5 sin truncar en 10 opciones`() {
        val divisores = JerarquiaEmpaques.divisoresExactos(120.0)
        assertEquals(listOf(60, 40, 30, 24, 20, 15, 12, 10, 8, 6, 5, 4, 3, 2), divisores)
        assertTrue(5 in divisores)
    }

    @Test
    fun `blister con unidad incompatible sobre caja Tab se bloquea si es nuevo y avisa si es historico`() {
        val caja = presentacion("CAJA", "Caja", 100.0, unidad = "Tab", precio = 50.0)
        val blisterUnd = presentacion("BLISTER", "Blíster", 10.0, unidad = "Und", precio = 6.0, padreId = "CAJA")

        val nueva = JerarquiaEmpaques.resolver(
            presentaciones = listOf(caja, blisterUnd),
            contenidoMaestro = 100.0,
            unidadMaestra = "Tab",
            empaqueMaestro = "Caja",
            raizId = "CAJA",
            formaFarmaceutica = "TABLETA",
            idsPresentacionesGuardadas = emptySet()
        )
        assertFalse(nueva.esValida)
        assertTrue(nueva.errores.any { it.esBloqueante && it.mensaje.contains("no corresponde al producto base") })
        assertEquals("", nueva.presentacionConteoId)

        val historica = JerarquiaEmpaques.resolver(
            presentaciones = listOf(caja, blisterUnd),
            contenidoMaestro = 100.0,
            unidadMaestra = "Tab",
            empaqueMaestro = "Caja",
            raizId = "CAJA",
            formaFarmaceutica = "TABLETA",
            idsPresentacionesGuardadas = setOf("CAJA", "BLISTER")
        )
        assertTrue(historica.esValida)
        assertTrue(historica.errores.any { !it.esBloqueante && it.mensaje.contains("no corresponde al producto base") })
        assertEquals("", historica.presentacionConteoId)
    }

    @Test
    fun `admiteConteoPorUnidad exige compatibilidad real entre envase y unidad`() {
        assertFalse(
            com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
                .admiteConteoPorUnidad("Blíster", "Sob")
        )
        assertTrue(
            com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
                .admiteConteoPorUnidad("Tubo", "Tab")
        )
        assertTrue(
            com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
                .admiteConteoPorUnidad("Caja", "Sob")
        )
    }

    @Test
    fun `caja de unidades reales permite paquete bolsa y envases cerrados sin bloquear formas clinicas`() {
        assertEquals(
            listOf("Paquete", "Bolsa"),
            JerarquiaEmpaques.envasesInternosPermitidos("Caja", "Und", "AMPOLLA")
        )
        assertTrue(JerarquiaEmpaques.permiteSubenvase("Caja", "Ampolla", "Und", "AMPOLLA"))
        assertTrue(JerarquiaEmpaques.permiteSubenvase("Caja", "Frasco", "Und", "JARABE"))
        assertTrue(JerarquiaEmpaques.permiteSubenvase("Caja", "Bolsa", "Und", "INYECTABLE"))
        assertTrue(JerarquiaEmpaques.permiteSubenvase("Caja", "Paquete", "Und", "CREMA"))
        assertFalse(JerarquiaEmpaques.permiteSubenvase("Caja", "Tira", "Tab", "TABLETA"))
    }
}
