from abc import ABC, abstractmethod

from app.domain.models import TriageRequest, TriageResult


class ClassifierPort(ABC):
    @abstractmethod
    def classify(self, request: TriageRequest) -> TriageResult: ...
