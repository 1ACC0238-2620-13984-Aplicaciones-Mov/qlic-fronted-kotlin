# Cierre funcional de Sprint 3 para Qlic móvil

## Objetivo

Completar en la app Kotlin los flujos que aún no tienen una pantalla o una
integración real: recuperación de contraseña, configuración de tarifa de agua y
meta mensual de reducción. Preparar también la integración de notificaciones
push sin añadir credenciales de Firebase ni enviar tokens ficticios.

## Alcance

### Recuperación de contraseña

- Desde el inicio de sesión, el usuario podrá solicitar el enlace de
  recuperación con su correo.
- La app llamará a `POST /api/v1/authentication/password-reset/request`.
- Se mostrará una confirmación neutral, aun si el correo no está registrado,
  como indica el contrato del API.
- En una segunda vista, el usuario podrá pegar el token recibido y definir una
  contraseña nueva. La app llamará a
  `POST /api/v1/authentication/password-reset/confirm`.
- El token y la contraseña se mantendrán solamente en memoria durante el
  formulario; no se guardarán en el teléfono.

### Tarifa y meta mensual

- La pantalla de reportes incluirá una sección de configuración de consumo.
- La tarifa se leerá con `GET /api/v1/consumption/tariff` y se actualizará con
  `PUT /api/v1/consumption/tariff`, usando categoría doméstica o comercial y,
  de ser necesario, un precio propio por metro cúbico.
- La meta se consultará y definirá para el mes vigente mediante
  `GET/PUT /api/v1/consumption/goals/{yyyy-MM}`.
- La interfaz mostrará línea base, consumo acumulado, meta, progreso y estado
  (`ON_TRACK`, `AT_RISK`, `EXCEEDED` o `ACHIEVED`).
- Los mensajes de error del API se mostrarán al usuario y los casos 403 se
  tratarán como restricciones de permisos, sin ocultar el resto del reporte.

### Preparación de notificaciones push

- Se agregará una capa de API para registrar y retirar un token con
  `POST/DELETE /api/v1/notifications/device-tokens`.
- La app solo intentará registrarlo si un proveedor entrega un token real y no
  vacío.
- Mientras no exista `google-services.json` del proyecto Firebase de Qlic, el
  proveedor será seguro y desactivado: no habrá dependencia de Firebase, token
  inventado ni llamada inválida al backend.
- Cuando se entregue esa configuración, solo faltará incorporar el proveedor
  FCM que entregue el token a esta capa ya creada.

## Alternativas consideradas

1. **Implementar los tres flujos y dejar push preparado sin Firebase.**
   Elegida: permite completar las historias funcionales sin introducir una
   configuración falsa ni exponer credenciales.
2. Implementar Firebase de inmediato con un archivo de ejemplo. Descartada:
   un `google-services.json` ficticio no permite recibir notificaciones y
   produciría una configuración engañosa.

## Verificación

- Cada comportamiento nuevo tendrá una prueba unitaria previa que falle antes
  de añadir la implementación.
- Se validarán solicitudes, éxito y errores de recuperación, tarifa y meta.
- Se comprobará que la capa push no registra nada cuando no hay proveedor
  configurado.
- Al final se ejecutarán las pruebas unitarias y la compilación del APK de
  depuración.

## Fuera de alcance

- Crear o administrar el proyecto Firebase.
- Añadir `google-services.json` sin recibir el archivo oficial del proyecto.
- Envío real de una notificación push: requiere la configuración Firebase
  legítima y un dispositivo registrado.
