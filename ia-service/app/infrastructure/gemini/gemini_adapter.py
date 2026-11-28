import json

import google.generativeai as genai
from google.api_core import exceptions as google_exc
from pydantic import ValidationError

from app.domain.classifier_port import ClassifierPort
from app.domain.errors import LlmInvalidResponseError, LlmUnavailableError
from app.domain.models import TriageRequest, TriageResult

GEMINI_TIMEOUT = 15

RESPONSE_SCHEMA = {
    "type": "object",
    "properties": {
        "categoryId": {"type": "integer"},
        "urgency": {"type": "integer"},
        "impact": {"type": "integer"},
        "confidence": {"type": "number"},
        "justification": {"type": "string"},
    },
    "required": ["categoryId", "urgency", "impact", "confidence", "justification"],
}


class GeminiAdapter(ClassifierPort):
    def __init__(self, api_key: str, model_name: str):
        genai.configure(api_key=api_key)
        self._model = genai.GenerativeModel(model_name)

    def classify(self, request: TriageRequest) -> TriageResult:
        prompt = self._build_prompt(request)

        try:
            response = self._model.generate_content(
                prompt,
                generation_config=genai.GenerationConfig(
                    response_mime_type="application/json",
                    response_schema=RESPONSE_SCHEMA,
                ),
                request_options={"timeout": GEMINI_TIMEOUT},
            )
        except (
            google_exc.ResourceExhausted,
            google_exc.ServiceUnavailable,
            google_exc.InternalServerError,
            google_exc.DeadlineExceeded,
            google_exc.Aborted,
            google_exc.GoogleAPIError,
            ConnectionError,
            TimeoutError,
        ) as exc:
            raise LlmUnavailableError(str(exc)) from exc

        try:
            data = json.loads(response.text)
        except (json.JSONDecodeError, ValueError) as exc:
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
