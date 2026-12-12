package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import java.text.Normalizer
import java.util.Locale

/** Campo de Farmadon al que puede apuntar una columna del archivo del cliente. */
enum class CampoImportacion(val etiqueta: String) {
    NOMBRE("Nombre"),
    CODIGO("Código de barras"),
    PRECIO("Precio de venta"),
    CATEGORIA("Categoría"),
    LABORATORIO("Laboratorio"),
    PRINCIPIO_ACTIVO("Principio activo"),
    PRESENTACION("Presentación"),
    EMPAQUE("Envase"),
    CONTENIDO("Cantidad del envase"),
    UNIDAD("Unidad"),
    EXISTENCIA("Cantidad en stock"),
    LOTE("Lote"),
    VENCIMIENTO("Vencimiento"),
    COSTO("Costo"),
    PROVEEDOR("Proveedor"),
    NO_USAR("No usar")
}

/**
 * Una fila del archivo ya interpretada con el mapeo elegido.
 *
 * @param numeroLinea Posición de la fila en el archivo (1-based entre datos).
 * @param nombre Nombre tal como vino en la fila.
 * @param codigoBarras Código de barras, si la columna mapeada lo traía.
 * @param precioVenta Precio de la fila, o null si vino sin precio.
 * @param categoriaNombre Categoría de la fila, si la traía.
 * @param laboratorio Laboratorio de la fila, si la traía.
 * @param valida true si la fila puede crearse tal como está.
 * @param motivo Por qué no puede crearse; vacío cuando [valida] es true.
 */
data class FilaImportacionLista(
    val numeroLinea: Int,
    val nombre: String,
    val codigoBarras: String = "",
    val precioVenta: Double? = null,
    /** Precio tal como vino en el archivo (editable en la revisión). */
    val precioCrudo: String = "",
    /**
     * Código completo cuando el archivo trajo el código en notación
     * científica («7.75E+12», típico de Excel ajeno): la pantalla ofrece
     * «Usar …» y al tocarlo la fila se corrige y se revalida.
     */
    val codigoSugerido: String = "",
    val categoriaNombre: String = "",
    val laboratorio: String = "",
    val principioActivo: String = "",
    val empaque: String = "Unidad",
    val contenido: String = "1",
    val unidad: String = "Und",
    /** Cantidad en stock que trae el Excel, si la trae (null = no entró stock). */
    val cantidadStock: Double? = null,
    val cantidadStockCruda: String = "",
    val lote: String = "",
    /** Vencimiento ya normalizado a MM/AAAA (vacío si no vino o no se entendió). */
    val vencimiento: String = "",
    val costo: Double? = null,
    val costoCrudo: String = "",
    /** Proveedor tal como vino en el Excel (se cruza por nombre con la agenda al crear). */
    val proveedorCrudo: String = "",
    /**
     * Aviso (no error) cuando el Excel trae cantidad pero el stock no puede
     * entrar (falta lote/vencimiento o ya venció): el producto sí se crea,
     * sin stock, y la ficha lo muestra para corregirlo si se quiere.
     */
    val avisoStock: String = "",
    val valida: Boolean,
    val motivo: String = ""
)

/**
 * Interpreta el archivo del cliente (Excel o CSV ya leído en filas) con el
 * mapeo de columnas que la persona confirmó, y también la lista pegada de
 * toda la vida (nombre ; código ; precio ; categoría por línea).
 *
 * La revisión es honesta antes de crear nada: nombre vacío, precio no
 * numérico, repetido en el propio archivo o ya existente en la sede quedan
 * marcados con su motivo y nunca llegan a la puerta de creación. Las
 * columnas no mapeadas simplemente no entran: nunca rompen la importación.
 */
object ImportacionListaContrato {

    private val separadores = listOf(';', '|', '\t', ',')

    /** Campos crudos de una fila antes de validar. */
    private data class CamposCrudos(
        val nombre: String,
        val codigo: String,
        val precioCrudo: String,
        val categoria: String,
        val laboratorio: String,
        val principio: String,
        val empaque: String,
        val contenido: String,
        val unidad: String,
        val cantidadStockCruda: String,
        val lote: String,
        val vencimientoCrudo: String,
        val costoCrudo: String,
        val proveedorCrudo: String
    )

    /**
     * Propone a qué campo apunta cada encabezado del cliente por sinónimos
     * («Rubro» → Categoría, «EAN» → Código…). Solo el primer encabezado que
     * reclame un campo lo recibe; el resto queda en [CampoImportacion.NO_USAR].
     *
     * @param encabezados Primera fila del archivo, tal como vino.
     * @return Campo sugerido por columna, en el mismo orden.
     */
    fun sugerirCampos(encabezados: List<String>): List<CampoImportacion> {
        val asignados = mutableSetOf<CampoImportacion>()
        return encabezados.map { encabezado ->
            val sugerido = campoSugerido(encabezado)
            if (sugerido != CampoImportacion.NO_USAR && asignados.add(sugerido)) {
                sugerido
            } else {
                CampoImportacion.NO_USAR
            }
        }
    }

    /**
     * Busca la fila de títulos entre las primeras filas del archivo. Los
     * Excel de otros programas suelen traer el título de la empresa o del
     * reporte arriba («DISTRIBUIDORA X — INVENTARIO») y los encabezados
     * recién en la fila 3 o 4: esas filas previas no son productos.
     *
     * @param filas Filas del archivo tal como vinieron.
     * @return Índice de la fila de títulos, o -1 si ninguna lo parece.
     */
    fun buscarIndiceEncabezado(filas: List<List<String>>): Int {
        var mejorIndice = -1
        var mejorPuntaje = 0
        filas.take(10).forEachIndexed { indice, fila ->
            if (fila.size < 2) return@forEachIndexed
            val claves = fila.map { normalizarClave(it) }
            val noVacias = claves.filter { it.isNotBlank() }
            val generico = noVacias.isNotEmpty() && noVacias.all { TITULO_GENERICO.matches(it) }
            val camposDistintos = sugerirCampos(fila).count { it != CampoImportacion.NO_USAR }
            val puntaje = when {
                generico -> 2
                camposDistintos >= 2 -> camposDistintos
                claves.firstOrNull() in TITULOS_PRIMERA_COLUMNA && camposDistintos >= 1 -> 2
                else -> 0
            }
            if (puntaje > mejorPuntaje) {
                mejorPuntaje = puntaje
                mejorIndice = indice
            }
        }
        return if (mejorPuntaje >= 2) mejorIndice else -1
    }

    /** true si la fila parece el encabezado del archivo y no un producto. */
    fun pareceEncabezado(fila: List<String>): Boolean {
        if (fila.size < 2) return false
        val claves = fila.map { normalizarClave(it) }
        val noVacias = claves.filter { it.isNotBlank() }
        if (noVacias.isNotEmpty() && noVacias.all { TITULO_GENERICO.matches(it) }) return true
        val aciertos = claves.count { campoSugerido(it) != CampoImportacion.NO_USAR }
        val primeroEsTitulo = claves.firstOrNull() in TITULOS_PRIMERA_COLUMNA
        return aciertos >= 2 || primeroEsTitulo
    }

    /**
     * Sugerencia completa: primero por los títulos y, para lo que falte, por
     * el **contenido** de las columnas (así un Excel con títulos raros como
     * «Dato 1, Dato 2…» igual se entiende: la columna de precios se reconoce
     * porque trae números, la de códigos por sus dígitos largos y la del
     * nombre por su texto). La persona no mapea nada: solo confirma.
     *
     * @param encabezados Primera fila del archivo, tal como vino.
     * @param filasDatos Filas de datos para mirar el contenido (muestra).
     * @return Campo sugerido por columna, en el mismo orden.
     */
    fun sugerirCamposConContenido(
        encabezados: List<String>,
        filasDatos: List<List<String>>
    ): List<CampoImportacion> {
        val mapeo = sugerirCampos(encabezados).toMutableList()
        val muestra = filasDatos.take(50)

        fun asignarSiFalta(campo: CampoImportacion, indiceColumna: Int) {
            if (campo !in mapeo && indiceColumna in mapeo.indices &&
                mapeo[indiceColumna] == CampoImportacion.NO_USAR
            ) {
                mapeo[indiceColumna] = campo
            }
        }

        if (CampoImportacion.NOMBRE !in mapeo) {
            var mejorIndice = -1
            var mejorPuntaje = 0.0
            for (columna in mapeo.indices) {
                if (mapeo[columna] != CampoImportacion.NO_USAR) continue
                val textos = muestra.mapNotNull { fila ->
                    fila.getOrNull(columna)?.trim()?.takeIf { it.isNotBlank() && it.any(Char::isLetter) }
                }
                if (textos.size < muestra.size / 2) continue
                val puntaje = textos.sumOf { it.length } / textos.size.toDouble()
                if (puntaje > mejorPuntaje) {
                    mejorPuntaje = puntaje
                    mejorIndice = columna
                }
            }
            if (mejorIndice >= 0 && mejorPuntaje >= 6.0) {
                asignarSiFalta(CampoImportacion.NOMBRE, mejorIndice)
            }
        }
        if (CampoImportacion.CODIGO !in mapeo) {
            val columnaCodigos = mapeo.indices.firstOrNull { columna ->
                mapeo[columna] == CampoImportacion.NO_USAR && columnaPareceCodigos(muestra, columna)
            }
            if (columnaCodigos != null) asignarSiFalta(CampoImportacion.CODIGO, columnaCodigos)
        }
        if (CampoImportacion.PRECIO !in mapeo) {
            val columnaPrecios = mapeo.indices.firstOrNull { columna ->
                mapeo[columna] == CampoImportacion.NO_USAR && columnaParecePrecios(muestra, columna)
            }
            if (columnaPrecios != null) asignarSiFalta(CampoImportacion.PRECIO, columnaPrecios)
        }
        return mapeo
    }

    /**
     * Funde la propuesta de la IA con el mapeo determinístico ya calculado.
     * Regla dura: lo que el código local ya entendió con confianza **nunca**
     * lo pisa la IA; la IA solo rellena huecos, un campo solo puede tener
     * una columna y una propuesta con otro tamaño se descarta entera. La IA
     * propone; esta función dispone.
     *
     * @param base Mapeo determinístico (títulos + contenido).
     * @param propuesta Mapeo sugerido por la IA, por columna.
     * @return Mapeo final, del mismo tamaño que [base].
     */
    fun fusionarPropuestaIa(
        base: List<CampoImportacion>,
        propuesta: List<CampoImportacion>
    ): List<CampoImportacion> {
        if (propuesta.size != base.size) return base
        val asignados = base.filter { it != CampoImportacion.NO_USAR }.toMutableSet()
        return base.mapIndexed { indice, actual ->
            val sugerido = propuesta[indice]
            when {
                actual != CampoImportacion.NO_USAR -> actual
                sugerido != CampoImportacion.NO_USAR && asignados.add(sugerido) -> sugerido
                else -> CampoImportacion.NO_USAR
            }
        }
    }

    /**
     * Revalida una fila editada a mano en la revisión (pantalla completa):
     * la misma honestidad del análisis inicial, contra las demás filas y
     * contra lo que ya existe en la sede. Editar un campo puede volver
     * válida una fila saltada (ej. corregir el precio «consultar»).
     *
     * @param fila Fila con los valores ya editados por la persona.
     * @param otras Resto de filas de la lista (sin la editada).
     * @param nombresExistentes Nombres que ya viven en la sede.
     * @param codigosExistentes Códigos que ya viven en la sede.
     * @return La fila con presentación normalizada y su veredicto al día.
     */
    fun revalidarFila(
        fila: FilaImportacionLista,
        otras: List<FilaImportacionLista>,
        nombresExistentes: Set<String>,
        codigosExistentes: Set<String>,
        permitirUnidadPorDefecto: Boolean = true
    ): FilaImportacionLista {
        val empaqueFinal = empaqueCanonico(fila.empaque)
        // Al editar a mano manda la regla del alta: si la unidad quedó
        // vacía (envase nuevo incompatible), no se autoelige otra: la
        // persona la elige del selector filtrado por compatibilidad.
        val unidadFinal = if (permitirUnidadPorDefecto) {
            unidadCanonica(fila.unidad, empaqueFinal)
        } else {
            CatalogoEmpaques.normalizarUnidad(fila.unidad)
        }
        val contenidoFinal = CatalogoEmpaques.normalizarCantidad(
            fila.contenido.ifBlank { "1" },
            unidadFinal
        )
        val precio = parsearPrecio(fila.precioCrudo)
        val claveNombre = normalizarClave(fila.nombre)
        val codigo = CodigoBarraHelper.limpiar(fila.codigoBarras)
        val tripleActual = "$empaqueFinal|$contenidoFinal|$unidadFinal"
        val loteClave = normalizarClave(fila.lote)
        val nombreDuplicado = claveNombre.isNotBlank() && otras.any { otra ->
            if (normalizarClave(otra.nombre) != claveNombre ||
                normalizarClave(otra.lote) != loteClave
            ) {
                false
            } else {
                val empaqueOtra = empaqueCanonico(otra.empaque)
                val unidadOtra = unidadCanonica(otra.unidad, empaqueOtra)
                val contenidoOtra = CatalogoEmpaques.normalizarCantidad(
                    otra.contenido.ifBlank { "1" },
                    unidadOtra
                )
                "$empaqueOtra|$contenidoOtra|$unidadOtra" == tripleActual
            }
        }
        val codigoDuplicado = codigo.isNotBlank() && otras.any { otra ->
            CodigoBarraHelper.limpiar(otra.codigoBarras) == codigo &&
                normalizarClave(otra.lote) == loteClave
        }
        val nombreSede = nombresExistentes.any { normalizarClave(it) == claveNombre && claveNombre.isNotBlank() }
        val codigoSede = codigo.isNotBlank() &&
            codigosExistentes.any { CodigoBarraHelper.limpiar(it) == codigo }
        val codigoSugerido = codigoEnNotacionCientifica(codigo).orEmpty()
        val problemaLongitudCodigo = CodigoBarraHelper.problemaDeLongitud(codigo)
        val cantidadStockCrudaRaw = parsearPrecio(fila.cantidadStockCruda)
            ?.takeIf { it > 0.0 }
        val costoUnitario = parsearPrecio(fila.costoCrudo)
        val vencimientoNormalizado = normalizarVencimiento(fila.vencimiento)
        val avisoStock = avisoStockSiNoEntra(
            cantidadCruda = cantidadStockCrudaRaw,
            lote = fila.lote,
            vencimientoNormalizado = vencimientoNormalizado
        )
        val cantidadStock = if (avisoStock.isNotBlank()) null else cantidadStockCrudaRaw
        val motivo = when {
            fila.nombre.isBlank() -> "Sin nombre en esta fila."
            !fila.nombre.any { it.isLetter() } ->
                "Ese nombre parece un número, no un producto."
            esFilaDeTotal(claveNombre) -> "Parece el total del archivo, no un producto."
            fila.precioCrudo.isNotBlank() &&
                (precio == null || precioCrudoTieneLetras(fila.precioCrudo)) ->
                "El precio «${fila.precioCrudo.trim()}» no se entiende."
            codigoSugerido.isNotBlank() ->
                "El código viene en notación científica: usa el número completo."
            problemaLongitudCodigo != null -> problemaLongitudCodigo
            fila.contenido.any { it.isLetter() } ->
                "La cantidad del envase «${fila.contenido.trim()}» trae letras: solo números."
            fila.cantidadStockCruda.isNotBlank() &&
                precioCrudoTieneLetras(fila.cantidadStockCruda) ->
                "La cantidad en stock «${fila.cantidadStockCruda.trim()}» trae letras: solo números."
            fila.costoCrudo.isNotBlank() && precioCrudoTieneLetras(fila.costoCrudo) ->
                "El costo «${fila.costoCrudo.trim()}» trae letras: solo números."
            fila.empaque.isNotBlank() && empaqueFinal.isBlank() ->
                "El envase «${fila.empaque.trim()}» no lo conocemos (Caja, Frasco, Blíster…)."
            fila.unidad.isNotBlank() && unidadFinal.isBlank() ->
                "La unidad «${fila.unidad.trim()}» no existe en Farmadon."
            fila.unidad.isBlank() && !permitirUnidadPorDefecto ->
                "Elige la unidad para este envase."
            contenidoFinal.isBlank() ->
                "La cantidad del envase «${fila.contenido.trim()}» no se entiende."
            unidadFinal.isNotBlank() &&
                !CatalogoEmpaques.combinaEnvaseYUnidad(empaqueFinal, unidadFinal) ->
                "«$empaqueFinal» no puede llevar «$unidadFinal»: elige otra unidad o envase."
            nombreDuplicado -> "Repetido en tu archivo."
            codigoDuplicado -> "Ese código se repite en tu archivo."
            nombreSede -> "Ya existe en tu inventario."
            codigoSede -> "Ese código ya existe en tu inventario."
            else -> ""
        }
        return fila.copy(
            codigoBarras = codigo,
            codigoSugerido = codigoSugerido,
            precioVenta = precio,
            empaque = empaqueFinal.ifBlank { "Unidad" },
            contenido = contenidoFinal.ifBlank { "1" },
            unidad = if (permitirUnidadPorDefecto) unidadFinal.ifBlank { "Und" } else unidadFinal,
            cantidadStock = cantidadStock,
            vencimiento = vencimientoNormalizado.orEmpty(),
            costo = costoUnitario,
            avisoStock = avisoStock,
            valida = motivo.isEmpty(),
            motivo = motivo
        )
    }

    private fun columnaParecePrecios(filas: List<List<String>>, columna: Int): Boolean {
        val valores = filas.mapNotNull { it.getOrNull(columna)?.trim()?.takeIf(String::isNotBlank) }
        if (valores.size < filas.size / 2) return false
        val numericos = valores.count { parsearPrecio(it) != null }
        return numericos >= (valores.size * 4 + 4) / 5 // ≥80 %
    }

    private fun columnaPareceCodigos(filas: List<List<String>>, columna: Int): Boolean {
        val valores = filas.mapNotNull { it.getOrNull(columna)?.trim()?.takeIf(String::isNotBlank) }
        if (valores.size < filas.size / 2) return false
        val codigos = valores.count { valor ->
            val limpio = valor.replace(" ", "")
            limpio.length >= 6 && limpio.all(Char::isDigit)
        }
        return codigos >= (valores.size * 4 + 4) / 5 // ≥80 %
    }

    /**
     * Interpreta las filas de datos con el mapeo confirmado.
     *
     * @param filas Filas de datos (sin encabezado), cada una tal como vino.
     * @param mapeo Campo Farmadon de cada columna, en orden.
     * @param nombresExistentes Nombres que ya viven en la sede.
     * @param codigosExistentes Códigos de barras que ya viven en la sede.
     * @return Filas en orden de aparición, con su veredicto de revisión.
     */
    fun desdeFilasCrudas(
        filas: List<List<String>>,
        mapeo: List<CampoImportacion>,
        nombresExistentes: Set<String>,
        codigosExistentes: Set<String>
    ): List<FilaImportacionLista> {
        val indicePorCampo = mutableMapOf<CampoImportacion, Int>()
        mapeo.forEachIndexed { indice, campo ->
            if (campo != CampoImportacion.NO_USAR && campo !in indicePorCampo) {
                indicePorCampo[campo] = indice
            }
        }
        fun valor(fila: List<String>, campo: CampoImportacion): String =
            indicePorCampo[campo]?.let { fila.getOrElse(it) { "" } }.orEmpty().trim()

        return construir(
            lineas = filas.mapIndexed { indice, fila -> (indice + 1) to fila },
            nombresExistentes = nombresExistentes,
            codigosExistentes = codigosExistentes
        ) { fila ->
            // La presentación combinada («Caja x 20 Tab») se parte sola; las
            // columnas separadas Envase/Cantidad/Unidad mandan sobre ella.
            val (empaquePresentacion, contenidoPresentacion, unidadPresentacion) =
                parsearPresentacion(valor(fila, CampoImportacion.PRESENTACION))
            CamposCrudos(
                nombre = valor(fila, CampoImportacion.NOMBRE),
                codigo = valor(fila, CampoImportacion.CODIGO),
                precioCrudo = valor(fila, CampoImportacion.PRECIO),
                categoria = valor(fila, CampoImportacion.CATEGORIA),
                laboratorio = valor(fila, CampoImportacion.LABORATORIO),
                principio = valor(fila, CampoImportacion.PRINCIPIO_ACTIVO),
                empaque = valor(fila, CampoImportacion.EMPAQUE).ifBlank { empaquePresentacion },
                contenido = valor(fila, CampoImportacion.CONTENIDO).ifBlank { contenidoPresentacion },
                unidad = valor(fila, CampoImportacion.UNIDAD).ifBlank { unidadPresentacion },
                cantidadStockCruda = valor(fila, CampoImportacion.EXISTENCIA),
                lote = valor(fila, CampoImportacion.LOTE),
                vencimientoCrudo = valor(fila, CampoImportacion.VENCIMIENTO),
                costoCrudo = valor(fila, CampoImportacion.COSTO),
                proveedorCrudo = valor(fila, CampoImportacion.PROVEEDOR)
            )
        }
    }

    /**
     * Interpreta la lista pegada de toda la vida: un producto por línea,
     * campos separados por `;`, `|`, tabulador o coma, en el orden
     * nombre ; código ; precio ; categoría.
     *
     * @param texto Lista cruda, un producto por línea.
     * @param nombresExistentes Nombres que ya viven en la sede.
     * @param codigosExistentes Códigos de barras que ya viven en la sede.
     * @return Filas en orden de aparición, con su veredicto de revisión.
     */
    fun analizar(
        texto: String,
        nombresExistentes: Set<String>,
        codigosExistentes: Set<String>
    ): List<FilaImportacionLista> {
        val utilidades = texto.lineSequence().mapIndexed { indice, cruda ->
            (indice + 1) to cruda
        }.filter { (_, cruda) -> cruda.isNotBlank() }.toList()
        val datos = utilidades.filterIndexed { posicion, (_, cruda) ->
            !(posicion == 0 && pareceEncabezado(partir(cruda)))
        }
        return construir(
            lineas = datos.map { (numero, cruda) -> numero to partir(cruda) },
            nombresExistentes = nombresExistentes,
            codigosExistentes = codigosExistentes
        ) { campos ->
            CamposCrudos(
                nombre = campos.getOrElse(0) { "" }.trim(),
                codigo = campos.getOrElse(1) { "" },
                precioCrudo = campos.getOrElse(2) { "" },
                categoria = campos.getOrElse(3) { "" },
                laboratorio = "",
                principio = "",
                empaque = "",
                contenido = "",
                unidad = "",
                cantidadStockCruda = "",
                lote = "",
                vencimientoCrudo = "",
                costoCrudo = "",
                proveedorCrudo = ""
            )
        }
    }

    private fun construir(
        lineas: List<Pair<Int, List<String>>>,
        nombresExistentes: Set<String>,
        codigosExistentes: Set<String>,
        extraer: (List<String>) -> CamposCrudos
    ): List<FilaImportacionLista> {
        val nombresSede = nombresExistentes.mapTo(mutableSetOf()) { normalizarClave(it) }
        val codigosSede = codigosExistentes.mapTo(mutableSetOf()) { CodigoBarraHelper.limpiar(it) }
        val nombresArchivo = mutableSetOf<String>()
        val codigosArchivo = mutableSetOf<String>()
        // Primera presentación vista por nombre+lote: el mismo producto
        // con otra presentación —y hasta con el mismo código, si el lote
        // es otro— no es repetido; entra como segunda presentación/lote
        // de la misma ficha. Solo se repite si coinciden nombre, lote y
        // presentación a la vez.
        val presentacionPorNombre = mutableMapOf<String, String>()

        return lineas.map { (numeroLinea, campos) ->
            val crudos = extraer(campos)
            val codigo = CodigoBarraHelper.limpiar(crudos.codigo)
            val precio = parsearPrecio(crudos.precioCrudo)
            val claveNombre = normalizarClave(crudos.nombre)
            val empaqueFinal = empaqueCanonico(crudos.empaque)
            val unidadFinal = unidadCanonica(crudos.unidad, empaqueFinal)
            val contenidoFinal = CatalogoEmpaques.normalizarCantidad(
                crudos.contenido.ifBlank { "1" },
                unidadFinal
            )
            val codigoSugerido = codigoEnNotacionCientifica(codigo).orEmpty()
            val problemaLongitudCodigo = CodigoBarraHelper.problemaDeLongitud(codigo)
            val cantidadStockCrudaRaw = parsearPrecio(crudos.cantidadStockCruda)
                ?.takeIf { it > 0.0 }
            val costoUnitario = parsearPrecio(crudos.costoCrudo)
            val vencimientoNormalizado = normalizarVencimiento(crudos.vencimientoCrudo)
            val avisoStock = avisoStockSiNoEntra(
                cantidadCruda = cantidadStockCrudaRaw,
                lote = crudos.lote,
                vencimientoNormalizado = vencimientoNormalizado
            )
            val cantidadStock = if (avisoStock.isNotBlank()) null else cantidadStockCrudaRaw
            val motivo = when {
                crudos.nombre.isBlank() -> "Sin nombre en esta fila."
                !crudos.nombre.any { it.isLetter() } ->
                    "Ese nombre parece un número, no un producto."
                esFilaDeTotal(claveNombre) -> "Parece el total del archivo, no un producto."
                crudos.precioCrudo.isNotBlank() &&
                    (precio == null || precioCrudoTieneLetras(crudos.precioCrudo)) ->
                    "El precio «${crudos.precioCrudo.trim()}» no se entiende."
                codigoSugerido.isNotBlank() ->
                    "El código viene en notación científica: usa el número completo."
                problemaLongitudCodigo != null -> problemaLongitudCodigo
                crudos.contenido.any { it.isLetter() } ->
                    "La cantidad del envase «${crudos.contenido.trim()}» trae letras: solo números."
                crudos.cantidadStockCruda.isNotBlank() &&
                    precioCrudoTieneLetras(crudos.cantidadStockCruda) ->
                    "La cantidad en stock «${crudos.cantidadStockCruda.trim()}» trae letras: solo números."
                crudos.costoCrudo.isNotBlank() && precioCrudoTieneLetras(crudos.costoCrudo) ->
                    "El costo «${crudos.costoCrudo.trim()}» trae letras: solo números."
                crudos.empaque.isNotBlank() && empaqueFinal.isBlank() ->
                    "El envase «${crudos.empaque.trim()}» no lo conocemos (Caja, Frasco, Blíster…)."
                crudos.unidad.isNotBlank() && unidadFinal.isBlank() ->
                    "La unidad «${crudos.unidad.trim()}» no existe en Farmadon."
                contenidoFinal.isBlank() ->
                    "La cantidad del envase «${crudos.contenido.trim()}» no se entiende."
                !CatalogoEmpaques.combinaEnvaseYUnidad(empaqueFinal, unidadFinal) ->
                    "«$empaqueFinal» no puede llevar «$unidadFinal»: elige otra unidad o envase."
                presentacionPorNombre[claveNombre + "|" + normalizarClave(crudos.lote)] ==
                    "$empaqueFinal|$contenidoFinal|$unidadFinal" ->
                    "Repetido en tu archivo."
                codigo.isNotBlank() &&
                    (codigo + "|" + normalizarClave(crudos.lote)) in codigosArchivo ->
                    "Ese código se repite en tu archivo."
                claveNombre in nombresSede -> "Ya existe en tu inventario."
                codigo.isNotBlank() && codigo in codigosSede ->
                    "Ese código ya existe en tu inventario."
                else -> ""
            }
            if (crudos.nombre.isNotBlank()) {
                nombresArchivo += claveNombre
                presentacionPorNombre.putIfAbsent(
                    claveNombre + "|" + normalizarClave(crudos.lote),
                    "$empaqueFinal|$contenidoFinal|$unidadFinal"
                )
            }
            if (codigo.isNotBlank()) {
                codigosArchivo += codigo + "|" + normalizarClave(crudos.lote)
            }

            FilaImportacionLista(
                numeroLinea = numeroLinea,
                nombre = crudos.nombre,
                codigoBarras = codigo,
                precioVenta = precio,
                precioCrudo = crudos.precioCrudo.trim(),
                codigoSugerido = codigoSugerido,
                categoriaNombre = crudos.categoria.trim(),
                laboratorio = crudos.laboratorio.trim(),
                principioActivo = crudos.principio.trim(),
                empaque = empaqueFinal.ifBlank { "Unidad" },
                contenido = contenidoFinal.ifBlank { "1" },
                unidad = unidadFinal.ifBlank { "Und" },
                cantidadStock = cantidadStock,
                cantidadStockCruda = crudos.cantidadStockCruda.trim(),
                lote = crudos.lote.trim(),
                vencimiento = vencimientoNormalizado.orEmpty(),
                costo = costoUnitario,
                costoCrudo = crudos.costoCrudo.trim(),
                proveedorCrudo = crudos.proveedorCrudo.trim(),
                avisoStock = avisoStock,
                valida = motivo.isEmpty(),
                motivo = motivo
            )
        }
    }

    /** Campo que sugiere un encabezado, o NO_USAR si no se reconoce. */
    private fun campoSugerido(encabezado: String): CampoImportacion {
        val clave = normalizarClave(encabezado)
        if (clave.isBlank()) return CampoImportacion.NO_USAR
        val plano = clave.replace(" ", "")
        // El costo jamás se confunde con el precio de venta: es su propio campo.
        if ("costo" in clave || "coste" in clave) return CampoImportacion.COSTO
        return when {
            // Códigos de otros software: interno, EAN, UPC, SKU, referencia…
            listOf(
                "codigodebarras", "codigointerno", "codigoproducto", "codigoarticulo",
                "codigo", "ean", "upc", "sku", "barras", "referencia"
            ).any { it in plano } ->
                CampoImportacion.CODIGO
            // PVP es el «precio de venta al público» de los sistemas de siempre.
            listOf("precio", "valor", "importe", "tarifa", "pvp").any { it in clave } ->
                CampoImportacion.PRECIO
            listOf(
                "categoria", "rubro", "grupo", "familia", "clase",
                "linea", "seccion", "departamento"
            ).any { it in clave } ->
                CampoImportacion.CATEGORIA
            listOf("laboratorio", "fabricante", "marca").any { it in clave } ->
                CampoImportacion.LABORATORIO
            listOf("principioactivo", "principio", "sustancia", "componente").any { it in plano } ->
                CampoImportacion.PRINCIPIO_ACTIVO
            "proveedor" in clave -> CampoImportacion.PROVEEDOR
            plano == "stock" || listOf(
                "existencia", "stockactual", "cantidadactual", "saldoactual", "existenciaactual"
            ).any { it in plano } -> CampoImportacion.EXISTENCIA
            "lote" in plano -> CampoImportacion.LOTE
            listOf("vencimiento", "vence", "expira").any { it in clave } ->
                CampoImportacion.VENCIMIENTO
            "presentacion" in clave -> CampoImportacion.PRESENTACION
            listOf(
                "contenidoneto", "contenido", "unidadespor", "cantidadpor",
                "unidadesxcaja", "cantidadxenvase", "unidadesporenvase"
            ).any { it in plano } -> CampoImportacion.CONTENIDO
            listOf("envase", "empaque").any { it in clave } -> CampoImportacion.EMPAQUE
            plano == "um" || listOf("unidadmedida", "unidad").any { it in plano } ->
                CampoImportacion.UNIDAD
            SINONIMOS_NOMBRE.any { it in clave } -> CampoImportacion.NOMBRE
            else -> CampoImportacion.NO_USAR
        }
    }

    /**
     * Parte una presentación combinada de otro software en sus tres piezas:
     * «Caja x 20 Tab» → (Caja, 20, Tab); «Botella 500 ml» → (Botella, 500,
     * ml); «Blíster» a secas → (Blíster, 1, unidad por defecto del envase).
     * Lo que no se reconoce queda vacío y lo completan las columnas
     * separadas o el valor por defecto honesto (Unidad · 1 · Und).
     *
     * @return Triple(envase, cantidad, unidad), en crudo normalizable.
     */
    fun parsearPresentacion(crudo: String): Triple<String, String, String> {
        val limpio = crudo.trim()
        if (limpio.isBlank()) return Triple("", "", "")
        val clave = normalizarClave(limpio)
        val empaque = CatalogoEmpaques.EMPAQUES_VALIDOS
            .mapNotNull { vigente ->
                val posicion = clave.indexOf(normalizarClave(vigente))
                if (posicion >= 0) vigente to posicion else null
            }
            .minByOrNull { it.second }?.first
            .orEmpty()
        val cantidad = Regex("""\d+(?:[.,]\d+)?""").find(limpio)?.value.orEmpty()
        val unidad = limpio
            .split(Regex("""[\s·xX\-/]+"""))
            .map { CatalogoEmpaques.normalizarUnidad(it.trim(',', '.', '(', ')')) }
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
        return Triple(empaque, cantidad, unidad)
    }

    private fun empaqueCanonico(crudo: String): String {
        if (crudo.isBlank()) return "Unidad"
        val clave = normalizarClave(crudo)
        return CatalogoEmpaques.EMPAQUES_VALIDOS
            .firstOrNull { normalizarClave(it) == clave }
            ?: CatalogoEmpaques.normalizarEmpaque(crudo)
    }

    private fun unidadCanonica(crudo: String, empaqueFinal: String): String {
        if (crudo.isBlank()) {
            if (empaqueFinal.isBlank() || empaqueFinal == "Unidad") return "Und"
            return CatalogoEmpaques.obtenerUnidadesPorEmpaque(empaqueFinal)
                .firstOrNull().orEmpty()
        }
        return CatalogoEmpaques.normalizarUnidad(crudo)
    }

    private fun esFilaDeTotal(claveNombre: String): Boolean =
        Regex("^totales?(\\s|:|$)").containsMatchIn(claveNombre) ||
            Regex("^subtotal").containsMatchIn(claveNombre)

    private val TITULO_GENERICO = Regex("^(dato|columna|col|campo|texto|numero)\\s*\\d*$")
    private val SINONIMOS_NOMBRE = listOf(
        "nombre", "producto", "descripcion", "articulo", "item", "medicamento",
        "detalle", "denominacion", "comercial"
    )
    private val TITULOS_PRIMERA_COLUMNA = setOf("nombre", "producto", "descripcion", "articulo", "item")

    private fun partir(linea: String): List<String> {
        val separador = separadores.firstOrNull { it in linea } ?: return listOf(linea)
        return linea.split(separador)
    }

    /**
     * Si el código vino en notación científica («7.75E+12», típico de Excel
     * ajeno que guardó el código como número), devuelve el número completo
     * en dígitos («7750000000000») para ofrecer «Usar …» en la revisión.
     *
     * @return Código completo sugerido, o null si no es notación científica.
     */
    fun codigoEnNotacionCientifica(codigo: String): String? {
        val limpio = codigo.sinEspacios()
        if (!Regex("""^\d+(?:\.\d+)?[Ee]\+?\d+$""").matches(limpio)) return null
        val plano = runCatching {
            java.math.BigDecimal(limpio).stripTrailingZeros().toPlainString()
        }.getOrNull() ?: return null
        return plano.takeIf { it.all(Char::isDigit) && it != limpio }
    }

    /**
     * true si el precio crudo trae letras que no son moneda («12abc»,
     * «9.90 soles» queda limpio porque «soles»/«S/»/«USD» se perdonan como
     * símbolo, igual que en el alta). Campo numérico: letras no entran.
     */
    fun precioCrudoTieneLetras(crudo: String): Boolean {
        val sinMoneda = crudo.replace(Regex("(?i)(usd|pen|s/|soles|\\$)"), "")
        return sinMoneda.any { it.isLetter() }
    }

    /**
     * Normaliza un vencimiento de Excel a «MM/AAAA» (la forma de la ficha)
     * delegando en el dueño único de todas las fechas: el mismo algoritmo
     * que acepta cualquier formato al ingresar lotes y mercadería a mano,
     * así importación y mostrador convierten igual y jamás divergen.
     *
     * @return «MM/AAAA», o null si no se entiende como fecha válida.
     */
    fun normalizarVencimiento(crudo: String): String? =
        FechaVencimientoHelper.normalizar(crudo)

    /** true si un vencimiento «MM/AAAA» ya quedó atrás del mes corriente. */
    fun esVencimientoPasado(mmAaaa: String): Boolean {
        val partes = mmAaaa.split("/")
        if (partes.size != 2) return false
        val mes = partes[0].toIntOrNull() ?: return false
        val anio = partes[1].toIntOrNull() ?: return false
        val actual = java.time.YearMonth.now()
        return anio < actual.year || (anio == actual.year && mes < actual.monthValue)
    }

    /**
     * Aviso exacto cuando la cantidad en stock no puede entrar: nombra lo
     * que falta de verdad (lote, vencimiento o ambos), nunca un «o» que
     * obligue a adivinar cuál de los dos es.
     *
     * @param cantidadCruda cantidad tal como se leyó (null = no pidió stock).
     * @param lote código de lote tal como vino (blanco = no vino).
     * @param vencimientoNormalizado vencimiento normalizado (null = no vino o no se entiende).
     * @return el aviso para la ficha, o vacío si el stock sí puede entrar.
     */
    fun avisoStockSiNoEntra(
        cantidadCruda: Double?,
        lote: String,
        vencimientoNormalizado: String?
    ): String = when {
        cantidadCruda == null -> ""
        lote.isBlank() && vencimientoNormalizado == null ->
            "La cantidad en stock no entró: faltan el lote y el vencimiento (MM/AAAA) en el Excel."
        lote.isBlank() ->
            "La cantidad en stock no entró: falta el lote en el Excel."
        vencimientoNormalizado == null ->
            "La cantidad en stock no entró: falta el vencimiento (MM/AAAA) en el Excel."
        esVencimientoPasado(vencimientoNormalizado) ->
            "La cantidad en stock no entró: el vencimiento «$vencimientoNormalizado» ya pasó."
        else -> ""
    }

    /**
     * Lee un precio de lista: acepta «8.50», «8,50» y «S/ 8.50». Vacío = sin
     * precio (null válido); texto no numérico = null y la fila se marca.
     */
    fun parsearPrecio(crudo: String): Double? {
        // Otros software traen «S/ 8.50», «$ 8.50», «8.50 USD» o miles con
        // comas («1,250.00»): se queda solo con dígitos y separadores, y el
        // último separador manda como decimal.
        val limpio = crudo.replace(Regex("[^0-9.,]"), "")
        if (limpio.isEmpty()) return null
        val normalizado = when {
            limpio.contains('.') && limpio.contains(',') ->
                if (limpio.lastIndexOf(',') > limpio.lastIndexOf('.')) {
                    limpio.replace(".", "").replace(',', '.')
                } else {
                    limpio.replace(",", "")
                }
            limpio.contains(',') -> limpio.replace(',', '.')
            else -> limpio
        }
        val valor = normalizado.toDoubleOrNull() ?: return null
        return valor.takeIf { it.isFinite() && it > 0.0 }
    }

    /** Clave de comparación: minúsculas, sin tildes y con espacios colapsados. */
    fun normalizarClave(texto: String): String {
        val sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return sinTildes.lowercase(Locale.ROOT).trim().replace(Regex("\\s+"), " ")
    }

    private fun String.sinEspacios(): String = replace(" ", "").trim()
}
