import json
import time

import httpx
from google import genai
from google.genai import errors as genai_errors
from google.genai import types
from pydantic import ValidationError

from app.domain.classifier_port import ClassifierPort
from app.domain.errors import LlmInvalidResponseError, LlmUnavailableError
from app.domain.models import TriageRequest, TriageResult

GEMINI_TIMEOUT_MS = 15_000
MAX_ATTEMPTS = 3
RETRY_BACKOFF_SECONDS = 1.0


class GeminiAdapter(ClassifierPort):
    def __init__(self, api_key: str, model_name: str):
        self._client = genai.Client(
            api_key=api_key,
            http_options=types.HttpOptions(timeout=GEMINI_TIMEOUT_MS),
        )
        self._model_name = model_name

    def classify(self, request: TriageRequest) -> TriageResult:
        response = self._generate_with_retry(self._build_prompt(request))
        return self._parse(response)

    def _generate_with_retry(self, prompt: str):
        for attempt in range(MAX_ATTEMPTS):
            try:
                return self._client.models.generate_content(
                    model=self._model_name,
                    contents=prompt,
                    config=types.GenerateContentConfig(
                        response_mime_type="application/json",
                        response_schema=TriageResult,
                        temperature=0.2,
                    ),
                )
            except (
                genai_errors.ServerError,
                httpx.HTTPError,
                ConnectionError,
                TimeoutError,
            ) as exc:
                # Sobrecarga o indisponibilidad transitoria: reintentar.
                if attempt < MAX_ATTEMPTS - 1:
                    time.sleep(RETRY_BACKOFF_SECONDS)
                    continue
                raise LlmUnavailableError(str(exc)) from exc
            except genai_errors.APIError as exc:
                # Error de cliente (4xx): no tiene sentido reintentar.
                raise LlmUnavailableError(str(exc)) from exc
        raise LlmUnavailableError("Gemini no respondió tras varios intentos")

    @staticmethod
    def _parse(response) -> TriageResult:
        parsed = getattr(response, "parsed", None)
        if isinstance(parsed, TriageResult):
            return parsed

        try:
            data = json.loads(response.text)
        except (json.JSONDecodeError, ValueError, TypeError) as exc:
            raise LlmInvalidResponseError(f"Gemini returned invalid JSON: {exc}") from exc

        try:
            return TriageResult(**data)
        except (ValidationError, TypeError) as exc:
            raise LlmInvalidResponseError(
                f"Gemini response does not match schema: {exc}"
            ) from exc

    @staticmethod
    def _build_prompt(request: TriageRequest) -> str:
        cats = "\n".join(
            f"  - id: {c.id}, nombre: \"{c.name}\"" for c in request.categories
        )
        return (
            "Eres un agente de clasificación de tickets de soporte técnico.\n\n"
            f"Título: {request.title}\n"
            f"Descripción: {request.description}\n\n"
            f"Categorías disponibles:\n{cats}\n\n"
            "Reglas:\n"
            "- categoryId DEBE ser uno de los id listados arriba.\n"
            "- urgency: entero de 1 (baja) a 5 (crítica).\n"
            "- impact: entero de 1 (individual) a 5 (toda la organización).\n"
            "- confidence: float de 0.0 a 1.0 con tu confianza en la clasificación.\n"
            "- justification: frase corta en español que explique la decisión."
        )
