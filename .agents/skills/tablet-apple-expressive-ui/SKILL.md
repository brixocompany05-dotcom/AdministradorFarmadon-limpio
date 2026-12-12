---
name: tablet-apple-expressive-ui
description: Diseña interfaces modernas para tablet de 11 pulgadas combinando la estética premium limpia estilo Apple con la fluidez y ergonomía de Material 3 Expressive, generando mockups interactivos en HTML para previsualizar. Usar cuando el usuario pida diseñar, rediseñar, prototipar o crear mockups, pantallas o vistas de apps para tablet de 11 pulgadas con acabado premium, limpio, estilo Apple o Material Expressive sin verse como Android tradicional.
---

# Tablet Apple Expressive UI

Crea mockups interactivos en HTML para tablets de 11 pulgadas que combinan la sofisticación, limpieza y sobriedad del diseño Apple (iPadOS) con las microinteracciones elásticas, formas orgánicas y ergonomía táctil de Material 3 Expressive.

## Cuándo usar esta skill

- El usuario pide diseñar o rediseñar una pantalla para tablet de 11 pulgadas con acabado moderno y premium.
- El usuario solicita un mockup o prototipo en HTML para previsualizar una interfaz estilo Apple combinada con fluidez Material Expressive.
- El usuario quiere evitar el aspecto típico de Android (saturado, denso o lleno de chips) y priorizar claridad, espacio y controles visuales directos.

## Especificaciones del lienzo (Tablet 11 pulgadas)

- **Proporción y viewport:** diseñar por defecto en horizontal 16:10 (`1280x800` px lógicos), ajustado al espacio real de una tablet de 11 pulgadas.
- **Marco de previsualización:** encapsular el mockup en un marco de tablet moderno y sobrio (bisel delgado, esquinas redondeadas, barra de estado minimalista y barra de gestos inferior), centrado y autoescalado para verse completo sin recortes.
- **Pantalla única sin scroll vertical:** en vistas operativas, diseñar para que todo quepa cómodamente en `1280x800` sin scroll vertical innecesario. Usar paginación limpia (por ejemplo, hasta 10 elementos por página) en listas o tablas.
- **Proporciones equilibradas:** usar layouts de doble panel bien balanceados (como `65/35` o `70/30`) o barra lateral delgada + área principal amplia. Nunca dejar paneles derechos excesivamente anchos ni elementos sueltos fuera de su contenedor.
- **Ergonomía táctil:** mantener objetivos táctiles cómodos de al menos `44px` a `48px`, márgenes externos de `20px` a `24px` y aire generoso entre bloques.

## Sistema visual híbrido (Apple Premium + Material Expressive)

- **Paleta neutra y sobria:** usar fondos claros estilo Apple (`#F5F5F7` o `#F2F2F7`), tarjetas blancas puras (`#FFFFFF`) y superficies secundarias muy sutiles (`#EBEBF0`). Emplear un único color de acento bien dosificado para la acción principal y estados activos, evitando tonos pastel saturados o temáticas recargadas de Material You.
- **Profundidad sutil y cristal:** separar contenedores con contraste suave, bordes casi imperceptibles (`1px solid rgba(0, 0, 0, 0.06)`), sombras difusas ligeras y translucidez (`backdrop-filter: blur(20px)`) en barras flotantes o modales.
- **Tipografía aireada y mínimo texto:** usar `-apple-system, BlinkMacSystemFont, "SF Pro Display", "Inter", sans-serif` junto a iconos lineales limpios (`Material Symbols Rounded` con trazo fino o iconos SVG minimalistas). Reducir etiquetas al mínimo, usar *sentence case* y crear jerarquía clara por tamaño, peso y contraste.
- **Formas y movimiento Expressive:** combinar tarjetas de esquinas generosas (`20px` a `24px`) con botones tipo píldora (`9999px`) y micro-cambios de radio al seleccionar (*shape morphing* sutil). Aplicar transiciones fluidas con curva elástica controlada (`cubic-bezier(0.34, 1.4, 0.64, 1)`, `220ms` a `300ms`) en hover, taps, segmentados y paneles.
- **Widgets visuales directos:** priorizar controles claros e inmediatos como steppers `+/-`, selectores segmentados, switches limpios, filas interactivas limpias y barras de acciones ordenadas.

## Flujo de trabajo

1. **Definir la pantalla y limpiar el contenido:** identificar la tarea principal, eliminar texto redundante y usar datos realistas coherentes con el negocio o contexto del usuario (nunca *Lorem Ipsum*).
2. **Estructurar el layout para 11 pulgadas:** elegir una arquitectura limpia y contenida en una sola pantalla (*Navigation Rail* minimalista o sidebar delgada + contenido principal + panel lateral compacto si aplica).
3. **Generar el mockup HTML autocontenido:** crear un archivo HTML completo con CSS moderno (variables de diseño, Flexbox/Grid o Tailwind CDN) e iconos limpios. Si hay herramienta de previsualización web interactiva disponible, renderizarlo directamente ahí.
4. **Agregar interactividad real:** incluir JavaScript ligero para probar controles clave (selectores segmentados, steppers `+/-`, paginación, selección de filas, apertura de modales o cambio de tema Claro/Oscuro).
5. **Auditoría anti-Android clásico:** revisar antes de entregar que no existan textos cortados, chips amontonados, FABs gigantes estorbando, barras superiores gruesas ni ruido visual.

## Errores comunes a evitar

- **No parecer Android tradicional:** prohibido usar AppBars oscuras o de color sólido, FABs flotantes invasivos, listas llenas de badges/chips de colores, divisores oscuros entre cada fila o tonos pastel lavanda/verde típicos de plantillas M3 genéricas.
- **No saturar con texto:** si un dato se entiende con una cifra, icono o widget visual, eliminar la frase explicativa.
- **No estirar vistas móviles:** aprovechar los `1280px` de ancho con paneles estructurados, alineación impecable y espacio en blanco intencional.
