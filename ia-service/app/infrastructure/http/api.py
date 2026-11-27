from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from app.application.triage_service import TriageApplicationService
from app.domain.classifier_port import LlmUnavailableError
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
        if api_key and request.headers.get("X-Api-Key") != api_key:
            raise HTTPException(status_code=401, detail="Invalid API key")

        try:
            return service.triage(body)
        except LlmUnavailableError:
            raise HTTPException(
                status_code=503, detail="AI service temporarily unavailable"
            )

    return app
