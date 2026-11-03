---
name: 06-cerebro-diseno
description: Guía la interfaz para tablet horizontal, escritorio y ventanas grandes: contexto, estados honestos, adaptabilidad y accesibilidad. Úsala en pantallas y experiencia.
---

# 06 — Cerebro de diseño

## Propósito

Crear interfaces claras para tablet horizontal, escritorio y ventanas grandes. La interfaz debe conservar el contexto, mostrar la información necesaria y funcionar en distintos anchos sin texto cortado, solapamientos ni pérdida de contexto.

## Principios

- La pantalla es una herramienta de trabajo, no una colección de tarjetas.
- Se conserva el contexto mientras la persona realiza la tarea.
- Se usa el espacio horizontal para comparar, editar y decidir.
- Se prioriza el contenido real sobre la decoración.
- Se respetan el tema, los límites seguros de la ventana y la accesibilidad.
- Las acciones principales son visibles y se bloquean mientras se procesan.
- Las opciones sin propósito no se agregan.

## Jerarquía Visual y Diferenciación Clara

- **Diseño plano sin ruido de tarjetas (Cero tarjetas anidadas):** No se encasillan datos informativos en cajas o tarjetas elevadas (cards). La información de consulta se presenta como texto directo y limpio, evitando confusión visual con elementos interactivos.
- **Cero funciones diferentes con el mismo diseño visual (Innegociable):** Elementos con propósitos o comportamientos distintos **nunca** deben verse iguales.
  - Los **campos de entrada de texto escrito** (`TextField`) lucen como campos de entrada de texto para teclado.
  - Los **selectores desplegables** (`Dropdown`) incluyen íconos contextuales e indicadores claros de lista/desplegable (`ArrowDropDown`).
  - Las **zonas de carga o adjunto de archivos/foto** (`Dropzone`) lucen como áreas de carga de archivos (con íconos de cámara/subida y botones claros de adjuntar).
  - La **información de lectura/consulta** nunca utiliza cajas interactivas ni parece un botón o campo editable.
- **Cero acciones ni botones duplicados en la misma vista (Innegociable):** Si un control (como un stepper o selector numérico) ya integra un botón o acción rápida (ej: botón interno `Todo`), está estrictamente prohibido añadir otro botón idéntico al lado (`Todo (X)`). Cada acción debe existir exactamente una vez en su lugar más ergonómico. Compilar con éxito (`BUILD SUCCESSFUL`) no es suficiente: la IA debe pensar y visualizar críticamente la pantalla completa antes de dar por bueno un cambio.
- **Diferenciación inconfundible de elementos:**
  - **Títulos (`Heading`):** Grandes, en negrita y con alta jerarquía visual.
  - **Subtítulos y etiquetas (`Subheading / Label`):** Tamaño medio y peso destacado para organizar secciones o nombres de campos.
  - **Mensajes y explicaciones (`Body`):** Lectura fluida, peso normal y color de texto secundario.
  - **Botones y campos accionables:** Tienen una forma táctil interactiva inconfundible (colores de acción, bordes de enfoque claros e ícono explícito) para que la persona distinga de inmediato qué se puede presionar o editar vs. qué es lectura.

## Patrones preferidos

Estos son puntos de partida, no legislación universal:

- navegación lateral para el recorrido principal;
- documento continuo para formularios complejos;
- panel de resumen o liquidación cuando aporte valor;
- tabla o filas estructuradas para registros comparables;
- panel lateral para edición contextual;
- lista y detalle cuando la relación deba permanecer visible;
- pestañas para información relacionada, no como navegación principal;
- diálogo solo para una confirmación corta o una decisión que necesite atención inmediata;
- panel adaptable para filtros o selecciones grandes.

Si una tarea necesita una excepción, se explica por qué. No se agrega una superficie nueva solo para cumplir una regla de estilo.

## Comportamiento adaptable y Resultados Exigibles

El foco está en el **resultado visual y funcional**, permitiendo elegir la implementación más sencilla que lo cumpla:

1. **Diseño limpio y sin saturación:** No encasillar información de lectura en tarjetas innecesarias.
2. **Controles distinguibles:** Campos de texto, desplegables, zonas de carga y botones deben tener propósitos visuales evidentes e inconfundibles.
3. **Desplegables y menús alineados:** Todo menú desplegable o popup debe quedar alineado visualmente con su campo o botón de origen, evitando que se desborde o tome anchos globales desproporcionados respecto a la pantalla.
4. **Adaptación fluida:** Probar que la interfaz se adapte sin cortar texto, solapar elementos ni perder el contexto de la tarea en diferentes anchos de ventana (teléfono, tablet y escritorio).
5. **Respeto a insets del sistema:** Respetar barras de estado y navegación (`WindowInsets.systemBars`) y tokens de color y tipografía del tema.
6. **Espacio de respeto y respiro visual (Cero hacinamiento ni textos aplastados):**
   - **Prohibido encimar o aplastar textos con botones:** Nunca amontonar en una misma fila horizontal títulos o datos informativos junto a múltiples botones o acciones que compitan por el ancho de la pantalla, forzando a que las palabras se partan, se desborden o queden aplastadas por debajo.
   - **Espacio garantizado para el contenido:** Los títulos, etiquetas y valores principales (nombres de ubicación, productos, códigos) deben contar con su propio espacio horizontal libre de competencia (ancho completo o `weight(1f)` desahogado).
   - **Separación limpia entre cabecera y acciones:** Si un bloque, tarjeta o fila tiene información y botones de acción (ej: *"Cambiar"*, *"Desasignar"*, *"Eliminar"*), las acciones habitan su propia barra o fila inferior dedicada con un divisor o espaciado generoso, garantizando que todo se lea con holgura y los botones sean fáciles de tocar sin apretar el texto.
   - **Márgenes de seguridad:** Todo elemento debe contar con espaciados visuales cómodos (`spacedBy`, `padding`) para evitar sensación de asfixia o compresión.
7. **Fluidez, Transiciones Rápidas y Movimiento Natural (Cero Pesadez, Cero Jaloneo):**
   - **Tiempos de respuesta inmediatos (160ms - 220ms):** Toda transición de interfaz (abrir, cerrar, aparecer, desaparecer, contraer sidebar, expandir paneles o alternar modos) debe sentirse instantánea, ligera y natural. Prohibido usar curvas lentas, demoras artificiales o resortes pesados como `Spring.StiffnessLow` que producen sensación de "jaloneo", arrastre o chicle pegado.
   - **Especificación canónica de movimiento:**
     - En Compose, usar siempre `spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy)` para cambios de tamaño, padding o rotación física sin rebotes raros.
     - Para desvanecimientos (`alpha`) o apariciones de contenido, usar `tween(durationMillis = 180, easing = FastOutSlowInEasing)`.
   - **Paneles divididos y maestros (100% a 50/50 dinámico):**
     - Si no hay un registro o detalle seleccionado, la pantalla o listado principal ocupa el **100% del ancho**, ofreciendo máximo confort y visibilidad para trabajar.
     - Al seleccionar un registro, el panel de detalle entra de inmediato de forma fluida (división 50/50 o adecuada).
     - El panel de detalle debe incluir siempre una acción directa de cierre (`X` táctil circular) y permitir deseleccionar con un segundo toque en la tarjeta de la lista para replegarse al instante al 100% sin trabas ni demoras.
   - **Cero bloqueos en interacción:** Abrir o cerrar paneles o menús jamás debe congelar el hilo principal ni retrasar toques posteriores.
8. **Cero parpadeo de teclado al alternar campos (Experiencia de entrada fluida - Innegociable):**
   - Ninguna IA debe crear o modificar un campo de texto olvidando esta experiencia: cuando el teclado está abierto y el usuario pasa de un campo a otro, el teclado debe permanecer firme y visible sin cerrarse, parpadear ni sacudir el formulario.
   - **Requisitos de implementación obligatorios:**
     - Enlace de foco directo al editor de texto (`BasicTextField` / `TextField`), nunca a contenedores visuales externos.
     - Autocorrección innecesaria desactivada (`autoCorrectEnabled = false`) para evitar reinicios pesados de IME.
     - Márgenes suaves de desplazamiento visible sobre teclado (~24dp, prohibidos saltos violentos de ~90dp).
     - Aplicar `.imePadding()` en el contenedor del modal/formulario para que el contenido se ajuste armónicamente con el teclado.

## Estados y retroalimentación

Toda vista que consulte datos debe poder mostrar:

- carga;
- vacío real (una sucursal aún no tiene datos: mensaje honesto, sin filtrar nada);
- vacío por búsqueda o filtro sin coincidencias: **nunca** el mismo mensaje que el vacío real; aquí siempre se ofrece un toque rápido para *Limpiar filtros*;
- error real con siguiente paso;
- datos anteriores que se están actualizando;
- estado pendiente, si la operación aún no tiene confirmación.

Un error no se disfraza como vacío. Un dato viejo se marca como viejo mientras se actualiza. Un éxito solo se muestra cuando la operación fue confirmada.

## Accesibilidad y trabajo

- Las acciones importantes tienen una alternativa con pantalla táctil, ratón y teclado cuando corresponda.
- El foco es visible.
- El texto mantiene contraste suficiente.
- Los estados no dependen únicamente del color.
- Los mensajes dicen qué ocurrió y qué puede hacer la persona después.
- No se agregan atajos, notificaciones, auditorías, historiales o centros de notificaciones sin una necesidad real.

## Datos y ejemplos

Los bocetos sirven para explicar la experiencia, no para introducir datos de prueba en la aplicación. Los nombres, montos, fechas y estados de un ejemplo no se copian a la pantalla real. La información que se muestra al usuario sale de una fuente verificada.

## Antes de terminar una pantalla

- [ ] La persona sabe dónde está, qué está haciendo y cuál es el siguiente paso.
- [ ] No hay texto cortado, solapamiento ni pérdida de contexto.
- [ ] Se respetó el espacio de respeto: ningún título, dato o botón está aplastado, hacinado o forzado a quedar por debajo de otros controles.
- [ ] Fluidez y movimiento natural: transiciones rápidas (160-220ms, sin StiffnessLow ni arrastre pesado), paneles que abren y cierran de inmediato y se repliegan limpiamente al 100%.
- [ ] Fluidez de teclado: al alternar entre campos con el teclado abierto, este permanece firme sin parpadear ni cerrarse/reabrirse.
- [ ] Los elementos importantes siguen visibles en los anchos soportados.
- [ ] Las acciones principales son visibles y se bloquean al procesarse.
- [ ] Carga, vacío, error, actualización y pendiente son honestos.
- [ ] No se inventaron datos ni se añadieron componentes sin propósito.
- [ ] Se verificó el flujo real, no solo la compilación.
