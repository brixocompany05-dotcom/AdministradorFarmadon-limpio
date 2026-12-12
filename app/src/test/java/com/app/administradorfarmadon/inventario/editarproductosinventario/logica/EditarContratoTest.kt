package com.app.administradorfarmadon.inventario.editarproductosinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.PresentacionContrato
import org.junit.Assert.*
import org.junit.Test

/**
 * Padre de la edición: ficha y auditoría con la misma forma y valores.
 */
class EditarContratoTest {

    private fun paquete(
        codigosSecundarios: List<String>? = null,
        sellarActividad: Boolean = false,
        marcarReimpresion: Boolean = false,
        concentracion: String = "500",
        concentracionUnidad: String = "mg",
        unidadBase: String? = "Tab",
        presentacionesFinal: List<Map<String, Any>>? = emptyList(),
        nombreAnterior: String? = null
    ) = EditarContrato.paqueteEdicion(
        productoId = "p1",
        nombre = "Paracetamol",
        slug = "paracetamol",
        principioActivo = "Paracetamol",
        formaFarmaceutica = "Tableta",
        registroSanitario = "",
        tipoProductoMapeado = "MEDICAMENTO",
        tipoProductoCrudo = "MEDICAMENTO",
        catId = "c1",
        catFinal = "Analgésicos",
        etiquetas = listOf("Analgésicos"),
        proveedorId = "",
        proveedorNombre = "",
        empaque = "Caja",
        contenido = "100",
        contenidoUnidad = "Tab",
        concentracion = concentracion,
        concentracionUnidad = concentracionUnidad,
        unidadBase = unidadBase,
        codLimpio = "FMD-1",
        requiereReceta = false,
        esRefrigerado = false,
        temperatura = "AMBIENTE",
        clasificacionControl = "VENTA_LIBRE",
        condicionComercial = "GENERICO",
        permiteFraccionar = true,
        busquedaIndice = "paracetamol 100tab",
        busquedaTokens = listOf("paracetamol"),
        identidadClave = "k1",
        identidadFuzzy = listOf("f1"),
        versionFicha = 4L,
        actorUid = "u1",
        actorEmail = "a@f.pe",
        codigosSecundarios = codigosSecundarios,
        sellarActividad = sellarActividad,
        marcarReimpresion = marcarReimpresion,
        principalId = "p1",
        presentacionesFinal = presentacionesFinal,
        categoriasLista = listOf("Analgésicos"),
        nombreAnterior = nombreAnterior
    )

    @Test
    fun `ficha minima con llaves fijas`() {
        val p = paquete()
        val esperadas = EditarContrato.LLAVES_FICHA +
            EditarContrato.LLAVES_FISICA +
            EditarContrato.LLAVES_PRESENTACIONES
        assertEquals(esperadas, p.ficha.keys.toList())
        assertEquals(EditarContrato.LLAVES_AUDITORIA, p.auditoria.keys.toList())
        assertEquals(47, esperadas.size)
    }

    @Test
    fun `ficha completa incluye condicionales en orden`() {
        val p = paquete(
            codigosSecundarios = listOf("VIEJO-1"),
            sellarActividad = true,
            marcarReimpresion = true
        )
        // Condicionales entre la física y la presentación base.
        val esperadas = EditarContrato.LLAVES_FICHA +
            EditarContrato.LLAVES_FISICA +
            EditarContrato.LLAVES_CONDICIONALES +
            EditarContrato.LLAVES_PRESENTACIONES
        assertEquals(esperadas, p.ficha.keys.toList())
        assertEquals(listOf("VIEJO-1"), p.ficha["codigosSecundarios"])
        assertEquals(true, p.ficha[ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD])
        assertEquals(true, p.ficha["etiquetaPendienteReimpresion"])
        assertEquals("Código actualizado a FMD-1", p.ficha["etiquetaPendienteDetalle"])
    }

    @Test
    fun `renombrar no reescribe la presentacion ni la fisica`() {
        val p = paquete(
            unidadBase = null,
            presentacionesFinal = null,
            nombreAnterior = "Viejo"
        )
        assertEquals(EditarContrato.LLAVES_FICHA, p.ficha.keys.toList())
        assertFalse(p.ficha.containsKey("presentaciones"))
        assertFalse(p.ficha.containsKey("unidadBase"))
        assertEquals("Viejo", p.auditoria["nombreAnterior"])
        assertEquals("Paracetamol", p.auditoria["productoNombre"])
    }

    @Test
    fun `dosis y envase no se mezclan`() {
        val p = paquete()
        assertEquals("500", p.ficha["concentracion"])
        assertEquals("mg", p.ficha["concentracionUnidad"])
        assertEquals("100 Tab", p.ficha["medidaConcentracion"])
        assertTrue(p.ficha.containsKey("concentracionFarmaceutica"))
    }

    @Test
    fun `la dosis combinada se guarda con barra`() {
        val p = paquete(concentracion = "500 + 125", concentracionUnidad = "mg")
        assertEquals("500/125", p.ficha["concentracion"])
        assertEquals("mg", p.ficha["concentracionUnidad"])
    }

    @Test
    fun `ficha lleva la version nueva en su lugar`() {
        val p = paquete()
        assertEquals(4L, p.ficha[EditarContrato.CAMPO_FICHA_VERSION])
        assertEquals(44, EditarContrato.LLAVES_FICHA.size)
    }

    @Test
    fun `valores compartidos identicos en las ramas`() {
        val p = paquete()
        assertEquals("p1", p.auditoria["productoId"])
        assertEquals("Paracetamol", p.ficha["nombre"])
        assertEquals("Paracetamol", p.auditoria["productoNombre"])
        assertEquals("Analgésicos", p.ficha["categoriaNombre"])
        assertEquals("Analgésicos", p.auditoria["categoriaNombre"])
        assertEquals("u1", p.ficha["actualizadoPor"])
        assertEquals("u1", p.auditoria["actorUid"])
        assertEquals("EDICION_PRODUCTO", p.auditoria["evento"])
        assertEquals("FMD-1", p.ficha["codigoBarras"])
        // La condición comercial viaja completa: sin ella, guardar una edición
        // vaciaba el dato del medicamento en la ficha.
        assertEquals("GENERICO", p.ficha["condicionComercial"])
    }

    @Test
    fun `sin presentaciones crea la base canonica`() {
        val final = EditarContrato.sincronizarPresentaciones(
            presRaw = emptyList<Any>(),
            productoId = "p1",
            principalId = "p1",
            nombrePresentacion = "Caja x 100",
            empaque = "Caja",
            cantidadBase = 100.0,
            unidadMedida = "Tab",
            codAnterior = "",
            codNuevo = "FMD-1"
        )
        assertEquals(1, final.size)
        assertEquals(PresentacionContrato.LLAVES, final[0].keys.toList())
        assertEquals("p1", final[0]["presentacionId"])
        assertEquals(0.0, final[0]["precioventa"])
        assertEquals("FMD-1", final[0]["codigoBarras"])
    }

    @Test
    fun `sincroniza la base y conserva precio y alias`() {
        val base = mapOf(
            "presentacionId" to "p1",
            "nombre" to "Viejo",
            "empaque" to "Caja",
            "cantidad" to 10,
            "unidadMedida" to "Tab",
            "codigoBarras" to "VIEJO-1",
            "precioventa" to 25.5,
            "codigosAnteriores" to listOf("OTRO-0")
        )
        val otra = mapOf(
            "presentacionId" to "o2",
            "nombre" to "Otra",
            "codigoBarras" to "O2"
        )
        val final = EditarContrato.sincronizarPresentaciones(
            presRaw = listOf(base, otra),
            productoId = "p1",
            principalId = "p1",
            nombrePresentacion = "Caja x 100",
            empaque = "Caja",
            cantidadBase = 100.0,
            unidadMedida = "Tab",
            codAnterior = "VIEJO-1",
            codNuevo = "FMD-1"
        )
        assertEquals(2, final.size)
        val baseFinal = final[0]
        assertEquals("Caja x 100", baseFinal["nombre"])
        assertEquals(100.0, baseFinal["cantidad"])
        assertEquals("FMD-1", baseFinal["codigoBarras"])
        assertEquals(25.5, baseFinal["precioventa"])
        assertEquals(listOf("OTRO-0", "VIEJO-1"), baseFinal["codigosAnteriores"])
        assertEquals(otra, final[1])
    }

    @Test
    fun `cambio solo de codigo conserva nombre y cantidad de la base`() {
        val base = mapOf(
            "presentacionId" to "p1",
            "nombre" to "Botella x 1.5",
            "empaque" to "Botella",
            "cantidad" to 1500.0,
            "unidadMedida" to "ml",
            "codigoBarras" to "VIEJO-1",
            "precioventa" to 9.9
        )
        val final = EditarContrato.sincronizarPresentaciones(
            presRaw = listOf(base),
            productoId = "p1",
            principalId = "p1",
            nombrePresentacion = "Botella x 1.5",
            empaque = "Botella",
            cantidadBase = 1500.0,
            unidadMedida = "ml",
            codAnterior = "VIEJO-1",
            codNuevo = "NUEVO-1",
            sincronizarFisica = false
        )
        assertEquals("Botella x 1.5", final[0]["nombre"])
        assertEquals(1500.0, final[0]["cantidad"])
        assertEquals("ml", final[0]["unidadMedida"])
        assertEquals("NUEVO-1", final[0]["codigoBarras"])
        assertEquals(listOf("VIEJO-1"), final[0]["codigosAnteriores"])
        assertEquals(9.9, final[0]["precioventa"])
    }

    @Test
    fun `sin presentaciones hereda el precio raiz y no nace en cero`() {
        val final = EditarContrato.sincronizarPresentaciones(
            presRaw = emptyList<Any>(),
            productoId = "p1",
            principalId = "p1",
            nombrePresentacion = "Caja x 10",
            empaque = "Caja",
            cantidadBase = 10.0,
            unidadMedida = "Tab",
            codAnterior = "",
            codNuevo = "FMD-1",
            precioBase = 12.5
        )
        assertEquals(12.5, final[0]["precioventa"])
    }

    private fun ficha(
        nombre: String = "Paracetamol",
        categoria: String = "Analgésicos",
        contenido: String = "1.5",
        unidad: String = "L",
        codigoBarras: String = "FMD-1"
    ) = ProductoFichaSnapshot(
        nombre = nombre,
        principioActivo = "",
        categoriaNombre = categoria,
        proveedorId = "",
        proveedorNombre = "",
        empaque = "Frasco",
        cantidadContenido = contenido,
        unidadMedida = unidad,
        codigoBarras = codigoBarras,
        requiereReceta = false,
        esRefrigerado = false,
        permiteFraccionar = false
    )

    @Test
    fun `el reintento del mismo intento ya aplicado se reconoce`() {
        assertTrue(EditarContrato.edicionYaAplicada(ficha(), ficha()))
    }

    @Test
    fun `tolerar forma no cambia el dato guardado`() {
        // Espacios, mayúsculas, coma decimal y la llave canónica de la categoría.
        val vigente = ficha(nombre = "  PARACETAMOL ", categoria = "analgesicos", contenido = "1,50")
        assertTrue(EditarContrato.edicionYaAplicada(ficha(), vigente))
    }

    @Test
    fun `un cambio real no se confunde con un reintento`() {
        assertFalse(EditarContrato.edicionYaAplicada(ficha(), ficha(nombre = "Ibuprofeno")))
        assertFalse(EditarContrato.edicionYaAplicada(ficha(), ficha(contenido = "2")))
        assertFalse(EditarContrato.edicionYaAplicada(ficha(), ficha(categoria = "Antibióticos")))
    }

    @Test
    fun `un codigo generado no rompe el reintento`() {
        // La persona no escribió código: el servidor generó uno. El reintento
        // del mismo intento no debe acusar a "otra persona" por ese código.
        assertTrue(
            EditarContrato.edicionYaAplicada(
                ficha(codigoBarras = ""),
                ficha(codigoBarras = "FMD-999")
            )
        )
    }

    @Test
    fun `un codigo escrito si distingue el reintento`() {
        assertFalse(
            EditarContrato.edicionYaAplicada(
                ficha(codigoBarras = "NUEVO-1"),
                ficha(codigoBarras = "FMD-999")
            )
        )
    }

    @Test
    fun `clasificacionControl diferente no se confunde con edicion ya aplicada`() {
        val intentada = ficha().copy(clasificacionControl = "ANTIBIOTICO", requiereReceta = true)
        val vigente = ficha().copy(clasificacionControl = "RECETA_MEDICA", requiereReceta = true)
        assertFalse(EditarContrato.edicionYaAplicada(intentada, vigente))
        assertTrue(EditarContrato.edicionYaAplicada(intentada, intentada))
    }
}
