from fastapi.testclient import TestClient

from app.application.triage_service import TriageApplicationService
from app.domain.classifier_port import ClassifierPort
from app.domain.errors import LlmInvalidResponseError, LlmUnavailableError
from app.domain.models import TriageRequest, TriageResult

API_KEY = "test-key"

VALID_BODY = {
    "ticketId": 1,
    "title": "VPN caída",
    "description": "No conecta desde ayer",
    "categories": [
        {"id": 2, "name": "Redes"},
        {"id": 3, "name": "Software"},
    ],
}

GOOD_RESULT = TriageResult(
    categoryId=2, urgency=4, impact=3, confidence=0.93,
    justification="Falla de conectividad",
)


class FakeClassifier(ClassifierPort):
    def __init__(self, result: TriageResult | None = None, error: Exception | None = None):
        self._result = result
        self._error = error

    def classify(self, request: TriageRequest) -> TriageResult:
        if self._error:
            raise self._error
        assert self._result is not None
        return self._result


def _client(result=GOOD_RESULT, error=None, api_key=API_KEY) -> TestClient:
    from app.infrastructure.http.api import create_app

    svc = TriageApplicationService(FakeClassifier(result=result, error=error))
    return TestClient(create_app(svc, api_key))


# --- Happy path ---

def test_triage_ok():
    r = _client().post("/v1/triage", json=VALID_BODY, headers={"X-Api-Key": API_KEY})
    assert r.status_code == 200
    data = r.json()
    assert data["categoryId"] == 2
    assert data["urgency"] == 4
    assert data["impact"] == 3
    assert data["confidence"] == 0.93


# --- Validation → 400 ---

def test_empty_title_400():
    body = {**VALID_BODY, "title": ""}
    r = _client().post("/v1/triage", json=body, headers={"X-Api-Key": API_KEY})
    assert r.status_code == 400


def test_empty_categories_400():
    body = {**VALID_BODY, "categories": []}
    r = _client().post("/v1/triage", json=body, headers={"X-Api-Key": API_KEY})
    assert r.status_code == 400


def test_missing_description_400():
    body = {"ticketId": 1, "title": "Test", "categories": [{"id": 1, "name": "X"}]}
    r = _client().post("/v1/triage", json=body, headers={"X-Api-Key": API_KEY})
    assert r.status_code == 400


# --- Auth → 401 ---

def test_wrong_api_key_401():
    r = _client().post("/v1/triage", json=VALID_BODY, headers={"X-Api-Key": "wrong"})
    assert r.status_code == 401


def test_missing_api_key_401():
    r = _client().post("/v1/triage", json=VALID_BODY)
    assert r.status_code == 401


def test_no_auth_when_key_empty():
    r = _client(api_key="").post("/v1/triage", json=VALID_BODY)
    assert r.status_code == 200


# --- LLM unavailable → 503 ---

def test_llm_unavailable_503():
    r = _client(error=LlmUnavailableError("down")).post(
        "/v1/triage", json=VALID_BODY, headers={"X-Api-Key": API_KEY},
    )
    assert r.status_code == 503


def test_llm_invalid_response_422():
    r = _client(error=LlmInvalidResponseError("not json")).post(
        "/v1/triage", json=VALID_BODY, headers={"X-Api-Key": API_KEY},
    )
    assert r.status_code == 422


# --- Invalid LLM output → 200 with confidence 0.0 ---

def test_invalid_category_id_low_confidence():
    bad = TriageResult(
        categoryId=999, urgency=4, impact=3, confidence=0.95,
        justification="Algo",
    )
    r = _client(result=bad).post(
        "/v1/triage", json=VALID_BODY, headers={"X-Api-Key": API_KEY},
    )
    assert r.status_code == 200
    data = r.json()
    assert data["confidence"] == 0.0
    assert data["categoryId"] == 2  # first candidate


def test_urgency_out_of_range_clamped():
    bad = TriageResult(
        categoryId=2, urgency=10, impact=3, confidence=0.9,
        justification="Algo",
    )
    r = _client(result=bad).post(
        "/v1/triage", json=VALID_BODY, headers={"X-Api-Key": API_KEY},
    )
    assert r.status_code == 200
    data = r.json()
    assert data["confidence"] == 0.0
    assert data["urgency"] == 5


def test_impact_out_of_range_clamped():
    bad = TriageResult(
        categoryId=2, urgency=3, impact=0, confidence=0.9,
        justification="Algo",
    )
    r = _client(result=bad).post(
        "/v1/triage", json=VALID_BODY, headers={"X-Api-Key": API_KEY},
    )
    assert r.status_code == 200
    data = r.json()
    assert data["confidence"] == 0.0
    assert data["impact"] == 1


# --- Health check ---

def test_health():
    r = _client().get("/health")
    assert r.status_code == 200
    assert r.json() == {"status": "ok"}
