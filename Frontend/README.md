# MAIA · Frontend

Interfaz web de **MAIA**, una mesa de ayuda inteligente. El cliente reporta un incidente, un agente de IA lo clasifica, lo prioriza y lo asigna a un técnico, vigila el SLA, y el administrador revisa las decisiones dudosas.

Hecho con Angular 21 (componentes standalone, sin zone.js), TypeScript estricto y Tailwind CSS 4. Consume la API de `Backend/` (Spring Boot), cuyo contrato está en [`docs/api.md`](../docs/api.md).

## Requisitos

- Node.js 20.19, 22.12 o 24 en adelante (los que admite Angular 21) y npm 11.
- El backend corriendo en `http://localhost:18080` (con Docker o con Maven).

## Cómo levantarlo

### Con Docker, junto con todo MAIA

Desde la raíz del repositorio, con los `.env` creados (ver el [README de la raíz](../README.md)):

```bash
docker compose up -d --build
```

El frontend se compila con Node y lo sirve nginx en http://localhost:4300 (se cambia con `MAIA_FRONTEND_PORT`). nginx también reenvía `/api` y `/actuator` al backend, así el navegador ve un solo origen. Para no chocar con el CORS del backend al reenviar, nginx quita la cabecera `Origin`. Los datos de demostración y las cuentas sembradas también están en el README de la raíz.

### En modo desarrollo

Con el backend arriba (por ejemplo `docker compose up -d` desde la raíz, o `docker compose up -d postgres ia-service` y el backend con Maven), desde `Frontend/`:

```bash
npm install
npm start
```

Abre `http://localhost:4200`. El servidor de desarrollo reenvía `/api` y `/actuator` al backend con el proxy de `proxy.conf.json`, así que el código siempre pide rutas relativas y no hay problemas de CORS. Por defecto el backend publicado está en `http://localhost:18080`; si cambia `MAIA_BACKEND_PORT`, actualiza `target` en ese archivo.

Una base recién creada no tiene categorías ni técnicos: se crean desde **Administración** con la cuenta ADMIN del `.env`, o se cargan los datos de demostración.

### Despliegue en Vercel

En Vercel configura el directorio raíz como `Frontend`, el comando de build como `npm run build` y la salida como `dist/maia/browser`. Define `MAIA_API_URL` en los entornos de Vercel con la URL pública base de la API, incluyendo `/api` (por ejemplo, `https://api.ejemplo.com/api`), y vuelve a desplegar. Esta variable se incorpora durante el build al JavaScript del navegador, por lo que la URL no es un secreto. Si no está definida, el frontend conserva `/api`, que funciona con el proxy local/Docker pero no apunta automáticamente a un backend externo en Vercel.

Como el navegador llamará al backend desde el dominio de Vercel, configura también `MAIA_CORS_ALLOWED_ORIGINS` en el backend con el origen exacto del frontend, por ejemplo `https://maia.vercel.app`. La API debe estar publicada por HTTPS. Configura la variable para Production y Preview según los entornos que vayas a utilizar.

### Instalar MAIA como aplicación (PWA)

La build de producción incluye el manifiesto y el service worker de Angular. En un navegador compatible, usa **Instalar aplicación** desde el menú del navegador para añadir MAIA al escritorio o a la pantalla de inicio. El service worker guarda la interfaz y sus recursos estáticos para que el shell de la aplicación pueda abrirse sin conexión; las funciones que consultan o modifican tickets siguen necesitando el backend.

El service worker se registra solo en producción. Para probarlo, ejecuta MAIA con Docker en `http://localhost:4300` (localhost se considera un contexto seguro) o sírvela desde un sitio con HTTPS. No se cachean las respuestas de la API.

### Scripts

| Comando | Qué hace |
|---|---|
| `npm start` | Servidor de desarrollo con proxy en el puerto 4200 |
| `npm run build` | Build de producción en `dist/maia` (falla si se pasan los presupuestos de tamaño) |
| `npm test` | Pruebas unitarias con Vitest |
| `npm run lint` | ESLint, incluidas las reglas de dependencia entre capas |

## Arquitectura

Modular por funcionalidad. Cada funcionalidad se carga en diferido y sus rutas se protegen con `canMatch`, así un rol nunca descarga el código de pantallas que no le corresponden.

```
src/app/
  core/            singletons: auth (sesión, interceptor, guards), http (errores, listas paginadas),
                   notifications (contador y sondeo), config, layout (marco y menú)
  shared/
    ui/            componentes de presentación sin HTTP (etiquetas, estados, paginador, diálogo...)
    forms/         validadores que replican al backend y errores de campo
    util/          funciones puras, pipes de fecha, configuración (InjectionToken)
    domain/        enums, etiquetas en español y modelos compartidos
    data-access/   catálogos que usan varias funcionalidades
  features/
    auth/          ingresar y registro
    tickets/       crear, mis tickets, lista por rol y detalle
    notifications/ lista paginada y marcado de notificaciones
    dashboard/     indicadores y carga de técnicos
    agent/         bandeja de revisión, expediente, asignación y ajustes
    administration/ catálogos, técnicos, SLA, artículos y usuarios (provisional)
    home/          sin permiso y no encontrado
```

Reglas de dependencia, verificadas por ESLint (`npm run lint` falla si se rompen):

- `features` puede importar de `core` y `shared`; `core` solo de `shared`; `shared` de nadie.
- Una funcionalidad nunca importa de otra: lo común sube a `shared`.
- Entre capas se importa con los alias `@core/*`, `@shared/*` y `@features/*`.

Rutas protegidas principales (los endpoints usan el prefijo `/api`):

- `/agente/**` (ADMIN): bandeja paginada de pendientes (`GET /agent/decisions/pending`, de la más antigua a la más reciente); expediente `/agente/tickets/:id` con vistas validadas para TRIAGE, ASSIGNMENT, REASSIGNMENT, ESCALATION y HANDOFF, y respaldo genérico. Las decisiones `PENDING` se revisan con `PUT /agent/decisions/{id}/review`; la asignación o reasignación manual de técnicos activos, disponibles y con cupo usa `POST /agent/tickets/{id}/assignment`. Los ajustes se leen con `GET /agent/settings` y se guardan por clave con `PUT /agent/settings/{key}`.
- `/indicadores` (ADMIN y SUPERVISOR): resumen y carga vigente por técnico con `GET /reports/summary` y `GET /reports/technicians`. `/reports` y `/reports/**` redirigen allí con los mismos permisos. La portada por rol se configura en `core/auth/home-path.ts`.
- `/notificaciones` (usuarios autenticados): lista paginada con filtro de no leídas (`GET /notifications`), marcado individual (`PUT /notifications/{id}/read`) y masivo (`PUT /notifications/read-all`). El contador de la barra consulta `GET /notifications/unread-count` cada `APP_CONFIG.notificationsPollMs` (30 s); el sondeo se detiene sin sesión o con la pestaña oculta (`visibilitychange`) y se reanuda al volver.

Convenciones:

- Estado con signals en stores por funcionalidad, provistos en sus rutas. Son globales la sesión y el contador de notificaciones. Sin NgRx.
- HTTP únicamente en los servicios de `data-access` y `core/notifications`. RxJS para flujos asíncronos y signals para el estado de la vista.
- Componentes `OnPush` con `input()`/`output()`, control de flujo nativo e `inject()`. Formularios reactivos tipados.
- Cada vista con datos cubre cargando, vacío, error con reintento y éxito. Los envíos bloquean el doble clic.
- Ningún componente lee `error.error`: todo error pasa por `toAppError` (`core/http/app-error.ts`).
- Las etiquetas, el color y el icono de cada enum están en `shared/domain/labels.ts`. El color nunca va solo.
- Código en inglés; interfaz, rutas visibles y documentación en español.

Los formularios con signals, `resource` y `httpResource` siguen siendo experimentales en Angular 21.2. Por eso se usan formularios reactivos y `HttpClient` con RxJS.

## Sesión y seguridad

- JWT en `Authorization: Bearer`, sin cookies. Register, login, refresh y logout se envían sin Bearer.
- El access token vive solo en memoria. El refresh token se guarda en `localStorage`, compartido entre pestañas. Con `sessionStorage`, duplicar una pestaña copiaría el token y las dos terminarían reutilizándolo.
- El refresh token es de un solo uso y reutilizarlo cierra toda la sesión. Por eso hay una sola renovación en vuelo por pestaña, y entre pestañas la renovación corre dentro de un Web Lock (`navigator.locks`) que relee el token guardado.
- Ante un 401 se renueva una vez y se reintenta la petición una vez. Si vuelve a fallar, se cierra la sesión local y se va a login con `returnUrl` (solo rutas internas).
- Cerrar sesión en una pestaña la cierra en todas.

**Riesgo ante XSS.** Un script inyectado en la página podría leer el refresh token de `localStorage`. Para reducirlo:

- Todo dato del servidor se muestra por interpolación de Angular, que escapa el HTML.
- No se usa `innerHTML` con datos del servidor ni `bypassSecurityTrust*`. Si alguien los necesita, debe revisarse antes en el equipo.
- No se cargan scripts de terceros.

Si el backend llega a ofrecer el refresh token en una cookie `HttpOnly`, conviene migrar a ese esquema.

## Pruebas

`npm test` corre las pruebas unitarias (118 aprobadas en la última ejecución). Cubren:

- La sesión: renovación única con peticiones concurrentes, un solo reintento, rotación hecha por otra pestaña, cierre ante 401 del refresh, error de red, restauración y evento `storage`.
- El interceptor, los guards por rol, el menú por rol y el normalizador de errores (sin red, 400 con y sin campos, 401, 403, 404, 409, 429 con `Retry-After`, 5xx y HTML).
- Los validadores, los filtros de la lista en la URL, el sondeo del ticket recién creado y los formularios de crear ticket y cambio de estado.
- El agente: consulta paginada de pendientes, expediente y respaldo del payload, validación de revisión y conflictos, asignación manual y validación de ajustes.
- El tablero de indicadores, sus estados y los guards y redirecciones de `/indicadores` y `/reports/**`.
- Las notificaciones: lista, filtros, marcado individual y masivo, badge y sondeo de 30 s ante cambios de visibilidad y cierre de sesión.

## Equipo

El reparto del frontend y las guías para cada módulo están en [`docs/reparto.md`](docs/reparto.md). Lo que el backend todavía no ofrece está en [`docs/endpoints-pendientes.md`](docs/endpoints-pendientes.md).
