package com.app.administradorfarmadon.soporte.modelo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Codificador y compactador único de capturas de soporte para Firestore.
 *
 * Centraliza la optimización de peso y el formato estándar Data URI (`data:image/jpeg;base64,...`)
 * para que Farmadon y BrixoPanel compartan un mismo contrato sin depender de buckets externos
 * y manteniendo cada documento muy por debajo del límite de 1 MiB de Firestore.
 */
object SoporteImagenCodec {

    /** Límite estricto de bytes comprimidos por captura almacenada en Firestore (~160 KB binario ≈ ~215 KB texto). */
    const val MAX_BYTES_FIRESTORE: Int = 160 * 1024

    /** Límite máximo aceptado de la cadena `archivoUrl` en documento Firestore (protege el techo de 1 MiB). */
    const val MAX_LARGO_URL_FIRESTORE: Int = 350_000

    private const val PREFIJO_DATA_URI_JPEG = "data:image/jpeg;base64,"

    /**
     * Compacta una imagen JPEG/PNG cruda hasta cumplir [MAX_BYTES_FIRESTORE] bytes
     * manteniendo legibilidad en tablet y escritorio.
     *
     * @param bytesCrudos Arreglo original de la captura.
     * @return [Result.success] con el JPEG optimizado, o [Result.failure] con causa clara.
     */
    fun compactarParaFirestore(bytesCrudos: ByteArray): Result<ByteArray> {
        if (bytesCrudos.isEmpty()) {
            return Result.failure(IllegalArgumentException("La captura de pantalla está vacía."))
        }
        val bitmapBase = BitmapFactory.decodeByteArray(bytesCrudos, 0, bytesCrudos.size)
            ?: return Result.failure(IllegalArgumentException("No se pudo interpretar la imagen capturada."))

        return try {
            val intentos = listOf(
                960 to 72,
                960 to 56,
                720 to 60,
                720 to 46,
                560 to 40
            )
            var mejorResultado: ByteArray? = null
            for ((maxAncho, calidad) in intentos) {
                val escalado = escalarProporcional(bitmapBase, maxAncho)
                val bytesSalida = ByteArrayOutputStream().use { out ->
                    escalado.compress(Bitmap.CompressFormat.JPEG, calidad, out)
                    out.toByteArray()
                }
                if (escalado !== bitmapBase) {
                    escalado.recycle()
                }
                mejorResultado = bytesSalida
                if (bytesSalida.size <= MAX_BYTES_FIRESTORE) {
                    return Result.success(bytesSalida)
                }
            }
            val ultimo = mejorResultado
            if (ultimo != null && ultimo.size <= MAX_BYTES_FIRESTORE) {
                Result.success(ultimo)
            } else {
                Result.failure(
                    IllegalStateException("La captura supera el tamaño permitido para enviarse sin Storage.")
                )
            }
        } finally {
            bitmapBase.recycle()
        }
    }

    /**
     * Convierte bytes JPEG compactos a un Data URI estándar listo para Firestore, Android y Web.
     */
    fun aDataUriJpeg(bytesCompactos: ByteArray): String =
        PREFIJO_DATA_URI_JPEG + Base64.encodeToString(bytesCompactos, Base64.NO_WRAP)

    /**
     * Indica si [url] corresponde a una imagen embebida en Data URI (`data:image/...`).
     */
    fun esDataUriImagen(url: String): Boolean =
        url.trim().startsWith("data:image", ignoreCase = true)

    /**
     * Decodifica un Data URI de imagen a [Bitmap], o devuelve `null` si está vacío o corrupto.
     */
    fun decodificarDataUri(dataUri: String): Bitmap? {
        if (!esDataUriImagen(dataUri)) return null
        val indiceBase64 = dataUri.indexOf("base64,", ignoreCase = true)
        if (indiceBase64 < 0) return null
        val payload = dataUri.substring(indiceBase64 + "base64,".length).trim()
        if (payload.isEmpty()) return null
        return try {
            val decoded = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun escalarProporcional(origen: Bitmap, maxAncho: Int): Bitmap {
        if (origen.width <= maxAncho) return origen
        val ratio = maxAncho.toFloat() / origen.width.toFloat()
        val alto = (origen.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(origen, maxAncho, alto, true)
    }
}
