# Onda — Reproductor Local Hi-Fi (MP3 / FLAC)

Reproductor de música **100% local y sin conexión** para Android (Kotlin + Jetpack Compose + Media3). Sin inicio de sesión con Google, sin cuentas y sin permiso de `INTERNET`.

## Características

- **Diseño Studio Cobalt Hi-Fi**:
  - Tipografías empaquetadas offline: **Outfit**, **DM Sans** y **JetBrains Mono**.
  - **Modo claro, oscuro y sistema** intercambiables en tiempo real.
- **Reproducción Hi-Fi en segundo plano (`Media3` / `ExoPlayer`)**:
  - Soporte nativo para **MP3, FLAC, WAV, ALAC/AAC, OGG y Opus**.
  - Controles en notificación y pantalla de bloqueo.
- **Ecualizador real (`AudioFX`)**:
  - Preajustes *Plano*, *Estudio*, *Graves Hi-Fi*, *Vocal*, *Electrónica*, *Acústico* y *Personalizado*.
  - Control de bandas por frecuencia, *Bass Boost* y *Virtualizador*.
- **Biblioteca local y metadatos**:
  - Escaneo de `MediaStore` + carpetas personalizadas vía SAF (*Storage Access Framework*).
  - Especificaciones reales de audio (`FLAC 24/96`, `MP3 320`, etc.) mediante `MediaExtractor`.
  - Carátulas embebidas, playlists locales, favoritas, búsqueda instantánea, categorías/ambiente y géneros.
- **Letras sincronizadas (`.lrc`)**:
  - Detección automática junto a la pista o vinculación manual desde el dispositivo.
  - Resaltado y salto al tocar cualquier verso.

## Descarga

Puedes descargar el APK compilado desde la pestaña **Releases** de este repositorio.

## Compilar desde código fuente

Requiere JDK 17+, Gradle 8.8 y Android SDK 35 (`local.properties` apuntando a tu SDK):

```bash
gradle assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.
