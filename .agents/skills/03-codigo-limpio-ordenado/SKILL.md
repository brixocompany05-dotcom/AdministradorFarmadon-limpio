---
name: 03-codigo-limpio-ordenado
description: Exige de forma obligatoria y formal la creación de código limpio, ordenado, modular, con funciones dedicadas y documentación KDoc explicativa sin excepciones. Úsala en cada creación, modificación o refactorización de código.
---

# Estándar Obligatorio de Código Limpio, Ordenado y Modular

## Objetivo

Garantizar que todo el código escrito en Farmadon sea **impecablemente limpio, fácil de leer, modular, auto-explicativo y perfectamente mantenible**.
Cualquier archivo o componente que se cree o modifique debe cumplir con la separación formal de funciones y la documentación explícita de su funcionamiento sin ninguna excepción.

---

## 1. Reglas Innegociables de Orden y Estructura

### A. Funciones Dedicadas por Responsabilidad (Modularidad con Sentido)
- **El tamaño como señal, no como camisa de fuerza:** La cantidad de líneas por sí sola no determina si un archivo o función está mal diseñado. Forzar divisiones arbitrarias genera fragmentación innecesaria, microfunciones y saltos excesivos entre archivos.
- **Criterio de separación:** Extraer un componente o función cuando existan responsabilidades distintas, lógica difícil de probar, dependencias excesivas o partes que deban evolucionar por separado.
- **Encapsulamiento del estado local:** Si un selector o menú maneja su propio estado interactivo o efímero (ej. `expandido`), esa variable vive dentro del componente correspondiente y no contamina el estado del formulario o pantalla principal.

### B. Documentación KDoc con Valor Real (Sin Comentarios Redundantes)
- **Dónde es obligatorio:** Contratos públicos, interfaces, reglas de negocio, métodos de repositorios/servicios, decisiones de diseño no obvias, restricciones, algoritmos financieros e invariantes del sistema.
- **Dónde no sobrecargar:** En funciones privadas sencillas o evidentes, priorizar nombres autoexplicativos y código limpio antes que comentarios repetitivos que solo parafraseen el código.
- **Estructura cuando aporte valor:**

```kotlin
/**
 * [Propósito del componente, función o contrato].
 *
 * Explicación de la regla de negocio, invariante o decisión no obvia.
 *
 * @param [parametro] Rol del parámetro cuando no sea autoevidente por su tipo o nombre.
 * @return Significado del resultado retornado.
 */
```

### C. Estado Limpio sin Pre-Selecciones Falsas
- Los campos de selección (dropdowns, listas) **nunca** deben pre-seleccionar opciones automáticamente en azul o dar por sentado la decisión del usuario, salvo que el negocio lo exija explícitamente.
- Deben iniciar en blanco con un texto guía claro (ej. *"Selecciona el banco o canal..."*) para obligar a una elección consciente y activa de la persona.

### D. Nombres Claros y Legibles en Lenguaje de Negocio
- Los nombres de funciones y variables deben ser 100% descriptivos y estar alineados con el dominio de la farmacia y BRIXO (ej. `CampoSelectorBanco`, `ValidadorReportePago`, `BrixoCanalesPagoCard`).
- Prohibidas las abreviaturas crípticas (`sb`, `btn1`, `dataX`), variables genéricas o números mágicos sin constante explicativa.

### E. Espacio de Respeto en UI → dueña: `06-cerebro-diseno`

El espacio de respeto visual (títulos/datos con su fila limpia y las acciones en barra dedicada) **vive una sola vez** en [`06-cerebro-diseno`](../06-cerebro-diseno/SKILL.md); no se repite aquí.

---

## 2. Estructura de Ejemplo Obligatoria

Cualquier componente UI modular debe seguir esta estructura limpia:

```kotlin
// 1. Contenedor/Formulario Principal: Solo orquesta el flujo de los campos
@Composable
fun MiFormulario(
    uiState: MiUiState,
    onOpcionSeleccionada: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Invocación limpia de la función dedicada
        if (uiState.hayOpciones) {
            CampoSelectorOpcion(
                opcionSeleccionada = uiState.opcionSeleccionada,
                opcionesDisponibles = uiState.opcionesDisponibles,
                onOpcionSeleccionada = onOpcionSeleccionada
            )
        }
    }
}

// 2. Función Dedicada: Encapsula el diseño visual y su menú desplegable
/**
 * Campo selector desplegable para elegir una opción de la lista.
 *
 * Muestra un cuadro interactivo que abre un menú [DropdownMenu] con las opciones
 * disponibles. Inicia en blanco hasta que la persona elija una opción activamente.
 *
 * @param opcionSeleccionada Opción actualmente elegida por el usuario.
 * @param opcionesDisponibles Lista de opciones válidas a mostrar.
 * @param onOpcionSeleccionada Callback que notifica la nueva elección.
 */
@Composable
private fun CampoSelectorOpcion(
    opcionSeleccionada: String,
    opcionesDisponibles: List<String>,
    onOpcionSeleccionada: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }

    // Implementación limpia del selector...
}
```

---

## 3. Lista de Verificación de Calidad

Antes de dar por terminado cualquier cambio de código, se debe verificar rigurosamente:

- [ ] **¿Está modularizado con sentido?** Se separaron responsabilidades reales sin crear fragmentación artificial.
- [ ] **¿KDoc con valor real?** Los contratos públicos, interfaces y reglas no obvias están explicados sin comentarios redundantes.
- [ ] **¿El estado es honesto?** Los selectores no arrancan marcados en azul por defecto sin que el usuario haya elegido.
- [ ] **¿Espacio de respeto visual?** Se verificó contra `06-cerebro-diseno`: ningún texto o botón compite apretado en una sola fila.
- [ ] **¿Nombres claros?** Cada variable y función refleja el lenguaje del negocio.
- [ ] **¿Compilación sin advertencias?** El código compila limpio, sin variables sin uso ni importaciones obsoletas.
