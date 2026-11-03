package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Red de sospecha de identidad de producto (2ª capa, solo aviso).
 *
 * Principio irrenunciable: el fuzzy jamás convierte dos productos en uno;
 * solo decide si hay evidencia suficiente para mostrar la ventana
 * "REVISAR EL NOMBRE".
 *
 * Tres salidas posibles:
 * - IDENTICA: clave canónica exacta -> BLOQUEO (intacto)
 * - SOSPECHA_LEVE / SOSPECHA_FUERTE: sospecha con evidencia suficiente -> AVISO (pregunta; decide la persona)
 * - NINGUNA: sin evidencia suficiente -> PERMITIR
 */
object SospechaIdentidad {

    enum class Nivel {
        NINGUNA,
        SOSPECHA_LEVE,
        SOSPECHA_FUERTE,
        IDENTICA
    }

    /**
     * E4 · Normalización decimal-equivalente (definición EXACTA):
     * 1. quitar ., , y espacios;
     * 2. quitar ceros iniciales;
     * 3. comparar la secuencia resultante.
     * 1.5 ≡ 15, 0.5 ≡ 5, .5 ≡ 5, 01 ≡ 1
     * 1.5 ≢ 5 (15 ≠ 5)
     */
    fun normalizarNumeroDecimal(token: String): String {
        val sinSeparadores = token.replace(".", "").replace(",", "").replace(" ", "")
        val sinCerosIniciales = sinSeparadores.trimStart('0')
        return if (sinCerosIniciales.isEmpty() && sinSeparadores.isNotEmpty()) "0" else sinCerosIniciales
    }

    /**
     * E6 · Ceros finales (SEPARADO de E4):
     * Dos números entran aquí solo si, ya normalizados como E4, difieren únicamente
     * en ceros finales (50↔500, 5↔50). Si difiere otro dígito (500↔600) no entra.
     */
    fun cerosFinalesEquivalentes(numA: String, numB: String): Boolean {
        val eA = normalizarNumeroDecimal(numA)
        val eB = normalizarNumeroDecimal(numB)
        if (eA.isBlank() || eB.isBlank() || eA == eB) return false
        return (eA.length > eB.length && eA.startsWith(eB) && eA.substring(eB.length).all { it == '0' }) ||
            (eB.length > eA.length && eB.startsWith(eA) && eB.substring(eA.length).all { it == '0' })
    }

    /** Tokens normalizados del nombre sin espacios vacíos. */
    fun tokens(nombre: String): List<String> =
        IdentidadProductoHelper.normalizarNombre(nombre).split(' ').filter { it.isNotBlank() }

    fun esNumero(token: String): Boolean = token.any { it.isDigit() }

    fun esLetra(token: String): Boolean = token.none { it.isDigit() }

    /** E2: Mismo conjunto de tokens de letras (sin importar orden), con al menos una letra. */
    fun mismosTokensLetras(tokensA: List<String>, tokensB: List<String>): Boolean {
        val letrasA = tokensA.filter { esLetra(it) }
        val letrasB = tokensB.filter { esLetra(it) }
        return letrasA.isNotEmpty() && letrasA.toSet() == letrasB.toSet()
    }

    /** E3: Primer token igual o (distancia <= 2 y todos los demás tokens exactamente iguales). */
    fun primerTokenOCasiIgual(tokensA: List<String>, tokensB: List<String>): Boolean {
        if (tokensA.isEmpty() || tokensB.isEmpty()) return false
        if (tokensA.first() == tokensB.first()) return true
        return tokensA.size == tokensB.size &&
            IdentidadProductoHelper.distancia(tokensA.first(), tokensB.first()) <= 2 &&
            tokensA.drop(1) == tokensB.drop(1)
    }

    /** Subconjunto propio de tokens (ej: Coca Cola ⊂ Coca Cola 1.5). */
    fun subconjuntoTokens(tokensA: List<String>, tokensB: List<String>): Boolean =
        (tokensA.size < tokensB.size && tokensB.containsAll(tokensA)) ||
            (tokensB.size < tokensA.size && tokensA.containsAll(tokensB))

    /** Mismos tokens totales con distinto orden. */
    fun mismosTokensDistintoOrden(tokensA: List<String>, tokensB: List<String>): Boolean =
        tokensA.sorted() == tokensB.sorted() && tokensA != tokensB

    /**
     * E5: Un solo token (de longitud >= 3) difiere con distancia 1-2 y todos los demás tokens
     * son exactamente iguales; o el nombre completo sin espacios de ambos difiere con distancia <= 1.
     * Retorna Pair(cumple, distancia).
     */
    fun verificarE5(
        nombreNormA: String,
        nombreNormB: String,
        tokensA: List<String>,
        tokensB: List<String>
    ): Pair<Boolean, Int> {
        val compactA = nombreNormA.replace(" ", "")
        val compactB = nombreNormB.replace(" ", "")

        // Caso 1: Mismo número de tokens, exactamente 1 token difiere
        if (tokensA.size == tokensB.size && tokensA.isNotEmpty()) {
            var diffIndex = -1
            var diffCount = 0
            for (i in tokensA.indices) {
                if (tokensA[i] != tokensB[i]) {
                    diffCount++
                    diffIndex = i
                }
            }
            if (diffCount == 1) {
                val tA = tokensA[diffIndex]
                val tB = tokensB[diffIndex]
                // Tokens de 1 o 2 letras (ej. "C", "D") nunca entran por E5
                if (tA.length < 3 || tB.length < 3) {
                    return false to 0
                }
                // Los números van por las reglas A/B/E6: E5 es solo para typos de letras.
                if (!esLetra(tA) || !esLetra(tB)) {
                    return false to 0
                }
                val d = IdentidadProductoHelper.distancia(tA, tB)
                if (d in 1..2) {
                    return true to d
                }
            }
        }

        // Caso 2: nombre completo sin espacios.
        if (compactA.length >= 5 && compactB.length >= 5) {
            val dCompact = IdentidadProductoHelper.distancia(compactA, compactB)
            // Espacio perdido/extra: "Cocacola" vs "Coca Cola" (nombres normalizados distintos, comprimidos iguales)
            if (dCompact == 0 && nombreNormA != nombreNormB) {
                return true to 0
            }
            if (dCompact == 1) {
                // Si el único token que difiere es corto o numérico, excluir (ya lo cubren A/B/E6)
                if (tokensA.size == tokensB.size && tokensA.isNotEmpty()) {
                    val diffs = tokensA.indices.filter { tokensA[it] != tokensB[it] }
                    if (diffs.size == 1) {
                        val idx = diffs[0]
                        if (tokensA[idx].length < 3 || tokensB[idx].length < 3) return false to 0
                        if (!esLetra(tokensA[idx]) || !esLetra(tokensB[idx])) return false to 0
                    }
                }
                return true to 1
            }
        }

        return false to 0
    }

    /**
     * Analiza dos productos según la red de 2 capas recibiendo [DatosIdentidad].
     * 1. Clave canónica exacta -> IDENTICA (BLOQUEO)
     * 2. Evidencia acumulada -> SOSPECHA_LEVE / SOSPECHA_FUERTE (AVISO)
     * 3. Sin evidencia suficiente -> NINGUNA (PERMITIR)
     */
    fun analizar(a: DatosIdentidad, b: DatosIdentidad): Nivel {
        // 1. claveIdentidad(a) == claveIdentidad(b) -> BLOQUEO
        val claveA = IdentidadProductoHelper.claveIdentidad(a)
        val claveB = IdentidadProductoHelper.claveIdentidad(b)
        if (claveA == claveB) {
            return Nivel.IDENTICA
        }

        val nombreNormA = IdentidadProductoHelper.normalizarNombre(a.nombre)
        val nombreNormB = IdentidadProductoHelper.normalizarNombre(b.nombre)
        if (nombreNormA.isBlank() || nombreNormB.isBlank()) {
            return Nivel.NINGUNA
        }

        val tokensA = tokens(a.nombre)
        val tokensB = tokens(b.nombre)
        if (tokensA.isEmpty() || tokensB.isEmpty()) {
            return Nivel.NINGUNA
        }

        val (cA, uA) = IdentidadProductoHelper.contenidoYUnidad(a.contenido, a.unidad, a.medida)
        val (cB, uB) = IdentidadProductoHelper.contenidoYUnidad(b.contenido, b.unidad, b.medida)
        val empA = IdentidadProductoHelper.normalizarEmpaque(a.empaque)
        val empB = IdentidadProductoHelper.normalizarEmpaque(b.empaque)
        // Llevar contenido+unidad a la unidad base del perfil (ml/g) para que
        // "1 L" y "1000 ml" (o "500 mg" y "0.5 g") se consideren la misma
        // presentación en la red de sospecha.
        val (contA, uniA) = IdentidadProductoHelper.normalizarPresentacionABase(cA, uA)
        val (contB, uniB) = IdentidadProductoHelper.normalizarPresentacionABase(cB, uB)

        val e1 = empA == empB && contA == contB && uniA == uniB
        val e2 = mismosTokensLetras(tokensA, tokensB)
        val e3 = primerTokenOCasiIgual(tokensA, tokensB)

        val numerosA = tokensA.filter { esNumero(it) }
        val numerosB = tokensB.filter { esNumero(it) }

        // E4 en nombre
        val e4NumsA = numerosA.map { normalizarNumeroDecimal(it) }
        val e4NumsB = numerosB.map { normalizarNumeroDecimal(it) }
        val e4EnNombre = e4NumsA.isNotEmpty() && e4NumsA.sorted() == e4NumsB.sorted() && numerosA.sorted() != numerosB.sorted()

        // E4 en contenido
        val contNumA = normalizarNumeroDecimal(cA)
        val contNumB = normalizarNumeroDecimal(cB)
        val e4EnContenido = contNumA.isNotBlank() && contNumA == contNumB && cA.trim() != cB.trim()

        val e4 = e4EnNombre || e4EnContenido

        // E6 ceros finales
        val e6 = (numerosA.size == 1 && numerosB.size == 1 && cerosFinalesEquivalentes(numerosA[0], numerosB[0])) ||
            (cA.isNotBlank() && cB.isNotBlank() && cerosFinalesEquivalentes(cA, cB))

        // Guardarraíl (solo numérico): letras iguales + números distintos sin equivalencia
        // decimal + presentación distinta = dosis/presentación legítima -> PERMITIR.
        // Los typos de LETRA no se apagan aquí: siguen su evaluación normal (regla E).
        val diferenciaSoloNumerica = e2 &&
            (numerosA.sorted() != numerosB.sorted() || cA.trim() != cB.trim()) && !e4
        if (!e1 && !e4 && diferenciaSoloNumerica) {
            return Nivel.NINGUNA
        }

        // 3. A: E1 y E2 y hay diferencia numérica en el nombre (aunque sea cualquier número distinto, incluye E4 y E6) -> AVISO
        val hayDiffNumEnNombre = (numerosA.isNotEmpty() || numerosB.isNotEmpty()) &&
            (numerosA.sorted() != numerosB.sorted() || numerosA != numerosB)
        if (e1 && e2 && (hayDiffNumEnNombre || e6)) {
            return Nivel.SOSPECHA_FUERTE
        }

        // 4. B: E4 (en nombre o contenido) y (E2 o E3), aunque la presentación difiera -> AVISO
        if (e4 && (e2 || e3)) {
            return Nivel.SOSPECHA_FUERTE
        }

        // 5. C: E1 y los tokens de un nombre están contenidos en el otro (Coca Cola ⊂ Coca Cola 1.5) -> AVISO
        if (e1 && subconjuntoTokens(tokensA, tokensB)) {
            return Nivel.SOSPECHA_FUERTE
        }

        // 6. D: E1 y mismos tokens totales y distinto orden -> AVISO
        if (e1 && mismosTokensDistintoOrden(tokensA, tokensB)) {
            return Nivel.SOSPECHA_FUERTE
        }

        // 7. E: E5 y (E1 o E2 o E3) -> AVISO
        val (e5, distE5) = verificarE5(nombreNormA, nombreNormB, tokensA, tokensB)
        if (e5 && (e1 || e2 || e3)) {
            return if (distE5 == 1) Nivel.SOSPECHA_LEVE else Nivel.SOSPECHA_FUERTE
        }

        // 8. Cualquier otro caso -> PERMITIR
        return Nivel.NINGUNA
    }

    /** Sobrecarga de compatibilidad posicional hacia [DatosIdentidad]. */
    fun analizar(
        nombreA: String, empaqueA: String, contenidoA: String, unidadA: String, medidaA: String = "",
        nombreB: String, empaqueB: String, contenidoB: String, unidadB: String, medidaB: String = "",
        laboratorioA: String = "", laboratorioB: String = "",
        dosisA: String = "", dosisUnidadA: String = "", formaA: String = "", tipoA: String = "",
        dosisB: String = "", dosisUnidadB: String = "", formaB: String = "", tipoB: String = "",
        condicionComercialA: String = "", condicionComercialB: String = ""
    ): Nivel = analizar(
        DatosIdentidad(
            nombre = nombreA, empaque = empaqueA, contenido = contenidoA, unidad = unidadA,
            medida = medidaA, laboratorio = laboratorioA, dosis = dosisA, dosisUnidad = dosisUnidadA,
            formaFarmaceutica = formaA, tipoProducto = tipoA, condicionComercial = condicionComercialA
        ),
        DatosIdentidad(
            nombre = nombreB, empaque = empaqueB, contenido = contenidoB, unidad = unidadB,
            medida = medidaB, laboratorio = laboratorioB, dosis = dosisB, dosisUnidad = dosisUnidadB,
            formaFarmaceutica = formaB, tipoProducto = tipoB, condicionComercial = condicionComercialB
        )
    )
}
