from app.domain.classifier_port import ClassifierPort
from app.domain.models import TriageRequest, TriageResult


class TriageApplicationService:
    def __init__(self, classifier: ClassifierPort):
        self._classifier = classifier

    def triage(self, request: TriageRequest) -> TriageResult:
        result = self._classifier.classify(request)

        valid_ids = {c.id for c in request.categories}
        needs_fallback = (
            result.categoryId not in valid_ids
            or not 1 <= result.urgency <= 5
            or not 1 <= result.impact <= 5
            or not 0.0 <= result.confidence <= 1.0
        )

        if needs_fallback:
            return TriageResult(
                categoryId=(
                    result.categoryId
                    if result.categoryId in valid_ids
                    else request.categories[0].id
                ),
                urgency=max(1, min(5, result.urgency)),
                impact=max(1, min(5, result.impact)),
                confidence=0.0,
                justification=f"Clasificación automática con baja confianza: {result.justification}",
            )

        return result
