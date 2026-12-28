# We Rise DFW — Guía de usuario

> **Traducciones:** [English](USER_GUIDE.md) · [Español](USER_GUIDE.es.md) · [العربية](USER_GUIDE.ar.md) · [中文](USER_GUIDE.zh.md)

Una explicación clara y sencilla de cómo funciona la aplicación. No se requieren conocimientos técnicos.

---

## Para qué sirve esta aplicación

We Rise DFW te ayuda a encontrar lugares cercanos que ofrecen **comida**, **ropa** o **un lugar para quedarte** en el área de Dallas / Fort Worth. Tocas un botón y te muestra qué hay cerca de ti en este momento — junto con la dirección, el teléfono, el horario y el sitio web.

Funciona ya sea que tu situación sea pasajera, prolongada, o simplemente un día difícil. No hay registro. No hay cuenta. La aplicación no te rastrea.

---

## Qué hay en la pantalla principal

Cuando abres We Rise DFW, la pantalla está dividida en varias zonas, de arriba abajo:

**Barra superior** — el nombre de la aplicación y un ícono de configuración (engranaje ⚙) a la derecha.

**Mapa** (mitad superior) — un mapa del área de DFW. Después de buscar, este mapa mostrará puntos de colores para los lugares cercanos:
- 🟢 **Punto verde** = abierto en este momento
- 🔴 **Punto rojo** = cerrado en este momento
- ⚪ **Punto gris** = horario no disponible (llama antes para confirmar)

**Pestañas** — tres pestañas en el medio: **Comida**, **Ropa**, **Alojamiento**. Toca una para ver ese tipo de proveedor. El mapa también se actualiza para mostrar solo los pines de esa categoría.

**Lista** — debajo de las pestañas, una lista deslizable de proveedores en la categoría seleccionada. Cada tarjeta muestra el nombre del lugar, la dirección, la distancia desde tu ubicación, el estado actual de apertura/cierre y una breve descripción.

**Barra de acciones** (justo arriba del pie) — dos botones lado a lado:
- **Buscar más en línea** — busca en internet proveedores adicionales (más sobre esto abajo).
- **Buscar** — hace una búsqueda nueva usando tu ubicación actual.

**Pie de página** — una pequeña línea "© Shane W Watson" en la parte inferior.

---

## Cómo hacer una búsqueda

1. Toca **Buscar** en la barra de acciones.
2. La primera vez que lo toques, Android te preguntará si deseas permitir el acceso a la ubicación. Toca **Permitir** (o **Mientras se usa la aplicación**). Si dices que no, la aplicación no puede buscar; puedes cambiar de opinión más tarde en los ajustes de la aplicación de tu teléfono.
3. La aplicación lee tu ubicación una sola vez, encuentra proveedores cercanos dentro del radio elegido, y rellena la lista y el mapa.

Eso es todo. Toca **Buscar** de nuevo cuando quieras actualizar.

> **Importante:** Tu ubicación se lee **únicamente en el momento en que tocas Buscar**. Nunca se guarda en el teléfono, nunca se envía a un servidor, nunca se registra. La próxima vez que toques Buscar, la aplicación lee tu ubicación desde cero.

Si estás fuera del área metropolitana de DFW, verás un aviso **FUERA DE RANGO** en el mapa. Esta aplicación cubre únicamente DFW.

---

## Cómo usar una tarjeta de proveedor

Toca cualquier tarjeta en la lista para abrir la **pantalla de detalles**. Desde allí puedes:

- **Tocar la dirección** — abre tu aplicación de mapas favorita con las direcciones.
- **Tocar el número de teléfono** — abre el marcador de tu teléfono con el número listo para llamar.
- **Tocar el sitio web** — abre tu navegador en el sitio del proveedor.

También verás:
- El nombre completo del proveedor y su estado actual abierto/cerrado.
- Un ícono de cruz "✝" si el proveedor es **religioso**. (Puedes ocultarlos en Configuración si lo prefieres.)
- Una breve descripción de lo que hace el proveedor.
- Sus horarios semanales completos.

Toca la flecha hacia atrás (arriba a la izquierda) para regresar a la lista principal.

---

## "Buscar más en línea" — buscar en internet

La lista incluida en la aplicación está curada a mano, pero no contiene todo. El botón **Buscar más en línea** consulta a **OpenStreetMap** — una base de datos cartográfica gratuita y mantenida por la comunidad — buscando proveedores adicionales cerca de tu ubicación.

**Cuándo usarlo:**
- La lista incluida es escasa para tu zona específica.
- Quieres ver opciones que no están en el conjunto curado.
- Estás en una esquina de DFW que la lista incluida no cubre bien.

**Qué pasa cuando lo tocas:**
1. El botón muestra "Buscando en OpenStreetMap…" mientras trabaja.
2. Los nuevos proveedores encontrados en línea se fusionan con la lista, junto con los incluidos.
3. Aparece un breve mensaje indicando cuántos se agregaron (por ejemplo, "Se agregaron 7 nuevos proveedores desde OpenStreetMap").

**Notas sobre los resultados en línea:**
- Pueden faltar algunos detalles. OpenStreetMap es mantenido por voluntarios, así que números de teléfono, horarios y direcciones pueden estar incompletos. Siempre **llama antes** de viajar para confirmar.
- Los proveedores en línea quedan en caché en tu dispositivo después de la búsqueda, por lo que siguen apareciendo en los resultados de **Buscar** habituales.
- Esta es la única llamada de red que hace la aplicación, además de descargar los mosaicos del mapa y (opcionalmente) los modelos de traducción.

---

## Configuración

Toca el ícono de engranaje (⚙) en la esquina superior derecha de la pantalla principal.

**Radio de búsqueda** — Un control deslizante de 1 a 25 millas. La aplicación muestra solo proveedores dentro de esta distancia desde tu ubicación.

**Incluir servicios religiosos** — Por defecto está **activado**. Los proveedores religiosos muestran un pequeño ícono de cruz ✝ junto a su nombre. Desactívalo si prefieres ver únicamente proveedores no religiosos.

**Idioma** — Por defecto, inglés. El selector lista alrededor de 59 idiomas. Cuando elijas un idioma diferente:
- La primera vez, tu teléfono descarga un pequeño archivo de traducción (10 a 30 MB) para ese idioma. Esto requiere conexión a internet.
- Después, toda la traducción se ejecuta **completamente en tu teléfono** — tu texto nunca sale del dispositivo.
- Los nombres y descripciones de los proveedores se traducen automáticamente. Las direcciones postales permanecen en inglés para que la navegación en mapas siga funcionando con precisión.

Para volver al inglés, abre Configuración → Idioma → English.

---

## Privacidad — qué hace y qué no hace la aplicación

Lo tomamos en serio, sobre todo por las personas para las que está pensada esta aplicación.

**Lo que la aplicación NO hace:**
- ❌ Guardar tu ubicación en el teléfono, ni siquiera temporalmente.
- ❌ Enviar tu ubicación a ningún servidor (jamás).
- ❌ Rastrearte entre sesiones de la aplicación.
- ❌ Registrar tu actividad.
- ❌ Tener cuenta o registro.
- ❌ Incluir ningún servicio de analítica o reporte de errores añadido por la aplicación.

**Lo único que se envía por internet:**
- Mosaicos del mapa (las imágenes reales del mapa) — desde OpenStreetMap.
- Archivos de idioma para traducción (la primera vez que eliges un idioma distinto al inglés) — desde Google ML Kit. Ten en cuenta que el SDK de ML Kit de Google también puede enviar diagnósticos técnicos (información de dispositivo/app, identificador por instalación, latencia y códigos de error) a Google según la [divulgación de datos de ML Kit para Android](https://developers.google.com/ml-kit/android-data-disclosure). El texto traducido nunca sale de tu teléfono.
- Una solicitud para el **área fija de DFW**, **únicamente cuando tocas "Buscar más en línea"** — enviada al servicio de consultas Overpass de OpenStreetMap. No se envía ninguna coordenada tuya; la aplicación solicita todo el rectángulo de DFW y filtra cerca de ti en tu teléfono.

**Lo que se guarda en tu teléfono:**
- La lista de proveedores (para que la aplicación funcione sin internet después de tu primera búsqueda).
- Tus ajustes (radio, opción de religiosos, idioma).
- Cadenas traducidas, en caché, para que la misma frase no tenga que traducirse de nuevo.

Eso es todo. Ningún dato de ubicación se escribe en el almacenamiento del teléfono.

---

## Situaciones comunes y soluciones

**Teléfonos compatibles**

- Funciona en cualquier teléfono con **Android 7.0 (Nougat)** o superior.
- Totalmente compatible con las últimas funciones de **Android 17**, incluyendo gestos de retroceso
  predictivo y visualización de borde a borde.

**"No se pudo obtener la ubicación"**
- Asegúrate de que la Ubicación esté activada en el panel de ajustes rápidos del teléfono.
- Asegúrate de que la aplicación tenga permiso de ubicación. Abre **Ajustes → Aplicaciones → We Rise DFW → Permisos → Ubicación**, y elige **Permitir solo mientras se usa la aplicación**.
- Intenta acercarte a una ventana si estás en un lugar cerrado.

**Aviso "FUERA DE RANGO" en el mapa**
- La aplicación está creada específicamente para el área de Dallas / Fort Worth. Si estás fuera de DFW, no devolverá resultados. Es una decisión de diseño.

**"La búsqueda en línea falló"**
- Verifica tu conexión a internet (Wi-Fi o datos móviles).
- El servidor de OpenStreetMap a veces limita la velocidad de los usuarios muy activos. Espera un minuto e inténtalo de nuevo.

**La lista está vacía después de buscar**
- Prueba ampliar tu radio en Configuración (hasta 25 millas).
- Prueba **Buscar más en línea** para incorporar proveedores adicionales.

**Un idioma traducido aparece en inglés**
- La primera traducción en un idioma puede tardar un poco mientras se descarga el modelo de idioma. Asegúrate de tener conexión durante esa primera descarga.
- Si la traducción nunca empieza, puede que el idioma elegido no sea compatible con el traductor en el dispositivo. Elige otro o quédate en inglés.

**Los horarios parecen incorrectos**
- Los horarios cambian. Siempre **llama antes** de viajar, especialmente para refugios y despensas que tienen ventanas limitadas de admisión.

---

## Líneas de crisis (DFW)

Si estás en peligro inmediato o crisis, por favor comunícate — una lista de números disponibles las 24 horas que sirven a DFW:

- **988** — Línea de Crisis y Suicidio (llamada o mensaje de texto, todo el país)
- **211** — Línea de recursos de Texas (comida, vivienda, ayuda con servicios públicos)
- **(214) 946-HELP (4357)** — Refugio Genesis Women's Shelter, 24/7 (violencia doméstica)
- **(877) 701-7233** — SafeHaven of Tarrant County, 24/7 (violencia doméstica)

Estos números también están integrados en los datos iniciales de la aplicación; los verás en la pantalla de detalles del proveedor correspondiente.

---

## Una nota del creador

Esta aplicación se ofrece libremente, sin registro, sin anuncios y sin expectativa alguna. Fue creada por una sola persona que intenta hacer un pequeño aporte. Si te ayuda en un día difícil, ese es todo el sentido.

Si eres desarrollador y quieres bifurcar este proyecto, mejorarlo o adaptarlo a otra ciudad — adelante, por favor. El código está bajo licencia MIT; consulta el archivo [LICENSE](LICENSE). El README técnico está en [README.es.md](README.es.md).

Cuídate.

— Shane W. Watson
