package com.app.administradorfarmadon.configuracion.sucursales.logica

import android.app.Application
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.configuracion.sucursales.datos.InfoPlanCliente
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.datos.SucursalesRepository
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Manejo del asistente de creación por su interfaz pública: Siguiente en cada
 * paso y CREAR SEDE con datos que fallan. Observa pasoActual y formErrores
 * tras cada manejo, incluido el error de dirección que pinta el paso del mapa.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SucursalesWizardValidacionTest {

    private val testDispatcher = StandardTestDispatcher()

    private val sedeExistente = Sucursal(
        id = "sede-1",
        nombre = "Sede Norte",
        direccion = "Av. Lima 123",
        codigoInterno = "SEDE-01"
    )

    private val emisorCompleto = EmisorFiscal(
        ruc = "20601234567",
        razonSocial = "FARMACIA FARMAVIDA S.A.C.",
        direccionFiscal = "AV. LARCO 456, MIRAFLORES, LIMA",
        personaId = "pid_test_12345",
        personaToken = "tok_secret_99999",
        modo = EmisorFiscal.MODO_DESARROLLO,
        verificadoOk = true
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        SessionManager.testSucursalId = "principal"
        SessionManager.testRol = "Dueño"

        mockkStatic(Log::class)
        every { Log.d(any<String>(), any<String>()) } returns 0
        every { Log.e(any<String>(), any<String>()) } returns 0
        every { Log.w(any<String>(), any<String>()) } returns 0
        every { Log.i(any<String>(), any<String>()) } returns 0

        mockkStatic(FirebaseAuth::class)
        mockkStatic(FirebaseFirestore::class)
        every { FirebaseAuth.getInstance() } returns mockk(relaxed = true)
        every { FirebaseFirestore.getInstance() } returns mockk(relaxed = true)
        mockkObject(FarmadonFirestore)
        every { FarmadonFirestore.db } returns mockk(relaxed = true)

        // El módulo crea MetodosPagoRepository directo al cargar: con la base
        // simulada su escucha nunca emite y la prueba no toca la red.
    }

    @After
    fun tearDown() {
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
        unmockkAll()
        Dispatchers.resetMain()
    }

    private fun crearVM(
        sedes: List<Sucursal> = listOf(sedeExistente),
        maxSedes: Int = 5,
        limiteSinConfigurar: Boolean = false
    ): Pair<SucursalesViewModel, SucursalesRepository> {
        val repo = mockk<SucursalesRepository>()
        val facturacion = mockk<FacturacionConfigRepository>()
        coEvery { repo.resolverClienteId() } returns "farmacia-1"
        every { repo.observarInfoPlan(any()) } returns flowOf(
            InfoPlanCliente(maxSucursales = maxSedes, limiteNoConfigurado = limiteSinConfigurar)
        )
        every { repo.observarSucursales(any()) } returns flow { emit(sedes) }
        coEvery { repo.asegurarSeriesFaltantes(any()) } returns Unit
        every { facturacion.observarEmisor(any()) } returns flow { emit(emisorCompleto) }
        val vm = SucursalesViewModel(mockk(relaxed = true), repo, facturacion)
        return vm to repo
    }

    private fun paso1Valido(vm: SucursalesViewModel) {
        vm.onFieldChanged("nombre", "Sede Sur Nueva")
        vm.onFieldChanged("telefono", "987654321")
        vm.onFieldChanged("responsable", "Ana Pérez")
    }

    @Test
    fun siguiente_paso1TelefonoCorto_seQuedaYMuestraAviso() = runTest(testDispatcher) {
        val (vm, _) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.onFieldChanged("telefono", "123456")

        vm.avanzarPasoCreacion()

        val estado = vm.uiState.value
        assertEquals(1, estado.pasoActual)
        assertEquals("Ingresa un número de contacto válido (mínimo 7 dígitos)", estado.formErrores["telefono"])
        assertEquals("123456", estado.formTelefono)
    }

    @Test
    fun siguiente_paso1Limpio_avanzaYLiberaPaso() = runTest(testDispatcher) {
        val (vm, _) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)

        vm.avanzarPasoCreacion()

        val estado = vm.uiState.value
        assertEquals(2, estado.pasoActual)
        assertNull(estado.formErrores["nombre"])
        assertNull(estado.formErrores["telefono"])
        assertNull(estado.formErrores["responsable"])
    }

    @Test
    fun siguiente_paso2DireccionVacia_seQuedaYMuestraAviso() = runTest(testDispatcher) {
        val (vm, _) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.avanzarPasoCreacion()
        assertEquals(2, vm.uiState.value.pasoActual)

        vm.avanzarPasoCreacion()

        val estado = vm.uiState.value
        assertEquals(2, estado.pasoActual)
        assertNotNull(estado.formErrores["direccion"])
    }

    @Test
    fun siguiente_paso2DireccionDuplicada_seQuedaYMuestraAvisoDelMapa() = runTest(testDispatcher) {
        val (vm, _) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.avanzarPasoCreacion()
        vm.onAddressSelected("av. lima 123", -12.0, -77.0)

        vm.avanzarPasoCreacion()

        val estado = vm.uiState.value
        assertEquals(2, estado.pasoActual)
        assertEquals("Ya tienes una sede registrada en esta misma dirección", estado.formErrores["direccion"])
    }

    @Test
    fun siguiente_paso2Corregida_avanzaYLimpiaAvisoDelMapa() = runTest(testDispatcher) {
        val (vm, _) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.avanzarPasoCreacion()
        vm.onAddressSelected("av. lima 123", -12.0, -77.0)
        vm.avanzarPasoCreacion()
        assertNotNull(vm.uiState.value.formErrores["direccion"])

        // Mover el pin limpia el aviso y la dirección nueva deja avanzar.
        vm.onAddressSelected("Av. Arequipa 456", -12.0, -77.0)
        assertNull(vm.uiState.value.formErrores["direccion"])
        vm.avanzarPasoCreacion()

        assertEquals(3, vm.uiState.value.pasoActual)
    }

    @Test
    fun siguiente_paso3SinPagos_seQuedaYMuestraAviso() = runTest(testDispatcher) {
        val (vm, _) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.avanzarPasoCreacion()
        vm.onAddressSelected("Av. Arequipa 456", -12.0, -77.0)
        vm.avanzarPasoCreacion()
        assertEquals(3, vm.uiState.value.pasoActual)
        vm.uiState.value.formPagosSeleccionados.toList().forEach { vm.onPagoSeleccionadoChanged(it, false) }

        vm.avanzarPasoCreacion()

        val estado = vm.uiState.value
        assertEquals(3, estado.pasoActual)
        assertEquals("Elige al menos un método de pago para esta sede", estado.formErrores["pagos"])
    }

    @Test
    fun crear_telefonoCorto_regresaAlPaso1SinGuardarNada() = runTest(testDispatcher) {
        val (vm, repo) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.onFieldChanged("telefono", "123456")
        vm.onAddressSelected("Av. Arequipa 456", -12.0, -77.0)

        vm.guardarSucursal()

        val estado = vm.uiState.value
        assertEquals(1, estado.pasoActual)
        assertNotNull(estado.formErrores["telefono"])
        assertEquals("123456", estado.formTelefono)
        assertFalse(estado.guardando)
        coVerify(exactly = 0) { repo.guardarSucursal(any(), any(), any()) }
    }

    @Test
    fun crear_direccionDuplicada_regresaAlPaso2SinGuardarNada() = runTest(testDispatcher) {
        val (vm, repo) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.onAddressSelected("Av. Lima 123", -12.0, -77.0)

        vm.guardarSucursal()

        val estado = vm.uiState.value
        assertEquals(2, estado.pasoActual)
        assertEquals("Ya tienes una sede registrada en esta misma dirección", estado.formErrores["direccion"])
        coVerify(exactly = 0) { repo.guardarSucursal(any(), any(), any()) }
    }

    @Test
    fun crear_sinPagos_seQuedaEnPaso3SinGuardarNada() = runTest(testDispatcher) {
        val (vm, repo) = crearVM()
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.onAddressSelected("Av. Arequipa 456", -12.0, -77.0)
        vm.uiState.value.formPagosSeleccionados.toList().forEach { vm.onPagoSeleccionadoChanged(it, false) }

        vm.guardarSucursal()

        val estado = vm.uiState.value
        assertEquals(3, estado.pasoActual)
        assertEquals("Elige al menos un método de pago para esta sede", estado.formErrores["pagos"])
        coVerify(exactly = 0) { repo.guardarSucursal(any(), any(), any()) }
    }

    @Test
    fun crear_datosValidos_guardaYConfirmaExito() = runTest(testDispatcher) {
        val (vm, repo) = crearVM()
        coEvery { repo.guardarSucursal(any(), any(), any()) } returns Unit
        advanceUntilIdle()
        vm.iniciarNuevaSucursal()
        paso1Valido(vm)
        vm.onAddressSelected("Av. Arequipa 456", -12.0, -77.0)

        vm.guardarSucursal()
        advanceUntilIdle()

        val estado = vm.uiState.value
        assertFalse(estado.esModoCreacion)
        assertEquals("¡Sede registrada exitosamente!", estado.mensajeExito)
        coVerify(exactly = 1) { repo.guardarSucursal(any(), any(), any()) }
    }

    @Test
    fun cupo_sedeEnMantenimientoSigueOcupandoLugar_noPermiteCrear() = runTest(testDispatcher) {
        val inactiva = sedeExistente.copy(
            id = "sede-2",
            nombre = "Sede Este",
            direccion = "Av. Este 1",
            codigoInterno = "SEDE-02",
            activa = false
        )
        val (vm, _) = crearVM(sedes = listOf(sedeExistente, inactiva), maxSedes = 2)
        advanceUntilIdle()

        // Mantenimiento no es eliminación: las dos sedes siguen ocupando cupo.
        assertEquals(2, vm.uiState.value.sedesOcupadas)
        assertFalse(vm.uiState.value.puedeCrearMas)

        vm.iniciarNuevaSucursal()

        assertTrue(vm.uiState.value.mostrarDialogoLimite)
        assertFalse(vm.uiState.value.esModoCreacion)
    }

    @Test
    fun reactivar_conPlanLleno_guardaLaSede() = runTest(testDispatcher) {
        val activas = (1..2).map { indice ->
            Sucursal(
                id = "sede-$indice",
                nombre = "Sede $indice",
                direccion = "Av. $indice",
                telefono = "98765432$indice",
                responsable = "Ana",
                codigoInterno = "SEDE-0$indice",
                activa = true
            )
        }
        val inactiva = Sucursal(
            id = "sede-3",
            nombre = "Sede 3",
            direccion = "Av. 3",
            telefono = "987654323",
            latitud = -8.0935,
            longitud = -79.0506,
            responsable = "Ana",
            codigoInterno = "SEDE-03",
            activa = false
        )
        val (vm, repo) = crearVM(sedes = activas + inactiva, maxSedes = 3)
        coEvery { repo.guardarSucursal(any(), any(), any()) } returns Unit
        advanceUntilIdle()

        // Plan lleno (3 de 3) con una sede en mantenimiento: reactivarla no
        // crea ninguna sede nueva, así que el cupo no se supera ni se bloquea.
        assertEquals(3, vm.uiState.value.sedesOcupadas)
        assertFalse(vm.uiState.value.puedeCrearMas)
        vm.seleccionarSucursal(inactiva)

        vm.onActivaChanged(true)
        vm.guardarSucursal()
        advanceUntilIdle()

        assertFalse(vm.uiState.value.mostrarDialogoLimite)
        coVerify(exactly = 1) { repo.guardarSucursal(any(), any(), any()) }
    }

    @Test
    fun iniciarNueva_cupoLleno_abreDialogoLimite() = runTest(testDispatcher) {
        val (vm, _) = crearVM(maxSedes = 1)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.puedeCrearMas)

        vm.iniciarNuevaSucursal()

        val estado = vm.uiState.value
        assertTrue(estado.mostrarDialogoLimite)
        assertFalse(estado.esModoCreacion)
    }

    @Test
    fun iniciarNueva_limiteNoConfigurado_avisaSinCrear() = runTest(testDispatcher) {
        val (vm, _) = crearVM(maxSedes = 5, limiteSinConfigurar = true)
        advanceUntilIdle()

        vm.iniciarNuevaSucursal()

        val estado = vm.uiState.value
        assertEquals(
            "El límite de sedes de tu plan no está configurado por BRIXO. Contacta a soporte para habilitarlo.",
            estado.mensajeError
        )
        assertFalse(estado.esModoCreacion)
    }
}
