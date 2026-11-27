from dotenv import load_dotenv

load_dotenv()

from app.application.triage_service import TriageApplicationService
from app.config import load_settings
from app.infrastructure.gemini.gemini_adapter import GeminiAdapter
from app.infrastructure.http.api import create_app

settings = load_settings()

adapter = GeminiAdapter(
    api_key=settings.gemini_api_key,
    model_name=settings.gemini_model,
)
service = TriageApplicationService(classifier=adapter)
app = create_app(service=service, api_key=settings.ia_service_api_key)
