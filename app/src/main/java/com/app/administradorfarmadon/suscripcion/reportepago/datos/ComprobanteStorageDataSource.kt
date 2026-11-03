package com.app.administradorfarmadon.suscripcion.reportepago.datos

import android.net.Uri
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Fuente de datos especializada para la persistencia física de comprobantes de pago en Firebase Storage.
 * Aísla completamente la infraestructura de almacenamiento del resto de la lógica de negocio.
 */
class ComprobanteStorageDataSource(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    /**
     * Sube un archivo de comprobante si es un URI local del dispositivo.
     * Si ya es una URL remota de descarga (HTTP/HTTPS), la preserva tal cual sin re-subir.
     * Si el URI es nulo, devuelve cadena vacía.
     */
    suspend fun subirComprobanteSiEsNecesario(
        clienteId: String,
        numeroOperacion: String,
        uri: Uri?
    ): String {
        if (uri == null) return ""
        val uriStr = uri.toString()
        if (uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
            return uriStr
        }
        val fileId = UUID.randomUUID().toString()
        val opLimpia = numeroOperacion.trim().ifBlank { "voucher" }
        val storageRef = storage.reference
            .child("comprobantes_pago")
            .child(clienteId)
            .child("${fileId}_${opLimpia}.jpg")
        storageRef.putFile(uri).await()
        return storageRef.downloadUrl.await().toString()
    }
}
