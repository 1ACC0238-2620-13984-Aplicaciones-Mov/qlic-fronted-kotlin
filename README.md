# Qlic Frontend Mobile

Aplicación Android nativa de Qlic desarrollada con Kotlin, Jetpack Compose y Material 3. Consume el backend v1.5.0 de Qlic.

## Tecnologías

- Kotlin y corrutinas.
- Jetpack Compose y Material 3.
- Navigation Compose.
- Retrofit, OkHttp y Gson.
- DataStore y Android Keystore para la sesión.
- CameraX y ML Kit para el registro mediante código QR.
- JUnit y pruebas instrumentadas de Compose.

## Funcionalidades conectadas

- Registro con términos vigentes, inicio de sesión y perfil editable.
- Recuperación de contraseña mediante solicitud y confirmación con token, sin guardar el token ni la nueva contraseña fuera de la vista.
- Sesión cifrada, acceso compartido y cambio de cuenta con permisos de propietario, operador y consulta.
- Dashboard con consumo, caudal, presión y estado de dispositivos por ubicación. La última lectura del Dashboard puede consultarse sin conexión, con su fecha visible.
- Creación de ubicaciones y puntos de agua. Registro por QR o ingreso manual, filtro de dispositivos por ubicación, edición del nombre y asignación de puntos por nombre.
- Listado, filtrado, detalle y reconocimiento de alertas.
- Configuración de umbrales, preferencias y destinatarios autorizados.
- Reporte de consumo por período y comparación, con una vista de consumo dentro y fuera del horario configurado, tarifa configurable y meta mensual de reducción.
- Inventario de tanques, registro, edición e historial de niveles.
- Registro y seguimiento de incidencias vinculadas a dispositivos, puntos de agua o alertas. Solicitud de visita técnica según la suscripción.
- Catálogo de planes del backend, activación de prueba, gestión de la suscripción y consulta de pagos simulados.
- Interfaz completa en inglés y español latinoamericano (`es-419`).
- Registro y retiro automático del token de notificaciones del dispositivo al abrir o cerrar la sesión.

## Requisitos

- Android Studio con su JDK integrado.
- Android SDK 37.
- Emulador o dispositivo físico con Android 8.0 (API 26) o superior.
- Cámara disponible para probar el escaneo QR. En un emulador también se puede usar el ingreso manual.
- Conexión a Internet para acceder al backend desplegado.
- Google Play services actualizado en el dispositivo para recibir notificaciones.

## Ejecución en Android Studio

1. Abrir la carpeta del proyecto en Android Studio.
2. Esperar a que finalice la sincronización de Gradle.
3. Crear o seleccionar un dispositivo virtual con API 26 o superior.
4. Seleccionar la configuración `app`.
5. Ejecutar la aplicación.
6. Crear una cuenta de prueba o iniciar sesión con una cuenta existente. El repositorio no incluye credenciales predeterminadas.

Si el proyecto está dentro de OneDrive, los archivos generados se guardan en `C:\Android\Build\qlic-frontend-mobile` para evitar bloqueos de sincronización. La variable `QLIC_ANDROID_BUILD_ROOT` permite elegir otra ubicación local.

## Firebase Cloud Messaging

La app ya incluye la configuración oficial de Firebase para `com.qlic.mobile` y `com.qlic.mobile.debug`. Al iniciar una sesión, obtiene el token FCM del dispositivo y lo registra en el API; al cerrar sesión intenta retirarlo. Las notificaciones visibles requieren que el backend emita un envío al token registrado.

## Backend

La URL base utilizada por las variantes `debug` y `release` es:

```text
https://qlic-backend-api.onrender.com/
```

La instancia gratuita puede tardar en responder la primera vez mientras se reactiva. La aplicación conserva estados de carga y permite reintentar las consultas.

Para preparar una demostración, activa la prueba con una cuenta de ensayo. En **Negocio → Dispositivos**, crea una ubicación y un punto de agua, registra un dispositivo y asígnalo al punto. Envía lecturas al dispositivo con `POST /api/v1/consumption-readings` desde Swagger para visualizar datos en el Dashboard y los reportes. Un tanque recién creado muestra su primer porcentaje tras recibir una lectura por `POST /api/v1/tanks/{tankId}/levels`.

[Documentación de la API](https://qlic-backend-api.onrender.com/swagger-ui/index.html)

## Verificación

Desde PowerShell, usando el JDK de Android Studio:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\Android\Temp\qlic-jvm-tmp'
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease
.\gradlew.bat connectedDebugAndroidTest
```

La segunda instrucción requiere un emulador o dispositivo conectado. El APK de depuración queda firmado con la clave de desarrollo local. El APK de producción generado por `assembleRelease` no está firmado; para distribuirlo se debe configurar una clave de publicación administrada de forma segura y fuera del repositorio.

## Seguridad y alcance de demostración

- El tráfico HTTP sin cifrar está deshabilitado.
- Los tokens no se registran ni se almacenan en texto plano.
- La sesión se cifra con AES-GCM y una clave protegida por Android Keystore.
- Las copias de seguridad de la aplicación están deshabilitadas para no exportar la sesión.
- La compilación `release` aplica reducción y ofuscación.
- No se incluyen tokens de usuarios, contraseñas, certificados ni credenciales de demostración. El archivo de configuración Firebase solo identifica los clientes Android públicos necesarios para FCM.

La app aplica los permisos de la sesión a los controles y descarta las peticiones pendientes de sesiones anteriores. El backend decide el acceso a los datos y operaciones. La asignación de técnicos y la resolución interna de incidencias corresponden al personal de soporte.
