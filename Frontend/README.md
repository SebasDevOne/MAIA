# MAIA · Frontend

Interfaz web de **MAIA**, una mesa de ayuda inteligente. El cliente reporta un incidente, un agente de IA lo clasifica, lo prioriza y lo asigna a un técnico, vigila el SLA, y el administrador revisa las decisiones dudosas.

Hecho con Angular 21 (componentes standalone, sin zone.js), TypeScript estricto y Tailwind CSS 4. Consume la API de `MAIA-backend` (Spring Boot), cuyo contrato está en `MAIA-backend/docs/api.md`.

## Requisitos

- Node.js 20.19, 22.12 o 24 en adelante (los que admite Angular 21) y npm 11.
- El backend corriendo en `http://localhost:8080` (con Docker o con Maven).

## Cómo levantar todo

### Opción rápida: todo con Docker

Desde `maia/` (con `MAIA-backend/` al lado y su `.env` creado):

```bash
docker compose up -d --build
```

`compose.yaml` incluye el compose del backend sin modificarlo y agrega el frontend. El frontend se compila con Node y lo sirve nginx, que también reenvía `/api` y `/actuator` al backend, así el navegador ve un solo origen. Para no chocar con el backend al reenviar, nginx quita la cabecera `Origin`.

| Servicio | URL |
|---|---|
| Frontend | http://localhost:4300 (se cambia con `MAIA_FRONTEND_PORT`) |
| API del backend | http://localhost:8080/api |
| Salud del backend | http://localhost:8080/actuator/health |

Para cargar los datos de demostración, desde `MAIA-backend/`. **Reemplaza los datos de operación**; conserva las cuentas ADMIN:

```bash
docker compose cp docs/db postgres:/tmp/
docker compose exec postgres psql -U maia -d maia -f /tmp/db/05-datos-demo.sql
docker compose exec -T postgres psql -U maia -d maia < docs/postman/datos-demo.sql
```

Las cuentas sembradas están en `MAIA-backend/docs/db/usuarios-demo.md`.

### 1. Backend

Desde `MAIA-backend/`, con un `.env` creado a partir de `.env.example`:

```bash
docker compose up -d --build
```

Levanta PostgreSQL, el backend en el puerto 8080 (se cambia con `MAIA_BACKEND_PORT`) y el servicio de IA. Para comprobar que está arriba:

```bash
curl http://localhost:8080/actuator/health
```

Una base recién creada no tiene categorías ni técnicos: se crean desde **Administración** con la cuenta ADMIN del `.env`. Las cuentas de demostración existen solo si se cargó `docs/db/05-datos-demo.sql` (ver `MAIA-backend/docs/db/usuarios-demo.md`). Ojo: ese script reemplaza datos.

### 2. Frontend

Desde `maia/`:

```bash
npm install
npm start
```

Abre `http://localhost:4200`. El servidor de desarrollo reenvía `/api` y `/actuator` al backend con el proxy de `proxy.conf.json`, así que el código siempre pide rutas relativas y no hay problemas de CORS. Si el backend corre en otro puerto, cambia `target` en ese archivo.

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
                   config, layout (marco y menú)
  shared/
    ui/            componentes de presentación sin HTTP (etiquetas, estados, paginador, diálogo...)
    forms/         validadores que replican al backend y errores de campo
    util/          funciones puras, pipes de fecha, configuración (InjectionToken)
    domain/        enums, etiquetas en español y modelos compartidos
    data-access/   catálogos que usan varias funcionalidades
  features/
    auth/          ingresar y registro
    tickets/       crear, mis tickets, lista por rol y detalle
    notifications/ lista y contador
    dashboard/     indicadores y carga de técnicos
    agent/         bandeja de revisión, expediente, asignación y ajustes
    administration/ catálogos, técnicos, SLA, artículos y usuarios
    home/          sin permiso y no encontrado
```

Reglas de dependencia, verificadas por ESLint (`npm run lint` falla si se rompen):

- `features` puede importar de `core` y `shared`; `core` solo de `shared`; `shared` de nadie.
- Una funcionalidad nunca importa de otra: lo común sube a `shared`.
- Entre capas se importa con los alias `@core/*`, `@shared/*` y `@features/*`.

Convenciones:

- Estado con signals en stores por funcionalidad, provistos en sus rutas. Solo la sesión es global. Sin NgRx.
- HTTP únicamente en los servicios de `data-access`. RxJS para flujos asíncronos y signals para el estado de la vista.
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

`npm test` corre las pruebas unitarias. Cubren:

- La sesión: renovación única con peticiones concurrentes, un solo reintento, rotación hecha por otra pestaña, cierre ante 401 del refresh, error de red, restauración y evento `storage`.
- El interceptor, los guards por rol, el menú por rol y el normalizador de errores (sin red, 400 con y sin campos, 401, 403, 404, 409, 429 con `Retry-After`, 5xx y HTML).
- Los validadores, los filtros de la lista en la URL, el sondeo del ticket recién creado y los formularios de crear ticket y cambio de estado.

## Equipo

El reparto del frontend y las guías para cada módulo están en [`docs/reparto.md`](docs/reparto.md). Lo que el backend todavía no ofrece está en [`docs/endpoints-pendientes.md`](docs/endpoints-pendientes.md).
