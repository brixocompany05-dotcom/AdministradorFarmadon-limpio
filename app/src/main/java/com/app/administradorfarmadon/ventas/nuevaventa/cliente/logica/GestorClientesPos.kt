package com.app.administradorfarmadon.ventas.nuevaventa.cliente.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.compartido.datos.ApiDocumentosPeru
import com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc
import com.app.administradorfarmadon.configuracion.pos.modelo.PosDocumentoConfig
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.ResultadoDocUi

/**
 * Módulo de clientes del POS: valida el documento contra EL PAÍS DE LA FARMACIA
 * (R16, puerta CatalogoPaises), consulta el padrón que corresponda y auto-guarda.
 * Perú conserva padrón RENIEC/SUNAT y dígito RUC; el resto usa su catálogo.
 */
object GestorClientesPos {

    /** País vigente en mayúsculas ("" = legado: reglas Perú por compatibilidad). */
    private fun paisVigente(): String = try {
        SessionManager.paisIso.trim().uppercase()
    } catch (_: Exception) { "" }

    /** ¿Rigen las reglas fiscales peruanas (padrón + dígito RUC)? Solo PE o legado. */
    private fun esPeru(pais: String = paisVigente()): Boolean = pais.isBlank() || pais == "PE"

    /**
     * Determina si un cliente corresponde al cliente genérico sin comprobante nominativo.
     */
    fun esClienteGenerico(c: ClienteDeVenta): Boolean {
        if (c.tipoDocumento == "NINGUNO") return true
        val n = c.nombre.trim()
        return n.isBlank() ||
                n.equals("Consumidor Final", ignoreCase = true) ||
                n.equals("Cliente General", ignoreCase = true)
    }

    /**
     * Determina si un cliente tiene documento y nombre real registrado.
     */
    fun esClienteReal(c: ClienteDeVenta): Boolean {
        if (c.tipoDocumento == "NINGUNO") return false
        val n = c.nombre.trim()
        return n.isNotBlank() &&
                !n.equals("Consumidor Final", ignoreCase = true) &&
                !n.equals("Cliente General", ignoreCase = true)
    }

    /**
     * Consulta el documento en el directorio local o en el padrón nacional que
     * corresponda al país (Perú: RENIEC/SUNAT; resto: solo directorio + manual).
     * Buscar nunca escribe en la base de datos (solo lectura).
     */
    suspend fun consultarDocumento(
        tipo: String,
        numero: String,
        directorioClientes: List<ClienteFarmacia>
    ): ResultadoDocUi {
        val pais = paisVigente()
        val numLimpio = CatalogoPaises.normalizarDocumento(pais, numero).trim()
        val tipoNorm = tipo.trim().uppercase()

        if (numLimpio.isBlank()) {
            return ResultadoDocUi.Error(tipo = tipoNorm, numero = "", mensaje = "El número de documento está vacío.")
        }

        // Formato según país por la puerta única (Perú: DNI 8/RUC 11; resto: su catálogo).
        if (!PosDocumentoConfig.validaFormatoDocumento(tipoNorm, numLimpio, pais)) {
            return ResultadoDocUi.Error(
                tipo = tipoNorm.ifBlank { tipo },
                numero = numLimpio,
                mensaje = PosDocumentoConfig.mensajeFormatoDocumento(pais)
            )
        }

        // 1. Verificar si ya existe en el directorio local de la farmacia
        val existente = directorioClientes.firstOrNull {
            CatalogoPaises.normalizarDocumento(pais, it.numeroDocumento) == numLimpio
        }
        if (existente != null) {
            return ResultadoDocUi.Encontrado(
                tipo = existente.tipoDocumento,
                numero = existente.numeroDocumento,
                nombreCompleto = existente.nombre,
                direccion = existente.direccion,
                esDeDirectorio = true
            )
        }

        // 2. Padrón oficial solo donde existe (Perú). Fuera: registro manual con nombre.
        if (!esPeru(pais)) {
            return ResultadoDocUi.Error(
                tipo = tipoNorm.ifBlank { CatalogoPaises.tipoSugerido(pais, numLimpio) },
                numero = numLimpio,
                mensaje = "No está en tu directorio. Regístralo manual con su nombre para venderle."
            )
        }
        return when (val res = ApiDocumentosPeru.consultar(tipoNorm.ifBlank { tipo }, numLimpio)) {
            is ResultadoConsultaDoc.Encontrado -> {
                ResultadoDocUi.Encontrado(
                    tipo = res.tipo,
                    numero = res.numero,
                    nombreCompleto = res.nombreCompleto,
                    direccion = res.direccion,
                    esDeDirectorio = false
                )
            }
            is ResultadoConsultaDoc.NoEncontrado -> {
                ResultadoDocUi.Error(
                    tipo = tipo,
                    numero = numLimpio,
                    mensaje = "No se encontró el $tipo $numLimpio en el padrón nacional."
                )
            }
            is ResultadoConsultaDoc.SinToken -> {
                ResultadoDocUi.Error(
                    tipo = tipo,
                    numero = numLimpio,
                    mensaje = res.mensaje
                )
            }
            is ResultadoConsultaDoc.Error -> {
                ResultadoDocUi.Error(
                    tipo = tipo,
                    numero = numLimpio,
                    mensaje = "No pudimos consultar el padrón (${res.mensaje}). Intenta de nuevo o regístralo manual."
                )
            }
        }
    }

    /**
     * Valida y construye un cliente manual saneado con el documento de SU país.
     * El dígito verificador RUC solo rige en Perú (ley); fuera no se inventa.
     */
    fun validarClienteManual(
        tipo: String,
        numero: String,
        nombre: String,
        direccion: String = ""
    ): Result<ClienteDeVenta> {
        val pais = paisVigente()
        val numLimpio = CatalogoPaises.normalizarDocumento(pais, numero).trim()
        val nomLimpio = nombre.trim()
        if (nomLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("El nombre del cliente es obligatorio."))
        }

        val tipoNorm = if (tipo.isNotBlank()) tipo.trim().uppercase()
        else CatalogoPaises.tipoSugerido(if (esPeru(pais)) "PE" else pais, numLimpio)
        if (numLimpio.isNotBlank()) {
            // Formato nacional publicado (ficha PUBLICADA o legado explícito).
            val ok = com.app.administradorfarmadon.compartido.logica.ConfigNacional.validaDocumento(tipoNorm, numLimpio, pais)
            if (!ok) {
                val detalle = "El documento debe ser ${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(pais)}."
                return Result.failure(IllegalArgumentException(detalle))
            }
        }

        if (tipoNorm == "RUC" && numLimpio.length == 11 && esPeru(pais) && !PosDocumentoConfig.esRucValido(numLimpio)) {
            return Result.failure(IllegalArgumentException("El RUC no pasa la verificación (dígito verificador inválido)."))
        }

        return Result.success(
            ClienteDeVenta(
                tipoDocumento = if (numLimpio.isBlank()) "NINGUNO" else tipoNorm,
                numeroDocumento = numLimpio,
                nombre = nomLimpio,
                direccion = direccion.trim(),
                clienteId = numLimpio
            )
        )
    }

    /**
     * Guarda la ficha de cliente en el directorio de la farmacia si es un cliente real y válido.
     */
    suspend fun guardarClienteEnDirectorio(
        clientesRepository: ClientesRepository,
        cliente: ClienteDeVenta,
        creadoPor: String
    ): Result<Unit> {
        // Misma normalización que la consulta (R16): la K del RUT no se pierde,
        // o el directorio duplicaría al cliente en cada venta.
        val numLimpio = CatalogoPaises.normalizarDocumento(paisVigente(), cliente.numeroDocumento).trim()
        val nomLimpio = cliente.nombre.trim()
        val tipoLimpio = cliente.tipoDocumento.trim().uppercase()

        if (tipoLimpio != "NINGUNO" && numLimpio.isNotBlank() && nomLimpio.isNotBlank() &&
            !nomLimpio.equals("Consumidor Final", ignoreCase = true)
        ) {
            val ficha = ClienteFarmacia(
                id = numLimpio,
                tipoDocumento = tipoLimpio,
                numeroDocumento = numLimpio,
                nombre = nomLimpio,
                direccion = cliente.direccion.trim(),
                creadoPor = creadoPor
            )
            return clientesRepository.guardarCliente(ficha).map { }
        }
        return Result.success(Unit)
    }
}
