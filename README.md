# Mis gastos

App de Android para llevar el control de gastos, ingresos, ahorro, presupuestos, pagos fijos y cambios entre dólares y córdobas. Los datos se guardan en el teléfono y en la copia cifrada que Android hace en la cuenta de Google. Si se inicia sesión con Google, también en una carpeta privada de su Google Drive.

Para que funcione el inicio de sesión hay que registrar la app en Google Cloud: API de Google Drive activada, permiso `drive.appdata`, estado "En producción" y un cliente de Android con el paquete `com.ericksv.gastos` y la huella SHA-1 de la firma. No hace falta ninguna clave dentro del código.

La moneda principal es el córdoba y se puede anotar en dólares. La app usa internet solo para consultar la tasa oficial del Banco Central de Nicaragua; nunca envía tus movimientos.

Hecha con Kotlin, Jetpack Compose y Room. Funciona en Android 8 o superior.

La tipografía es Archivo, con licencia libre SIL OFL (`app/src/main/assets/licencias`). En los colores, el negro es lo que salió y el azul lo que sigue siendo tuyo (`ui/Theme.kt`).

## Organización

- `app/src/main/java/com/ericksv/gastos/data`: base de datos, repositorio y copia de seguridad.
- `app/src/main/java/com/ericksv/gastos/domain`: cálculos de dinero, presupuestos y gastos fijos.
- `app/src/main/java/com/ericksv/gastos/ui`: pantallas.

El dinero se guarda en centavos y la tasa con cuatro decimales, siempre como números enteros. Cada movimiento en dólares conserva su tasa, y `amountCents` es siempre su valor en córdobas.

`res/raw/digicert_g2_intermedio.pem` es un certificado público de DigiCert que el servidor del Banco Central no envía. Vence en marzo de 2031.

## Comandos

```sh
./gradlew testDebugUnitTest lintDebug   # pruebas y revisión
./gradlew connectedDebugAndroidTest     # pruebas de la base de datos, con emulador encendido
./gradlew assembleRelease               # app/build/outputs/apk/release/app-release.apk
```

La versión de pruebas (`com.ericksv.gastos.debug`) se instala aparte y no toca los datos de la app real.

## Firma

La clave y su contraseña están fuera del repositorio, en `~/.android-keys/`. Guarda una copia en un lugar seguro: sin esa clave no se puede actualizar la app sin desinstalarla, y al desinstalarla se borran los datos.

Para publicar una actualización, sube `versionCode` en `app/build.gradle.kts`.

## Cambios en la base de datos

Si cambias `Entities.kt`, aumenta la versión en `Database.kt` y agrega una migración. Los esquemas de cada versión quedan en `app/schemas/` y deben incluirse en git.
