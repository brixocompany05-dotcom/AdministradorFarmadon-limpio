package com.app.administradorfarmadon.inventario.crearproductogeneral

import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CampoImportacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ImportacionListaContrato
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportacionListaContratoTest {

    @Test
    fun `fila completa con separador punto y coma`() {
        val filas = ImportacionListaContrato.analizar(
            texto = "Paracetamol 500 mg ; 7750259000017 ; 8.50 ; Analgésicos",
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertEquals(1, filas.size)
        val fila = filas.single()
        assertTrue(fila.valida)
        assertEquals("Paracetamol 500 mg", fila.nombre)
        assertEquals("7750259000017", fila.codigoBarras)
        assertEquals(8.50, fila.precioVenta!!, 0.001)
        assertEquals("Analgésicos", fila.categoriaNombre)
    }

    @Test
    fun `solo nombre es valida y sin precio`() {
        val filas = ImportacionListaContrato.analizar(
            texto = "Alcohol en gel 500 ml",
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val fila = filas.single()
        assertTrue(fila.valida)
        assertNull(fila.precioVenta)
        assertEquals("", fila.codigoBarras)
    }

    @Test
    fun `precio con coma decimal y con simbolo de soles se entiende`() {
        assertEquals(12.50, ImportacionListaContrato.parsearPrecio("12,50")!!, 0.001)
        assertEquals(12.50, ImportacionListaContrato.parsearPrecio("S/ 12.50")!!, 0.001)
        assertNull(ImportacionListaContrato.parsearPrecio("doce soles"))
    }

    @Test
    fun `precio no numerico marca la fila sin crearla`() {
        val filas = ImportacionListaContrato.analizar(
            texto = "Suero oral ; ; caro ;",
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val fila = filas.single()
        assertFalse(fila.valida)
        assertTrue(fila.motivo.contains("precio", ignoreCase = true))
    }

    @Test
    fun `encabezado de lista se salta`() {
        val filas = ImportacionListaContrato.analizar(
            texto = "Nombre;Codigo;Precio\nCetirizina 10 mg;775111;12.00",
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertEquals(1, filas.size)
        assertEquals("Cetirizina 10 mg", filas.single().nombre)
    }

    @Test
    fun `repetido en la lista y ya existente en sede quedan marcados`() {
        val filas = ImportacionListaContrato.analizar(
            texto = "Ibuprofeno 400 mg\nIbuprofeno 400 mg\nParacetamol 500 mg",
            nombresExistentes = setOf("paracetamol 500 mg"),
            codigosExistentes = emptySet()
        )
        assertEquals(3, filas.size)
        assertTrue(filas[0].valida)
        assertFalse(filas[1].valida)
        assertTrue(filas[1].motivo.contains("Repetido en tu archivo"))
        assertFalse(filas[2].valida)
        assertTrue(filas[2].motivo.contains("Ya existe"))
    }

    @Test
    fun `codigo ya existente en sede marca la fila aunque el nombre difiera`() {
        val filas = ImportacionListaContrato.analizar(
            texto = "Marca nueva ; 7750259000017 ; 5.00",
            nombresExistentes = emptySet(),
            codigosExistentes = setOf("7750259000017")
        )
        val fila = filas.single()
        assertFalse(fila.valida)
        assertTrue(fila.motivo.contains("código ya existe", ignoreCase = true))
    }

    @Test
    fun `sugerencia de columnas por sinonimos del cliente`() {
        val mapeo = ImportacionListaContrato.sugerirCampos(
            listOf("Producto", "EAN", "Precio Venta", "Rubro", "Marca", "Stock Actual", "Costo")
        )
        assertEquals(
            listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.PRECIO,
                CampoImportacion.CATEGORIA,
                CampoImportacion.LABORATORIO,
                CampoImportacion.EXISTENCIA,
                CampoImportacion.COSTO
            ),
            mapeo
        )
    }

    @Test
    fun `el precio de costo nunca se sugiere como precio de venta y un campo solo se asigna una vez`() {
        val mapeo = ImportacionListaContrato.sugerirCampos(
            listOf("Precio Costo", "Precio", "Precio Venta")
        )
        assertEquals(CampoImportacion.COSTO, mapeo[0])
        assertEquals(CampoImportacion.PRECIO, mapeo[1])
        assertEquals(CampoImportacion.NO_USAR, mapeo[2])
    }

    @Test
    fun `filas crudas con columnas en otro orden y laboratorio`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(
                listOf("9.90", "MEDLAB", "Vitamina C 500 mg", "777001", "Suplementos", "ignorar")
            ),
            mapeo = listOf(
                CampoImportacion.PRECIO,
                CampoImportacion.LABORATORIO,
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.CATEGORIA,
                CampoImportacion.NO_USAR
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val fila = filas.single()
        assertTrue(fila.valida)
        assertEquals("Vitamina C 500 mg", fila.nombre)
        assertEquals("777001", fila.codigoBarras)
        assertEquals(9.90, fila.precioVenta!!, 0.001)
        assertEquals("MEDLAB", fila.laboratorio)
    }

    @Test
    fun `principio activo se sugiere desde su encabezado`() {
        val mapeo = ImportacionListaContrato.sugerirCampos(
            listOf("Principio Activo", "Producto")
        )
        assertEquals(CampoImportacion.PRINCIPIO_ACTIVO, mapeo[0])
        assertEquals(CampoImportacion.NOMBRE, mapeo[1])
    }

    @Test
    fun `titulos inutiles se entienden por el contenido`() {
        val mapeo = ImportacionListaContrato.sugerirCamposConContenido(
            encabezados = listOf("Dato 1", "Dato 2", "Dato 3", "Dato 4"),
            filasDatos = listOf(
                listOf("990779", "5.50", "Producto raro demo", "LABDEMO"),
                listOf("990780", "9.90", "Otro producto raro", "LABDEMO")
            )
        )
        assertEquals(CampoImportacion.CODIGO, mapeo[0])
        assertEquals(CampoImportacion.PRECIO, mapeo[1])
        assertEquals(CampoImportacion.NOMBRE, mapeo[2])
        assertEquals(CampoImportacion.NO_USAR, mapeo[3])
    }

    @Test
    fun `encabezado generico Dato se reconoce como encabezado`() {
        assertTrue(
            ImportacionListaContrato.pareceEncabezado(
                listOf("Dato 1", "Dato 2", "Dato 3")
            )
        )
    }

    @Test
    fun `encabezado de otro software se encuentra entre filas de titulo`() {
        val filas = listOf(
            listOf("DISTRIBUIDORA DEMO S.A.C."),
            listOf("REPORTE DE INVENTARIO"),
            listOf("CODIGO INTERNO", "DESCRIPCION DEL ARTICULO", "PVP", "LINEA", "EXISTENCIA"),
            listOf("990781", "Producto hostil demo", "7.25", "Prueba", "40")
        )
        assertEquals(2, ImportacionListaContrato.buscarIndiceEncabezado(filas))
        val mapeo = ImportacionListaContrato.sugerirCampos(filas[2])
        assertEquals(CampoImportacion.CODIGO, mapeo[0])
        assertEquals(CampoImportacion.NOMBRE, mapeo[1])
        assertEquals(CampoImportacion.PRECIO, mapeo[2])
        assertEquals(CampoImportacion.CATEGORIA, mapeo[3])
        assertEquals(CampoImportacion.EXISTENCIA, mapeo[4])
    }

    @Test
    fun `fila de total no es un producto y precios raros se entienden`() {
        assertEquals(1250.00, ImportacionListaContrato.parsearPrecio("1,250.00")!!, 0.001)
        assertEquals(12.50, ImportacionListaContrato.parsearPrecio("12.50 USD")!!, 0.001)
        assertEquals(8.50, ImportacionListaContrato.parsearPrecio("S/ 8,50")!!, 0.001)
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("TOTALES", "", "1,250.00")),
            mapeo = listOf(CampoImportacion.NOMBRE, CampoImportacion.CODIGO, CampoImportacion.PRECIO),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertFalse(filas.single().valida)
        assertTrue(filas.single().motivo.contains("total", ignoreCase = true))
    }

    @Test
    fun `presentacion combinada de otro software se parte sola`() {
        val (caja, cantidadCaja, unidadCaja) =
            ImportacionListaContrato.parsearPresentacion("Caja x 20 Tab")
        assertEquals("Caja", caja)
        assertEquals("20", cantidadCaja)
        assertEquals("Tab", unidadCaja)

        val (botella, cantidadBotella, unidadBotella) =
            ImportacionListaContrato.parsearPresentacion("Botella 500 ml")
        assertEquals("Botella", botella)
        assertEquals("500", cantidadBotella)
        assertEquals("ml", unidadBotella)

        val (frasco, cantidadFrasco, _) =
            ImportacionListaContrato.parsearPresentacion("Frasco")
        assertEquals("Frasco", frasco)
        assertEquals("", cantidadFrasco)
    }

    @Test
    fun `columnas de presentacion se sugieren y entran a la ficha`() {
        val mapeo = ImportacionListaContrato.sugerirCampos(
            listOf("DESCRIPCION", "PRESENTACION", "ENVASE", "CONTENIDO NETO", "UNIDAD DE MEDIDA")
        )
        assertEquals(CampoImportacion.NOMBRE, mapeo[0])
        assertEquals(CampoImportacion.PRESENTACION, mapeo[1])
        assertEquals(CampoImportacion.EMPAQUE, mapeo[2])
        assertEquals(CampoImportacion.CONTENIDO, mapeo[3])
        assertEquals(CampoImportacion.UNIDAD, mapeo[4])

        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(
                listOf("Jarabe demo", "Frasco", "120", "ml")
            ),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.EMPAQUE,
                CampoImportacion.CONTENIDO,
                CampoImportacion.UNIDAD
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val fila = filas.single()
        assertTrue(fila.valida)
        assertEquals("Frasco", fila.empaque)
        assertEquals("120", fila.contenido)
        assertEquals("ml", fila.unidad)
    }

    @Test
    fun `envase desconocido marca la fila con su motivo`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Producto demo", "Galonera")),
            mapeo = listOf(CampoImportacion.NOMBRE, CampoImportacion.EMPAQUE),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val fila = filas.single()
        assertFalse(fila.valida)
        assertTrue(fila.motivo.contains("envase", ignoreCase = true))
    }

    @Test
    fun `la IA rellena huecos pero nunca pisa lo deterministico`() {
        val base = listOf(
            CampoImportacion.NO_USAR, CampoImportacion.NO_USAR, CampoImportacion.PRECIO
        )
        val propuesta = listOf(
            CampoImportacion.CODIGO, CampoImportacion.NOMBRE, CampoImportacion.CATEGORIA
        )
        val fusionado = ImportacionListaContrato.fusionarPropuestaIa(base, propuesta)
        assertEquals(CampoImportacion.CODIGO, fusionado[0])
        assertEquals(CampoImportacion.NOMBRE, fusionado[1])
        // El precio ya entendido localmente manda sobre la categoría de la IA.
        assertEquals(CampoImportacion.PRECIO, fusionado[2])
    }

    @Test
    fun `la IA no puede duplicar un campo ni traer otro tamano`() {
        val base = listOf(CampoImportacion.NOMBRE, CampoImportacion.NO_USAR, CampoImportacion.NO_USAR)
        val propuestaDuplicada = listOf(
            CampoImportacion.PRECIO, CampoImportacion.PRECIO, CampoImportacion.NOMBRE
        )
        val fusionado = ImportacionListaContrato.fusionarPropuestaIa(base, propuestaDuplicada)
        assertEquals(CampoImportacion.NOMBRE, fusionado[0])
        assertEquals(CampoImportacion.PRECIO, fusionado[1])
        assertEquals(CampoImportacion.NO_USAR, fusionado[2])

        val tamanoDistinto = ImportacionListaContrato.fusionarPropuestaIa(
            base,
            listOf(CampoImportacion.CODIGO)
        )
        assertEquals(base, tamanoDistinto)
    }

    @Test
    fun `editar el precio corrige la fila y renombrar a uno existente la vuelve a saltar`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Electrolitos orales demo", "consultar")),
            mapeo = listOf(CampoImportacion.NOMBRE, CampoImportacion.PRECIO),
            nombresExistentes = setOf("Paracetamol 500 mg"),
            codigosExistentes = emptySet()
        )
        val mala = filas.single()
        assertFalse(mala.valida)

        val corregida = ImportacionListaContrato.revalidarFila(
            fila = mala.copy(precioCrudo = "9.90"),
            otras = emptyList(),
            nombresExistentes = setOf("Paracetamol 500 mg"),
            codigosExistentes = emptySet()
        )
        assertTrue(corregida.valida)
        assertEquals(9.90, corregida.precioVenta!!, 0.001)

        val duplicada = ImportacionListaContrato.revalidarFila(
            fila = corregida.copy(nombre = "Paracetamol 500 mg"),
            otras = emptyList(),
            nombresExistentes = setOf("Paracetamol 500 mg"),
            codigosExistentes = emptySet()
        )
        assertFalse(duplicada.valida)
        assertTrue(duplicada.motivo.contains("Ya existe"))
    }

    @Test
    fun `combinacion incompatible de envase y unidad se salta`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Jarabe demo", "Caja", "500", "ml")),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.EMPAQUE,
                CampoImportacion.CONTENIDO,
                CampoImportacion.UNIDAD
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val fila = filas.single()
        assertFalse(fila.valida)
        assertTrue(fila.motivo.contains("no puede llevar"))
    }

    @Test
    fun `unidad vacia editada a mano no se autoelige otra`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Jarabe demo", "Frasco", "120", "ml")),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.EMPAQUE,
                CampoImportacion.CONTENIDO,
                CampoImportacion.UNIDAD
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val limpia = ImportacionListaContrato.revalidarFila(
            fila = filas.single().copy(unidad = ""),
            otras = emptyList(),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet(),
            permitirUnidadPorDefecto = false
        )
        assertFalse(limpia.valida)
        assertEquals("", limpia.unidad)
        assertTrue(limpia.motivo.contains("Elige la unidad"))
    }

    @Test
    fun `tipos estrictos precio y cantidad sin letras y nombre con letras`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(
                listOf("Jarabe demo", "775100000099", "12abc", "30"),
                listOf("Suero demo", "775100000098", "9.90", "30unid"),
                listOf("123456", "775100000097", "5.00", "10")
            ),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.PRECIO,
                CampoImportacion.CONTENIDO
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertFalse(filas[0].valida)
        assertTrue(filas[0].motivo.contains("precio", ignoreCase = true))
        assertFalse(filas[1].valida)
        assertTrue(filas[1].motivo.contains("cantidad", ignoreCase = true))
        assertFalse(filas[2].valida)
        assertTrue(filas[2].motivo.contains("número, no un producto"))
    }

    @Test
    fun `codigo corto se salta y codigo alfanumerico interno es valido`() {
        val corto = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Suero demo", "AB1", "9.90")),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.PRECIO
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertFalse(corto.single().valida)
        assertTrue(corto.single().motivo.contains("caracteres"))

        val interno = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Suero demo", "med-001", "9.90")),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.PRECIO
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertTrue(interno.single().valida)
        assertEquals("MED-001", interno.single().codigoBarras)
    }

    @Test
    fun `mismo producto con otra presentacion no es repetido`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(
                listOf("Jarabe demo", "990910", "12.00", "Frasco", "120", "ml"),
                listOf("Jarabe demo", "990911", "15.00", "Frasco", "240", "ml"),
                listOf("Jarabe demo", "990912", "12.00", "Frasco", "120", "ml")
            ),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.PRECIO,
                CampoImportacion.EMPAQUE,
                CampoImportacion.CONTENIDO,
                CampoImportacion.UNIDAD
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertTrue(filas[0].valida)
        assertTrue(filas[1].valida)
        assertFalse(filas[2].valida)
        assertTrue(filas[2].motivo.contains("Repetido en tu archivo"))
    }

    @Test
    fun `productos listos cuenta grupos y no filas`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(
                listOf("Jarabe demo", "990910", "12.00", "Frasco", "120", "ml"),
                listOf("Jarabe demo", "990911", "15.00", "Frasco", "240", "ml"),
                listOf("Suero demo", "990912", "9.90", "Botella", "500", "ml")
            ),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.PRECIO,
                CampoImportacion.EMPAQUE,
                CampoImportacion.CONTENIDO,
                CampoImportacion.UNIDAD
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val estado = com.app.administradorfarmadon.inventario
            .inventariopantallaprincipal.logica.ImportarListaUiState(filas = filas)
        assertEquals(3, estado.filasListas)
        assertEquals(2, estado.productosListos)
    }

    @Test
    fun `stock inicial exige lote y vencimiento y normaliza la fecha`() {
        assertEquals(
            "12/2027",
            ImportacionListaContrato.normalizarVencimiento("05/12/2027")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("2028-03-15")
        )
        assertEquals(
            null,
            ImportacionListaContrato.normalizarVencimiento("no es fecha")
        )
        // La fecha tal como viene en otros Excel: se convierte a MM/AAAA.
        // Serial de Excel (46827 = 15/03/2028), entero, con hora y con .0.
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("46827")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("46827.0")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("46827.75")
        )
        // Separadores y órdenes distintos, año corto e ISO con hora.
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("15.03.2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("03-2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("2028/03/15")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("15/03/28")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("2028-03-15T00:00:00")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("15/03/2028 10:30")
        )
        // Meses con nombre, en español y en inglés.
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("15 de marzo de 2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("marzo 2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("Mar-2028")
        )
        // Cascada general: cualquier formato conocido se convierte.
        // Mes/día de EE. UU.: el 15 solo puede ser día, la estricta lo ve sola.
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("03/15/2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("2028.03.15")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("15-03-2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("15 March 2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("March 2028")
        )
        assertEquals(
            "03/2028",
            ImportacionListaContrato.normalizarVencimiento("03/28")
        )
        // Fecha imposible: no se convierte ni se inventa.
        assertEquals(
            null,
            ImportacionListaContrato.normalizarVencimiento("31/02/2028")
        )
        assertEquals(
            null,
            ImportacionListaContrato.normalizarVencimiento("2028-13-01")
        )

        val mapeo = listOf(
            CampoImportacion.NOMBRE,
            CampoImportacion.EXISTENCIA,
            CampoImportacion.LOTE,
            CampoImportacion.VENCIMIENTO,
            CampoImportacion.COSTO
        )
        val sinLote = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Suero demo", "40", "", "12/2027", "3.50")),
            mapeo = mapeo,
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertTrue(sinLote.single().valida)
        assertEquals(null, sinLote.single().cantidadStock)
        // El aviso nombra EXACTAMENTE lo que falta, nunca un «o» a adivinar.
        assertEquals(
            "La cantidad en stock no entró: falta el lote en el Excel.",
            sinLote.single().avisoStock
        )

        val sinVencimiento = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Suero demo", "40", "L2026-1", "", "3.50")),
            mapeo = mapeo,
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertEquals(
            "La cantidad en stock no entró: falta el vencimiento (MM/AAAA) en el Excel.",
            sinVencimiento.single().avisoStock
        )

        val sinLoteNiVencimiento = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Suero demo", "40", "", "", "3.50")),
            mapeo = mapeo,
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertEquals(
            "La cantidad en stock no entró: faltan el lote y el vencimiento (MM/AAAA) en el Excel.",
            sinLoteNiVencimiento.single().avisoStock
        )

        val completo = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("Suero demo", "40", "L2026-1", "05/12/2027", "3.50")),
            mapeo = mapeo,
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        val fila = completo.single()
        assertTrue(fila.valida)
        assertEquals(40.0, fila.cantidadStock!!, 0.001)
        assertEquals("12/2027", fila.vencimiento)
        assertEquals(3.50, fila.costo!!, 0.001)
    }

    @Test
    fun `mismo producto en dos lotes entra y el lote repetido se salta`() {
        val mapeo = listOf(
            CampoImportacion.NOMBRE,
            CampoImportacion.CODIGO,
            CampoImportacion.PRECIO,
            CampoImportacion.PRESENTACION,
            CampoImportacion.EXISTENCIA,
            CampoImportacion.LOTE,
            CampoImportacion.VENCIMIENTO,
            CampoImportacion.COSTO
        )
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(
                listOf("Jarabe demo", "990910", "12.00", "Frasco 120 ml", "40", "LOTE-A", "12/2027", "3.50"),
                listOf("Jarabe demo", "990910", "12.00", "Frasco 120 ml", "25", "LOTE-B", "03/2028", "3.50"),
                listOf("Jarabe demo", "990910", "12.00", "Frasco 120 ml", "10", "LOTE-A", "12/2027", "3.50")
            ),
            mapeo = mapeo,
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertTrue(filas[0].valida)
        assertTrue(filas[1].valida)
        assertFalse(filas[2].valida)
        assertTrue(filas[2].motivo.contains("Repetido en tu archivo"))
    }

    @Test
    fun `vencimiento ya pasado entra sin stock con aviso`() {
        assertTrue(ImportacionListaContrato.esVencimientoPasado("01/2020"))
        assertFalse(ImportacionListaContrato.esVencimientoPasado("12/2099"))
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(
                listOf("Suero vencido demo", "990921", "9.90", "Botella 500 ml", "15", "LV-1", "01/2020", "2.00")
            ),
            mapeo = listOf(
                CampoImportacion.NOMBRE,
                CampoImportacion.CODIGO,
                CampoImportacion.PRECIO,
                CampoImportacion.PRESENTACION,
                CampoImportacion.EXISTENCIA,
                CampoImportacion.LOTE,
                CampoImportacion.VENCIMIENTO,
                CampoImportacion.COSTO
            ),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertTrue(filas.single().valida)
        assertEquals(null, filas.single().cantidadStock)
        assertTrue(filas.single().avisoStock.contains("ya pasó"))
    }

    @Test
    fun `sin columna nombre mapeada ninguna fila es valida`() {
        val filas = ImportacionListaContrato.desdeFilasCrudas(
            filas = listOf(listOf("123", "8.50")),
            mapeo = listOf(CampoImportacion.CODIGO, CampoImportacion.PRECIO),
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertFalse(filas.single().valida)
    }

    @Test
    fun `encabezado de excel se reconoce`() {
        assertTrue(
            ImportacionListaContrato.pareceEncabezado(
                listOf("Producto", "Precio", "Stock Actual")
            )
        )
        assertFalse(
            ImportacionListaContrato.pareceEncabezado(
                listOf("Paracetamol 500 mg", "8.50", "21")
            )
        )
    }

    @Test
    fun `lineas en blanco no cuentan`() {
        val filas = ImportacionListaContrato.analizar(
            texto = "\n\nOmeprazol 20 mg\n\n",
            nombresExistentes = emptySet(),
            codigosExistentes = emptySet()
        )
        assertEquals(1, filas.size)
        assertEquals(3, filas.single().numeroLinea)
    }
}
