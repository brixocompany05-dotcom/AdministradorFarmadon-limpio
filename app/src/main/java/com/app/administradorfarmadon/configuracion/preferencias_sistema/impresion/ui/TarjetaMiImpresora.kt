package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.DescubrimientoBt
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.AccionBuscar
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EstadoConexionImpresora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.MiImpresoraViewModel
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.*
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Única puerta de la impresora (una por tablet: tickets Y etiquetas 50x30).
 * Coordina los lanzadores del sistema y renderiza los paneles desacoplados.
 */
@Composable
fun TarjetaMiImpresora(vm: MiImpresoraViewModel = viewModel()) {
    val context = LocalContext.current
    val ui by vm.ui.collectAsStateWithLifecycle()

    val accionPorAbrir = remember { mutableStateOf<AccionBuscar?>(null) }

    val launcherPermisos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        accionPorAbrir.value = vm.onPermisosResultado(granted)
    }
    val launcherEncenderBt = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        accionPorAbrir.value = vm.onBtHabilitado(res.resultCode == Activity.RESULT_OK)
    }
    val launcherAjustes = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        accionPorAbrir.value = vm.onVolverDeAjustes()
    }

    fun abrirAjustesApp() {
        try {
            launcherAjustes.launch(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            )
        } catch (e: Exception) {
            Log.w("MiImpresora", "No se pudo abrir Ajustes: ${e.message}")
            vm.mostrarError(
                "No pudimos abrir Ajustes. Ábrelos a mano: Ajustes de la tablet > Aplicaciones > Farmadon > Permisos, activa el permiso y vuelve."
            )
        }
    }

    fun abrirUbicacion() {
        try {
            launcherAjustes.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        } catch (e: Exception) {
            Log.w("MiImpresora", "No se pudo abrir Ubicación: ${e.message}")
            vm.mostrarError(
                "No pudimos abrir Ajustes. Ábrelos a mano: Ajustes > Ubicación, enciéndela y vuelve a tocar Buscar."
            )
        }
    }

    fun abrirBluetooth() {
        try {
            launcherAjustes.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        } catch (e: Exception) {
            Log.w("MiImpresora", "No se pudo abrir Bluetooth: ${e.message}")
            vm.mostrarError(
                "No pudimos abrir el Bluetooth. Ábrelo a mano: Ajustes > Bluetooth, empareja tu impresora y vuelve a tocar Buscar."
            )
        }
    }

    fun despachar(a: AccionBuscar) {
        when (a) {
            is AccionBuscar.PedirPermisos -> {
                try {
                    launcherPermisos.launch(a.permisos)
                } catch (e: Exception) {
                    Log.w("MiImpresora", "No se pudo pedir permiso: ${e.message}")
                    vm.mostrarError("No pudimos pedir el permiso: ${e.message}. Toca Buscar de nuevo para ir a Ajustes.")
                }
            }
            is AccionBuscar.EncenderBluetooth -> {
                try {
                    launcherEncenderBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (e: Exception) {
                    Log.w("MiImpresora", "No se pudo pedir encender BT: ${e.message}")
                    vm.onVentanaBtNoAbrible(
                        "No pudimos abrir la ventana para encender el Bluetooth: ${e.message}. Enciéndelo a mano en Ajustes > Bluetooth y toca Buscar."
                    )
                }
            }
            is AccionBuscar.EncenderUbicacion -> abrirUbicacion()
            is AccionBuscar.AbrirAjustesApp -> abrirAjustesApp()
            is AccionBuscar.AbrirAjustesBluetooth -> abrirBluetooth()
            else -> {}
        }
    }

    LaunchedEffect(accionPorAbrir.value) {
        val porAbrir = accionPorAbrir.value ?: return@LaunchedEffect
        accionPorAbrir.value = null
        despachar(porAbrir)
    }

    LaunchedEffect(ui.buscando) {
        if (!ui.buscando) return@LaunchedEffect
        try {
            DescubrimientoBt.observar(context).collect { evento ->
                when (evento) {
                    is DescubrimientoBt.Evento.Hallado ->
                        vm.onEquipoEncontrado(evento.equipo.mac, evento.equipo.nombre)
                    is DescubrimientoBt.Evento.Desconectado ->
                        vm.onEquipoDesconectado(evento.mac)
                    is DescubrimientoBt.Evento.Terminado ->
                        vm.onDescubrimientoTerminado()
                }
            }
        } catch (e: Exception) {
            Log.w("MiImpresora", "Búsqueda cortada: ${e.message}")
            vm.mostrarError("Se cortó la búsqueda: ${e.message}. Toca Buscar de nuevo.")
        } finally {
            vm.cerrarBusquedaSilenciosa()
        }
    }

    val mostrarLista = ui.buscando || ui.equipos.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EncabezadoMiImpresora(
                nombreMio = ui.nombreMio,
                configurada = ui.configurada,
                estadoConexion = ui.estadoConexion,
                detalleEstado = ui.detalleEstado
            )

            // Panel para impresora configurada
            AnimatedVisibility(
                visible = ui.configurada,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                PanelImpresoraConfigurada(
                    anchoMm = ui.anchoMm,
                    probando = ui.probando,
                    tieneProblemaConexion = ui.estadoConexion != EstadoConexionImpresora.CONECTADA,
                    onCambiarAncho = vm::cambiarAncho,
                    onPedirLiberar = vm::pedirLiberar,
                    onCambiarImpresora = { despachar(vm.alTocarBuscar()) },
                    onProbarConexion = vm::probarImpresora
                )
            }

            // Botón único de búsqueda cuando aún no está configurada
            AnimatedVisibility(
                visible = !ui.configurada,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                BotonBuscar(ui.buscando, ui.procesandoMac == null) {
                    despachar(vm.alTocarBuscar())
                }
            }

            // Panel de lista de equipos y progreso
            AnimatedVisibility(
                visible = mostrarLista,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                PanelListaEquiposImpresora(
                    buscando = ui.buscando,
                    equipos = ui.equipos,
                    procesandoMac = ui.procesandoMac,
                    esAdmin = ui.esAdmin,
                    duenaDe = ui::duenaDe,
                    onDetenerBusqueda = vm::detenerBusqueda,
                    onUsar = vm::usarAqui,
                    onLiberarAdmin = vm::liberarAdmin,
                    onAbrirAjustesBluetooth = { despachar(AccionBuscar.AbrirAjustesBluetooth) }
                )
            }

            // Banner de avisos / feedback
            AnimatedVisibility(
                visible = !ui.mensaje.isNullOrBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                BannerAviso(ui.mensaje.orEmpty(), ui.esError)
            }
        }
    }

    if (ui.confirmarLiberar) {
        DialogoLiberar(
            nombre = ui.nombreMio,
            onVolver = vm::cancelarLiberar,
            onConfirmar = vm::liberar
        )
    }
}
