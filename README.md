<p align="center">
  <img src="docs/screenshots/icon.png" width="120" alt="Logo de Flix">
</p>

<h1 align="center">Flix Desktop</h1>

<p align="center">
  Reproductor de música para Windows, hecho con Kotlin y Compose Multiplatform.<br>
  Busca, escucha, guarda tus favoritos y descarga canciones, sin cuenta y sin anuncios.
</p>

<p align="center">
  <img src="docs/screenshots/now-playing.png" alt="Pantalla de reproducción con letra sincronizada">
</p>

## Características

- **Búsqueda** de canciones, artistas y álbumes en YouTube Music.
- **Reproducción automática**: al tocar una canción, Flix sigue con música parecida (la "radio" de la canción) sin repetir versiones de la misma.
- **Aleatorio y repetir** (todo / una), con opción de recordarlos al reiniciar.
- **Letra sincronizada** (LRCLIB) y **cola** editable: reordenar, quitar, deshacer.
- **Biblioteca**: favoritos, listas de reproducción, historial, álbumes y artistas guardados, estadísticas de escucha.
- **Descargas** para escuchar sin conexión.
- **Integración con Windows**: teclas multimedia, bandeja del sistema, instancia única, iniciar con Windows y recuerda por dónde ibas.
- Tema claro, oscuro o del sistema.

## Capturas

| Búsqueda | Resultados |
|---|---|
| ![Búsqueda](docs/screenshots/search-idle.png) | ![Resultados](docs/screenshots/search-results.png) |

| Ajustes (oscuro) | Ajustes (claro) |
|---|---|
| ![Ajustes oscuro](docs/screenshots/settings-dark.png) | ![Ajustes claro](docs/screenshots/settings-light.png) |

## Instalación

Descarga el instalador `Flix-1.1.4-Setup.exe` desde la sección de [Releases](../../releases) y ejecútalo. Incluye todo lo necesario (también el runtime de Java).

## Compilar desde el código

Requisitos: Windows 10/11, JDK 17+ y [7-Zip](https://www.7-zip.org/).

```powershell
# 1. Descarga libmpv (el motor de audio, no se versiona por su tamaño)
powershell -File scripts/fetch-libmpv.ps1

# 2. Ejecutar
./gradlew.bat :app:run

# 3. Tests
./gradlew.bat :app:test
```

### Generar el instalador

Instalador de un clic (sin preguntas, por usuario, sin permisos de administrador). Requisitos: libmpv (paso 1 de arriba, el instalador lo incluye) e [Inno Setup 6](https://jrsoftware.org/isdl.php).

```powershell
powershell -File scripts/build-installer.ps1
```

Queda en `app/build/installer/Flix-1.1.4-Setup.exe` (~100 MB, incluye el runtime de Java). Para cambiar la versión edita `packageVersion` en `app/build.gradle.kts`. Para publicarlo en GitHub:

```powershell
gh release create v1.1.4 app/build/installer/Flix-1.1.4-Setup.exe --title "Flix Desktop 1.1.4"
```

## Tecnologías

Kotlin · Compose Multiplatform Desktop · Room · DataStore · OkHttp · NewPipeExtractor · libmpv (JNA) · Coroutines

## Estructura

```
app/src/main/kotlin/com/flix/music/
├── core/      # reproductor, datos (YouTube Music, letras, Room), sistema y diseño
├── feature/   # pantallas: inicio, búsqueda, biblioteca, reproductor, ajustes…
└── navigation/
```

## Aviso

Flix es un proyecto personal con fines educativos. No almacena ni distribuye música; el contenido proviene de servicios de terceros y su uso es responsabilidad de quien lo utiliza.

## Licencia

[GPL-3.0](LICENSE)
