---
name: 22-diseno-moderno-2026
description: Regla obligatoria de diseño visual moderno (2026+ · Apple HIG + Material 3 Expressive) para Farmadon y BrixoPanel: prohíbe estrictamente componentes y estética de años anteriores (2020–2024) como cajas dentro de cajas, exceso de chips de colores, cabeceras recargadas, botones cuadrados antiguos, íconos obsoletos o animaciones rígidas.
---

# Diseño Moderno 2026+ (Cero Estética Vieja 2020–2024)

Esta skill es **obligatoria** junto con `diseno-apple-m3e-tablet` y `21-separacion-accion-informacion` cada vez que se cree, edite o revise cualquier pantalla, modal, panel, lista, botón, ícono o animación en Farmadon y BrixoPanel.

## 1. Estrictamente Prohibido (Estética Vieja 2020–2024)

1. **Cajas dentro de cajas (tarjetas anidadas):** prohibido apilar sub-tarjetas con bordes y sombras dentro de otra tarjeta cuando basta un divisor fino (`0.5.dp`) o aire limpio (`16–20.dp`).
2. **Lluvia de chips y pastillas de colores:** prohibido llenar la pantalla o cabecera con badges (`Paso 1`, `Paso 2`, chip del nombre del producto, chip de guía, etiquetas de colores).
3. **Cabeceras recargadas:** prohibido poner botones de texto (`< Lote`) + chips + botones de ayuda compitiendo con el título. Arriba solo va una flecha circular limpia (`←`), el título claro y, si aporta valor real, un subtítulo discreto debajo.
4. **Selectores en cajitas cuadradas apretadas:** prohibido usar botones cuadrados pequeños con texto centrado para elegir opciones; en tablet 11" se sienten viejos e incómodos al tacto.
5. **Textos pasivos pintados de colores:** si hay un estado (`Agotado`, `En mínimo`, `1 reclamo`), el color vive **solo** en el punto indicador (`7.dp`), nunca en el texto completo.
6. **Recuadros informativos con borde de color:** prohibido encerrar avisos pasivos en cajas azules, naranjas o verdes que compiten con las acciones.
7. **Íconos pesados/obsoletos y animaciones rígidas:** prohibido usar íconos toscos estilo Material 2020 o transiciones lineales/bruscas; usar `FeatherIcons` limpios y animaciones fluidas con `spring` / GPU (`graphicsLayer`).

## 2. Estándar Obligatorio 2026+ (iPadOS / Apple HIG + M3E)

- **Jerarquía por espacio y tipografía, no por bordes:** fondo limpio (`EstiloApple.fondoAgrupado`), un único contenedor limpio por bloque (`RoundedCornerShape(20–24.dp)`), y separación interna mediante aire y divisores finos de `0.5.dp`.
- **90 % neutro, 10 % acento:** superficies neutras y texto de alto contraste (`FDColors.TextPrimary` / `FDColors.TextSecondary`). El color aparece **solo** en:
  1. El punto mínimo de estado (`7.dp`).
  2. El anillo/check de la opción seleccionada.
  3. El botón principal de confirmar la acción.
- **Listas agrupadas (*Inset Grouped*) para elegir opciones:** un único contenedor agrupado con filas cómodas (`padding(horizontal = 14.dp, vertical = 11.dp)`), ícono discreto a la izquierda, título + subtítulo breve y check limpio a la derecha.
- **Simetría absoluta entre paneles:** cuando haya dos columnas lado a lado (ej. acción + resumen), ambas deben arrancar y terminar exactamente a la misma altura, sin una tarjeta estirada y otra encogida.
- **Navegación prudente sin competir:** para retroceder dentro de un flujo guiado, usar una flecha circular pequeña y neutra (`30.dp`) junto al título de la tarjeta, nunca pastillas flotantes arriba.
- **Animaciones propias de la acción:** cada confirmación clave muestra una animación fluida y específica en GPU (`120fps`) antes de regresar automáticamente.
