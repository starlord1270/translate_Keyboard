# Translate Keyboard (v4.1.0)

**Español:** Teclado Android de código abierto, privado, personalizable y rápido, con **traducción neuronal en el propio dispositivo**. Fork optimizado de [HeliBoard](https://github.com/HeliBorg/HeliBoard) (basado en OpenBoard y AOSP).

**English:** Open-source, private, customizable, and fast Android keyboard with **on-device neural translation**. Optimized fork of [HeliBoard](https://github.com/HeliBorg/HeliBoard) (based on OpenBoard and AOSP).

---

## 📥 Descargar última versión / Download Latest Release (`v4.1.0`)

> **Instalación rápida / Quick Download:**
> - **APK directo (Release):** [**`Translate_Keyboard_4.1.0-release.apk`**](https://github.com/starlord1270/translate_Keyboard/releases/download/v4.1.0/Translate_Keyboard_4.1.0-release.apk)
> - **Página de Releases / All Releases:** [**`github.com/starlord1270/translate_Keyboard/releases/latest`**](https://github.com/starlord1270/translate_Keyboard/releases/latest)

[![Descargar Translate Keyboard APK](https://img.shields.io/badge/Descargar_Release-v4.1.0_APK-success?style=for-the-badge&logo=android&logoColor=white)](https://github.com/starlord1270/translate_Keyboard/releases/download/v4.1.0/Translate_Keyboard_4.1.0-release.apk)
[![Download Latest Release](https://img.shields.io/badge/Download_Latest-Release_v4.1.0-blue?style=for-the-badge&logo=github&logoColor=white)](https://github.com/starlord1270/translate_Keyboard/releases/latest)
[![Descargas en GitHub](https://img.shields.io/github/downloads/starlord1270/translate_Keyboard/total?style=for-the-badge&color=success)](https://github.com/starlord1270/translate_Keyboard/releases)

---

## ✨ Novedades en `v4.1.0` — Interfaz y Rendimiento (Español)

### Mejoras de Interfaz y Experiencia
* **Menú principal renovado en 2 pestañas:** separación clara entre **Configuración** (con tarjetas desplegables tipo acordeón en línea, sin saltar entre múltiples subpantallas) e **Información** (enlaces, guía de traducción y estado actual).
* **Estética OLED limpia:** jerarquía visual mejorada en modo oscuro con tonos diferenciados, tarjetas agrupadas, tipografía **Outfit** en 4 pesos y ajustes simplificados sin opciones confusas.
* **Ajuste de tamaño en vivo:** calibración en tiempo real de altura y relleno lateral del teclado desde Apariencia, con campo de prueba integrado y detección del teclado activo del sistema.
* **Barra del teclado mejorada:**
  * El botón de **Tema** ahora cambia únicamente los colores propios del teclado sin alterar el tema de la app de ajustes.
  * Nuevo botón para alternar rápidamente entre **colores sólidos** y tu **imagen de fondo configurada** (con respaldo automático en modo oscuro).
* **Traducción sin conexión más clara:** rotación bidireccional (`Español ↔ Inglés`, `Portugués ↔ Español`) con intercambio automático para evitar idioma duplicado, indicador azul cuando faltan modelos por descargar y diálogo modal con porcentaje de progreso por idioma.
* **Carpeta fija para copias de seguridad:** elige una carpeta del dispositivo para guardar y restaurar tus copias `.zip` directamente.

### Mejoras de Rendimiento
* **Motor nativo C++/JNI:** optimización de diccionarios binarios, vectores de nodos y lógica de sugerencias.
* **Java/Kotlin y Compose:** reducción de asignaciones y recálculos al dibujar teclas, listas virtualizadas y memorizadas en idiomas/diccionarios, recarga de geometría del teclado sin cerrar la ventana (`reloadKeyboardLive`) y compilación `release` optimizada con **R8 Full Mode**.

---

## 🚀 What's New in `v4.1.0` — UI & Performance (English)

### UI & UX Improvements
* **Streamlined 2-Tab Home:** clean separation between **Settings** (inline expandable accordion cards with smooth auto-scroll, keeping you in the main menu) and **Information** (links, diagnostics, translation guide, and live status).
* **Refined OLED Dark Design:** clear surface hierarchy, grouped rounded cards, **Outfit** 4-weight typography, decluttered setting groups, and coherent global search.
* **Real-Time Keyboard Resizer:** adjust keyboard height and side padding live without closing the keyboard, with an inline test field and active-IME check.
* **Upgraded Keyboard Toolbar:**
  * The **Theme** toolbar button now cycles exclusively through keyboard color themes without changing the settings app theme.
  * New toolbar button to toggle between **solid colors** and your **configured background image** (with automatic fallback in dark mode).
* **Reliable Bidirectional Translation:** cycles `Spanish ↔ English` and `Portuguese ↔ Spanish`, auto-swaps matching source/target selections, shows a blue indicator when offline models are missing, and provides a modal step-by-step download progress dialog.
* **Custom Backup Folder:** pick a persistent folder to save and restore `.zip` backups directly.

### Performance Improvements
* **Native C++/JNI Engine:** cleaner and faster binary dictionary lookups, node vectors, and suggestion paths.
* **Java/Kotlin & Compose:** optimized key drawing, typeface/string handling, virtualized & memoized inline language/dictionary lists, live geometry reloads (`reloadKeyboardLive`), and **R8 Full Mode** optimization for release builds.

---

## Funciones principales / Key Features

* **Traducción sin conexión:** traduce texto entre español, inglés y portugués directamente en el
  dispositivo. Sin telemetría y sin enviar nada a la nube.
* **Privacidad:** tu texto nunca sale del teléfono y no se envía a ningún servidor.
  Los modelos de idioma se descargan **una sola vez** (ver *Privacidad y permisos*).
* **Tema claro y oscuro:** botón de cambio rápido en los ajustes y en la barra de herramientas del
  teclado, además de la opción de seguir el sistema.
* **Temas personalizables:** estilo, colores, imágenes de fondo, modo noche automático y colores
  dinámicos de Android 12+.
* **Distribuciones avanzadas:** símbolos, números y teclas funcionales personalizables, teclado
  dividido y modo de una mano.
* **Diccionarios locales:** sugerencias, corrección ortográfica y búsqueda de emojis.
* **Copia de seguridad local:** guarda y restaura tus ajustes y palabras aprendidas.

## Privacidad y permisos

La traducción se ejecuta íntegramente en el dispositivo con
[ML Kit on-device translation](https://developers.google.com/ml-kit/language/translation). Para ello
los modelos de idioma (unos 30 MB por pareja de idiomas) se descargan una vez a través de los
servicios de Google Play. **Por ese motivo la app solicita el permiso `INTERNET`** (y
`ACCESS_NETWORK_STATE`), que aporta la propia biblioteca de ML Kit.

Es decir:

* sin conexión a internet puedes usar el teclado y traducir con normalidad, siempre que el modelo
  de la pareja de idiomas ya se haya descargado;
* el texto que escribes **no** se envía a ningún servidor: la traducción ocurre en el teléfono;
* la conexión solo se usa para descargar los modelos.

En Android 12 o posterior puedes activar además el **servicio de traducción del sistema** en
Ajustes → Traducción, que se usará primero si está disponible y, si no, se usará ML Kit.

## Contribuir y reportar problemas

Si encuentras un error, quieres proponer una mejora del motor de traducción o necesitas una función
nueva, tu ayuda es bienvenida. Abre una incidencia en este repositorio. Antes de abrirla:

* comprueba que no exista ya una incidencia similar;
* describe el problema con claridad e incluye el modelo de dispositivo y los pasos para reproducirlo
  si es un error relacionado con el motor de traducción.

## Documentación del fork

Los cambios de este fork respecto a HeliBoard, los errores corregidos y las mejoras aplicadas están
documentados en [`DOCUMENTACION.md`](DOCUMENTACION.md).

## Licencia

Translate Keyboard es un fork basado en HeliBoard (y OpenBoard) y se distribuye bajo la
**GNU General Public License v3.0**.

Las condiciones de esta licencia copyleft fuerte obligan a poner a disposición el código fuente
completo de las obras licenciadas y de sus modificaciones, incluidas las obras mayores que usen una
obra licenciada, bajo la misma licencia. Deben conservarse los avisos de copyright y de licencia.
Quien contribuye concede expresamente una licencia de patentes.

Consulta el archivo `LICENSE` del repositorio para más detalles.

Como la aplicación base utiliza el teclado de AOSP, con licencia Apache 2.0, también se incluye el
archivo de licencia Apache 2.0. El icono de la aplicación es original y propio de este proyecto.

## Créditos

* **HeliBoard / OpenBoard / teclado de AOSP:** por la sólida base de teclado de código abierto.
* **Material Design Authors / Google LLC:** por los iconos vectoriales usados en los ajustes.
* Todas las personas que hacen posible el desarrollo de código abierto.
