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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.DescubrimientoBt
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.AccionBuscar
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.MiImpresoraViewModel
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.BannerAviso
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.BotonBuscar
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.DialogoLiberar
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.EncabezadoMiImpresora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.FilaBuscando
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.FilaEquipo
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.componentes.SelectorPapel
import com.app.administradorfarmadon.disenotemaapp.ui.*

/**
 * ÚNICA puerta de la impresora (una por tablet: tickets Y etiquetas 50x30).
 * Solo pinta: el estado y las decisiones viven en [MiImpresoraViewModel].
 */
@Composable
fun TarjetaMiImpresora(vm: MiImpresoraViewModel = viewModel()) {
    val context = LocalContext.current
    val ui by vm.ui.collectAsStateWithLifecycle()

    // Ventana del sistema que la cadena pide abrir DESPUÉS de un resultado
    // (permiso recién dado, Bluetooth recién encendido): se anota aquí y la
    // pantalla la ejecuta en un solo lugar. Así la persona no tiene que tocar
    // nada extra y ninguna ventana queda anunciada sin abrirse.
    val accionPorAbrir = remember { mutableStateOf<AccionBuscar?>(null) }

    val launcherPermisos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        // Mapa completo al VM: él decide según el Android (SCAN/CONNECT en
        // 12+, ubicación antes). Nada de "!= false": la clave ausente NO es permiso.
        accionPorAbrir.value = vm.onPermisosResultado(granted)
    }
    val launcherEncenderBt = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        accionPorAbrir.value = vm.onBtHabilitado(res.resultCode == Activity.RESULT_OK)
    }
    // Volver de Ajustes (ubicación, Bluetooth, app): la cadena sigue sola.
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
                "No pudimos abrir Ajustes. Ábrelos a mano: Ajustes de la tablet > " +
                    "Aplicaciones > Farmadon > Permisos, activa el permiso y vuelve."
            )
        }
    }

    fun abrirUbicacion() {
        try {
            launcherAjustes.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        } catch (e: Exception) {
            Log.w("MiImpresora", "No se pudo abrir Ubicación: ${e.message}")
            vm.mostrarError(
                "No pudimos abrir Ajustes. Ábrelos a mano: Ajustes > Ubicación, " +
                    "enciéndela y vuelve a tocar Buscar."
            )
        }
    }

    fun abrirBluetooth() {
        try {
            launcherAjustes.launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        } catch (e: Exception) {
            Log.w("MiImpresora", "No se pudo abrir Bluetooth: ${e.message}")
            vm.mostrarError(
                "No pudimos abrir el Bluetooth. Ábrelo a mano: Ajustes > Bluetooth, " +
                    "empareja tu impresora y vuelve a tocar Buscar."
            )
        }
    }

    fun despachar(a: AccionBuscar) {
        when (a) {
            is AccionBuscar.PedirPermisos ->
                try {
                    launcherPermisos.launch(a.permisos)
                } catch (e: Exception) {
                    Log.w("MiImpresora", "No se pudo pedir permiso: ${e.message}")
                    vm.mostrarError(
                        "No pudimos pedir el permiso: ${e.message}. " +
                            "Toca Buscar de nuevo para ir a Ajustes."
                    )
                }
            is AccionBuscar.EncenderBluetooth ->
                try {
                    launcherEncenderBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (e: Exception) {
                    Log.w("MiImpresora", "No se pudo pedir encender BT: ${e.message}")
                    vm.onVentanaBtNoAbrible(
                        "No pudimos abrir la ventana para encender el Bluetooth: " +
                            "${e.message}. Enciéndelo a mano en Ajustes > Bluetooth y toca Buscar."
                    )
                }
            is AccionBuscar.EncenderUbicacion -> abrirUbicacion()
            is AccionBuscar.AbrirAjustesApp -> abrirAjustesApp()
            is AccionBuscar.AbrirAjustesBluetooth -> abrirBluetooth()
            else -> {}
        }
    }

    // Única puerta: lo que la cadena pida abrir se ejecuta aquí, ya con todos
    // los lanzadores declarados, y se consume una sola vez (sin repetir
    // ventanas ni provocar bucles).
    LaunchedEffect(accionPorAbrir.value) {
        val porAbrir = accionPorAbrir.value ?: return@LaunchedEffect
        accionPorAbrir.value = null
        despachar(porAbrir)
    }

    // El descubrimiento vive en datos (flow con tope y limpieza propios).
    // Aquí solo se escucha mientras la bandera está arriba. El finally
    // garantiza que la bandera se suelte aunque el flujo muera raro:
    // nadie queda en "Buscando…" para siempre.
    LaunchedEffect(ui.buscando) {
        if (!ui.buscando) return@LaunchedEffect
        try {
            DescubrimientoBt.observar(context).collect { evento ->
                when (evento) {
                    is DescubrimientoBt.Evento.Hallado ->
                        vm.onEquipoEncontrado(evento.equipo.mac, evento.equipo.nombre)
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

    val fondo by animateColorAsState(
        if (ui.configurada) FDColors.Primary.copy(alpha = 0.04f) else FDColors.InputBackground,
        label = "fondoImpresora"
    )
    val borde by animateColorAsState(
        if (ui.configurada) FDColors.Primary.copy(alpha = 0.35f) else FDColors.Border.copy(alpha = 0.6f),
        label = "bordeImpresora"
    )
    val mostrarLista = ui.buscando || ui.equipos.isNotEmpty()

    Surface(
        shape = FDShapes.Medium,
        color = fondo,
        border = BorderStroke(1.dp, borde),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = FDSpacing.lg, vertical = FDSpacing.md)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
        ) {
            EncabezadoMiImpresora(ui.nombreMio, ui.configurada)

            AnimatedVisibility(
                visible = ui.configurada,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)) {
                    SelectorPapel(ui.anchoMm, onAncho = vm::cambiarAncho)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = vm::pedirLiberar,
                            modifier = Modifier.weight(1f)
                        ) { Text("Dejar de usar") }
                        Button(
                            onClick = { despachar(vm.alTocarBuscar()) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Cambiar") }
                    }
                    // Comprobar es acción real: habla por Bluetooth ahora mismo
                    // e informa la verdad. También es el reintento manual.
                    OutlinedButton(
                        onClick = vm::probarImpresora,
                        enabled = !ui.probando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (ui.probando) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Comprobando…")
                        } else {
                            Text("Probar conexión")
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !ui.configurada,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                BotonBuscar(ui.buscando, ui.procesandoMac == null) {
                    despachar(vm.alTocarBuscar())
                }
            }

            AnimatedVisibility(
                visible = mostrarLista,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)) {
                    AnimatedVisibility(visible = ui.buscando) {
                        FilaBuscando(onDetener = vm::detenerBusqueda)
                    }
                    if (ui.equipos.isEmpty() && !ui.buscando) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "No encontramos ninguna cerca.",
                                style = FDType.Caption, color = FDColors.TextSecondary
                            )
                            Text(
                                "1) Encendida con papel · 2) Luz azul parpadeando · " +
                                    "3) A menos de 3 metros · 4) Emparejada en Ajustes Bluetooth.",
                                style = FDType.Caption, color = FDColors.TextSecondary,
                                lineHeight = FDType.Caption.lineHeight
                            )
                            TextButton(onClick = { despachar(AccionBuscar.AbrirAjustesBluetooth) }) {
                                Text("Abrir Ajustes Bluetooth")
                            }
                        }
                    }
                    ui.equipos.forEach { d ->
                        FilaEquipo(
                            equipo = d,
                            duenaDesc = ui.duenaDe(d.mac),
                            enProceso = ui.procesandoMac == d.mac,
                            bloqueado = ui.procesandoMac != null,
                            esAdmin = ui.esAdmin,
                            onUsar = { vm.usarAqui(d.mac) },
                            onLiberarAdmin = { vm.liberarAdmin(d.mac) }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !ui.mensaje.isNullOrBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                BannerAviso(ui.mensaje.orEmpty(), ui.esError)
            }

            // Puerta del siguiente paso (R3/R15): si falta permiso, ubicación o
            // emparejar —o si la ventana de encendido no se pudo abrir o se
            // canceló— el botón lleva directo. Nunca texto sin puerta.
            val pendiente = ui.pendiente
            AnimatedVisibility(
                visible = pendiente != null &&
                    pendiente != AccionBuscar.Lista &&
                    pendiente != AccionBuscar.SinBluetooth,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                OutlinedButton(
                    onClick = { despachar(vm.alTocarBuscar()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        when (pendiente) {
                            is AccionBuscar.PedirPermisos -> "Seguir: dar permiso"
                            is AccionBuscar.EncenderBluetooth -> "Seguir: encender Bluetooth"
                            is AccionBuscar.EncenderUbicacion -> "Seguir: encender Ubicación"
                            is AccionBuscar.AbrirAjustesApp -> "Seguir: abrir Ajustes"
                            is AccionBuscar.AbrirAjustesBluetooth -> "Ver cómo emparejar"
                            else -> "Seguir"
                        }
                    )
                }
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
