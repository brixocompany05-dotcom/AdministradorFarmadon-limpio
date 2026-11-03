package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddressPickerDialog(
    onAddressSelected: (String, Double?, Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Address>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isLocating by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val geocoder = remember { Geocoder(context, Locale("es", "PE")) }
    val colores = TokensFarmadon.colores
    val s = recordarMedidaAdaptativa()

    val locationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    var onPermissionGrantedAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onPermissionGrantedAction?.invoke()
        }
    }

    fun obtenerUbicacionActual() {
        if (isLocating) return
        
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            onPermissionGrantedAction = { obtenerUbicacionActual() }
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            return
        }

        isLocating = true
        scope.launch {
            try {
                val location = locationClient.lastLocation.await()
                if (location != null) {
                    withContext(Dispatchers.IO) {
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                geocoder.getFromLocation(location.latitude, location.longitude, 1) { addresses ->
                                    if (addresses.isNotEmpty()) {
                                        val addr = addresses[0]
                                        scope.launch {
                                            onAddressSelected(addr.getAddressLine(0), addr.latitude, addr.longitude)
                                        }
                                    }
                                    isLocating = false
                                }
                            } else {
                                @Suppress("DEPRECATION")
                                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                                if (!addresses.isNullOrEmpty()) {
                                    val addr = addresses[0]
                                    onAddressSelected(addr.getAddressLine(0), addr.latitude, addr.longitude)
                                }
                                isLocating = false
                            }
                        } catch (e: Exception) {
                            Log.w("FARMADON_UI", "Geocoding falló: ${e.message}")
                            isLocating = false
                        }
                    }
                } else {
                    isLocating = false
                    Toast.makeText(context, "No se pudo obtener la ubicación actual. Verifica tu GPS.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.w("FARMADON_UI", "Error ubicación: ${e.message}")
                isLocating = false
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(50)
        focusRequester.requestFocus()
    }

    LaunchedEffect(query) {
        if (query.length > 3) {
            delay(600)
            isSearching = true
            
            withContext(Dispatchers.IO) {
                try {
                    val lowerLeftLat = -18.35
                    val lowerLeftLon = -81.33
                    val upperRightLat = -0.03
                    val upperRightLon = -68.65

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        geocoder.getFromLocationName(
                            query,
                            15,
                            lowerLeftLat, 
                            lowerLeftLon, 
                            upperRightLat, 
                            upperRightLon
                        ) { addresses ->
                            results = addresses
                            isSearching = false
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        val addresses = geocoder.getFromLocationName(
                            query, 
                            15, 
                            lowerLeftLat, 
                            lowerLeftLon, 
                            upperRightLat, 
                            upperRightLon
                        )
                        results = addresses ?: emptyList()
                        isSearching = false
                    }
                } catch (e: Exception) {
                    Log.w("FARMADON_UI", "Búsqueda dirección falló: ${e.message}", e)
                    isSearching = false
                }
            }
        } else {
            results = emptyList()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        // Regla "Bloquear Teclado": este diálogo tampoco abre el teclado si está activada.
        AplicarBloqueoTecladoVentana()
        Surface(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(0.85f)
                .padding(vertical = 24.dp)
                .imePadding(),
            color = colores.cardBase,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, colores.cardBorde),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .heightIn(max = 450.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Buscar dirección",
                        style = TokensFarmadon.tipografia.titulo3.copy(fontSize = 17.sp),
                        color = colores.textoPrincipal
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, null, tint = colores.textoTerciario, modifier = Modifier.size(20.dp))
                    }
                }

                CampoBusquedaDireccion(
                    query = query,
                    onQuery = { query = it },
                    focusRequester = focusRequester,
                    s = s
                )

                if (isSearching || isLocating) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colores.textoPrincipal)
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilaUbicacionActual(isLocating = isLocating) { obtenerUbicacionActual() }
                    }

                    items(results) { address ->
                        FilaResultadoDireccion(
                            address = address,
                            query = query
                        ) { addr ->
                            onAddressSelected(
                                addr.getAddressLine(0),
                                addr.latitude,
                                addr.longitude
                            )
                        }
                    }
                }
                
                if (results.isEmpty() && !isSearching && query.length > 3) {
                    ContenidoSinResultados(query = query) { texto ->
                        onAddressSelected(texto, null, null)
                    }
                }
            }
        }
    }
}
