---
name: diseno-apple-m3e-tablet
description: Autoridad de diseño visual, arquitectura espacial y rendimiento UI en Jetpack Compose para tablets horizontales (11"+ / >= 820.dp) en Farmadon y BrixoPanel: estética Apple + Material 3 Expressive (R31), ahorro de fatiga (R32), espacio de respeto visual, rendimiento GPU/Lazy (R34) y soporte nativo Claro/Oscuro.
---

# Diseño Moderno Apple + M3E para Tablet Horizontal (2026)

## Regla madre
Farmadon y BrixoPanel viven en tablets horizontales (>= 820.dp). Cada pantalla combina la sobriedad, luminosidad y jerarquía de Apple (iPadOS / Linear / Stripe) con la ergonomía táctil orgánica de Material 3 Expressive (M3E). Prohibido el look de Android antiguo, formularios ERP de 2020 o pantallas de celular estiradas de borde a borde.

---

## 1. Estímulos y Frenos Automáticos
Si al diseñar o escribir `@Composable` detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Usas `Icons.Default.*` o `Icons.Outlined.*` de Material | **PROHIBIDO (R31).** Reemplaza por FeatherIcons (o TablerIcons / glifos finos SF-Style) dentro de insignias Apple cuando aplique. |
| Usas `CircularProgressIndicator` o `LinearProgressIndicator` clásicos | **REEMPLAZA.** Usa `CargaApple` o pistas propias del sistema de diseño. |
| Una tarjeta, modal, panel de detalle o estado vacío tiene `.fillMaxSize()` o `.fillMaxHeight()` dejando grandes huecos en blanco | **ABRAZA EL CONTENIDO.** Usa `verticalAlignment = Alignment.Top`, `wrapContentHeight()` y `heightIn(max = ...)` para que la superficie ajuste su altura real. |
| Hay una `Card` o superficie con borde dentro de otra `Card` (Card-inside-Card) | **APLANA.** Usa una sola capa limpia con borde fino (0.5.dp) y esquinas generosas (18.dp–22.dp), separando secciones con aire o divisores de 0.5.dp. |
| Un formulario o pantalla de ajustes estira inputs de lado a lado en los 1200.dp de la tablet | **CONTÉN EL ANCHO.** Centra en `widthIn(max = 960.dp..1080.dp)` con respiro lateral cómodo (20.dp–24.dp). |
| Un título o dato compite apretado en la misma fila con varios botones de acción | **ESPACIO DE RESPETO.** Dale su fila limpia al título/dato y coloca las acciones en una barra o zona dedicada. |
| Escribes colores fijos (`Color(0xFF...)`) directo en una pantalla o componente | **USA TOKENS.** Usa exclusivamente `EstiloApple` / `FDColors` / `TokensFarmadon` para garantizar contraste total en Modo Claro y Oscuro. |
| Pones cajas de texto numéricas en "0" / "0.00" para elegir topes, plazos, roles o cantidades pequeñas | **CONVIERTE EN WIDGET.** Usa steppers cápsula − / +, píldoras táctiles de 1 toque o interruptores Apple. |
| Un `LazyColumn`/`LazyRow` no tiene `key = { it.id }` o compone listas enteras en `Column` con `verticalScroll` | **OPTIMIZA (R34).** Usa listas perezosas paginadas con `key` estable y `contentType`; jamás compongas colecciones completas ni pestañas ocultas a la vez. |
| Una animación de skeleton o pulso lee estado animado en composición en vez de GPU | **MUEVE A GPU.** Usa `Modifier.graphicsLayer { alpha = ... }` y transiciones <= 160ms. |

---

## 2. Arquitectura Espacial para Tablet Horizontal

### A. Patrones de distribución obligatorios
- **Configuración, formularios y gestión:** Contenedor centrado con `widthIn(max = 960.dp..1080.dp)` y respiro (20.dp–24.dp). Nunca inputs de borde a borde.
- **Maestros y ajustes (35% / 65% o 36% / 64%):** Izquierda = riel o directorio compacto; derecha = panel interactivo o expediente.
- **Operativo de mostrador / POS (60% / 40%):** Izquierda = búsqueda y carrito; derecha = liquidación y cobro ejecutivo de una sola pieza, sin scroll innecesario.
- **Espacio de respeto visual (delegado por `04-codigo-limpio-modular`):** Títulos, montos y datos clave tienen su propia fila limpia y legible; las acciones viven en su barra o bloque dedicado sin competir apretadas en una misma línea.

### B. Navegación, pantalla completa y zonas seguras
- **Barra lateral vs. Pantalla completa:**
  - Las raíces operativas y la raíz principal de Configuración mantienen el menú lateral.
  - Al entrar a un apartado hijo de configuración (Métodos de pago, Reglas de caja, Sedes, Personal, Suscripción, Emisor fiscal), la vista pasa a pantalla completa sin menú lateral, con un botón circular limpio Volver (38.dp) en la cabecera.
- **Retroceso LIFO estricto:** Lo último que se abre es lo primero que se cierra (diálogo / overlay ➔ detalle ➔ pestaña ➔ raíz).
- **Insets y zonas seguras:** Aplicar siempre `WindowInsets.systemBars` e `imePadding()`. Prohibido que burbujas flotantes (ej. Soporte) tapen botones primarios como Cobrar o Guardar.

---

## 3. Estética Vívida Apple + M3E (§R31)
- **Insignias Apple con iconos modernos:** En menús y cabeceras de sección, montar el icono (FeatherIcons / SF-Style) dentro de un cuadrante redondeado (36.dp–38.dp, `RoundedCornerShape(11.dp)`) con color semántico vivo (azul, índigo, verde, turquesa, púrpura, ámbar o grafito) y degradado vertical sutil; en estado bloqueado o inactivo, atenuar en gris de pista.
- **Tarjetas Héroe luminosas:** En vistas de estado protagonista (Suscripción, resúmenes financieros, planes activos), abrir con una Tarjeta Héroe con degradado vivo (índigo/azul = activo, ámbar = por vencer, carmesí = vencido), insignia cristalina de estado, cifras tabulares (`fontFeatureSettings = "tnum"`) y barra de ciclo integrada, seguida de métricas Bento sin doble borde.
- **Widgets visuales en vez de inputs muertos:**
  - Cantidades pequeñas o copias ➔ cápsula stepper − / +.
  - Topes, plazos, descuentos o roles frecuentes ➔ píldoras táctiles de 1 toque (Sin límite, Hasta 10%, 7 días, Cajero).
  - Decisiones binarias ➔ interruptores Apple con subtítulo de 1 línea máximo.
- **Estado visual en vez de prosa:** Sustituir párrafos explicativos por insignias cápsula, micro-gráficos o un resumen vivo de 1 línea ("En caja pueden descontar hasta 10% por venta"). Los errores reales conservan siempre su causa y salida clara (11 / 15).
- **Superficies de una sola capa:** Borde fino (0.5.dp), esquinas de 18.dp–22.dp, divisores de 0.5.dp y tokens nativos para Modo Claro y Modo Oscuro.

---

## 4. Socio de Diseño y Ahorro de Fatiga (§R32)
Antes de diseñar o tocar una pantalla en tablet:

- **Recorre la jornada real de 8 horas:** Evalúa fatiga visual, distancia al pulgar/mouse y pasos repetitivos.
- **Elimina pasos forzados:** Si un alta rápida (ej. Crear colaborador) cabe limpia en una vista con rol en píldoras y ayudas de 1 toque (sugerencia de correo desde el nombre, generación de clave legible), prohibido dividirla en un wizard artificial de 3 pantallas de "Continuar ➔ Continuar".
- **Automatiza lo obvio con revelación progresiva:** Reglas legales o sanitarias vigentes de la configuración del país/farmacia (`05-reglas-negocio-producto` · R12) rigen automáticamente sin llenar la vista principal de interruptores; matrices complejas (ej. permisos avanzados) nacen resueltas por rol y plegadas bajo demanda.
- **Multimodalidad real:** Todo flujo debe operar con fluidez usando toque en tablet, mouse, teclado físico (Enter) y escáner de código de barras.
- **Reporte visual sin pendientes:** Al entregar cambios visuales, incluir un apartado breve «Mejoras UX aplicadas» dentro del cierre oficial (`18-cierre-cero-pendientes` · R30), sin mezclar pendientes ni tareas abiertas.

---

## 5. Fluidez y Rendimiento en Tablet (§R34)
- **Listas perezosas y paginadas:** Primera página acotada; usar `LazyColumn`/`LazyRow` con `key` estable y `contentType`. Nunca componer dos pestañas ocultas simultáneamente.
- **Cero trabajo pesado en composición:** Cálculos, ordenamientos y filtros viven fuera de `@Composable` y fuera del hilo principal (`07-ssot-derived-state-udf`).
- **Animaciones y overlays sin saltos:**
  - Transiciones rápidas (<= 160ms).
  - Skeletons ligeros con pulso en GPU (`Modifier.graphicsLayer { alpha = ... }`).
  - Colocación síncrona en overlays flotantes (cero saltos visuales de esquina al cambiar de pantalla).
- En pantallas con listas densas, validar suavidad de frames con `adb shell dumpsys gfxinfo`.

---

## 6. Molde Canónico en Jetpack Compose

```kotlin
// Superficie limpia de una sola capa: abraza su altura, borde 0.5.dp, cero Card-inside-Card
@Composable
fun TarjetaSeccionApple(
    titulo: String,
    icono: ImageVector, // Siempre FeatherIcons / SF-Style
    colorInsignia: Color,
    montoResumen: String? = null,
    acciones: @Composable RowScope.() -> Unit = {},
    contenido: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(), // Nunca .fillMaxHeight() dejando huecos vacíos
        shape = RoundedCornerShape(20.dp),
        color = TokensFarmadon.superficieTarjeta,
        border = BorderStroke(0.5.dp, TokensFarmadon.bordeSutil)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Fila limpia de identidad (Espacio de Respeto Visual)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(colorInsignia, colorInsignia.copy(alpha = 0.82f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = titulo,
                    style = TokensFarmadon.tituloSeccion,
                    modifier = Modifier.weight(1f)
                )
                if (montoResumen != null) {
                    Text(
                        text = montoResumen,
                        style = TokensFarmadon.cifraDestacada.copy(
                            fontFeatureSettings = "tnum" // Cifras tabulares alineadas
                        )
                    )
                }
            }

            contenido()

            // Barra dedicada para acciones (nunca apretadas junto al título)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = acciones
            )
        }
    }
}
```

---

## 7. Fronteras entre Skills (Cero Solapamiento)
- Reglas fiscales/sanitarias por país y configuración multi-cliente (R12) ➔ `05-reglas-negocio-producto`.
- Estado derivado, `derivedStateOf` y cero copias de negocio en `remember` ➔ `07-ssot-derived-state-udf`.
- Preferencias personales editables (densidad, atajos, sidebar, tema · R29) y avisos serenos ➔ `13-cerebro-experiencia-ux`.
- Precarga de historial confirmado, borradores automáticos y toasts de 3–4s (R33) ➔ `14-ahorro-trabajo-usuario`.
- Cierre oficial sin pendientes (R30) ➔ `18-cierre-cero-pendientes`.

---

## 8. Gate de Auditoría Pre-Entrega
Antes de dar por cerrada cualquier pantalla o cambio visual en tablet, verificar:

- [ ] **Escala tablet horizontal:** Contenedores acotados (960–1080.dp), proporciones 35/65 o 60/40, pantalla completa con botón Volver (38.dp) en apartados hijos y respeto de `systemBars` + `imePadding()`.
- [ ] **Cero look antiguo (R31):** 100 % FeatherIcons/SF-Style, insignias Apple (11.dp), `CargaApple` (cero spinners clásicos de Material) y cero Card-inside-Card.
- [ ] **Altura real y espacio de respeto:** Ninguna tarjeta/modal se estira dejando huecos vacíos ni aprieta títulos y botones en la misma fila.
- [ ] **Ahorro de fatiga (R32):** Widgets táctiles (−/+, píldoras, interruptores), cifras tabulares (`tnum`) y soporte fluido de toque, mouse, teclado y escáner.
- [ ] **Rendimiento y temas (R34):** Contraste verificado en Claro/Oscuro, listas Lazy paginadas con `key`, animaciones <= 160ms y pulso en GPU (`graphicsLayer`).
