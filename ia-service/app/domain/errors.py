class LlmUnavailableError(Exception):
    """Gemini is down, rate-limited, or timed out. Retrying later may work."""


class LlmInvalidResponseError(Exception):
    """Gemini answered, but the answer cannot be used. Retrying does not help."""
