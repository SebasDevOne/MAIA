import secrets

from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from app.application.triage_service import TriageApplicationService
from app.domain.errors import LlmInvalidResponseError, LlmUnavailableError
from app.domain.models import TriageRequest, TriageResult


def create_app(service: TriageApplicationService, api_key: str) -> FastAPI:
    app = FastAPI(title="MAIA IA Service", version="1.0.0")

    @app.exception_handler(RequestValidationError)
    async def _validation_to_400(_req: Request, exc: RequestValidationError):
        return JSONResponse(status_code=400, content={"detail": str(exc)})

    @app.get("/health")
    def health():
        return {"status": "ok"}

    @app.post("/v1/triage", response_model=TriageResult)
    def triage(body: TriageRequest, request: Request):
        if api_key and not secrets.compare_digest(
            request.headers.get("X-Api-Key", "").encode(), api_key.encode()
        ):
            raise HTTPException(status_code=401, detail="Invalid API key")

        try:
            return service.triage(body)
        except LlmInvalidResponseError:
            # 4xx: the backend sends the ticket to human review instead of retrying
            raise HTTPException(status_code=422, detail="AI response could not be used")
        except LlmUnavailableError:
            raise HTTPException(
                status_code=503, detail="AI service temporarily unavailable"
            )

    return app
