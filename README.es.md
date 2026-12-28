# We Rise DFW

> **Traducciones:** [English](README.md) · [Español](README.es.md) · [العربية](README.ar.md) · [中文](README.zh.md)

Una aplicación Android de código abierto para el área de Dallas / Fort Worth que muestra proveedores
cercanos de **comida**, **ropa** y **alojamiento** según la ubicación actual del usuario. Creada por
**We Rise DFW** (Shane W. Watson) y ofrecida gratuitamente bajo la licencia MIT —
ver [LICENSE](LICENSE).

## Por qué

Muchas personas en DFW — incluidas las que enfrentan dificultades con vivienda, alimentación,
recuperación o desplazamiento repentino — no tienen tiempo, ancho de banda ni un teléfono estable
para revisar directorios de proveedores. We Rise DFW está pensada como una forma rápida y con poca
fricción de ver qué hay cerca de ellas en este momento.

> **¿Buscas cómo usar la aplicación?** Consulta [USER_GUIDE.es.md](USER_GUIDE.es.md) — escrito para
> usuarios finales, sin necesidad de conocimientos técnicos. Este README está dirigido a
> desarrolladores.

## Privacidad ante todo

- La ubicación se lee **únicamente** cuando el usuario toca **Buscar** o **Buscar más en línea**.
- **Nunca se guarda en disco**, nunca se registra, nunca se envía a la API de Overpass y nunca se
  comparte con ningún servicio de analítica añadido por la aplicación.
- La base de datos local Room solo guarda la lista en caché de proveedores (para que la aplicación
  siga funcionando sin conexión). La ubicación del usuario no forma parte de esa caché.
- **Buscar más en línea** consulta la API pública Overpass usando el **rectángulo fijo de DFW**
  (`DfwBounds`), por lo que ninguna coordenada del usuario sale del dispositivo.
- Las traducciones se ejecutan en el dispositivo mediante Google ML Kit — el texto de los proveedores
  nunca sale del teléfono para ser traducido y las direcciones postales permanecen sin traducir para
  conservar la precisión en mapas. Ten en cuenta que el SDK de ML Kit (`com.google.mlkit:translate`)
  incluye telemetría de diagnóstico propia (`MlKitInitProvider` / `datatransport`) que puede enviar
  métricas técnicas (información de dispositivo/app, identificador por instalación, latencia, códigos
  de error) a Google según la
  [divulgación de datos de ML Kit para Android](https://developers.google.com/ml-kit/android-data-disclosure).
- Las demás llamadas de red salientes son: mosaicos de mapa de OpenStreetMap, la consulta explícita
  a Overpass y las descargas únicas de modelos de idioma de ML Kit.

## Características

- Tres pestañas: **Comida**, **Ropa**, **Alojamiento**
- Radio de búsqueda seleccionable por el usuario (1 a 25 millas)
- Proveedores religiosos marcados con un ícono de cruz, con un ajuste para incluirlos o excluirlos
- Estado abierto / cerrado: punto verde cuando está abierto ahora, rojo cuando está cerrado, gris si
  el horario no está disponible
- Tocar una dirección → abre tu aplicación de mapas predeterminada (oculto en refugios
  confidenciales)
- Tocar un número de teléfono → abre tu marcador predeterminado
- Tocar un sitio web → abre tu navegador predeterminado (validado para `http`/`https`)
- Mapa (mitad superior) con pines verdes/rojos/grises coincidentes con la pestaña actual y
  atribución de OpenStreetMap
- Esquema de colores negro y rojo (Material 3 Dark)
- Limitado al área metropolitana de DFW; fuera de ese rectángulo el mapa muestra un aviso de "fuera
  de rango"
- Botón **Buscar más en línea** que obtiene proveedores adicionales de OpenStreetMap y los fusiona
  con la caché local
- **Selector de idioma** con ~59 idiomas, traducción en el dispositivo mediante Google ML Kit (
  predeterminado: inglés)

## Stack tecnológico

- Kotlin · AndroidX · vistas XML clásicas con ViewBinding (intencional — mantiene el binario pequeño
  y el código accesible)
- Min SDK 24 (Android 7.0) · Target SDK 37 (Android 17)
- [OSMDroid](https://github.com/osmdroid/osmdroid) — renderizado del mapa, sin clave API
- [Room](https://developer.android.com/training/data-storage/room) — base de datos de caché local
- `LocationManager` de la plataforma (vía `LocationManagerCompat`) — ubicación de un solo uso, sin
  dependencia de Google Play Services en este flujo
- [ML Kit Translation](https://developers.google.com/ml-kit/language/translation) — traducción en el
  dispositivo
- [API de Overpass](https://overpass-api.de/) — endpoint gratuito de consulta a OpenStreetMap, usado
  por el botón de búsqueda en línea

## Compilar y ejecutar

1. Clona el repositorio y abre la carpeta `We-Rise-DFW` en Android Studio (`File → Open`).
2. Deja que Gradle sincronice usando el wrapper incluido (Gradle 9.9.4). La primera sincronización
   descarga las dependencias; tarda unos minutos.
3. Ejecuta en un dispositivo o emulador (Android 7.0+ / API 24+). Optimizado para Android 17.

Desde la línea de comandos (usa `gradlew.bat` en Windows):

```bash
./gradlew assembleDebug          # compila APK de depuración
./gradlew testDebugUnitTest      # pruebas unitarias JVM
./gradlew lintDebug              # Android Lint
./gradlew connectedAndroidTest   # pruebas instrumentadas (requiere dispositivo/emulador)
```

## Agregar más proveedores a la lista incluida

Edita `app/src/main/java/com/riseup/werisedfw/data/SeedData.kt`. Cada entrada toma un `id` estable,
`name`, `category`, dirección, teléfono, horario, lat/lon, indicador religioso, descripción breve y
sitio web. El formato de horario está documentado en `util/HoursParser.kt`. Consulta
[CONTRIBUTING.md](CONTRIBUTING.md#adding-or-updating-providers) para ver la lista de verificación.

## Traducción

La pantalla de Configuración tiene un selector de idioma con los ~59 idiomas que Google ML Kit
admite en el dispositivo. Predeterminado: inglés (sin traducción).

Cuando el usuario elige un idioma distinto al inglés por primera vez, ML Kit descarga el modelo de
idioma correspondiente (una sola vez, ~10–30 MB). Después de eso, la traducción se ejecuta
completamente en el dispositivo. Las cadenas traducidas se almacenan en caché en la base de datos
Room local, indexadas por `(idioma, texto-fuente)`, de modo que cada frase pasa por ML Kit una sola
vez.

Si prefieres usar otro traductor (por ejemplo, para idiomas fuera del conjunto de ML Kit),
implementa la interfaz `Translator` en `i18n/Translator.kt` e intercambia el argumento del
constructor en `TranslatorFactory.get()`.

## Búsqueda en línea

El botón **Buscar más en línea** lanza una consulta contra
la [API de Overpass](https://overpass-api.de/) de OpenStreetMap para nodos, vías y relaciones
(`nwr`) etiquetados con `social_facility=food_bank | soup_kitchen | clothing_bank | shelter` (y unas
pocas etiquetas de servicios relacionadas) dentro del **rectángulo fijo de DFW** (`DfwBounds`). Los
resultados se mapean al mismo esquema `Service` y se fusionan con la caché local sin sobrescribir la
lista incluida, así que aparecen en la búsqueda regular y en el mapa junto con los datos curados.

La API de Overpass es un recurso gratuito de la comunidad. Como la consulta utiliza el rectángulo
fijo de DFW, no se envían coordenadas del usuario a `overpass-api.de` y la ubicación nunca se
persiste en el dispositivo.

## Documentación

- [USER_GUIDE.es.md](USER_GUIDE.es.md) — guía para el usuario final (pantalla principal, flujo de
  búsqueda, configuración, privacidad, resolución de problemas).
- [README.es.md](README.es.md) — este archivo. Para desarrolladores.
- [CONTRIBUTING.md](CONTRIBUTING.md) — cómo reportar errores, compilar y enviar pull requests.
- [SECURITY.md](SECURITY.md) — cómo reportar una vulnerabilidad de forma privada.
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — normas de la comunidad (Contributor Covenant 2.1).
- [LICENSE](LICENSE) — texto de la licencia MIT.

## Licencia

Publicado bajo la [licencia MIT](LICENSE). Copyright © 2026 Shane W Watson.

Eres libre de usar, copiar, modificar, fusionar, publicar, distribuir, sublicenciar y vender copias
del software, siempre que mantengas intactos el aviso de copyright y la licencia.

## Estado

Este es un proyecto personal de código abierto que se ofrece **tal cual**, sin garantía y sin
promesa de soporte, actualizaciones o correcciones de errores. Se aceptan contribuciones (pull
requests), pero no se garantiza su incorporación.

## Reconocimientos

- Los proveedores de DFW en `SeedData.kt` son organizaciones reales que realizan un trabajo crítico.
  Por favor, considera apoyarlos directamente.
- Datos de mapa © contribuyentes de [OpenStreetMap](https://www.openstreetmap.org/copyright).
- Modelos de traducción © Google, distribuidos bajo los términos de ML Kit.

