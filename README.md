<div align="center">

<img src="docs/icono.jpg" width="112" alt="Icono de Contador Mus" />

# Contador Mus

**Marcador para partidas de Mus por parejas en Android, a 40 piedras, con recuento automático.**

Apunta cada mano lance a lance (Grande, Chica, Pares y Juego) y deja que la app haga las cuentas: envites, subidas, *no quiero*, órdagos y jugadas. Sin papel, sin discusiones y sin conexión.

[![Descargar APK](https://img.shields.io/badge/Descargar-APK-0A84FF?style=for-the-badge&logo=android&logoColor=white)](https://github.com/jorcho05/MusCounter/releases/latest/download/MusCounter.apk)

[![Última versión](https://img.shields.io/github/v/release/jorcho05/MusCounter?label=versi%C3%B3n&color=30D158)](https://github.com/jorcho05/MusCounter/releases/latest)
[![Descargas](https://img.shields.io/github/downloads/jorcho05/MusCounter/total?label=descargas&color=0A84FF)](https://github.com/jorcho05/MusCounter/releases)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-34A853?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)

</div>

---

## Funciones

**Equipos**
- Cuatro jugadores en el orden de la mesa: los asientos 1 y 3 son el **Equipo Azul** y los asientos 2 y 4, el **Equipo Verde**.
- **Arrastra** un nombre sobre otro para intercambiar a los jugadores y toca un nombre para cambiarlo.
- Elige quién es **mano** al empezar. Después, la mano pasa sola al siguiente jugador al cerrar cada mano, alternando los equipos.
- Si cambias a alguien de equipo con la partida empezada, cada equipo conserva sus piedras.

**La mano, lance a lance**
- Grande, Chica, Pares y Juego, con las preguntas de la mesa: *¿alguien tiene pares?* y *¿alguien tiene juego o se juega al Punto?*
- Para cada lance: **paso**, **envite** (mínimo 2 piedras), subidas de **«N más»**, **no quiero** y **órdago**.
- El *no quiero* se cobra al momento y con la cantidad correcta, aunque haya habido varias subidas.
- Barra de progreso de la mano: toca cualquier lance para corregirlo.

**Recuento automático**
- Al final de la mano, la app solo pregunta **quién gana cada lance**, con un botón directo para el **empate, que gana la mano**.
- Indica las **jugadas** de la pareja que cobra: *Par*, *Tríos* y *Duples* en Pares; *Juego* y *La 31* en Juego.
- Vista previa del total de cada equipo y de cómo quedará el marcador antes de cerrar la mano.
- La mano se liquida en orden y **gana quien llega antes a 40**, aunque el rival también los alcance en el recuento.

**Marcador**
- Marcador grande por equipos. Para corregirlo, **desliza la tarjeta** o usa los botones **− / +**.
- **Deshacer** hasta 60 pasos.
- Aviso a pantalla completa cuando un equipo gana la partida.

**Siempre a mano**
- La partida se **guarda automáticamente**: si cierras la app o se reinicia el móvil, sigue donde la dejaste.
- **Historial** de las últimas 30 partidas, con la fecha, el resultado y los jugadores de cada equipo.
- **Modo claro y modo oscuro** (negro puro), que se recuerda entre sesiones.
- La pantalla **no se apaga** durante la partida y los botones dan **respuesta háptica**.

## Privacidad

- Contador Mus **no tiene permiso de acceso a Internet**: nada sale de tu móvil.
- El único permiso que declara es la **vibración**, que Android concede sin preguntar.
- Los nombres, la partida y el historial se guardan solo en el almacenamiento interno de la app. La única copia que puede salir del móvil es la de la copia de seguridad de Android, si la tienes activada.
- Sin cuentas, sin anuncios, sin estadísticas de uso.

## Instalación

1. Desde el móvil, descarga **[MusCounter.apk](https://github.com/jorcho05/MusCounter/releases/latest/download/MusCounter.apk)**.
2. Ábrelo y, si Android lo pide, permite **instalar aplicaciones de esta fuente**.
3. Si Google Play Protect avisa de que la app no es conocida, pulsa **Más detalles → Instalar de todos modos**. Es normal en apps que no vienen de Play Store.

**Requisitos:** Android 8.0 o superior. La app no usa código nativo, así que funciona en cualquier arquitectura de procesador.

Para actualizar, instala el APK nuevo encima del anterior. La partida en curso y el historial se conservan siempre que el APK nuevo esté firmado con la misma clave.

## Cómo funciona

```mermaid
flowchart LR
    A[Equipos<br/>y mano] --> B[Grande]
    B --> C[Chica]
    C --> D{"¿Hay pares?"}
    D -- Sí --> E[Pares]
    D -- No --> F{"¿Hay juego?"}
    E --> F
    F -- Sí --> G[Juego]
    F -- No --> H[Punto]
    G --> I[Recuento]
    H --> I
    I --> J[Marcador<br/>y nueva mano]
```

- **Cada lance termina de una de cuatro formas.** *Paso* (nadie envida o no se acepta el envite, y se decide en el recuento), *no quiero* (se cobra en el momento), *querido* (las piedras quedan pendientes para el recuento) u *órdago querido* (la mano salta directamente al recuento y quien gane ese lance gana la partida).
- **El *no quiero* tras varias subidas.** Si solo hubo un envite, el rechazo vale 1 piedra. Si hubo subidas, vale lo que había en juego antes de la última. Por ejemplo: Azul envida 2, Verde sube 10 más y Azul no quiere, así que Verde cobra 2. Si Azul hubiera subido 15 más y Verde no hubiera querido, Azul cobraría 12.
- **Qué se cobra en el recuento.**

  | Lance | En paso | Envite querido |
  |---|---|---|
  | Grande / Chica | 1 piedra | Piedras del envite |
  | Pares | Jugadas | Piedras del envite + jugadas |
  | Juego | Jugadas | Piedras del envite + jugadas |
  | Punto | 1 piedra | Piedras del envite |

  Las jugadas se suman para cada uno de los dos jugadores de la pareja: *Par* 1, *Tríos* 2 y *Duples* 3; *Juego* 2 y *La 31* 3. Tras un *no quiero* en Pares o Juego, las jugadas las cobra la pareja que se llevó la piedra.
- **Liquidación en orden.** El recuento se suma lance a lance (Grande, Chica, Pares y Juego) y se detiene en cuanto un equipo llega a 40, que es quien gana la partida.
- **Estado y deshacer.** Todo el estado de la partida es inmutable y vive en un `StateFlow` del `ViewModel`. Cada acción guarda una foto del estado anterior para poder deshacerla. Después de cada cambio, la partida, las fotos para deshacer y el historial se guardan como JSON en `SharedPreferences`.

## Compilar desde el código

Requisitos: **Android Studio** reciente (2024.2 «Ladybug» o posterior) o JDK 17 con el Android SDK 35.

```bash
git clone https://github.com/jorcho05/MusCounter.git
cd MusCounter
./gradlew assembleDebug          # APK de depuración, listo para instalar
```

En Windows, usa `gradlew.bat assembleDebug`. El APK aparece en `app/build/outputs/apk/debug/`.

> `local.properties` (la ruta del SDK en tu equipo) está excluido de Git: Android Studio lo crea automáticamente al abrir el proyecto.

## Tecnologías

| | |
|---|---|
| Lenguaje | Kotlin 2.0 |
| Interfaz | Jetpack Compose (BOM 2024.12) + Material 3, con un tema propio de estilo iOS |
| Arquitectura | `AndroidViewModel` + `StateFlow` con estado inmutable |
| Persistencia | `SharedPreferences` con serialización JSON (`org.json`) |
| Compilación | Gradle 8.11 · Android Gradle Plugin 8.7 · minSdk 26 · targetSdk 35 |

Sin dependencias de terceros: solo librerías de AndroidX y Jetpack Compose.

## Estructura del proyecto

```
app/src/main/java/com/example/muscounter/
├── MainActivity.kt         Punto de entrada: tema, barras del sistema y pantalla siempre encendida
├── MusViewModel.kt         Reglas del juego: equipos, lances, envites, recuento y deshacer
├── MusStorage.kt           Guardado de la partida, historial y preferencias (JSON)
├── MusScoreScreen.kt       Marcador, hoja de la mano, recuento y aviso de victoria
├── PlayerSetupScreen.kt    Equipos, partida guardada e historial
└── IosTheme.kt             Colores, tipografía y componentes de estilo iOS (modo claro y oscuro)
```

---

<sub>Contador Mus es un proyecto independiente. Implementa el Mus por parejas a 40 piedras con 4 jugadores; algunas reglas pueden variar según la región o la mesa.</sub>
