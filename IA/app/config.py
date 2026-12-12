import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    gemini_api_key: str
    ia_service_api_key: str
    port: int
    gemini_model: str


def load_settings() -> Settings:
    ia_service_api_key = os.environ.get("IA_SERVICE_API_KEY", "").strip()
    if not ia_service_api_key:
        raise RuntimeError("IA_SERVICE_API_KEY is required: without it anyone could use the service")
    return Settings(
        gemini_api_key=os.environ["GEMINI_API_KEY"],
        ia_service_api_key=ia_service_api_key,
        port=int(os.environ.get("PORT", "8000")),
        gemini_model=os.environ.get("GEMINI_MODEL", "gemini-3.5-flash-lite"),
    )
