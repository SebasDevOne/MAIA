# Servicio de IA de MAIA

Clasifica un ticket de soporte con Gemini y devuelve categoría, urgencia, impacto, confianza y una justificación. Está hecho en Python con FastAPI y lo consume el backend por REST. No guarda datos ni se conecta a la base.

## 1. Configuración

Copiar `.env.example` a `.env` dentro de `IA/`. El `.env` no se versiona.

| Variable | Obligatoria | Uso |
|----------|-------------|-----|
| `GEMINI_API_KEY` | Sí | Clave de la API de Gemini. |
| `IA_SERVICE_API_KEY` | Sí | Clave que debe enviar quien consuma el servicio. Sin ella no arranca. |
| `GEMINI_MODEL` | No | Modelo a usar. Por defecto `gemini-3.5-flash-lite`. |
| `PORT` | No | Se lee, pero el puerto real lo fija el comando de `uvicorn`. |

En el `.env` de la raíz del repositorio, el backend necesita estas dos variables, y la clave debe ser la misma:

```bash
MAIA_AGENT_LLM_BASE_URL=http://localhost:18000
MAIA_AGENT_LLM_API_KEY=el-mismo-valor-de-IA_SERVICE_API_KEY
```

Si las claves no coinciden, el servicio responde 401 y el backend lo trata como respuesta inválida, por lo cual los tickets van a revisión humana.

## 2. Cómo levantarlo

Con Docker, desde la raíz del repositorio (el servicio de Compose se sigue llamando `ia-service`):

```bash
docker compose up -d --build ia-service
```

Sin Docker, con Python 3.12, desde `IA/` (PowerShell):

```powershell
py -3.12 -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt
.venv\Scripts\python -m uvicorn app.main:app --port 8000
```

Para comprobar que está arriba, `GET http://localhost:18000/health` responde `{"status":"ok"}`. FastAPI publica la documentación interactiva en `http://localhost:18000/docs`.

## 3. API

`POST /v1/triage` con la cabecera `X-Api-Key`.

```json
{
  "ticketId": 15,
  "title": "VPN caída",
  "description": "No conecta desde ayer",
  "categories": [ { "id": 2, "name": "Redes" }, { "id": 3, "name": "Software" } ]
}
```

Respuesta 200:

```json
{
  "categoryId": 2,
  "urgency": 4,
  "impact": 3,
  "confidence": 0.93,
  "justification": "Falla de conectividad que afecta a todo el equipo"
}
```

El código HTTP le indica al backend qué hacer con el ticket.

| Código | Cuándo | Qué hace el backend |
|--------|--------|---------------------|
| 200 | Clasificación entregada | Aplica el resultado o lo manda a revisión según la confianza. |
| 400 | Falta el título, la descripción o las categorías | Revisión humana. |
| 401 | Clave ausente o equivocada | Revisión humana. |
| 422 | Gemini respondió algo que no se puede usar | Revisión humana. |
| 503 | Error al llamar a Gemini (caída, cuota, tiempo agotado) | Reintenta más tarde. |

El servicio espera a Gemini hasta 15 segundos, menos que los 20 que espera el backend. Cualquier error de la API de Google responde 503, incluso uno de configuración como una clave de Gemini inválida; en ese caso los reintentos no lo arreglan y conviene revisar el log.

Si Gemini devuelve una categoría que no estaba en la lista o un valor fuera de rango, el servicio lo corrige (usa la primera categoría o recorta el valor) y pone la confianza en 0. De esta forma el backend lo envía a revisión.

## 4. Organización del código

Sigue la misma idea hexagonal del backend.

| Carpeta | Contenido |
|---------|-----------|
| `app/domain` | Modelos, errores y el puerto `ClassifierPort`. |
| `app/application` | Caso de uso: llama al clasificador y valida el resultado. |
| `app/infrastructure/gemini` | Adaptador de Gemini y el prompt. |
| `app/infrastructure/http` | Rutas de FastAPI. |
| `app/main.py` | Arma las piezas. |

Para usar otro modelo de otro proveedor basta con escribir un adaptador que implemente `ClassifierPort`.

## 5. Pruebas

```powershell
.venv\Scripts\python -m pytest
```

Usan un clasificador falso, así que no necesitan clave ni internet. Por la misma razón no comprueban la calidad de las respuestas de Gemini.

## 6. Datos que salen del sistema

El título, la descripción del ticket y los nombres de las categorías se envían a la API de Google. Si un usuario escribe contraseñas o datos personales en un ticket, también viajan, por lo cual en un ambiente real habría que filtrarlos o advertirlo.
