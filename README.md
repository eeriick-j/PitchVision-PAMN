# Pitch Vision

Aplicación Android nativa de análisis de fútbol. Este repositorio contiene, por ahora, el
**módulo de autenticación**: cuentas locales (registro e inicio de sesión) y acceso con
**Google** y **Microsoft**.

Kotlin · Jetpack Compose · Material 3 · MVVM · Navigation Compose · Room · DataStore ·
Coroutines y StateFlow.

## Funcionalidad

- Registro con nombre, correo y contraseña, con validación en vivo de cada campo.
- Inicio de sesión con cuentas locales.
- Inicio de sesión con Google (Credential Manager) y Microsoft (MSAL).
- Las cuentas sociales se vinculan por correo verificado: si ya existe una cuenta local con
  ese correo se reutiliza el mismo perfil y se conserva la contraseña local.
- Sesión persistente entre arranques: solo se guarda el identificador de la cuenta.
- Pantalla de cuenta con cierre de sesión, estados de carga, vacío y error, y adaptación a
  móvil horizontal y pantallas grandes.

## Arquitectura

```
ui (Compose) → viewmodel (StateFlow) → domain (AuthRepository, modelos, validación)
                                              ↑
                                     data (AuthRepositoryImpl, Room, DataStore, OAuth)
```

```
app/src/main/java/com/example/pitchvision
├── data
│   ├── auth       AuthRepositoryImpl, PasswordHasher, SessionStore,
│   │              GoogleAuthClient, MicrosoftAuthClient
│   └── local      Room (entidad, DAO, base de datos, mappers)
├── di             AppContainer (inyección manual)
├── domain
│   ├── auth       AuthRepository, AuthValidator, AuthException
│   └── model      User, AuthProvider, SocialProfile
├── navigation     PitchVisionNavHost
├── ui             auth, home, components, theme, splash
├── viewmodel      AuthViewModel
└── MainActivity.kt, PitchVisionApplication.kt
```

## Requisitos

- Android Studio (AGP 9.5, JDK del IDE).
- Android SDK 37, `minSdk` 24.
- Gradle Wrapper 9.7.1 (incluido en el repositorio).

## Ejecución

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

También se puede abrir el proyecto en Android Studio y ejecutar la configuración `app` sobre
un emulador o dispositivo con Android 7.0 o superior.

## Configuración de Google y Microsoft

Los identificadores de cliente OAuth **no se versionan**. Se leen desde `local.properties`
(ignorado por Git, junto al archivo del SDK):

```properties
sdk.dir=...
GOOGLE_WEB_CLIENT_ID=1234567890-abc...apps.googleusercontent.com
MICROSOFT_CLIENT_ID=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
```

Sin estas claves la aplicación funciona con cuentas locales; los botones sociales muestran un
error explicativo hasta que se configuren.

### Google

1. En [Google Cloud Console](https://console.cloud.google.com/apis/credentials) crea un
   **ID de cliente OAuth de tipo "Aplicación web"**. Credential Manager devuelve un ID token y
   el `aud` debe ser ese cliente web, por eso se usa el identificador web y no el de Android.
2. Crea también un **cliente de Android** con el nombre de paquete `com.example.pitchvision` y
   la huella SHA-1 de la firma de depuración:

   ```bash
   ./gradlew signingReport
   ```

   Copia la SHA-1 de la variante `debug` (y añade la de release si publicas la app).
3. Copia el identificador del cliente **web** en `GOOGLE_WEB_CLIENT_ID`.

### Microsoft

1. Registra una aplicación en [Azure Portal](https://portal.azure.com) → *Microsoft Entra ID*
   → *Registros de aplicaciones*.
2. En *Autenticación* añade la plataforma **Android** con el nombre de paquete
   `com.example.pitchvision`, la SHA-1 anterior y la URI de redirección
   `msal<client-id>://auth`, sustituyendo `<client-id>` por el identificador de la aplicación
   (por ejemplo `msal00000000-0000-0000-0000-000000000000://auth`).
3. Copia el *Application (client) ID* en `MICROSOFT_CLIENT_ID`. La aplicación usa la autoridad
   `https://login.microsoftonline.com/common` y el permiso `User.Read`.

La URI de redirección se inyecta en el manifiesto como `microsoftAuthScheme`, de modo que el
esquema siempre coincide con el cliente configurado.

## Cuentas locales y datos

- Las cuentas se guardan en Room (`users`), un perfil por correo (`email` único).
- Las contraseñas se almacenan como `PBKDF2-HMAC-SHA256` con sal aleatoria de 16 bytes y
  120 000 iteraciones; nunca en texto plano.
- La sesión se guarda en DataStore Preferences con el identificador del usuario.

## Pantallas

| Pantalla | Descripción |
| --- | --- |
| Splash | Comprobación de la sesión guardada. |
| Acceso / Registro | Formulario validado, visibilidad de contraseña, botones sociales y aviso de privacidad. |
| Cuenta | Perfil del usuario autenticado, proveedor de acceso y cierre de sesión. |

## Pruebas

`AuthValidatorTest` y `PasswordHasherTest` cubren la validación de formularios y el hash de
contraseñas (incluida la verificación con valores corruptos):

```bash
./gradlew :app:testDebugUnitTest
```

## Notas

- El proyecto vive en una ruta con caracteres no ASCII (`...\4º\PAMN`). AGP 9 lo bloquea por
  defecto y por eso `gradle.properties` define `android.overridePathCheck=true`. Además,
  Gradle 9.6 escribía el *classpath* de los procesos de test en UTF-8 mientras la JVM de
  Windows lo leía con la página de códigos ANSI, lo que rompía `testDebugUnitTest`; el wrapper
  usa **9.7.1**, que ya escribe ese archivo con la codificación nativa.
- `android.disallowKotlinSourceSets=false` es necesario para que KSP registre las fuentes
  generadas por Room con el soporte de Kotlin integrado de AGP 9.
