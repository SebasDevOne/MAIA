from abc import ABC, abstractmethod

from app.domain.models import TriageRequest, TriageResult


class LlmUnavailableError(Exception):
    """Gemini is down, rate-limited, or timed out."""


class ClassifierPort(ABC):
    @abstractmethod
    def classify(self, request: TriageRequest) -> TriageResult: ...
