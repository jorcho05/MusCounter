<p align="center">
  <img src="docs/icono.jpg" alt="Icono de Contador Mus" width="140">
</p>

<h1 align="center">Contador Mus</h1>

<p align="center">
  Marcador para partidas de Mus a 4 jugadores, hecho en Android con Kotlin y Jetpack Compose.
</p>

---

## Descripción

**Contador Mus** lleva la cuenta de una partida de Mus por parejas (Equipo **Azul** contra Equipo **Verde**) a **40 piedras**. En lugar de sumar puntos a mano, la app guía cada mano lance a lance (Grande, Chica, Pares y Juego/Punto), registra los envites y calcula el recuento automáticamente al final.

## Funcionalidades

- **Organización de equipos**: cuatro jugadores en el orden de la mesa (asientos 1 y 3 Azul, 2 y 4 Verde), con nombres editables, reordenación arrastrando y elección de quién es mano.
- **Seguimiento de la mano por lances**: Grande, Chica, Pares y Juego (o Punto si nadie tiene juego).
  - Paso general, envites con subidas («N más»), *no quiero* y **órdago**.
  - Cálculo correcto de lo que se cobra en un *no quiero* tras varias subidas.
  - Preguntas previas: ¿hay pares en la mesa? ¿hay juego o se juega al punto?
- **Recuento automático**: elección del ganador de cada lance (o empate a favor de la mano) y jugadas de cada pareja (Par, Tríos, Duples; Juego, La 31). Se liquida en orden y gana quien llega antes a 40.
- **La mano rota** automáticamente al cerrar cada mano.
- **Corrección manual** del marcador con +/− y **deshacer** (hasta 60 pasos).
- **Partida guardada**: si se cierra la app, la partida se recupera al volver a abrirla.
- **Historial** de las últimas 30 partidas terminadas.
- **Modo claro y modo oscuro**, que se recuerda entre sesiones.
- Pantalla siempre encendida durante la partida y respuesta háptica en los botones.

## Tecnologías

| | |
|---|---|
| Lenguaje | Kotlin 2.0.21 |
| UI | Jetpack Compose (BOM 2024.12.01) + Material 3, con un tema propio de estilo iOS |
| Arquitectura | `AndroidViewModel` + `StateFlow` (estado inmutable) |
| Persistencia | `SharedPreferences` con serialización JSON |
| Build | Gradle 8.11.1, Android Gradle Plugin 8.7.3 |
| SDK | `minSdk 26` (Android 8.0) · `targetSdk 35` · `compileSdk 35` |
| Java | 17 |

## Estructura del proyecto

```
app/src/main/
├── AndroidManifest.xml
├── java/com/example/muscounter/
│   ├── MainActivity.kt        # Punto de entrada: tema, barras del sistema y pantalla principal
│   ├── MusViewModel.kt        # Reglas del juego: equipos, lances, envites, recuento y deshacer
│   ├── MusStorage.kt          # Guardado de la partida, historial y preferencias (JSON)
│   ├── MusScoreScreen.kt      # Marcador y hoja de la mano (lances, envites, recuento)
│   ├── PlayerSetupScreen.kt   # Pantalla de equipos, partida guardada e historial
│   └── IosTheme.kt            # Colores, tipografía y componentes de estilo iOS
└── res/                       # Icono de la app y tema
```

## Compilar y ejecutar

### Requisitos

- [Android Studio](https://developer.android.com/studio) (versión reciente) o el Android SDK con la plataforma 35 instalada.
- JDK 17.

### Con Android Studio

1. Clona el repositorio:
   ```bash
   git clone https://github.com/jorcho05/MusCounter.git
   ```
2. Abre la carpeta en Android Studio y espera a que termine la sincronización de Gradle.
3. Conecta un dispositivo o arranca un emulador y pulsa **Run ▶**.

### Desde la línea de comandos

```bash
# Windows
gradlew.bat assembleDebug

# Linux / macOS
./gradlew assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.

> El archivo `local.properties` (con la ruta del SDK) no se incluye en el repositorio: Android Studio lo crea automáticamente al abrir el proyecto.

## Descargar el APK

El APK compilado está disponible en la sección [Releases](https://github.com/jorcho05/MusCounter/releases). Para instalarlo en el móvil hay que permitir la instalación de aplicaciones de origen desconocido.

## Autor

Desarrollado por **Jorge** ([@jorcho05](https://github.com/jorcho05)).
