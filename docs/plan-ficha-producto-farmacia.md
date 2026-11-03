# Plan de ejecución — Ficha farmacéutica real en Crear y Editar producto

## 1. Objetivo

Que un medicamento se guarde con su identidad farmacéutica real y que la misma
regla se aplique al crearlo, al editarlo, al leerlo y al buscarlo, sin agregar
pantallas, pestañas ni pasos extra.

La persona debe poder escribir, en el mismo formulario de siempre:

- principio activo;
- concentración real y su unidad;
- forma farmacéutica;
- condición comercial (comercial o genérico);
- clasificación de control;
- registro sanitario (opcional).

Y el sistema debe dejar de confundir la **dosis** con el **contenido del
envase**, que hoy es la causa raíz de las fichas incompletas y de las
identidades falsas.

**Resultado esperado:** un medicamento creado hoy se lee igual en Detalle,
Editar, el resumen, la búsqueda y la lista; un producto general sigue sin
campos farmacéuticos obligatorios; una ficha vieja no se bloquea y se completa
cuando alguien la edita.

## 2. Alcance

### Dentro del alcance

- Modelo de escritura y lectura de la ficha farmacéutica.
- Contratos canónicos de Crear y Editar (`CrearContrato`, `EditarContrato`).
- Repositorios de Crear y Editar (validación, transacción, auditoría, identidad).
- Estados y ViewModels de Crear y Editar.
- Formularios de Crear y Editar (mismas filas, mismos validadores).
- Resúmenes laterales, Detalle del producto, filtros y etiquetas de lectura.
- Identidad v2 y compatibilidad con fichas v1.
- Ayuda IA: separar dosis de envase y no tocar el registro sanitario.
- Herencia de ficha entre sedes.
- Pruebas unitarias de reglas, contratos, parser, identidad y estados.

### Fuera del alcance (prohibido tocar)

- Ventas, caja, cobros, devoluciones y documentos.
- Stock, lotes, recepción de mercadería, ajustes y movimientos.
- Precios, listas de precios, etiquetas impresas y reportes.
- Permisos, roles, sesión y reglas de Firestore.
- Migración masiva de fichas viejas.
- Nuevas pantallas, pestañas, asistentes o pasos obligatorios.
- Campos `marca` o `laboratorio` en esta fase.
- Validación clínica especulativa (interacciones, dosis máximas, equivalencias
  terapéuticas, embarazo, pediatría).

> `PreciosEtiquetasRepository` no se toca: sigue leyendo
> `medidaConcentracion` como espejo del envase. El nuevo contrato mantiene ese
> espejo para que sus llaves de limpieza sigan siendo coherentes.

## 3. Decisiones de negocio adoptadas (confirmar con BRIXO antes de codificar)

Estas son las decisiones base del plan. **Si BRIXO rechaza cualquiera de las
decisiones 1 a 7, no se empieza la Fase 1.** Si rechaza la 5, se redefine la
identidad antes de escribir una sola línea.

| # | Decisión | Por qué | Si BRIXO dice no |
|---|----------|---------|------------------|
| 1 | `nombre` sigue siendo el nombre comercial o la molécula; la dosis no se mete en el nombre. | Evita duplicar el dato y permite que el mismo nombre tenga 500 mg y 1 g como productos distintos. | Se define otra regla de nombre antes de la Fase 2. |
| 2 | `concentracion` + `concentracionUnidad` son la dosis real; `medidaConcentracion` queda solo como espejo del envase para lectores viejos. | Hoy los tres campos guardan lo mismo y por eso la dosis se pierde. | Se define el campo canónico de dosis antes de la Fase 1. |
| 3 | El selector de clasificación reemplaza el interruptor de receta; `requiereReceta` se deriva (verdadero para toda clasificación distinta de `VENTA_LIBRE`). | Una sola fuente de verdad: no puede haber un producto "venta libre" que exija receta. | Se mantiene el interruptor, pero se documenta la contradicción y no se avanza. |
| 4 | Clasificaciones canónicas: `VENTA_LIBRE`, `CON_RECETA`, `ANTIBIOTICO`, `CONTROLADO`, `PSICOTROPICO`, `ESTUPEFACIENTE`. | Es el vocabulario que el sistema ya usa, más el caso general de receta. | Se ajusta el catálogo antes de la Fase 1. |
| 5 | Identidad v2 = nombre normalizado + envase + dosis + forma + condición comercial. `identidadVersion` pasa a `2`. | Sin la condición comercial, un genérico legítimo choca contra el comercial del mismo nombre, dosis y forma. | Se define otra regla para que comercial y genérico puedan coexistir. |
| 6 | Con stock o historial: envase, contenido y unidad quedan bloqueados; concentración, forma, condición, clasificación y registro se pueden corregir con auditoría. | El stock no cambia por corregir la ficha sanitaria; bloquear todo obliga a borrar y recrear. | Se bloquean también los campos farmacéuticos y se explica en pantalla. |
| 7 | Las fichas viejas no se bloquean: se leen con la verdad posible y se completan al editarlas. Sin migración masiva. | No se inventan datos ni se reescriben fichas que nadie revisó. | Se define un proceso de revisión manual antes de la Fase 3. |
| 8 | `registroSanitario` es opcional, editable siempre y jamás lo llena la IA. | No todas las farmacias o productos lo tienen a mano; inventarlo es peor que dejarlo vacío. | Se define si es obligatorio y con qué formato; se detiene el plan. |
| 9 | Comercial y genérico son productos separados, cada uno con su stock, lotes y precios. No hay padre-hijo ni variantes. | La farmacia necesita stock y precio independientes; el vínculo es el principio activo, no una jerarquía. | Se redefine el modelo antes de la Fase 1. |
| 10 | No se agregan `marca` ni `laboratorio` en esta fase. | El nombre y la condición comercial alcanzan para la identidad; agregar campos sin uso real es deuda. | Se agregan al modelo y al formulario en una fase aparte. |

### Parada obligatoria

Antes de la Fase 1, BRIXO debe confirmar por escrito:

1. Las decisiones 1 a 7.
2. La lista de campos protegidos con stock/historial (decisión 6).
3. Si cambiar de general a medicamento (o al revés) con stock se permite.
4. Si el catálogo inicial de formas farmacéuticas y unidades de concentración
   cubre su mercado.
5. Si la condición comercial debe formar parte de la identidad (decisión 5).

## 4. Modelo de datos canónico

### 4.1 Campos de la ficha

| Campo | Tipo | Obligatorio | Valores | Dueño / notas |
|-------|------|-------------|---------|----------------|
| `nombre` | String | Sí | 3–120 caracteres | Marca o molécula. No duplica la dosis. |
| `tipoProducto` | String | Sí | `MEDICAMENTO` / `GENERAL` | Derivado de `esMedicamento`. |
| `principioActivo` | String | Solo medicamento | No vacío, máximo 100 | General: vacío. |
| `concentracion` | String | Solo medicamento | Número > 0; combinación con separador `/` (un `+` se normaliza a `/`) | Dosis real por unidad. No es el contenido del envase. |
| `concentracionUnidad` | String | Solo medicamento | Catálogo | Unidad de la dosis. |
| `formaFarmaceutica` | String | Solo medicamento | Catálogo | Código canónico, no texto libre. |
| `condicionComercial` | String | Solo medicamento | `COMERCIAL` / `GENERICO` | Decisión humana; la IA no la inventa. |
| `clasificacionControl` | String | Solo medicamento | 6 códigos | Reemplaza el interruptor de receta. |
| `registroSanitario` | String | No | Libre, máximo 60 | Nunca lo llena la IA. |
| `requiereReceta` | Boolean | Derivado | `true` / `false` | `clasificacionControl != VENTA_LIBRE`. No se edita a mano. |
| `empaque` | String | Sí | Catálogo | Bloqueado con stock/historial. |
| `contenido` | String | Sí | Número > 0 | Bloqueado con stock/historial. |
| `contenidoUnidad` | String | Sí | Catálogo | Bloqueado con stock/historial. |
| `medidaConcentracion` | String | Derivado | `"$contenido $contenidoUnidad"` | Espejo legacy del envase. Nunca se lee como dosis. |
| `esRefrigerado` | Boolean | No | `true` / `false` | Se mantiene el comportamiento actual. |
| `permiteFraccionar` | Boolean | No | `true` / `false` | Se mantiene el comportamiento actual. |
| `identidadVersion` | Int | Sí | `2` | Marca la forma v2 de la ficha y de la clave. |
| `identidadClave` | String | Derivado | Clave v2 | Se calcula en la puerta canónica. |

### 4.2 Reglas de derivación (una sola fuente)

1. `requiereReceta = ClasificacionControl.requiereRecetaDe(clasificacionControl)`.
   - `VENTA_LIBRE` → `false`.
   - Cualquier otra clasificación válida → `true`.
   - Clasificación vacía en un medicamento → error de validación, no un falso
     "venta libre".
2. `medidaConcentracion = "${contenido.trim()} ${contenidoUnidad.trim()}"`.
   - Es el espejo que siguen leyendo los módulos viejos.
   - Nunca se usa para calcular la dosis ni la identidad v2.
3. `tipoProducto = if (esMedicamento) "MEDICAMENTO" else "GENERAL"`.
4. `concentracion` se guarda normalizada: trim, coma por punto, `+` por `/` y
   sin espacios alrededor del separador. El validador acepta ambas formas; el
   contrato guarda una sola.
5. Para generales: `principioActivo`, `concentracion`, `concentracionUnidad`,
   `formaFarmaceutica`, `condicionComercial` y `registroSanitario` se guardan
   vacíos; `clasificacionControl` se guarda como `VENTA_LIBRE` por
   compatibilidad, pero no se muestra ni se exige en pantalla.
6. `identidadVersion = 2` en toda ficha nueva o editada por esta puerta.

### 4.3 Identidad v2

La clave se arma con la misma normalización que hoy, más los datos que hacen
distinto a un producto:

```text
normalizarNombre(nombre)
| claveFisica(empaque, contenido, contenidoUnidad)
| dosis(concentracion, concentracionUnidad)
| forma(formaFarmaceutica)
| condicion(condicionComercial)
```

Reglas:

- La dosis se normaliza igual que una cantidad: coma por punto, sin espacios
  entre número y unidad, unidad canónica en minúsculas. Si la dosis es una
  combinación, el separador canónico es `/` (un `+` escrito por la persona se
  guarda como `/`) y no se permiten espacios alrededor del separador. Así
  `500+125`, `500 / 125` y `500/125` producen la misma identidad y no generan
  gemelos falsos.
- La forma y la condición se guardan en mayúsculas canónicas.
- Un producto general lleva los segmentos de dosis, forma y condición vacíos,
  pero los separadores se mantienen. Así un general y un medicamento con el
  mismo nombre y envase no chocan.
- Un medicamento incompleto no se guarda, así que nunca produce una clave v2
  con segmentos vacíos por descuido.
- `identidadVersion = 2` es también la marca de lectura: el parser sabe que
  `concentracion` es dosis real. Las fichas v1 se leen como legacy.

### 4.4 Compatibilidad con fichas v1

- **No hay migración masiva.**
- Una ficha con `identidadVersion` ausente o `1` se lee así:
  - `concentracion` y `medidaConcentracion` eran el espejo del envase; **no se
    muestran como dosis**.
  - La dosis queda vacía y la pantalla muestra "Sin concentración registrada".
  - El envase se lee de `contenido` + `contenidoUnidad`; si faltan, se usa
    `medidaConcentracion` como respaldo, igual que hoy.
- Al editar una ficha v1, la persona completa los campos farmacéuticos; al
  guardar, la ficha pasa a v2, la clave se recalcula y el índice viejo se
  libera en la misma transacción.
- Una ficha v1 no se bloquea para vender, consultar ni editar.

### 4.5 Lo que no se guarda

- No se guarda `marca` ni `laboratorio`.
- No se guarda una dosis inventada a partir del nombre.
- No se guarda un registro sanitario generado por IA.
- No se guardan campos clínicos que nadie pidió (interacciones, dosis máxima,
  contraindicaciones, equivalencia terapéutica).
- No se guarda una relación padre-hijo entre comercial y genérico.

## 5. Catálogos y validador compartidos (SSOT)

### 5.1 `CatalogoFarmaceutico.kt` (nuevo)

Ruta:
`app/src/main/java/com/app/administradorfarmadon/inventario/compartido/modelo/CatalogoFarmaceutico.kt`

Contenido mínimo:

- `enum class CondicionComercial(codigo, etiqueta)`:
  `COMERCIAL` ("Comercial"), `GENERICO` ("Genérico").
- `enum class FormaFarmaceutica(codigo, etiqueta)`:
  `TABLETA`, `CAPSULA`, `JARABE`, `SUSPENSION`, `SOLUCION`, `GOTAS`, `CREMA`,
  `POMADA`, `GEL`, `INYECTABLE`, `SUPOSITORIO`, `OVULO`, `POLVO`, `AEROSOL`,
  `SPRAY`, `OTRO`.
- `UNIDADES_CONCENTRACION`: `mg`, `g`, `mcg`, `kg`, `ml`, `UI`, `%`, `mg/mL`,
  `mg/5mL`, `UI/mL`.
- Funciones puras:
  - `normalizarForma(valor): String` (código o etiqueta → código; vacío si no
    existe).
  - `normalizarCondicion(valor): String`.
  - `normalizarUnidadConcentracion(valor): String`.
  - `etiquetaForma(codigo): String`, `etiquetaCondicion(codigo): String`.
  - `formasParaSelector()`, `condicionesParaSelector()`,
    `unidadesConcentracionParaSelector()`.
- Nada de Android, Firebase ni Compose: es Kotlin puro y se prueba en JVM.

> El catálogo es una constante del producto. Si BRIXO necesita una forma o una
> unidad nueva, se agrega aquí una sola vez; no se permite texto libre en la
> ficha.

### 5.2 `ValidadorFichaFarmaceutica.kt` (nuevo)

Ruta:
`app/src/main/java/com/app/administradorfarmadon/inventario/compartido/logica/ValidadorFichaFarmaceutica.kt`

Contrato:

```kotlin
data class ErrorFichaFarmaceutica(
    val campo: String,
    val mensaje: String
)

object ValidadorFichaFarmaceutica {
    fun validar(
        esMedicamento: Boolean,
        principioActivo: String,
        concentracion: String,
        concentracionUnidad: String,
        formaFarmaceutica: String,
        condicionComercial: String,
        clasificacionControl: String,
        registroSanitario: String
    ): List<ErrorFichaFarmaceutica>
}
```

Reglas exactas:

| Campo | Regla | Mensaje |
|-------|-------|---------|
| General | No exige ningún campo farmacéutico. | — |
| `principioActivo` | Obligatorio, no vacío, máximo 100 caracteres después de trim. | "Escribe el principio activo del medicamento." |
| `concentracion` | Obligatoria; número mayor a cero o combinación de números separados por `/` o `+` (ej. `500/125`). Cada parte debe ser mayor a cero. | "Indica la concentración con un número mayor a cero." |
| `concentracionUnidad` | Obligatoria y del catálogo. | "Elige la unidad de la concentración." |
| `formaFarmaceutica` | Obligatoria y del catálogo. | "Elige la forma farmacéutica." |
| `condicionComercial` | Obligatoria y del catálogo. | "Elige si el producto es comercial o genérico." |
| `clasificacionControl` | Obligatoria y del catálogo. | "Elige la clasificación del medicamento." |
| `registroSanitario` | Opcional; solo trim y máximo 60. | "El registro sanitario no puede superar los 60 caracteres." |

El validador **no** decide si la forma combina con la dosis, si la dosis es
clínicamente correcta ni si el registro existe. Eso no está definido por BRIXO
y no se inventa.

### 5.3 `ClasificacionControl.kt` (mover a compartido)

Ruta nueva:
`app/src/main/java/com/app/administradorfarmadon/inventario/compartido/logica/ClasificacionControl.kt`

Se mueve desde `crearproductogeneral/datos` para que Crear, Editar, el parser,
los filtros y el detalle usen la misma regla sin depender de la pantalla de
Crear. En el mismo cambio se borra el archivo viejo y se actualizan todos los
imports que hoy apuntan a `crearproductogeneral/datos/ClasificacionControl.kt`
(Crear, Editar, parser, reglas de IA/herencia, filtros, detalle y tests).

Contenido:

- `CLASIFICACIONES_CONTROL_CONOCIDAS` incluye `CON_RECETA`.
- `normalizarClasificacion(raw)`: acepta códigos actuales y legados
  (`RX`, `RX_RETENCION`, `RECETA_MEDICA` → `CON_RECETA`;
  `ESTUPEFACIENTES` → `ESTUPEFACIENTE`; `PSICOTROPICOS` → `PSICOTROPICO`).
- `requiereRecetaDe(clasificacion): Boolean`.
- `etiquetaClasificacion(codigo): String` (incluye `CON_RECETA` y legados).
- `resolverClasificacionControl(esGeneral, guardada, requiereReceta)`:
  - general → `VENTA_LIBRE`;
  - clasificación conocida distinta de `VENTA_LIBRE` → se respeta;
  - `VENTA_LIBRE` con receta verdadera → `CONTROLADO` (protección legacy);
  - vacía con receta verdadera → `CONTROLADO`;
  - resto → `VENTA_LIBRE`.

### 5.4 Regla de uso

- **Crear** y **Editar** llaman al mismo `ValidadorFichaFarmaceutica` antes de
  escribir.
- Los repositorios lo llaman otra vez como puerta final (R5.1). La pantalla no
  es la única defensa.
- Los contratos no validan: solo escriben lo que ya fue validado y derivan
  `requiereReceta` con `ClasificacionControl`.
- Ningún campo farmacéutico se escribe desde dos lugares distintos.

## 6. Fases de ejecución

> Cada fase debe compilar con `gradlew.bat :app:compileDebugKotlin` antes de
> pasar a la siguiente. Los tests de la fase deben pasar. No se avanza con un
> archivo ajeno roto.

### Fase 1 — Base pura: catálogo, validador, clasificación, parser y lectura

**Objetivo:** dejar listas las reglas y la lectura, sin tocar todavía las
pantallas.

| Archivo | Cambio |
|---------|--------|
| `inventario/compartido/modelo/CatalogoFarmaceutico.kt` | Nuevo: catálogos y normalizadores. |
| `inventario/compartido/logica/ValidadorFichaFarmaceutica.kt` | Nuevo: validación compartida. |
| `inventario/crearproductogeneral/datos/ClasificacionControl.kt` | Se mueve a `inventario/compartido/logica/ClasificacionControl.kt`; se agrega `CON_RECETA`, normalización y `requiereRecetaDe`. |
| `inventario/compartido/modelo/ProductoBase.kt` | Agregar `formaFarmaceutica`, `condicionComercial`; `registroSanitario` ya existe. Actualizar `toProductoBase()`. |
| `inventario/compartido/modelo/MoldeProductos.kt` | Agregar propiedades fachada para `formaFarmaceutica` y `condicionComercial`. |
| `inventario/compartido/logica/ProductoParser.kt` | Lectura v1/v2: dosis real vs espejo legacy; leer forma, condición y registro; normalizar clasificación. Extraer una función pura `leerFichaFarmaceutica(datos, identidadVersion)` para probar sin Firebase. |
| `inventario/compartido/modelo/ProductoSimilar.kt` | Agregar dosis, unidad de dosis, forma y condición; incluirlas en `presentacionVisible()` cuando existan. |
| `inventario/compartido/logica/IdentidadProductoHelper.kt` | Conservar `claveIdentidad` como v1 para lectores viejos; agregar `claveIdentidadV2` y `claveIdentidadSegunVersion`. Agregar dosis/forma/condición a candidatos y comparación fina. |
| `inventario/compartido/logica/SospechaIdentidad.kt` | Si **ambos** lados traen dosis, forma o condición y difieren, devolver `NINGUNA` antes de la red de nombre. Si a un lado le falta el dato (ficha vieja), no se usa ese campo para descartar la sospecha: se conserva la comparación por nombre/envase. |
| `inventario/compartido/logica/ActividadProductoHelper.kt` | `cambiaPresentacionFisica` deja de mirar la dosis: se retiran los parámetros `medidaVieja`/`medidaNueva` y la llave `medida`; solo compara envase, contenido y unidad. Actualizar llamadas y tests. |

**Tests de la fase:**

- `CatalogoFarmaceuticoTest` (nuevo): normalización, etiquetas, catálogos.
- `ValidadorFichaFarmaceuticaTest` (nuevo): general, medicamento completo,
  cada campo faltante, registro opcional, unidad/forma/clasificación inválidas.
- `ClasificacionControlTest` (actualizar): `CON_RECETA`, legados, receta
  derivada, general.
- `ProductoParserFarmaciaTest` (nuevo): mapa v2 lee dosis y envase por separado;
  mapa v1 lee dosis vacía y envase correcto; clasificación legada.
- `IdentidadProductoHelperTest` (actualizar): dosis/forma/condición distintas
  no son gemelas; comercial vs genérico no choca; v1 sigue funcionando.
- `SospechaIdentidadTest` (actualizar): 500 mg vs 1 g no es sospecha; misma
  dosis y forma sí puede serlo.
- `IdentidadFisicaReglaTest` (actualizar): cambiar dosis no es cambio físico;
  cambiar envase/contenido/unidad sí.

**Checkpoint:** compilar y correr solo los tests de esta fase.

### Fase 2 — Crear: contrato, repositorio, estado, ViewModel, formulario, IA y herencia

**Objetivo:** que Crear guarde la ficha farmacéutica completa y que un general
siga sin campos nuevos obligatorios.

| Archivo | Cambio |
|---------|--------|
| `inventario/crearproductogeneral/datos/ProductoInventario.kt` | Agregar `concentracion`, `concentracionUnidad`, `formaFarmaceutica`, `condicionComercial`, `registroSanitario`. Quitar `medidaConcentracion` y `requiereReceta` (se derivan en la puerta). |
| `inventario/crearproductogeneral/logica/CrearContrato.kt` | Escribir dosis real, unidad de dosis, forma, condición y registro; `medidaConcentracion` como espejo del envase; `identidadVersion = 2`; quitar el parámetro `requiereReceta` y derivarlo de la clasificación. Agregar llaves y auditoría. |
| `inventario/crearproductogeneral/datos/CrearProductoRepository.kt` | Validar con el validador compartido; dejar de leer `medidaConcentracion` para el envase; usar `contenido`/`contenidoUnidad`; calcular identidad v2; agregar dosis/forma/condición al índice de búsqueda; ampliar la comprobación de reintento idempotente. |
| `inventario/crearproductogeneral/logica/CrearProductoUiState.kt` | Agregar los cinco campos; `requiereReceta` pasa a propiedad derivada; `clasificacionControl` inicia vacía; `camposPendientes` exige los campos solo si `esMedicamento`; `tieneDatosSinGuardar` los mira; renombrar la propiedad derivada `medidaConcentracion` a `medidaEnvase` (hoy se arma con `cantidadContenido` + `unidadMedida`, así que **es el envase**, no la dosis) y dejar claro en KDoc que nunca alimenta `concentracion`. |
| `inventario/crearproductogeneral/logica/CrearProductoGeneralViewModel.kt` | Handlers nuevos; `onEsMedicamentoChanged` limpia los campos al apagar; `onClasificacionControlChanged`; validación con el validador; mapeo a `ProductoInventario`; quitar `onRequiereRecetaChanged`. |
| `inventario/crearproductogeneral/logica/ReglaAplicacionIa.kt` | Aplicar dosis/forma solo si están vacías y son válidas; derivar `esMedicamento` y `requiereReceta`; no tocar registro; no aceptar una clasificación vacía como "venta libre". |
| `inventario/crearproductogeneral/datos/ClasificadorProductoIaRepository.kt` | La sugerencia agrega `concentracion`, `concentracionUnidad` y `formaFarmaceutica`; **no** agrega `condicionComercial`, `registroSanitario` ni `requiereReceta`; retira el getter `medidaConcentracion` (el envase sigue en `cantidadContenido`/`unidadMedida`). El JSON de respuesta agrega los campos nuevos y el prompt separa dosis de envase; clasificación vacía si no hay evidencia. |
| `inventario/crearproductogeneral/datos/FichaHeredable.kt` | Agregar dosis, unidad de dosis, forma, condición y registro; actualizar la fábrica `desde(producto, …)` para leerlos del `MoldeProductos`; heredarlos solo si existen. |
| `inventario/crearproductogeneral/logica/ReglaFichaHeredada.kt` | Heredar los campos nuevos solo si están vacíos; derivar receta de la clasificación; no inventar dosis en fichas viejas. |
| `inventario/crearproductogeneral/ui/componentes/FormularioCrearProductoApple.kt` | Reemplazar el bloque de receta por el bloque farmacéutico compartido; mantener refrigerado y fraccionable. |
| `inventario/compartido/ui/apple/FichaFarmaceuticaApple.kt` | Nuevo: filas compartidas para Crear y Editar (principio, dosis + unidad, forma, condición, clasificación, registro). |
| `inventario/crearproductogeneral/ui/componentes/CrearResumenPanel.kt` | Mostrar dosis, forma, condición, clasificación y registro; usar `medidaEnvase` para el envase y `concentracion` + `concentracionUnidad` para la dosis. |
| `inventario/crearproductogeneral/ui/componentes/TarjetaSugerenciaIa.kt` | Etiquetas de forma/condición desde `CatalogoFarmaceutico` y de clasificación desde `ClasificacionControl`; mostrar dosis/forma; quitar la fila de receta. |
| `inventario/crearproductogeneral/ui/componentes/CrearFormularioPanel.kt` | Pasar los callbacks nuevos entre la pantalla y `SeccionVentaCuidadoApple`. |
| `inventario/crearproductogeneral/ui/CrearProductoGeneralScreen.kt` | Pasar los callbacks nuevos hasta el formulario. |

**Comportamiento de pantalla:**

- El interruptor "Es medicamento" sigue existiendo. Al encenderlo aparece el
  bloque farmacéutico en la misma sección; no hay pestaña ni paso nuevo.
- Al apagarlo se limpian los campos farmacéuticos para no dejar huérfanos.
- La clasificación no arranca seleccionada: la persona elige. `VENTA_LIBRE` es
  una decisión explícita, no un valor por defecto.
- El registro sanitario es opcional y se muestra como tal.
- Los errores van debajo de cada campo, con el mensaje exacto del validador.
- No se pierde nada escrito si falla el guardado.

**Tests de la fase:**

- `CrearContratoTest` (actualizar): dosis y envase separados; espejo legacy;
  `identidadVersion = 2`; general sin campos; auditoría.
- `ReglaAplicacionIaTest` (actualizar): dosis "500 mg" no llena el envase;
  "Caja x 20 Tab de 500 mg" llena ambos; registro siempre vacío; clasificación
  inválida se descarta.
- `FichaHeredadaTest` (actualizar): hereda campos nuevos solo si están vacíos;
  ficha vieja sin dosis no inventa.
- `ValidacionCrearProductoTest` (nuevo): `camposPendientes` y `listoParaGuardar`
  para general y medicamento.

**Checkpoint:** crear un general y un medicamento de punta a punta en la app;
compilar y correr tests.

### Fase 3 — Editar: contrato, repositorio, estado, ViewModel y formulario

**Objetivo:** que Editar muestre el bloque farmacéutico también en fichas
viejas de tipo `MEDICAMENTO`, permita corregir dosis/forma/condición/registro
con stock y mantenga la identidad v2.

| Archivo | Cambio |
|---------|--------|
| `inventario/editarproductosinventario/logica/EditarContrato.kt` | Agregar campos nuevos; escribir dosis siempre (no solo cuando cambia la física); `medidaConcentracion` desde el envase; `identidadVersion = 2`; derivar receta; ampliar `edicionYaAplicada` y la auditoría con valores anteriores. |
| `inventario/editarproductosinventario/datos/EditarProductoRepository.kt` | Validar con el validador; `cambioFisico` sin dosis; identidad v2; reindexar el candado; escribir campos nuevos siempre; auditar; completar `fichaActualDe`. |
| `inventario/editarproductosinventario/logica/EditarProductoUiState.kt` | Agregar `esMedicamento` cargado desde `tipoProducto`; agregar concentración, unidad de dosis, forma, condición, clasificación y registro (seis campos nuevos, porque hoy no existen en el estado); `requiereReceta` derivada; ampliar `ProductoFichaSnapshot`; `reaplicarLoEscrito` conserva lo escrito. |
| `inventario/editarproductosinventario/logica/EditarProductoViewModel.kt` | Precargar `cantidadContenido` desde `p.contenido` (no desde `p.concentracion`), la dosis desde `p.concentracion` + `p.concentracionUnidad`, y forma/condición/clasificación/registro desde el molde; `esMedicamento` desde el tipo guardado; handlers; validación; mapeo al repositorio; quitar `onRequiereRecetaChanged`; actualizar snapshots. |
| `inventario/editarproductosinventario/ui/componentes/FormularioEditarProductoApple.kt` | Usar el bloque compartido; mostrar el bloque en fichas viejas de tipo `MEDICAMENTO`; mantener el candado de envase/contenido con stock. |
| `inventario/editarproductosinventario/ui/componentes/EditarFormularioPanel.kt` | Pasar los callbacks nuevos. |
| `inventario/editarproductosinventario/ui/componentes/EditarResumenPanel.kt` | Mostrar dosis, forma, condición, clasificación y registro; usar el envase real. |
| `inventario/editarproductosinventario/ui/EditarProductoScreen.kt` | Pasar los callbacks nuevos. |

**Detalles obligatorios del contrato de edición:**

- `LLAVES_FISICA` deja de contener `concentracion`, `concentracionUnidad` y
  `medidaConcentracion`; solo conserva `unidadBase` (y las llaves de
  presentación). La dosis y la forma ya no son parte del candado físico.
- `LLAVES_FICHA` agrega `formaFarmaceutica`, `condicionComercial`,
  `registroSanitario` y la unidad de dosis.
- `paqueteEdicion` deja de recibir `requiereReceta` como parámetro: lo deriva
  de `clasificacionControl` con `ClasificacionControl.requiereRecetaDe`. La
  auditoría guarda el valor anterior y el nuevo.
- `ProductoFichaSnapshot` guarda `esMedicamento`, `concentracion`,
  `concentracionUnidad`, `formaFarmaceutica`, `condicionComercial`,
  `clasificacionControl` y `registroSanitario`. **No** guarda
  `requiereReceta`: se deriva de la clasificación.
- La clave anterior se toma de `identidadClave` guardada; si falta, se calcula
  con v1 según `identidadVersion`. La nueva se calcula con v2. Si cambia, se
  libera el índice viejo y se crea el nuevo dentro de la misma transacción.

**Comportamiento de pantalla:**

- Una ficha vieja `MEDICAMENTO` sin dosis ni forma muestra el bloque con los
  campos vacíos y el aviso "Completa la ficha farmacéutica para guardar".
- Una ficha `GENERAL` no muestra el bloque y no exige nada nuevo.
- Con stock/historial, envase, contenido y unidad siguen bloqueados. Se muestra
  una nota informativa: "El envase y el contenido están bloqueados porque este
  producto ya tiene stock o historial. La concentración, forma, condición y
  clasificación sí se pueden corregir."
- Cambiar de general a medicamento (o al revés) se permite con la validación
  correspondiente y queda en auditoría. Si BRIXO lo prohíbe, se bloquea el
  selector y se explica; no se implementa a medias.

**Tests de la fase:**

- `EditarContratoTest` (actualizar): dosis editable sin cambio físico; espejo
  legacy; `identidadVersion = 2`; auditoría de valores anteriores; reintento
  idempotente con campos nuevos.
- `EditarFichaFarmaceuticaTest` (nuevo): snapshot, `edicionYaAplicada`,
  `reaplicarLoEscrito` y validación de campos nuevos.
- `IdentidadFisicaReglaTest` (actualizar): dosis no es física; envase sí.

**Checkpoint:** editar una ficha vieja y una ficha con stock; compilar y correr
tests.

### Fase 4 — Lectura, detalle, filtros, búsqueda y mantenimiento de identidad

**Objetivo:** que lo guardado se vea y se encuentre igual en todas las
superficies, sin tocar ventas ni stock.

| Archivo | Cambio |
|---------|--------|
| `inventario/detallesdelproductoinventario/ui/ProductDetailFicha.kt` | Agregar filas para concentración, forma, condición, clasificación y registro; mostrar "Sin registro" cuando esté vacío; conservar ubicación, código y conservación. |
| `inventario/detallesdelproductoinventario/logica/ProductDetailMapper.kt` | `formatearClasificacion` delega en `ClasificacionControl.etiquetaClasificacion`; cubre `CON_RECETA`, `ANTIBIOTICO`, `PSICOTROPICO`, `ESTUPEFACIENTE` y legados. |
| `inventario/inventariopantallaprincipal/logica/InventarioFilterLogic.kt` | `esReceta` y `esVentaLibre` usan `ClasificacionControl.normalizarClasificacion`/`requiereRecetaDe`; `CON_RECETA` entra en el filtro de receta; `esControlado` conserva su significado. |
| `inventario/inventariopantallaprincipal/datos/ReparacionIdentidadRepository.kt` | Leer `identidadVersion` en la ficha cruda; no reescribir fichas v2 (se omiten para no pisar una clave que Crear/Editar ya mantienen); las v1 se siguen reparando con la clave v1 y sin marcarlas como v2. |
| `inventario/compartido/logica/ProductoParser.kt` | Ajuste final de `parseToPharm`: dosis real, envase real, resumen visual con dosis/forma cuando existan. |
| `inventario/compartido/modelo/MoldeProductos.kt` | Verificar que las propiedades nuevas lleguen a Detalle y a la herencia. |

**Tests de la fase:**

- `ProductDetailMapperTest` (nuevo o actualizar): etiquetas de las seis
  clasificaciones y legados.
- `InventarioFilterLogicTest` (nuevo o actualizar): `CON_RECETA` aparece en
  receta; `VENTA_LIBRE` no; `ANTIBIOTICO` sí; `CONTROLADO` sigue controlado.
- `ReparacionIdentidadHuellaTest` (actualizar): una ficha v2 se omite; una v1
  se repara con la clave v1.

**Checkpoint:** abrir Detalle de un producto nuevo y de uno viejo; probar los
filtros de receta/venta libre/controlado; compilar y correr tests.

### Fase 5 — Verificación final y cierre

1. Compilar: `gradlew.bat :app:compileDebugKotlin`.
2. Tests unitarios completos: `gradlew.bat :app:testDebugUnitTest`.
3. Pruebas manuales de la matriz (sección 7) y de la verificación mínima
   (sección 9.3).
4. Revisar que solo se tocaron los archivos de la sección 9.
5. Cerrar con las tres líneas de AGENTS.md y la verificación F12.

## 7. Matriz de pruebas

| # | Caso | Tipo | Resultado esperado |
|---|------|------|--------------------|
| 1 | Crear producto general sin campos farmacéuticos | Manual + unitario | Guarda; no exige nada nuevo; `tipoProducto=GENERAL`. |
| 2 | Crear medicamento completo | Manual + unitario | Guarda dosis, unidad, forma, condición, clasificación y registro. |
| 3 | Crear medicamento sin principio | Unitario + manual | Bloquea con "Escribe el principio activo del medicamento." |
| 4 | Crear medicamento sin concentración | Unitario + manual | Bloquea con "Indica la concentración con un número mayor a cero." |
| 5 | Crear medicamento con concentración 0 o texto | Unitario | Bloquea; no escribe. |
| 5b | Crear medicamento con concentración combinada `500/125` | Unitario | Guarda; cada parte es mayor a cero. |
| 6 | Crear medicamento sin forma | Unitario | Bloquea con "Elige la forma farmacéutica." |
| 7 | Crear medicamento sin condición comercial | Unitario | Bloquea con "Elige si el producto es comercial o genérico." |
| 8 | Crear medicamento sin clasificación | Unitario | Bloquea con "Elige la clasificación del medicamento." |
| 9 | Crear medicamento con `VENTA_LIBRE` | Unitario | `requiereReceta=false`. |
| 10 | Crear medicamento con `CON_RECETA` | Unitario | `requiereReceta=true`. |
| 11 | Crear medicamento con `ANTIBIOTICO`/`CONTROLADO`/`PSICOTROPICO`/`ESTUPEFACIENTE` | Unitario | `requiereReceta=true`; se guarda el código elegido. |
| 12 | Crear registro sanitario vacío | Unitario + manual | Guarda; el campo queda vacío. |
| 13 | Crear comercial y genérico con mismo nombre, envase, dosis y forma | Unitario + manual | Ambos se guardan; no son gemelos. |
| 14 | Crear el mismo producto dos veces | Unitario + manual | El segundo se bloquea como gemelo. |
| 15 | Crear 500 mg y 1 g del mismo nombre | Unitario + manual | Ambos se guardan; no son sospecha. |
| 16 | Editar ficha vieja `MEDICAMENTO` sin campos | Manual | Muestra el bloque vacío; no bloquea la consulta; exige completar para guardar. |
| 17 | Editar ficha vieja `GENERAL` | Manual | No muestra el bloque; no exige nada nuevo. |
| 18 | Editar producto con stock | Manual | Envase/contenido/unidad bloqueados; dosis/forma/condición/clasificación/registro editables; auditoría. |
| 19 | Editar solo el registro sanitario | Manual + unitario | Guarda sin cambio físico; auditoría; no mueve stock. |
| 20 | Editar dosis con stock | Manual + unitario | Guarda; no cambia la presentación física; no mueve stock. |
| 21 | Editar envase con stock | Manual | Bloquea con la explicación actual; no escribe. |
| 22 | Reintentar tras error de red | Manual | No duplica; `edicionYaAplicada` reconoce el mismo intento con campos nuevos. |
| 23 | Leer ficha v1 | Unitario + manual | Dosis vacía honesta; envase correcto; no muestra el envase como dosis. |
| 24 | Leer ficha v2 | Unitario + manual | Dosis y envase separados; forma/condición/registro visibles. |
| 25 | Buscar por principio activo | Manual | Encuentra el producto. |
| 26 | Buscar por dosis | Manual | Encuentra el producto. |
| 27 | IA con nombre "Amoxicilina 500 mg" | Unitario | Llena dosis 500 mg; no inventa envase. |
| 28 | IA con nombre "Caja x 20 tabletas de 500 mg" | Unitario | Llena envase 20 Tab y dosis 500 mg. |
| 29 | IA con nombre sin datos | Unitario | No llena nada; no inventa. |
| 30 | IA intenta llenar registro sanitario | Unitario | Se ignora; el campo queda vacío. |
| 31 | Dos terminales crean el mismo producto a la vez | Manual + unitario | El candado de identidad procesa uno y rechaza el otro sin duplicar. |
| 32 | Teclado al pasar de concentración a unidad | Manual | No parpadea, no se cierra, no sacude la pantalla. |

## 8. Criterios de aceptación

- [ ] Un producto general se crea sin ningún campo farmacéutico nuevo.
- [ ] Un medicamento no se guarda si falta principio, concentración, unidad,
      forma, condición o clasificación.
- [ ] El registro sanitario nunca es obligatorio.
- [ ] `requiereReceta` nunca se edita a mano y siempre coincide con la
      clasificación.
- [ ] La dosis y el contenido del envase se guardan en campos distintos y se
      leen distintos.
- [ ] `medidaConcentracion` sigue existiendo como espejo del envase, pero no se
      usa como dosis.
- [ ] Crear y Editar usan el mismo validador y los mismos mensajes.
- [ ] Una ficha vieja `MEDICAMENTO` muestra el bloque farmacéutico al editar.
- [ ] Una ficha vieja no se bloquea para consultar ni vender.
- [ ] Comercial y genérico con la misma dosis, forma y envase pueden coexistir.
- [ ] La identidad v2 distingue dosis, forma y condición; la v1 se sigue
      leyendo.
- [ ] Editar con stock permite corregir la ficha sanitaria y deja auditoría.
- [ ] Editar con stock no permite cambiar envase, contenido ni unidad.
- [ ] El Detalle, el resumen y la búsqueda muestran la misma verdad.
- [ ] La IA no llena el registro sanitario ni confunde dosis con envase.
- [ ] No se tocó ventas, stock, lotes, recepción, precios, reportes, permisos
      ni reglas de Firestore.
- [ ] No hay pantallas, pestañas ni pasos nuevos.
- [ ] `gradlew.bat :app:compileDebugKotlin` termina en `BUILD SUCCESSFUL`.
- [ ] `gradlew.bat :app:testDebugUnitTest` termina sin fallos.

## 9. Protocolo de revisión y evidencia

### 9.1 Archivos que se pueden modificar

Solo los listados en las fases 1 a 4. Si aparece la necesidad de tocar otro
archivo, **se para y se reporta** antes de editarlo.

### 9.2 Evidencia obligatoria al cerrar

El agente que ejecute el plan debe entregar:

1. **Archivos modificados:** tabla `archivo | cambio | verificación`.
2. **Comandos ejecutados:** texto exacto y resultado (`BUILD SUCCESSFUL`, tests
   passed).
3. **Pruebas manuales:** qué se probó, en qué dispositivo/tamaño y qué se vio.
4. **No verificado:** lo que no se pudo probar y por qué.
5. **Integridad F12:** confirmación de que los archivos ajenos siguen intactos,
   que no hay caracteres corruptos y que no se pisó trabajo de otra persona.
6. **Decisiones pendientes:** solo si existen.

### 9.3 Verificación manual mínima

- Crear un general.
- Crear un medicamento completo.
- Crear un medicamento con un campo faltante y comprobar que no se pierde lo
  escrito.
- Editar una ficha vieja de tipo `MEDICAMENTO`.
- Editar un producto con stock.
- Probar el teclado al alternar concentración y unidad.
- Probar en teléfono y en tablet horizontal.
- Probar un reintento tras error de red.

### 9.4 Prohibiciones de cierre

- No usar comandos git.
- No reescribir archivos en bloque con scripts.
- No dejar funciones, campos o archivos viejos sin uso.
- No cerrar con "compila" si la pantalla no se probó.
- No afirmar que algo funciona sin evidencia.

## 10. Condiciones de parada

Se detiene la ejecución y se consulta a BRIXO si:

1. Rechaza cualquiera de las decisiones 1 a 7 de la sección 3.
2. No confirma la lista de campos protegidos con stock/historial.
3. Pide que algún campo farmacéutico sea obligatorio también para generales.
4. Pide que el registro sanitario sea obligatorio o tenga un formato que no
   está definido.
5. Rechaza que la condición comercial forme parte de la identidad v2.
6. Prohíbe cambiar de general a medicamento (o al revés) con stock.
7. Pide tocar ventas, stock, lotes, recepción, precios, reportes, permisos o
   reglas de Firestore.
8. El catálogo de formas o unidades no cubre un producto real y no se autoriza
   ampliarlo.
9. Un archivo fuera de la lista necesita cambios.
10. El build falla en un archivo que no pertenece a esta tarea (posible otro
    trabajador): se para, se reporta archivo/hora/qué cambió y no se sobrescribe.
11. Un test existente falla por una causa ajena al cambio: se reporta, no se
    "arregla" a escondidas.

## 11. Riesgos y pendientes

- **Riesgo de identidad:** si BRIXO no acepta la condición comercial en la
  clave v2, comercial y genérico pueden chocar. Es la decisión 5; no se puede
  dejar para después.
- **Riesgo de lectura vieja:** las fichas v1 mostrarán la dosis vacía hasta que
  alguien las edite. Es honesto, pero puede sorprender. Debe explicarse en el
  cierre y, si BRIXO quiere, en una nota interna de la pantalla de Detalle.
- **Riesgo de catálogo:** una forma o unidad que la farmacia usa y no está en
  el catálogo bloqueará el guardado. El catálogo debe revisarse con BRIXO antes
  de la Fase 1.
- **Riesgo de stock:** cambiar la clasificación de un producto con stock no
  mueve inventario, pero cambia cómo se vende. Queda auditado; si BRIXO quiere
  un paso de confirmación, se define antes de la Fase 3.
- **Riesgo de IA:** la ayuda puede seguir equivocándose al interpretar un
  nombre. La regla es que solo llena campos vacíos y que la persona confirma;
  no se usa para datos clínicos ni registro sanitario.
- **Pendiente de verificación:** reglas de Firestore (no se tocan; se asume que
  aceptan los campos nuevos), formato legal del registro sanitario por país y
  catálogo completo de formas/unidades del mercado de la farmacia.
