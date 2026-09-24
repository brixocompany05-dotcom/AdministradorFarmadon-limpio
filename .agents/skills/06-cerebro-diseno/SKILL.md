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

## Comportamiento adaptable

- No se fija un ancho único sin comprobar el espacio disponible.
- Cuando una parte no cabe, se reorganiza sin cortar texto ni esconder información esencial.
- Se prueban varios anchos representativos antes de afirmar que una pantalla está lista.
- Se respetan `WindowInsets.systemBars` y los colores y textos del tema.
- Las acciones se adaptan sin desaparecer de forma engañosa.
- Se mantienen búsqueda, filtros y selección cuando la vista cambia de tamaño.

## Estados y retroalimentación

Toda vista que consulte datos debe poder mostrar:

- carga;
- vacío real;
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
- [ ] Los elementos importantes siguen visibles en los anchos soportados.
- [ ] Las acciones principales son visibles y se bloquean al procesarse.
- [ ] Carga, vacío, error, actualización y pendiente son honestos.
- [ ] No se inventaron datos ni se añadieron componentes sin propósito.
- [ ] Se verificó el flujo real, no solo la compilación.
