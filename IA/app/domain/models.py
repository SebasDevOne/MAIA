from pydantic import BaseModel, Field


class CategoryCandidate(BaseModel):
    id: int
    name: str


class TriageRequest(BaseModel):
    ticketId: int
    title: str = Field(min_length=1)
    description: str = Field(min_length=1)
    categories: list[CategoryCandidate] = Field(min_length=1)


class TriageResult(BaseModel):
    categoryId: int
    urgency: int
    impact: int
    confidence: float
    justification: str
