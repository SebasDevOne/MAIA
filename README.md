# MAIA · Mesa de ayuda inteligente

MAIA recibe los incidentes de soporte de los clientes, los clasifica con un agente de IA, les da prioridad, los asigna al técnico indicado y vigila que se cumpla el SLA. Cuando el agente no está seguro de una decisión, la deja en una bandeja para que un administrador la revise.

El proyecto vive en un solo repositorio con tres partes. Las tengo separadas por carpeta para que cada quien trabaje en la suya sin pisar a los demás, y a la vez se puedan levantar juntas con un solo comando.

| Carpeta | Qué es | Tecnología | Guía |
|---------|--------|------------|------|
| `Backend/` | API REST, reglas de negocio, agente y monitor de SLA | Java 21, Spring Boot 3.4, PostgreSQL 16, Flyway | [Backend/README.md](Backend/README.md) |
| `Frontend/` | Interfaz web para clientes, técnicos, supervisores y administradores | Angular 21, TypeScript, Tailwind CSS 4, nginx | [Frontend/README.md](Frontend/README.md) |
| `IA/` | Clasificador de tickets que consume el backend | Python 3.12, FastAPI, Gemini | [IA/README.md](IA/README.md) |
| `docs/` | Contrato de la API, base de datos, diagramas y colección de Postman | | [docs/api.md](docs/api.md) |

## 1. Cómo levantar todo

Se necesita Docker. Antes de la primera vez hay que crear dos archivos de configuración, que no se versionan porque llevan claves:

- `.env` en la raíz, a partir de `.env.example`. Lo usa el backend y define los puertos.
- `IA/.env`, a partir de `IA/.env.example`. `IA_SERVICE_API_KEY` debe tener el mismo valor que `MAIA_AGENT_LLM_API_KEY` del `.env` de la raíz.

Luego, desde la raíz:

```bash
docker compose up -d --build
```

| Servicio | Dirección |
|----------|-----------|
| Aplicación web | http://localhost:4300 |
| API del backend | http://localhost:18080/api |
| Salud del backend | http://localhost:18080/actuator/health |
| Servicio de IA | http://localhost:18000/docs |

Los puertos se cambian en el `.env` con `MAIA_FRONTEND_PORT`, `MAIA_BACKEND_PORT`, `MAIA_DB_PORT` y `MAIA_IA_PORT`. Los demás comandos de Docker (registros, reinicios, respaldos) están en [docs/comandos-docker.md](docs/comandos-docker.md).

## 2. Datos de demostración

Una base recién creada no tiene categorías, técnicos ni tickets. Para mostrar el sistema funcionando hay un script que siembra mes y medio de operación. Ojo, **borra los datos de operación** que haya, aunque conserva las cuentas ADMIN:

```bash
docker compose cp docs/db postgres:/tmp/
docker compose exec postgres psql -U maia -d maia -f /tmp/db/05-datos-demo.sql
docker compose exec -T postgres psql -U maia -d maia < docs/postman/datos-demo.sql
```

Las cuentas que crea, con su rol y para qué sirve cada una, están en [docs/db/usuarios-demo.md](docs/db/usuarios-demo.md).

## 3. Trabajar en una sola parte

Cada carpeta se puede desarrollar por separado, sin construir las imágenes de las otras:

- **Backend:** `docker compose up -d postgres ia-service` y luego, desde `Backend/`, `./mvnw spring-boot:run`. Lee el `.env` de la raíz.
- **Frontend:** con el backend arriba, desde `Frontend/`, `npm install` y `npm start`. Abre http://localhost:4200 y reenvía `/api` al puerto 18080.
- **IA:** desde `IA/`, con su entorno virtual de Python (ver su README).
