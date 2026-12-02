# Documentación de la revisión — Translate Keyboard (fork de HeliBoard)

Revisión técnica del fork, corrección de errores, mejora de la traducción al español y nueva
función de cambio de tema claro/oscuro.

Fecha de la revisión: revisión completa del árbol de trabajo sobre el commit `17fdc234`.
Estado: **todos los cambios compilan y el APK se genera correctamente**:

```text
./gradlew :app:assembleDebugNoMinify  ->  BUILD SUCCESSFUL
app/build/outputs/apk/debugNoMinify/Translate_Keyboard_4.1-beta1-debugNoMinify.apk  (71 MB)
```

Comprobaciones hechas sobre el APK generado (no sobre el código):

* los permisos de red están presentes (confirma el error E11):

  ```text
  uses-permission: name='android.permission.ACCESS_NETWORK_STATE'
  uses-permission: name='android.permission.INTERNET'
  ```

* los recursos nuevos existen (`drawable/ic_theme_toggle`, `string/translate`, `string/theme`,
  `string/theme_mode`, `string/translation_done`, `string/test_vibration`, …).

---

## 1. Resumen ejecutivo

| Área | Situación encontrada | Estado tras la revisión |
|---|---|---|
| Motor de traducción | En Android 12+ **no traducía nada** (devolvía el texto original) | Corregido: ML Kit siempre disponible + servicio del sistema como opción real |
| Códigos de tecla | El código de «Traducir» **colisionaba** con «Página arriba/abajo» | Corregido: códigos nuevos sin colisión |
| Guardado de idiomas | El idioma de traducción **no se guardaba** | Corregido: persistido en preferencias |
| Traducción al español | 73 cadenas mal traducidas + 22 sin traducir + marca antigua | Corregido (también es‑rUS y descripciones TalkBack) |
| Tema claro/oscuro | El modo claro **estaba roto** en los ajustes; no había control | Corregido + **nuevo botón de cambio rápido** |
| Búsqueda de ajustes | **Inaccesible**: se eliminó el botón que la abría | Restaurada (con menú de pantalla y título) |
| Fuente del teclado | Outfit (360 glifos, solo latino) aplicada a todas las teclas | Corregido: fuente del sistema en el teclado, Outfit solo en los ajustes |
| Privacidad (README) | Afirmaba «sin permisos de internet»; el APK **sí** los incluye | Documentación y textos de la app corregidos |
| Marca | El APK de release mostraba «HeliBoard» | Corregido (52 archivos de idioma) |

Números de esta revisión: **83 archivos** afectados (78 modificados, 1 eliminado, 4 nuevos),
**48 cadenas nuevas** (inglés + español), **99 cadenas** de traducción corregidas en español y
**22 problemas** resueltos (14 funcionales y 8 de calidad).

---

## 2. Errores encontrados y corregidos

### 2.1 Errores críticos (funcionalidad rota)

#### E1. Colisión de códigos de tecla: «Traducir» era también «Página arriba»

**Síntoma**: en la barra de herramientas del teclado, la tecla «Página arriba» traducía el texto, y
«Página abajo» cambiaba el idioma de destino. Además, una pulsación larga en «Traducir» ejecutaba
«ir al final de la página».

**Causa** (`KeyCode.kt`): los códigos añadidos por el fork reutilizaban valores ya ocupados:

```kotlin
const val TRANSLATE_TEXT       = -10010   // == PAGE_UP
const val TRANSLATE_CYCLE_LANG = -10011   // == PAGE_DOWN
const val PAGE_UP              = -10010
const val PAGE_DOWN            = -10011
```

**Solución**: se asignaron códigos libres (el rango usado llegaba hasta `DPAD = -10054`) y se
registraron en `checkAndConvertCode`, que valida los códigos de las distribuciones JSON:

```kotlin
const val TRANSLATE_TEXT       = -10055
const val TRANSLATE_CYCLE_LANG = -10056
const val TOGGLE_THEME         = -10057
```

**Archivos**: `keyboard/internal/keyboard_parser/floris/KeyCode.kt`

---

#### E2. En Android 12+ la traducción no traducía nada

**Síntoma**: al pulsar «Traducir» en Android 12 o superior, el texto se borraba y se volvía a
escribir **igual**, con el aviso «Traducido a …». En la práctica la función no hacía nada.

**Causa** (`SystemTranslationEngine.kt`): el motor del sistema era un esqueleto que construía los
objetos de la API y terminaba devolviendo la entrada sin traducir:

```kotlin
val sourceSpec = TranslationSpec(...)
val targetSpec = TranslationSpec(...)
text          // <-- nunca se llamaba al traductor
```

Y `TranslationManager.activeEngine` lo elegía **preferentemente** en Android 12+:

```kotlin
if (SDK_INT >= S && systemEngine.isAvailable(context)) systemEngine else localEngine
```

**Solución**:
* `SystemTranslationEngine` implementado de verdad con
  `TranslationManager.createOnDeviceTranslator()` + `Translator.translate()` (comprobado contra la
  API real de `android.jar`), y `UiTranslationSpec`/`CancellationSignal` correctos.
* El motor **por defecto vuelve a ser ML Kit**, que es el que funciona; el del sistema es una
  opción explícita en Ajustes → Traducción (solo en Android 12+ y solo si hay servicio).
* `TranslationManager` prueba los motores en orden y **siempre recurre a ML Kit** si el primero
  falla, así que una traducción ya no puede perderse silenciosamente.

**Archivos**: `latin/translation/SystemTranslationEngine.kt`, `TranslationManager.kt`,
`TranslationEngine.kt`

---

#### E3. El «traductor de respaldo» inventaba traducciones incorrectas

**Síntoma**: si ML Kit no estaba listo, aparecían traducciones absurdas.

**Causa** (`OnnxLocalTranslationEngine.kt`): un diccionario de ~30 palabras en el código que se
aplicaba **al idioma de destino que fuera** (`when (targetLang) { "en" -> esToEnWords; else -> esToEnWords }`),
es decir, traducía al inglés aunque el destino fuese portugués, y tokenizaba con una expresión
regular que partía las palabras (`Regex("(?<=\\b)|(?=\\b)")`).

**Solución**: se eliminó el diccionario falso. Si ningún motor puede traducir, se muestra un
mensaje honesto («No se pudo traducir. Es posible que el modelo del idioma aún tenga que
descargarse») en lugar de texto inventado. Es preferible no traducir a traducir mal.

**Archivos**: `latin/translation/OnnxLocalTranslationEngine.kt` (eliminado) →
`latin/translation/MlKitTranslationEngine.kt` (nuevo)

---

#### E4. El idioma de traducción no se guardaba

**Síntoma**: al cerrar y volver a abrir el teclado, la traducción volvía siempre a español → inglés,
y la pantalla de ajustes podía mostrar un idioma distinto del que usaba el teclado.

**Causa** (`TranslationManager.kt`): `sourceLanguage` y `targetLanguage` eran campos en memoria de
un singleton:

```kotlin
var sourceLanguage: String = "es"
var targetLanguage: String = "en"
```

**Solución**: se guardan en `SharedPreferences`
(`Settings.PREF_TRANSLATION_SOURCE_LANGUAGE`, `PREF_TRANSLATION_TARGET_LANGUAGE`,
`PREF_TRANSLATION_USE_SYSTEM_ENGINE`) y se leen siempre desde ahí, de modo que teclado y ajustes
comparten estado.

---

#### E5. El botón «Traducir» podía destruir texto y no se podía deshacer

**Síntoma**: si la traducción fallaba, la frase se borraba y se reinsertaba igual; no se podía
deshacer con un solo paso; pulsar dos veces rápido lanzaba dos traducciones en paralelo; el espacio
posterior al punto desaparecía.

**Causa** (`KeyboardActionListenerImpl.handleTranslation`):
* no había `beginBatchEdit()/endBatchEdit()`, así que cada operación quedaba en el historial de
  deshacer por separado;
* se borraba siempre `deleteLengthBefore` caracteres **antes** de comprobar el resultado;
* `deleteLengthBefore` se calculaba antes del `trimStart()`, borrando espacios de más;
* `CoroutineScope(Dispatchers.Main).launch { }` creaba un *scope* nuevo en cada pulsación (fuga de
  memoria y condición de carrera).

**Solución**: un único `CoroutineScope(SupervisorJob() + Dispatchers.Main)` creado con el listener,
un indicador `translationInProgress` que ignora pulsaciones repetidas, todo el reemplazo dentro de
un `beginBatchEdit/endBatchEdit` (un solo deshacer), y no se toca el texto si la traducción falla,
está vacía o es idéntica al original (en ese caso se avisa).

---

#### E6. El modo claro estaba roto en los ajustes

**Síntoma**: con el teléfono en modo claro, la pantalla principal de ajustes seguía siendo **negra**,
con textos e iconos casi invisibles.

**Causa**: el fork fijó el negro en el código de `MainSettingsScreen.kt`:

```kotlin
containerColor = Color.Black
.background(Color.Black)                       // varias veces
color = Color.Black.copy(alpha = 0.90f)        // píldora flotante
targetValue = ... else Color.White.copy(alpha = 0.75f)   // iconos inactivos
```

y en `Theme.kt` (Compose) se forzaba `surfaceVariant = Color.Black`, lo que dejaba invisibles
separadores, interruptores y bordes de campos de texto sobre el fondo negro.

**Solución**: todos los colores fijos pasan a `MaterialTheme.colorScheme.*`
(`background`, `surfaceContainer`, `outline`, `onSurfaceVariant`, `primary`); el negro OLED puro se
mantiene solo para `background` y las superficies principales del tema oscuro, pero ya no para
`surfaceVariant`.

**Archivos**: `settings/screens/MainSettingsScreen.kt`, `latin/utils/Theme.kt`,
`settings/screens/AppearanceScreen.kt`

---

#### E7. La búsqueda de ajustes era inaccesible y se habían perdido menús

**Síntoma**: no aparecía el icono de búsqueda en ninguna pantalla de ajustes; la búsqueda solo se
podía abrir arrastrando la píldora flotante de la pantalla de inicio. Además desapareció el menú de
la pantalla de colores (copiar/pegar/eliminar temas de color).

**Causa** (`settings/SearchScreen.kt`): se envolvió toda la barra superior en `if (showSearch)`,
pero el botón que activaba `showSearch` estaba **dentro** de esa misma barra: nunca se podía abrir.
Los parámetros `icon` y `menu` quedaron declarados pero sin usar.

**Solución**: barra superior restaurada siempre visible (título + botón de búsqueda + menú + nuevo
botón de tema). Se eliminó también el `LazyColumn` que el fork había reintroducido en las listas de
ajustes: upstream lo había descartado expresamente porque provocaba desplazamiento con tirones.

---

#### E8. La fuente Outfit aplicada a todas las teclas del teclado (riesgo de glifos ausentes)

**Síntoma**: situación de riesgo para los idiomas que no usan el alfabeto latino.

**Causa** (`KeyboardTypeface.kt`): se sustituyó la fuente por defecto del sistema por Outfit para
**todas** las teclas: `customTypeface() ?: getOutfitTypeface()`. Al inspeccionar la tabla `cmap` del
TTF incluido (`res/font/outfit.ttf`) se midió que **solo tiene 360 glifos, todos latinos**: no
incluye cirílico, griego, árabe, hebreo, devanagari, CJK, tailandés ni bengalí, y tampoco símbolos
habituales de tecla como `⌫ ⇧ ↵ ⌘`.

Android suele aplicar una cadena de respaldo de fuentes, así que en muchas versiones y dispositivos
los glifos ausentes se dibujan igualmente con otra fuente del sistema; pero ese respaldo no está
garantizado en todas las versiones ni en todos los fabricantes, y el resultado (métricas mezcladas,
glifos de distinto grosor o cuadros vacíos) no es aceptable en un teclado que soporta más de 100
idiomas.

**Solución (criterio conservador)**: el teclado vuelve a la fuente del sistema (`defaultTypeface`),
que cubre todos los idiomas; Outfit se mantiene en la interfaz de ajustes, donde el riesgo y el
impacto son mucho menores. Se eliminó también el código muerto asociado
(`cachedOutfitTypeface`/`getOutfitTypeface`, que además no se invalidaba nunca).

Si en el futuro se quiere recuperar Outfit en el teclado, la forma correcta es comprobar la
cobertura real del glifo antes de aplicarlo (`Paint.hasGlyph()` en API 23+) **con una caché por
carácter**, porque `KeyboardTypeface.resolve()` se llama en el bucle de dibujo de cada tecla.

---

#### E9. La etiqueta de la tecla «Traducir» no existía

**Causa**: la barra de herramientas y su personalizador resuelven el nombre de cada tecla buscando un
recurso con el nombre del enumerado en minúsculas (`TRANSLATE` → `@string/translate`). Ese recurso no
se había creado, así que se mostraba literalmente `translate` en minúsculas.

**Solución**: se añadieron los recursos `translate` y `theme` en inglés y español (y el resto de
idiomas conservan la cadena en inglés hasta que se traduzcan).

**Archivos**: `res/values/strings.xml`, `res/values-es/strings.xml`

---

### 2.2 Errores importantes

#### E10. La marca seguía siendo «HeliBoard» en el APK de release

**Síntoma**: en Ajustes del sistema → Idioma y entrada, el corrector ortográfico aparecía como
«HeliBoard Spell Checker», y el acceso a los ajustes del teclado como «HeliBoard Settings».
En español ya decía «Translate Keyboard», con lo que además había incoherencia entre idiomas.

**Causa**: el fork solo sobrescribió esas cadenas en las variantes **debug**
(`app/src/debug/res/values/strings.xml` y `debugNoMinify`), no en `app/src/main/res/values/strings.xml`.

**Solución**: corregidas las tres cadenas (`spell_checker_service_name`, `ime_settings`,
`android_spell_checker_settings`) en los recursos principales **y en los 54 idiomas** que las tenían
traducidas.

---

#### E11. El README y la app afirmaban algo falso sobre internet

**Síntoma**: el README decía «It does not request internet permissions» y la pantalla de traducción
mostraba «Sin acceso a internet. Traducción 100% interna». Sin embargo, el manifiesto fusionado
incluye permisos de red.

**Verificación** (no es una suposición, se comprobó en el artefacto generado):

```text
app/build/intermediates/merged_manifests/debugNoMinify/.../AndroidManifest.xml
  uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"
  uses-permission android:name="android.permission.INTERNET"
```

Los aporta la biblioteca `com.google.mlkit:translate`, que necesita descargar los modelos.

**Solución**: textos corregidos en README, en la pantalla de traducción y en las nuevas cadenas. El
mensaje ahora es preciso: la traducción ocurre en el dispositivo y el texto no se envía a ningún
servidor; la conexión se usa **solo** para descargar una vez los modelos (~30 MB por pareja de
idiomas). Es más creíble y sigue siendo un buen argumento de privacidad.

---

#### E12. Insignia de F-Droid apuntando a otra aplicación

El README enlazaba `https://f-droid.org/packages/helium314.keyboard/`, que es el paquete de
HeliBoard, no el de este fork (`com.starlord1270.translatekeyboard`). Se retiró la insignia para no
confundir a quien la pulse, y se documenta cómo volver a añadirla cuando el fork esté publicado.

---

#### E13. La pantalla de traducción era decorativa

**Síntoma**: «Privacidad Estricta» y «Motor de Traducción Activo» parecían pulsables pero no hacían
nada, y la búsqueda de ajustes nunca encontraba nada relacionado con la traducción.

**Causa** (`TranslationScreen.kt`): `onClick = {}` en dos entradas y
`SearchSettingsScreen(settings = emptyList())`.

**Solución**: pantalla reescrita como ajustes reales registrados en `SettingsContainer`, de modo que
aparecen en la búsqueda: idioma de origen, idioma de destino, motor preferido, motor activo, cómo
funciona y cómo usar la tecla. Incluye además la advertencia honesta sobre la descarga del modelo.

---

#### E14. Cadenas en español escritas dentro del código Kotlin

**Síntoma**: la app mostraba español aunque el sistema estuviese en inglés («Traducción off-line,
idiomas y motor local», «Buscar en Ajustes», «Probar Vibración en Vivo»…) y esas cadenas no eran
traducibles.

**Solución**: **48 cadenas nuevas** movidas a recursos, con traducción en inglés y español:

* `MainSettingsScreen.kt`: títulos y descripciones de las 11 páginas + hoja de búsqueda.
* `AppearanceScreen.kt`: prueba de teclado, tema de color, ajuste de tamaño, altura, relleno lateral.
* `PreferencesScreen.kt`: botones de prueba de vibración y sonido.
* `TextCorrectionScreen.kt`: nivel de agresividad de la autocorrección.
* `AboutScreen.kt`: botón de guardar registro (reutiliza `save_log`).
* `KeyboardActionListenerImpl.kt`: avisos de traducción y de cambio de tema.

Además, los nombres de los temas de color («Negro OLED Cian», «Azul Marino Noche», «Púrpura Neón»,
«Blanco Puro»…) ahora usan los recursos `theme_name_*` que ya existían traducidos.

---

### 2.3 Errores menores y de calidad

| # | Problema | Solución |
|---|---|---|
| E15 | `es-rUS`: `version_text` usaba `%1$s` donde el inglés usa `%s` (riesgo en lint) | Igualado a `%s` |
| E16 | La clase `OnnxLocalTranslationEngine` no usaba ONNX (usa ML Kit) y se anunciaba como «Motor Neuronal Off-line (NMT)» | Renombrada a `MlKitTranslationEngine`, nombres desde recursos |
| E17 | `isAvailable()` del motor local devolvía siempre `true`, incluso sin servicios de Google | Se mantiene (ML Kit funciona sin Play Services para modelos ya descargados) pero el fallo se comunica de forma explícita |
| E18 | Los modelos se liberaban de la RAM a los 15 s, recargándolos constantemente | Ampliado a 60 s, con constante con nombre |
| E19 | `PreferencesScreen` usaba literales `20` y `0.4f` en lugar de `Defaults.*` | Corregido |
| E20 | `TranslationEngine.translate()` devolvía `String`, sin forma de expresar «no se pudo» | Devuelve `String?` y documenta el contrato |
| E21 | Toasts y nombres de idioma construidos a mano (`when(newLang) { "es" -> "Español" }`) | Un solo `TranslationManager.getLanguageDisplayName()` que usa el sistema (`Locale.getDisplayName`), por lo que sale traducido automáticamente |
| E22 | `cachedOutfitTypeface` no se invalidaba en `clearCache()` | Eliminado junto con el código muerto |

---

## 3. Traducción al español

Se revisó `values-es` contra `values/strings.xml` (referencia) con estas reglas: mismo número y tipo
de marcadores de formato, mismas claves y atributos, español de España, trato de «tú» uniforme.

**Resultado: 99 cadenas corregidas.**

* `values-es/strings.xml`: **73**
* `values-es-rUS/strings.xml`: **22**
* `values-es/strings-talkback-descriptions.xml`: **4**

Tipos de corrección:

* **Ortografía y tildes**: «automaticamente» → «automáticamente», «Azúl grisáceo» → «Azul grisáceo»,
  «íconos» → «iconos», «Númerico» → «numérico», «Pagina» → «Página», «Indigo» → «Índigo»,
  «maýuscula» → «mayúscula».
* **Mezcla de usted y tú**: «Deslice el dedo…» → «Desliza el dedo…», «¿Desea borrar…?» →
  «¿Realmente quieres borrar…?», «Por favor, escriba otra» → «Por favor, escribe otra»,
  «Seleccione un archivo…» → «Selecciona un archivo…».
* **Errores reales de significado**: «Ancho:» → «Peso:» (se traducía *Weight* como ancho),
  «Introducir» → «Acceso directo opcional», «Error: script incompatible» → «Error: sistema de
  escritura no compatible», «Texto del indicio de tecla» → «Texto del símbolo de la tecla»,
  «Activar/desactivar las sugerencias…» → «Mostrar las sugerencias…», «Shift (mantenido)» →
  «Shift (activado)». En es‑rUS: una negación invertida en `remove_redundant_popups_summary`,
  «De dimensionar modo…» → «Redimensionar el modo de una mano».
* **Terminología unificada**: *layout* → «distribución», *toolbar* → «barra de herramientas»,
  *gesture typing* → «escritura gestual», *clipboard* → «portapapeles», «emoticonos» → «emojis»,
  «retardo/presión prolongada» → «pulsación prolongada», «de fondo/antecedentes» → «en segundo
  plano», «Remover» → «Eliminar», «Agregar» → «Añadir», «barra de espacio» → «barra espaciadora».
* **Cadenas sin traducir**: de las 22 que estaban idénticas al inglés se tradujeron las que tienen
  traducción real («Neutral» → «Neutro», «Caps lock» → «Bloq Mayús»); se mantuvieron a propósito los
  términos técnicos y nombres propios (Tab, Enter, Shift, «%s MB», «%s min», nombres de idiomas
  minoritarios).
* **Marca**: «Corrector ortográfico de HeliBoard» → «…de Translate Keyboard»,
  «Ajustes de HeliBoard» → «Ajustes de Translate Keyboard».

**Verificaciones automáticas realizadas** (todas correctas):

* XML válido en los cuatro archivos tocados.
* Conjunto y orden de claves idénticos a los originales; ningún atributo modificado.
* **0 discrepancias** en los marcadores de formato (`%s`, `%1$s`…`%3$s`, `%%`, `<xliff:g>`) frente
  al inglés.
* El archivo español no tiene claves ausentes: las 8 que «faltan» son referencias
  `translatable="false"` (`@string/…`, `@android:string/…`), que se heredan del inglés a propósito.

---

## 4. Nueva función: cambio entre tema claro y oscuro

Se ha implementado como una preferencia única (`theme_mode`) con tres valores: **seguir el sistema**,
**claro** y **oscuro**. Se aplica de forma coherente a la app de ajustes y al teclado.

### Dónde está el botón

1. **Barra superior de los ajustes**: botón con el icono de contraste
   (`ic_theme_toggle`) junto a la búsqueda, en **todas** las pantallas de ajustes. Un toque alterna
   claro/oscuro al instante.
2. **Ajustes → Apariencia → «Tema claro/oscuro»**: lista con las tres opciones, incluida «Seguir el
   sistema». Aparece la primera de la pantalla y también en la búsqueda.
3. **Tecla en el teclado** (`ToolbarKey.THEME`, código `TOGGLE_THEME`): disponible en
   Ajustes → Barra de herramientas. Útil para cambiar sin abrir la app.

### Cómo funciona

* `Settings.PREF_THEME_MODE` (`theme_mode`) + `Defaults.PREF_THEME_MODE` (`"system"`).
* `latin/utils/ThemeMode.kt` centraliza la decisión, con dos variantes porque el teclado y la app
  tienen matices distintos:

```kotlin
isDarkForKeyboard(prefs, systemIsNight)  // SYSTEM -> systemIsNight && PREF_THEME_DAY_NIGHT
isDarkForApp(prefs, systemIsNight)       // SYSTEM -> systemIsNight
```

  Se mantiene así el significado histórico de «día/noche automático» en el teclado (la preferencia
  que desactivan los temas de color fijos) sin que eso fuerce el tema de la app.
* `Theme()` (Compose) acepta ahora `dark: Boolean? = null`; con `null` sigue la preferencia y **se
  recompone solo** cuando cambia, porque registra un `OnSharedPreferenceChangeListener`.
* `KeyboardTheme.getColorsForCurrentTheme()` usa el mismo modo, de modo que teclado y ajustes
  siempre coinciden.
* El botón del teclado llama a `KeyboardSwitcher.setThemeNeedsReload()`, que recarga el tema al
  instante (y oculta/muestra el teclado de forma imperceptible).
* Cambiar de tema **no** requiere reiniciar la app ni el teclado.
* Los valores por defecto no cambian el comportamiento actual: «seguir el sistema» es el valor
  inicial, así que a quien no toque nada le sigue funcionando igual.

---

## 5. Mejoras aplicadas («simplicidad funcional»)

Además de los errores anteriores, se han aplicado mejoras guiadas por el criterio de que **cada
línea de código debe ganarse su sitio**:

1. **Un solo motor de traducción por defecto.** Se pasa de dos motores (uno de ellos roto) a ML Kit
   como motor real y el del sistema como opción, con recurso automático al primero. Menos código,
   menos modos de fallo.
2. **Contrato explícito entre capas.** `TranslationEngine.translate()` devuelve `String?` y
   documenta que no debe lanzar excepciones para «no se pudo». El llamante distingue entre «no hay
   nada que traducir», «falló» y «no cambió».
3. **Nombres desde el sistema en lugar de listas fijas.** Los nombres de idioma salen de `Locale`,
   así que se muestran traducidos sin mantener tablas a mano.
4. **Una única fuente de verdad para el tema.** `ThemeMode` decide; nada más duplica la lógica.
5. **Internacionalización real.** Cero textos visibles en el código Kotlin; todo en recursos con
   inglés y español (48 cadenas nuevas).
6. **Filtro de seguridad en la tecla «Traducir».** Nunca se modifica el texto si la traducción
   falla, es idéntica o está vacía; un solo paso de deshacer.
7. **Cobertura de idiomas preservada.** La fuente del teclado vuelve a la del sistema.
8. **Códigos reservados y documentados.** El bloque de códigos propios del fork queda separado y
   comentado, indicando que no deben colisionar con los existentes.
9. **Limpieza de código muerto**: parámetros sin usar en `SearchScreen`, el motor «ONNX» que no era
   ONNX, la caché de la fuente Outfit, el `LazyColumn` reintroducido.
10. **Documentación veraz**: README y textos de la app alineados con lo que el APK hace de verdad.

---

## 6. Cómo verificar los cambios

### Compilación

```bash
./gradlew :app:assembleDebugNoMinify     # verificado: BUILD SUCCESSFUL
./gradlew :app:assembleRelease           # APK de publicación (ver aviso de firma en §8)
./gradlew :app:test                      # pruebas unitarias
```

### Lista de comprobación manual recomendada

| # | Qué probar | Resultado esperado |
|---|---|---|
| 1 | Ajustes → icono de tema (arriba a la derecha) | Toda la app cambia de claro a oscuro al instante |
| 2 | Ajustes → Apariencia → «Tema claro/oscuro» → Oscuro | El teclado y los ajustes quedan oscuros aunque el sistema esté en claro |
| 3 | Volver a «Seguir el sistema» | Se recupera el comportamiento automático |
| 4 | Teclado: tecla Traducir con una frase escrita | Se traduce la frase anterior al cursor, con un solo deshacer |
| 5 | Traducir con el modelo sin descargar (o en modo avión la primera vez) | Mensaje de error honesto, **el texto no se modifica** |
| 6 | Pulsación larga en Traducir | Cambia el idioma de destino y lo anuncia |
| 7 | Cerrar y reabrir el teclado | El idioma de destino elegido se mantiene |
| 8 | Ajustes → Barra de herramientas: activar «theme» | Aparece la tecla de tema en el teclado y alterna claro/oscuro |
| 9 | Poner el teclado en ruso o griego | Las teclas se ven correctamente (no aparecen cuadros) |
| 10 | Barra de herramientas: tecla «Página arriba» | Mueve el cursor, **no** traduce ni cambia de idioma |
| 11 | Ajustes → cualquier pantalla → icono de búsqueda | La búsqueda se abre y encuentra ajustes de traducción |
| 12 | Ajustes del sistema → Idioma y entrada | El corrector aparece como «Translate Keyboard», no «HeliBoard» |
| 13 | Configurar el idioma del teléfono en inglés | Los ajustes se muestran en inglés (ya no hay textos fijos en español) |

---

## 7. Sugerencias y próximos pasos

Ordenadas por relación beneficio/esfuerzo.

### Prioritarias

1. **Firmar el APK de release con una clave propia.** Ahora `release` usa
   `signingConfig = signingConfigs.getByName("debug")`. Es cómodo para repartir APKs, pero:
   si algún día cambias de máquina o de clave, nadie podrá actualizar sin desinstalar; y F-Droid
   rechaza binarios firmados con clave de depuración. Crea un *keystore* propio y guárdalo fuera del
   repositorio.
2. **Decidir qué hacer con la recopilación de datos de gestos.** El fork hereda de HeliBoard la
   recopilación de datos de gestos y el mensaje promocional, que invita a contribuir al *proyecto de
   HeliBoard*. Si el fork no va a enviar esos datos a HeliBoard, conviene quitar esas pantallas
   (o dejar claro a dónde van). Aparece en Ajustes → Avanzado.
3. **Publicación en F-Droid.** El `applicationId` ya es propio
   (`com.starlord1270.translatekeyboard`) y hay metadatos en `fastlane/`. Faltaría: clave de firma
   propia, `versionCode`/`versionName` coherentes, y una receta (o un MR al repositorio
   fdroiddata). Recuerda que ML Kit es software propietario de Google: F-Droid **no** lo aceptará
   en su repositorio principal por ese motivo. Conviene decidirlo antes de invertir más esfuerzo en
   ese camino; las alternativas son (a) reparto por GitHub/F-Droid con *anti-feature* reconocida, o
   (b) sustituir ML Kit por un motor realmente libre (ver punto 4).
4. **Valorar un motor de traducción realmente libre.** Si la privacidad y la licencia son el
   argumento principal del proyecto, un modelo NMT abierto ejecutado con ONNX Runtime o
   llama.cpp (p. ej. Opus-MT/Marian, ~50 MB por par de idiomas) encajaría mejor con «sin
   dependencias de Google» que ML Kit. Es bastante trabajo, pero haría cierta la promesa original
   del README.

### Recomendadas

5. **Comprobar la API de traducción del sistema en un dispositivo real.** La implementación es
   correcta según la API oficial, pero no se puede probar aquí. Si el servicio del sistema no está
   instalado, el código ya recurre a ML Kit sin que el usuario lo note.
6. **Descartar los APK del directorio de trabajo.** Hay tres archivos de ~170 MB en la raíz
   (`HeliBoard_Translation_Fork.apk`, `Translate_Keyboard.apk`, `Translate_Keyboard_Release.apk`).
   Están en `.gitignore`, así que no se suben, pero conviene moverlos a `releases/` o borrarlos.
7. **Añadir pruebas unitarias de la lógica nueva.** `ThemeMode` (los seis casos de
   sistema/claro/oscuro × día/noche) y `TranslationManager.cycleTargetLanguage()` (que no debe
   devolver el idioma de origen) son funciones puras y fáciles de probar; hay Robolectric
   configurado en el proyecto.
8. **Añadir la variante de tema a la prueba de teclado en vivo.** En Apariencia ya hay un campo de
   texto que abre el teclado real: es el mejor sitio para ver el efecto del tema sin salir de los
   ajustes.
9. **Sustituir el «dashboard» de páginas por una lista.** La pantalla principal usa un `HorizontalPager`
   con una píldora flotante y límites de página fijados a mano (`subList(0,4)`, `subList(4,7)`,
   `subList(7,size)`). Funciona, pero si algún día se añade o quita una pantalla hay que ajustar tres
   números a mano y es fácil equivocarse. Una lista simple con categorías sería más predecible y más
   accesible con TalkBack.
10. **Revisar la accesibilidad del nuevo botón de tema.** Ahora tiene `contentDescription`; conviene
    comprobar con TalkBack que el estado (claro/oscuro) se anuncia, y quizá usar
    `stateDescription`.

### Menores

11. **`AI_USAGE.md`**: es el archivo de HeliBoard y pide no usar IA para contribuir. Como este
    repositorio es un fork con su propio flujo, quizá quieras reescribirlo o eliminarlo para evitar
    confusión.
12. **Unificar «Habilitar» y «Activar»** en los textos en español; se dejó «Habilitar» por
    coherencia con el resto del archivo, pero «Activar» es más natural en español de España.
13. **Eliminar las comillas dobles internas innecesarias** de `values-es/strings.xml`
    (`"Preferencias"`); son inocuas, pero ensucian el archivo.
14. **Rebajar el peso del APK.** Gran parte de los ~51 MB son los diccionarios y ML Kit. Si se
    sustituye ML Kit (punto 4) el tamaño bajaría de forma notable.
15. **Añadir capturas de pantalla al README** (claro y oscuro, con la tecla Traducir en uso);
    ayuda mucho más que cualquier lista de características.

---

## 8. Anexo: archivos modificados

### Código Kotlin / Java

| Archivo | Cambio |
|---|---|
| `latin/translation/TranslationEngine.kt` | Contrato nuevo: `String?`, `nameRes` desde recursos |
| `latin/translation/MlKitTranslationEngine.kt` | **Nuevo**: motor ML Kit real, sin diccionario falso |
| `latin/translation/OnnxLocalTranslationEngine.kt` | **Eliminado** (nombre incorrecto, sustituido) |
| `latin/translation/SystemTranslationEngine.kt` | Implementación real de la API de Android 12+ |
| `latin/translation/TranslationManager.kt` | Preferencias persistentes, selección de motor, recurso automático, nombres de idioma |
| `latin/utils/ThemeMode.kt` | **Nuevo**: única fuente de verdad del tema claro/oscuro |
| `latin/utils/Theme.kt` | `dark: Boolean?`, modo desde preferencias, reactivo, `surfaceVariant` ya no es negro |
| `latin/settings/Settings.java` | Nuevas claves: `PREF_THEME_MODE`, `PREF_TRANSLATION_*` |
| `latin/settings/Defaults.kt` | Valor por defecto del modo de tema |
| `keyboard/KeyboardTheme.kt` | Usa `ThemeMode` para elegir entre colores claros y nocturnos |
| `keyboard/KeyboardTypeface.kt` | El teclado vuelve a la fuente del sistema |
| `keyboard/KeyboardActionListenerImpl.kt` | Traducción robusta (batch edit, sin fugas, sin borrado si falla) + tecla de tema |
| `keyboard/internal/KeyboardIconsSet.kt` | Icono de la tecla de tema en los tres estilos |
| `keyboard/internal/keyboard_parser/floris/KeyCode.kt` | Códigos sin colisión (`-10055`, `-10056`, `-10057`) |
| `latin/utils/ToolbarUtils.kt` | Nueva tecla `THEME`, etiqueta y acción |
| `settings/SearchScreen.kt` | Barra superior restaurada (búsqueda + menú) y botón de tema; vuelta a `Column` |
| `settings/SettingsContainer.kt` | Registro de los ajustes de traducción |
| `settings/screens/TranslationScreen.kt` | Reescrita como pantalla de ajustes real |
| `settings/screens/MainSettingsScreen.kt` | Colores del tema, textos a recursos |
| `settings/screens/AppearanceScreen.kt` | Selector de tema, nombres de tema desde recursos, colores del tema |
| `settings/screens/PreferencesScreen.kt` | Textos a recursos, `Defaults` en lugar de literales |
| `settings/screens/TextCorrectionScreen.kt` | Texto a recursos |
| `settings/screens/AboutScreen.kt` | Texto a recursos |

### Recursos

| Archivo | Cambio |
|---|---|
| `res/values/strings.xml` | 48 cadenas nuevas + marca corregida |
| `res/values-es/strings.xml` | 73 correcciones + 48 cadenas nuevas |
| `res/values-es-rUS/strings.xml` | 22 correcciones |
| `res/values-es/strings-talkback-descriptions.xml` | 4 correcciones |
| `res/values-*/strings.xml` (52 idiomas) | Marca «HeliBoard» → «Translate Keyboard» en las 3 cadenas de nombre de la app |
| `res/drawable/ic_theme_toggle.xml` | **Nuevo**: icono de cambio de tema |

### Documentación

| Archivo | Cambio |
|---|---|
| `README.md` | Privacidad verificable, insignia de F-Droid retirada, sección de fork y licencias |
| `DOCUMENTACION.md` | Este documento |
