package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearContrato
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class CrearProductoRepositoryAutoCodigoTest {

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `paqueteCreacion asigna el mismo codigo a la ficha y a su presentacion principal`() {
        val codEsperado = "FMD-777888"
        val paquete = CrearContrato.paqueteCreacion(
            productoId = "prod-1",
            clienteId = "cli-1",
            sucursalId = "suc-1",
            nombre = "Paracetamol",
            slug = "paracetamol",
            principioActivo = "Paracetamol",
            laboratorio = "Bayer",
            principiosActivos = emptyList(),
            codLimpio = codEsperado,
            tipoProductoMapeado = "MEDICAMENTO",
            tipoProductoCrudo = "MEDICAMENTO",
            catId = "cat-1",
            catFinal = "Analgésicos",
            etiquetas = listOf("Analgésicos"),
            proveedorId = "prov-1",
            proveedorNombre = "Droguería",
            empaque = "Caja",
            contenido = "20",
            contenidoUnidad = "Tab",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "TABLETA",
            registroSanitario = "RS-100",
            requiereReceta = false,
            esRefrigerado = false,
            temperatura = "AMBIENTE",
            clasificacionControl = "VENTA_LIBRE",
            condicionComercial = "GENERICO",
            permiteFraccionar = false,
            unidadBase = "Tab",
            busquedaIndice = "paracetamol",
            busquedaTokens = listOf("paracetamol"),
            identidadClave = "clave-1",
            identidadFuzzy = emptyList(),
            actorUid = "uid-1",
            actorEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            usuarioEmail = "admin@farmacia.com",
            ahoraMs = 1000L
        )

        // 1. Verificación de código en la ficha raíz
        assertEquals(codEsperado, paquete.ficha["codigo"])
        assertEquals(codEsperado, paquete.ficha["codigoBarras"])

        // 2. Verificación de código idéntico en la presentación de nacimiento
        @Suppress("UNCHECKED_CAST")
        val presentaciones = paquete.ficha["presentaciones"] as List<Map<String, Any>>
        assertEquals(1, presentaciones.size)
        assertEquals(codEsperado, presentaciones[0]["codigoBarras"])
    }

    @Test
    fun `seleccionarCodigoAutoEnTransaccion salta candidatos ocupados y elige FMD-300000`() {
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)

        val repo = CrearProductoRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>()
        val db = mockk<FirebaseFirestore>(relaxed = true)

        val ref1 = mockk<DocumentReference>()
        val ref2 = mockk<DocumentReference>()
        val ref3 = mockk<DocumentReference>()

        val snapOcupado = mockk<DocumentSnapshot>()
        every { snapOcupado.exists() } returns true

        val snapLibre = mockk<DocumentSnapshot>()
        every { snapLibre.exists() } returns false

        mockkObject(CodigoBarraHelper)
        every { CodigoBarraHelper.indiceRef(db, "cli-1", "suc-1", "FMD-100000") } returns ref1
        every { CodigoBarraHelper.indiceRef(db, "cli-1", "suc-1", "FMD-200000") } returns ref2
        every { CodigoBarraHelper.indiceRef(db, "cli-1", "suc-1", "FMD-300000") } returns ref3

        every { tx.get(ref1) } returns snapOcupado
        every { tx.get(ref2) } returns snapOcupado
        every { tx.get(ref3) } returns snapLibre

        val randomSecuencial = object : Random() {
            private var contador = 0
            override fun nextInt(bound: Int): Int {
                contador++
                return when (contador) {
                    1 -> 100000
                    2 -> 200000
                    else -> 300000
                }
            }
        }

        val codElegido = repo.seleccionarCodigoAutoEnTransaccion(
            tx = tx,
            db = db,
            clienteId = "cli-1",
            sucursalId = "suc-1",
            random = randomSecuencial
        )

        assertEquals("FMD-300000", codElegido)
    }

    @Test
    fun `conexionEntreCodigoAutoYPaqueteCreacion asigna el mismo codigo FMD-300000 a ficha y presentacion`() {
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)

        val repo = CrearProductoRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>()
        val db = mockk<FirebaseFirestore>(relaxed = true)

        val ref1 = mockk<DocumentReference>()
        val ref2 = mockk<DocumentReference>()
        val ref3 = mockk<DocumentReference>()

        val snapOcupado = mockk<DocumentSnapshot>()
        every { snapOcupado.exists() } returns true

        val snapLibre = mockk<DocumentSnapshot>()
        every { snapLibre.exists() } returns false

        mockkObject(CodigoBarraHelper)
        every { CodigoBarraHelper.indiceRef(db, "cli-1", "suc-1", "FMD-100000") } returns ref1
        every { CodigoBarraHelper.indiceRef(db, "cli-1", "suc-1", "FMD-200000") } returns ref2
        every { CodigoBarraHelper.indiceRef(db, "cli-1", "suc-1", "FMD-300000") } returns ref3

        every { tx.get(ref1) } returns snapOcupado
        every { tx.get(ref2) } returns snapOcupado
        every { tx.get(ref3) } returns snapLibre

        val randomSecuencial = object : Random() {
            private var contador = 0
            override fun nextInt(bound: Int): Int {
                contador++
                return when (contador) {
                    1 -> 100000
                    2 -> 200000
                    else -> 300000
                }
            }
        }

        val codElegido = repo.seleccionarCodigoAutoEnTransaccion(
            tx = tx,
            db = db,
            clienteId = "cli-1",
            sucursalId = "suc-1",
            random = randomSecuencial
        )

        val paquete = CrearContrato.paqueteCreacion(
            productoId = "prod-1",
            clienteId = "cli-1",
            sucursalId = "suc-1",
            nombre = "Paracetamol",
            slug = "paracetamol",
            principioActivo = "Paracetamol",
            laboratorio = "Bayer",
            principiosActivos = emptyList(),
            codLimpio = codElegido,
            tipoProductoMapeado = "MEDICAMENTO",
            tipoProductoCrudo = "MEDICAMENTO",
            catId = "cat-1",
            catFinal = "Analgésicos",
            etiquetas = listOf("Analgésicos"),
            proveedorId = "prov-1",
            proveedorNombre = "Droguería",
            empaque = "Caja",
            contenido = "20",
            contenidoUnidad = "Tab",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "TABLETA",
            registroSanitario = "RS-100",
            requiereReceta = false,
            esRefrigerado = false,
            temperatura = "AMBIENTE",
            clasificacionControl = "VENTA_LIBRE",
            condicionComercial = "GENERICO",
            permiteFraccionar = false,
            unidadBase = "Tab",
            busquedaIndice = "paracetamol",
            busquedaTokens = listOf("paracetamol"),
            identidadClave = "clave-1",
            identidadFuzzy = emptyList(),
            actorUid = "uid-1",
            actorEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            usuarioEmail = "admin@farmacia.com",
            ahoraMs = 1000L
        )

        assertEquals("FMD-300000", codElegido)
        assertEquals("FMD-300000", paquete.ficha["codigo"])
        assertEquals("FMD-300000", paquete.ficha["codigoBarras"])

        @Suppress("UNCHECKED_CAST")
        val presentaciones = paquete.ficha["presentaciones"] as List<Map<String, Any>>
        assertEquals("FMD-300000", presentaciones[0]["codigoBarras"])
    }

    @Test
    fun `seleccionarCodigoAutoEnTransaccion si todos estan ocupados lanza defecto R28`() {
        mockkStatic(FirebaseAuth::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)

        val repo = CrearProductoRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>()
        val db = mockk<FirebaseFirestore>(relaxed = true)

        val snapOcupado = mockk<DocumentSnapshot>()
        every { snapOcupado.exists() } returns true

        // Todos los índices leídos en la transacción están ocupados
        every { tx.get(any<DocumentReference>()) } returns snapOcupado

        val exc = assertThrows(IllegalStateException::class.java) {
            repo.seleccionarCodigoAutoEnTransaccion(
                tx = tx,
                db = db,
                clienteId = "cli-1",
                sucursalId = "suc-1"
            )
        }

        assertTrue(exc.message?.contains("DEF-FMD-001") == true)
    }

    @Test
    fun `reintento sin codigo escrito acepta el codigo automatico ya guardado`() {
        assertTrue(codigoDeBorradorCoincide("FMD-123456", ""))
    }

    @Test
    fun `reintento con el mismo codigo escrito acepta el borrador`() {
        assertTrue(codigoDeBorradorCoincide("FMD-123456", "FMD-123456"))
    }

    @Test
    fun `reintento con otro codigo escrito no es el mismo borrador`() {
        assertFalse(codigoDeBorradorCoincide("FMD-123456", "775123"))
    }
}
