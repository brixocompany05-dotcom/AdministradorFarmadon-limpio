package com.app.administradorfarmadon.autenticacion

import android.app.Application
import android.util.Log
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.autenticacion.login.datos.ListaNegraRepository
import com.app.administradorfarmadon.autenticacion.login.datos.ErrorVerificacionListaNegra
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteAccion
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteTipo
import com.app.administradorfarmadon.autenticacion.login.logica.LoginViewModel
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.*
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import org.junit.rules.TestRule

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    @get:Rule
    var rule: TestRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: LoginViewModel
    private val application = mockk<Application>(relaxed = true)

    private val mockAuth = mockk<FirebaseAuth>(relaxed = true)
    private val mockFirestore = mockk<FirebaseFirestore>(relaxed = true)
    private val mockUser = mockk<FirebaseUser>(relaxed = true)
    
    private val mockFarmaciappCol = mockk<CollectionReference>(relaxed = true)
    private val mockAppDoc = mockk<DocumentReference>(relaxed = true)
    private val mockSolCol = mockk<CollectionReference>(relaxed = true)
    private val mockDocRef = mockk<DocumentReference>(relaxed = true)
    private val mockUserCol = mockk<CollectionReference>(relaxed = true)
    private val mockUserDocRef = mockk<DocumentReference>(relaxed = true)
    private val mockFarmaciasCol = mockk<CollectionReference>(relaxed = true)
    private val mockFarmaciaDocRef = mockk<DocumentReference>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        
        mockkStatic(Log::class)
        every { Log.d(any<String>(), any<String>()) } returns 0
        every { Log.e(any<String>(), any<String>()) } returns 0
        every { Log.w(any<String>(), any<String>()) } returns 0
        every { Log.i(any<String>(), any<String>()) } returns 0

        mockkStatic(FirebaseAuth::class)
        mockkStatic(FirebaseFirestore::class)
        every { FirebaseAuth.getInstance() } returns mockAuth
        every { FirebaseFirestore.getInstance() } returns mockFirestore
        mockkObject(FarmadonFirestore)
        every { FarmadonFirestore.db } returns mockFirestore
        every { mockAuth.currentUser } returns mockUser
        every { mockUser.uid } returns "test-uid"
        
        // Mock de red
        mockkObject(NetworkHealthMonitor)
        every { NetworkHealthMonitor.status } returns MutableStateFlow(NetworkStatus.CONECTADO)

        // Mock de ListaNegraRepository
        mockkObject(ListaNegraRepository)
        coEvery { ListaNegraRepository.consultar(any(), any(), any()) } returns null

        // Mock de cadena Firestore por defecto
        every { mockFirestore.collection("farmaciapp") } returns mockFarmaciappCol
        every { mockFarmaciappCol.document("app") } returns mockAppDoc
        every { mockAppDoc.collection("solicitudes") } returns mockSolCol
        every { mockAppDoc.collection("usuarios_farmacia") } returns mockUserCol
        every { mockAppDoc.collection("farmacias") } returns mockFarmaciasCol
        every { mockUserCol.document(any()) } returns mockUserDocRef
        every { mockFarmaciasCol.document(any()) } returns mockFarmaciaDocRef

        viewModel = LoginViewModel(application)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `iniciarSesion bloquea post-signIn si email esta en lista negra`() = runTest {
        viewModel.onUsuarioChange("baneado@test.com")
        viewModel.onContrasenaChange("Pass1234")

        // Mock Auth exitoso
        val mockAuthResult = mockk<AuthResult>()
        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns Tasks.forResult(mockAuthResult)
        every { mockAuth.currentUser?.uid } returns "test-uid"

        // Mock BAN detectado post-signIn
        val banDoc = mockk<DocumentSnapshot>()
        every { banDoc.getString("motivo") } returns "Usuario Malicioso"
        coEvery { ListaNegraRepository.consultar(any(), "", "baneado@test.com") } returns banDoc

        viewModel.iniciarSesion()
        advanceUntilIdle()

        // Debe haber echado al usuario
        verify { mockAuth.signOut() }
        assertEquals(LoginIncidenteTipo.USUARIO_BANEADO, viewModel.uiState.value.incidente?.tipo)
        assertEquals("Usuario Malicioso", viewModel.uiState.value.incidente?.mensaje)
    }

    @Test
    fun `credenciales invalidas en Auth responden CREDENCIALES_INCORRECTAS`() = runTest {
        viewModel.onUsuarioChange("noexiste@test.com")
        viewModel.onContrasenaChange("Pass1234")

        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns Tasks.forException(
            com.google.firebase.auth.FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "User not found")
        )
        every { mockAuth.currentUser } returns null

        viewModel.iniciarSesion()
        advanceUntilIdle()

        // Respuesta clara y directa al usuario
        assertEquals(LoginIncidenteTipo.USUARIO_NO_REGISTRADO, viewModel.uiState.value.incidente?.tipo)
        assertFalse(viewModel.uiState.value.cargando)
    }

    @Test
    fun `cuenta deshabilitada en Auth responde ACCESO_BLOQUEADO`() = runTest {
        viewModel.onUsuarioChange("suspendido@test.com")
        viewModel.onContrasenaChange("Pass1234")

        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns Tasks.forException(
            com.google.firebase.auth.FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", "User disabled")
        )
        every { mockAuth.currentUser } returns null

        viewModel.iniciarSesion()
        advanceUntilIdle()

        assertEquals(LoginIncidenteTipo.ACCESO_BLOQUEADO, viewModel.uiState.value.incidente?.tipo)
        assertFalse(viewModel.uiState.value.cargando)
    }

    @Test
    fun `cancelarCarga libera el overlay y devuelve al formulario`() = runTest {
        viewModel.onUsuarioChange("admin@farmacia.com")
        viewModel.onContrasenaChange("Pass1234")

        val authPendiente = com.google.android.gms.tasks.TaskCompletionSource<AuthResult>()
        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns authPendiente.task

        viewModel.iniciarSesion()
        advanceUntilIdle()
        assertTrue("La operación debe quedar en vuelo", viewModel.uiState.value.cargando)

        viewModel.cancelarCarga()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.cargando)
        assertNull(viewModel.uiState.value.incidente)
        assertNull(viewModel.uiState.value.estadoSolicitud)
        assertEquals("admin@farmacia.com", viewModel.uiState.value.usuario)
        verify { mockAuth.signOut() }
    }

    @Test
    fun `iniciarSesion aplica fail-closed si falla verificacion de ban`() = runTest {
        viewModel.onUsuarioChange("test@test.com")
        viewModel.onContrasenaChange("Pass1234")

        val mockAuthResult = mockk<AuthResult>()
        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns Tasks.forResult(mockAuthResult)
        every { mockAuth.currentUser?.uid } returns "test-uid"

        // Mock fallo en consulta
        coEvery { ListaNegraRepository.consultar(any(), any(), any()) } throws ErrorVerificacionListaNegra(Exception("Red fallida"))

        viewModel.iniciarSesion()
        advanceUntilIdle()

        // Debe haber bloqueado por error de base de datos (fail-closed)
        assertEquals(LoginIncidenteTipo.ERROR_BASE_DATOS, viewModel.uiState.value.incidente?.tipo)
    }

    @Test
    fun `abrirChatRecuperacion abre chat con Soporte BRIXO sin usar sendPasswordResetEmail`() = runTest {
        viewModel.abrirChatRecuperacion("admin@farmacia.com")
        advanceUntilIdle()

        val chat = viewModel.uiState.value.chatRecuperacion
        assertNotNull("Debe abrir el chat de recuperación con Soporte BRIXO", chat)
        assertEquals("admin@farmacia.com", chat?.email)
        assertTrue("El ticketId secreto debe tener al menos 24 caracteres", (chat?.ticketId?.length ?: 0) >= 24)
        verify(exactly = 0) { mockAuth.sendPasswordResetEmail(any()) }

        viewModel.cerrarChatRecuperacion()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.chatRecuperacion)
    }

    @Test
    fun `usarClaveRecuperadaEnLogin rellena credenciales y cierra chat`() = runTest {
        viewModel.abrirChatRecuperacion("cajero@botica.com")
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.chatRecuperacion)

        viewModel.usarClaveRecuperadaEnLogin("cajero@botica.com", "ClaveNueva99")
        advanceUntilIdle()

        assertEquals("cajero@botica.com", viewModel.uiState.value.usuario)
        assertEquals("ClaveNueva99", viewModel.uiState.value.contrasena)
        assertNull(viewModel.uiState.value.chatRecuperacion)
    }

    @Test
    fun `extraerClaveDeMensajeSoporte extrae clave desde respuesta oficial de BrixoPanel`() {
        val clave = com.app.administradorfarmadon.autenticacion.login.ui.componentes
            .extraerClaveDeMensajeSoporte("Hola María, tu contraseña registrada de acceso es: Farmadon2026")
        assertEquals("Farmadon2026", clave)
    }

@Test
    fun `reintentar tras fallo de red con credenciales validas logra entrar`() = runTest {
        viewModel.onUsuarioChange("admin@farmacia.com")
        viewModel.onContrasenaChange("Pass1234")

        // ── PRIMER INTENTO: Firebase Auth no responde (red caída) ──
        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns Tasks.forException(
            com.google.firebase.FirebaseNetworkException("A network error has occurred")
        )
        viewModel.iniciarSesion()
        advanceUntilIdle()

        val incidenteInicial = viewModel.uiState.value.incidente
        assertEquals(LoginIncidenteTipo.SIN_INTERNET, incidenteInicial?.tipo)
        assertEquals(LoginIncidenteAccion.Reintentar, incidenteInicial?.accionPrincipal)
        assertFalse(viewModel.uiState.value.cargando)

        // ── REINTENTO: la red se recuperó; Auth acepta y el perfil está completo ──
        val mockAuthResult = mockk<AuthResult>()
        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns Tasks.forResult(mockAuthResult)

        // Perfil en usuarios_farmacia (farmacia activa de BRIXO con 1 sede)
        val userDoc = mockk<DocumentSnapshot>(relaxed = true)
        every { userDoc.exists() } returns true
        every { userDoc.getString("clienteId") } returns "cli-1"
        every { userDoc.get("acceso") } returns true
        every { userDoc.getBoolean("dadoDeBaja") } returns false
        every { userDoc.getString("nombre") } returns "Admin"
        every { userDoc.getString("rol") } returns "Administrador"
        every { userDoc.getString("rolId") } returns "rol-admin"
        every { userDoc.getString("sucursalId") } returns "principal"
        every { userDoc.getString("sucursalNombre") } returns "Sede Principal"
        every { userDoc.getString("ultimaSedeOperadaId") } returns "principal"
        every { userDoc.getString("dni") } returns "12345678"
        every { mockUserDocRef.get() } returns Tasks.forResult(userDoc)
        every { mockUserDocRef.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(userDoc)
        every { mockUserDocRef.update(any<Map<String, Any>>()) } returns Tasks.forResult(null)

        val farmaciaDoc = mockk<DocumentSnapshot>(relaxed = true)
        every { farmaciaDoc.exists() } returns true
        every { farmaciaDoc.getString("estado") } returns "activo"
        every { farmaciaDoc.getString("pais") } returns "PE"
        every { farmaciaDoc.getString("monedaCodigo") } returns "PEN"
        every { mockFarmaciaDocRef.get() } returns Tasks.forResult(farmaciaDoc)
        every { mockFarmaciaDocRef.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(farmaciaDoc)

        val subsCol = mockk<CollectionReference>(relaxed = true)
        val subsSnap = mockk<com.google.firebase.firestore.QuerySnapshot>(relaxed = true)
        every { mockFarmaciaDocRef.collection("suscripciones") } returns subsCol
        every { subsCol.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(subsSnap)
        every { subsSnap.documents } returns emptyList()

        val sucursalCol = mockk<CollectionReference>(relaxed = true)
        val sucursalDocRef = mockk<DocumentReference>(relaxed = true)
        val sucursalDoc = mockk<com.google.firebase.firestore.QueryDocumentSnapshot>(relaxed = true)
        val sucursalQuerySnap = mockk<com.google.firebase.firestore.QuerySnapshot>()
        every { mockFarmaciaDocRef.collection("sucursales") } returns sucursalCol
        every { sucursalCol.document("principal") } returns sucursalDocRef
        every { sucursalDocRef.get() } returns Tasks.forResult(sucursalDoc)
        every { sucursalDocRef.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(sucursalDoc)
        every { sucursalCol.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(sucursalQuerySnap)
        every { sucursalQuerySnap.documents } returns listOf(sucursalDoc)
        every { sucursalQuerySnap.isEmpty } returns false
        every { sucursalQuerySnap.iterator() } answers { mutableListOf(sucursalDoc).iterator() }
        every { sucursalDoc.id } returns "principal"
        every { sucursalDoc.exists() } returns true
        every { sucursalDoc.getBoolean("activa") } returns true
        every { sucursalDoc.getString("nombre") } returns "Sede Principal"

        val clientesCol = mockk<CollectionReference>(relaxed = true)
        val clienteDocRef = mockk<DocumentReference>(relaxed = true)
        val clienteDoc = mockk<DocumentSnapshot>()
        every { mockAppDoc.collection("clientes") } returns clientesCol
        every { clientesCol.document("cli-1") } returns clienteDocRef
        every { clienteDocRef.get() } returns Tasks.forResult(clienteDoc)
        every { clienteDocRef.get(com.google.firebase.firestore.Source.SERVER) } returns Tasks.forResult(clienteDoc)
        every { clienteDoc.getString("monedaOperativa") } returns "PEN"
        every { clienteDoc.getString("simboloMoneda") } returns "S/"

        // El usuario presiona REINTENTAR en la burbuja de incidente (red ya recuperada)
        val estados = mutableListOf<String>()
        val tracer = viewModel.uiState
            .onEach {
                estados.add(
                    "cargando=${it.cargando}, exito=${it.loginExitoso}, inc=${it.incidente?.tipo}, " +
                        "solicitud=${it.estadoSolicitud?.estado}"
                )
            }
            .launchIn(backgroundScope)
        viewModel.ejecutarAccionIncidente(
            incidente = viewModel.uiState.value.incidente,
            accion = viewModel.uiState.value.incidente?.accionPrincipal ?: LoginIncidenteAccion.Reintentar,
            onIrARegistro = {},
            onContactarSoporte = {}
        )
        advanceUntilIdle()
        tracer.cancel()

        val estadoFinal = viewModel.uiState.value
        // ── Diagnóstico: marcar hasta dónde avanzó la coroutine del reintento ──
        verify(atLeast = 2) { mockAuth.signInWithEmailAndPassword(any(), any()) }
        verify { mockUserDocRef.get(com.google.firebase.firestore.Source.SERVER) }
        verify { mockFarmaciaDocRef.get(com.google.firebase.firestore.Source.SERVER) }
        verify { sucursalCol.get(com.google.firebase.firestore.Source.SERVER) }
        assertTrue(
            "Tras reintentar con red recuperada debe entrar. " +
                "loginExitoso=${estadoFinal.loginExitoso}, cargando=${estadoFinal.cargando}, " +
                "incidente=${estadoFinal.incidente?.tipo} | ${estadoFinal.incidente?.mensaje}, " +
                "estadoSolicitud=${estadoFinal.estadoSolicitud?.estado}, " +
                "mensajeDialogo=${estadoFinal.mensajeDialogo}. " +
                "TRAZA=${estados.takeLast(8).joinToString(" >> ")}",
            estadoFinal.loginExitoso
        )
        assertNull(viewModel.uiState.value.incidente)
        assertNull(viewModel.uiState.value.estadoSolicitud)
    }

    @Test
    fun `reintentar con credenciales invalidas sigue fallando hasta corregir la clave`() = runTest {
        viewModel.onUsuarioChange("admin@farmacia.com")
        viewModel.onContrasenaChange("incorrecta")

        every { mockAuth.signInWithEmailAndPassword(any(), any()) } returns Tasks.forException(
            com.google.firebase.auth.FirebaseAuthInvalidCredentialsException(
                "ERROR_INVALID_CREDENTIAL",
                "The supplied auth credential is incorrect, malformed or has expired."
            )
        )

        viewModel.iniciarSesion()
        advanceUntilIdle()
        assertEquals(LoginIncidenteTipo.CREDENCIALES_INCORRECTAS, viewModel.uiState.value.incidente?.tipo)

        // REINTENTAR con la misma clave mala: falla igual (no hay datos que cambiar de estado)
        viewModel.ejecutarAccionIncidente(
            incidente = viewModel.uiState.value.incidente,
            accion = viewModel.uiState.value.incidente?.accionPrincipal ?: LoginIncidenteAccion.Reintentar,
            onIrARegistro = {},
            onContactarSoporte = {}
        )
        advanceUntilIdle()
        assertEquals(LoginIncidenteTipo.CREDENCIALES_INCORRECTAS, viewModel.uiState.value.incidente?.tipo)
        assertFalse(viewModel.uiState.value.loginExitoso)

        // Al corregir la clave (onContrasenaChange) el incidente se limpia y el botón vuelve a estar activo
        viewModel.onContrasenaChange("PassCorregida")
        assertNull(viewModel.uiState.value.incidente)
        assertFalse(viewModel.uiState.value.cargando)
    }
}
